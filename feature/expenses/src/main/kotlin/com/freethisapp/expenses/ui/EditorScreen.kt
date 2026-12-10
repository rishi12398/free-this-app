package com.freethisapp.expenses.ui

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.freethisapp.core.designsystem.FreeCard
import com.freethisapp.core.designsystem.FreeThemeExtras
import com.freethisapp.core.designsystem.IconBadge
import com.freethisapp.core.designsystem.Motion
import com.freethisapp.core.designsystem.Pill
import com.freethisapp.core.designsystem.SectionHeader
import com.freethisapp.core.designsystem.TopBar
import com.freethisapp.expenses.core.logic.DefaultCategories
import com.freethisapp.expenses.core.logic.ExpenseFilter
import com.freethisapp.expenses.core.logic.Money
import com.freethisapp.expenses.core.logic.Rules
import com.freethisapp.expenses.core.logic.Splits
import com.freethisapp.expenses.core.model.CategoryKind
import com.freethisapp.expenses.core.model.CategoryShare
import com.freethisapp.expenses.core.model.EntryType
import com.freethisapp.expenses.core.model.Expense
import com.freethisapp.expenses.core.model.UserShare
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.util.UUID

/** Editable copy of an entry. Amounts stay as text until save so typing never fights formatting. */
private class Draft(me: String) {
    var original: Expense? = null
    var type by mutableStateOf(EntryType.EXPENSE)
    var amount by mutableStateOf("")
    var merchant by mutableStateOf("")
    var note by mutableStateOf("")
    var date by mutableStateOf(LocalDate.now().toEpochDay())
    var categoryId by mutableStateOf<String?>(null)
    var categoryPicked by mutableStateOf(false) // set once the person picks, so rules stop guessing
    var splitCategories by mutableStateOf(false)
    val categoryRows = mutableStateListOf<Pair<String, String>>() // category id to amount text
    var paidBy by mutableStateOf(me)
    val forUsers = mutableStateListOf(me)
    var customSplit by mutableStateOf(false)
    val userAmounts = mutableStateMapOf<String, String>()
    var tags by mutableStateOf(setOf<String>())
    var ruleTags by mutableStateOf(setOf<String>()) // tags a rule added, replaced as the merchant changes
    var refundOf by mutableStateOf<String?>(null)
    var receipt by mutableStateOf<String?>(null)

    val total: Long? get() = Money.parse(amount)?.takeIf { it > 0 }

    fun load(e: Expense) {
        original = e
        type = e.type
        amount = Money.toInput(e.amount)
        merchant = e.merchant
        note = e.note
        date = e.date
        categoryPicked = true
        if (e.categories.size > 1) {
            splitCategories = true
            categoryRows.addAll(e.categories.map { it.categoryId to Money.toInput(it.amount) })
        } else {
            categoryId = e.categories.firstOrNull()?.categoryId
        }
        paidBy = e.paidBy
        forUsers.clear()
        forUsers.addAll(if (e.shares.isEmpty()) listOf(e.paidBy) else e.shares.map { it.userName })
        val equal = e.shares.isEmpty() || Splits.equalShares(e.amount, e.shares.map { it.userName }) == e.shares
        customSplit = !equal
        e.shares.forEach { userAmounts[it.userName] = Money.toInput(it.amount) }
        tags = e.tags
        refundOf = e.refundOf
        receipt = e.receipt
    }

    /** Prefills a refund from the entry it reverses. */
    fun loadRefundOf(e: Expense) {
        type = EntryType.REFUND
        refundOf = e.id
        merchant = e.merchant
        categoryId = e.categories.maxByOrNull { it.amount }?.categoryId
        categoryPicked = true
        paidBy = e.paidBy
        forUsers.clear()
        forUsers.addAll(if (e.shares.isEmpty()) listOf(e.paidBy) else e.shares.map { it.userName })
        tags = e.tags
    }

    /** The entry to save, or a short reason it can't be saved yet. */
    fun build(device: String): Result<Expense> {
        val total = total ?: return Result.failure(Exception("Enter an amount"))
        if (type == EntryType.REFUND && refundOf == null) return Result.failure(Exception("Pick the expense this refunds"))

        val categories = if (splitCategories) {
            val rows = categoryRows.map { (id, text) -> CategoryShare(id, Money.parse(text) ?: 0) }.filter { it.amount > 0 }
            if (rows.isEmpty()) return Result.failure(Exception("Add at least one category amount"))
            if (rows.sumOf { it.amount } != total) {
                return Result.failure(Exception("Category amounts add up to ${Money.format(rows.sumOf { it.amount })}, not ${Money.format(total)}"))
            }
            rows.groupBy { it.categoryId }.map { (id, list) -> CategoryShare(id, list.sumOf { it.amount }) }
        } else {
            val fallback = if (type == EntryType.INCOME) "other_income" else DefaultCategories.UNCATEGORISED
            listOf(CategoryShare(categoryId ?: fallback, total))
        }

        val people = forUsers.toList().ifEmpty { listOf(paidBy) }
        val shares = when {
            people == listOf(paidBy) -> emptyList()
            customSplit && people.size > 1 -> {
                val list = people.map { UserShare(it, Money.parse(userAmounts[it].orEmpty()) ?: 0) }
                if (list.sumOf { it.amount } != total) {
                    return Result.failure(Exception("Shares add up to ${Money.format(list.sumOf { it.amount })}, not ${Money.format(total)}"))
                }
                list
            }
            else -> Splits.equalShares(total, people)
        }

        val now = System.currentTimeMillis()
        val base = original
        return Result.success(
            Expense(
                id = base?.id ?: UUID.randomUUID().toString(),
                type = type,
                amount = total,
                date = date,
                merchant = merchant.trim(),
                note = note.trim(),
                categories = categories,
                paidBy = paidBy,
                shares = shares,
                tags = tags,
                refundOf = if (type == EntryType.REFUND) refundOf else null,
                everInvolved = base?.everInvolved ?: emptySet(),
                createdAt = base?.createdAt ?: now,
                updatedAt = now,
                updatedBy = device,
                receipt = receipt,
            ),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    vm: ExpensesViewModel,
    id: String?,
    refundOf: String?,
    onDone: () -> Unit,
    onRefund: (String) -> Unit,
) {
    val data by vm.data.collectAsState()
    val d = data ?: return
    val draft = remember { Draft(d.me) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var loaded by remember { mutableStateOf(id == null && refundOf == null) }
    var error by remember { mutableStateOf<String?>(null) }
    var pickCategoryFor by remember { mutableStateOf<Int?>(null) } // -1 = single category, else split row
    var pickDate by remember { mutableStateOf(false) }
    var pickRefund by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var newTag by remember { mutableStateOf("") }

    LaunchedEffect(id, refundOf) {
        if (id != null) vm.load(id)?.let(draft::load)
        if (refundOf != null) vm.load(refundOf)?.let(draft::loadRefundOf)
        loaded = true
    }
    if (!loaded) return

    val pickReceipt = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) scope.launch { vm.importReceipt(uri)?.let { draft.receipt = it } }
    }

    val kind = if (draft.type == EntryType.INCOME) CategoryKind.INCOME else CategoryKind.EXPENSE
    val editing = draft.original != null

    Column(Modifier.fillMaxSize().imePadding()) {
        TopBar(
            when {
                editing -> "Edit"
                draft.type == EntryType.INCOME -> "New income"
                draft.type == EntryType.REFUND -> "New refund"
                else -> "New expense"
            },
            onBack = onDone,
        ) {
            if (editing) IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Rounded.DeleteOutline, "Delete") }
        }

        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).animateContentSize(Motion.base()),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                EntryType.entries.forEach { t ->
                    Pill(t.label(), draft.type == t, onClick = {
                        if (draft.type != t) {
                            draft.type = t
                            if (t == EntryType.INCOME || draft.categoryId?.let { d.category(it)?.kind } == CategoryKind.INCOME) {
                                draft.categoryId = null
                                draft.categoryPicked = false
                            }
                        }
                    })
                }
            }

            // Amount, large and front and centre.
            TextField(
                value = draft.amount,
                onValueChange = { v -> draft.amount = v.filter { it.isDigit() || it == '.' }.take(12) },
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                textStyle = MaterialTheme.typography.displaySmall,
                prefix = { Text("₹ ", style = MaterialTheme.typography.displaySmall, color = FreeThemeExtras.colors.muted) },
                placeholder = { Text("0", style = MaterialTheme.typography.displaySmall, color = FreeThemeExtras.colors.muted) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                colors = transparentField(),
            )

            OutlinedTextField(
                value = draft.merchant,
                onValueChange = { v ->
                    draft.merchant = v
                    if (!draft.categoryPicked && !draft.splitCategories) {
                        val match = Rules.match(v, d.rules)
                        draft.categoryId = match?.categoryId
                        val newRuleTags = match?.tags.orEmpty()
                        draft.tags = draft.tags - draft.ruleTags + newRuleTags
                        draft.ruleTags = newRuleTags
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(if (draft.type == EntryType.INCOME) "From" else "Merchant or what for") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                shape = MaterialTheme.shapes.small,
            )
            Spacer(Modifier.height(12.dp))

            FieldRow(Icons.Rounded.CalendarToday, dayLabel(draft.date)) { pickDate = true }

            // Refund link
            if (draft.type == EntryType.REFUND) {
                SectionHeader("Refund of")
                val linked = draft.refundOf?.let { rid -> d.expenses.firstOrNull { it.id == rid } }
                if (linked != null) {
                    FreeCard(Modifier.fillMaxWidth(), onClick = { pickRefund = true }, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
                        ExpenseRow(linked, d, onClick = { pickRefund = true })
                    }
                } else {
                    Pill("Pick the original expense", false, onClick = { pickRefund = true }, leading = Icons.AutoMirrored.Rounded.Undo)
                }
            }

            // Category
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionHeader("Category", Modifier.weight(1f))
                if (draft.type != EntryType.INCOME) {
                    Text("Split", style = MaterialTheme.typography.labelLarge, color = FreeThemeExtras.colors.muted)
                    Spacer(Modifier.width(8.dp))
                    Switch(checked = draft.splitCategories, onCheckedChange = { on ->
                        draft.splitCategories = on
                        if (on && draft.categoryRows.isEmpty()) {
                            draft.categoryRows.add((draft.categoryId ?: DefaultCategories.UNCATEGORISED) to draft.amount)
                        }
                    })
                }
            }
            if (!draft.splitCategories) {
                val c = d.category(draft.categoryId)
                FieldRow(
                    iconFor(c), c?.name ?: "Choose a category", tint = colorFor(c),
                    trailing = if (!draft.categoryPicked && c != null) "from a rule" else null,
                ) { pickCategoryFor = -1 }
            } else {
                draft.categoryRows.forEachIndexed { i, (cid, text) ->
                    val c = d.category(cid)
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                        Row(
                            Modifier.weight(1f).clip(MaterialTheme.shapes.small).clickable { pickCategoryFor = i }.padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconBadge(iconFor(c), colorFor(c), size = 32.dp)
                            Spacer(Modifier.width(10.dp))
                            Text(c?.name ?: "Other", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedTextField(
                            text, { v -> draft.categoryRows[i] = cid to v },
                            Modifier.width(120.dp), singleLine = true, prefix = { Text("₹") },
                            keyboardOptions = numberKeyboard, shape = MaterialTheme.shapes.small,
                        )
                        IconButton(onClick = { draft.categoryRows.removeAt(i) }) { Icon(Icons.Rounded.Close, "Remove") }
                    }
                }
                val left = (draft.total ?: 0) - draft.categoryRows.sumOf { Money.parse(it.second) ?: 0 }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = {
                        draft.categoryRows.add(DefaultCategories.UNCATEGORISED to if (left > 0) Money.toInput(left) else "")
                        pickCategoryFor = draft.categoryRows.lastIndex
                    }) { Icon(Icons.Rounded.Add, null); Text("Add category") }
                    Spacer(Modifier.weight(1f))
                    if (left != 0L) MutedText(if (left > 0) "${Money.format(left)} left" else "${Money.format(-left)} over")
                }
            }

            // People
            if (d.memberNames.size > 1 || draft.forUsers.any { it != d.me } || draft.paidBy != d.me) {
                PeopleSection(draft, d)
            } else {
                SectionHeader("People")
                MutedText("Add family members under Family to split expenses with them.")
            }

            // Tags
            SectionHeader("Tags")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                (draft.tags + d.allTags).sorted().distinct().take(30).forEach { t ->
                    Pill("#$t", t in draft.tags, onClick = { draft.tags = draft.tags.toggle(t) })
                }
            }
            OutlinedTextField(
                newTag, { v ->
                    if (v.endsWith(" ") || v.endsWith(",")) {
                        draft.tags = draft.tags + parseTags(v); newTag = ""
                    } else newTag = v
                },
                Modifier.fillMaxWidth().padding(top = 8.dp),
                placeholder = { Text("New tag") }, singleLine = true, shape = MaterialTheme.shapes.small,
                trailingIcon = {
                    if (newTag.isNotBlank()) IconButton(onClick = { draft.tags = draft.tags + parseTags(newTag); newTag = "" }) {
                        Icon(Icons.Rounded.Add, "Add tag")
                    }
                },
            )

            SectionHeader("Note")
            OutlinedTextField(
                draft.note, { draft.note = it }, Modifier.fillMaxWidth(),
                placeholder = { Text("Optional") }, shape = MaterialTheme.shapes.small,
            )

            SectionHeader("Receipt")
            ReceiptField(draft.receipt, onAttach = { pickReceipt.launch(arrayOf("image/*", "application/pdf")) }, onRemove = { draft.receipt = null }, onOpen = { path ->
                val file = File(path)
                val uri = FileProvider.getUriForFile(context, context.packageName + ".receipts", file)
                val mime = if (path.endsWith(".pdf")) "application/pdf" else "image/*"
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
                }
            })

            if (editing && draft.type == EntryType.EXPENSE) {
                Spacer(Modifier.height(12.dp))
                TextButton(onClick = { draft.original?.let { onRefund(it.id) } }) {
                    Icon(Icons.AutoMirrored.Rounded.Undo, null); Spacer(Modifier.width(6.dp)); Text("Add a refund for this")
                }
            }
            Spacer(Modifier.height(24.dp))
        }

        Column(Modifier.padding(horizontal = 20.dp).navigationBarsPadding().padding(bottom = 12.dp)) {
            AnimatedVisibility(error != null, enter = expandVertically(Motion.fast()) + fadeIn(), exit = shrinkVertically(Motion.fast()) + fadeOut()) {
                Text(error.orEmpty(), color = FreeThemeExtras.colors.negative, modifier = Modifier.padding(bottom = 8.dp))
            }
            Button(
                onClick = {
                    draft.build(vm.deviceId).fold(
                        onSuccess = { vm.save(it, draft.original); onDone() },
                        onFailure = { error = it.message },
                    )
                },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = MaterialTheme.shapes.small,
            ) { Text("Save") }
        }
    }

    pickCategoryFor?.let { target ->
        CategorySheet(d.categories.values, kind, onPick = { c ->
            if (target == -1) {
                draft.categoryId = c.id; draft.categoryPicked = true
            } else if (target in draft.categoryRows.indices) {
                draft.categoryRows[target] = c.id to draft.categoryRows[target].second
            }
            pickCategoryFor = null
        }, onDismiss = { pickCategoryFor = null })
    }

    if (pickDate) {
        val state = rememberDatePickerState(initialSelectedDateMillis = draft.date * DAY_MS)
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { draft.date = it / DAY_MS }
                    pickDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text("Cancel") } },
        ) { DatePicker(state) }
    }

    if (pickRefund) RefundPicker(d, onPick = { e -> draft.loadRefundOf(e); pickRefund = false }, onDismiss = { pickRefund = false })

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this entry?") },
            text = { Text("If it's shared, it's also removed from the other person's phone on the next sync.") },
            confirmButton = {
                TextButton(onClick = {
                    draft.original?.let { vm.delete(listOf(it.id)) }
                    confirmDelete = false
                    onDone()
                }) { Text("Delete", color = FreeThemeExtras.colors.negative) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

private const val DAY_MS = 86_400_000L

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PeopleSection(draft: Draft, d: ExpensesData) {
    SectionHeader("Paid by")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        d.memberNames.forEach { u ->
            Pill(if (u == d.me) "You" else u, draft.paidBy == u, onClick = { draft.paidBy = u })
        }
    }
    SectionHeader("For")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        d.memberNames.forEach { u ->
            Pill(if (u == d.me) "You" else u, u in draft.forUsers, onClick = {
                if (u in draft.forUsers) {
                    if (draft.forUsers.size > 1) draft.forUsers.remove(u)
                } else draft.forUsers.add(u)
            })
        }
    }
    AnimatedVisibility(draft.forUsers.size > 1, enter = expandVertically(Motion.base()) + fadeIn(), exit = shrinkVertically(Motion.fast()) + fadeOut()) {
        Column {
            SectionHeader("Split")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill("Equally", !draft.customSplit, onClick = { draft.customSplit = false })
                Pill("Custom amounts", draft.customSplit, onClick = {
                    draft.customSplit = true
                    val total = draft.total ?: 0
                    if (draft.forUsers.none { draft.userAmounts[it] != null }) {
                        Splits.equalShares(total, draft.forUsers.toList()).forEach { draft.userAmounts[it.userName] = Money.toInput(it.amount) }
                    }
                })
            }
            Spacer(Modifier.height(8.dp))
            val total = draft.total ?: 0
            if (!draft.customSplit) {
                Splits.equalShares(total, draft.forUsers.toList()).forEach { s ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Text(if (s.userName == d.me) "You" else s.userName, Modifier.weight(1f))
                        Text(Money.format(s.amount), color = FreeThemeExtras.colors.muted)
                    }
                }
            } else {
                draft.forUsers.forEach { u ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                        Text(if (u == d.me) "You" else u, Modifier.weight(1f))
                        OutlinedTextField(
                            draft.userAmounts[u].orEmpty(), { draft.userAmounts[u] = it },
                            Modifier.width(140.dp), singleLine = true, prefix = { Text("₹") },
                            keyboardOptions = numberKeyboard, shape = MaterialTheme.shapes.small,
                        )
                    }
                }
                val left = total - draft.forUsers.sumOf { Money.parse(draft.userAmounts[it].orEmpty()) ?: 0 }
                if (left != 0L) MutedText(if (left > 0) "${Money.format(left)} left to assign" else "${Money.format(-left)} over")
            }
        }
    }
}

@Composable
private fun FieldRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    tint: Color = MaterialTheme.colorScheme.primary,
    trailing: String? = null,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable(onClick = onClick).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBadge(icon, tint, size = 36.dp)
        Spacer(Modifier.width(12.dp))
        Text(text, Modifier.weight(1f))
        if (trailing != null) MutedText(trailing)
    }
}

@Composable
private fun ReceiptField(path: String?, onAttach: () -> Unit, onRemove: () -> Unit, onOpen: (String) -> Unit) {
    if (path == null) {
        Pill("Attach photo or PDF", false, onClick = onAttach, leading = Icons.Rounded.AttachFile)
        return
    }
    val thumb by produceState<Bitmap?>(null, path) {
        value = if (path.endsWith(".pdf")) null else withContext(Dispatchers.IO) {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            val sample = generateSequence(1) { it * 2 }.first { bounds.outWidth / it <= 400 }
            BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        val bmp = thumb
        if (bmp != null) {
            Image(
                bmp.asImageBitmap(), "Receipt",
                Modifier.size(72.dp).clip(MaterialTheme.shapes.small).clickable { onOpen(path) },
                contentScale = ContentScale.Crop,
            )
        } else {
            IconBadge(Icons.Rounded.Description, MaterialTheme.colorScheme.primary, Modifier.clickable { onOpen(path) }, size = 56.dp)
        }
        Spacer(Modifier.width(12.dp))
        Text("Tap to view", Modifier.weight(1f), color = FreeThemeExtras.colors.muted)
        IconButton(onClick = onRemove) { Icon(Icons.Rounded.Close, "Remove receipt") }
    }
}

@Composable
private fun RefundPicker(d: ExpensesData, onPick: (Expense) -> Unit, onDismiss: () -> Unit) {
    var query by remember { mutableStateOf("") }
    val options = d.expenses.filter { it.type == EntryType.EXPENSE && ExpenseFilter.matchesQuery(it, query) }.take(50)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Which expense was refunded?") },
        text = {
            Column {
                OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), placeholder = { Text("Search") }, singleLine = true)
                Spacer(Modifier.height(8.dp))
                LazyColumn(Modifier.height(320.dp)) {
                    items(options, key = { it.id }) { e -> ExpenseRow(e, d, onClick = { onPick(e) }) }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun transparentField() = TextFieldDefaults.colors(
    focusedContainerColor = Color.Transparent,
    unfocusedContainerColor = Color.Transparent,
    focusedIndicatorColor = Color.Transparent,
    unfocusedIndicatorColor = Color.Transparent,
)

/** Shown after saving when other entries from the same merchant could follow the new category. */
@Composable
fun CorrectionDialog(vm: ExpensesViewModel) {
    val offer by vm.correction.collectAsState()
    val data by vm.data.collectAsState()
    val o = offer ?: return
    val category = data?.category(o.categoryId)?.name ?: "this category"
    var applyAll by remember(o) { mutableStateOf(o.similarIds.isNotEmpty()) }
    var makeRule by remember(o) { mutableStateOf(o.offerRule) }
    AlertDialog(
        onDismissRequest = vm::dismissCorrection,
        title = { Text("Use $category for ${o.merchant}?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (o.similarIds.isNotEmpty()) {
                    CheckRow("Also change ${o.similarIds.size} other ${o.merchant} ${if (o.similarIds.size == 1) "entry" else "entries"}", applyAll) { applyAll = it }
                }
                if (o.offerRule) CheckRow("Do this automatically from now on", makeRule) { makeRule = it }
            }
        },
        confirmButton = { TextButton(onClick = { vm.acceptCorrection(applyAll, makeRule) }) { Text("Apply") } },
        dismissButton = { TextButton(onClick = vm::dismissCorrection) { Text("Not now") } },
    )
}

@Composable
private fun CheckRow(text: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.material3.Checkbox(checked, onChange)
        Text(text)
    }
}
