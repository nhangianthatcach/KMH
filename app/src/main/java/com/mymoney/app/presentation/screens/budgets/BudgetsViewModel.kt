package com.mymoney.app.presentation.screens.budgets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mymoney.app.core.util.DateUtils
import com.mymoney.app.domain.calculator.FinancialCalculator
import com.mymoney.app.domain.model.*
import com.mymoney.app.domain.repository.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.YearMonth

data class BudgetsUiState(
    val currentMonth: YearMonth = YearMonth.now(),
    val budgetStatuses: List<BudgetStatus> = emptyList(),
    val categories: List<Category> = emptyList(),
    val preferences: UserPreferences = UserPreferences(),
    val message: String? = null
)

class BudgetsViewModel(
    private val budgetRepository: BudgetRepository,
    private val transactionRepository: TransactionRepository,
    private val categoryRepository: CategoryRepository,
    private val preferencesRepository: PreferencesRepository
) : ViewModel() {

    private val currentMonthFlow = MutableStateFlow(YearMonth.now())
    private val messageFlow = MutableStateFlow<String?>(null)

    val uiState: StateFlow<BudgetsUiState> = combine(
        currentMonthFlow,
        budgetRepository.observeBudgets(),
        transactionRepository.observeActiveTransactions(),
        categoryRepository.observeCategories(),
        preferencesRepository.observePreferences(),
        messageFlow
    ) { arr ->
        val ym = arr[0] as YearMonth
        @Suppress("UNCHECKED_CAST")
        val budgets = arr[1] as List<Budget>
        @Suppress("UNCHECKED_CAST")
        val txs = arr[2] as List<TransactionRecord>
        @Suppress("UNCHECKED_CAST")
        val cats = arr[3] as List<Category>
        val prefs = arr[4] as UserPreferences
        val msg = arr[5] as String?

        val ymKey = DateUtils.yearMonthKey(ym)
        val statuses = budgets.filter { it.yearMonth == ymKey }
            .map { FinancialCalculator.computeBudgetStatus(it, txs, cats) }

        BudgetsUiState(ym, statuses, cats, prefs, msg)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BudgetsUiState())

    fun prevMonth() { currentMonthFlow.value = currentMonthFlow.value.minusMonths(1) }
    fun nextMonth() { currentMonthFlow.value = currentMonthFlow.value.plusMonths(1) }

    fun saveBudget(
        id: Long?,
        name: String,
        categoryId: Long?,
        categoryGroup: CategoryGroup?,
        limitAmount: Long?
    ) {
        if (limitAmount == null || limitAmount <= 0L) {
            messageFlow.value = "Hạn mức ngân sách phải lớn hơn 0"
            return
        }
        val ymKey = DateUtils.yearMonthKey(currentMonthFlow.value)
        viewModelScope.launch {
            runCatching {
                budgetRepository.upsertBudget(id, name.ifBlank { "Ngân sách tháng" }, categoryId, categoryGroup, ymKey, limitAmount)
            }.onSuccess {
                messageFlow.value = "Đã lưu ngân sách"
            }.onFailure { e ->
                messageFlow.value = e.message ?: "Lỗi lưu ngân sách"
            }
        }
    }

    fun deleteBudget(id: Long) {
        viewModelScope.launch {
            budgetRepository.deleteBudget(id)
            messageFlow.value = "Đã xóa ngân sách"
        }
    }

    fun clearMessage() { messageFlow.value = null }

    class Factory(
        private val budgetRepository: BudgetRepository,
        private val transactionRepository: TransactionRepository,
        private val categoryRepository: CategoryRepository,
        private val preferencesRepository: PreferencesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            BudgetsViewModel(budgetRepository, transactionRepository, categoryRepository, preferencesRepository) as T
    }
}
