package com.mymoney.app.data.repository

import androidx.room.withTransaction
import com.mymoney.app.core.util.DateUtils
import com.mymoney.app.core.util.MoneyFormatter
import com.mymoney.app.data.local.MyMoneyDatabase
import com.mymoney.app.data.local.entity.*
import com.mymoney.app.domain.calculator.FinancialCalculator
import com.mymoney.app.domain.model.*
import com.mymoney.app.domain.repository.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class WalletRepositoryImpl(
    private val db: MyMoneyDatabase,
    private val onDataChanged: suspend () -> Unit = {}
) : WalletRepository {
    private val walletDao = db.walletDao()
    private val auditDao = db.auditLogDao()

    override fun observeWallets(): Flow<List<Wallet>> =
        walletDao.observeActiveWallets().map { list -> list.map { it.toDomain() } }

    override fun observeTransfers(): Flow<List<WalletTransfer>> =
        walletDao.observeTransfers().map { list -> list.map { it.toDomain() } }

    override suspend fun getWalletById(id: Long): Wallet? = walletDao.getById(id)?.toDomain()

    override suspend fun addWallet(
        name: String,
        type: WalletType,
        initialBalance: Long,
        startDateEpochDay: Long,
        note: String,
        colorHex: Long
    ): Long {
        val now = DateUtils.nowMillis()
        val id = db.withTransaction {
            val inserted = walletDao.insert(
                WalletEntity(
                    name = name.trim(),
                    type = type.name,
                    initialBalance = initialBalance,
                    startDateEpochDay = startDateEpochDay,
                    note = note.trim(),
                    colorHex = colorHex,
                    iconName = "wallet",
                    isArchived = false,
                    createdAtMillis = now
                )
            )
            auditDao.insert(
                AuditLogEntity(
                    actionType = AuditActionType.EDIT_INITIAL_BALANCE.name,
                    entitySummary = "Tạo ví: ${name.trim()}",
                    details = "Số dư ban đầu ${MoneyFormatter.formatAmount(initialBalance)}",
                    createdAtMillis = now
                )
            )
            inserted
        }
        onDataChanged()
        return id
    }

    override suspend fun updateWallet(
        id: Long,
        name: String,
        type: WalletType,
        initialBalance: Long,
        startDateEpochDay: Long,
        note: String,
        colorHex: Long
    ) {
        val now = DateUtils.nowMillis()
        db.withTransaction {
            val existing = walletDao.getById(id) ?: throw IllegalStateException("Không tìm thấy ví")
            walletDao.update(
                existing.copy(
                    name = name.trim(),
                    type = type.name,
                    initialBalance = initialBalance,
                    startDateEpochDay = startDateEpochDay,
                    note = note.trim(),
                    colorHex = colorHex
                )
            )
            if (existing.initialBalance != initialBalance) {
                auditDao.insert(
                    AuditLogEntity(
                        actionType = AuditActionType.EDIT_INITIAL_BALANCE.name,
                        entitySummary = "Cập nhật ví: ${name.trim()}",
                        details = "Số dư ban đầu: ${MoneyFormatter.formatAmount(existing.initialBalance)} → ${MoneyFormatter.formatAmount(initialBalance)}",
                        createdAtMillis = now
                    )
                )
            }
        }
        onDataChanged()
    }

    override suspend fun deleteWallet(id: Long) {
        db.withTransaction {
            walletDao.deleteById(id)
        }
        onDataChanged()
    }

    override suspend fun transferBetweenWallets(
        fromWalletId: Long,
        toWalletId: Long,
        amount: Long,
        dateEpochDay: Long,
        note: String
    ) {
        val err = FinancialCalculator.validateTransfer(fromWalletId, toWalletId, amount)
        require(err == null) { err ?: "Chuyển tiền không hợp lệ" }

        val now = DateUtils.nowMillis()
        db.withTransaction {
            val fromWallet = walletDao.getById(fromWalletId)
                ?: throw IllegalStateException("Không tìm thấy tài khoản nguồn")
            val toWallet = walletDao.getById(toWalletId)
                ?: throw IllegalStateException("Không tìm thấy tài khoản đích")

            walletDao.insertTransfer(
                WalletTransferEntity(
                    fromWalletId = fromWalletId,
                    toWalletId = toWalletId,
                    amount = amount,
                    dateEpochDay = dateEpochDay,
                    note = note.trim(),
                    createdAtMillis = now
                )
            )
            auditDao.insert(
                AuditLogEntity(
                    actionType = AuditActionType.TRANSFER.name,
                    entitySummary = "${fromWallet.name} → ${toWallet.name}",
                    details = "Chuyển ${MoneyFormatter.formatAmount(amount)} • ${DateUtils.formatDate(dateEpochDay)}",
                    createdAtMillis = now
                )
            )
        }
        onDataChanged()
    }
}

class CategoryRepositoryImpl(
    private val db: MyMoneyDatabase
) : CategoryRepository {
    private val categoryDao = db.categoryDao()

    override fun observeCategories(): Flow<List<Category>> =
        categoryDao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getCategoriesOnce(): List<Category> =
        categoryDao.getAllOnce().map { it.toDomain() }

    override suspend fun addCategory(
        name: String,
        type: TransactionType,
        group: CategoryGroup,
        iconName: String,
        colorHex: Long
    ): Long {
        require(name.isNotBlank()) { "Tên danh mục không được để trống" }
        return categoryDao.insert(
            CategoryEntity(
                name = name.trim(),
                type = type.name,
                groupName = group.name,
                iconName = iconName,
                colorHex = colorHex,
                isDefault = false
            )
        )
    }

    override suspend fun updateCategory(
        id: Long,
        name: String,
        group: CategoryGroup,
        iconName: String,
        colorHex: Long
    ) {
        require(name.isNotBlank()) { "Tên danh mục không được để trống" }
        val existing = categoryDao.getById(id) ?: throw IllegalStateException("Không tìm thấy danh mục")
        categoryDao.update(
            existing.copy(
                name = name.trim(),
                groupName = group.name,
                iconName = iconName,
                colorHex = colorHex
            )
        )
    }

    override suspend fun countTransactionsUsingCategory(categoryId: Long): Int =
        categoryDao.countTransactionsUsing(categoryId)

    override suspend fun deleteCategory(categoryId: Long, reassignToCategoryId: Long?) {
        db.withTransaction {
            val count = categoryDao.countTransactionsUsing(categoryId)
            if (count > 0) {
                require(reassignToCategoryId != null && reassignToCategoryId != categoryId) {
                    "Danh mục đang có $count giao dịch. Vui lòng chọn danh mục thay thế trước khi xóa."
                }
                categoryDao.reassignTransactions(categoryId, reassignToCategoryId)
            }
            categoryDao.deleteById(categoryId)
        }
    }
}

class BudgetRepositoryImpl(
    private val db: MyMoneyDatabase
) : BudgetRepository {
    private val budgetDao = db.budgetDao()

    override fun observeBudgets(): Flow<List<Budget>> =
        budgetDao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getBudgetsForMonth(yearMonth: String): List<Budget> =
        budgetDao.getForMonth(yearMonth).map { it.toDomain() }

    override suspend fun upsertBudget(
        id: Long?,
        name: String,
        categoryId: Long?,
        categoryGroup: CategoryGroup?,
        yearMonth: String,
        limitAmount: Long
    ): Long {
        require(limitAmount > 0L) { "Hạn mức ngân sách phải lớn hơn 0" }
        return budgetDao.upsert(
            BudgetEntity(
                id = id ?: 0L,
                name = name.trim(),
                categoryId = categoryId,
                categoryGroup = categoryGroup?.name,
                yearMonth = yearMonth,
                limitAmount = limitAmount,
                alert80Sent = false,
                alert100Sent = false,
                alertOverSent = false,
                createdAtMillis = DateUtils.nowMillis()
            )
        )
    }

    override suspend fun deleteBudget(id: Long) = budgetDao.deleteById(id)

    override suspend fun markAlertSent(
        budgetId: Long,
        alert80: Boolean,
        alert100: Boolean,
        alertOver: Boolean
    ) {
        budgetDao.updateAlertFlags(budgetId, alert80, alert100, alertOver)
    }
}

class RecurringRepositoryImpl(
    private val db: MyMoneyDatabase,
    private val onDataChanged: suspend () -> Unit = {}
) : RecurringRepository {
    private val recurringDao = db.recurringDao()
    private val txDao = db.transactionDao()
    private val auditDao = db.auditLogDao()

    override fun observeRecurringRules(): Flow<List<RecurringTransaction>> =
        recurringDao.observeRules().map { list -> list.map { it.toDomain() } }

    override fun observePendingItems(): Flow<List<PendingRecurringItem>> =
        recurringDao.observePending().map { list -> list.map { it.toDomain() } }

    override suspend fun addRecurringRule(rule: RecurringTransaction): Long =
        recurringDao.insertRule(RecurringTransactionEntity.fromDomain(rule.copy(createdAtMillis = DateUtils.nowMillis())))

    override suspend fun updateRecurringRule(rule: RecurringTransaction) =
        recurringDao.updateRule(RecurringTransactionEntity.fromDomain(rule))

    override suspend fun deleteRecurringRule(id: Long) = recurringDao.deleteRuleById(id)

    /**
     * Generates pending confirmations for any due recurring rules up to todayEpochDay.
     * IMPORTANT: Does NOT auto-add income or auto-deduct expense; awaits explicit user confirmation.
     */
    override suspend fun generateDuePendingItems(todayEpochDay: Long): List<PendingRecurringItem> {
        val created = mutableListOf<PendingRecurringItem>()
        val now = DateUtils.nowMillis()
        db.withTransaction {
            val dueRules = recurringDao.getDueRules(todayEpochDay)
            for (ruleEntity in dueRules) {
                var nextDue = ruleEntity.nextDueEpochDay
                var guard = 0
                while (nextDue <= todayEpochDay && guard < 12) {
                    val pendingEntity = PendingRecurringEntity(
                        recurringRuleId = ruleEntity.id,
                        dueEpochDay = nextDue,
                        type = ruleEntity.type,
                        title = ruleEntity.title,
                        amount = ruleEntity.amount,
                        expectedAmount = ruleEntity.expectedAmount,
                        categoryId = ruleEntity.categoryId,
                        walletId = ruleEntity.walletId,
                        note = ruleEntity.note,
                        status = PendingStatus.PENDING.name,
                        createdAtMillis = now
                    )
                    val rowId = recurringDao.insertPendingIgnore(pendingEntity)
                    if (rowId > 0L) {
                        created.add(pendingEntity.copy(id = rowId).toDomain())
                    }
                    nextDue = FinancialCalculator.computeNextDueEpochDay(
                        currentDueEpochDay = nextDue,
                        frequency = RecurrenceFrequency.valueOf(ruleEntity.frequency),
                        intervalValue = ruleEntity.intervalValue,
                        anchorDayOfMonth = ruleEntity.anchorDayOfMonth
                    )
                    guard++
                }
                if (nextDue != ruleEntity.nextDueEpochDay) {
                    recurringDao.updateRule(ruleEntity.copy(nextDueEpochDay = nextDue))
                }
            }
        }
        return created
    }

    override suspend fun confirmPendingItem(pendingId: Long) {
        val now = DateUtils.nowMillis()
        db.withTransaction {
            val item = recurringDao.getPendingById(pendingId) ?: return@withTransaction
            if (item.status != PendingStatus.PENDING.name) return@withTransaction

            val txType = TransactionType.valueOf(item.type)
            val txId = txDao.insert(
                TransactionEntity(
                    type = item.type,
                    title = item.title,
                    dateEpochDay = item.dueEpochDay,
                    categoryId = item.categoryId,
                    walletId = item.walletId,
                    expectedAmount = if (txType == TransactionType.INCOME) item.expectedAmount ?: item.amount else null,
                    actualAmount = item.amount,
                    note = item.note.ifBlank { "Từ giao dịch định kỳ" },
                    receiptUri = null,
                    isDeleted = false,
                    deletedAtMillis = null,
                    createdAtMillis = now,
                    updatedAtMillis = now,
                    recurringRuleId = item.recurringRuleId
                )
            )
            if (txType == TransactionType.INCOME && item.amount > 0L) {
                txDao.insertIncomePayment(
                    IncomePaymentEntity(
                        transactionId = txId,
                        amount = item.amount,
                        paidAtEpochDay = item.dueEpochDay,
                        paidAtMillis = now,
                        walletId = item.walletId,
                        note = "Xác nhận khoản thu định kỳ"
                    )
                )
            }
            recurringDao.updatePendingStatus(pendingId, PendingStatus.CONFIRMED.name)
            auditDao.insert(
                AuditLogEntity(
                    actionType = AuditActionType.ADD_TX.name,
                    entitySummary = "Xác nhận định kỳ: ${item.title}",
                    details = "${MoneyFormatter.formatAmount(item.amount)} • ${DateUtils.formatDate(item.dueEpochDay)}",
                    createdAtMillis = now
                )
            )
        }
        onDataChanged()
    }

    override suspend fun skipPendingItem(pendingId: Long) {
        recurringDao.updatePendingStatus(pendingId, PendingStatus.SKIPPED.name)
    }
}

class AuditLogRepositoryImpl(
    private val db: MyMoneyDatabase
) : AuditLogRepository {
    private val auditDao = db.auditLogDao()

    override fun observeLogs(): Flow<List<AuditLog>> =
        auditDao.observeLogs().map { list -> list.map { it.toDomain() } }

    override suspend fun log(actionType: AuditActionType, entitySummary: String, details: String) {
        auditDao.insert(
            AuditLogEntity(
                actionType = actionType.name,
                entitySummary = entitySummary,
                details = details,
                createdAtMillis = DateUtils.nowMillis()
            )
        )
    }

    override suspend fun clearAll() = auditDao.clearAll()
}
