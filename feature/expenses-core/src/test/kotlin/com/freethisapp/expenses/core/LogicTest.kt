package com.freethisapp.expenses.core

import com.freethisapp.expenses.core.logic.DayRange
import com.freethisapp.expenses.core.logic.ExpenseFilter
import com.freethisapp.expenses.core.logic.Money
import com.freethisapp.expenses.core.logic.Rules
import com.freethisapp.expenses.core.logic.Splits
import com.freethisapp.expenses.core.logic.Stats
import com.freethisapp.expenses.core.logic.UserNames
import com.freethisapp.expenses.core.logic.matches
import com.freethisapp.expenses.core.model.CategoryShare
import com.freethisapp.expenses.core.model.EntryType
import com.freethisapp.expenses.core.model.Expense
import com.freethisapp.expenses.core.model.Rule
import com.freethisapp.expenses.core.model.UserShare
import java.time.LocalDate
import java.time.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

fun expense(
    id: String,
    amount: Long,
    date: LocalDate = LocalDate.of(2026, 12, 5),
    merchant: String = "Shop",
    category: String = "food",
    type: EntryType = EntryType.EXPENSE,
    paidBy: String = "akanksha",
    shares: List<UserShare> = emptyList(),
    tags: Set<String> = emptySet(),
    updatedAt: Long = 1,
    device: String = "dev-a",
) = Expense(
    id = id, type = type, amount = amount, date = date.toEpochDay(), merchant = merchant,
    categories = listOf(CategoryShare(category, amount)), paidBy = paidBy, shares = shares, tags = tags,
    everInvolved = shares.map { it.userName }.toSet() + paidBy,
    createdAt = 1, updatedAt = updatedAt, updatedBy = device,
)

class LogicTest {
    @Test fun moneyParsesAndFormats() {
        assertEquals(123450L, Money.parse("1,234.5"))
        assertEquals(100L, Money.parse("₹1"))
        assertNull(Money.parse("1.234"))
        assertNull(Money.parse("-5"))
        assertNull(Money.parse("abc"))
        assertEquals("₹1,23,456", Money.format(12345600))
        assertEquals("₹12.50", Money.format(1250))
        assertEquals("1234.5", Money.toInput(123450))
        assertEquals("₹1.2K", Money.compact(123400))
        assertEquals("₹3.4L", Money.compact(34000000))
    }

    @Test fun equalSplitKeepsEveryPaisa() {
        assertEquals(listOf(34L, 33L, 33L), Splits.equal(100, 3))
        val rescaled = Splits.rescale(listOf(UserShare("a", 30), UserShare("b", 70)), 1001)
        assertEquals(1001L, rescaled.sumOf { it.amount })
    }

    @Test fun userNameRules() {
        assertNull(UserNames.problem("Akanksha"))
        assertEquals("akanksha", UserNames.normalize(" Akanksha "))
        assertTrue(UserNames.problem("ab") != null)
        assertTrue(UserNames.problem("has space") != null)
    }

    @Test fun overviewCountsFullAmountAndRefunds() {
        val dec = LocalDate.of(2026, 12, 3)
        val nov = LocalDate.of(2026, 11, 3)
        val list = listOf(
            expense("1", 100_00, dec, shares = listOf(UserShare("akanksha", 50_00), UserShare("mom", 50_00))),
            expense("2", 20_00, dec, type = EntryType.REFUND),
            expense("3", 500_00, dec, type = EntryType.INCOME, category = "salary"),
            expense("4", 40_00, nov),
        )
        val o = Stats.overview(list, YearMonth.of(2026, 12))
        assertEquals(80_00L, o.spent)
        assertEquals(500_00L, o.earned)
        assertEquals(420_00L, o.saved)
        assertEquals(100, o.spentChangePercent)
    }

    @Test fun familyViewUsesShares() {
        val list = listOf(
            expense("1", 90_00, shares = listOf(UserShare("akanksha", 30_00), UserShare("mom", 60_00))),
            expense("2", 10_00, paidBy = "mom"),
        )
        val perUser = Stats.perUser(list, DayRange.ALL).associate { it.key to it.amount }
        assertEquals(mapOf("mom" to 70_00L, "akanksha" to 30_00L), perUser)
    }

    @Test fun filterAndSearch() {
        val e = expense("1", 249_00, merchant = "Swiggy", tags = setOf("goa"))
        assertTrue(ExpenseFilter(query = "swig").matches(e))
        assertTrue(ExpenseFilter(query = "249").matches(e))
        assertTrue(ExpenseFilter(tags = setOf("goa")).matches(e))
        assertTrue(!ExpenseFilter(categoryIds = setOf("rent")).matches(e))
        assertTrue(!ExpenseFilter(users = setOf("mom")).matches(e))
    }

    @Test fun groupsMatchLikeTheirFilter() {
        val goa = com.freethisapp.expenses.core.model.SavedGroup("g", "Goa", categoryIds = setOf("food"), tags = setOf("goa"))
        val foodInGoa = expense("1", 100, tags = setOf("goa"))
        val foodAtHome = expense("2", 100)
        val travelToGoa = expense("3", 100, category = "travel", tags = setOf("goa"))
        val list = listOf(foodInGoa, foodAtHome, travelToGoa)
        assertEquals(listOf("1"), list.filter { goa.matches(it) }.map { it.id })
        assertEquals(list.filter { goa.matches(it) }, list.filter(ExpenseFilter.forGroup(goa)::matches))
    }

    @Test fun rulesAndCorrections() {
        val rules = listOf(Rule("r1", "swiggy", "food", setOf("delivery"), createdAt = 1))
        assertEquals("food", Rules.match("SWIGGY Bangalore", rules)?.categoryId)
        assertNull(Rules.match("Zomato", rules))

        val fixed = expense("1", 100, merchant = "Uber", category = "transport")
        val others = listOf(
            expense("2", 100, merchant = "uber ", category = "uncategorised"),
            expense("3", 100, merchant = "Uber", category = "transport"),
            expense("4", 100, merchant = "Ola", category = "uncategorised"),
        )
        assertEquals(listOf("2"), Rules.similarNeedingFix(fixed, others).map { it.id })
    }
}
