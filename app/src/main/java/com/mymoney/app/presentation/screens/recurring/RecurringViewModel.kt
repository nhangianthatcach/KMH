package com.mymoney.app.presentation.screens.recurring

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mymoney.app.core.util.DateUtils
import com.mymoney.app.domain.model.*
import com.mymoney.app.domain.repository.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class RecurringUiState(
    val rules: List<RecurringTransaction> = emptyList(),
    val pendingItems: List<PendingRecurringItem> = emptyList(),
    val categories: List<Category> = emptyList(),
    val wallets: List<Wallet> = emptyList(),
    val preferences: UserPreferences = UserPreferences(),
    val message: String? = null
)

class RecurringViewModel(
    private val recurringRepository: RecurringRepository,
    categoryRepository: CategoryRepository,
    walletRepository: WalletRepository,
    preferencesRepository: PreferencesRepository
) : ViewModel() {

    private val messageFlow = MutableStateFlow<String?>(null)

    val uiState: StateFlow<RecurringUiState> = combine(
        recurringRepository.observeRecurringRules(),
        recurringRepository.observePendingItems(),
        categoryRepository.observeCategories(),
        walletRepository.observeWallets(),
        preferencesRepository.observePreferences(),
        messageFlow
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        RecurringUiState(
            rules = arr[0] as List<RecurringTransaction>,
            pendingItems = arr[1] as List<PendingRecurringItem>,
            categories = arr[2] as List<Category>,
            wallets = arr[3] as List<Wallet>,
            preferences = arr[4] as UserPreferences,
            message = arr[5] as String?
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RecurringUiState())

    fun saveRule(rule: RecurringTransaction) {
        if (rule.title.isBlank() || rule.amount <= 0L) {
            messageFlow.value = "Vui lòng nhập tên và số tiền hợp lệ"
            return
        }
        viewModelScope.launch {
            runCatching {
                if (rule.id == 0L) {
                    recurringRepository.addRecurringRule(rule)
                } else {
                    recurringRepository.updateRecurringRule(rule)
                }
                recurringRepository.generateDuePendingItems(DateUtils.todayEpochDay())
            }.onSuccess {
                messageFlow.value = "Đã lưu giao dịch định kỳ"
            }.onFailure { e ->
                messageFlow.value = e.message ?: "Lỗi lưu giao dịch định kỳ"
            }
        }
    }

    fun toggleRuleActive(rule: RecurringTransaction) {
        viewModelScope.launch {
            recurringRepository.updateRecurringRule(rule.copy(isActive = !rule.isActive))
        }
    }

    fun deleteRule(id: Long) {
        viewModelScope.launch {
            recurringRepository.deleteRecurringRule(id)
            messageFlow.value = "Đã xóa quy tắc định kỳ"
        }
    }

    fun confirmPending(id: Long) {
        viewModelScope.launch {
            recurringRepository.confirmPendingItem(id)
            messageFlow.value = "Đã ghi nhận giao dịch thực tế"
        }
    }

    fun skipPending(id: Long) {
        viewModelScope.launch {
            recurringRepository.skipPendingItem(id)
            messageFlow.value = "Đã bỏ qua kỳ này"
        }
    }

    fun checkDueNow() {
        viewModelScope.launch {
            val created = recurringRepository.generateDuePendingItems(DateUtils.todayEpochDay())
            messageFlow.value = if (created.isEmpty()) "Không có kỳ nào mới đến hạn" else "Đã tạo ${created.size} nhắc nhở chờ xác nhận"
        }
    }

    fun clearMessage() { messageFlow.value = null }

    class Factory(
        private val recurringRepository: RecurringRepository,
        private val categoryRepository: CategoryRepository,
        private val walletRepository: WalletRepository,
        private val preferencesRepository: PreferencesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            RecurringViewModel(recurringRepository, categoryRepository, walletRepository, preferencesRepository) as T
    }
}
