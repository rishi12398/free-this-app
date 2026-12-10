package com.freethisapp.expenses.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Toll
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.freethisapp.core.designsystem.FreeThemeExtras
import com.freethisapp.core.designsystem.IconBadge
import com.freethisapp.core.designsystem.TabularNumbers
import com.freethisapp.expenses.core.logic.Money
import com.freethisapp.expenses.core.model.Category
import com.freethisapp.expenses.core.model.EntryType
import com.freethisapp.expenses.core.model.Expense
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** Icon keys stored on categories, and the picker's order. */
val CategoryIcons: Map<String, ImageVector> = linkedMapOf(
    "restaurant" to Icons.Rounded.Restaurant,
    "cart" to Icons.Rounded.ShoppingCart,
    "home" to Icons.Rounded.Home,
    "bolt" to Icons.Rounded.Bolt,
    "flight" to Icons.Rounded.Flight,
    "car" to Icons.Rounded.DirectionsCar,
    "bag" to Icons.Rounded.ShoppingBag,
    "health" to Icons.Rounded.Favorite,
    "movie" to Icons.Rounded.Movie,
    "school" to Icons.Rounded.School,
    "bank" to Icons.Rounded.AccountBalance,
    "trend" to Icons.AutoMirrored.Rounded.TrendingUp,
    "gift" to Icons.Rounded.CardGiftcard,
    "wallet" to Icons.Rounded.AccountBalanceWallet,
    "coins" to Icons.Rounded.Toll,
    "savings" to Icons.Rounded.Savings,
    "cafe" to Icons.Rounded.LocalCafe,
    "pets" to Icons.Rounded.Pets,
    "games" to Icons.Rounded.SportsEsports,
    "dots" to Icons.Rounded.MoreHoriz,
)

/** Accent choices for custom categories. */
val CategoryColors: List<Long> = listOf(
    0xFF5B4CF0, 0xFFFF7A59, 0xFF2EB67D, 0xFF5B7CFA, 0xFFF5B400, 0xFF00A3C4,
    0xFFE0559A, 0xFFE5484D, 0xFF8E6CEF, 0xFF3E9C8F, 0xFF9C6644, 0xFF7A8BA6,
)

fun iconFor(category: Category?): ImageVector = CategoryIcons[category?.icon] ?: Icons.Rounded.MoreHoriz
fun colorFor(category: Category?): Color = Color(category?.color ?: 0xFF9AA0A6)

private val dayFormat = DateTimeFormatter.ofPattern("EEE, d MMM", Locale.getDefault())
private val dayYearFormat = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault())

fun dayLabel(epochDay: Long, today: LocalDate = LocalDate.now()): String {
    val d = LocalDate.ofEpochDay(epochDay)
    return when {
        d == today -> "Today"
        d == today.minusDays(1) -> "Yesterday"
        d.year == today.year -> d.format(dayFormat)
        else -> d.format(dayYearFormat)
    }
}

fun monthLabel(ym: java.time.YearMonth): String {
    val name = ym.month.getDisplayName(TextStyle.FULL, Locale.getDefault())
    return if (ym.year == LocalDate.now().year) name else "$name ${ym.year}"
}

/** Amount with sign and colour: income and refunds in green, spend in the normal text colour. */
@Composable
fun SignedAmount(e: Expense, modifier: Modifier = Modifier) {
    val positive = e.type != EntryType.EXPENSE
    Text(
        (if (positive) "+" else "") + Money.format(e.amount),
        modifier = modifier,
        style = MaterialTheme.typography.titleSmall.merge(TabularNumbers),
        color = if (positive) FreeThemeExtras.colors.positive else MaterialTheme.colorScheme.onSurface,
    )
}

/** One line in a list: category badge, merchant, details, amount. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ExpenseRow(
    e: Expense,
    data: ExpensesData,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    val category = data.category(e.categories.firstOrNull()?.categoryId)
    val clickModifier = if (onLongClick != null) {
        Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)
    } else {
        Modifier.clickable(onClick = onClick)
    }
    Row(
        modifier
            .fillMaxWidth()
            .then(clickModifier)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (selected) {
            IconBadge(Icons.Rounded.CheckCircle, MaterialTheme.colorScheme.primary)
        } else if (e.type == EntryType.REFUND) {
            IconBadge(Icons.AutoMirrored.Rounded.Undo, FreeThemeExtras.colors.positive)
        } else {
            IconBadge(iconFor(category), colorFor(category))
        }
        Column(Modifier.weight(1f)) {
            Text(
                e.merchant.ifBlank { category?.name ?: "Untitled" },
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                subtitle(e, data),
                style = MaterialTheme.typography.bodySmall,
                color = FreeThemeExtras.colors.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        SignedAmount(e)
    }
}

private fun subtitle(e: Expense, data: ExpensesData): String = buildList {
    add(
        if (e.categories.size > 1) "${e.categories.size} categories"
        else data.category(e.categories.firstOrNull()?.categoryId)?.name ?: "Other",
    )
    val others = e.users - data.me
    if (others.isNotEmpty()) {
        add(if (e.paidBy == data.me) "with ${others.joinToString()}" else "paid by ${e.paidBy}")
    }
    if (e.tags.isNotEmpty()) add(e.tags.joinToString(" ") { "#$it" })
}.joinToString(" · ")

@Composable
fun MutedText(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier = modifier, style = MaterialTheme.typography.bodySmall, color = FreeThemeExtras.colors.muted)
}

@Composable
fun SmallIcon(icon: ImageVector, tint: Color = FreeThemeExtras.colors.muted) {
    Icon(icon, null, tint = tint, modifier = Modifier.padding(end = 2.dp))
}
