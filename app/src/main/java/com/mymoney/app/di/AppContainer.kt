package com.mymoney.app.di

import android.content.Context
import androidx.glance.appwidget.updateAll
import com.mymoney.app.core.backup.BackupManager
import com.mymoney.app.core.backup.PdfReportGenerator
import com.mymoney.app.core.notification.NotificationHelper
import com.mymoney.app.core.util.DateUtils
import com.mymoney.app.core.util.MoneyFormatter
import com.mymoney.app.data.local.MyMoneyDatabase
import com.mymoney.app.data.preferences.UserPreferencesDataStore
import com.mymoney.app.data.repository.*
import com.mymoney.app.domain.model.BudgetAlertLevel
import com.mymoney.app.domain.repository.*
import com.mymoney.app.domain.usecase.*
import com.mymoney.app.widget.MyMoneyWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.YearMonth

class AppContainer(private val appContext: Context) {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: MyMoneyDatabase by lazy { MyMoneyDatabase.build(appContext) }
    val preferencesRepository: PreferencesRepository by lazy { UserPreferencesDataStore(appContext) }

    val categoryRepository: CategoryRepository by lazy { CategoryRepositoryImpl(database) }
    val budgetRepository: BudgetRepository by lazy { BudgetRepositoryImpl(database) }
    val auditLogRepository: AuditLogRepository by lazy { AuditLogRepositoryImpl(database) }

    private val onDataChangedCallback: suspend () -> Unit = {
        appScope.launch {
            runCatching { MyMoneyWidget().updateAll(appContext) }
            runCatching { checkBudgetsAndNotify() }
        }
    }

    val transactionRepository: TransactionRepository by lazy {
        TransactionRepositoryImpl(database, onDataChangedCallback)
    }
    val walletRepository: WalletRepository by lazy {
        WalletRepositoryImpl(database, onDataChangedCallback)
    }
    val recurringRepository: RecurringRepository by lazy {
        RecurringRepositoryImpl(database, onDataChangedCallback)
    }
    val calendarNoteRepository: CalendarNoteRepository by lazy {
        CalendarNoteRepositoryImpl(appContext, database, onDataChangedCallback)
    }

    val backupManager: BackupManager by lazy {
        BackupManager(appContext, database, onDataChangedCallback)
    }
    val pdfReportGenerator: PdfReportGenerator by lazy {
        PdfReportGenerator(appContext, database)
    }

    // UseCases
    val addIncomeUseCase by lazy { AddIncomeUseCase(transactionRepository) }
    val addIncomePaymentUseCase by lazy { AddIncomePaymentUseCase(transactionRepository) }
    val addExpenseUseCase by lazy { AddExpenseUseCase(transactionRepository) }
    val transferBetweenWalletsUseCase by lazy { TransferBetweenWalletsUseCase(walletRepository) }
    val observeWalletsWithBalancesUseCase by lazy {
        ObserveWalletsWithBalancesUseCase(walletRepository, transactionRepository)
    }
    val evaluateBudgetsUseCase by lazy {
        EvaluateBudgetsAndNotifyUseCase(budgetRepository, transactionRepository, categoryRepository)
    }

    private suspend fun checkBudgetsAndNotify() {
        val prefs = preferencesRepository.observePreferences().first()
        if (!prefs.notifyBudgetAlert) return
        val ymKey = DateUtils.yearMonthKey(YearMonth.now())
        val events = evaluateBudgetsUseCase(ymKey)
        for (event in events) {
            val status = event.budgetStatus
            val label = status.category?.name ?: status.budget.name
            val title = when (event.levelToNotify) {
                BudgetAlertLevel.WARNING_80 -> "Cảnh báo 80% ngân sách: $label"
                BudgetAlertLevel.REACHED_100 -> "Đã chạm 100% ngân sách: $label"
                BudgetAlertLevel.EXCEEDED -> "Vượt ngân sách: $label!"
                BudgetAlertLevel.NORMAL -> continue
            }
            val body = "Đã chi ${MoneyFormatter.formatAmount(status.spentAmount)} / ${MoneyFormatter.formatAmount(status.budget.limitAmount)} (${status.usagePercent}%)"
            NotificationHelper.showNotification(
                context = appContext,
                channelId = NotificationHelper.CHANNEL_BUDGET,
                notificationId = (2000 + status.budget.id.toInt()),
                title = title,
                body = body
            )
        }
    }
}
