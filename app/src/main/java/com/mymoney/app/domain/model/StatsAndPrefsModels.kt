package com.mymoney.app.domain.model

import com.mymoney.app.core.util.CurrencyStyle
import java.time.DayOfWeek

data class DaySummary(
    val epochDay: Long,
    val actualIncome: Long,
    val expectedIncome: Long,
    val expense: Long,
    val netDifference: Long,
    val transactions: List<TransactionRecord>
)

data class MonthlyBarPoint(
    val yearMonthKey: String,
    val label: String,
    val income: Long,
    val expense: Long
)

data class CategoryStat(
    val category: Category?,
    val categoryName: String,
    val colorHex: Long,
    val totalAmount: Long,
    val percentage: Int,
    val transactionCount: Int,
    val transactions: List<TransactionRecord>
)

data class BalanceTrendPoint(
    val epochDay: Long,
    val label: String,
    val balance: Long,
    val cumulativeNet: Long
)

data class FinancialOverview(
    val actualIncome: Long,
    val expectedIncome: Long,
    val unpaidIncome: Long,
    val totalExpense: Long,
    val netDifference: Long,
    val totalCurrentBalance: Long,
    val savingsRatePercent: Int
)

data class SearchFilter(
    val query: String = "",
    val minAmount: Long? = null,
    val maxAmount: Long? = null,
    val startEpochDay: Long? = null,
    val endEpochDay: Long? = null,
    val categoryId: Long? = null,
    val walletId: Long? = null,
    val type: TransactionType? = null,
    val incomeStatus: IncomeStatus? = null
)

data class UserPreferences(
    val isDarkMode: Boolean = true,
    val accentColorHex: Long = 0xFF2866D9L,
    val currencyStyle: CurrencyStyle = CurrencyStyle.VND_TEXT,
    val firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY,
    val appLockEnabled: Boolean = false,
    val pinHash: String = "",
    val pinSalt: String = "",
    val biometricEnabled: Boolean = false,
    val notifyDailyLog: Boolean = true,
    val notifyIncomeConfirm: Boolean = true,
    val notifyRecurring: Boolean = true,
    val notifyBudgetAlert: Boolean = true
)
