package com.mymoney.app.core.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.*
import com.mymoney.app.MainActivity
import com.mymoney.app.R
import com.mymoney.app.data.worker.DailyReminderWorker
import com.mymoney.app.data.worker.RecurringCheckWorker
import java.util.concurrent.TimeUnit

object NotificationHelper {
    const val CHANNEL_REMINDERS = "mymoney_reminders"
    const val CHANNEL_BUDGET = "mymoney_budget_alerts"

    fun createChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val reminderChannel = NotificationChannel(
            CHANNEL_REMINDERS,
            "Nhắc nhở thu chi & định kỳ",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Nhắc ghi chép chi tiêu hằng ngày, xác nhận khoản thu và giao dịch định kỳ"
        }
        val budgetChannel = NotificationChannel(
            CHANNEL_BUDGET,
            "Cảnh báo ngân sách",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Thông báo khi chi tiêu chạm mốc 80%, 100% hoặc vượt ngân sách"
        }
        manager.createNotificationChannel(reminderChannel)
        manager.createNotificationChannel(budgetChannel)
    }

    fun showNotification(
        context: Context,
        channelId: String,
        notificationId: Int,
        title: String,
        body: String
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        createChannels(context)
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        NotificationManagerCompat.from(context).notify(notificationId, notification)
    }
}

object ReminderScheduler {
    private const val DAILY_REMINDER_WORK = "mymoney_daily_reminder"
    private const val RECURRING_CHECK_WORK = "mymoney_recurring_check"

    fun scheduleAll(context: Context) {
        val workManager = WorkManager.getInstance(context)

        val dailyRequest = PeriodicWorkRequestBuilder<DailyReminderWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(1, TimeUnit.HOURS)
            .build()
        workManager.enqueueUniquePeriodicWork(
            DAILY_REMINDER_WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            dailyRequest
        )

        val recurringRequest = PeriodicWorkRequestBuilder<RecurringCheckWorker>(12, TimeUnit.HOURS)
            .build()
        workManager.enqueueUniquePeriodicWork(
            RECURRING_CHECK_WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            recurringRequest
        )
    }
}
