package com.mymoney.app.data.repository

import androidx.room.withTransaction
import com.mymoney.app.core.util.DateUtils
import com.mymoney.app.core.util.MoneyFormatter
import com.mymoney.app.data.local.MyMoneyDatabase
import com.mymoney.app.data.local.entity.AuditLogEntity
import com.mymoney.app.data.local.entity.IncomePaymentEntity
import com.mymoney.app.data.local.entity.TransactionEntity
import com.mymoney.app.domain.calculator.FinancialCalculator
import com.mymoney.app.domain.model.AuditActionType
import com.mymoney.app.domain.model.IncomePayment
import com.mymoney.app.domain.model.TransactionRecord
import com.mymoney.app.domain.model.TransactionType
import com.mymoney.app.domain.repository.TransactionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class TransactionRepositoryImpl(
    private val db: MyMoneyDatabase,
    private val onDataChanged: suspend () -> Unit = {}
) : TransactionRepository {

    private val txDao = db.transactionDao()
    private val auditDao = db.auditLogDao()

    override fun observeActiveTransactions(): Flow<List<TransactionRecord>> =
        txDao.observeActive().map { list -> list.map { it.toDomain() } }

    override fun observeDeletedTransactions(): Flow<List<TransactionRecord>> =
        txDao.observeDeleted().map { list -> list.map { it.toDomain() } }

    override fun observeAllIncomePayments(): Flow<List<IncomePayment>> =
        txDao.observeAllIncomePayments().map { list -> list.map { it.toDomain() } }

    override fun observeIncomePaymentsForTransaction(transactionId: Long): Flow<List<IncomePayment>> =
        txDao.observeIncomePaymentsForTransaction(transactionId).map { list -> list.map { it.toDomain() } }

    override suspend fun getTransactionById(id: Long): TransactionRecord? =
        txDao.getById(id)?.toDomain()

    override suspend fun addIncome(
        title: String,
        dateEpochDay: Long,
        startTimeMinutes: Int?,
        endTimeMinutes: Int?,
        categoryId: Long?,
        walletId: Long?,
        expectedAmount: Long?,
        actualAmount: Long,
        note: String
    ): Long {
        val err = FinancialCalculator.validateIncomeAmounts(actualAmount, expectedAmount)
        require(err == null) { err ?: "Khoản thu không hợp lệ" }

        val now = DateUtils.nowMillis()
        val id = db.withTransaction {
            val insertedId = txDao.insert(
                TransactionEntity(
                    type = TransactionType.INCOME.name,
                    title = title,
                    dateEpochDay = dateEpochDay,
                    startTimeMinutes = startTimeMinutes,
                    endTimeMinutes = endTimeMinutes,
                    categoryId = categoryId,
                    walletId = walletId,
                    expectedAmount = expectedAmount,
                    actualAmount = actualAmount,
                    note = note,
                    receiptUri = null,
                    isDeleted = false,
                    deletedAtMillis = null,
                    createdAtMillis = now,
                    updatedAtMillis = now,
                    recurringRuleId = null
                )
            )
            if (actualAmount > 0L) {
                txDao.insertIncomePayment(
                    IncomePaymentEntity(
                        transactionId = insertedId,
                        amount = actualAmount,
                        paidAtEpochDay = dateEpochDay,
                        paidAtMillis = now,
                        walletId = walletId,
                        note = if (expectedAmount != null && actualAmount < expectedAmount) "Thanh toán lần đầu" else "Nhận thanh toán"
                    )
                )
            }
            auditDao.insert(
                AuditLogEntity(
                    actionType = AuditActionType.ADD_TX.name,
                    entitySummary = "Thu: $title",
                    details = "Thực nhận ${MoneyFormatter.formatAmount(actualAmount)}" +
                        (expectedAmount?.let { " / Dự kiến ${MoneyFormatter.formatAmount(it)}" } ?: ""),
                    createdAtMillis = now
                )
            )
            insertedId
        }
        onDataChanged()
        return id
    }

    override suspend fun updateIncome(
        id: Long,
        title: String,
        dateEpochDay: Long,
        startTimeMinutes: Int?,
        endTimeMinutes: Int?,
        categoryId: Long?,
        walletId: Long?,
        expectedAmount: Long?,
        actualAmount: Long,
        note: String
    ) {
        val err = FinancialCalculator.validateIncomeAmounts(actualAmount, expectedAmount)
        require(err == null) { err ?: "Khoản thu không hợp lệ" }

        val now = DateUtils.nowMillis()
        db.withTransaction {
            val existing = txDao.getById(id) ?: throw IllegalStateException("Không tìm thấy khoản thu")
            val paymentCount = txDao.countPaymentsForTransaction(id)
            val currentPaymentSum = txDao.sumPaymentsForTransaction(id)

            when {
                actualAmount == 0L -> {
                    txDao.deletePaymentsForTransaction(id)
                }
                paymentCount <= 1 -> {
                    txDao.deletePaymentsForTransaction(id)
                    txDao.insertIncomePayment(
                        IncomePaymentEntity(
                            transactionId = id,
                            amount = actualAmount,
                            paidAtEpochDay = dateEpochDay,
                            paidAtMillis = now,
                            walletId = walletId,
                            note = if (expectedAmount != null && actualAmount < expectedAmount) "Thanh toán một phần" else "Nhận thanh toán"
                        )
                    )
                }
                actualAmount > currentPaymentSum -> {
                    txDao.insertIncomePayment(
                        IncomePaymentEntity(
                            transactionId = id,
                            amount = actualAmount - currentPaymentSum,
                            paidAtEpochDay = dateEpochDay,
                            paidAtMillis = now,
                            walletId = walletId ?: existing.walletId,
                            note = "Điều chỉnh thực nhận"
                        )
                    )
                }
                actualAmount < currentPaymentSum -> {
                    txDao.deletePaymentsForTransaction(id)
                    txDao.insertIncomePayment(
                        IncomePaymentEntity(
                            transactionId = id,
                            amount = actualAmount,
                            paidAtEpochDay = dateEpochDay,
                            paidAtMillis = now,
                            walletId = walletId,
                            note = "Điều chỉnh thực nhận"
                        )
                    )
                }
            }

            txDao.update(
                existing.copy(
                    title = title,
                    dateEpochDay = dateEpochDay,
                    startTimeMinutes = startTimeMinutes,
                    endTimeMinutes = endTimeMinutes,
                    categoryId = categoryId,
                    walletId = walletId,
                    expectedAmount = expectedAmount,
                    actualAmount = actualAmount,
                    note = note,
                    updatedAtMillis = now
                )
            )
            auditDao.insert(
                AuditLogEntity(
                    actionType = AuditActionType.EDIT_TX.name,
                    entitySummary = "Sửa thu: $title",
                    details = "Thực nhận ${MoneyFormatter.formatAmount(actualAmount)} • Ngày ${DateUtils.formatDate(dateEpochDay)}",
                    createdAtMillis = now
                )
            )
        }
        onDataChanged()
    }

    override suspend fun addIncomePayment(
        transactionId: Long,
        amount: Long,
        paidAtEpochDay: Long,
        walletId: Long?,
        note: String
    ) {
        require(amount > 0L) { "Số tiền thanh toán phải lớn hơn 0" }
        val now = DateUtils.nowMillis()
        db.withTransaction {
            val existing = txDao.getById(transactionId) ?: throw IllegalStateException("Không tìm thấy khoản thu")
            val currentSum = txDao.sumPaymentsForTransaction(transactionId).coerceAtLeast(existing.actualAmount)
            val newActual = currentSum + amount
            val expected = existing.expectedAmount
            if (expected != null && newActual > expected) {
                throw IllegalArgumentException("Tổng thực nhận không được vượt quá dự kiến (${MoneyFormatter.formatAmount(expected)})")
            }

            txDao.insertIncomePayment(
                IncomePaymentEntity(
                    transactionId = transactionId,
                    amount = amount,
                    paidAtEpochDay = paidAtEpochDay,
                    paidAtMillis = now,
                    walletId = walletId ?: existing.walletId,
                    note = note.ifBlank { "Thanh toán bổ sung" }
                )
            )
            txDao.update(
                existing.copy(
                    actualAmount = newActual,
                    updatedAtMillis = now
                )
            )
            auditDao.insert(
                AuditLogEntity(
                    actionType = AuditActionType.INCOME_PAYMENT.name,
                    entitySummary = "Nhận tiền: ${existing.title}",
                    details = "+${MoneyFormatter.formatAmount(amount)} (Tổng: ${MoneyFormatter.formatAmount(newActual)})",
                    createdAtMillis = now
                )
            )
        }
        onDataChanged()
    }

    override suspend fun addExpense(
        title: String,
        amount: Long,
        dateEpochDay: Long,
        startTimeMinutes: Int?,
        endTimeMinutes: Int?,
        categoryId: Long?,
        walletId: Long?,
        note: String,
        receiptUri: String?
    ): Long {
        val err = FinancialCalculator.validateExpenseInput(amount, title)
        require(err == null) { err ?: "Khoản chi không hợp lệ" }

        val now = DateUtils.nowMillis()
        val id = db.withTransaction {
            val insertedId = txDao.insert(
                TransactionEntity(
                    type = TransactionType.EXPENSE.name,
                    title = title,
                    dateEpochDay = dateEpochDay,
                    startTimeMinutes = startTimeMinutes,
                    endTimeMinutes = endTimeMinutes,
                    categoryId = categoryId,
                    walletId = walletId,
                    expectedAmount = null,
                    actualAmount = amount,
                    note = note,
                    receiptUri = receiptUri,
                    isDeleted = false,
                    deletedAtMillis = null,
                    createdAtMillis = now,
                    updatedAtMillis = now,
                    recurringRuleId = null
                )
            )
            auditDao.insert(
                AuditLogEntity(
                    actionType = AuditActionType.ADD_TX.name,
                    entitySummary = "Chi: $title",
                    details = "${MoneyFormatter.formatAmount(amount)} • ${DateUtils.formatDate(dateEpochDay)}",
                    createdAtMillis = now
                )
            )
            insertedId
        }
        onDataChanged()
        return id
    }

    override suspend fun updateExpense(
        id: Long,
        title: String,
        amount: Long,
        dateEpochDay: Long,
        startTimeMinutes: Int?,
        endTimeMinutes: Int?,
        categoryId: Long?,
        walletId: Long?,
        note: String,
        receiptUri: String?
    ) {
        val err = FinancialCalculator.validateExpenseInput(amount, title)
        require(err == null) { err ?: "Khoản chi không hợp lệ" }

        val now = DateUtils.nowMillis()
        db.withTransaction {
            val existing = txDao.getById(id) ?: throw IllegalStateException("Không tìm thấy khoản chi")
            txDao.update(
                existing.copy(
                    title = title,
                    actualAmount = amount,
                    dateEpochDay = dateEpochDay,
                    startTimeMinutes = startTimeMinutes,
                    endTimeMinutes = endTimeMinutes,
                    categoryId = categoryId,
                    walletId = walletId,
                    note = note,
                    receiptUri = receiptUri,
                    updatedAtMillis = now
                )
            )
            auditDao.insert(
                AuditLogEntity(
                    actionType = AuditActionType.EDIT_TX.name,
                    entitySummary = "Sửa chi: $title",
                    details = "${MoneyFormatter.formatAmount(amount)} • ${DateUtils.formatDate(dateEpochDay)}",
                    createdAtMillis = now
                )
            )
        }
        onDataChanged()
    }

    override suspend fun softDeleteTransaction(id: Long) {
        val now = DateUtils.nowMillis()
        db.withTransaction {
            val existing = txDao.getById(id) ?: return@withTransaction
            txDao.softDelete(id, now)
            auditDao.insert(
                AuditLogEntity(
                    actionType = AuditActionType.DELETE_TX.name,
                    entitySummary = existing.title,
                    details = "Số tiền ${MoneyFormatter.formatAmount(existing.actualAmount)} chuyển vào thùng rác",
                    createdAtMillis = now
                )
            )
        }
        onDataChanged()
    }

    override suspend fun restoreTransaction(id: Long) {
        val now = DateUtils.nowMillis()
        db.withTransaction {
            val existing = txDao.getById(id) ?: return@withTransaction
            txDao.restore(id, now)
            auditDao.insert(
                AuditLogEntity(
                    actionType = AuditActionType.RESTORE_TX.name,
                    entitySummary = existing.title,
                    details = "Khôi phục giao dịch ${MoneyFormatter.formatAmount(existing.actualAmount)}",
                    createdAtMillis = now
                )
            )
        }
        onDataChanged()
    }

    override suspend fun permanentDeleteTransaction(id: Long) {
        val now = DateUtils.nowMillis()
        db.withTransaction {
            val existing = txDao.getById(id) ?: return@withTransaction
            txDao.permanentDelete(id)
            auditDao.insert(
                AuditLogEntity(
                    actionType = AuditActionType.PERMANENT_DELETE_TX.name,
                    entitySummary = existing.title,
                    details = "Xóa vĩnh viễn khỏi hệ thống",
                    createdAtMillis = now
                )
            )
        }
        onDataChanged()
    }

    override suspend fun emptyTrash() {
        val now = DateUtils.nowMillis()
        db.withTransaction {
            txDao.emptyTrash()
            auditDao.insert(
                AuditLogEntity(
                    actionType = AuditActionType.PERMANENT_DELETE_TX.name,
                    entitySummary = "Thùng rác",
                    details = "Đã dọn sạch toàn bộ thùng rác",
                    createdAtMillis = now
                )
            )
        }
        onDataChanged()
    }
}
