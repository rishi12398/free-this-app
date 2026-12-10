package com.freethisapp.expenses.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.freethisapp.core.designsystem.EmptyState
import com.freethisapp.core.designsystem.FreeCard
import com.freethisapp.core.designsystem.FreeThemeExtras
import com.freethisapp.core.designsystem.Pill
import com.freethisapp.core.designsystem.RollingText
import com.freethisapp.core.designsystem.SectionHeader
import com.freethisapp.core.designsystem.TabularNumbers
import com.freethisapp.core.designsystem.TopBar
import com.freethisapp.expenses.core.logic.DayRange
import com.freethisapp.expenses.core.logic.ExpenseFilter
import com.freethisapp.expenses.core.logic.Money
import com.freethisapp.expenses.core.logic.Stats
import com.freethisapp.expenses.core.logic.matches
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

/** Period for the category breakdown, relative to the month picked at the top. */
enum class Period(val label: String) { Month("Month"), Quarter("3 months"), Year("Year"), All("All time") }

fun Period.range(month: YearMonth): DayRange = when (this) {
    Period.Month -> DayRange.month(month)
    Period.Quarter -> DayRange.lastMonths(month, 3)
    Period.Year -> DayRange.year(month.year)
    Period.All -> DayRange.ALL
}

fun DayRange.toFilter(): ExpenseFilter =
    if (this == DayRange.ALL) ExpenseFilter() else ExpenseFilter(fromDay = from, toDay = to)

@Composable
fun DashboardScreen(
    vm: ExpensesViewModel,
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    onSeeAll: (ExpenseFilter) -> Unit,
) {
    val data by vm.data.collectAsState()
    val month by vm.month.collectAsState()
    val d = data ?: return
    var period by rememberSaveable { mutableStateOf(Period.Month) }
    val range = period.range(month)

    val overview = Stats.overview(d.expenses, month)
    val byCategory = Stats.byCategory(d.expenses, range)
    val trend = Stats.trend(d.expenses, month, 6)
    val top = Stats.topMerchants(d.expenses, range)
    val biggest = Stats.biggest(d.expenses, range)

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
        item { TopBar("Expenses", onBack = onBack) }
        item { MonthSwitcher(month, onChange = { vm.month.value = it }) }

        item {
            FreeCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
                Text("Spent", color = FreeThemeExtras.colors.muted, style = MaterialTheme.typography.labelLarge)
                RollingText(Money.format(overview.spent), overview.spent, MaterialTheme.typography.displaySmall)
                overview.spentChangePercent?.let { pct ->
                    val up = pct > 0
                    Text(
                        "${if (up) "↑" else "↓"} ${kotlin.math.abs(pct)}% vs ${month.minusMonths(1).month.getDisplayName(TextStyle.SHORT, Locale.getDefault())}",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (up) FreeThemeExtras.colors.negative else FreeThemeExtras.colors.positive,
                    )
                }
                Spacer(Modifier.height(16.dp))
                Row(Modifier.fillMaxWidth()) {
                    Stat("Earned", overview.earned, Modifier.weight(1f), FreeThemeExtras.colors.positive)
                    Stat(
                        "Saved", overview.saved, Modifier.weight(1f),
                        if (overview.saved >= 0) MaterialTheme.colorScheme.onSurface else FreeThemeExtras.colors.negative,
                    )
                }
            }
        }

        if (d.expenses.isEmpty()) {
            item {
                EmptyState(
                    Icons.AutoMirrored.Rounded.ReceiptLong,
                    "No expenses yet",
                    "Tap + to add your first one. Charts fill in as you go.",
                )
            }
            return@LazyColumn
        }

        item { SectionHeader("By category", Modifier.padding(horizontal = 20.dp).padding(top = 16.dp)) }
        item {
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Period.entries.forEach { p -> Pill(p.label, p == period, onClick = { period = p }) }
            }
        }
        item {
            CategoryBreakdown(d, byCategory) { categoryId ->
                onSeeAll(range.toFilter().copy(categoryIds = setOf(categoryId)))
            }
        }

        item { SectionHeader("Last 6 months", Modifier.padding(horizontal = 20.dp).padding(top = 16.dp)) }
        item {
            FreeCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
                TrendBars(
                    labels = trend.map { it.month.month.getDisplayName(TextStyle.NARROW, Locale.getDefault()) },
                    values = trend.map { it.spent },
                    highlight = trend.lastIndex,
                    onClick = { vm.month.value = trend[it].month },
                )
            }
        }

        if (d.groups.isNotEmpty()) {
            item { SectionHeader("Groups · ${period.label.lowercase()}", Modifier.padding(horizontal = 20.dp).padding(top = 16.dp)) }
            items(d.groups, key = { "g" + it.id }) { g ->
                val list = d.expenses.filter { g.matches(it) }
                val total = Stats.spent(list, range)
                LineItem(g.name, total, onClick = {
                    onSeeAll(range.toFilter().copy(categoryIds = g.categoryIds, tags = g.tags))
                })
            }
        }

        if (top.isNotEmpty()) {
            item { SectionHeader("Top merchants", Modifier.padding(horizontal = 20.dp).padding(top = 16.dp)) }
            val max = top.first().amount
            items(top, key = { "m" + it.key }) { m ->
                Column(
                    Modifier.fillMaxWidth()
                        .clickable { onSeeAll(range.toFilter().copy(query = m.key)) }
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(m.key, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(Money.format(m.amount), style = MaterialTheme.typography.titleSmall.merge(TabularNumbers))
                    }
                    Spacer(Modifier.height(6.dp))
                    MeterBar(m.amount.toFloat() / max, MaterialTheme.colorScheme.primary)
                }
            }
        }

        if (biggest.isNotEmpty()) {
            item { SectionHeader("Biggest expenses", Modifier.padding(horizontal = 20.dp).padding(top = 16.dp)) }
            items(biggest, key = { "b" + it.id }) { e -> ExpenseRow(e, d, onClick = { onOpen(e.id) }) }
        }
    }
}

@Composable
private fun Stat(label: String, value: Long, modifier: Modifier, color: Color) {
    Column(modifier) {
        Text(label, color = FreeThemeExtras.colors.muted, style = MaterialTheme.typography.labelLarge)
        RollingText(Money.format(value), value, MaterialTheme.typography.titleLarge, color = color)
    }
}

@Composable
fun MonthSwitcher(month: YearMonth, onChange: (YearMonth) -> Unit) {
    val now = YearMonth.now()
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = { onChange(month.minusMonths(1)) }) { Icon(Icons.Rounded.ChevronLeft, "Previous month") }
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            Text(monthLabel(month), style = MaterialTheme.typography.titleMedium)
        }
        IconButton(onClick = { onChange(month.plusMonths(1)) }, enabled = month < now) {
            Icon(Icons.Rounded.ChevronRight, "Next month")
        }
    }
}

@Composable
private fun CategoryBreakdown(
    d: ExpensesData,
    amounts: List<com.freethisapp.expenses.core.logic.Amount<String>>,
    onCategory: (String) -> Unit,
) {
    if (amounts.isEmpty()) {
        MutedText("Nothing spent in this period.", Modifier.padding(20.dp))
        return
    }
    val total = amounts.sumOf { it.amount }
    val slices = amounts.map { Slice(d.category(it.key)?.name ?: "Other", it.amount, colorFor(d.category(it.key))) }
    var showAll by rememberSaveable { mutableStateOf(false) }
    FreeCard(Modifier.padding(horizontal = 20.dp, vertical = 12.dp).fillMaxWidth()) {
        Donut(slices, Modifier.fillMaxWidth().height(180.dp)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Total", style = MaterialTheme.typography.labelMedium, color = FreeThemeExtras.colors.muted)
                RollingText(Money.compact(total), total, MaterialTheme.typography.titleLarge)
            }
        }
        Spacer(Modifier.height(16.dp))
        val shown = if (showAll) amounts else amounts.take(5)
        shown.forEach { a ->
            val c = d.category(a.key)
            Row(
                Modifier.fillMaxWidth().clickable { onCategory(a.key) }.padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LegendDot(colorFor(c))
                Text(c?.name ?: "Other", Modifier.weight(1f))
                Text(
                    "${Math.round(a.amount * 100.0 / total)}%",
                    color = FreeThemeExtras.colors.muted,
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    Money.format(a.amount),
                    style = MaterialTheme.typography.titleSmall.merge(TabularNumbers),
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }
        if (amounts.size > 5) {
            TextButton(onClick = { showAll = !showAll }) { Text(if (showAll) "Show less" else "Show all ${amounts.size}") }
        }
    }
}

@Composable
fun LineItem(title: String, amount: Long, onClick: () -> Unit, subtitle: String? = null) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title)
            if (subtitle != null) MutedText(subtitle)
        }
        Text(Money.format(amount), style = MaterialTheme.typography.titleSmall.merge(TabularNumbers))
        Icon(Icons.Rounded.ChevronRight, null, tint = FreeThemeExtras.colors.muted, modifier = Modifier.size(20.dp))
    }
}
