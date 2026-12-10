package com.freethisapp.expenses.core.model

import kotlinx.serialization.Serializable

/** All money is stored as whole paise (1 rupee = 100 paise) so sums never drift. */
typealias Paise = Long

@Serializable
enum class EntryType { EXPENSE, INCOME, REFUND }

@Serializable
data class CategoryShare(val categoryId: String, val amount: Paise)

@Serializable
data class UserShare(val userName: String, val amount: Paise)

/**
 * One money entry. Expenses, income and refunds share this shape.
 *
 * - [categories] always sums to [amount]. A single category is one share with the full amount.
 * - [shares] is who the money was for, and sums to [amount]. Empty means "just the payer".
 * - [everInvolved] keeps every user name that has ever been on this entry, so an edit that
 *   removes someone still reaches their phone on the next sync.
 * - [receipt] and [hidden] are local to one phone and are never synced.
 */
@Serializable
data class Expense(
    val id: String,
    val type: EntryType = EntryType.EXPENSE,
    val amount: Paise,
    val date: Long, // epoch day
    val merchant: String,
    val note: String = "",
    val categories: List<CategoryShare>,
    val paidBy: String,
    val shares: List<UserShare> = emptyList(),
    val tags: Set<String> = emptySet(),
    val refundOf: String? = null,
    val everInvolved: Set<String> = emptySet(),
    val createdAt: Long,
    val updatedAt: Long,
    val updatedBy: String,
    val deleted: Boolean = false,
    val receipt: String? = null,
    val hidden: Boolean = false,
) {
    /** People currently on this entry: the payer and everyone it was for. */
    val users: Set<String> get() = shares.mapTo(linkedSetOf(paidBy)) { it.userName }

    fun involves(userName: String): Boolean = userName in users

    /** Share of [userName], or the full amount for the payer when nobody else is listed. */
    fun shareOf(userName: String): Paise = when {
        shares.isEmpty() -> if (paidBy == userName) amount else 0
        else -> shares.filter { it.userName == userName }.sumOf { it.amount }
    }

    /** True when this record should win over [other] in a last-write-wins merge. */
    fun isNewerThan(other: Expense): Boolean =
        updatedAt > other.updatedAt || (updatedAt == other.updatedAt && updatedBy > other.updatedBy)
}

@Serializable
enum class CategoryKind { EXPENSE, INCOME }

@Serializable
data class Category(
    val id: String,
    val name: String,
    val icon: String,
    val color: Long, // ARGB
    val kind: CategoryKind = CategoryKind.EXPENSE,
    val updatedAt: Long = 0,
    val deleted: Boolean = false,
)

/** A family member, identified by a unique user name. Members without the app are just a name. */
@Serializable
data class Member(
    val userName: String,
    val isMe: Boolean = false,
    val deviceId: String? = null,
    val publicKey: String? = null,
    val lastSyncAt: Long? = null,
)

/** "Merchant contains X" sets a category and/or tags. */
@Serializable
data class Rule(
    val id: String,
    val contains: String,
    val categoryId: String? = null,
    val tags: Set<String> = emptySet(),
    val createdAt: Long = 0,
)

/** A saved filter, e.g. "Goa trip" = tag goa. Matches when any listed category or tag matches. */
@Serializable
data class SavedGroup(
    val id: String,
    val name: String,
    val categoryIds: Set<String> = emptySet(),
    val tags: Set<String> = emptySet(),
)
