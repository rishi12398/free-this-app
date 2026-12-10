package com.freethisapp.expenses.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Rule
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.freethisapp.core.designsystem.FreeThemeExtras
import com.freethisapp.core.designsystem.IconBadge
import com.freethisapp.core.designsystem.Pill
import com.freethisapp.core.designsystem.SectionHeader
import com.freethisapp.core.designsystem.TopBar
import com.freethisapp.expenses.core.logic.DayRange
import com.freethisapp.expenses.core.logic.DefaultCategories
import com.freethisapp.expenses.core.logic.Money
import com.freethisapp.expenses.core.logic.Stats
import com.freethisapp.expenses.core.logic.UserNames
import com.freethisapp.expenses.core.logic.matches
import com.freethisapp.expenses.core.model.Category
import com.freethisapp.expenses.core.model.CategoryKind
import com.freethisapp.expenses.core.model.Rule
import com.freethisapp.expenses.core.model.SavedGroup
import java.util.UUID

@Composable
fun ManageScreen(vm: ExpensesViewModel, onBack: () -> Unit, onNavigate: (String) -> Unit) {
    val data by vm.data.collectAsState()
    val d = data ?: return
    LazyColumn(Modifier.fillMaxSize()) {
        item { TopBar("Manage", onBack = onBack) }
        item { NavRow(Icons.Rounded.Category, "Categories", "${d.categories.size} categories") { onNavigate(Routes.CATEGORIES) } }
        item { NavRow(Icons.Rounded.Rule, "Rules", "${d.rules.size} auto-categorise rules") { onNavigate(Routes.RULES) } }
        item { NavRow(Icons.Rounded.Folder, "Groups", "Saved tag and category filters") { onNavigate(Routes.GROUPS) } }
        item { NavRow(Icons.Rounded.Groups, "Family members", "${d.members.size} people") { onNavigate(Routes.MEMBERS) } }
        item { NavRow(Icons.Rounded.Sync, "Sync with family", "Over your home Wi-Fi") { onNavigate(Routes.SYNC) } }
        item {
            Text(
                "Signed in as ${d.me}",
                style = MaterialTheme.typography.bodySmall,
                color = FreeThemeExtras.colors.muted,
                modifier = Modifier.padding(20.dp),
            )
        }
    }
}

@Composable
private fun NavRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBadge(icon, MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            MutedText(subtitle)
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = FreeThemeExtras.colors.muted)
    }
}

/** Screen scaffold with a top bar and an add button. */
@Composable
private fun ListPage(title: String, onBack: () -> Unit, onAdd: (() -> Unit)?, content: @Composable () -> Unit) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { TopBar(title, onBack = onBack) },
        floatingActionButton = {
            if (onAdd != null) {
                FloatingActionButton(
                    onClick = onAdd,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = MaterialTheme.shapes.large,
                ) { Icon(Icons.Rounded.Add, "Add") }
            }
        },
    ) { padding -> Box(Modifier.padding(padding)) { content() } }
}

// Categories

@Composable
fun CategoriesScreen(vm: ExpensesViewModel, onBack: () -> Unit) {
    val data by vm.data.collectAsState()
    val d = data ?: return
    var editing by remember { mutableStateOf<Category?>(null) }
    ListPage("Categories", onBack, onAdd = {
        editing = Category("c-" + UUID.randomUUID().toString().take(8), "", "dots", CategoryColors.first())
    }) {
        LazyColumn(contentPadding = PaddingValues(bottom = 96.dp)) {
            CategoryKind.entries.forEach { kind ->
                item(key = kind.name) {
                    SectionHeader(if (kind == CategoryKind.EXPENSE) "Spending" else "Income", Modifier.padding(horizontal = 20.dp))
                }
                items(d.categories.values.filter { it.kind == kind }.sortedBy { it.name }, key = { it.id }) { c ->
                    Row(
                        Modifier.fillMaxWidth().clickable { editing = c }.padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconBadge(iconFor(c), colorFor(c))
                        Spacer(Modifier.width(14.dp))
                        Text(c.name, Modifier.weight(1f))
                    }
                }
            }
        }
    }
    editing?.let { c ->
        CategoryDialog(
            initial = c,
            isNew = c.id !in d.categories,
            onSave = { vm.saveCategory(it); editing = null },
            onDelete = if (c.id in d.categories && c.id != DefaultCategories.UNCATEGORISED) {
                { vm.deleteCategory(c); editing = null }
            } else null,
            onDismiss = { editing = null },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryDialog(
    initial: Category,
    isNew: Boolean,
    onSave: (Category) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    var c by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isNew) "New category" else "Edit category") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(iconFor(c), colorFor(c), size = 48.dp)
                    Spacer(Modifier.width(12.dp))
                    OutlinedTextField(c.name, { c = c.copy(name = it.take(24)) }, singleLine = true, placeholder = { Text("Name") })
                }
                if (isNew) {
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pill("Spending", c.kind == CategoryKind.EXPENSE, onClick = { c = c.copy(kind = CategoryKind.EXPENSE) })
                        Pill("Income", c.kind == CategoryKind.INCOME, onClick = { c = c.copy(kind = CategoryKind.INCOME) })
                    }
                }
                SectionHeader("Icon")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    CategoryIcons.forEach { (key, icon) ->
                        val selected = key == c.icon
                        Box(
                            Modifier.size(40.dp).clip(CircleShape)
                                .background(if (selected) colorFor(c).copy(alpha = 0.18f) else Color.Transparent)
                                .clickable { c = c.copy(icon = key) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(icon, null, tint = if (selected) colorFor(c) else FreeThemeExtras.colors.muted)
                        }
                    }
                }
                SectionHeader("Colour")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CategoryColors.forEach { color ->
                        Box(
                            Modifier.size(32.dp).clip(CircleShape).background(Color(color))
                                .then(
                                    if (color == c.color) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    else Modifier,
                                )
                                .clickable { c = c.copy(color = color) },
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(c) }, enabled = c.name.isNotBlank()) { Text("Save") } },
        dismissButton = {
            Row {
                if (onDelete != null) TextButton(onClick = onDelete) { Text("Delete", color = FreeThemeExtras.colors.negative) }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}

// Rules

@Composable
fun RulesScreen(vm: ExpensesViewModel, onBack: () -> Unit) {
    val data by vm.data.collectAsState()
    val d = data ?: return
    var adding by remember { mutableStateOf(false) }
    ListPage("Rules", onBack, onAdd = { adding = true }) {
        LazyColumn(contentPadding = PaddingValues(bottom = 96.dp)) {
            item {
                MutedText(
                    "When a merchant name contains the text, new entries get the category and tags. The first matching rule wins.",
                    Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
            }
            if (d.rules.isEmpty()) item { MutedText("No rules yet. Fixing a category on an entry also offers to make one.", Modifier.padding(20.dp)) }
            items(d.rules, key = { it.id }) { r ->
                val c = d.category(r.categoryId)
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(iconFor(c), colorFor(c))
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("“${r.contains}”")
                        MutedText(listOfNotNull(c?.name, r.tags.takeIf { it.isNotEmpty() }?.joinToString(" ") { "#$it" }).joinToString(" · "))
                    }
                    IconButton(onClick = { vm.deleteRule(r.id) }) { Icon(Icons.Rounded.DeleteOutline, "Delete rule") }
                }
            }
        }
    }
    if (adding) {
        var text by remember { mutableStateOf("") }
        var categoryId by remember { mutableStateOf<String?>(null) }
        var tags by remember { mutableStateOf("") }
        var picking by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { adding = false },
            title = { Text("New rule") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(text, { text = it }, label = { Text("Merchant contains") }, singleLine = true)
                    val c = d.category(categoryId)
                    Row(
                        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable { picking = true }.padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconBadge(iconFor(c), colorFor(c), size = 36.dp)
                        Spacer(Modifier.width(12.dp))
                        Text(c?.name ?: "Pick a category")
                    }
                    OutlinedTextField(tags, { tags = it }, label = { Text("Tags (optional)") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(
                    enabled = text.isNotBlank() && (categoryId != null || tags.isNotBlank()),
                    onClick = {
                        vm.saveRule(Rule(UUID.randomUUID().toString(), text.trim().lowercase(), categoryId, parseTags(tags), System.currentTimeMillis()))
                        adding = false
                    },
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { adding = false }) { Text("Cancel") } },
        )
        if (picking) CategorySheet(d.categories.values, null, onPick = { categoryId = it.id; picking = false }, onDismiss = { picking = false })
    }
}

// Groups

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GroupsScreen(vm: ExpensesViewModel, onBack: () -> Unit, onOpen: (SavedGroup) -> Unit) {
    val data by vm.data.collectAsState()
    val d = data ?: return
    var editing by remember { mutableStateOf<SavedGroup?>(null) }
    ListPage("Groups", onBack, onAdd = { editing = SavedGroup(UUID.randomUUID().toString(), "") }) {
        LazyColumn(contentPadding = PaddingValues(bottom = 96.dp)) {
            item {
                MutedText(
                    "A group is a saved filter, like “Goa trip” for #goa. Pick tags, categories or both; with both, an entry needs one of each. Totals show on the overview.",
                    Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
            }
            items(d.groups, key = { it.id }) { g ->
                val total = Stats.spent(d.expenses.filter { g.matches(it) }, DayRange.ALL)
                val what = (g.categoryIds.mapNotNull { d.category(it)?.name } + g.tags.map { "#$it" }).joinToString(", ")
                Row(
                    Modifier.fillMaxWidth().clickable { onOpen(g) }.padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(g.name)
                        MutedText(what)
                    }
                    Text(Money.format(total), style = MaterialTheme.typography.titleSmall)
                    IconButton(onClick = { editing = g }) { Icon(Icons.Rounded.ChevronRight, "Edit") }
                }
            }
        }
    }
    editing?.let { initial ->
        var g by remember(initial) { mutableStateOf(initial) }
        val isNew = d.groups.none { it.id == initial.id }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(if (isNew) "New group" else "Edit group") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    OutlinedTextField(g.name, { g = g.copy(name = it.take(30)) }, singleLine = true, placeholder = { Text("Name, e.g. Goa trip") })
                    if (d.allTags.isNotEmpty()) {
                        SectionHeader("Tags")
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            d.allTags.forEach { t -> Pill("#$t", t in g.tags, onClick = { g = g.copy(tags = g.tags.toggle(t)) }) }
                        }
                    }
                    SectionHeader("Categories")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        d.categories.values.sortedBy { it.name }.forEach { c ->
                            Pill(c.name, c.id in g.categoryIds, accent = colorFor(c), onClick = { g = g.copy(categoryIds = g.categoryIds.toggle(c.id)) })
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = g.name.isNotBlank() && (g.tags.isNotEmpty() || g.categoryIds.isNotEmpty()),
                    onClick = { vm.saveGroup(g.copy(name = g.name.trim())); editing = null },
                ) { Text("Save") }
            },
            dismissButton = {
                Row {
                    if (!isNew) TextButton(onClick = { vm.deleteGroup(g.id); editing = null }) { Text("Delete", color = FreeThemeExtras.colors.negative) }
                    TextButton(onClick = { editing = null }) { Text("Cancel") }
                }
            },
        )
    }
}

// Members

@Composable
fun MembersScreen(vm: ExpensesViewModel, onBack: () -> Unit) {
    val data by vm.data.collectAsState()
    val d = data ?: return
    var adding by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf<String?>(null) }
    ListPage("Family members", onBack, onAdd = { adding = true }) {
        LazyColumn(contentPadding = PaddingValues(bottom = 96.dp)) {
            item {
                MutedText(
                    "Add people by their user name. Someone without the app can still be added; when they install it and pick the same user name, sync links them up.",
                    Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
            }
            items(d.members, key = { it.userName }) { m ->
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(Icons.Rounded.Person, if (m.isMe) MaterialTheme.colorScheme.primary else FreeThemeExtras.colors.muted)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(if (m.isMe) "${m.userName} (you)" else m.userName)
                        MutedText(
                            when {
                                m.isMe -> "This phone"
                                m.deviceId != null -> "Paired phone"
                                else -> "Not paired yet"
                            },
                        )
                    }
                    if (!m.isMe) IconButton(onClick = { removing = m.userName }) { Icon(Icons.Rounded.DeleteOutline, "Remove") }
                }
            }
        }
    }
    if (adding) {
        var name by remember { mutableStateOf("") }
        val problem = UserNames.problem(name) ?: if (UserNames.normalize(name) in d.memberNames) "Already added" else null
        AlertDialog(
            onDismissRequest = { adding = false },
            title = { Text("Add family member") },
            text = {
                OutlinedTextField(
                    name, { name = it.lowercase().filter { c -> !c.isWhitespace() }.take(20) },
                    singleLine = true, placeholder = { Text("Their user name") },
                    supportingText = { if (name.isNotEmpty() && problem != null) Text(problem) },
                    isError = name.isNotEmpty() && problem != null,
                )
            },
            confirmButton = {
                TextButton(enabled = problem == null, onClick = { vm.addMember(UserNames.normalize(name)); adding = false }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { adding = false }) { Text("Cancel") } },
        )
    }
    removing?.let { name ->
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text("Remove $name?") },
            text = { Text("Their entries stay, and their phone is forgotten, so the next sync asks for a code again.") },
            confirmButton = { TextButton(onClick = { vm.removeMember(name); removing = null }) { Text("Remove", color = FreeThemeExtras.colors.negative) } },
            dismissButton = { TextButton(onClick = { removing = null }) { Text("Cancel") } },
        )
    }
}
