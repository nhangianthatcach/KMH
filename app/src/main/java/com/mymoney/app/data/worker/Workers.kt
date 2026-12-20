package com.mymoney.app.data.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.mymoney.app.MyMoneyApplication
import com.mymoney.app.core.notification.NotificationHelper
import com.mymoney.app.core.util.DateUtils
import com.mymoney.app.core.util.MoneyFormatter
import com.mymoney.app.domain.calculator.FinancialCalculator
import com.mymoney.app.domain.model.IncomeStatus
import com.mymoney.app.domain.model.TransactionType
import kotlinx.coroutines.flow.first

class DailyReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? MyMoneyApplication ?: return Result.success()
        val container = app.container
        val prefs = container.preferencesRepository.observePreferences().first()

        if (prefs.notifyDailyLog) {
            val today = DateUtils.todayEpochDay()
            val activeTx = container.transactionRepository.observeActiveTransactions().first()
            val todayCount = activeTx.count { it.dateEpochDay == today }
            if (todayCount == 0) {
                NotificationHelper.showNotification(
                    context = applicationContext,
                    channelId = NotificationHelper.CHANNEL_REMINDERS,
                    notificationId = 1001,
                    title = "Nhắc ghi chép thu chi",
                    body = "Hôm nay bạn chưa ghi chép giao dịch nào. Mở KMH để cập nhật nhanh nhé!"
                )
            }
        }

        if (prefs.notifyIncomeConfirm) {
            val activeTx = container.transactionRepository.observeActiveTransactions().first()
            val pendingIncomes = activeTx.filter {
                it.type == TransactionType.INCOME &&
                    FinancialCalculator.computeIncomeStatus(it.actualAmount, it.expectedAmount) != IncomeStatus.PAID
            }
            if (pendingIncomes.isNotEmpty()) {
                val totalUnpaid = pendingIncomes.sumOf {
                    FinancialCalculator.computeUnpaidAmount(it.actualAmount, it.expectedAmount)
                }
                NotificationHelper.showNotification(
                    context = applicationContext,
                    channelId = NotificationHelper.CHANNEL_REMINDERS,
                    notificationId = 1002,
                    title = "Có ${pendingIncomes.size} khoản thu chờ xác nhận",
                    body = "Tổng số tiền chưa nhận: ${MoneyFormatter.formatAmount(totalUnpaid)}"
                )
            }
        }
        return Result.success()
    }
}

class RecurringCheckWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? MyMoneyApplication ?: return Result.success()
        val container = app.container
        val prefs = container.preferencesRepository.observePreferences().first()
        val today = DateUtils.todayEpochDay()
        val newlyGenerated = container.recurringRepository.generateDuePendingItems(today)

        if (prefs.notifyRecurring && newlyGenerated.isNotEmpty()) {
            NotificationHelper.showNotification(
                context = applicationContext,
                channelId = NotificationHelper.CHANNEL_REMINDERS,
                notificationId = 1003,
                title = "Giao dịch định kỳ đến hạn",
                body = "Có ${newlyGenerated.size} khoản thu/chi định kỳ đang chờ bạn xác nhận."
            )
        }
        return Result.success()
    }
}
