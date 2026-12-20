package com.mymoney.app.domain.usecase

import com.mymoney.app.domain.calculator.FinancialCalculator
import com.mymoney.app.domain.model.*
import com.mymoney.app.domain.repository.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first

class AddIncomeUseCase(
    private val transactionRepository: TransactionRepository
) {
    suspend operator fun invoke(
        title: String,
        dateEpochDay: Long,
        startTimeMinutes: Int? = null,
        endTimeMinutes: Int? = null,
        categoryId: Long?,
        walletId: Long?,
        expectedAmount: Long?,
        actualAmount: Long,
        note: String
    ): Result<Long> {
        if (title.isBlank()) {
            return Result.failure(IllegalArgumentException("Vui lòng nhập tên khoản thu"))
        }
        val err = FinancialCalculator.validateIncomeAmounts(actualAmount, expectedAmount)
        if (err != null) {
            return Result.failure(IllegalArgumentException(err))
        }
        return runCatching {
            transactionRepository.addIncome(
                title = title.trim(),
                dateEpochDay = dateEpochDay,
                startTimeMinutes = startTimeMinutes,
                endTimeMinutes = endTimeMinutes,
                categoryId = categoryId,
                walletId = walletId,
                expectedAmount = expectedAmount,
                actualAmount = actualAmount,
                note = note.trim()
            )
        }
    }
}

class AddIncomePaymentUseCase(
    private val transactionRepository: TransactionRepository
) {
    suspend operator fun invoke(
        transactionId: Long,
        amount: Long,
        paidAtEpochDay: Long,
        walletId: Long?,
        note: String
    ): Result<Unit> {
        if (amount <= 0L) {
            return Result.failure(IllegalArgumentException("Số tiền thanh toán phải lớn hơn 0"))
        }
        val tx = transactionRepository.getTransactionById(transactionId)
            ?: return Result.failure(IllegalStateException("Không tìm thấy khoản thu"))
        if (tx.type != TransactionType.INCOME || tx.isDeleted) {
            return Result.failure(IllegalStateException("Giao dịch không hợp lệ"))
        }
        val expected = tx.expectedAmount
        if (expected != null && tx.actualAmount + amount > expected) {
            val remaining = (expected - tx.actualAmount).coerceAtLeast(0L)
            return Result.failure(
                IllegalArgumentException("Số tiền nhận thêm vượt quá phần còn lại ($remaining VNĐ)")
            )
        }
        return runCatching {
            transactionRepository.addIncomePayment(
                transactionId = transactionId,
                amount = amount,
                paidAtEpochDay = paidAtEpochDay,
                walletId = walletId,
                note = note.trim()
            )
        }
    }
}

class AddExpenseUseCase(
    private val transactionRepository: TransactionRepository
) {
    suspend operator fun invoke(
        title: String,
        amount: Long?,
        dateEpochDay: Long,
        startTimeMinutes: Int? = null,
        endTimeMinutes: Int? = null,
        categoryId: Long?,
        walletId: Long?,
        note: String,
        receiptUri: String?
    ): Result<Long> {
        val err = FinancialCalculator.validateExpenseInput(amount, title)
        if (err != null) {
            return Result.failure(IllegalArgumentException(err))
        }
        return runCatching {
            transactionRepository.addExpense(
                title = title.trim(),
                amount = amount!!,
                dateEpochDay = dateEpochDay,
                startTimeMinutes = startTimeMinutes,
                endTimeMinutes = endTimeMinutes,
                categoryId = categoryId,
                walletId = walletId,
                note = note.trim(),
                receiptUri = receiptUri
            )
        }
    }
}

class TransferBetweenWalletsUseCase(
    private val walletRepository: WalletRepository
) {
    suspend operator fun invoke(
        fromWalletId: Long,
        toWalletId: Long,
        amount: Long?,
        dateEpochDay: Long,
        note: String
    ): Result<Unit> {
        val err = FinancialCalculator.validateTransfer(fromWalletId, toWalletId, amount)
        if (err != null) {
            return Result.failure(IllegalArgumentException(err))
        }
        return runCatching {
            walletRepository.transferBetweenWallets(
                fromWalletId = fromWalletId,
                toWalletId = toWalletId,
                amount = amount!!,
                dateEpochDay = dateEpochDay,
                note = note.trim()
            )
        }
    }
}

class ObserveWalletsWithBalancesUseCase(
    private val walletRepository: WalletRepository,
    private val transactionRepository: TransactionRepository
) {
    operator fun invoke(): Flow<List<WalletWithBalance>> {
        return combine(
            walletRepository.observeWallets(),
            transactionRepository.observeActiveTransactions(),
            transactionRepository.observeAllIncomePayments(),
            walletRepository.observeTransfers()
        ) { wallets, transactions, payments, transfers ->
            FinancialCalculator.computeWalletsWithBalances(
                wallets = wallets,
                transactions = transactions,
                incomePayments = payments,
                transfers = transfers
            )
        }
    }
}

class EvaluateBudgetsAndNotifyUseCase(
    private val budgetRepository: BudgetRepository,
    private val transactionRepository: TransactionRepository,
    private val categoryRepository: CategoryRepository
) {
    data class BudgetAlertEvent(
        val budgetStatus: BudgetStatus,
        val levelToNotify: BudgetAlertLevel
    )

    suspend operator fun invoke(yearMonth: String): List<BudgetAlertEvent> {
        val budgets = budgetRepository.getBudgetsForMonth(yearMonth)
        if (budgets.isEmpty()) return emptyList()
        val transactions = transactionRepository.observeActiveTransactions().first()
        val categories = categoryRepository.getCategoriesOnce()

        val events = mutableListOf<BudgetAlertEvent>()
        for (budget in budgets) {
            val status = FinancialCalculator.computeBudgetStatus(budget, transactions, categories)
            when (status.alertLevel) {
                BudgetAlertLevel.EXCEEDED -> if (!budget.alertOverSent) {
                    events.add(BudgetAlertEvent(status, BudgetAlertLevel.EXCEEDED))
                    budgetRepository.markAlertSent(budget.id, alert80 = true, alert100 = true, alertOver = true)
                }
                BudgetAlertLevel.REACHED_100 -> if (!budget.alert100Sent) {
                    events.add(BudgetAlertEvent(status, BudgetAlertLevel.REACHED_100))
                    budgetRepository.markAlertSent(budget.id, alert80 = true, alert100 = true, alertOver = budget.alertOverSent)
                }
                BudgetAlertLevel.WARNING_80 -> if (!budget.alert80Sent) {
                    events.add(BudgetAlertEvent(status, BudgetAlertLevel.WARNING_80))
                    budgetRepository.markAlertSent(budget.id, alert80 = true, alert100 = budget.alert100Sent, alertOver = budget.alertOverSent)
                }
                BudgetAlertLevel.NORMAL -> Unit
            }
        }
        return events
    }
}
