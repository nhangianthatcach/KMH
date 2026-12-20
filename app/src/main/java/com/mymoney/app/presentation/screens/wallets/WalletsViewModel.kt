package com.mymoney.app.presentation.screens.wallets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mymoney.app.domain.calculator.FinancialCalculator
import com.mymoney.app.domain.model.*
import com.mymoney.app.domain.repository.PreferencesRepository
import com.mymoney.app.domain.repository.TransactionRepository
import com.mymoney.app.domain.repository.WalletRepository
import com.mymoney.app.domain.usecase.ObserveWalletsWithBalancesUseCase
import com.mymoney.app.domain.usecase.TransferBetweenWalletsUseCase
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class WalletsUiState(
    val walletsWithBalances: List<WalletWithBalance> = emptyList(),
    val totalCurrentBalance: Long = 0L,
    val totalInitialBalance: Long = 0L,
    val transfers: List<WalletTransfer> = emptyList(),
    val preferences: UserPreferences = UserPreferences(),
    val message: String? = null
)

class WalletsViewModel(
    private val walletRepository: WalletRepository,
    private val transactionRepository: TransactionRepository,
    private val preferencesRepository: PreferencesRepository,
    private val observeWalletsWithBalancesUseCase: ObserveWalletsWithBalancesUseCase,
    private val transferBetweenWalletsUseCase: TransferBetweenWalletsUseCase
) : ViewModel() {

    private val messageFlow = MutableStateFlow<String?>(null)

    val uiState: StateFlow<WalletsUiState> = combine(
        observeWalletsWithBalancesUseCase(),
        transactionRepository.observeActiveTransactions(),
        walletRepository.observeTransfers(),
        preferencesRepository.observePreferences(),
        messageFlow
    ) { walletsWithBalances, allTx, transfers, prefs, msg ->
        val totalBalance = FinancialCalculator.computeTotalSystemBalance(
            wallets = walletsWithBalances.map { it.wallet },
            transactions = allTx
        )
        val totalInitial = walletsWithBalances.sumOf { it.wallet.initialBalance }
        WalletsUiState(
            walletsWithBalances = walletsWithBalances,
            totalCurrentBalance = totalBalance,
            totalInitialBalance = totalInitial,
            transfers = transfers,
            preferences = prefs,
            message = msg
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = WalletsUiState()
    )

    fun saveWallet(
        id: Long?,
        name: String,
        type: WalletType,
        initialBalance: Long,
        startDateEpochDay: Long,
        note: String,
        colorHex: Long
    ) {
        if (name.isBlank()) {
            messageFlow.value = "Vui lòng nhập tên tài khoản"
            return
        }
        viewModelScope.launch {
            runCatching {
                if (id == null) {
                    walletRepository.addWallet(name, type, initialBalance, startDateEpochDay, note, colorHex)
                } else {
                    walletRepository.updateWallet(id, name, type, initialBalance, startDateEpochDay, note, colorHex)
                }
            }.onSuccess {
                messageFlow.value = if (id == null) "Đã thêm nguồn tiền" else "Đã cập nhật nguồn tiền"
            }.onFailure { e ->
                messageFlow.value = e.message ?: "Lỗi lưu nguồn tiền"
            }
        }
    }

    fun deleteWallet(id: Long) {
        viewModelScope.launch {
            runCatching { walletRepository.deleteWallet(id) }
                .onSuccess { messageFlow.value = "Đã xóa nguồn tiền" }
                .onFailure { e -> messageFlow.value = e.message ?: "Không thể xóa nguồn tiền" }
        }
    }

    fun transfer(
        fromWalletId: Long,
        toWalletId: Long,
        amount: Long?,
        dateEpochDay: Long,
        note: String
    ) {
        viewModelScope.launch {
            transferBetweenWalletsUseCase(fromWalletId, toWalletId, amount, dateEpochDay, note)
                .onSuccess { messageFlow.value = "Chuyển tiền nội bộ thành công" }
                .onFailure { e -> messageFlow.value = e.message ?: "Lỗi chuyển tiền" }
        }
    }

    fun clearMessage() {
        messageFlow.value = null
    }

    class Factory(
        private val walletRepository: WalletRepository,
        private val transactionRepository: TransactionRepository,
        private val preferencesRepository: PreferencesRepository,
        private val observeWalletsWithBalancesUseCase: ObserveWalletsWithBalancesUseCase,
        private val transferBetweenWalletsUseCase: TransferBetweenWalletsUseCase
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return WalletsViewModel(
                walletRepository,
                transactionRepository,
                preferencesRepository,
                observeWalletsWithBalancesUseCase,
                transferBetweenWalletsUseCase
            ) as T
        }
    }
}
