package com.mymoney.app.data.local.dao

import androidx.room.*
import com.mymoney.app.data.local.entity.*
import kotlinx.coroutines.flow.Flow

@Dao
interface WalletDao {
    @Query("SELECT * FROM wallets WHERE isArchived = 0 ORDER BY createdAtMillis ASC")
    fun observeActiveWallets(): Flow<List<WalletEntity>>

    @Query("SELECT * FROM wallets ORDER BY createdAtMillis ASC")
    suspend fun getAllWalletsOnce(): List<WalletEntity>

    @Query("SELECT * FROM wallets WHERE id = :id")
    suspend fun getById(id: Long): WalletEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(wallet: WalletEntity): Long

    @Update
    suspend fun update(wallet: WalletEntity)

    @Query("DELETE FROM wallets WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM wallets")
    suspend fun deleteAll()

    @Query("SELECT * FROM wallet_transfers ORDER BY dateEpochDay DESC, createdAtMillis DESC")
    fun observeTransfers(): Flow<List<WalletTransferEntity>>

    @Query("SELECT * FROM wallet_transfers ORDER BY dateEpochDay DESC, createdAtMillis DESC")
    suspend fun getAllTransfersOnce(): List<WalletTransferEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransfer(transfer: WalletTransferEntity): Long

    @Query("DELETE FROM wallet_transfers")
    suspend fun deleteAllTransfers()
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY type ASC, isDefault DESC, id ASC")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY type ASC, isDefault DESC, id ASC")
    suspend fun getAllOnce(): List<CategoryEntity>

    @Query("SELECT * FROM categories WHERE id = :id")
    suspend fun getById(id: Long): CategoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(category: CategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(categories: List<CategoryEntity>)

    @Update
    suspend fun update(category: CategoryEntity)

    @Query("SELECT COUNT(*) FROM transactions WHERE categoryId = :categoryId")
    suspend fun countTransactionsUsing(categoryId: Long): Int

    @Query("UPDATE transactions SET categoryId = :newCategoryId WHERE categoryId = :oldCategoryId")
    suspend fun reassignTransactions(oldCategoryId: Long, newCategoryId: Long?)

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM categories")
    suspend fun deleteAll()
}

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions WHERE isDeleted = 0 ORDER BY dateEpochDay DESC, createdAtMillis DESC")
    fun observeActive(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE isDeleted = 1 ORDER BY deletedAtMillis DESC")
    fun observeDeleted(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions ORDER BY dateEpochDay DESC, createdAtMillis DESC")
    suspend fun getAllOnce(): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getById(id: Long): TransactionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(tx: TransactionEntity): Long

    @Update
    suspend fun update(tx: TransactionEntity)

    @Query("UPDATE transactions SET isDeleted = 1, deletedAtMillis = :deletedAt, updatedAtMillis = :deletedAt WHERE id = :id")
    suspend fun softDelete(id: Long, deletedAt: Long)

    @Query("UPDATE transactions SET isDeleted = 0, deletedAtMillis = NULL, updatedAtMillis = :updatedAt WHERE id = :id")
    suspend fun restore(id: Long, updatedAt: Long)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun permanentDelete(id: Long)

    @Query("DELETE FROM transactions WHERE isDeleted = 1")
    suspend fun emptyTrash()

    @Query("DELETE FROM transactions")
    suspend fun deleteAll()

    // Income payments
    @Query("SELECT * FROM income_payments ORDER BY paidAtEpochDay DESC, paidAtMillis DESC")
    fun observeAllIncomePayments(): Flow<List<IncomePaymentEntity>>

    @Query("SELECT * FROM income_payments WHERE transactionId = :transactionId ORDER BY paidAtEpochDay DESC, paidAtMillis DESC")
    fun observeIncomePaymentsForTransaction(transactionId: Long): Flow<List<IncomePaymentEntity>>

    @Query("SELECT * FROM income_payments ORDER BY paidAtEpochDay DESC, paidAtMillis DESC")
    suspend fun getAllIncomePaymentsOnce(): List<IncomePaymentEntity>

    @Query("SELECT COALESCE(SUM(amount), 0) FROM income_payments WHERE transactionId = :transactionId")
    suspend fun sumPaymentsForTransaction(transactionId: Long): Long

    @Query("SELECT COUNT(*) FROM income_payments WHERE transactionId = :transactionId")
    suspend fun countPaymentsForTransaction(transactionId: Long): Int

    @Query("DELETE FROM income_payments WHERE transactionId = :transactionId")
    suspend fun deletePaymentsForTransaction(transactionId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIncomePayment(payment: IncomePaymentEntity): Long

    @Query("DELETE FROM income_payments")
    suspend fun deleteAllIncomePayments()
}

@Dao
interface BudgetDao {
    @Query("SELECT * FROM budgets ORDER BY yearMonth DESC, createdAtMillis DESC")
    fun observeAll(): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budgets WHERE yearMonth = :yearMonth ORDER BY createdAtMillis DESC")
    suspend fun getForMonth(yearMonth: String): List<BudgetEntity>

    @Query("SELECT * FROM budgets ORDER BY yearMonth DESC")
    suspend fun getAllOnce(): List<BudgetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(budget: BudgetEntity): Long

    @Query("UPDATE budgets SET alert80Sent = :alert80, alert100Sent = :alert100, alertOverSent = :alertOver WHERE id = :id")
    suspend fun updateAlertFlags(id: Long, alert80: Boolean, alert100: Boolean, alertOver: Boolean)

    @Query("DELETE FROM budgets WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM budgets")
    suspend fun deleteAll()
}

@Dao
interface RecurringDao {
    @Query("SELECT * FROM recurring_transactions ORDER BY nextDueEpochDay ASC")
    fun observeRules(): Flow<List<RecurringTransactionEntity>>

    @Query("SELECT * FROM recurring_transactions ORDER BY nextDueEpochDay ASC")
    suspend fun getAllRulesOnce(): List<RecurringTransactionEntity>

    @Query("SELECT * FROM recurring_transactions WHERE isActive = 1 AND nextDueEpochDay <= :epochDay")
    suspend fun getDueRules(epochDay: Long): List<RecurringTransactionEntity>

    @Query("SELECT * FROM recurring_transactions WHERE id = :id")
    suspend fun getRuleById(id: Long): RecurringTransactionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRule(rule: RecurringTransactionEntity): Long

    @Update
    suspend fun updateRule(rule: RecurringTransactionEntity)

    @Query("DELETE FROM recurring_transactions WHERE id = :id")
    suspend fun deleteRuleById(id: Long)

    @Query("DELETE FROM recurring_transactions")
    suspend fun deleteAllRules()

    // Pending items
    @Query("SELECT * FROM pending_recurring_items WHERE status = 'PENDING' ORDER BY dueEpochDay ASC")
    fun observePending(): Flow<List<PendingRecurringEntity>>

    @Query("SELECT * FROM pending_recurring_items")
    suspend fun getAllPendingOnce(): List<PendingRecurringEntity>

    @Query("SELECT * FROM pending_recurring_items WHERE id = :id")
    suspend fun getPendingById(id: Long): PendingRecurringEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPendingIgnore(item: PendingRecurringEntity): Long

    @Query("UPDATE pending_recurring_items SET status = :status WHERE id = :id")
    suspend fun updatePendingStatus(id: Long, status: String)

    @Query("DELETE FROM pending_recurring_items")
    suspend fun deleteAllPending()
}

@Dao
interface AuditLogDao {
    @Query("SELECT * FROM audit_logs ORDER BY createdAtMillis DESC LIMIT 500")
    fun observeLogs(): Flow<List<AuditLogEntity>>

    @Query("SELECT * FROM audit_logs ORDER BY createdAtMillis DESC")
    suspend fun getAllOnce(): List<AuditLogEntity>

    @Insert
    suspend fun insert(log: AuditLogEntity): Long

    @Insert
    suspend fun insertAll(logs: List<AuditLogEntity>)

    @Query("DELETE FROM audit_logs")
    suspend fun clearAll()
}

@Dao
interface CalendarNoteDao {
    @Query("SELECT * FROM calendar_notes ORDER BY dateEpochDay ASC, startTimeMinutes ASC, id ASC")
    fun observeAll(): Flow<List<CalendarNoteEntity>>

    @Query("SELECT * FROM calendar_notes WHERE externalEventId = :externalId LIMIT 1")
    suspend fun getByExternalId(externalId: Long): CalendarNoteEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(note: CalendarNoteEntity): Long

    @Query(
        """
        UPDATE calendar_notes
        SET title = :title,
            description = :description,
            dateEpochDay = :dateEpochDay,
            startTimeMinutes = :startTimeMinutes,
            endTimeMinutes = :endTimeMinutes,
            timeLabel = :timeLabel,
            parsedAmount = :parsedAmount,
            isDone = :isDone
        WHERE externalEventId = :externalId
        """
    )
    suspend fun updateByExternalId(
        externalId: Long,
        title: String,
        description: String,
        dateEpochDay: Long,
        startTimeMinutes: Int?,
        endTimeMinutes: Int?,
        timeLabel: String,
        parsedAmount: Long?,
        isDone: Boolean
    )

    @Query("UPDATE calendar_notes SET convertedTransactionId = :txId WHERE id = :noteId")
    suspend fun markConverted(noteId: Long, txId: Long)

    @Query("UPDATE calendar_notes SET isDismissed = 1 WHERE id = :noteId")
    suspend fun markDismissed(noteId: Long)

    @Query("DELETE FROM calendar_notes WHERE id = :id")
    suspend fun deleteById(id: Long)
}
