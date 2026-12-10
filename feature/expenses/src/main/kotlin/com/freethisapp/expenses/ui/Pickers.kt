package com.freethisapp.expenses.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.freethisapp.core.designsystem.IconBadge
import com.freethisapp.core.designsystem.Pill
import com.freethisapp.core.designsystem.SectionHeader
import com.freethisapp.expenses.core.logic.ExpenseFilter
import com.freethisapp.expenses.core.logic.Money
import com.freethisapp.expenses.core.model.Category
import com.freethisapp.expenses.core.model.CategoryKind
import com.freethisapp.expenses.core.model.EntryType
import java.time.LocalDate
import java.time.YearMonth

/** Bottom sheet listing categories of one kind as icon tiles. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CategorySheet(
    categories: Collection<Category>,
    kind: CategoryKind?,
    onPick: (Category) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(horizontal = 20.dp).navigationBarsPadding().padding(bottom = 16.dp)) {
            Text("Category", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(16.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                categories.filter { kind == null || it.kind == kind }.sortedBy { it.name }.forEach { c ->
                    Column(
                        Modifier.width(76.dp).clickable { onPick(c) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        IconBadge(iconFor(c), colorFor(c), size = 48.dp)
                        Spacer(Modifier.height(6.dp))
                        Text(c.name, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                }
            }
        }
    }
}

/** Asks for one or more tags, comma or space separated. */
@Composable
fun TagDialog(title: String, onDone: (Set<String>) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(text, { text = it }, singleLine = true, placeholder = { Text("goa, work") })
        },
        confirmButton = { TextButton(onClick = { onDone(parseTags(text)) }) { Text("Add") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

fun parseTags(text: String): Set<String> =
    text.split(',', ' ', '#').map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()

private enum class DatePreset(val label: String) { Any("Any time"), ThisMonth("This month"), LastMonth("Last month"), Quarter("3 months"), Year("This year") }

private fun DatePreset.days(): Pair<Long?, Long?> {
    val now = YearMonth.now()
    return when (this) {
        DatePreset.Any -> null to null
        DatePreset.ThisMonth -> now.atDay(1).toEpochDay() to now.atEndOfMonth().toEpochDay()
        DatePreset.LastMonth -> now.minusMonths(1).let { it.atDay(1).toEpochDay() to it.atEndOfMonth().toEpochDay() }
        DatePreset.Quarter -> now.minusMonths(2).atDay(1).toEpochDay() to now.atEndOfMonth().toEpochDay()
        DatePreset.Year -> LocalDate.of(now.year, 1, 1).toEpochDay() to LocalDate.of(now.year, 12, 31).toEpochDay()
    }
}

/** All list filters in one sheet. Changes apply live; the sheet only needs closing. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FilterSheet(
    filter: ExpenseFilter,
    data: ExpensesData,
    onChange: (ExpenseFilter) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding().padding(bottom = 16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Filters", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                TextButton(onClick = { onChange(ExpenseFilter(query = filter.query)) }) { Text("Clear") }
            }

            SectionHeader("When")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DatePreset.entries.forEach { p ->
                    val (from, to) = p.days()
                    Pill(p.label, filter.fromDay == from && filter.toDay == to, onClick = {
                        onChange(filter.copy(fromDay = from, toDay = to))
                    })
                }
            }

            SectionHeader("Type")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                EntryType.entries.forEach { t ->
                    Pill(t.label(), t in filter.types, onClick = { onChange(filter.copy(types = filter.types.toggle(t))) })
                }
            }

            SectionHeader("Category")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                data.categories.values.sortedBy { it.name }.forEach { c ->
                    Pill(c.name, c.id in filter.categoryIds, accent = colorFor(c), leading = iconFor(c), onClick = {
                        onChange(filter.copy(categoryIds = filter.categoryIds.toggle(c.id)))
                    })
                }
            }

            if (data.allTags.isNotEmpty()) {
                SectionHeader("Tags")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    data.allTags.forEach { t ->
                        Pill("#$t", t in filter.tags, onClick = { onChange(filter.copy(tags = filter.tags.toggle(t))) })
                    }
                }
            }

            if (data.memberNames.size > 1) {
                SectionHeader("People")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    data.memberNames.forEach { u ->
                        Pill(if (u == data.me) "$u (you)" else u, u in filter.users, onClick = {
                            onChange(filter.copy(users = filter.users.toggle(u)))
                        })
                    }
                }
            }

            SectionHeader("Amount")
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                var min by remember { mutableStateOf(filter.minAmount?.let(Money::toInput).orEmpty()) }
                var max by remember { mutableStateOf(filter.maxAmount?.let(Money::toInput).orEmpty()) }
                OutlinedTextField(
                    min, { min = it; onChange(filter.copy(minAmount = Money.parse(it))) },
                    Modifier.weight(1f), label = { Text("Min ₹") }, singleLine = true,
                    keyboardOptions = numberKeyboard,
                )
                OutlinedTextField(
                    max, { max = it; onChange(filter.copy(maxAmount = Money.parse(it))) },
                    Modifier.weight(1f), label = { Text("Max ₹") }, singleLine = true,
                    keyboardOptions = numberKeyboard,
                )
            }
            Spacer(Modifier.height(20.dp))
            Button(onClick = onDismiss, Modifier.fillMaxWidth().height(48.dp), shape = MaterialTheme.shapes.small) { Text("Done") }
        }
    }
}

val numberKeyboard = androidx.compose.foundation.text.KeyboardOptions(
    keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal,
)

fun EntryType.label(): String = when (this) {
    EntryType.EXPENSE -> "Expense"
    EntryType.INCOME -> "Income"
    EntryType.REFUND -> "Refund"
}

fun <T> Set<T>.toggle(item: T): Set<T> = if (item in this) this - item else this + item
