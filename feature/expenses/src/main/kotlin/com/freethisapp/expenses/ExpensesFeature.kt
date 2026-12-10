package com.freethisapp.expenses

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.viewmodel.compose.viewModel
import com.freethisapp.core.designsystem.FreeThemeExtras
import com.freethisapp.core.designsystem.Palette
import com.freethisapp.core.designsystem.RollingText
import com.freethisapp.core.featureapi.FeatureEntry
import com.freethisapp.expenses.core.logic.DayRange
import com.freethisapp.expenses.core.logic.Money
import com.freethisapp.expenses.core.logic.Stats
import com.freethisapp.expenses.ui.ExpensesNav
import com.freethisapp.expenses.ui.ExpensesViewModel
import java.time.YearMonth

object ExpensesFeature : FeatureEntry {
    override val id = "expenses"
    override val title = "Expenses"
    override val icon: ImageVector = Icons.AutoMirrored.Rounded.ReceiptLong
    override val accent: Color = Palette.Accent

    fun init(context: Context) = ExpensesGraph.init(context)

    @Composable
    override fun HomeSummary() {
        val expenses by remember { ExpensesGraph.repository.expenses }.collectAsState(initial = emptyList())
        val spent = Stats.spent(expenses, DayRange.month(YearMonth.now()))
        Column {
            RollingText(Money.format(spent), spent, MaterialTheme.typography.bodyMedium, color = FreeThemeExtras.colors.muted)
        }
    }

    @Composable
    override fun Content(onExit: () -> Unit) {
        val vm: ExpensesViewModel = viewModel()
        ExpensesNav(vm, onExit)
    }
}
