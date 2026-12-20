package com.mymoney.app.domain.calculator

import com.mymoney.app.core.util.DateUtils
import com.mymoney.app.domain.model.*
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.min

/**
 * Pure domain calculator for all MyMoney financial rules.
 * All money amounts are strictly in Long (VND) with zero floating-point arithmetic on balances.
 */
object FinancialCalculator {

    fun computeIncomeStatus(actualAmount: Long, expectedAmount: Long?): IncomeStatus {
        return when {
            actualAmount <= 0L -> IncomeStatus.UNPAID
            expectedAmount != null && actualAmount < expectedAmount -> IncomeStatus.PARTIALLY_PAID
            else -> IncomeStatus.PAID
        }
    }

    fun computeUnpaidAmount(actualAmount: Long, expectedAmount: Long?): Long {
        if (expectedAmount == null) return 0L
        return (expectedAmount - actualAmount).coerceAtLeast(0L)
    }

    fun validateIncomeAmounts(actualAmount: Long, expectedAmount: Long?): String? {
        if (actualAmount < 0L) return "Số tiền thực nhận không được âm"
        if (expectedAmount != null && expectedAmount < 0L) return "Số tiền dự kiến không được âm"
        if (expectedAmount != null && actualAmount > expectedAmount) {
            return "Số tiền thực nhận không được vượt quá số tiền dự kiến"
        }
        if (actualAmount == 0L && (expectedAmount == null || expectedAmount == 0L)) {
            return "Vui lòng nhập số tiền thực nhận hoặc số tiền dự kiến"
        }
        return null
    }

    fun validateExpenseInput(amount: Long?, title: String): String? {
        if (amount == null || amount <= 0L) return "Số tiền chi phải lớn hơn 0"
        if (title.isBlank()) return "Vui lòng nhập nội dung đã chi"
        return null
    }

    fun validateTransfer(fromWalletId: Long, toWalletId: Long, amount: Long?): String? {
        if (fromWalletId == toWalletId) return "Tài khoản nguồn và đích không được trùng nhau"
        if (amount == null || amount <= 0L) return "Số tiền chuyển phải lớn hơn 0"
        return null
    }

    /**
     * Computes each wallet's current balance:
     * Balance = InitialBalance + ActualIncomeReceived - TotalExpense + TransferIn - TransferOut
     *
     * Note: Soft-deleted transactions are strictly excluded.
     * Unpaid income (actualAmount == 0) contributes 0 to actualIncomeReceived.
     */
    fun computeWalletsWithBalances(
        wallets: List<Wallet>,
        transactions: List<TransactionRecord>,
        incomePayments: List<IncomePayment>,
        transfers: List<WalletTransfer>
    ): List<WalletWithBalance> {
        val activeTx = transactions.filter { !it.isDeleted }
        val activeIncomeIds = activeTx.asSequence()
            .filter { it.type == TransactionType.INCOME }
            .map { it.id }
            .toHashSet()

        // Group income payments per wallet when payments exist; fallback to transaction.actualAmount
        // only if an income has actualAmount > 0 and zero payment rows (e.g. legacy/imported data).
        val txWithPaymentRows = incomePayments.asSequence()
            .filter { it.transactionId in activeIncomeIds }
            .map { it.transactionId }
            .toHashSet()

        val incomeByWallet = mutableMapOf<Long, Long>()
        for (payment in incomePayments) {
            if (payment.transactionId in activeIncomeIds && payment.walletId != null) {
                incomeByWallet[payment.walletId] = (incomeByWallet[payment.walletId] ?: 0L) + payment.amount
            }
        }
        for (tx in activeTx) {
            if (tx.type == TransactionType.INCOME && tx.id !in txWithPaymentRows && tx.walletId != null && tx.actualAmount > 0L) {
                incomeByWallet[tx.walletId] = (incomeByWallet[tx.walletId] ?: 0L) + tx.actualAmount
            }
        }

        val expenseByWallet = mutableMapOf<Long, Long>()
        for (tx in activeTx) {
            if (tx.type == TransactionType.EXPENSE && tx.walletId != null) {
                expenseByWallet[tx.walletId] = (expenseByWallet[tx.walletId] ?: 0L) + tx.actualAmount
            }
        }

        val transferInByWallet = mutableMapOf<Long, Long>()
        val transferOutByWallet = mutableMapOf<Long, Long>()
        for (tr in transfers) {
            transferOutByWallet[tr.fromWalletId] = (transferOutByWallet[tr.fromWalletId] ?: 0L) + tr.amount
            transferInByWallet[tr.toWalletId] = (transferInByWallet[tr.toWalletId] ?: 0L) + tr.amount
        }

        return wallets.map { wallet ->
            val inc = incomeByWallet[wallet.id] ?: 0L
            val exp = expenseByWallet[wallet.id] ?: 0L
            val trIn = transferInByWallet[wallet.id] ?: 0L
            val trOut = transferOutByWallet[wallet.id] ?: 0L
            val current = wallet.initialBalance + inc - exp + trIn - trOut
            WalletWithBalance(
                wallet = wallet,
                actualIncomeTotal = inc,
                expenseTotal = exp,
                transferInTotal = trIn,
                transferOutTotal = trOut,
                currentBalance = current
            )
        }
    }

    /**
     * Computes overall system asset balance across all active wallets and all active transactions
     * (including any unassigned-wallet transactions if present).
     */
    fun computeTotalSystemBalance(
        wallets: List<Wallet>,
        transactions: List<TransactionRecord>
    ): Long {
        val initialSum = wallets.filter { !it.isArchived }.sumOf { it.initialBalance }
        val active = transactions.filter { !it.isDeleted }
        val totalIncome = active.filter { it.type == TransactionType.INCOME }.sumOf { it.actualAmount }
        val totalExpense = active.filter { it.type == TransactionType.EXPENSE }.sumOf { it.actualAmount }
        // Internal transfers sum to 0 globally (+in -out = 0)
        return initialSum + totalIncome - totalExpense
    }

    fun computeDaySummary(
        epochDay: Long,
        transactions: List<TransactionRecord>
    ): DaySummary {
        val dayTx = transactions.filter { !it.isDeleted && it.dateEpochDay == epochDay }
        val actualIncome = dayTx.filter { it.type == TransactionType.INCOME }.sumOf { it.actualAmount }
        val expectedIncome = dayTx.filter { it.type == TransactionType.INCOME }
            .sumOf { it.expectedAmount ?: it.actualAmount }
        val expense = dayTx.filter { it.type == TransactionType.EXPENSE }.sumOf { it.actualAmount }
        return DaySummary(
            epochDay = epochDay,
            actualIncome = actualIncome,
            expectedIncome = expectedIncome,
            expense = expense,
            netDifference = actualIncome - expense,
            transactions = dayTx.sortedWith(
                compareBy<TransactionRecord> { it.startTimeMinutes ?: Int.MAX_VALUE }
                    .thenBy { it.type.ordinal }
                    .thenByDescending { it.createdAtMillis }
            )
        )
    }

    fun computeFinancialOverview(
        transactionsInRange: List<TransactionRecord>,
        totalCurrentBalance: Long
    ): FinancialOverview {
        val active = transactionsInRange.filter { !it.isDeleted }
        val incomes = active.filter { it.type == TransactionType.INCOME }
        val expenses = active.filter { it.type == TransactionType.EXPENSE }

        val actualIncome = incomes.sumOf { it.actualAmount }
        val expectedIncome = incomes.sumOf { it.expectedAmount ?: it.actualAmount }
        val unpaidIncome = incomes.sumOf { computeUnpaidAmount(it.actualAmount, it.expectedAmount) }
        val totalExpense = expenses.sumOf { it.actualAmount }
        val net = actualIncome - totalExpense
        val savingsRate = if (actualIncome > 0L) {
            ((net * 100L) / actualIncome).toInt().coerceIn(-999, 100)
        } else {
            0
        }
        return FinancialOverview(
            actualIncome = actualIncome,
            expectedIncome = expectedIncome,
            unpaidIncome = unpaidIncome,
            totalExpense = totalExpense,
            netDifference = net,
            totalCurrentBalance = totalCurrentBalance,
            savingsRatePercent = savingsRate
        )
    }

    fun computeCategoryStats(
        transactionsInRange: List<TransactionRecord>,
        categories: List<Category>,
        type: TransactionType = TransactionType.EXPENSE
    ): List<CategoryStat> {
        val categoryMap = categories.associateBy { it.id }
        val filtered = transactionsInRange.filter { !it.isDeleted && it.type == type }
        val grandTotal = filtered.sumOf { it.actualAmount }

        return filtered.groupBy { it.categoryId }
            .map { (catId, txs) ->
                val cat = catId?.let { categoryMap[it] }
                val sum = txs.sumOf { it.actualAmount }
                val pct = if (grandTotal > 0L) ((sum * 100L) / grandTotal).toInt() else 0
                CategoryStat(
                    category = cat,
                    categoryName = cat?.name ?: "Khác",
                    colorHex = cat?.colorHex ?: 0xFF64748BL,
                    totalAmount = sum,
                    percentage = pct,
                    transactionCount = txs.size,
                    transactions = txs.sortedByDescending { it.dateEpochDay }
                )
            }
            .sortedByDescending { it.totalAmount }
    }

    fun computeMonthlyComparison(
        allTransactions: List<TransactionRecord>,
        endYearMonth: YearMonth,
        monthCount: Int = 6
    ): List<MonthlyBarPoint> {
        val active = allTransactions.filter { !it.isDeleted }
        val months = (monthCount - 1 downTo 0).map { offset -> endYearMonth.minusMonths(offset.toLong()) }
        return months.map { ym ->
            val start = ym.atDay(1).toEpochDay()
            val end = ym.atEndOfMonth().toEpochDay()
            val inMonth = active.filter { it.dateEpochDay in start..end }
            val inc = inMonth.filter { it.type == TransactionType.INCOME }.sumOf { it.actualAmount }
            val exp = inMonth.filter { it.type == TransactionType.EXPENSE }.sumOf { it.actualAmount }
            MonthlyBarPoint(
                yearMonthKey = DateUtils.yearMonthKey(ym),
                label = "T${ym.monthValue}",
                income = inc,
                expense = exp
            )
        }
    }

    fun computeBalanceTrend(
        wallets: List<Wallet>,
        allTransactions: List<TransactionRecord>,
        startEpochDay: Long,
        endEpochDay: Long
    ): List<BalanceTrendPoint> {
        val active = allTransactions.filter { !it.isDeleted }
        val initialSum = wallets.filter { !it.isArchived }.sumOf { it.initialBalance }

        // Balance before startEpochDay
        var runningBalance = initialSum +
            active.filter { it.dateEpochDay < startEpochDay && it.type == TransactionType.INCOME }.sumOf { it.actualAmount } -
            active.filter { it.dateEpochDay < startEpochDay && it.type == TransactionType.EXPENSE }.sumOf { it.actualAmount }

        val byDay = active.filter { it.dateEpochDay in startEpochDay..endEpochDay }.groupBy { it.dateEpochDay }
        val totalDays = (endEpochDay - startEpochDay).toInt() + 1
        val step = when {
            totalDays <= 31 -> 1L
            totalDays <= 120 -> 5L
            else -> 15L
        }

        val points = mutableListOf<BalanceTrendPoint>()
        var cumulativeNet = 0L
        var day = startEpochDay
        while (day <= endEpochDay) {
            val bucketEnd = min(day + step - 1, endEpochDay)
            var bucketNet = 0L
            for (d in day..bucketEnd) {
                val txs = byDay[d].orEmpty()
                val inc = txs.filter { it.type == TransactionType.INCOME }.sumOf { it.actualAmount }
                val exp = txs.filter { it.type == TransactionType.EXPENSE }.sumOf { it.actualAmount }
                bucketNet += (inc - exp)
            }
            runningBalance += bucketNet
            cumulativeNet += bucketNet
            points.add(
                BalanceTrendPoint(
                    epochDay = bucketEnd,
                    label = DateUtils.formatShortDate(bucketEnd),
                    balance = runningBalance,
                    cumulativeNet = cumulativeNet
                )
            )
            day = bucketEnd + 1
        }
        return points
    }

    fun computeBudgetStatus(
        budget: Budget,
        transactions: List<TransactionRecord>,
        categories: List<Category>
    ): BudgetStatus {
        val ym = DateUtils.parseYearMonthKey(budget.yearMonth)
        val start = ym.atDay(1).toEpochDay()
        val end = ym.atEndOfMonth().toEpochDay()
        val categoryMap = categories.associateBy { it.id }

        val matchingExpenses = transactions.filter { tx ->
            !tx.isDeleted &&
                tx.type == TransactionType.EXPENSE &&
                tx.dateEpochDay in start..end &&
                when {
                    budget.categoryId != null -> tx.categoryId == budget.categoryId
                    budget.categoryGroup != null -> {
                        val cat = tx.categoryId?.let { categoryMap[it] }
                        cat?.group == budget.categoryGroup
                    }
                    else -> true // Whole-month budget
                }
        }

        val spent = matchingExpenses.sumOf { it.actualAmount }
        val remaining = budget.limitAmount - spent
        val pct = if (budget.limitAmount > 0L) ((spent * 100L) / budget.limitAmount).toInt() else 0
        val level = when {
            spent > budget.limitAmount -> BudgetAlertLevel.EXCEEDED
            pct >= 100 -> BudgetAlertLevel.REACHED_100
            pct >= 80 -> BudgetAlertLevel.WARNING_80
            else -> BudgetAlertLevel.NORMAL
        }
        return BudgetStatus(
            budget = budget,
            spentAmount = spent,
            remainingAmount = remaining,
            usagePercent = pct,
            alertLevel = level,
            category = budget.categoryId?.let { categoryMap[it] }
        )
    }

    /**
     * Computes next due epochDay for a recurring rule while preserving anchor day-of-month
     * across month-ends and leap years (e.g., anchor 31: Jan 31 -> Feb 28/29 -> Mar 31).
     */
    fun computeNextDueEpochDay(
        currentDueEpochDay: Long,
        frequency: RecurrenceFrequency,
        intervalValue: Int,
        anchorDayOfMonth: Int
    ): Long {
        val step = intervalValue.coerceAtLeast(1).toLong()
        val current = LocalDate.ofEpochDay(currentDueEpochDay)
        val nextDate = when (frequency) {
            RecurrenceFrequency.DAILY -> current.plusDays(step)
            RecurrenceFrequency.WEEKLY -> current.plusWeeks(step)
            RecurrenceFrequency.MONTHLY -> {
                val targetMonth = YearMonth.from(current).plusMonths(step)
                val day = min(anchorDayOfMonth.coerceIn(1, 31), targetMonth.lengthOfMonth())
                targetMonth.atDay(day)
            }
            RecurrenceFrequency.YEARLY -> {
                val nextYearMonth = YearMonth.of(current.year + step.toInt(), current.month)
                val day = min(anchorDayOfMonth.coerceIn(1, 31), nextYearMonth.lengthOfMonth())
                nextYearMonth.atDay(day)
            }
            RecurrenceFrequency.CUSTOM_DAYS -> current.plusDays(step)
        }
        return nextDate.toEpochDay()
    }

    fun filterTransactions(
        transactions: List<TransactionRecord>,
        filter: SearchFilter
    ): List<TransactionRecord> {
        val q = filter.query.trim().lowercase()
        return transactions.filter { tx ->
            if (tx.isDeleted) return@filter false
            if (filter.type != null && tx.type != filter.type) return@filter false
            if (filter.categoryId != null && tx.categoryId != filter.categoryId) return@filter false
            if (filter.walletId != null && tx.walletId != filter.walletId) return@filter false
            if (filter.startEpochDay != null && tx.dateEpochDay < filter.startEpochDay) return@filter false
            if (filter.endEpochDay != null && tx.dateEpochDay > filter.endEpochDay) return@filter false
            if (filter.minAmount != null && tx.actualAmount < filter.minAmount) return@filter false
            if (filter.maxAmount != null && tx.actualAmount > filter.maxAmount) return@filter false
            if (filter.incomeStatus != null) {
                if (tx.type != TransactionType.INCOME) return@filter false
                if (computeIncomeStatus(tx.actualAmount, tx.expectedAmount) != filter.incomeStatus) return@filter false
            }
            if (q.isNotEmpty()) {
                val matchText = tx.title.lowercase().contains(q) ||
                    tx.note.lowercase().contains(q) ||
                    tx.actualAmount.toString().contains(q)
                if (!matchText) return@filter false
            }
            true
        }.sortedByDescending { it.dateEpochDay }
    }
}
