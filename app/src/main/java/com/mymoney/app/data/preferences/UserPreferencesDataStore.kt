package com.mymoney.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.mymoney.app.core.util.CurrencyStyle
import com.mymoney.app.core.util.PinHasher
import com.mymoney.app.domain.model.UserPreferences
import com.mymoney.app.domain.repository.PreferencesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.DayOfWeek

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "mymoney_prefs")

class UserPreferencesDataStore(private val context: Context) : PreferencesRepository {

    private object Keys {
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val ACCENT_COLOR = longPreferencesKey("accent_color")
        val CURRENCY_STYLE = stringPreferencesKey("currency_style")
        val FIRST_DAY_OF_WEEK = stringPreferencesKey("first_day_of_week")
        val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val PIN_SALT = stringPreferencesKey("pin_salt")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val NOTIFY_DAILY_LOG = booleanPreferencesKey("notify_daily_log")
        val NOTIFY_INCOME_CONFIRM = booleanPreferencesKey("notify_income_confirm")
        val NOTIFY_RECURRING = booleanPreferencesKey("notify_recurring")
        val NOTIFY_BUDGET_ALERT = booleanPreferencesKey("notify_budget_alert")
    }

    override fun observePreferences(): Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            isDarkMode = prefs[Keys.DARK_MODE] ?: true,
            accentColorHex = prefs[Keys.ACCENT_COLOR] ?: 0xFF2866D9L,
            currencyStyle = prefs[Keys.CURRENCY_STYLE]?.let {
                runCatching { CurrencyStyle.valueOf(it) }.getOrDefault(CurrencyStyle.VND_TEXT)
            } ?: CurrencyStyle.VND_TEXT,
            firstDayOfWeek = prefs[Keys.FIRST_DAY_OF_WEEK]?.let {
                runCatching { DayOfWeek.valueOf(it) }.getOrDefault(DayOfWeek.MONDAY)
            } ?: DayOfWeek.MONDAY,
            appLockEnabled = prefs[Keys.APP_LOCK_ENABLED] ?: false,
            pinHash = prefs[Keys.PIN_HASH] ?: "",
            pinSalt = prefs[Keys.PIN_SALT] ?: "",
            biometricEnabled = prefs[Keys.BIOMETRIC_ENABLED] ?: false,
            notifyDailyLog = prefs[Keys.NOTIFY_DAILY_LOG] ?: true,
            notifyIncomeConfirm = prefs[Keys.NOTIFY_INCOME_CONFIRM] ?: true,
            notifyRecurring = prefs[Keys.NOTIFY_RECURRING] ?: true,
            notifyBudgetAlert = prefs[Keys.NOTIFY_BUDGET_ALERT] ?: true
        )
    }

    override suspend fun setDarkMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DARK_MODE] = enabled }
    }

    override suspend fun setAccentColor(colorHex: Long) {
        context.dataStore.edit { it[Keys.ACCENT_COLOR] = colorHex }
    }

    override suspend fun setCurrencyStyle(style: CurrencyStyle) {
        context.dataStore.edit { it[Keys.CURRENCY_STYLE] = style.name }
    }

    override suspend fun setFirstDayOfWeek(dayOfWeek: DayOfWeek) {
        context.dataStore.edit { it[Keys.FIRST_DAY_OF_WEEK] = dayOfWeek.name }
    }

    override suspend fun setAppLockPin(pin: String) {
        val hashed = PinHasher.hashPin(pin)
        context.dataStore.edit {
            it[Keys.PIN_HASH] = hashed.hashBase64
            it[Keys.PIN_SALT] = hashed.saltBase64
            it[Keys.APP_LOCK_ENABLED] = true
        }
    }

    override suspend fun disableAppLock() {
        context.dataStore.edit {
            it[Keys.APP_LOCK_ENABLED] = false
            it[Keys.BIOMETRIC_ENABLED] = false
            it.remove(Keys.PIN_HASH)
            it.remove(Keys.PIN_SALT)
        }
    }

    override suspend fun setBiometricEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BIOMETRIC_ENABLED] = enabled }
    }

    override suspend fun setNotificationPreferences(
        dailyLog: Boolean,
        incomeConfirm: Boolean,
        recurring: Boolean,
        budgetAlert: Boolean
    ) {
        context.dataStore.edit {
            it[Keys.NOTIFY_DAILY_LOG] = dailyLog
            it[Keys.NOTIFY_INCOME_CONFIRM] = incomeConfirm
            it[Keys.NOTIFY_RECURRING] = recurring
            it[Keys.NOTIFY_BUDGET_ALERT] = budgetAlert
        }
    }
}
