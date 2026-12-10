package com.freethisapp.expenses.ui

import android.text.format.DateUtils
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.freethisapp.core.designsystem.EmptyState
import com.freethisapp.core.designsystem.FreeCard
import com.freethisapp.core.designsystem.FreeThemeExtras
import com.freethisapp.core.designsystem.Pill
import com.freethisapp.core.designsystem.RollingText
import com.freethisapp.core.designsystem.SectionHeader
import com.freethisapp.core.designsystem.TopBar
import com.freethisapp.expenses.core.logic.ExpenseFilter
import com.freethisapp.expenses.core.logic.Money
import com.freethisapp.expenses.core.logic.Stats

/**
 * Per-person spend. Shows each person's share of the entries on this phone, which are the
 * ones you're part of plus anything you recorded for others.
 */
@Composable
fun FamilyScreen(
    vm: ExpensesViewModel,
    onBack: () -> Unit,
    onUser: (ExpenseFilter) -> Unit,
    onSync: () -> Unit,
    onMembers: () -> Unit,
) {
    val data by vm.data.collectAsState()
    val month by vm.month.collectAsState()
    val d = data ?: return
    var period by rememberSaveable { mutableStateOf(Period.Month) }
    val range = period.range(month)
    val perUser = Stats.perUser(d.expenses, range)
    val (paidForOthers, othersPaidForMe) = Stats.paidFor(d.expenses, range, d.me)
    val max = perUser.maxOfOrNull { it.amount }?.coerceAtLeast(1L) ?: 1L
    val members = d.members.associateBy { it.userName }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
        item {
            TopBar("Family", onBack = onBack) {
                IconButton(onClick = onSync) { Icon(Icons.Rounded.Sync, "Sync with family") }
            }
        }
        if (d.members.size < 2) {
            item {
                EmptyState(
                    Icons.Rounded.Groups,
                    "Just you so far",
                    "Add family members by user name, then pick them on an expense to split it. When they install the app, sync over your home Wi-Fi.",
                )
            }
            item {
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(onClick = onMembers, Modifier.weight(1f), shape = MaterialTheme.shapes.small) {
                        Icon(Icons.Rounded.PersonAdd, null); Spacer(Modifier.width(8.dp)); Text("Add member")
                    }
                    OutlinedButton(onClick = onSync, Modifier.weight(1f), shape = MaterialTheme.shapes.small) {
                        Icon(Icons.Rounded.Sync, null); Spacer(Modifier.width(8.dp)); Text("Sync")
                    }
                }
            }
            return@LazyColumn
        }

        item { MonthSwitcher(month, onChange = { vm.month.value = it }) }
        item {
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Period.entries.forEach { p -> Pill(p.label, p == period, onClick = { period = p }) }
            }
        }
        item { SectionHeader("Each person's share", Modifier.padding(horizontal = 20.dp).padding(top = 12.dp)) }
        if (perUser.isEmpty()) {
            item { MutedText("No shared spending in this period.", Modifier.padding(horizontal = 20.dp)) }
        }
        items(perUser, key = { it.key }) { a ->
            val member = members[a.key]
            FreeCard(
                Modifier.padding(horizontal = 20.dp, vertical = 6.dp).fillMaxWidth(),
                onClick = { onUser(range.toFilter().copy(users = setOf(a.key))) },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (a.key == d.me) "${a.key} (you)" else a.key, style = MaterialTheme.typography.titleMedium)
                        val synced = member?.lastSyncAt
                        MutedText(
                            when {
                                a.key == d.me -> "This phone"
                                synced != null -> "Synced " + DateUtils.getRelativeTimeSpanString(synced)
                                member?.deviceId != null -> "Paired"
                                else -> "Not synced yet"
                            },
                        )
                    }
                    RollingText(Money.format(a.amount), a.amount, MaterialTheme.typography.titleLarge)
                }
                Spacer(Modifier.height(10.dp))
                MeterBar(a.amount.toFloat() / max, MaterialTheme.colorScheme.primary)
            }
        }

        item { SectionHeader("Who paid", Modifier.padding(horizontal = 20.dp).padding(top = 16.dp)) }
        item {
            FreeCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
                Row {
                    Column(Modifier.weight(1f)) {
                        MutedText("You paid for others")
                        Text(Money.format(paidForOthers), style = MaterialTheme.typography.titleMedium)
                    }
                    Column(Modifier.weight(1f)) {
                        MutedText("Others paid for you")
                        Text(Money.format(othersPaidForMe), style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth().padding(20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = onSync, Modifier.weight(1f).height(48.dp), shape = MaterialTheme.shapes.small) {
                    Icon(Icons.Rounded.Sync, null); Spacer(Modifier.width(8.dp)); Text("Sync")
                }
                OutlinedButton(onClick = onMembers, Modifier.weight(1f).height(48.dp), shape = MaterialTheme.shapes.small) {
                    Text("Members")
                }
            }
        }
        item {
            Text(
                "Sync shares only the entries both of you are on. Each phone keeps its own private entries.",
                style = MaterialTheme.typography.bodySmall,
                color = FreeThemeExtras.colors.muted,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
        }
    }
}
