package com.mymoney.app.presentation.screens.calendar

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mymoney.app.core.backup.BackupManager
import com.mymoney.app.core.util.DateUtils
import com.mymoney.app.domain.calculator.FinancialCalculator
import com.mymoney.app.domain.model.*
import com.mymoney.app.domain.repository.*
import com.mymoney.app.domain.usecase.*
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.YearMonth

data class CalendarUiState(
    val currentMonth: YearMonth = YearMonth.now(),
    val selectedEpochDay: Long = DateUtils.todayEpochDay(),
    val todayEpochDay: Long = DateUtils.todayEpochDay(),
    val viewMode: CalendarViewMode = CalendarViewMode.MONTH,
    val monthCells: List<Long> = emptyList(),
    val weekCells: List<Long> = emptyList(),
    val transactionsByDay: Map<Long, List<TransactionRecord>> = emptyMap(),
    val allTransactions: List<TransactionRecord> = emptyList(),
    val notesByDay: Map<Long, List<CalendarNote>> = emptyMap(),
    val selectedDaySummary: DaySummary = DaySummary(
        epochDay = DateUtils.todayEpochDay(),
        actualIncome = 0L,
        expectedIncome = 0L,
        expense = 0L,
        netDifference = 0L,
        transactions = emptyList()
    ),
    val selectedDayNotes: List<CalendarNote> = emptyList(),
    val categories: List<Category> = emptyList(),
    val walletsWithBalances: List<WalletWithBalance> = emptyList(),
    val pendingRecurring: List<PendingRecurringItem> = emptyList(),
    val preferences: UserPreferences = UserPreferences(),
    val selectedTransactionDetail: TransactionRecord? = null,
    val selectedTransactionPayments: List<IncomePayment> = emptyList(),
    val message: String? = null
)

class CalendarViewModel(
    private val transactionRepository: TransactionRepository,
    private val categoryRepository: CategoryRepository,
    private val recurringRepository: RecurringRepository,
    private val calendarNoteRepository: CalendarNoteRepository,
    private val preferencesRepository: PreferencesRepository,
    private val observeWalletsWithBalancesUseCase: ObserveWalletsWithBalancesUseCase,
    private val addIncomeUseCase: AddIncomeUseCase,
    private val addIncomePaymentUseCase: AddIncomePaymentUseCase,
    private val addExpenseUseCase: AddExpenseUseCase,
    private val backupManager: BackupManager
) : ViewModel() {

    private val currentMonthFlow = MutableStateFlow(YearMonth.now())
    private val selectedDayFlow = MutableStateFlow(DateUtils.todayEpochDay())
    private val viewModeFlow = MutableStateFlow(CalendarViewMode.MONTH)
    private val selectedTxIdFlow = MutableStateFlow<Long?>(null)
    private val messageFlow = MutableStateFlow<String?>(null)

    init {
        viewModelScope.launch {
            runCatching {
                calendarNoteRepository.importDeviceCalendarEvents(autoCreateIncomeForAmounts = false)
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val selectedTxPaymentsFlow: Flow<List<IncomePayment>> = selectedTxIdFlow.flatMapLatest { id ->
        if (id == null) flowOf(emptyList()) else transactionRepository.observeIncomePaymentsForTransaction(id)
    }

    private data class NavigationState(
        val month: YearMonth,
        val selectedDay: Long,
        val viewMode: CalendarViewMode,
        val prefs: UserPreferences
    )

    private val navFlow = combine(
        currentMonthFlow,
        selectedDayFlow,
        viewModeFlow,
        preferencesRepository.observePreferences()
    ) { month, day, mode, prefs ->
        NavigationState(month, day, mode, prefs)
    }

    private data class DataBundle(
        val txs: List<TransactionRecord>,
        val notes: List<CalendarNote>,
        val cats: List<Category>,
        val wallets: List<WalletWithBalance>,
        val pending: List<PendingRecurringItem>
    )

    private val dataFlow = combine(
        transactionRepository.observeActiveTransactions(),
        calendarNoteRepository.observeNotes(),
        categoryRepository.observeCategories(),
        observeWalletsWithBalancesUseCase(),
        recurringRepository.observePendingItems()
    ) { txs, notes, cats, wallets, pending ->
        DataBundle(txs, notes, cats, wallets, pending)
    }

    val uiState: StateFlow<CalendarUiState> = combine(
        navFlow,
        dataFlow,
        selectedTxIdFlow,
        selectedTxPaymentsFlow,
        messageFlow
    ) { nav, data, selectedTxId, txPayments, msg ->
        val today = DateUtils.todayEpochDay()
        val monthCells = DateUtils.buildMonthCalendarCells(nav.month, nav.prefs.firstDayOfWeek)
        val (wStart, wEnd) = DateUtils.weekRange(nav.selectedDay, nav.prefs.firstDayOfWeek)
        val weekCells = (wStart..wEnd).toList()

        val grouped = data.txs.groupBy { it.dateEpochDay }
        val activeNotes = data.notes.filter { it.convertedTransactionId == null && !it.isDismissed }
        val notesByDay = activeNotes.groupBy { it.dateEpochDay }
        val daySummary = FinancialCalculator.computeDaySummary(nav.selectedDay, data.txs)
        val selectedDayNotes = notesByDay[nav.selectedDay].orEmpty()
        val selectedTx = selectedTxId?.let { id -> data.txs.firstOrNull { it.id == id } }

        CalendarUiState(
            currentMonth = nav.month,
            selectedEpochDay = nav.selectedDay,
            todayEpochDay = today,
            viewMode = nav.viewMode,
            monthCells = monthCells,
            weekCells = weekCells,
            transactionsByDay = grouped,
            allTransactions = data.txs,
            notesByDay = notesByDay,
            selectedDaySummary = daySummary,
            selectedDayNotes = selectedDayNotes,
            categories = data.cats,
            walletsWithBalances = data.wallets,
            pendingRecurring = data.pending,
            preferences = nav.prefs,
            selectedTransactionDetail = selectedTx,
            selectedTransactionPayments = txPayments,
            message = msg
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CalendarUiState(
            monthCells = DateUtils.buildMonthCalendarCells(YearMonth.now())
        )
    )

    fun selectDay(epochDay: Long) {
        selectedDayFlow.value = epochDay
        val ym = DateUtils.toYearMonth(epochDay)
        if (ym != currentMonthFlow.value) {
            currentMonthFlow.value = ym
        }
    }

    fun selectMonth(yearMonth: YearMonth) {
        if (currentMonthFlow.value == yearMonth) return
        currentMonthFlow.value = yearMonth
        val selectedYm = DateUtils.toYearMonth(selectedDayFlow.value)
        if (selectedYm != yearMonth) {
            val today = DateUtils.todayEpochDay()
            selectedDayFlow.value = if (DateUtils.toYearMonth(today) == yearMonth) {
                today
            } else {
                yearMonth.atDay(1).toEpochDay()
            }
        }
    }

    fun previousPeriod() {
        when (viewModeFlow.value) {
            CalendarViewMode.MONTH -> {
                val prev = currentMonthFlow.value.minusMonths(1)
                currentMonthFlow.value = prev
                selectedDayFlow.value = prev.atDay(1).toEpochDay()
            }
            CalendarViewMode.WEEK -> selectDay(selectedDayFlow.value - 7)
            CalendarViewMode.DAY -> selectDay(selectedDayFlow.value - 1)
        }
    }

    fun nextPeriod() {
        when (viewModeFlow.value) {
            CalendarViewMode.MONTH -> {
                val next = currentMonthFlow.value.plusMonths(1)
                currentMonthFlow.value = next
                selectedDayFlow.value = next.atDay(1).toEpochDay()
            }
            CalendarViewMode.WEEK -> selectDay(selectedDayFlow.value + 7)
            CalendarViewMode.DAY -> selectDay(selectedDayFlow.value + 1)
        }
    }

    fun jumpToToday() {
        val today = DateUtils.todayEpochDay()
        selectedDayFlow.value = today
        currentMonthFlow.value = DateUtils.toYearMonth(today)
    }

    fun setViewMode(mode: CalendarViewMode) {
        viewModeFlow.value = mode
    }

    fun openTransactionDetail(txId: Long?) {
        selectedTxIdFlow.value = txId
    }

    fun clearMessage() {
        messageFlow.value = null
    }

    fun importDeviceCalendar(autoCreateIncomeForAmounts: Boolean) {
        viewModelScope.launch {
            runCatching {
                calendarNoteRepository.importDeviceCalendarEvents(autoCreateIncomeForAmounts)
            }.onSuccess { count ->
                messageFlow.value = if (count > 0) {
                    "Đã đồng bộ $count sự kiện/ghi chú mới từ Lịch"
                } else {
                    "Tất cả sự kiện trên Lịch đã được đồng bộ trước đó"
                }
            }.onFailure { e ->
                messageFlow.value = e.message ?: "Không thể đọc Lịch điện thoại"
            }
        }
    }

    fun deleteCalendarNote(noteId: Long) {
        viewModelScope.launch {
            calendarNoteRepository.deleteNote(noteId)
            messageFlow.value = "Đã xóa ghi chú lịch"
        }
    }

    fun addExpense(
        title: String,
        amount: Long?,
        dateEpochDay: Long,
        startTimeMinutes: Int?,
        endTimeMinutes: Int?,
        categoryId: Long?,
        walletId: Long?,
        note: String,
        receiptUri: String?,
        sourceNoteId: Long? = null
    ) {
        viewModelScope.launch {
            val result = addExpenseUseCase(title, amount, dateEpochDay, startTimeMinutes, endTimeMinutes, categoryId, walletId, note, receiptUri)
            result.onSuccess { txId ->
                if (sourceNoteId != null) {
                    calendarNoteRepository.markConverted(sourceNoteId, txId)
                }
                selectedDayFlow.value = dateEpochDay
                currentMonthFlow.value = DateUtils.toYearMonth(dateEpochDay)
                messageFlow.value = "Đã lưu khoản chi"
            }.onFailure { e ->
                messageFlow.value = e.message ?: "Lỗi lưu khoản chi"
            }
        }
    }

    fun updateExpense(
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
        viewModelScope.launch {
            runCatching {
                transactionRepository.updateExpense(id, title, amount, dateEpochDay, startTimeMinutes, endTimeMinutes, categoryId, walletId, note, receiptUri)
            }.onSuccess {
                messageFlow.value = "Đã cập nhật khoản chi"
            }.onFailure { e ->
                messageFlow.value = e.message ?: "Lỗi cập nhật khoản chi"
            }
        }
    }

    fun addIncome(
        title: String,
        dateEpochDay: Long,
        startTimeMinutes: Int?,
        endTimeMinutes: Int?,
        categoryId: Long?,
        walletId: Long?,
        expectedAmount: Long?,
        actualAmount: Long,
        note: String,
        sourceNoteId: Long? = null
    ) {
        viewModelScope.launch {
            val result = addIncomeUseCase(title, dateEpochDay, startTimeMinutes, endTimeMinutes, categoryId, walletId, expectedAmount, actualAmount, note)
            result.onSuccess { txId ->
                if (sourceNoteId != null) {
                    calendarNoteRepository.markConverted(sourceNoteId, txId)
                }
                selectedDayFlow.value = dateEpochDay
                currentMonthFlow.value = DateUtils.toYearMonth(dateEpochDay)
                messageFlow.value = "Đã lưu khoản thu"
            }.onFailure { e ->
                messageFlow.value = e.message ?: "Lỗi lưu khoản thu"
            }
        }
    }

    fun updateIncome(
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
        viewModelScope.launch {
            runCatching {
                transactionRepository.updateIncome(id, title, dateEpochDay, startTimeMinutes, endTimeMinutes, categoryId, walletId, expectedAmount, actualAmount, note)
            }.onSuccess {
                messageFlow.value = "Đã cập nhật khoản thu"
            }.onFailure { e ->
                messageFlow.value = e.message ?: "Lỗi cập nhật khoản thu"
            }
        }
    }

    fun addIncomePayment(
        transactionId: Long,
        amount: Long,
        paidAtEpochDay: Long,
        walletId: Long?,
        note: String
    ) {
        viewModelScope.launch {
            val result = addIncomePaymentUseCase(transactionId, amount, paidAtEpochDay, walletId, note)
            result.onSuccess {
                messageFlow.value = "Đã ghi nhận thanh toán"
            }.onFailure { e ->
                messageFlow.value = e.message ?: "Lỗi ghi nhận thanh toán"
            }
        }
    }

    fun markIncomeFullyReceived(tx: TransactionRecord) {
        val remaining = FinancialCalculator.computeUnpaidAmount(tx.actualAmount, tx.expectedAmount)
        if (remaining <= 0L) return
        val targetWalletId = tx.walletId ?: uiState.value.walletsWithBalances.firstOrNull()?.wallet?.id
        viewModelScope.launch {
            val result = addIncomePaymentUseCase(
                transactionId = tx.id,
                amount = remaining,
                paidAtEpochDay = DateUtils.todayEpochDay(),
                walletId = targetWalletId,
                note = "Đã nhận đủ"
            )
            result.onSuccess {
                messageFlow.value = "Đã nhận đủ \"${tx.title}\""
            }.onFailure { e ->
                messageFlow.value = e.message ?: "Lỗi ghi nhận thanh toán"
            }
        }
    }

    fun duplicateTransaction(source: TransactionRecord, targetDays: List<Long>) {
        if (targetDays.isEmpty()) return
        viewModelScope.launch {
            var successCount = 0
            targetDays.distinct().sorted().forEach { day ->
                val result = if (source.type == TransactionType.INCOME) {
                    val expected = source.expectedAmount ?: source.actualAmount.takeIf { it > 0L }
                    addIncomeUseCase(
                        title = source.title,
                        dateEpochDay = day,
                        startTimeMinutes = source.startTimeMinutes,
                        endTimeMinutes = source.endTimeMinutes,
                        categoryId = source.categoryId,
                        walletId = source.walletId,
                        expectedAmount = expected,
                        actualAmount = 0L,
                        note = source.note
                    )
                } else {
                    addExpenseUseCase(
                        title = source.title,
                        amount = source.actualAmount,
                        dateEpochDay = day,
                        startTimeMinutes = source.startTimeMinutes,
                        endTimeMinutes = source.endTimeMinutes,
                        categoryId = source.categoryId,
                        walletId = source.walletId,
                        note = source.note,
                        receiptUri = null
                    )
                }
                if (result.isSuccess) successCount++
            }
            if (successCount > 0) {
                val firstDay = targetDays.minOrNull()
                if (firstDay != null) {
                    selectedDayFlow.value = firstDay
                    currentMonthFlow.value = DateUtils.toYearMonth(firstDay)
                }
                messageFlow.value = "Đã nhân bản \"$successCount\" lần cho \"${source.title}\""
            } else {
                messageFlow.value = "Không thể nhân bản giao dịch"
            }
        }
    }

    fun softDeleteTransaction(id: Long) {
        viewModelScope.launch {
            transactionRepository.softDeleteTransaction(id)
            selectedTxIdFlow.value = null
            messageFlow.value = "Đã chuyển vào thùng rác"
        }
    }

    fun confirmPendingRecurring(pendingId: Long) {
        viewModelScope.launch {
            recurringRepository.confirmPendingItem(pendingId)
            messageFlow.value = "Đã xác nhận giao dịch định kỳ"
        }
    }

    fun skipPendingRecurring(pendingId: Long) {
        viewModelScope.launch {
            recurringRepository.skipPendingItem(pendingId)
            messageFlow.value = "Đã bỏ qua kỳ này"
        }
    }

    fun copyReceiptImage(uri: Uri): String? = backupManager.copyReceiptToInternalStorage(uri)

    class Factory(
        private val transactionRepository: TransactionRepository,
        private val categoryRepository: CategoryRepository,
        private val recurringRepository: RecurringRepository,
        private val calendarNoteRepository: CalendarNoteRepository,
        private val preferencesRepository: PreferencesRepository,
        private val observeWalletsWithBalancesUseCase: ObserveWalletsWithBalancesUseCase,
        private val addIncomeUseCase: AddIncomeUseCase,
        private val addIncomePaymentUseCase: AddIncomePaymentUseCase,
        private val addExpenseUseCase: AddExpenseUseCase,
        private val backupManager: BackupManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CalendarViewModel(
                transactionRepository = transactionRepository,
                categoryRepository = categoryRepository,
                recurringRepository = recurringRepository,
                calendarNoteRepository = calendarNoteRepository,
                preferencesRepository = preferencesRepository,
                observeWalletsWithBalancesUseCase = observeWalletsWithBalancesUseCase,
                addIncomeUseCase = addIncomeUseCase,
                addIncomePaymentUseCase = addIncomePaymentUseCase,
                addExpenseUseCase = addExpenseUseCase,
                backupManager = backupManager
            ) as T
        }
    }
}
