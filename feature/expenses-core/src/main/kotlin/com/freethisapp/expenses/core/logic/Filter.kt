package com.freethisapp.expenses.core.logic

import com.freethisapp.expenses.core.model.EntryType
import com.freethisapp.expenses.core.model.Expense
import com.freethisapp.expenses.core.model.Paise
import com.freethisapp.expenses.core.model.SavedGroup

/** Everything the list can be narrowed by. Empty sets mean "any". */
data class ExpenseFilter(
    val query: String = "",
    val fromDay: Long? = null,
    val toDay: Long? = null,
    val categoryIds: Set<String> = emptySet(),
    val tags: Set<String> = emptySet(),
    val users: Set<String> = emptySet(),
    val types: Set<EntryType> = emptySet(),
    val minAmount: Paise? = null,
    val maxAmount: Paise? = null,
) {
    val isEmpty: Boolean get() = this == ExpenseFilter()

    /** Number of active narrowing options, for the filter badge (search text is not counted). */
    val activeCount: Int
        get() = listOf(
            fromDay != null || toDay != null,
            categoryIds.isNotEmpty(),
            tags.isNotEmpty(),
            users.isNotEmpty(),
            types.isNotEmpty(),
            minAmount != null || maxAmount != null,
        ).count { it }

    fun matches(e: Expense): Boolean {
        if (e.deleted || e.hidden) return false
        if (fromDay != null && e.date < fromDay) return false
        if (toDay != null && e.date > toDay) return false
        if (categoryIds.isNotEmpty() && e.categories.none { it.categoryId in categoryIds }) return false
        if (tags.isNotEmpty() && e.tags.none { it in tags }) return false
        if (users.isNotEmpty() && e.users.none { it in users }) return false
        if (types.isNotEmpty() && e.type !in types) return false
        if (minAmount != null && e.amount < minAmount) return false
        if (maxAmount != null && e.amount > maxAmount) return false
        return matchesQuery(e, query)
    }

    companion object {
        fun forGroup(group: SavedGroup) = ExpenseFilter(categoryIds = group.categoryIds, tags = group.tags)

        /** Text search over merchant, note and tags; a number also matches the amount. */
        fun matchesQuery(e: Expense, query: String): Boolean {
            val q = query.trim()
            if (q.isEmpty()) return true
            if (e.merchant.contains(q, ignoreCase = true)) return true
            if (e.note.contains(q, ignoreCase = true)) return true
            if (e.tags.any { it.contains(q, ignoreCase = true) }) return true
            val asAmount = Money.parse(q) ?: return false
            return e.amount == asAmount || Money.toInput(e.amount).startsWith(q.replace(",", ""))
        }
    }
}

/**
 * A group is a saved filter, so it matches exactly what the list shows when the group is opened:
 * one of its categories (if any are set) and one of its tags (if any are set).
 */
fun SavedGroup.matches(e: Expense): Boolean {
    if (categoryIds.isEmpty() && tags.isEmpty()) return false
    return ExpenseFilter.forGroup(this).matches(e)
}
