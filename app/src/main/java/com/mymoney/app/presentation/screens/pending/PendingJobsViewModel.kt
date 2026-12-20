package com.mymoney.app.presentation.screens.pending

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mymoney.app.domain.calculator.FinancialCalculator
import com.mymoney.app.domain.model.*
import com.mymoney.app.domain.repository.*
import com.mymoney.app.domain.usecase.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

sealed class PendingJobItem {
    abstract val stableKey: String
    abstract val title: String
    abstract val dateEpochDay: Long
    abstract val startTimeMinutes: Int?
    abstract val endTimeMinutes: Int?
    abstract val suggestedAmount: Long?

    data class UnpaidIncomeJob(
        val transaction: TransactionRecord
    ) : PendingJobItem() {
        override val stableKey = "tx_${transaction.id}"
        override val title = transaction.title
        override val dateEpochDay = transaction.dateEpochDay
        override val startTimeMinutes = transaction.startTimeMinutes
        override val endTimeMinutes = transaction.endTimeMinutes
        override val suggestedAmount: Long? =
            FinancialCalculator.computeUnpaidAmount(transaction.actualAmount, transaction.expectedAmount)
                .takeIf { it > 0L }
    }

    data class CalendarNoteJob(
        val note: CalendarNote
    ) : PendingJobItem() {
        override val stableKey = "note_${note.id}"
        override val title = note.title
        override val dateEpochDay = note.dateEpochDay
        override val startTimeMinutes = note.startTimeMinutes
        override val endTimeMinutes = note.endTimeMinutes
        override val suggestedAmount = note.parsedAmount
    }
}

enum class PendingFilter(val label: String) {
    ALL("Tất cả"),
    UNPAID_INCOME("Thu chưa nhận"),
    CALENDAR_NOTES("Ghi chú Lịch")
}

data class PendingJobsUiState(
    val allJobs: List<PendingJobItem> = emptyList(),
    val filteredJobs: List<PendingJobItem> = emptyList(),
    val activeJob: PendingJobItem? = null,
    val filter: PendingFilter = PendingFilter.ALL,
    val categories: List<Category> = emptyList(),
    val walletsWithBalances: List<WalletWithBalance> = emptyList(),
    val allTransactions: List<TransactionRecord> = emptyList(),
    val preferences: UserPreferences = UserPreferences(),
    val message: String? = null
)

class PendingJobsViewModel(
    private val transactionRepository: TransactionRepository,
    private val calendarNoteRepository: CalendarNoteRepository,
    private val categoryRepository: CategoryRepository,
    private val preferencesRepository: PreferencesRepository,
    private val observeWalletsWithBalancesUseCase: ObserveWalletsWithBalancesUseCase,
    private val addIncomeUseCase: AddIncomeUseCase,
    private val addIncomePaymentUseCase: AddIncomePaymentUseCase,
    private val addExpenseUseCase: AddExpenseUseCase
) : ViewModel() {

    private val filterFlow = MutableStateFlow(PendingFilter.ALL)
    private val skippedKeysFlow = MutableStateFlow<Set<String>>(emptySet())
    private val focusedKeyFlow = MutableStateFlow<String?>(null)
    private val messageFlow = MutableStateFlow<String?>(null)

    private data class Bundle(
        val txs: List<TransactionRecord>,
        val notes: List<CalendarNote>,
        val cats: List<Category>,
        val wallets: List<WalletWithBalance>,
        val prefs: UserPreferences
    )

    private val dataFlow = combine(
        transactionRepository.observeActiveTransactions(),
        calendarNoteRepository.observeNotes(),
        categoryRepository.observeCategories(),
        observeWalletsWithBalancesUseCase(),
        preferencesRepository.observePreferences()
    ) { txs, notes, cats, wallets, prefs ->
        Bundle(txs, notes, cats, wallets, prefs)
    }

    val uiState: StateFlow<PendingJobsUiState> = combine(
        dataFlow,
        filterFlow,
        skippedKeysFlow,
        focusedKeyFlow,
        messageFlow
    ) { data, filter, skippedKeys, focusedKey, msg ->
        val unpaidIncomes = data.txs.filter { tx ->
            tx.type == TransactionType.INCOME &&
                (tx.actualAmount == 0L ||
                    FinancialCalculator.computeIncomeStatus(tx.actualAmount, tx.expectedAmount) != IncomeStatus.PAID)
        }.map { PendingJobItem.UnpaidIncomeJob(it) }

        val unconvertedNotes = data.notes.filter { note ->
            note.convertedTransactionId == null && !note.isDismissed
        }.map { PendingJobItem.CalendarNoteJob(it) }

        val allJobs = (unpaidIncomes + unconvertedNotes).sortedWith(
            compareByDescending<PendingJobItem> { it.dateEpochDay }
                .thenBy { it.startTimeMinutes ?: Int.MAX_VALUE }
        )

        val filtered = when (filter) {
            PendingFilter.ALL -> allJobs
            PendingFilter.UNPAID_INCOME -> unpaidIncomes.sortedByDescending { it.dateEpochDay }
            PendingFilter.CALENDAR_NOTES -> unconvertedNotes.sortedByDescending { it.dateEpochDay }
        }

        val activeJob = (focusedKey?.let { key -> filtered.firstOrNull { it.stableKey == key } })
            ?: filtered.firstOrNull { it.stableKey !in skippedKeys }
            ?: filtered.firstOrNull()

        PendingJobsUiState(
            allJobs = allJobs,
            filteredJobs = filtered,
            activeJob = activeJob,
            filter = filter,
            categories = data.cats,
            walletsWithBalances = data.wallets,
            allTransactions = data.txs,
            preferences = data.prefs,
            message = msg
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PendingJobsUiState())

    fun setFilter(filter: PendingFilter) {
        filterFlow.value = filter
        focusedKeyFlow.value = null
    }

    fun focusJob(key: String) {
        skippedKeysFlow.value = skippedKeysFlow.value - key
        focusedKeyFlow.value = key
    }

    fun skipTemporarily(key: String) {
        skippedKeysFlow.value = skippedKeysFlow.value + key
        if (focusedKeyFlow.value == key) {
            focusedKeyFlow.value = null
        }
    }

    fun resetSkips() {
        skippedKeysFlow.value = emptySet()
        focusedKeyFlow.value = null
    }

    fun dismissCalendarNote(noteId: Long) {
        viewModelScope.launch {
            calendarNoteRepository.dismissNote(noteId)
            focusedKeyFlow.value = null
            messageFlow.value = "Đã ẩn ghi chú không liên quan đến tiền"
        }
    }

    /** Đánh dấu nhận đủ 1 chạm cho một việc có sẵn số tiền dự kiến/gợi ý. */
    fun quickReceiveJob(job: PendingJobItem) {
        val amt = job.suggestedAmount
        if (amt == null || amt <= 0L) {
            focusJob(job.stableKey)
            messageFlow.value = "Việc \"${job.title}\" chưa có số tiền — vui lòng nhập ở thẻ trên"
            return
        }
        val state = uiState.value
        val defaultWalletId = state.walletsWithBalances.firstOrNull()?.wallet?.id
        val defaultIncomeCatId = state.categories.firstOrNull { it.type == TransactionType.INCOME }?.id
        when (job) {
            is PendingJobItem.UnpaidIncomeJob -> fillUnpaidIncome(
                tx = job.transaction,
                amountToReceive = amt,
                startMinutes = job.startTimeMinutes,
                endMinutes = job.endTimeMinutes,
                walletId = job.transaction.walletId ?: defaultWalletId
            )
            is PendingJobItem.CalendarNoteJob -> convertCalendarNote(
                note = job.note,
                type = TransactionType.INCOME,
                amount = amt,
                startMinutes = job.startTimeMinutes,
                endMinutes = job.endTimeMinutes,
                categoryId = defaultIncomeCatId,
                walletId = defaultWalletId
            )
        }
    }

    /** Đánh dấu "Đã nhận đủ" hàng loạt cho nhiều việc đã chọn. */
    fun quickReceiveBatch(jobs: List<PendingJobItem>) {
        if (jobs.isEmpty()) return
        val state = uiState.value
        val defaultWalletId = state.walletsWithBalances.firstOrNull()?.wallet?.id
        val defaultIncomeCatId = state.categories.firstOrNull { it.type == TransactionType.INCOME }?.id
        viewModelScope.launch {
            var doneCount = 0
            var skippedNoAmount = 0
            jobs.forEach { job ->
                val amt = job.suggestedAmount
                if (amt == null || amt <= 0L) {
                    skippedNoAmount++
                    return@forEach
                }
                val ok = runCatching {
                    when (job) {
                        is PendingJobItem.UnpaidIncomeJob -> {
                            val tx = job.transaction
                            val targetWallet = tx.walletId ?: defaultWalletId
                            addIncomePaymentUseCase(tx.id, amt, tx.dateEpochDay, targetWallet, "Đã nhận đủ (hàng loạt)")
                                .getOrThrow()
                        }
                        is PendingJobItem.CalendarNoteJob -> {
                            val note = job.note
                            val txId = addIncomeUseCase(
                                title = note.title,
                                dateEpochDay = note.dateEpochDay,
                                startTimeMinutes = note.startTimeMinutes,
                                endTimeMinutes = note.endTimeMinutes,
                                categoryId = defaultIncomeCatId,
                                walletId = defaultWalletId,
                                expectedAmount = amt,
                                actualAmount = amt,
                                note = note.description
                            ).getOrThrow()
                            calendarNoteRepository.markConverted(note.id, txId)
                        }
                    }
                }.isSuccess
                if (ok) doneCount++
            }
            focusedKeyFlow.value = null
            messageFlow.value = buildString {
                append("Đã nhận đủ $doneCount việc")
                if (skippedNoAmount > 0) append(" (bỏ qua $skippedNoAmount việc chưa có tiền)")
            }
        }
    }

    fun fillUnpaidIncome(
        tx: TransactionRecord,
        amountToReceive: Long,
        startMinutes: Int?,
        endMinutes: Int?,
        walletId: Long?
    ) {
        if (amountToReceive <= 0L) {
            messageFlow.value = "Vui lòng nhập số tiền lớn hơn 0"
            return
        }
        viewModelScope.launch {
            runCatching {
                val newActual = tx.actualAmount + amountToReceive
                val updatedExpected = if (tx.expectedAmount != null && newActual > tx.expectedAmount) {
                    newActual
                } else {
                    tx.expectedAmount
                }
                if (tx.expectedAmount == null || newActual <= tx.expectedAmount) {
                    if (startMinutes != tx.startTimeMinutes || endMinutes != tx.endTimeMinutes || walletId != tx.walletId) {
                        transactionRepository.updateIncome(
                            id = tx.id,
                            title = tx.title,
                            dateEpochDay = tx.dateEpochDay,
                            startTimeMinutes = startMinutes,
                            endTimeMinutes = endMinutes,
                            categoryId = tx.categoryId,
                            walletId = walletId ?: tx.walletId,
                            expectedAmount = updatedExpected,
                            actualAmount = tx.actualAmount,
                            note = tx.note
                        )
                    }
                    addIncomePaymentUseCase(tx.id, amountToReceive, tx.dateEpochDay, walletId, "Điền tiền công việc")
                        .getOrThrow()
                } else {
                    transactionRepository.updateIncome(
                        id = tx.id,
                        title = tx.title,
                        dateEpochDay = tx.dateEpochDay,
                        startTimeMinutes = startMinutes,
                        endTimeMinutes = endMinutes,
                        categoryId = tx.categoryId,
                        walletId = walletId ?: tx.walletId,
                        expectedAmount = newActual,
                        actualAmount = newActual,
                        note = tx.note
                    )
                }
            }.onSuccess {
                focusedKeyFlow.value = null
                messageFlow.value = "Đã ghi nhận tiền cho \"${tx.title}\""
            }.onFailure { e ->
                messageFlow.value = e.message ?: "Lỗi cập nhật khoản thu"
            }
        }
    }

    fun convertCalendarNote(
        note: CalendarNote,
        type: TransactionType,
        amount: Long,
        startMinutes: Int?,
        endMinutes: Int?,
        categoryId: Long?,
        walletId: Long?
    ) {
        if (amount <= 0L) {
            messageFlow.value = "Vui lòng nhập số tiền lớn hơn 0"
            return
        }
        viewModelScope.launch {
            val res = if (type == TransactionType.INCOME) {
                addIncomeUseCase(
                    title = note.title,
                    dateEpochDay = note.dateEpochDay,
                    startTimeMinutes = startMinutes,
                    endTimeMinutes = endMinutes,
                    categoryId = categoryId,
                    walletId = walletId,
                    expectedAmount = amount,
                    actualAmount = amount,
                    note = note.description
                )
            } else {
                addExpenseUseCase(
                    title = note.title,
                    amount = amount,
                    dateEpochDay = note.dateEpochDay,
                    startTimeMinutes = startMinutes,
                    endTimeMinutes = endMinutes,
                    categoryId = categoryId,
                    walletId = walletId,
                    note = note.description,
                    receiptUri = null
                )
            }
            res.onSuccess { txId ->
                calendarNoteRepository.markConverted(note.id, txId)
                focusedKeyFlow.value = null
                messageFlow.value = "Đã lưu tiền cho \"${note.title}\""
            }.onFailure { e ->
                messageFlow.value = e.message ?: "Lỗi lưu giao dịch"
            }
        }
    }

    fun clearMessage() {
        messageFlow.value = null
    }

    class Factory(
        private val transactionRepository: TransactionRepository,
        private val calendarNoteRepository: CalendarNoteRepository,
        private val categoryRepository: CategoryRepository,
        private val preferencesRepository: PreferencesRepository,
        private val observeWalletsWithBalancesUseCase: ObserveWalletsWithBalancesUseCase,
        private val addIncomeUseCase: AddIncomeUseCase,
        private val addIncomePaymentUseCase: AddIncomePaymentUseCase,
        private val addExpenseUseCase: AddExpenseUseCase
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = PendingJobsViewModel(
            transactionRepository,
            calendarNoteRepository,
            categoryRepository,
            preferencesRepository,
            observeWalletsWithBalancesUseCase,
            addIncomeUseCase,
            addIncomePaymentUseCase,
            addExpenseUseCase
        ) as T
    }
}
