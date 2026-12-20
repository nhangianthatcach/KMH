package com.mymoney.app

import android.app.Application
import com.mymoney.app.core.notification.NotificationHelper
import com.mymoney.app.core.notification.ReminderScheduler
import com.mymoney.app.core.util.DateUtils
import com.mymoney.app.di.AppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class MyMoneyApplication : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        NotificationHelper.createChannels(this)
        ReminderScheduler.scheduleAll(this)
        appScope.launch {
            runCatching {
                container.recurringRepository.generateDuePendingItems(DateUtils.todayEpochDay())
            }
        }
    }
}
