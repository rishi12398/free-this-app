package com.freethisapp.expenses.core.logic

import com.freethisapp.expenses.core.model.CategoryShare
import com.freethisapp.expenses.core.model.Paise
import com.freethisapp.expenses.core.model.UserShare

object Splits {
    /** Splits [total] into [parts] near-equal amounts. Leftover paise go to the first parts. */
    fun equal(total: Paise, parts: Int): List<Paise> {
        require(parts > 0) { "parts must be positive" }
        val base = total / parts
        val extra = (total % parts).toInt()
        return List(parts) { i -> base + if (i < extra) 1 else 0 }
    }

    fun equalShares(total: Paise, users: List<String>): List<UserShare> =
        if (users.isEmpty()) emptyList()
        else equal(total, users.size).zip(users) { amount, user -> UserShare(user, amount) }

    /** Scales [shares] so they sum to [newTotal], keeping proportions. Used when the amount changes. */
    fun rescale(shares: List<UserShare>, newTotal: Paise): List<UserShare> {
        val old = shares.sumOf { it.amount }
        if (shares.isEmpty()) return shares
        if (old == 0L) return equalShares(newTotal, shares.map { it.userName })
        val scaled = shares.map { it.copy(amount = it.amount * newTotal / old) }.toMutableList()
        val diff = newTotal - scaled.sumOf { it.amount }
        scaled[0] = scaled[0].copy(amount = scaled[0].amount + diff)
        return scaled
    }

    fun rescaleCategories(shares: List<CategoryShare>, newTotal: Paise): List<CategoryShare> {
        val old = shares.sumOf { it.amount }
        if (shares.isEmpty()) return shares
        if (old == 0L) {
            return equal(newTotal, shares.size).zip(shares) { a, s -> s.copy(amount = a) }
        }
        val scaled = shares.map { it.copy(amount = it.amount * newTotal / old) }.toMutableList()
        val diff = newTotal - scaled.sumOf { it.amount }
        scaled[0] = scaled[0].copy(amount = scaled[0].amount + diff)
        return scaled
    }
}
