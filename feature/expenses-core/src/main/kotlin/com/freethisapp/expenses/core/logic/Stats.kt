package com.freethisapp.expenses.core.logic

import com.freethisapp.expenses.core.model.EntryType
import com.freethisapp.expenses.core.model.Expense
import com.freethisapp.expenses.core.model.Paise
import java.time.LocalDate
import java.time.YearMonth

data class DayRange(val from: Long, val to: Long) {
    operator fun contains(day: Long) = day in from..to

    companion object {
        fun month(ym: YearMonth) = DayRange(ym.atDay(1).toEpochDay(), ym.atEndOfMonth().toEpochDay())
        fun lastMonths(end: YearMonth, count: Int) =
            DayRange(end.minusMonths(count - 1L).atDay(1).toEpochDay(), end.atEndOfMonth().toEpochDay())
        fun year(year: Int) = DayRange(LocalDate.of(year, 1, 1).toEpochDay(), LocalDate.of(year, 12, 31).toEpochDay())
        val ALL = DayRange(Long.MIN_VALUE, Long.MAX_VALUE)
    }
}

data class MonthOverview(
    val month: YearMonth,
    val spent: Paise,
    val earned: Paise,
    val previousSpent: Paise,
) {
    val saved: Paise get() = earned - spent

    /** Percent change in spend vs last month, or null when last month had none. */
    val spentChangePercent: Int?
        get() = if (previousSpent <= 0) null
        else (((spent - previousSpent) * 100.0) / previousSpent).let { Math.round(it).toInt() }
}

data class Amount<K>(val key: K, val amount: Paise)

data class MonthPoint(val month: YearMonth, val spent: Paise, val earned: Paise)

/**
 * All dashboard numbers. Spend counts the full amount of every expense, whoever it was for;
 * refunds reduce spend. Income counts as earned. Deleted and hidden entries are ignored.
 */
object Stats {
    private fun live(list: List<Expense>) = list.asSequence().filter { !it.deleted && !it.hidden }

    private fun signedSpend(e: Expense): Paise = when (e.type) {
        EntryType.EXPENSE -> e.amount
        EntryType.REFUND -> -e.amount
        EntryType.INCOME -> 0
    }

    fun spent(list: List<Expense>, range: DayRange): Paise =
        live(list).filter { it.date in range }.sumOf { signedSpend(it) }

    fun earned(list: List<Expense>, range: DayRange): Paise =
        live(list).filter { it.date in range && it.type == EntryType.INCOME }.sumOf { it.amount }

    fun overview(list: List<Expense>, month: YearMonth) = MonthOverview(
        month = month,
        spent = spent(list, DayRange.month(month)),
        earned = earned(list, DayRange.month(month)),
        previousSpent = spent(list, DayRange.month(month.minusMonths(1))),
    )

    /** Net spend per category id, largest first; categories netting to zero or less are left out. */
    fun byCategory(list: List<Expense>, range: DayRange): List<Amount<String>> {
        val totals = HashMap<String, Long>()
        live(list).filter { it.date in range && it.type != EntryType.INCOME }.forEach { e ->
            val sign = if (e.type == EntryType.REFUND) -1 else 1
            e.categories.forEach { totals.merge(it.categoryId, sign * it.amount, Long::plus) }
        }
        return totals.filterValues { it > 0 }.map { Amount(it.key, it.value) }.sortedByDescending { it.amount }
    }

    fun trend(list: List<Expense>, end: YearMonth, months: Int): List<MonthPoint> =
        (months - 1 downTo 0).map { back ->
            val m = end.minusMonths(back.toLong())
            MonthPoint(m, spent(list, DayRange.month(m)), earned(list, DayRange.month(m)))
        }

    fun topMerchants(list: List<Expense>, range: DayRange, limit: Int = 5): List<Amount<String>> {
        val totals = LinkedHashMap<String, Pair<String, Long>>()
        live(list).filter { it.date in range && it.type != EntryType.INCOME }.forEach { e ->
            val key = Rules.normalizeMerchant(e.merchant)
            if (key.isEmpty()) return@forEach
            val (name, sum) = totals[key] ?: (e.merchant.trim() to 0L)
            totals[key] = name to sum + signedSpend(e)
        }
        return totals.values.filter { it.second > 0 }.map { Amount(it.first, it.second) }
            .sortedByDescending { it.amount }.take(limit)
    }

    fun biggest(list: List<Expense>, range: DayRange, limit: Int = 5): List<Expense> =
        live(list).filter { it.date in range && it.type == EntryType.EXPENSE }
            .sortedByDescending { it.amount }.take(limit).toList()

    /** Each person's share of spend in [range] (Family view). Refunds reduce the share. */
    fun perUser(list: List<Expense>, range: DayRange): List<Amount<String>> {
        val totals = HashMap<String, Long>()
        live(list).filter { it.date in range && it.type != EntryType.INCOME }.forEach { e ->
            val sign = if (e.type == EntryType.REFUND) -1 else 1
            e.users.forEach { user -> totals.merge(user, sign * e.shareOf(user), Long::plus) }
        }
        return totals.filterValues { it != 0L }.map { Amount(it.key, it.value) }.sortedByDescending { it.amount }
    }

    /** What [userName] paid for others in [range], and what others paid for them. */
    fun paidFor(list: List<Expense>, range: DayRange, userName: String): Pair<Paise, Paise> {
        var paidForOthers = 0L
        var othersPaidForMe = 0L
        live(list).filter { it.date in range && it.type == EntryType.EXPENSE }.forEach { e ->
            if (e.paidBy == userName) paidForOthers += e.amount - e.shareOf(userName)
            else othersPaidForMe += e.shareOf(userName)
        }
        return paidForOthers to othersPaidForMe
    }
}
