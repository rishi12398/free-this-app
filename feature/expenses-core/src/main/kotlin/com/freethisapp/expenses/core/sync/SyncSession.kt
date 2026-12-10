package com.freethisapp.expenses.core.sync

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.InputStream
import java.io.OutputStream

/**
 * One two-way sync between two phones over any byte stream (a TCP socket on the home Wi-Fi).
 *
 * 1. Handshake: the initiator commits to its Hello, then both exchange Hello (user name, device id,
 *    identity key, fresh nonce). Keys for this session come from ECDH of the two identity keys.
 * 2. Trust: phones that paired before skip straight to data. Otherwise both show the same
 *    6-digit code and each person confirms it on their own phone.
 * 3. Data: each side sends the entries the other user is (or was) on, with their categories,
 *    and both merge with last-write-wins. Everything after the handshake is AES-GCM encrypted.
 */
class SyncSession(
    private val me: LocalIdentity,
    private val store: SyncStore,
    private val confirmPairing: suspend (PairingRequest) -> Boolean,
    private val now: () -> Long = System::currentTimeMillis,
) {
    suspend fun run(input: InputStream, output: OutputStream, initiator: Boolean): SyncResult =
        withContext(Dispatchers.IO) {
            val wire = Wire(DataInputStream(input.buffered()), DataOutputStream(output.buffered()))

            // 1. Handshake
            val mine = Hello(SYNC_PROTOCOL_VERSION, me.deviceId, me.userName, me.publicKey, SyncCrypto.nonce())
            val theirs: Hello
            if (initiator) {
                wire.sendPlain(Commit(hashOf(mine)))
                theirs = wire.readPlain<Hello>()
                wire.sendPlain(mine)
            } else {
                val commit = wire.readPlain<Commit>()
                wire.sendPlain(mine)
                theirs = wire.readPlain<Hello>()
                if (commit.hash != hashOf(theirs)) throw SyncException("The other phone's handshake did not match")
            }
            if (theirs.protocol != SYNC_PROTOCOL_VERSION) {
                throw SyncException("Update the app on both phones (sync version ${theirs.protocol} vs $SYNC_PROTOCOL_VERSION)")
            }
            if (theirs.userName == me.userName) {
                throw SyncException("Both phones use the user name \"${me.userName}\". Each person needs their own.")
            }
            val peer = PeerInfo(theirs.deviceId, theirs.userName, theirs.publicKey)
            val (helloI, helloR) = if (initiator) mine to theirs else theirs to mine

            val shared = SyncCrypto.ecdh(me.keys.private, SyncCrypto.decodePublic(theirs.publicKey))
            val salt = SyncCrypto.sha256(helloI.nonce, helloR.nonce)
            val keyIToR = SyncCrypto.hkdf(shared, salt, "free-this-app sync v1 i2r")
            val keyRToI = SyncCrypto.hkdf(shared, salt, "free-this-app sync v1 r2i")
            wire.secure(
                send = FrameCipher(if (initiator) keyIToR else keyRToI),
                receive = FrameCipher(if (initiator) keyRToI else keyIToR),
            )

            // 2. Trust
            val iTrust = store.trustedKey(peer.deviceId) == peer.publicKey
            wire.send(TrustState(iTrust))
            val theyTrust = wire.read<TrustState>().trusted
            var newlyPaired = false
            if (!(iTrust && theyTrust)) {
                val code = SyncCrypto.pairingCode(
                    SyncCrypto.sha256("pair", helloI.publicKey, helloR.publicKey, helloI.nonce, helloR.nonce),
                )
                val accepted = confirmPairing(PairingRequest(peer, code))
                wire.send(PairDecision(accepted))
                val peerAccepted = wire.read<PairDecision>().accept
                if (!accepted) throw SyncException("Pairing cancelled")
                if (!peerAccepted) throw SyncException("${peer.userName} did not confirm the code")
                store.saveTrust(peer)
                newlyPaired = true
            }

            // 3. Data. One side sends at a time so a large batch never deadlocks the socket.
            val outgoing = outgoingBatch(peer.userName)
            val incoming: DataBatch
            if (initiator) {
                wire.send(outgoing)
                incoming = wire.read<DataBatch>()
            } else {
                incoming = wire.read<DataBatch>()
                wire.send(outgoing)
            }
            val applied = store.applyIncoming(incoming, me.userName, peer)
            if (initiator) {
                wire.send(Done(applied))
                wire.read<Done>()
            } else {
                wire.read<Done>()
                wire.send(Done(applied))
            }
            store.markSynced(peer, now())
            SyncResult(peer, sent = outgoing.expenses.size, received = applied, newlyPaired = newlyPaired)
        }

    private suspend fun outgoingBatch(peerUser: String): DataBatch {
        val expenses = store.outgoingFor(peerUser).map(SyncMerge::forWire)
        val categoryIds = expenses.flatMapTo(HashSet()) { e -> e.categories.map { it.categoryId } }
        return DataBatch(expenses, store.categories(categoryIds))
    }

    private fun hashOf(hello: Hello): String =
        SyncCrypto.sha256Hex(syncJson.encodeToString(SyncMessage.serializer(), hello))
}

/** Length-prefixed frames, plain during the handshake and encrypted after it. */
private class Wire(private val input: DataInputStream, private val output: DataOutputStream) {
    var sendCipher: FrameCipher? = null
    var receiveCipher: FrameCipher? = null

    fun secure(send: FrameCipher, receive: FrameCipher) {
        sendCipher = send
        receiveCipher = receive
    }

    fun sendPlain(message: SyncMessage) = write(encode(message))
    inline fun <reified T : SyncMessage> readPlain(): T = expect(decode(readFrame()))

    fun send(message: SyncMessage) = write(requireNotNull(sendCipher).seal(encode(message)))
    inline fun <reified T : SyncMessage> read(): T {
        val bytes = try {
            requireNotNull(receiveCipher).open(readFrame())
        } catch (e: javax.crypto.AEADBadTagException) {
            throw SyncException("Could not verify the other phone. Try again.")
        }
        return expect(decode(bytes))
    }

    inline fun <reified T : SyncMessage> expect(message: SyncMessage): T = when (message) {
        is T -> message
        is Failure -> throw SyncException(message.reason)
        else -> throw SyncException("Unexpected message from the other phone")
    }

    fun encode(message: SyncMessage) =
        syncJson.encodeToString(SyncMessage.serializer(), message).toByteArray()

    fun decode(bytes: ByteArray): SyncMessage =
        try {
            syncJson.decodeFromString(SyncMessage.serializer(), bytes.decodeToString())
        } catch (e: IllegalArgumentException) {
            throw SyncException("The other phone sent something this app does not understand")
        }

    fun write(bytes: ByteArray) {
        output.writeInt(bytes.size)
        output.write(bytes)
        output.flush()
    }

    fun readFrame(): ByteArray {
        val size = try {
            input.readInt()
        } catch (e: java.io.EOFException) {
            throw SyncException("The other phone disconnected")
        }
        if (size < 0 || size > MAX_FRAME) throw SyncException("Message too large")
        return ByteArray(size).also(input::readFully)
    }

    companion object {
        const val MAX_FRAME = 64 * 1024 * 1024
    }
}
