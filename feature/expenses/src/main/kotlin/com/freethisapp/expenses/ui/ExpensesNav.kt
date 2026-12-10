package com.freethisapp.expenses.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.freethisapp.core.designsystem.Motion

enum class Tab(val label: String, val icon: ImageVector) {
    Dashboard("Overview", Icons.Rounded.Dashboard),
    List("Expenses", Icons.AutoMirrored.Rounded.ReceiptLong),
    Family("Family", Icons.Rounded.Groups),
    More("Manage", Icons.Rounded.Tune),
}

/** Routes inside the Expenses vertical. */
object Routes {
    const val TABS = "tabs"
    const val CATEGORIES = "categories"
    const val RULES = "rules"
    const val GROUPS = "groups"
    const val MEMBERS = "members"
    const val SYNC = "sync"
    fun edit(id: String? = null, refundOf: String? = null): String =
        "edit?id=${id.orEmpty()}&refundOf=${refundOf.orEmpty()}"
}

@Composable
fun ExpensesNav(vm: ExpensesViewModel, onExit: () -> Unit) {
    val nav = rememberNavController()
    val data by vm.data.collectAsState()
    var tab by rememberSaveable { mutableStateOf(Tab.Dashboard) }

    if (data == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }

    NavHost(
        nav,
        startDestination = Routes.TABS,
        enterTransition = { Motion.screenEnter() },
        exitTransition = { Motion.screenExit() },
        popEnterTransition = { Motion.screenPopEnter() },
        popExitTransition = { Motion.screenPopExit() },
    ) {
        composable(Routes.TABS) {
            BackHandler { if (tab != Tab.Dashboard) tab = Tab.Dashboard else onExit() }
            Tabs(vm, nav, tab, onTab = { tab = it }, onExit = onExit)
        }
        composable(
            "edit?id={id}&refundOf={refundOf}",
            arguments = listOf(
                navArgument("id") { type = NavType.StringType; defaultValue = "" },
                navArgument("refundOf") { type = NavType.StringType; defaultValue = "" },
            ),
        ) { entry ->
            EditorScreen(
                vm = vm,
                id = entry.arguments?.getString("id").orEmpty().ifEmpty { null },
                refundOf = entry.arguments?.getString("refundOf").orEmpty().ifEmpty { null },
                onDone = { nav.popBackStack() },
                onRefund = { nav.navigate(Routes.edit(refundOf = it)) },
            )
        }
        composable(Routes.CATEGORIES) { CategoriesScreen(vm) { nav.popBackStack() } }
        composable(Routes.RULES) { RulesScreen(vm) { nav.popBackStack() } }
        composable(Routes.GROUPS) {
            GroupsScreen(vm, onBack = { nav.popBackStack() }, onOpen = { group ->
                vm.filter.value = com.freethisapp.expenses.core.logic.ExpenseFilter.forGroup(group)
                tab = Tab.List
                nav.popBackStack(Routes.TABS, inclusive = false)
            })
        }
        composable(Routes.MEMBERS) { MembersScreen(vm) { nav.popBackStack() } }
        composable(Routes.SYNC) { SyncScreen(vm) { nav.popBackStack() } }
    }

    CorrectionDialog(vm)
}

@Composable
private fun Tabs(
    vm: ExpensesViewModel,
    nav: NavHostController,
    tab: Tab,
    onTab: (Tab) -> Unit,
    onExit: () -> Unit,
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.background, tonalElevation = 0.dp) {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = t == tab,
                        onClick = { onTab(t) },
                        icon = { Icon(t.icon, null) },
                        label = { Text(t.label) },
                        colors = NavigationBarItemDefaults.colors(
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                }
            }
        },
        floatingActionButton = {
            AnimatedVisibility(
                visible = tab == Tab.Dashboard || tab == Tab.List,
                enter = scaleIn(Motion.base()),
                exit = scaleOut(Motion.fast()),
            ) {
                FloatingActionButton(
                    onClick = { nav.navigate(Routes.edit()) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = MaterialTheme.shapes.large,
                ) { Icon(Icons.Rounded.Add, "Add expense") }
            }
        },
    ) { padding ->
        AnimatedContent(
            tab,
            modifier = Modifier.padding(bottom = padding.calculateBottomPadding()),
            transitionSpec = { Motion.tabSwitch() },
            label = "tabs",
        ) { t ->
            when (t) {
                Tab.Dashboard -> DashboardScreen(
                    vm,
                    onBack = onExit,
                    onOpen = { nav.navigate(Routes.edit(it)) },
                    onSeeAll = { filter -> vm.filter.value = filter; onTab(Tab.List) },
                )
                Tab.List -> ListScreen(vm, onBack = onExit, onOpen = { nav.navigate(Routes.edit(it)) })
                Tab.Family -> FamilyScreen(
                    vm,
                    onBack = onExit,
                    onUser = { filter -> vm.filter.value = filter; onTab(Tab.List) },
                    onSync = { nav.navigate(Routes.SYNC) },
                    onMembers = { nav.navigate(Routes.MEMBERS) },
                )
                Tab.More -> ManageScreen(vm, onBack = onExit, onNavigate = { nav.navigate(it) })
            }
        }
    }
}
