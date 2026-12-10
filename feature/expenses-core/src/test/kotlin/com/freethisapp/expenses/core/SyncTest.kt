package com.freethisapp.expenses.core

import com.freethisapp.expenses.core.logic.DefaultCategories
import com.freethisapp.expenses.core.model.Category
import com.freethisapp.expenses.core.model.Expense
import com.freethisapp.expenses.core.model.UserShare
import com.freethisapp.expenses.core.sync.DataBatch
import com.freethisapp.expenses.core.sync.LocalIdentity
import com.freethisapp.expenses.core.sync.PairingRequest
import com.freethisapp.expenses.core.sync.PeerInfo
import com.freethisapp.expenses.core.sync.SyncCrypto
import com.freethisapp.expenses.core.sync.SyncException
import com.freethisapp.expenses.core.sync.SyncMerge
import com.freethisapp.expenses.core.sync.SyncResult
import com.freethisapp.expenses.core.sync.SyncSession
import com.freethisapp.expenses.core.sync.SyncStore
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import java.io.PipedInputStream
import java.io.PipedOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MemoryStore : SyncStore {
    val expenses = LinkedHashMap<String, Expense>()
    val categories = DefaultCategories.all.associateBy { it.id }.toMutableMap()
    val trusted = HashMap<String, String>()

    override suspend fun trustedKey(deviceId: String) = trusted[deviceId]
    override suspend fun saveTrust(peer: PeerInfo) { trusted[peer.deviceId] = peer.publicKey }
    override suspend fun outgoingFor(peerUser: String) = expenses.values.filter { peerUser in it.everInvolved }
    override suspend fun categories(ids: Set<String>) = ids.mapNotNull { categories[it] }
    override suspend fun applyIncoming(batch: DataBatch, me: String, peer: PeerInfo): Int {
        batch.categories.forEach { c -> SyncMerge.mergeCategory(categories[c.id], c)?.let { categories[c.id] = it } }
        var changed = 0
        batch.expenses.forEach { e ->
            SyncMerge.merge(expenses[e.id], e, me)?.let { expenses[e.id] = it; changed++ }
        }
        return changed
    }
    override suspend fun markSynced(peer: PeerInfo, at: Long) {}
}

class SyncTest {
    private val akanksha = LocalIdentity("dev-a", "akanksha", SyncCrypto.newIdentityKeys())
    private val mom = LocalIdentity("dev-m", "mom", SyncCrypto.newIdentityKeys())

    private fun sync(
        a: MemoryStore, m: MemoryStore,
        acceptA: Boolean = true, acceptM: Boolean = true,
        codes: MutableList<String> = mutableListOf(),
    ): Pair<SyncResult, SyncResult> = runBlocking {
        val aOut = PipedOutputStream(); val mIn = PipedInputStream(aOut, 1 shl 16)
        val mOut = PipedOutputStream(); val aIn = PipedInputStream(mOut, 1 shl 16)
        val sa = SyncSession(akanksha, a, { r: PairingRequest -> synchronized(codes) { codes += r.code }; acceptA })
        val sm = SyncSession(mom, m, { r: PairingRequest -> synchronized(codes) { codes += r.code }; acceptM })
        val ra = async { try { sa.run(aIn, aOut, initiator = true) } finally { aOut.close() } }
        val rm = async { try { sm.run(mIn, mOut, initiator = false) } finally { mOut.close() } }
        ra.await() to rm.await()
    }

    @Test fun pairsOnceThenSyncsOnlySharedEntries() {
        val a = MemoryStore(); val m = MemoryStore()
        val shared = expense("shared", 300_00, shares = listOf(UserShare("akanksha", 150_00), UserShare("mom", 150_00)))
        val mine = expense("mine", 50_00)
        val custom = Category("c-yoga", "Yoga", "health", 0xFF00FF00, updatedAt = 5)
        val momsOwn = expense("moms", 70_00, paidBy = "mom", category = "c-yoga", device = "dev-m")
        val momPaidForMe = expense("gift", 10_00, paidBy = "mom", category = "c-yoga",
            shares = listOf(UserShare("akanksha", 10_00)), device = "dev-m")
        a.expenses += listOf(shared, mine).associateBy { it.id }
        m.expenses += listOf(momsOwn, momPaidForMe).associateBy { it.id }
        m.categories[custom.id] = custom

        val codes = mutableListOf<String>()
        val (ra, rm) = sync(a, m, codes = codes)
        assertEquals(2, codes.size)
        assertEquals(codes[0], codes[1])
        assertTrue(ra.newlyPaired && rm.newlyPaired)
        assertEquals(setOf("shared", "gift"), m.expenses.keys.intersect(setOf("shared", "gift")))
        assertFalse("mine" in m.expenses)
        assertTrue("gift" in a.expenses)
        assertFalse("moms" in a.expenses)
        assertEquals("Yoga", a.categories["c-yoga"]?.name)

        // Second sync: already paired, no code shown. An edit and a delete travel across.
        codes.clear()
        a.expenses["shared"] = a.expenses.getValue("shared").copy(amount = 400_00, updatedAt = 10)
        m.expenses["gift"] = m.expenses.getValue("gift").copy(deleted = true, updatedAt = 10)
        val (again, _) = sync(a, m, codes = codes)
        assertTrue(codes.isEmpty())
        assertFalse(again.newlyPaired)
        assertEquals(400_00L, m.expenses.getValue("shared").amount)
        assertTrue(a.expenses.getValue("gift").deleted)
    }

    @Test fun removingSomeoneHidesItOnTheirPhone() {
        val a = MemoryStore(); val m = MemoryStore()
        val e = expense("e", 100_00, shares = listOf(UserShare("akanksha", 50_00), UserShare("mom", 50_00)))
        a.expenses[e.id] = e
        sync(a, m)
        a.expenses[e.id] = e.copy(shares = listOf(UserShare("akanksha", 100_00)), updatedAt = 20)
        sync(a, m)
        val onMom = m.expenses.getValue("e")
        assertTrue(onMom.hidden)
        assertFalse(onMom.deleted)
        assertFalse(a.expenses.getValue("e").hidden)
    }

    @Test fun rejectedCodeStopsSync() {
        val a = MemoryStore(); val m = MemoryStore()
        a.expenses["x"] = expense("x", 1, shares = listOf(UserShare("mom", 1)))
        assertFailsWith<SyncException> { sync(a, m, acceptM = false) }
        assertTrue(m.expenses.isEmpty())
        assertTrue(a.trusted.isEmpty())
    }
}
