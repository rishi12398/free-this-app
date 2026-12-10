package com.freethisapp.expenses.data

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.freethisapp.core.featureapi.AppProfile
import com.freethisapp.expenses.core.logic.DefaultCategories
import com.freethisapp.expenses.core.model.Category
import com.freethisapp.expenses.core.model.CategoryShare
import com.freethisapp.expenses.core.model.Expense
import com.freethisapp.expenses.core.model.Member
import com.freethisapp.expenses.core.model.Rule
import com.freethisapp.expenses.core.model.SavedGroup
import com.freethisapp.expenses.core.sync.DataBatch
import com.freethisapp.expenses.core.sync.PeerInfo
import com.freethisapp.expenses.core.sync.SyncMerge
import com.freethisapp.expenses.core.sync.SyncStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/** The only place that reads or writes expense data. Also the store the Wi-Fi sync works against. */
class ExpensesRepository(
    private val context: Context,
    private val db: ExpensesDatabase,
    private val profile: AppProfile,
) : SyncStore {
    private val me: String get() = requireNotNull(profile.userName) { "User name not set" }

    val expenses: Flow<List<Expense>> = db.expenses().observeVisible().map { rows -> rows.map { it.toModel() } }
    val categories: Flow<List<Category>> =
        db.categories().observe().map { rows -> rows.map { it.toModel() }.filter { !it.deleted } }
    val members: Flow<List<Member>> = db.members().observe().map { rows -> rows.map { it.toModel() } }
    val rules: Flow<List<Rule>> = db.rules().observe().map { rows -> rows.map { it.toModel() } }
    val groups: Flow<List<SavedGroup>> = db.groups().observe().map { rows -> rows.map { it.toModel() } }

    /** First run: built-in categories and a member row for this phone's user. */
    suspend fun ensureSeeded() {
        if (db.categories().count() == 0) db.categories().upsert(DefaultCategories.all.map { it.toEntity() })
        val name = profile.userName ?: return
        if (db.members().get(name) == null) {
            db.members().upsert(listOf(Member(name, isMe = true, deviceId = profile.deviceId).toEntity()))
        }
    }

    suspend fun get(id: String): Expense? = db.expenses().get(id)?.toModel()

    /** Saves a new or edited entry. Edits always win over the version they replace, even with clock skew. */
    suspend fun save(expense: Expense) = db.withTransaction {
        val previous = db.expenses().get(expense.id)?.toModel()
        db.expenses().upsert(listOf(stamp(expense, previous).toEntity()))
        addUnknownMembers(expense.users)
    }

    suspend fun delete(ids: Collection<String>) = update(ids) { it.copy(deleted = true) }

    suspend fun setCategory(ids: Collection<String>, categoryId: String) =
        update(ids) { it.copy(categories = listOf(CategoryShare(categoryId, it.amount))) }

    suspend fun addTags(ids: Collection<String>, tags: Set<String>) = update(ids) { it.copy(tags = it.tags + tags) }

    private suspend fun update(ids: Collection<String>, change: (Expense) -> Expense) = db.withTransaction {
        val rows = db.expenses().getAll(ids.toList()).map { it.toModel() }
        db.expenses().upsert(rows.map { stamp(change(it), it).toEntity() })
    }

    private fun stamp(e: Expense, previous: Expense?): Expense {
        val now = System.currentTimeMillis()
        return e.copy(
            updatedAt = maxOf(now, (previous?.updatedAt ?: 0) + 1),
            updatedBy = profile.deviceId,
            everInvolved = e.everInvolved + e.users + (previous?.everInvolved ?: emptySet()),
            createdAt = previous?.createdAt ?: e.createdAt,
        )
    }

    private suspend fun addUnknownMembers(names: Collection<String>) {
        val missing = names.filter { db.members().get(it) == null }
        if (missing.isNotEmpty()) db.members().upsert(missing.map { Member(it).toEntity() })
    }

    // Categories
    suspend fun saveCategory(category: Category) =
        db.categories().upsert(listOf(category.copy(updatedAt = System.currentTimeMillis()).toEntity()))

    suspend fun deleteCategory(category: Category) = saveCategory(category.copy(deleted = true))

    // Members
    suspend fun addMember(userName: String) = addUnknownMembers(listOf(userName))
    suspend fun removeMember(userName: String) = db.members().delete(userName)

    // Rules and groups
    suspend fun saveRule(rule: Rule) = db.rules().upsert(listOf(rule.toEntity()))
    suspend fun deleteRule(id: String) = db.rules().delete(id)
    suspend fun saveGroup(group: SavedGroup) = db.groups().upsert(listOf(group.toEntity()))
    suspend fun deleteGroup(id: String) = db.groups().delete(id)

    /** Copies a picked photo or file into app storage and returns its path. Receipts stay on this phone. */
    suspend fun importReceipt(uri: Uri): String? = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "receipts").apply { mkdirs() }
        val type = context.contentResolver.getType(uri).orEmpty()
        val ext = when {
            type.contains("pdf") -> "pdf"
            type.contains("png") -> "png"
            else -> "jpg"
        }
        val file = File(dir, "${UUID.randomUUID()}.$ext")
        context.contentResolver.openInputStream(uri)?.use { input -> file.outputStream().use { input.copyTo(it) } }
            ?: return@withContext null
        file.absolutePath
    }

    // SyncStore
    override suspend fun trustedKey(deviceId: String): String? = db.members().byDevice(deviceId)?.publicKey

    override suspend fun saveTrust(peer: PeerInfo) = db.withTransaction {
        // A phone that re-paired under a new user name drops its old trust.
        db.members().byDevice(peer.deviceId)?.takeIf { it.userName != peer.userName }?.let {
            db.members().upsert(listOf(it.copy(deviceId = null, publicKey = null)))
        }
        val existing = db.members().get(peer.userName)?.toModel() ?: Member(peer.userName)
        db.members().upsert(listOf(existing.copy(deviceId = peer.deviceId, publicKey = peer.publicKey).toEntity()))
    }

    override suspend fun outgoingFor(peerUser: String): List<Expense> =
        db.expenses().everything().map { it.toModel() }.filter { peerUser in it.everInvolved }

    override suspend fun categories(ids: Set<String>): List<Category> =
        db.categories().get(ids.toList()).map { it.toModel() }

    override suspend fun applyIncoming(batch: DataBatch, me: String, peer: PeerInfo): Int = db.withTransaction {
        val localCats = db.categories().get(batch.categories.map { it.id }).associateBy { it.id }
        val catUpdates = batch.categories.mapNotNull { SyncMerge.mergeCategory(localCats[it.id]?.toModel(), it) }
        db.categories().upsert(catUpdates.map { it.toEntity() })

        val local = db.expenses().getAll(batch.expenses.map { it.id }).associateBy { it.id }
        val merged = batch.expenses.mapNotNull { SyncMerge.merge(local[it.id]?.toModel(), it, me) }
        db.expenses().upsert(merged.map { it.toEntity() })
        addUnknownMembers(merged.filter { !it.hidden }.flatMap { it.users }.toSet())
        merged.count { m -> local[m.id]?.toModel()?.updatedAt != m.updatedAt }
    }

    override suspend fun markSynced(peer: PeerInfo, at: Long) {
        db.members().get(peer.userName)?.let { db.members().upsert(listOf(it.copy(lastSyncAt = at))) }
    }
}
