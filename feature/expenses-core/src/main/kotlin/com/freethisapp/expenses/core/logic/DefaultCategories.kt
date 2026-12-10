package com.freethisapp.expenses.core.logic

import com.freethisapp.expenses.core.model.Category
import com.freethisapp.expenses.core.model.CategoryKind

/**
 * Built-in categories use fixed ids so they match on every family phone during sync.
 * Icons are keys the app maps to Material icons.
 */
object DefaultCategories {
    const val UNCATEGORISED = "uncategorised"

    val all: List<Category> = listOf(
        Category("food", "Food", "restaurant", 0xFFFF7A59),
        Category("groceries", "Groceries", "cart", 0xFF2EB67D),
        Category("rent", "Rent", "home", 0xFF5B7CFA),
        Category("bills", "Bills", "bolt", 0xFFF5B400),
        Category("travel", "Travel", "flight", 0xFF00A3C4),
        Category("transport", "Transport", "car", 0xFF7A8BA6),
        Category("shopping", "Shopping", "bag", 0xFFE0559A),
        Category("health", "Health", "health", 0xFFE5484D),
        Category("entertainment", "Fun", "movie", 0xFF8E6CEF),
        Category("education", "Education", "school", 0xFF3E9C8F),
        Category("emi", "EMI", "bank", 0xFF9C6644),
        Category("investments", "Investments", "trend", 0xFF1F9D55),
        Category("gifts", "Gifts", "gift", 0xFFD9467A),
        Category(UNCATEGORISED, "Other", "dots", 0xFF9AA0A6),
        Category("salary", "Salary", "wallet", 0xFF1F9D55, CategoryKind.INCOME),
        Category("other_income", "Other income", "coins", 0xFF5B7CFA, CategoryKind.INCOME),
    )
}
