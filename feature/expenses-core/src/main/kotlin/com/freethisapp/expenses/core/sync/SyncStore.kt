package com.freethisapp.expenses.core.sync

import com.freethisapp.expenses.core.model.Category
import com.freethisapp.expenses.core.model.Expense
import java.security.KeyPair

/** This phone: its stable device id, the user name chosen on first launch, and its identity keys. */
class LocalIdentity(val deviceId: String, val userName: String, val keys: KeyPair) {
    val publicKey: String get() = SyncCrypto.encodePublic(keys.public)
}

data class PeerInfo(val deviceId: String, val userName: String, val publicKey: String)

/** What both phones see the first time they sync. They must show the same code. */
data class PairingRequest(val peer: PeerInfo, val code: String)

data class SyncResult(val peer: PeerInfo, val sent: Int, val received: Int, val newlyPaired: Boolean)

class SyncException(message: String) : Exception(message)

/** Storage the sync protocol needs. The app implements it on top of its database. */
interface SyncStore {
    /** The public key stored for [deviceId] after an earlier pairing, or null. */
    suspend fun trustedKey(deviceId: String): String?

    suspend fun saveTrust(peer: PeerInfo)

    /** Entries the peer should get: every entry [peerUser] is or was on, deleted ones included. */
    suspend fun outgoingFor(peerUser: String): List<Expense>

    suspend fun categories(ids: Set<String>): List<Category>

    /** Merges what the peer sent. Returns how many local records changed. */
    suspend fun applyIncoming(batch: DataBatch, me: String, peer: PeerInfo): Int

    suspend fun markSynced(peer: PeerInfo, at: Long)
}

/** Pure merge rules, shared by the app's store and the tests. */
object SyncMerge {
    /** Strips fields that never leave this phone. */
    fun forWire(e: Expense): Expense = e.copy(receipt = null, hidden = false)

    /**
     * Last write wins on the whole entry. Returns the record to store, or null to keep the local one.
     * An entry that no longer includes [me] is kept but hidden on this phone, never deleted, so the
     * hide is not synced back to anyone else.
     */
    fun merge(local: Expense?, incoming: Expense, me: String): Expense? {
        val union = incoming.everInvolved + incoming.users + (local?.everInvolved ?: emptySet())
        if (local != null && !incoming.isNewerThan(local)) {
            return if (union != local.everInvolved) local.copy(everInvolved = union) else null
        }
        return incoming.copy(
            everInvolved = union,
            receipt = local?.receipt,
            hidden = !incoming.involves(me),
        )
    }

    fun mergeCategory(local: Category?, incoming: Category): Category? = when {
        local == null -> incoming
        incoming.updatedAt > local.updatedAt -> incoming
        else -> null
    }
}
