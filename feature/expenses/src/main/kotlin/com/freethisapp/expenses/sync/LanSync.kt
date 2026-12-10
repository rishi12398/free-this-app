package com.freethisapp.expenses.sync

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import com.freethisapp.expenses.core.sync.LocalIdentity
import com.freethisapp.expenses.core.sync.PairingRequest
import com.freethisapp.expenses.core.sync.SyncException
import com.freethisapp.expenses.core.sync.SyncResult
import com.freethisapp.expenses.core.sync.SyncSession
import com.freethisapp.expenses.core.sync.SyncStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import kotlin.coroutines.resume

/** A phone found on the same Wi-Fi. */
data class Peer(val serviceName: String, val userName: String, val host: String, val port: Int)

sealed interface SyncStatus {
    data object Idle : SyncStatus
    data class Connecting(val userName: String) : SyncStatus
    data class Pairing(val request: PairingRequest, val answer: CompletableDeferred<Boolean>) : SyncStatus
    data class Syncing(val userName: String) : SyncStatus
    data class Done(val result: SyncResult) : SyncStatus
    data class Failed(val message: String) : SyncStatus
}

/**
 * Finds family phones on the local network with NSD (mDNS) and syncs over a plain TCP socket.
 * Both phones open the Sync screen; either one taps the other. Everything after the handshake
 * is encrypted by [SyncSession]. Nothing leaves the home network and there is no server.
 */
class LanSync(
    context: Context,
    private val identity: LocalIdentity,
    private val store: SyncStore,
) {
    private val appContext = context.applicationContext
    private val nsd = appContext.getSystemService(Context.NSD_SERVICE) as NsdManager
    private val wifi = appContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val busy = Mutex()

    private val _peers = MutableStateFlow<List<Peer>>(emptyList())
    val peers: StateFlow<List<Peer>> = _peers
    private val _status = MutableStateFlow<SyncStatus>(SyncStatus.Idle)
    val status: StateFlow<SyncStatus> = _status
    private val _searching = MutableStateFlow(false)
    val searching: StateFlow<Boolean> = _searching

    private var server: ServerSocket? = null
    private var multicastLock: WifiManager.MulticastLock? = null
    private var registration: NsdManager.RegistrationListener? = null
    private var discovery: NsdManager.DiscoveryListener? = null
    private var ownServiceName: String = SERVICE_PREFIX + identity.userName
    private val toResolve = Channel<NsdServiceInfo>(Channel.UNLIMITED)
    private var resolver: Job? = null

    fun start() {
        if (server != null) return
        multicastLock = wifi.createMulticastLock("free-this-app-sync").apply { setReferenceCounted(false); acquire() }
        val socket = ServerSocket(0)
        server = socket
        scope.launch { acceptLoop(socket) }
        register(socket.localPort)
        discover()
        resolver = scope.launch { for (info in toResolve) resolve(info)?.let(::addPeer) }
        _searching.value = true
    }

    fun stop() {
        _searching.value = false
        runCatching { registration?.let(nsd::unregisterService) }
        runCatching { discovery?.let(nsd::stopServiceDiscovery) }
        registration = null
        discovery = null
        runCatching { server?.close() }
        server = null
        runCatching { multicastLock?.release() }
        resolver?.cancel()
        scope.cancel()
    }

    /** Starts a sync with [peer]. This phone is the initiator. */
    fun connect(peer: Peer) {
        scope.launch {
            if (!busy.tryLock()) return@launch
            try {
                _status.value = SyncStatus.Connecting(peer.userName)
                Socket().use { s ->
                    s.connect(InetSocketAddress(peer.host, peer.port), CONNECT_TIMEOUT_MS)
                    s.soTimeout = READ_TIMEOUT_MS
                    runSession(s, initiator = true, peer.userName)
                }
            } catch (e: Exception) {
                _status.value = SyncStatus.Failed(message(e))
            } finally {
                busy.unlock()
            }
        }
    }

    fun reset() {
        if (_status.value is SyncStatus.Done || _status.value is SyncStatus.Failed) _status.value = SyncStatus.Idle
    }

    private suspend fun acceptLoop(socket: ServerSocket) {
        while (scope.isActive && !socket.isClosed) {
            val client = runCatching { socket.accept() }.getOrNull() ?: break
            scope.launch {
                client.use { s ->
                    if (!busy.tryLock()) return@use // already syncing with someone else
                    try {
                        s.soTimeout = READ_TIMEOUT_MS
                        runSession(s, initiator = false, "another phone")
                    } catch (e: Exception) {
                        _status.value = SyncStatus.Failed(message(e))
                    } finally {
                        busy.unlock()
                    }
                }
            }
        }
    }

    private suspend fun runSession(s: Socket, initiator: Boolean, label: String) {
        _status.value = SyncStatus.Syncing(label)
        val session = SyncSession(identity, store, confirmPairing = { request ->
            val answer = CompletableDeferred<Boolean>()
            _status.value = SyncStatus.Pairing(request, answer)
            val accepted = withTimeoutOrNull(PAIRING_TIMEOUT_MS) { answer.await() } ?: false
            _status.value = SyncStatus.Syncing(request.peer.userName)
            accepted
        })
        val result = session.run(s.getInputStream(), s.getOutputStream(), initiator)
        _status.value = SyncStatus.Done(result)
    }

    private fun message(e: Exception): String = when (e) {
        is SyncException -> e.message ?: "Sync failed"
        is java.net.SocketTimeoutException -> "The other phone stopped responding"
        is java.net.ConnectException -> "Couldn't reach that phone. Make sure its Sync screen is open."
        else -> "Sync failed: ${e.message ?: e.javaClass.simpleName}"
    }

    private fun register(port: Int) {
        val info = NsdServiceInfo().apply {
            serviceName = SERVICE_PREFIX + identity.userName
            serviceType = SERVICE_TYPE
            setPort(port)
        }
        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(info: NsdServiceInfo) { ownServiceName = info.serviceName }
            override fun onRegistrationFailed(info: NsdServiceInfo, code: Int) {
                _status.value = SyncStatus.Failed("Couldn't announce this phone on Wi-Fi (error $code)")
            }
            override fun onServiceUnregistered(info: NsdServiceInfo) {}
            override fun onUnregistrationFailed(info: NsdServiceInfo, code: Int) {}
        }
        registration = listener
        nsd.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener)
    }

    private fun discover() {
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(type: String) {}
            override fun onDiscoveryStopped(type: String) {}
            override fun onStartDiscoveryFailed(type: String, code: Int) {
                _status.value = SyncStatus.Failed("Couldn't search the Wi-Fi (error $code)")
            }
            override fun onStopDiscoveryFailed(type: String, code: Int) {}
            override fun onServiceFound(info: NsdServiceInfo) {
                if (info.serviceName != ownServiceName && info.serviceName.startsWith(SERVICE_PREFIX)) toResolve.trySend(info)
            }
            override fun onServiceLost(info: NsdServiceInfo) {
                _peers.update { list -> list.filterNot { it.serviceName == info.serviceName } }
            }
        }
        discovery = listener
        nsd.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
    }

    /** Resolves one service at a time; older Android versions reject parallel resolves. */
    @Suppress("DEPRECATION")
    private suspend fun resolve(info: NsdServiceInfo): Peer? = suspendCancellableCoroutine { cont ->
        nsd.resolveService(info, object : NsdManager.ResolveListener {
            override fun onResolveFailed(info: NsdServiceInfo, code: Int) {
                if (cont.isActive) cont.resume(null)
            }
            override fun onServiceResolved(resolved: NsdServiceInfo) {
                val host = resolved.host?.hostAddress
                val peer = if (host == null || resolved.serviceName == ownServiceName) null
                else Peer(resolved.serviceName, userNameOf(resolved.serviceName), host, resolved.port)
                if (cont.isActive) cont.resume(peer)
            }
        })
    }

    private fun addPeer(peer: Peer) {
        if (peer.userName == identity.userName) return
        _peers.update { list -> list.filterNot { it.serviceName == peer.serviceName } + peer }
    }

    private fun userNameOf(serviceName: String): String =
        serviceName.removePrefix(SERVICE_PREFIX).substringBefore(" (").trim()

    companion object {
        private const val SERVICE_TYPE = "_freethisapp._tcp."
        private const val SERVICE_PREFIX = "fta-"
        private const val CONNECT_TIMEOUT_MS = 8_000
        private const val READ_TIMEOUT_MS = 150_000 // long enough for both people to check the code
        private const val PAIRING_TIMEOUT_MS = 120_000L
    }
}
