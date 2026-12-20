package com.mymoney.app.presentation.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.mymoney.app.di.AppContainer
import com.mymoney.app.domain.calculator.FinancialCalculator
import com.mymoney.app.domain.model.IncomeStatus
import com.mymoney.app.domain.model.TransactionType
import com.mymoney.app.presentation.components.FloatingBottomNavBar
import com.mymoney.app.presentation.components.MainTab
import com.mymoney.app.presentation.screens.audit.AuditLogScreen
import com.mymoney.app.presentation.screens.audit.AuditLogViewModel
import com.mymoney.app.presentation.screens.backup.BackupRestoreScreen
import com.mymoney.app.presentation.screens.backup.BackupRestoreViewModel
import com.mymoney.app.presentation.screens.budgets.BudgetsScreen
import com.mymoney.app.presentation.screens.budgets.BudgetsViewModel
import com.mymoney.app.presentation.screens.calendar.CalendarScreen
import com.mymoney.app.presentation.screens.calendar.CalendarViewModel
import com.mymoney.app.presentation.screens.categories.CategoriesScreen
import com.mymoney.app.presentation.screens.categories.CategoriesViewModel
import com.mymoney.app.presentation.screens.pending.PendingJobsScreen
import com.mymoney.app.presentation.screens.pending.PendingJobsViewModel
import com.mymoney.app.presentation.screens.recurring.RecurringScreen
import com.mymoney.app.presentation.screens.recurring.RecurringViewModel
import com.mymoney.app.presentation.screens.search.SearchScreen
import com.mymoney.app.presentation.screens.search.SearchViewModel
import com.mymoney.app.presentation.screens.settings.SettingsScreen
import com.mymoney.app.presentation.screens.settings.SettingsViewModel
import com.mymoney.app.presentation.screens.stats.StatisticsScreen
import com.mymoney.app.presentation.screens.stats.StatisticsViewModel
import com.mymoney.app.presentation.screens.trash.TrashScreen
import com.mymoney.app.presentation.screens.trash.TrashViewModel
import com.mymoney.app.presentation.screens.wallets.WalletsScreen
import com.mymoney.app.presentation.screens.wallets.WalletsViewModel
import kotlinx.coroutines.flow.combine

object Routes {
    const val SEARCH = "search"
    const val CATEGORIES = "categories"
    const val BUDGETS = "budgets"
    const val RECURRING = "recurring"
    const val TRASH = "trash"
    const val AUDIT = "audit"
    const val BACKUP = "backup"
}

@Composable
fun MyMoneyNavHost(
    container: AppContainer,
    onRequestNotificationPermission: () -> Unit
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = MainTab.entries.any { it.route == currentRoute }

    val pendingCount by remember(container) {
        combine(
            container.transactionRepository.observeActiveTransactions(),
            container.calendarNoteRepository.observeNotes()
        ) { txs, notes ->
            val unpaidCount = txs.count { tx ->
                tx.type == TransactionType.INCOME &&
                    (tx.actualAmount == 0L ||
                        FinancialCalculator.computeIncomeStatus(tx.actualAmount, tx.expectedAmount) != IncomeStatus.PAID)
            }
            val noteCount = notes.count { it.convertedTransactionId == null && !it.isDismissed }
            unpaidCount + noteCount
        }
    }.collectAsState(initial = 0)

    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = MainTab.CALENDAR.route,
            modifier = Modifier.fillMaxSize()
        ) {
            composable(MainTab.CALENDAR.route) {
                val vm: CalendarViewModel = viewModel(
                    factory = CalendarViewModel.Factory(
                        transactionRepository = container.transactionRepository,
                        categoryRepository = container.categoryRepository,
                        recurringRepository = container.recurringRepository,
                        calendarNoteRepository = container.calendarNoteRepository,
                        preferencesRepository = container.preferencesRepository,
                        observeWalletsWithBalancesUseCase = container.observeWalletsWithBalancesUseCase,
                        addIncomeUseCase = container.addIncomeUseCase,
                        addIncomePaymentUseCase = container.addIncomePaymentUseCase,
                        addExpenseUseCase = container.addExpenseUseCase,
                        backupManager = container.backupManager
                    )
                )
                CalendarScreen(
                    viewModel = vm,
                    onOpenSearch = { navController.navigate(Routes.SEARCH) },
                    onOpenRecurring = { navController.navigate(Routes.RECURRING) }
                )
            }

            composable(MainTab.PENDING.route) {
                val vm: PendingJobsViewModel = viewModel(
                    factory = PendingJobsViewModel.Factory(
                        transactionRepository = container.transactionRepository,
                        calendarNoteRepository = container.calendarNoteRepository,
                        categoryRepository = container.categoryRepository,
                        preferencesRepository = container.preferencesRepository,
                        observeWalletsWithBalancesUseCase = container.observeWalletsWithBalancesUseCase,
                        addIncomeUseCase = container.addIncomeUseCase,
                        addIncomePaymentUseCase = container.addIncomePaymentUseCase,
                        addExpenseUseCase = container.addExpenseUseCase
                    )
                )
                PendingJobsScreen(viewModel = vm)
            }

            composable(MainTab.STATS.route) {
                val vm: StatisticsViewModel = viewModel(
                    factory = StatisticsViewModel.Factory(
                        transactionRepository = container.transactionRepository,
                        walletRepository = container.walletRepository,
                        categoryRepository = container.categoryRepository,
                        preferencesRepository = container.preferencesRepository
                    )
                )
                StatisticsScreen(viewModel = vm)
            }

            composable(MainTab.WALLETS.route) {
                val vm: WalletsViewModel = viewModel(
                    factory = WalletsViewModel.Factory(
                        walletRepository = container.walletRepository,
                        transactionRepository = container.transactionRepository,
                        preferencesRepository = container.preferencesRepository,
                        observeWalletsWithBalancesUseCase = container.observeWalletsWithBalancesUseCase,
                        transferBetweenWalletsUseCase = container.transferBetweenWalletsUseCase
                    )
                )
                WalletsScreen(
                    viewModel = vm,
                    onOpenBudgets = { navController.navigate(Routes.BUDGETS) },
                    onOpenRecurring = { navController.navigate(Routes.RECURRING) },
                    onOpenCategories = { navController.navigate(Routes.CATEGORIES) }
                )
            }

            composable(MainTab.SETTINGS.route) {
                val vm: SettingsViewModel = viewModel(
                    factory = SettingsViewModel.Factory(container.preferencesRepository)
                )
                SettingsScreen(
                    viewModel = vm,
                    onOpenCategories = { navController.navigate(Routes.CATEGORIES) },
                    onOpenBudgets = { navController.navigate(Routes.BUDGETS) },
                    onOpenRecurring = { navController.navigate(Routes.RECURRING) },
                    onOpenSearch = { navController.navigate(Routes.SEARCH) },
                    onOpenTrash = { navController.navigate(Routes.TRASH) },
                    onOpenAuditLog = { navController.navigate(Routes.AUDIT) },
                    onOpenBackupRestore = { navController.navigate(Routes.BACKUP) },
                    onRequestNotificationPermission = onRequestNotificationPermission
                )
            }

            composable(Routes.SEARCH) {
                val vm: SearchViewModel = viewModel(
                    factory = SearchViewModel.Factory(
                        container.transactionRepository,
                        container.categoryRepository,
                        container.walletRepository,
                        container.preferencesRepository
                    )
                )
                SearchScreen(viewModel = vm, onBack = { navController.popBackStack() })
            }

            composable(Routes.CATEGORIES) {
                val vm: CategoriesViewModel = viewModel(
                    factory = CategoriesViewModel.Factory(container.categoryRepository)
                )
                CategoriesScreen(viewModel = vm, onBack = { navController.popBackStack() })
            }

            composable(Routes.BUDGETS) {
                val vm: BudgetsViewModel = viewModel(
                    factory = BudgetsViewModel.Factory(
                        container.budgetRepository,
                        container.transactionRepository,
                        container.categoryRepository,
                        container.preferencesRepository
                    )
                )
                BudgetsScreen(viewModel = vm, onBack = { navController.popBackStack() })
            }

            composable(Routes.RECURRING) {
                val vm: RecurringViewModel = viewModel(
                    factory = RecurringViewModel.Factory(
                        container.recurringRepository,
                        container.categoryRepository,
                        container.walletRepository,
                        container.preferencesRepository
                    )
                )
                RecurringScreen(viewModel = vm, onBack = { navController.popBackStack() })
            }

            composable(Routes.TRASH) {
                val vm: TrashViewModel = viewModel(
                    factory = TrashViewModel.Factory(
                        container.transactionRepository,
                        container.preferencesRepository
                    )
                )
                TrashScreen(viewModel = vm, onBack = { navController.popBackStack() })
            }

            composable(Routes.AUDIT) {
                val vm: AuditLogViewModel = viewModel(
                    factory = AuditLogViewModel.Factory(container.auditLogRepository)
                )
                AuditLogScreen(viewModel = vm, onBack = { navController.popBackStack() })
            }

            composable(Routes.BACKUP) {
                val vm: BackupRestoreViewModel = viewModel(
                    factory = BackupRestoreViewModel.Factory(
                        container.backupManager,
                        container.pdfReportGenerator
                    )
                )
                BackupRestoreScreen(viewModel = vm, onBack = { navController.popBackStack() })
            }
        }

        if (showBottomBar) {
            FloatingBottomNavBar(
                currentRoute = currentRoute,
                pendingCount = pendingCount,
                onNavigate = { tab ->
                    navController.navigate(tab.route) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}
