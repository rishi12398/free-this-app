package com.freethisapp.expenses.core.logic

import com.freethisapp.expenses.core.model.Expense
import com.freethisapp.expenses.core.model.Rule

data class RuleMatch(val rule: Rule, val categoryId: String?, val tags: Set<String>)

object Rules {
    /** Lower-case, trimmed, single spaces. "  SWIGGY  Bangalore" -> "swiggy bangalore". */
    fun normalizeMerchant(merchant: String): String =
        merchant.trim().lowercase().replace(Regex("\\s+"), " ")

    /** First rule (oldest first) whose text appears in the merchant name. */
    fun match(merchant: String, rules: List<Rule>): RuleMatch? {
        val m = normalizeMerchant(merchant)
        if (m.isEmpty()) return null
        val rule = rules.sortedBy { it.createdAt }
            .firstOrNull { it.contains.isNotBlank() && m.contains(normalizeMerchant(it.contains)) }
            ?: return null
        return RuleMatch(rule, rule.categoryId, rule.tags)
    }

    /**
     * "Learn from corrections": after the user puts [edited] in a category, the other entries
     * from the same merchant that are in a different single category. The app asks before changing them.
     */
    fun similarNeedingFix(edited: Expense, all: List<Expense>): List<Expense> {
        val key = normalizeMerchant(edited.merchant)
        val newCategory = edited.categories.singleOrNull()?.categoryId ?: return emptyList()
        if (key.isEmpty()) return emptyList()
        return all.filter {
            it.id != edited.id && !it.deleted && !it.hidden && it.type == edited.type &&
                normalizeMerchant(it.merchant) == key &&
                it.categories.size == 1 && it.categories[0].categoryId != newCategory
        }
    }

    /** True when a rule for this merchant already gives this category. */
    fun alreadyCovered(merchant: String, categoryId: String, rules: List<Rule>): Boolean =
        match(merchant, rules)?.categoryId == categoryId
}
