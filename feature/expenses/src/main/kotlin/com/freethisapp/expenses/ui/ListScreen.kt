package com.freethisapp.expenses.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sell
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.freethisapp.core.designsystem.EmptyState
import com.freethisapp.core.designsystem.FreeThemeExtras
import com.freethisapp.core.designsystem.Motion
import com.freethisapp.core.designsystem.Pill
import com.freethisapp.core.designsystem.TabularNumbers
import com.freethisapp.core.designsystem.TopBar
import com.freethisapp.expenses.core.logic.Money
import com.freethisapp.expenses.core.logic.Stats
import com.freethisapp.expenses.core.logic.DayRange

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ListScreen(vm: ExpensesViewModel, onBack: () -> Unit, onOpen: (String) -> Unit) {
    val data by vm.data.collectAsState()
    val filter by vm.filter.collectAsState()
    val d = data ?: return
    var selected by remember { mutableStateOf(setOf<String>()) }
    var showFilters by remember { mutableStateOf(false) }
    var bulkCategory by remember { mutableStateOf(false) }
    var bulkTag by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    val visible = d.expenses.filter(filter::matches)
    val byDay = visible.groupBy { it.date }
    val selecting = selected.isNotEmpty()
    BackHandler(enabled = selecting) { selected = emptySet() }

    Column(Modifier.fillMaxSize()) {
        AnimatedContent(selecting, transitionSpec = { Motion.tabSwitch() }, label = "listTop") { sel ->
            if (sel) {
                TopBar("${selected.size} selected", onBack = { selected = emptySet() }) {
                    IconButton(onClick = { bulkCategory = true }) { Icon(Icons.Rounded.Category, "Set category") }
                    IconButton(onClick = { bulkTag = true }) { Icon(Icons.Rounded.Sell, "Add tags") }
                    IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Rounded.DeleteOutline, "Delete") }
                }
            } else {
                TopBar("All expenses", onBack = onBack) {
                    BadgedBox(badge = { if (filter.activeCount > 0) Badge { Text("${filter.activeCount}") } }) {
                        IconButton(onClick = { showFilters = true }) { Icon(Icons.Rounded.FilterList, "Filters") }
                    }
                }
            }
        }

        TextField(
            value = filter.query,
            onValueChange = { vm.filter.value = filter.copy(query = it) },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
            placeholder = { Text("Search merchant, note or amount") },
            leadingIcon = { Icon(Icons.Rounded.Search, null) },
            trailingIcon = {
                if (filter.query.isNotEmpty()) {
                    IconButton(onClick = { vm.filter.value = filter.copy(query = "") }) { Icon(Icons.Rounded.Close, "Clear") }
                }
            },
            singleLine = true,
            shape = MaterialTheme.shapes.small,
            colors = TextFieldDefaults.colors(
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            ),
        )

        AnimatedVisibility(
            !filter.isEmpty,
            enter = expandVertically(Motion.base()) + fadeIn(Motion.base()),
            exit = shrinkVertically(Motion.fast()) + fadeOut(Motion.fast()),
        ) {
            val spent = Stats.spent(visible, DayRange.ALL)
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "${visible.size} ${if (visible.size == 1) "entry" else "entries"} · ${Money.format(spent)} spent",
                    style = MaterialTheme.typography.labelLarge.merge(TabularNumbers),
                    color = FreeThemeExtras.colors.muted,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { vm.filter.value = com.freethisapp.expenses.core.logic.ExpenseFilter() }) { Text("Clear") }
            }
        }
        ActiveFilterPills(d, filter, onChange = { vm.filter.value = it })

        if (visible.isEmpty()) {
            EmptyState(
                Icons.Rounded.SearchOff,
                if (filter.isEmpty) "Nothing here yet" else "No matches",
                if (filter.isEmpty) "Tap + to add an expense." else "Try a different search or clear the filters.",
            )
            return@Column
        }

        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
            byDay.forEach { (day, entries) ->
                stickyHeader(key = "day$day") {
                    Row(
                        Modifier.fillMaxWidth()
                            .background(MaterialTheme.colorScheme.background)
                            .padding(horizontal = 20.dp),
                    ) {
                        DayHeader(day, Stats.spent(entries, DayRange.ALL))
                    }
                }
                items(entries, key = { it.id }) { e ->
                    ExpenseRow(
                        e, d,
                        modifier = Modifier.animateItem(),
                        selected = e.id in selected,
                        onClick = { if (selecting) selected = selected.toggle(e.id) else onOpen(e.id) },
                        onLongClick = { selected = selected.toggle(e.id) },
                    )
                }
            }
        }
    }

    if (showFilters) FilterSheet(filter, d, onChange = { vm.filter.value = it }, onDismiss = { showFilters = false })
    if (bulkCategory) {
        CategorySheet(d.categories.values, kind = null, onPick = {
            vm.setCategory(selected, it.id); selected = emptySet(); bulkCategory = false
        }, onDismiss = { bulkCategory = false })
    }
    if (bulkTag) {
        TagDialog("Add tags to ${selected.size}", onDone = { tags ->
            if (tags.isNotEmpty()) vm.addTags(selected, tags)
            selected = emptySet(); bulkTag = false
        }, onDismiss = { bulkTag = false })
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete ${selected.size}?") },
            text = { Text("Shared entries are also removed from the other person's phone on the next sync.") },
            confirmButton = {
                TextButton(onClick = { vm.delete(selected); selected = emptySet(); confirmDelete = false }) {
                    Text("Delete", color = FreeThemeExtras.colors.negative)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun DayHeader(day: Long, spent: Long) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 14.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(dayLabel(day), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
        if (spent > 0) {
            Text(
                Money.format(spent),
                style = MaterialTheme.typography.labelLarge.merge(TabularNumbers),
                color = FreeThemeExtras.colors.muted,
            )
        }
    }
}

/** Removable pills for whatever is filtered, so the active filters are always visible. */
@Composable
private fun ActiveFilterPills(
    d: ExpensesData,
    filter: com.freethisapp.expenses.core.logic.ExpenseFilter,
    onChange: (com.freethisapp.expenses.core.logic.ExpenseFilter) -> Unit,
) {
    val pills = buildList<Pair<String, () -> Unit>> {
        filter.categoryIds.forEach { id -> add((d.category(id)?.name ?: "Other") to { onChange(filter.copy(categoryIds = filter.categoryIds - id)) }) }
        filter.tags.forEach { t -> add("#$t" to { onChange(filter.copy(tags = filter.tags - t)) }) }
        filter.users.forEach { u -> add(u to { onChange(filter.copy(users = filter.users - u)) }) }
        filter.types.forEach { t -> add(t.label() to { onChange(filter.copy(types = filter.types - t)) }) }
        if (filter.fromDay != null || filter.toDay != null) {
            val label = listOfNotNull(filter.fromDay?.let(::dayLabel), filter.toDay?.let(::dayLabel)).joinToString(" – ")
            add(label to { onChange(filter.copy(fromDay = null, toDay = null)) })
        }
        if (filter.minAmount != null || filter.maxAmount != null) {
            val label = listOfNotNull(filter.minAmount?.let { "≥ " + Money.format(it) }, filter.maxAmount?.let { "≤ " + Money.format(it) }).joinToString(" ")
            add(label to { onChange(filter.copy(minAmount = null, maxAmount = null)) })
        }
    }
    if (pills.isEmpty()) return
    LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(pills, key = { it.first }) { (label, remove) ->
            Pill(label, selected = true, onClick = remove, leading = Icons.Rounded.Close)
        }
    }
}
