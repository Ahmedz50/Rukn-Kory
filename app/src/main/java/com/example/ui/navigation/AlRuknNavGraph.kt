package com.example.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.RequestQuote
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.RequestQuote
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.di.AppContainer
import com.example.domain.model.DebtType
import com.example.domain.model.ReportType
import com.example.domain.model.TransactionType
import com.example.ui.screens.accounts.AccountDetailScreen
import com.example.ui.screens.accounts.AccountsScreen
import com.example.ui.screens.accounts.AccountsViewModel
import com.example.ui.screens.dashboard.DashboardScreen
import com.example.ui.screens.dashboard.DashboardViewModel
import com.example.ui.screens.debts.DebtDetailScreen
import com.example.ui.screens.debts.DebtFormScreen
import com.example.ui.screens.debts.DebtPaymentFormScreen
import com.example.ui.screens.debts.DebtsScreen
import com.example.ui.screens.debts.DebtsViewModel
import com.example.ui.screens.debts.PersonDetailScreen
import com.example.ui.screens.reports.ReportDetailScreen
import com.example.ui.screens.reports.ReportsScreen
import com.example.ui.screens.reports.ReportsViewModel
import com.example.ui.screens.settings.BackupScreen
import com.example.ui.screens.settings.CurrenciesScreen
import com.example.ui.screens.settings.RestoreScreen
import com.example.ui.screens.settings.SettingsScreen
import com.example.ui.screens.settings.SettingsViewModel
import com.example.ui.screens.splash.SplashScreen
import com.example.ui.screens.transactions.TransactionDetailScreen
import com.example.ui.screens.transactions.TransactionFormScreen
import com.example.ui.screens.transactions.TransactionFormViewModel
import com.example.ui.screens.transactions.TransactionsScreen
import com.example.ui.screens.transactions.TransactionsViewModel

private data class BottomNavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val mainTabs = listOf(
    BottomNavTab(Routes.DASHBOARD, "الرئيسية", Icons.Filled.Home, Icons.Outlined.Home, "nav_dashboard"),
    BottomNavTab(Routes.TRANSACTIONS, "العمليات", Icons.AutoMirrored.Filled.ReceiptLong, Icons.AutoMirrored.Outlined.ReceiptLong, "nav_transactions"),
    BottomNavTab(Routes.DEBTS, "الديون", Icons.Filled.RequestQuote, Icons.Outlined.RequestQuote, "nav_debts"),
    BottomNavTab(Routes.REPORTS, "التقارير", Icons.Filled.Assessment, Icons.Outlined.Assessment, "nav_reports"),
    BottomNavTab(Routes.SETTINGS, "الإعدادات", Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings")
)

@Composable
fun AlRuknAppShell(
    container: AppContainer,
    navController: NavHostController = rememberNavController()
) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val currentRoute = currentDestination?.route

    val mainTabRoutes = remember { mainTabs.map { it.route }.toSet() }
    val showMainNavigation = currentRoute in mainTabRoutes

    val dashboardViewModel: DashboardViewModel = viewModel(
        factory = DashboardViewModel.factory(container.financeRepository)
    )
    val transactionsViewModel: TransactionsViewModel = viewModel(
        factory = TransactionsViewModel.factory(container.financeRepository)
    )
    val accountsViewModel: AccountsViewModel = viewModel(
        factory = AccountsViewModel.factory(container.financeRepository)
    )
    val debtsViewModel: DebtsViewModel = viewModel(
        factory = DebtsViewModel.factory(container.financeRepository)
    )
    val reportsViewModel: ReportsViewModel = viewModel(
        factory = ReportsViewModel.factory(container.financeRepository, container.reportExporter)
    )
    val settingsViewModel: SettingsViewModel = viewModel(
        factory = SettingsViewModel.factory(
            container.financeRepository,
            container.preferencesRepository,
            container.backupManager
        )
    )

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 720.dp

        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (showMainNavigation && !isWideScreen) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        mainTabs.forEach { tab ->
                            val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showMainNavigation && isWideScreen) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        mainTabs.forEach { tab ->
                            val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = Routes.SPLASH,
                    enterTransition = { fadeIn(animationSpec = tween(150)) },
                    exitTransition = { fadeOut(animationSpec = tween(120)) },
                    popEnterTransition = { fadeIn(animationSpec = tween(150)) },
                    popExitTransition = { fadeOut(animationSpec = tween(120)) },
                    modifier = Modifier.weight(1f)
                ) {
                    composable(Routes.SPLASH) {
                        SplashScreen(
                            onFinished = {
                                navController.navigate(Routes.DASHBOARD) {
                                    popUpTo(Routes.SPLASH) { inclusive = true }
                                }
                            }
                        )
                    }

                    composable(Routes.DASHBOARD) {
                        DashboardScreen(
                            viewModel = dashboardViewModel,
                            onQuickDeposit = {
                                navController.navigate(Routes.transactionForm(type = TransactionType.DEPOSIT.name))
                            },
                            onQuickWithdrawal = {
                                navController.navigate(Routes.transactionForm(type = TransactionType.WITHDRAWAL.name))
                            },
                            onQuickAddDebt = {
                                navController.navigate(Routes.debtForm())
                            },
                            onQuickPayDebt = {
                                navController.navigate(Routes.debtPaymentForm(debtId = 0L, full = false))
                            },
                            onOpenAccounts = { navController.navigate(Routes.ACCOUNTS) },
                            onOpenAccountDetail = { id -> navController.navigate(Routes.accountDetail(id)) },
                            onOpenTransactions = { navigateToTab(Routes.TRANSACTIONS) },
                            onOpenTransactionDetail = { id -> navController.navigate(Routes.transactionDetail(id)) },
                            onOpenDebts = { navigateToTab(Routes.DEBTS) }
                        )
                    }

                    composable(Routes.TRANSACTIONS) {
                        TransactionsScreen(
                            viewModel = transactionsViewModel,
                            onAddTransaction = { navController.navigate(Routes.transactionForm()) },
                            onOpenDetail = { id -> navController.navigate(Routes.transactionDetail(id)) }
                        )
                    }

                    composable(
                        route = Routes.TRANSACTION_FORM,
                        arguments = listOf(
                            navArgument("txId") { type = NavType.StringType; nullable = true; defaultValue = null },
                            navArgument("type") { type = NavType.StringType; nullable = true; defaultValue = null },
                            navArgument("accountId") { type = NavType.StringType; nullable = true; defaultValue = null }
                        )
                    ) { backStackEntry ->
                        val txId = backStackEntry.arguments?.getString("txId")?.toLongOrNull()
                        val type = backStackEntry.arguments?.getString("type")?.let {
                            runCatching { TransactionType.valueOf(it) }.getOrNull()
                        }
                        val accountId = backStackEntry.arguments?.getString("accountId")?.toLongOrNull()
                        val formVm: TransactionFormViewModel = viewModel(
                            key = "tx_form_${txId}_${type}_${accountId}",
                            factory = TransactionFormViewModel.factory(
                                repository = container.financeRepository,
                                preferences = container.preferencesRepository,
                                editTxId = txId,
                                initialType = type,
                                initialAccountId = accountId
                            )
                        )
                        TransactionFormScreen(
                            viewModel = formVm,
                            onBack = { navController.popBackStack() },
                            onSavedSuccess = { navController.popBackStack() }
                        )
                    }

                    composable(
                        route = Routes.TRANSACTION_DETAIL,
                        arguments = listOf(navArgument("txId") { type = NavType.LongType })
                    ) { backStackEntry ->
                        val txId = backStackEntry.arguments?.getLong("txId") ?: 0L
                        TransactionDetailScreen(
                            txId = txId,
                            viewModel = transactionsViewModel,
                            onBack = { navController.popBackStack() },
                            onEdit = { id -> navController.navigate(Routes.transactionForm(txId = id)) },
                            onDeleted = { navController.popBackStack() }
                        )
                    }

                    composable(Routes.ACCOUNTS) {
                        AccountsScreen(
                            viewModel = accountsViewModel,
                            onBack = { navController.popBackStack() },
                            onOpenAccountDetail = { id -> navController.navigate(Routes.accountDetail(id)) }
                        )
                    }

                    composable(
                        route = Routes.ACCOUNT_DETAIL,
                        arguments = listOf(navArgument("accountId") { type = NavType.LongType })
                    ) { backStackEntry ->
                        val accountId = backStackEntry.arguments?.getLong("accountId") ?: 0L
                        AccountDetailScreen(
                            accountId = accountId,
                            viewModel = accountsViewModel,
                            onBack = { navController.popBackStack() },
                            onDepositToAccount = { id ->
                                navController.navigate(
                                    Routes.transactionForm(type = TransactionType.DEPOSIT.name, accountId = id)
                                )
                            },
                            onWithdrawFromAccount = { id ->
                                navController.navigate(
                                    Routes.transactionForm(type = TransactionType.WITHDRAWAL.name, accountId = id)
                                )
                            },
                            onOpenTransactionDetail = { txId ->
                                navController.navigate(Routes.transactionDetail(txId))
                            }
                        )
                    }

                    composable(Routes.DEBTS) {
                        DebtsScreen(
                            viewModel = debtsViewModel,
                            onAddDebt = { navController.navigate(Routes.debtForm()) },
                            onOpenDebtDetail = { id -> navController.navigate(Routes.debtDetail(id)) },
                            onOpenPersonDetail = { id -> navController.navigate(Routes.personDetail(id)) }
                        )
                    }

                    composable(
                        route = Routes.DEBT_FORM,
                        arguments = listOf(
                            navArgument("personId") { type = NavType.StringType; nullable = true; defaultValue = null },
                            navArgument("type") { type = NavType.StringType; nullable = true; defaultValue = null }
                        )
                    ) { backStackEntry ->
                        val personId = backStackEntry.arguments?.getString("personId")?.toLongOrNull()
                        val debtType = backStackEntry.arguments?.getString("type")?.let {
                            runCatching { DebtType.valueOf(it) }.getOrNull()
                        }
                        DebtFormScreen(
                            viewModel = debtsViewModel,
                            initialPersonId = personId,
                            initialDebtType = debtType,
                            onBack = { navController.popBackStack() },
                            onSaved = { newDebtId ->
                                navController.popBackStack()
                                navController.navigate(Routes.debtDetail(newDebtId))
                            }
                        )
                    }

                    composable(
                        route = Routes.PERSON_DETAIL,
                        arguments = listOf(navArgument("personId") { type = NavType.LongType })
                    ) { backStackEntry ->
                        val personId = backStackEntry.arguments?.getLong("personId") ?: 0L
                        PersonDetailScreen(
                            personId = personId,
                            viewModel = debtsViewModel,
                            onBack = { navController.popBackStack() },
                            onAddDebtForPerson = { pid -> navController.navigate(Routes.debtForm(personId = pid)) },
                            onOpenDebtDetail = { did -> navController.navigate(Routes.debtDetail(did)) }
                        )
                    }

                    composable(
                        route = Routes.DEBT_DETAIL,
                        arguments = listOf(navArgument("debtId") { type = NavType.LongType })
                    ) { backStackEntry ->
                        val debtId = backStackEntry.arguments?.getLong("debtId") ?: 0L
                        DebtDetailScreen(
                            debtId = debtId,
                            viewModel = debtsViewModel,
                            onBack = { navController.popBackStack() },
                            onOpenPerson = { pid -> navController.navigate(Routes.personDetail(pid)) },
                            onRecordPayment = { id, full -> navController.navigate(Routes.debtPaymentForm(id, full)) },
                            onDebtDeleted = { navController.popBackStack() }
                        )
                    }

                    composable(
                        route = Routes.DEBT_PAYMENT_FORM,
                        arguments = listOf(
                            navArgument("debtId") { type = NavType.LongType },
                            navArgument("full") { type = NavType.BoolType; defaultValue = false }
                        )
                    ) { backStackEntry ->
                        val debtId = backStackEntry.arguments?.getLong("debtId") ?: 0L
                        val isFull = backStackEntry.arguments?.getBoolean("full") ?: false
                        DebtPaymentFormScreen(
                            debtId = debtId,
                            isFullDefault = isFull,
                            viewModel = debtsViewModel,
                            onBack = { navController.popBackStack() },
                            onSaved = { navController.popBackStack() }
                        )
                    }

                    composable(Routes.REPORTS) {
                        ReportsScreen(
                            onOpenReport = { type -> navController.navigate(Routes.reportDetail(type.name)) }
                        )
                    }

                    composable(
                        route = Routes.REPORT_DETAIL,
                        arguments = listOf(navArgument("reportType") { type = NavType.StringType })
                    ) { backStackEntry ->
                        val typeStr = backStackEntry.arguments?.getString("reportType") ?: ReportType.DAILY.name
                        val reportType = runCatching { ReportType.valueOf(typeStr) }.getOrDefault(ReportType.DAILY)
                        ReportDetailScreen(
                            reportType = reportType,
                            viewModel = reportsViewModel,
                            onBack = { navController.popBackStack() },
                            onOpenTransactionDetail = { id -> navController.navigate(Routes.transactionDetail(id)) },
                            onOpenDebtDetail = { id -> navController.navigate(Routes.debtDetail(id)) }
                        )
                    }

                    composable(Routes.SETTINGS) {
                        SettingsScreen(
                            viewModel = settingsViewModel,
                            onOpenAccounts = { navController.navigate(Routes.ACCOUNTS) },
                            onOpenCurrencies = { navController.navigate(Routes.CURRENCIES) },
                            onOpenBackup = { navController.navigate(Routes.BACKUP) },
                            onOpenRestore = { navController.navigate(Routes.RESTORE) }
                        )
                    }

                    composable(Routes.BACKUP) {
                        BackupScreen(
                            viewModel = settingsViewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(Routes.RESTORE) {
                        RestoreScreen(
                            viewModel = settingsViewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(Routes.CURRENCIES) {
                        CurrenciesScreen(
                            viewModel = settingsViewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }
}
