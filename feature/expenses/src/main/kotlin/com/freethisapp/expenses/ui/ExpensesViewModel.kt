package com.freethisapp.expenses.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.freethisapp.expenses.ExpensesGraph
import com.freethisapp.expenses.core.logic.ExpenseFilter
import com.freethisapp.expenses.core.logic.Rules
import com.freethisapp.expenses.core.model.Category
import com.freethisapp.expenses.core.model.Expense
import com.freethisapp.expenses.core.model.Member
import com.freethisapp.expenses.core.model.Rule
import com.freethisapp.expenses.core.model.SavedGroup
import com.freethisapp.expenses.data.ExpensesRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.YearMonth
import java.util.UUID

data class ExpensesData(
    val me: String,
    val expenses: List<Expense>,
    val categories: Map<String, Category>,
    val members: List<Member>,
    val rules: List<Rule>,
    val groups: List<SavedGroup>,
) {
    val allTags: List<String> = expenses.flatMapTo(sortedSetOf()) { it.tags }.toList()
    val memberNames: List<String> = members.map { it.userName }

    fun category(id: String?): Category? = id?.let(categories::get)
}

/** What "learn from corrections" found after a save, waiting for the user's yes or no. */
data class CorrectionOffer(
    val merchant: String,
    val categoryId: String,
    val similarIds: List<String>,
    val offerRule: Boolean,
)

/** Shared by every screen in the vertical. Screens read [data] and call the actions below. */
class ExpensesViewModel(private val repo: ExpensesRepository = ExpensesGraph.repository) : ViewModel() {
    val me: String = requireNotNull(ExpensesGraph.profile.userName)
    val deviceId: String = ExpensesGraph.profile.deviceId

    val data: StateFlow<ExpensesData?> = combine(
        repo.expenses, repo.categories, repo.members, repo.rules, repo.groups,
    ) { e, c, m, r, g -> ExpensesData(me, e, c.associateBy { it.id }, m, r, g) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val filter = MutableStateFlow(ExpenseFilter())
    val month = MutableStateFlow(YearMonth.now())
    val correction = MutableStateFlow<CorrectionOffer?>(null)

    init {
        viewModelScope.launch { repo.ensureSeeded() }
    }

    suspend fun load(id: String): Expense? = repo.get(id)

    fun save(expense: Expense, previous: Expense?) = viewModelScope.launch {
        repo.save(expense)
        offerCorrection(expense, previous)
    }

    /** After a category change, offer to fix the same merchant elsewhere and to remember it as a rule. */
    private fun offerCorrection(saved: Expense, previous: Expense?) {
        val current = data.value ?: return
        val categoryId = saved.categories.singleOrNull()?.categoryId ?: return
        if (saved.merchant.isBlank()) return
        val changed = previous == null || previous.categories.singleOrNull()?.categoryId != categoryId
        if (!changed) return
        val similar = Rules.similarNeedingFix(saved, current.expenses).map { it.id }
        val offerRule = !Rules.alreadyCovered(saved.merchant, categoryId, current.rules) && previous != null
        if (similar.isNotEmpty() || offerRule) {
            correction.value = CorrectionOffer(saved.merchant.trim(), categoryId, similar, offerRule)
        }
    }

    fun acceptCorrection(applyToSimilar: Boolean, createRule: Boolean) = viewModelScope.launch {
        val offer = correction.value ?: return@launch
        correction.value = null
        if (applyToSimilar && offer.similarIds.isNotEmpty()) repo.setCategory(offer.similarIds, offer.categoryId)
        if (createRule) {
            repo.saveRule(
                Rule(UUID.randomUUID().toString(), offer.merchant.lowercase(), offer.categoryId, createdAt = System.currentTimeMillis()),
            )
        }
    }

    fun dismissCorrection() { correction.value = null }

    fun delete(ids: Collection<String>) = viewModelScope.launch { repo.delete(ids) }
    fun setCategory(ids: Collection<String>, categoryId: String) = viewModelScope.launch { repo.setCategory(ids, categoryId) }
    fun addTags(ids: Collection<String>, tags: Set<String>) = viewModelScope.launch { repo.addTags(ids, tags) }

    fun saveCategory(category: Category) = viewModelScope.launch { repo.saveCategory(category) }
    fun deleteCategory(category: Category) = viewModelScope.launch { repo.deleteCategory(category) }
    fun addMember(name: String) = viewModelScope.launch { repo.addMember(name) }
    fun removeMember(name: String) = viewModelScope.launch { repo.removeMember(name) }
    fun saveRule(rule: Rule) = viewModelScope.launch { repo.saveRule(rule) }
    fun deleteRule(id: String) = viewModelScope.launch { repo.deleteRule(id) }
    fun saveGroup(group: SavedGroup) = viewModelScope.launch { repo.saveGroup(group) }
    fun deleteGroup(id: String) = viewModelScope.launch { repo.deleteGroup(id) }

    suspend fun importReceipt(uri: Uri): String? = repo.importReceipt(uri)
}
