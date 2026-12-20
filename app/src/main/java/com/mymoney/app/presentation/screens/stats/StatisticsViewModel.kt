package com.mymoney.app.presentation.screens.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mymoney.app.core.util.DateUtils
import com.mymoney.app.domain.calculator.FinancialCalculator
import com.mymoney.app.domain.model.*
import com.mymoney.app.domain.repository.*
import kotlinx.coroutines.flow.*
import java.time.LocalDate
import java.time.YearMonth

data class StatisticsUiState(
    val period: StatsPeriod = StatsPeriod.MONTH,
    val startEpochDay: Long = DateUtils.monthStartEpochDay(YearMonth.now()),
    val endEpochDay: Long = DateUtils.monthEndEpochDay(YearMonth.now()),
    val overview: FinancialOverview = FinancialOverview(0, 0, 0, 0, 0, 0, 0),
    val expenseCategoryStats: List<CategoryStat> = emptyList(),
    val incomeCategoryStats: List<CategoryStat> = emptyList(),
    val monthlyBars: List<MonthlyBarPoint> = emptyList(),
    val balanceTrend: List<BalanceTrendPoint> = emptyList(),
    val categories: List<Category> = emptyList(),
    val wallets: List<Wallet> = emptyList(),
    val preferences: UserPreferences = UserPreferences(),
    val drillDownCategoryStat: CategoryStat? = null
)

class StatisticsViewModel(
    transactionRepository: TransactionRepository,
    walletRepository: WalletRepository,
    categoryRepository: CategoryRepository,
    preferencesRepository: PreferencesRepository
) : ViewModel() {

    private val periodFlow = MutableStateFlow(StatsPeriod.MONTH)
    private val customRangeFlow = MutableStateFlow(
        DateUtils.monthStartEpochDay(YearMonth.now()) to DateUtils.monthEndEpochDay(YearMonth.now())
    )
    private val anchorDayFlow = MutableStateFlow(DateUtils.todayEpochDay())
    private val drillDownCategoryNameFlow = MutableStateFlow<String?>(null)

    private data class PeriodConfig(
        val period: StatsPeriod,
        val customRange: Pair<Long, Long>,
        val anchorDay: Long,
        val prefs: UserPreferences
    )

    private val configFlow = combine(
        periodFlow,
        customRangeFlow,
        anchorDayFlow,
        preferencesRepository.observePreferences()
    ) { period, custom, anchor, prefs ->
        PeriodConfig(period, custom, anchor, prefs)
    }

    val uiState: StateFlow<StatisticsUiState> = combine(
        configFlow,
        transactionRepository.observeActiveTransactions(),
        walletRepository.observeWallets(),
        categoryRepository.observeCategories(),
        drillDownCategoryNameFlow
    ) { cfg, allTx, wallets, categories, drillCatName ->
        val anchorDate = LocalDate.ofEpochDay(cfg.anchorDay)
        val (startDay, endDay) = when (cfg.period) {
            StatsPeriod.DAY -> cfg.anchorDay to cfg.anchorDay
            StatsPeriod.WEEK -> DateUtils.weekRange(cfg.anchorDay, cfg.prefs.firstDayOfWeek)
            StatsPeriod.MONTH -> {
                val ym = YearMonth.from(anchorDate)
                DateUtils.monthStartEpochDay(ym) to DateUtils.monthEndEpochDay(ym)
            }
            StatsPeriod.QUARTER -> {
                val q = ((anchorDate.monthValue - 1) / 3) + 1
                DateUtils.quarterRange(anchorDate.year, q)
            }
            StatsPeriod.YEAR -> DateUtils.yearRange(anchorDate.year)
            StatsPeriod.CUSTOM -> cfg.customRange
        }

        val inRange = allTx.filter { it.dateEpochDay in startDay..endDay }
        val totalBalance = FinancialCalculator.computeTotalSystemBalance(wallets, allTx)
        val overview = FinancialCalculator.computeFinancialOverview(inRange, totalBalance)
        val expStats = FinancialCalculator.computeCategoryStats(inRange, categories, TransactionType.EXPENSE)
        val incStats = FinancialCalculator.computeCategoryStats(inRange, categories, TransactionType.INCOME)
        val monthlyBars = FinancialCalculator.computeMonthlyComparison(
            allTransactions = allTx,
            endYearMonth = YearMonth.from(LocalDate.ofEpochDay(endDay)),
            monthCount = 6
        )
        val balanceTrend = FinancialCalculator.computeBalanceTrend(wallets, allTx, startDay, endDay)
        val drillStat = drillCatName?.let { name ->
            expStats.firstOrNull { it.categoryName == name } ?: incStats.firstOrNull { it.categoryName == name }
        }

        StatisticsUiState(
            period = cfg.period,
            startEpochDay = startDay,
            endEpochDay = endDay,
            overview = overview,
            expenseCategoryStats = expStats,
            incomeCategoryStats = incStats,
            monthlyBars = monthlyBars,
            balanceTrend = balanceTrend,
            categories = categories,
            wallets = wallets,
            preferences = cfg.prefs,
            drillDownCategoryStat = drillStat
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = StatisticsUiState()
    )

    fun selectPeriod(period: StatsPeriod) {
        periodFlow.value = period
    }

    fun shiftAnchor(delta: Int) {
        val current = LocalDate.ofEpochDay(anchorDayFlow.value)
        val next = when (periodFlow.value) {
            StatsPeriod.DAY -> current.plusDays(delta.toLong())
            StatsPeriod.WEEK -> current.plusWeeks(delta.toLong())
            StatsPeriod.MONTH -> current.plusMonths(delta.toLong())
            StatsPeriod.QUARTER -> current.plusMonths((delta * 3).toLong())
            StatsPeriod.YEAR -> current.plusYears(delta.toLong())
            StatsPeriod.CUSTOM -> current
        }
        anchorDayFlow.value = next.toEpochDay()
    }

    fun setCustomRange(startEpochDay: Long, endEpochDay: Long) {
        val s = minOf(startEpochDay, endEpochDay)
        val e = maxOf(startEpochDay, endEpochDay)
        customRangeFlow.value = s to e
        periodFlow.value = StatsPeriod.CUSTOM
    }

    fun openCategoryDrillDown(categoryName: String?) {
        drillDownCategoryNameFlow.value = categoryName
    }

    class Factory(
        private val transactionRepository: TransactionRepository,
        private val walletRepository: WalletRepository,
        private val categoryRepository: CategoryRepository,
        private val preferencesRepository: PreferencesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            StatisticsViewModel(transactionRepository, walletRepository, categoryRepository, preferencesRepository) as T
    }
}
