package com.mymoney.app.domain.calculator

import com.mymoney.app.core.util.CurrencyStyle
import com.mymoney.app.core.util.DateUtils
import com.mymoney.app.core.util.MoneyFormatter
import com.mymoney.app.core.util.PinHasher
import com.mymoney.app.domain.model.*
import org.junit.Assert.*
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

class FinancialCalculatorTest {

    @Test
    fun `income status and unpaid calculation handle unpaid partial and paid`() {
        assertEquals(IncomeStatus.UNPAID, FinancialCalculator.computeIncomeStatus(0L, 10_000_000L))
        assertEquals(10_000_000L, FinancialCalculator.computeUnpaidAmount(0L, 10_000_000L))

        assertEquals(IncomeStatus.PARTIALLY_PAID, FinancialCalculator.computeIncomeStatus(5_000_000L, 10_000_000L))
        assertEquals(5_000_000L, FinancialCalculator.computeUnpaidAmount(5_000_000L, 10_000_000L))

        assertEquals(IncomeStatus.PAID, FinancialCalculator.computeIncomeStatus(10_000_000L, 10_000_000L))
        assertEquals(0L, FinancialCalculator.computeUnpaidAmount(10_000_000L, 10_000_000L))

        // Income without expected amount (actual only)
        assertEquals(IncomeStatus.PAID, FinancialCalculator.computeIncomeStatus(2_500_000L, null))
        assertEquals(0L, FinancialCalculator.computeUnpaidAmount(2_500_000L, null))
    }

    @Test
    fun `income validation rejects actual greater than expected`() {
        val error = FinancialCalculator.validateIncomeAmounts(11_000_000L, 10_000_000L)
        assertNotNull(error)
        assertNull(FinancialCalculator.validateIncomeAmounts(5_000_000L, 10_000_000L))
        assertNull(FinancialCalculator.validateIncomeAmounts(0L, 10_000_000L))
        assertNull(FinancialCalculator.validateIncomeAmounts(3_000_000L, null))
    }

    @Test
    fun `daily expense summary computes exact sum from prompt example`() {
        val day = LocalDate.of(2026, 12, 14).toEpochDay()
        val txs = listOf(
            TransactionRecord(id = 1, type = TransactionType.EXPENSE, title = "Ăn sáng", dateEpochDay = day, categoryId = 1, walletId = 1, actualAmount = 30_000L),
            TransactionRecord(id = 2, type = TransactionType.EXPENSE, title = "Cà phê", dateEpochDay = day, categoryId = 1, walletId = 1, actualAmount = 25_000L),
            TransactionRecord(id = 3, type = TransactionType.EXPENSE, title = "Đổ xăng", dateEpochDay = day, categoryId = 2, walletId = 1, actualAmount = 70_000L),
            TransactionRecord(id = 4, type = TransactionType.EXPENSE, title = "Mua đồ cá nhân", dateEpochDay = day, categoryId = 3, walletId = 1, actualAmount = 150_000L)
        )
        val summary = FinancialCalculator.computeDaySummary(day, txs)
        assertEquals(275_000L, summary.expense)
        assertEquals(0L, summary.actualIncome)
        assertEquals(-275_000L, summary.netDifference)
    }

    @Test
    fun `initial balance and wallet balances update accurately with transfers and exclude deleted or unpaid`() {
        val day = LocalDate.of(2026, 12, 1).toEpochDay()
        val wallets = listOf(
            Wallet(id = 1, name = "Tiền mặt", type = WalletType.CASH, initialBalance = 2_000_000L, startDateEpochDay = day),
            Wallet(id = 2, name = "MB Bank", type = WalletType.BANK, initialBalance = 5_000_000L, startDateEpochDay = day),
            Wallet(id = 3, name = "Vietcombank", type = WalletType.BANK, initialBalance = 10_000_000L, startDateEpochDay = day)
        )

        val initialOnly = FinancialCalculator.computeTotalSystemBalance(wallets, emptyList())
        assertEquals(17_000_000L, initialOnly)

        val txs = listOf(
            // Unpaid income (0 actual, 10M expected) -> must NOT increase balance!
            TransactionRecord(id = 1, type = TransactionType.INCOME, title = "Lương chờ", dateEpochDay = day, categoryId = 10, walletId = 2, expectedAmount = 10_000_000L, actualAmount = 0L),
            // Partial income 5M into MB Bank
            TransactionRecord(id = 2, type = TransactionType.INCOME, title = "Lương T12", dateEpochDay = day, categoryId = 10, walletId = 2, expectedAmount = 10_000_000L, actualAmount = 5_000_000L),
            // Expense 200k from Cash
            TransactionRecord(id = 3, type = TransactionType.EXPENSE, title = "Ăn uống", dateEpochDay = day, categoryId = 1, walletId = 1, actualAmount = 200_000L),
            // Deleted expense 999k -> must be ignored!
            TransactionRecord(id = 4, type = TransactionType.EXPENSE, title = "Đã xóa", dateEpochDay = day, categoryId = 1, walletId = 1, actualAmount = 999_000L, isDeleted = true)
        )
        val payments = listOf(
            IncomePayment(id = 1, transactionId = 2, amount = 5_000_000L, paidAtEpochDay = day, paidAtMillis = 1L, walletId = 2)
        )
        // Transfer 3M from Vietcombank (3) to Cash (1)
        val transfers = listOf(
            WalletTransfer(id = 1, fromWalletId = 3, toWalletId = 1, amount = 3_000_000L, dateEpochDay = day)
        )

        val computed = FinancialCalculator.computeWalletsWithBalances(wallets, txs, payments, transfers)
        val cash = computed.first { it.wallet.id == 1L }
        val mb = computed.first { it.wallet.id == 2L }
        val vcb = computed.first { it.wallet.id == 3L }

        assertEquals(4_800_000L, cash.currentBalance) // 2M - 200k + 3M
        assertEquals(10_000_000L, mb.currentBalance)  // 5M + 5M
        assertEquals(7_000_000L, vcb.currentBalance)  // 10M - 3M

        val totalSystem = FinancialCalculator.computeTotalSystemBalance(wallets, txs)
        assertEquals(21_800_000L, totalSystem) // 17M + 5M - 200k

        // Internal transfer does NOT count as income or expense in financial overview
        val overview = FinancialCalculator.computeFinancialOverview(txs, totalSystem)
        assertEquals(5_000_000L, overview.actualIncome)
        assertEquals(200_000L, overview.totalExpense)
        assertEquals(15_000_000L, overview.unpaidIncome) // 10M unpaid + 5M remaining on T12
        assertEquals(4_800_000L, overview.netDifference)
    }

    @Test
    fun `budget status detects 80 percent, 100 percent and exceeded thresholds`() {
        val ym = "2026-12"
        val day = LocalDate.of(2026, 12, 10).toEpochDay()
        val catFood = Category(id = 1, name = "Ăn uống", type = TransactionType.EXPENSE, group = CategoryGroup.ESSENTIAL)
        val budget = Budget(id = 1, name = "Ăn uống", categoryId = 1, yearMonth = ym, limitAmount = 1_000_000L)

        val status80 = FinancialCalculator.computeBudgetStatus(
            budget,
            listOf(TransactionRecord(id = 1, type = TransactionType.EXPENSE, title = "Lẩu", dateEpochDay = day, categoryId = 1, walletId = 1, actualAmount = 800_000L)),
            listOf(catFood)
        )
        assertEquals(80, status80.usagePercent)
        assertEquals(BudgetAlertLevel.WARNING_80, status80.alertLevel)
        assertEquals(200_000L, status80.remainingAmount)

        val status100 = FinancialCalculator.computeBudgetStatus(
            budget,
            listOf(TransactionRecord(id = 1, type = TransactionType.EXPENSE, title = "Tiệc", dateEpochDay = day, categoryId = 1, walletId = 1, actualAmount = 1_000_000L)),
            listOf(catFood)
        )
        assertEquals(100, status100.usagePercent)
        assertEquals(BudgetAlertLevel.REACHED_100, status100.alertLevel)

        val statusOver = FinancialCalculator.computeBudgetStatus(
            budget,
            listOf(TransactionRecord(id = 1, type = TransactionType.EXPENSE, title = "Vượt", dateEpochDay = day, categoryId = 1, walletId = 1, actualAmount = 1_250_000L)),
            listOf(catFood)
        )
        assertEquals(125, statusOver.usagePercent)
        assertEquals(BudgetAlertLevel.EXCEEDED, statusOver.alertLevel)
        assertEquals(-250_000L, statusOver.remainingAmount)
    }

    @Test
    fun `recurring next due date handles end of month, leap year, and month rollover`() {
        // Leap year 2024: Jan 31 -> Feb 29 -> Mar 31
        val jan31Leap = LocalDate.of(2024, 1, 31).toEpochDay()
        val feb29Leap = FinancialCalculator.computeNextDueEpochDay(jan31Leap, RecurrenceFrequency.MONTHLY, 1, 31)
        assertEquals(LocalDate.of(2024, 2, 29).toEpochDay(), feb29Leap)
        val mar31Leap = FinancialCalculator.computeNextDueEpochDay(feb29Leap, RecurrenceFrequency.MONTHLY, 1, 31)
        assertEquals(LocalDate.of(2024, 3, 31).toEpochDay(), mar31Leap)

        // Non-leap year 2026: Jan 31 -> Feb 28 -> Mar 31
        val jan31NonLeap = LocalDate.of(2026, 1, 31).toEpochDay()
        val feb28NonLeap = FinancialCalculator.computeNextDueEpochDay(jan31NonLeap, RecurrenceFrequency.MONTHLY, 1, 31)
        assertEquals(LocalDate.of(2026, 2, 28).toEpochDay(), feb28NonLeap)
        val mar31NonLeap = FinancialCalculator.computeNextDueEpochDay(feb28NonLeap, RecurrenceFrequency.MONTHLY, 1, 31)
        assertEquals(LocalDate.of(2026, 3, 31).toEpochDay(), mar31NonLeap)

        // Yearly from Feb 29 2024 -> Feb 28 2025
        val feb29_2024 = LocalDate.of(2024, 2, 29).toEpochDay()
        val feb28_2025 = FinancialCalculator.computeNextDueEpochDay(feb29_2024, RecurrenceFrequency.YEARLY, 1, 29)
        assertEquals(LocalDate.of(2025, 2, 28).toEpochDay(), feb28_2025)

        // Year rollover: Dec 31 -> Jan 1
        val dec31 = LocalDate.of(2026, 12, 31).toEpochDay()
        val jan1 = FinancialCalculator.computeNextDueEpochDay(dec31, RecurrenceFrequency.DAILY, 1, 31)
        assertEquals(LocalDate.of(2027, 1, 1).toEpochDay(), jan1)
    }

    @Test
    fun `month calendar grid handles leap feb 2024 and month transitions cleanly`() {
        val feb2024Cells = DateUtils.buildMonthCalendarCells(YearMonth.of(2024, 2), DayOfWeek.MONDAY)
        assertTrue(feb2024Cells.contains(LocalDate.of(2024, 2, 29).toEpochDay()))
        assertEquals(0, feb2024Cells.size % 7)

        val dec2026Cells = DateUtils.buildMonthCalendarCells(YearMonth.of(2026, 12), DayOfWeek.MONDAY)
        assertTrue(dec2026Cells.contains(LocalDate.of(2026, 12, 1).toEpochDay()))
        assertTrue(dec2026Cells.contains(LocalDate.of(2026, 12, 31).toEpochDay()))
    }

    @Test
    fun `pin hashing never stores plaintext and verifies accurately`() {
        val hashed = PinHasher.hashPin("2580")
        assertNotEquals("2580", hashed.hashBase64)
        assertTrue(PinHasher.verifyPin("2580", hashed.hashBase64, hashed.saltBase64))
        assertFalse(PinHasher.verifyPin("1234", hashed.hashBase64, hashed.saltBase64))
    }

    @Test
    fun `money formatter formats VND and generates smart typing suggestions`() {
        assertEquals("150.000 VNĐ", MoneyFormatter.formatAmount(150_000L, CurrencyStyle.VND_TEXT))
        assertEquals("10.000.000 ₫", MoneyFormatter.formatAmount(10_000_000L, CurrencyStyle.VND_SYMBOL))
        assertEquals("5tr", MoneyFormatter.formatCompact(5_000_000L))

        // Typing "2" -> 20k, 200k, 2tr
        val sug2 = MoneyFormatter.smartAmountSuggestions("2")
        assertEquals(
            listOf(20_000L to "20k", 200_000L to "200k", 2_000_000L to "2tr"),
            sug2
        )

        // Typing "18" -> 18k, 180k, 1tr8, 18tr
        val sug18 = MoneyFormatter.smartAmountSuggestions("18")
        assertEquals(
            listOf(18_000L to "18k", 180_000L to "180k", 1_800_000L to "1tr8", 18_000_000L to "18tr"),
            sug18
        )

        // Empty or >= 5 digits returns empty (falls back to +50k/+100k chips)
        assertTrue(MoneyFormatter.smartAmountSuggestions("").isEmpty())
        assertTrue(MoneyFormatter.smartAmountSuggestions("200000").isEmpty())
    }

    @Test
    fun `monthly comparison and search filtering aggregate accurately`() {
        val dec1 = LocalDate.of(2026, 12, 1).toEpochDay()
        val dec14 = LocalDate.of(2026, 12, 14).toEpochDay()
        val nov20 = LocalDate.of(2026, 11, 20).toEpochDay()

        val txs = listOf(
            TransactionRecord(id = 1, type = TransactionType.INCOME, title = "Lương T11", dateEpochDay = nov20, categoryId = 10, walletId = 1, actualAmount = 10_000_000L),
            TransactionRecord(id = 2, type = TransactionType.EXPENSE, title = "Thuê nhà T11", dateEpochDay = nov20, categoryId = 4, walletId = 1, actualAmount = 4_000_000L),
            TransactionRecord(id = 3, type = TransactionType.INCOME, title = "Lương T12", dateEpochDay = dec1, categoryId = 10, walletId = 1, expectedAmount = 12_000_000L, actualAmount = 6_000_000L),
            TransactionRecord(id = 4, type = TransactionType.EXPENSE, title = "Cà phê sáng", dateEpochDay = dec14, categoryId = 1, walletId = 1, actualAmount = 35_000L)
        )

        val monthly = FinancialCalculator.computeMonthlyComparison(txs, YearMonth.of(2026, 12), monthCount = 2)
        assertEquals(2, monthly.size)
        assertEquals(10_000_000L, monthly[0].income)
        assertEquals(4_000_000L, monthly[0].expense)
        assertEquals(6_000_000L, monthly[1].income)
        assertEquals(35_000L, monthly[1].expense)

        val filtered = FinancialCalculator.filterTransactions(
            txs,
            SearchFilter(query = "Cà phê", type = TransactionType.EXPENSE, minAmount = 20_000L, maxAmount = 50_000L)
        )
        assertEquals(1, filtered.size)
        assertEquals(35_000L, filtered.first().actualAmount)

        val partialFiltered = FinancialCalculator.filterTransactions(
            txs,
            SearchFilter(incomeStatus = IncomeStatus.PARTIALLY_PAID)
        )
        assertEquals(1, partialFiltered.size)
        assertEquals("Lương T12", partialFiltered.first().title)
    }
}
