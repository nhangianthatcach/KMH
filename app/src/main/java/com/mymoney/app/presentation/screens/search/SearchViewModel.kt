package com.mymoney.app.presentation.screens.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mymoney.app.domain.calculator.FinancialCalculator
import com.mymoney.app.domain.model.*
import com.mymoney.app.domain.repository.*
import kotlinx.coroutines.flow.*

data class SearchUiState(
    val filter: SearchFilter = SearchFilter(),
    val results: List<TransactionRecord> = emptyList(),
    val totalIncome: Long = 0L,
    val totalExpense: Long = 0L,
    val categories: List<Category> = emptyList(),
    val wallets: List<Wallet> = emptyList(),
    val preferences: UserPreferences = UserPreferences()
)

class SearchViewModel(
    transactionRepository: TransactionRepository,
    categoryRepository: CategoryRepository,
    walletRepository: WalletRepository,
    preferencesRepository: PreferencesRepository
) : ViewModel() {

    private val filterFlow = MutableStateFlow(SearchFilter())

    val uiState: StateFlow<SearchUiState> = combine(
        filterFlow,
        transactionRepository.observeActiveTransactions(),
        categoryRepository.observeCategories(),
        walletRepository.observeWallets(),
        preferencesRepository.observePreferences()
    ) { filter, txs, cats, wallets, prefs ->
        val filtered = FinancialCalculator.filterTransactions(txs, filter)
        val inc = filtered.filter { it.type == TransactionType.INCOME }.sumOf { it.actualAmount }
        val exp = filtered.filter { it.type == TransactionType.EXPENSE }.sumOf { it.actualAmount }
        SearchUiState(
            filter = filter,
            results = filtered,
            totalIncome = inc,
            totalExpense = exp,
            categories = cats,
            wallets = wallets,
            preferences = prefs
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchUiState())

    fun updateFilter(transform: (SearchFilter) -> SearchFilter) {
        filterFlow.value = transform(filterFlow.value)
    }

    fun resetFilter() {
        filterFlow.value = SearchFilter()
    }

    class Factory(
        private val transactionRepository: TransactionRepository,
        private val categoryRepository: CategoryRepository,
        private val walletRepository: WalletRepository,
        private val preferencesRepository: PreferencesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            SearchViewModel(transactionRepository, categoryRepository, walletRepository, preferencesRepository) as T
    }
}
