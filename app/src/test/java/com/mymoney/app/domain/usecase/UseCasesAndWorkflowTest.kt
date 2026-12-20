package com.mymoney.app.domain.usecase

import com.mymoney.app.domain.calculator.FinancialCalculator
import com.mymoney.app.domain.model.*
import com.mymoney.app.domain.repository.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class UseCasesAndWorkflowTest {

    private class FakeTransactionRepo : TransactionRepository {
        private var nextTxId = 1L
        private var nextPayId = 1L
        val txs = MutableStateFlow<List<TransactionRecord>>(emptyList())
        val payments = MutableStateFlow<List<IncomePayment>>(emptyList())

        override fun observeActiveTransactions(): Flow<List<TransactionRecord>> =
            txs.map { list -> list.filter { !it.isDeleted } }

        override fun observeDeletedTransactions(): Flow<List<TransactionRecord>> =
            txs.map { list -> list.filter { it.isDeleted } }

        override fun observeAllIncomePayments(): Flow<List<IncomePayment>> = payments

        override fun observeIncomePaymentsForTransaction(transactionId: Long): Flow<List<IncomePayment>> =
            payments.map { list -> list.filter { it.transactionId == transactionId } }

        override suspend fun getTransactionById(id: Long): TransactionRecord? =
            txs.value.firstOrNull { it.id == id }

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
            val id = nextTxId++
            val record = TransactionRecord(
                id = id,
                type = TransactionType.INCOME,
                title = title,
                dateEpochDay = dateEpochDay,
                startTimeMinutes = startTimeMinutes,
                endTimeMinutes = endTimeMinutes,
                categoryId = categoryId,
                walletId = walletId,
                expectedAmount = expectedAmount,
                actualAmount = actualAmount,
                note = note
            )
            txs.value = txs.value + record
            if (actualAmount > 0L) {
                payments.value = payments.value + IncomePayment(
                    id = nextPayId++,
                    transactionId = id,
                    amount = actualAmount,
                    paidAtEpochDay = dateEpochDay,
                    paidAtMillis = 1L,
                    walletId = walletId,
                    note = "Lần 1"
                )
            }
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
            payments.value = payments.value.filterNot { it.transactionId == id }
            if (actualAmount > 0L) {
                payments.value = payments.value + IncomePayment(
                    id = nextPayId++,
                    transactionId = id,
                    amount = actualAmount,
                    paidAtEpochDay = dateEpochDay,
                    paidAtMillis = 3L,
                    walletId = walletId,
                    note = "Cập nhật"
                )
            }
            txs.value = txs.value.map {
                if (it.id == id) {
                    it.copy(
                        title = title,
                        dateEpochDay = dateEpochDay,
                        startTimeMinutes = startTimeMinutes,
                        endTimeMinutes = endTimeMinutes,
                        categoryId = categoryId,
                        walletId = walletId,
                        expectedAmount = expectedAmount,
                        actualAmount = actualAmount,
                        note = note
                    )
                } else it
            }
        }

        override suspend fun addIncomePayment(
            transactionId: Long,
            amount: Long,
            paidAtEpochDay: Long,
            walletId: Long?,
            note: String
        ) {
            val existing = getTransactionById(transactionId)!!
            val newActual = existing.actualAmount + amount
            payments.value = payments.value + IncomePayment(
                id = nextPayId++,
                transactionId = transactionId,
                amount = amount,
                paidAtEpochDay = paidAtEpochDay,
                paidAtMillis = 2L,
                walletId = walletId,
                note = note
            )
            txs.value = txs.value.map { if (it.id == transactionId) it.copy(actualAmount = newActual) else it }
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
            val id = nextTxId++
            txs.value = txs.value + TransactionRecord(
                id = id,
                type = TransactionType.EXPENSE,
                title = title,
                dateEpochDay = dateEpochDay,
                startTimeMinutes = startTimeMinutes,
                endTimeMinutes = endTimeMinutes,
                categoryId = categoryId,
                walletId = walletId,
                actualAmount = amount,
                note = note,
                receiptUri = receiptUri
            )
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
            txs.value = txs.value.map {
                if (it.id == id) it.copy(title = title, actualAmount = amount, dateEpochDay = dateEpochDay, startTimeMinutes = startTimeMinutes, endTimeMinutes = endTimeMinutes, categoryId = categoryId, walletId = walletId, note = note, receiptUri = receiptUri)
                else it
            }
        }

        override suspend fun softDeleteTransaction(id: Long) {
            txs.value = txs.value.map { if (it.id == id) it.copy(isDeleted = true, deletedAtMillis = 100L) else it }
        }

        override suspend fun restoreTransaction(id: Long) {
            txs.value = txs.value.map { if (it.id == id) it.copy(isDeleted = false, deletedAtMillis = null) else it }
        }

        override suspend fun permanentDeleteTransaction(id: Long) {
            txs.value = txs.value.filterNot { it.id == id }
        }

        override suspend fun emptyTrash() {
            txs.value = txs.value.filterNot { it.isDeleted }
        }
    }

    private class FakeWalletRepo : WalletRepository {
        val wallets = MutableStateFlow(
            listOf(
                Wallet(id = 1, name = "Tiền mặt", type = WalletType.CASH, initialBalance = 2_000_000L, startDateEpochDay = 1L),
                Wallet(id = 2, name = "MB Bank", type = WalletType.BANK, initialBalance = 5_000_000L, startDateEpochDay = 1L)
            )
        )
        val transfers = MutableStateFlow<List<WalletTransfer>>(emptyList())
        private var nextTrId = 1L

        override fun observeWallets(): Flow<List<Wallet>> = wallets
        override fun observeTransfers(): Flow<List<WalletTransfer>> = transfers
        override suspend fun getWalletById(id: Long): Wallet? = wallets.value.firstOrNull { it.id == id }
        override suspend fun addWallet(name: String, type: WalletType, initialBalance: Long, startDateEpochDay: Long, note: String, colorHex: Long): Long = 0L
        override suspend fun updateWallet(id: Long, name: String, type: WalletType, initialBalance: Long, startDateEpochDay: Long, note: String, colorHex: Long) {}
        override suspend fun deleteWallet(id: Long) {}
        override suspend fun transferBetweenWallets(fromWalletId: Long, toWalletId: Long, amount: Long, dateEpochDay: Long, note: String) {
            transfers.value = transfers.value + WalletTransfer(
                id = nextTrId++,
                fromWalletId = fromWalletId,
                toWalletId = toWalletId,
                amount = amount,
                dateEpochDay = dateEpochDay,
                note = note
            )
        }
    }

    private class FakeBudgetRepo : BudgetRepository {
        val budgets = MutableStateFlow<List<Budget>>(emptyList())
        override fun observeBudgets(): Flow<List<Budget>> = budgets
        override suspend fun getBudgetsForMonth(yearMonth: String): List<Budget> = budgets.value.filter { it.yearMonth == yearMonth }
        override suspend fun upsertBudget(id: Long?, name: String, categoryId: Long?, categoryGroup: CategoryGroup?, yearMonth: String, limitAmount: Long): Long {
            val newId = id ?: ((budgets.value.maxOfOrNull { it.id } ?: 0L) + 1L)
            budgets.value = budgets.value.filterNot { it.id == newId } + Budget(id = newId, name = name, categoryId = categoryId, categoryGroup = categoryGroup, yearMonth = yearMonth, limitAmount = limitAmount)
            return newId
        }
        override suspend fun deleteBudget(id: Long) { budgets.value = budgets.value.filterNot { it.id == id } }
        override suspend fun markAlertSent(budgetId: Long, alert80: Boolean, alert100: Boolean, alertOver: Boolean) {
            budgets.value = budgets.value.map {
                if (it.id == budgetId) it.copy(alert80Sent = alert80, alert100Sent = alert100, alertOverSent = alertOver)
                else it
            }
        }
    }

    private class FakeCategoryRepo : CategoryRepository {
        val cats = MutableStateFlow(listOf(Category(id = 1, name = "Ăn uống", type = TransactionType.EXPENSE, group = CategoryGroup.ESSENTIAL)))
        override fun observeCategories(): Flow<List<Category>> = cats
        override suspend fun getCategoriesOnce(): List<Category> = cats.value
        override suspend fun addCategory(name: String, type: TransactionType, group: CategoryGroup, iconName: String, colorHex: Long): Long = 0L
        override suspend fun updateCategory(id: Long, name: String, group: CategoryGroup, iconName: String, colorHex: Long) {}
        override suspend fun countTransactionsUsingCategory(categoryId: Long): Int = 0
        override suspend fun deleteCategory(categoryId: Long, reassignToCategoryId: Long?) {}
    }

    @Test
    fun `multi installment salary income updates status from partial to paid and blocks overpayment`() = runTest {
        val txRepo = FakeTransactionRepo()
        val addIncome = AddIncomeUseCase(txRepo)
        val addPayment = AddIncomePaymentUseCase(txRepo)
        val day = LocalDate.of(2026, 12, 5).toEpochDay()

        // Lần 1: Lương tháng 12 dự kiến 10tr, thực nhận 5tr
        val idRes = addIncome("Lương tháng 12", day, 8 * 60, 17 * 60, 10L, 2L, 10_000_000L, 5_000_000L, "Đợt 1")
        assertTrue(idRes.isSuccess)
        val id = idRes.getOrThrow()

        var tx = txRepo.getTransactionById(id)!!
        assertEquals(IncomeStatus.PARTIALLY_PAID, FinancialCalculator.computeIncomeStatus(tx.actualAmount, tx.expectedAmount))

        // Overpayment attempt (6tr > remaining 5tr) must fail!
        val overRes = addPayment(id, 6_000_000L, day + 5, 2L, "Vượt")
        assertTrue(overRes.isFailure)

        // Lần 2: Nhận thêm 5tr -> Đã thanh toán đủ, không cộng trùng
        val secondRes = addPayment(id, 5_000_000L, day + 10, 2L, "Đợt 2")
        assertTrue(secondRes.isSuccess)

        tx = txRepo.getTransactionById(id)!!
        assertEquals(10_000_000L, tx.actualAmount)
        assertEquals(IncomeStatus.PAID, FinancialCalculator.computeIncomeStatus(tx.actualAmount, tx.expectedAmount))
        assertEquals(2, txRepo.observeIncomePaymentsForTransaction(id).first().size)

        // Sửa trực tiếp số tiền thực nhận xuống 0 rồi nhập lại 7tr
        txRepo.updateIncome(id, "Lương tháng 12", day, 8 * 60, 17 * 60, 10L, 2L, 10_000_000L, 0L, "Đặt lại")
        assertEquals(0L, txRepo.getTransactionById(id)?.actualAmount)
        assertEquals(IncomeStatus.UNPAID, FinancialCalculator.computeIncomeStatus(0L, 10_000_000L))
        assertTrue(txRepo.observeIncomePaymentsForTransaction(id).first().isEmpty())

        txRepo.updateIncome(id, "Lương tháng 12", day, 9 * 60, 18 * 60, 10L, 2L, 10_000_000L, 7_000_000L, "Nhập lại")
        assertEquals(7_000_000L, txRepo.getTransactionById(id)?.actualAmount)
        assertEquals(9 * 60, txRepo.getTransactionById(id)?.startTimeMinutes)
        assertEquals(18 * 60, txRepo.getTransactionById(id)?.endTimeMinutes)
        assertEquals(IncomeStatus.PARTIALLY_PAID, FinancialCalculator.computeIncomeStatus(7_000_000L, 10_000_000L))
        assertEquals(1, txRepo.observeIncomePaymentsForTransaction(id).first().size)
    }

    @Test
    fun `expense add edit soft-delete and restore keeps totals consistent`() = runTest {
        val txRepo = FakeTransactionRepo()
        val addExpense = AddExpenseUseCase(txRepo)
        val day = LocalDate.of(2026, 12, 14).toEpochDay()

        val id = addExpense("Mua đồ cá nhân", 150_000L, day, null, null, 1L, 1L, "", null).getOrThrow()
        assertEquals(1, txRepo.observeActiveTransactions().first().size)

        txRepo.updateExpense(id, "Mua đồ cá nhân", 200_000L, day, 10 * 60, 11 * 60, 1L, 1L, "Đã sửa", null)
        assertEquals(200_000L, txRepo.getTransactionById(id)?.actualAmount)
        assertEquals(10 * 60, txRepo.getTransactionById(id)?.startTimeMinutes)

        txRepo.softDeleteTransaction(id)
        assertEquals(0, txRepo.observeActiveTransactions().first().size)
        assertEquals(1, txRepo.observeDeletedTransactions().first().size)

        txRepo.restoreTransaction(id)
        assertEquals(1, txRepo.observeActiveTransactions().first().size)
        assertEquals(0, txRepo.observeDeletedTransactions().first().size)
    }

    @Test
    fun `wallet transfer rejects same wallet and preserves total balance`() = runTest {
        val walletRepo = FakeWalletRepo()
        val txRepo = FakeTransactionRepo()
        val transferUseCase = TransferBetweenWalletsUseCase(walletRepo)
        val observeWallets = ObserveWalletsWithBalancesUseCase(walletRepo, txRepo)
        val day = LocalDate.of(2026, 12, 14).toEpochDay()

        // Same wallet must fail
        assertTrue(transferUseCase(1L, 1L, 500_000L, day, "").isFailure)

        // Valid transfer 1M from MB Bank (2) to Cash (1)
        assertTrue(transferUseCase(2L, 1L, 1_000_000L, day, "Rút tiền").isSuccess)
        val list = observeWallets().first()
        assertEquals(3_000_000L, list.first { it.wallet.id == 1L }.currentBalance)
        assertEquals(4_000_000L, list.first { it.wallet.id == 2L }.currentBalance)
        assertEquals(7_000_000L, list.sumOf { it.currentBalance })
    }

    @Test
    fun `budget alert evaluation triggers once per threshold without spamming`() = runTest {
        val txRepo = FakeTransactionRepo()
        val budgetRepo = FakeBudgetRepo()
        val catRepo = FakeCategoryRepo()
        val evaluate = EvaluateBudgetsAndNotifyUseCase(budgetRepo, txRepo, catRepo)

        val day = LocalDate.of(2026, 12, 14).toEpochDay()
        budgetRepo.upsertBudget(null, "Ăn uống", 1L, null, "2026-12", 1_000_000L)
        txRepo.addExpense("Ăn trưa", 850_000L, day, null, null, 1L, 1L, "", null)

        // First evaluation fires 80% warning
        val firstAlerts = evaluate("2026-12")
        assertEquals(1, firstAlerts.size)
        assertEquals(BudgetAlertLevel.WARNING_80, firstAlerts.first().levelToNotify)

        // Second evaluation at same level must NOT re-notify
        val repeatAlerts = evaluate("2026-12")
        assertTrue(repeatAlerts.isEmpty())

        // Crossing 100%+ fires EXCEEDED once
        txRepo.addExpense("Ăn tối", 250_000L, day, null, null, 1L, 1L, "", null)
        val overAlerts = evaluate("2026-12")
        assertEquals(1, overAlerts.size)
        assertEquals(BudgetAlertLevel.EXCEEDED, overAlerts.first().levelToNotify)
    }
}
