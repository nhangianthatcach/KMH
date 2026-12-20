package com.mymoney.app.domain.repository

import com.mymoney.app.core.util.CurrencyStyle
import com.mymoney.app.domain.model.*
import kotlinx.coroutines.flow.Flow
import java.time.DayOfWeek

interface TransactionRepository {
    fun observeActiveTransactions(): Flow<List<TransactionRecord>>
    fun observeDeletedTransactions(): Flow<List<TransactionRecord>>
    fun observeAllIncomePayments(): Flow<List<IncomePayment>>
    fun observeIncomePaymentsForTransaction(transactionId: Long): Flow<List<IncomePayment>>
    suspend fun getTransactionById(id: Long): TransactionRecord?
    suspend fun addIncome(
        title: String,
        dateEpochDay: Long,
        startTimeMinutes: Int? = null,
        endTimeMinutes: Int? = null,
        categoryId: Long?,
        walletId: Long?,
        expectedAmount: Long?,
        actualAmount: Long,
        note: String
    ): Long

    suspend fun updateIncome(
        id: Long,
        title: String,
        dateEpochDay: Long,
        startTimeMinutes: Int? = null,
        endTimeMinutes: Int? = null,
        categoryId: Long?,
        walletId: Long?,
        expectedAmount: Long?,
        actualAmount: Long,
        note: String
    )

    suspend fun addIncomePayment(
        transactionId: Long,
        amount: Long,
        paidAtEpochDay: Long,
        walletId: Long?,
        note: String
    )

    suspend fun addExpense(
        title: String,
        amount: Long,
        dateEpochDay: Long,
        startTimeMinutes: Int? = null,
        endTimeMinutes: Int? = null,
        categoryId: Long?,
        walletId: Long?,
        note: String,
        receiptUri: String?
    ): Long

    suspend fun updateExpense(
        id: Long,
        title: String,
        amount: Long,
        dateEpochDay: Long,
        startTimeMinutes: Int? = null,
        endTimeMinutes: Int? = null,
        categoryId: Long?,
        walletId: Long?,
        note: String,
        receiptUri: String?
    )

    suspend fun softDeleteTransaction(id: Long)
    suspend fun restoreTransaction(id: Long)
    suspend fun permanentDeleteTransaction(id: Long)
    suspend fun emptyTrash()
}

interface WalletRepository {
    fun observeWallets(): Flow<List<Wallet>>
    fun observeTransfers(): Flow<List<WalletTransfer>>
    suspend fun getWalletById(id: Long): Wallet?
    suspend fun addWallet(
        name: String,
        type: WalletType,
        initialBalance: Long,
        startDateEpochDay: Long,
        note: String,
        colorHex: Long
    ): Long

    suspend fun updateWallet(
        id: Long,
        name: String,
        type: WalletType,
        initialBalance: Long,
        startDateEpochDay: Long,
        note: String,
        colorHex: Long
    )

    suspend fun deleteWallet(id: Long)
    suspend fun transferBetweenWallets(
        fromWalletId: Long,
        toWalletId: Long,
        amount: Long,
        dateEpochDay: Long,
        note: String
    )
}

interface CategoryRepository {
    fun observeCategories(): Flow<List<Category>>
    suspend fun getCategoriesOnce(): List<Category>
    suspend fun addCategory(
        name: String,
        type: TransactionType,
        group: CategoryGroup,
        iconName: String,
        colorHex: Long
    ): Long

    suspend fun updateCategory(
        id: Long,
        name: String,
        group: CategoryGroup,
        iconName: String,
        colorHex: Long
    )

    suspend fun countTransactionsUsingCategory(categoryId: Long): Int
    suspend fun deleteCategory(categoryId: Long, reassignToCategoryId: Long?)
}

interface BudgetRepository {
    fun observeBudgets(): Flow<List<Budget>>
    suspend fun getBudgetsForMonth(yearMonth: String): List<Budget>
    suspend fun upsertBudget(
        id: Long?,
        name: String,
        categoryId: Long?,
        categoryGroup: CategoryGroup?,
        yearMonth: String,
        limitAmount: Long
    ): Long

    suspend fun deleteBudget(id: Long)
    suspend fun markAlertSent(budgetId: Long, alert80: Boolean, alert100: Boolean, alertOver: Boolean)
}

interface RecurringRepository {
    fun observeRecurringRules(): Flow<List<RecurringTransaction>>
    fun observePendingItems(): Flow<List<PendingRecurringItem>>
    suspend fun addRecurringRule(rule: RecurringTransaction): Long
    suspend fun updateRecurringRule(rule: RecurringTransaction)
    suspend fun deleteRecurringRule(id: Long)
    suspend fun generateDuePendingItems(todayEpochDay: Long): List<PendingRecurringItem>
    suspend fun confirmPendingItem(pendingId: Long)
    suspend fun skipPendingItem(pendingId: Long)
}

interface AuditLogRepository {
    fun observeLogs(): Flow<List<AuditLog>>
    suspend fun log(actionType: AuditActionType, entitySummary: String, details: String)
    suspend fun clearAll()
}

interface CalendarNoteRepository {
    fun observeNotes(): Flow<List<CalendarNote>>
    suspend fun importDeviceCalendarEvents(autoCreateIncomeForAmounts: Boolean = false): Int
    suspend fun addNote(
        title: String,
        description: String,
        dateEpochDay: Long,
        startTimeMinutes: Int? = null,
        endTimeMinutes: Int? = null
    ): Long
    suspend fun dismissNote(noteId: Long)
    suspend fun deleteNote(id: Long)
    suspend fun markConverted(noteId: Long, transactionId: Long)
}

interface PreferencesRepository {
    fun observePreferences(): Flow<UserPreferences>
    suspend fun setDarkMode(enabled: Boolean)
    suspend fun setAccentColor(colorHex: Long)
    suspend fun setCurrencyStyle(style: CurrencyStyle)
    suspend fun setFirstDayOfWeek(dayOfWeek: DayOfWeek)
    suspend fun setAppLockPin(pin: String)
    suspend fun disableAppLock()
    suspend fun setBiometricEnabled(enabled: Boolean)
    suspend fun setNotificationPreferences(
        dailyLog: Boolean,
        incomeConfirm: Boolean,
        recurring: Boolean,
        budgetAlert: Boolean
    )
}
