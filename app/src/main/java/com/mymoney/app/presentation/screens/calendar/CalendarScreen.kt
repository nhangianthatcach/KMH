package com.mymoney.app.presentation.screens.calendar

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.EventNote
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.mymoney.app.core.theme.LocalMyMoneyColors
import com.mymoney.app.core.util.CurrencyStyle
import com.mymoney.app.core.util.DateUtils
import com.mymoney.app.core.util.MoneyFormatter
import com.mymoney.app.domain.calculator.FinancialCalculator
import com.mymoney.app.domain.model.*
import com.mymoney.app.presentation.components.*
import kotlinx.coroutines.flow.distinctUntilChanged
import java.time.DayOfWeek
import java.time.YearMonth
import java.time.temporal.ChronoUnit

private const val CALENDAR_PAGER_COUNT = 2401
private const val CALENDAR_CENTER_PAGE = 1200

/** Chế độ hiển thị của tab Lịch: Thu (tên việc), Chi (tên khoản chi), Thực tế (chỉ số tiền thu - chi). */
private enum class CalendarDisplayMode(val label: String) {
    INCOME("Thu"),
    EXPENSE("Chi"),
    ACTUAL("Thực tế")
}

@Composable
fun CalendarScreen(
    viewModel: CalendarViewModel,
    onOpenSearch: () -> Unit,
    onOpenRecurring: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsState()
    val colors = LocalMyMoneyColors.current
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var showChooserSheet by remember { mutableStateOf(false) }
    var showExpenseSheet by remember { mutableStateOf(false) }
    var showIncomeSheet by remember { mutableStateOf(false) }
    var showCalendarImportDialog by remember { mutableStateOf(false) }
    var dayPopupEpochDay by remember { mutableStateOf<Long?>(null) }
    var editingTransaction by remember { mutableStateOf<TransactionRecord?>(null) }
    var duplicatingTransaction by remember { mutableStateOf<TransactionRecord?>(null) }
    var convertingNote by remember { mutableStateOf<CalendarNote?>(null) }

    val calendarPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            showCalendarImportDialog = true
        }
    }

    LaunchedEffect(state.message) {
        val msg = state.message
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    val categoryMap = remember(state.categories) { state.categories.associateBy { it.id } }
    val walletMap = remember(state.walletsWithBalances) { state.walletsWithBalances.associateBy { it.wallet.id } }
    val listState = rememberLazyListState()
    var displayModeName by rememberSaveable { mutableStateOf(CalendarDisplayMode.INCOME.name) }
    val displayMode = remember(displayModeName) { CalendarDisplayMode.valueOf(displayModeName) }

    LaunchedEffect(state.currentMonth, state.viewMode) {
        if (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0) {
            listState.scrollToItem(0)
        }
    }

    CompositionLocalProvider(LocalJobHistory provides state.allTransactions) {
    Scaffold(
        containerColor = colors.primaryBg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
        ) {
            CalendarTopHeader(
                state = state,
                onPrev = viewModel::previousPeriod,
                onNext = viewModel::nextPeriod,
                onToday = viewModel::jumpToToday,
                onModeChange = viewModel::setViewMode,
                displayMode = displayMode,
                onDisplayModeChange = { displayModeName = it.name },
                onOpenSearch = onOpenSearch,
                onSyncCalendar = {
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.READ_CALENDAR
                    ) == PackageManager.PERMISSION_GRANTED
                    if (granted) {
                        showCalendarImportDialog = true
                    } else {
                        calendarPermissionLauncher.launch(Manifest.permission.READ_CALENDAR)
                    }
                }
            )

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 110.dp)
            ) {

            if (state.pendingRecurring.isNotEmpty()) {
                item {
                    PendingRecurringBanner(
                        items = state.pendingRecurring,
                        currencyStyle = state.preferences.currencyStyle,
                        onConfirm = viewModel::confirmPendingRecurring,
                        onSkip = viewModel::skipPendingRecurring,
                        onOpenAll = onOpenRecurring
                    )
                }
            }

            item {
                SwipeableCalendarSection(
                    state = state,
                    displayMode = displayMode,
                    onSelectDay = { epochDay ->
                        viewModel.selectDay(epochDay)
                        dayPopupEpochDay = epochDay
                    },
                    onSelectMonth = viewModel::selectMonth
                )
            }

            item {
                SelectedDayDetailHeader(
                    summary = state.selectedDaySummary,
                    todayEpochDay = state.todayEpochDay,
                    currencyStyle = state.preferences.currencyStyle,
                    onAddClick = {
                        convertingNote = null
                        showChooserSheet = true
                    },
                    modifier = Modifier.onHorizontalSwipe(
                        onSwipeLeft = { viewModel.selectDay(state.selectedEpochDay + 1) },
                        onSwipeRight = { viewModel.selectDay(state.selectedEpochDay - 1) }
                    )
                )
            }

            val incomes = if (displayMode == CalendarDisplayMode.INCOME) {
                state.selectedDaySummary.transactions.filter { it.type == TransactionType.INCOME }
            } else emptyList()
            val expenses = if (displayMode == CalendarDisplayMode.EXPENSE) {
                state.selectedDaySummary.transactions.filter { it.type == TransactionType.EXPENSE }
            } else emptyList()
            val notes = if (displayMode == CalendarDisplayMode.INCOME) state.selectedDayNotes else emptyList()

            if (displayMode == CalendarDisplayMode.ACTUAL) {
                item {
                    DayTotalsSection(
                        mode = displayMode,
                        summary = state.selectedDaySummary,
                        currencyStyle = state.preferences.currencyStyle
                    )
                }
            } else if (incomes.isEmpty() && expenses.isEmpty() && notes.isEmpty()) {
                item {
                    EmptyStateBox(
                        icon = Icons.AutoMirrored.Rounded.EventNote,
                        title = if (displayMode == CalendarDisplayMode.INCOME) {
                            "Chưa có việc ngày ${DateUtils.formatShortDate(state.selectedEpochDay)}"
                        } else {
                            "Chưa có khoản chi ngày ${DateUtils.formatShortDate(state.selectedEpochDay)}"
                        },
                        subtitle = "Nhấn dấu + ở góc phải để thêm khoản thu hoặc chi",
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
                item {
                    DayTotalsSection(
                        mode = displayMode,
                        summary = state.selectedDaySummary,
                        currencyStyle = state.preferences.currencyStyle
                    )
                }
            } else {
                if (incomes.isNotEmpty()) {
                    item {
                        SectionLabel(title = "Khoản thu (${incomes.size})", color = colors.incomeGreen)
                    }
                    items(incomes, key = { "inc_${it.id}" }) { tx ->
                        val unpaid = FinancialCalculator.computeUnpaidAmount(tx.actualAmount, tx.expectedAmount)
                        TransactionRowCard(
                            tx = tx,
                            category = tx.categoryId?.let { categoryMap[it] },
                            walletName = tx.walletId?.let { walletMap[it]?.wallet?.name },
                            currencyStyle = state.preferences.currencyStyle,
                            onClick = { viewModel.openTransactionDetail(tx.id) },
                            onQuickReceive = if (unpaid > 0L) {
                                { viewModel.markIncomeFullyReceived(tx) }
                            } else null
                        )
                    }
                }

                if (expenses.isNotEmpty()) {
                    item {
                        SectionLabel(title = "Khoản chi (${expenses.size})", color = colors.expenseRed)
                    }
                    items(expenses, key = { "exp_${it.id}" }) { tx ->
                        TransactionRowCard(
                            tx = tx,
                            category = tx.categoryId?.let { categoryMap[it] },
                            walletName = tx.walletId?.let { walletMap[it]?.wallet?.name },
                            currencyStyle = state.preferences.currencyStyle,
                            onClick = { viewModel.openTransactionDetail(tx.id) }
                        )
                    }
                }

                if (notes.isNotEmpty()) {
                    item {
                        SectionLabel(title = "Ghi chú từ Lịch (${notes.size})", color = Color(0xFF93C5FD))
                    }
                    items(notes, key = { "note_${it.id}" }) { note ->
                        CalendarNoteRowCard(
                            note = note,
                            currencyStyle = state.preferences.currencyStyle,
                            onConvertIncome = {
                                editingTransaction = null
                                convertingNote = note
                                showIncomeSheet = true
                            },
                            onConvertExpense = {
                                editingTransaction = null
                                convertingNote = note
                                showExpenseSheet = true
                            },
                            onDelete = { viewModel.deleteCalendarNote(note.id) }
                        )
                    }
                }

                // Tổng tiền chỉ hiện khi kéo xuống cuối danh sách
                item {
                    DayTotalsSection(
                        mode = displayMode,
                        summary = state.selectedDaySummary,
                        currencyStyle = state.preferences.currencyStyle
                    )
                }
            }
        }
        }
    }

    if (dayPopupEpochDay != null && state.selectedTransactionDetail == null && duplicatingTransaction == null && !showIncomeSheet && !showExpenseSheet && !showChooserSheet) {
        DaySummaryBottomSheet(
            displayMode = displayMode,
            summary = state.selectedDaySummary,
            notes = state.selectedDayNotes,
            todayEpochDay = state.todayEpochDay,
            categoryMap = categoryMap,
            walletMap = walletMap,
            currencyStyle = state.preferences.currencyStyle,
            onDismiss = { dayPopupEpochDay = null },
            onAddIncome = {
                convertingNote = null
                editingTransaction = null
                showIncomeSheet = true
            },
            onAddExpense = {
                convertingNote = null
                editingTransaction = null
                showExpenseSheet = true
            },
            onTransactionClick = { txId ->
                viewModel.openTransactionDetail(txId)
            },
            onQuickReceive = { tx ->
                viewModel.markIncomeFullyReceived(tx)
            },
            onConvertNoteIncome = { note ->
                editingTransaction = null
                convertingNote = note
                showIncomeSheet = true
            },
            onConvertNoteExpense = { note ->
                editingTransaction = null
                convertingNote = note
                showExpenseSheet = true
            },
            onDeleteNote = { noteId -> viewModel.deleteCalendarNote(noteId) }
        )
    }

    if (showChooserSheet) {
        AddTransactionChooserSheet(
            selectedEpochDay = state.selectedEpochDay,
            onDismiss = { showChooserSheet = false },
            onAddIncome = {
                editingTransaction = null
                showIncomeSheet = true
            },
            onAddExpense = {
                editingTransaction = null
                showExpenseSheet = true
            }
        )
    }

    if (showExpenseSheet) {
        val notePrefill = convertingNote
        QuickExpenseSheet(
            initialDateEpochDay = notePrefill?.dateEpochDay ?: state.selectedEpochDay,
            existingExpense = editingTransaction?.takeIf { it.type == TransactionType.EXPENSE },
            prefillTitle = notePrefill?.title,
            prefillAmount = notePrefill?.parsedAmount,
            prefillStartMinutes = notePrefill?.startTimeMinutes,
            prefillEndMinutes = notePrefill?.endTimeMinutes,
            prefillNote = notePrefill?.description?.takeIf { it.isNotBlank() },
            categories = state.categories,
            wallets = state.walletsWithBalances,
            currencyStyle = state.preferences.currencyStyle,
            onCopyReceiptImage = viewModel::copyReceiptImage,
            onDismiss = {
                showExpenseSheet = false
                editingTransaction = null
                convertingNote = null
            },
            onSave = { title, amount, dateEpochDay, startMins, endMins, categoryId, walletId, note, receiptUri ->
                val edit = editingTransaction
                if (edit != null && amount != null) {
                    viewModel.updateExpense(edit.id, title, amount, dateEpochDay, startMins, endMins, categoryId, walletId, note, receiptUri)
                } else {
                    viewModel.addExpense(
                        title,
                        amount,
                        dateEpochDay,
                        startMins,
                        endMins,
                        categoryId,
                        walletId,
                        note,
                        receiptUri,
                        sourceNoteId = notePrefill?.id
                    )
                }
                showExpenseSheet = false
                editingTransaction = null
                convertingNote = null
            }
        )
    }

    if (showIncomeSheet) {
        val notePrefill = convertingNote
        val prefillActual = if (notePrefill?.isDone == true) notePrefill.parsedAmount else null
        IncomeFormSheet(
            initialDateEpochDay = notePrefill?.dateEpochDay ?: state.selectedEpochDay,
            existingIncome = editingTransaction?.takeIf { it.type == TransactionType.INCOME },
            prefillTitle = notePrefill?.title,
            prefillExpectedAmount = notePrefill?.parsedAmount,
            prefillActualAmount = prefillActual,
            prefillStartMinutes = notePrefill?.startTimeMinutes,
            prefillEndMinutes = notePrefill?.endTimeMinutes,
            prefillNote = notePrefill?.description?.takeIf { it.isNotBlank() },
            categories = state.categories,
            wallets = state.walletsWithBalances,
            currencyStyle = state.preferences.currencyStyle,
            onDismiss = {
                showIncomeSheet = false
                editingTransaction = null
                convertingNote = null
            },
            onSave = { title, dateEpochDay, startMins, endMins, categoryId, walletId, expected, actual, note ->
                val edit = editingTransaction
                if (edit != null) {
                    viewModel.updateIncome(edit.id, title, dateEpochDay, startMins, endMins, categoryId, walletId, expected, actual, note)
                } else {
                    viewModel.addIncome(
                        title,
                        dateEpochDay,
                        startMins,
                        endMins,
                        categoryId,
                        walletId,
                        expected,
                        actual,
                        note,
                        sourceNoteId = notePrefill?.id
                    )
                }
                showIncomeSheet = false
                editingTransaction = null
                convertingNote = null
            }
        )
    }

    val detailTx = state.selectedTransactionDetail
    if (detailTx != null) {
        TransactionDetailSheet(
            transaction = detailTx,
            category = detailTx.categoryId?.let { categoryMap[it] },
            wallet = detailTx.walletId?.let { walletMap[it]?.wallet },
            wallets = state.walletsWithBalances,
            payments = state.selectedTransactionPayments,
            currencyStyle = state.preferences.currencyStyle,
            onDismiss = { viewModel.openTransactionDetail(null) },
            onEdit = {
                editingTransaction = detailTx
                viewModel.openTransactionDetail(null)
                if (detailTx.type == TransactionType.INCOME) {
                    showIncomeSheet = true
                } else {
                    showExpenseSheet = true
                }
            },
            onDuplicate = {
                duplicatingTransaction = detailTx
                viewModel.openTransactionDetail(null)
            },
            onSoftDelete = { viewModel.softDeleteTransaction(detailTx.id) },
            onAddPayment = { amt, day, wId, note ->
                viewModel.addIncomePayment(detailTx.id, amt, day, wId, note)
            }
        )
    }

    duplicatingTransaction?.let { dupTx ->
        DuplicateTransactionDialog(
            transaction = dupTx,
            currencyStyle = state.preferences.currencyStyle,
            onDismiss = { duplicatingTransaction = null },
            onConfirm = { targetDays ->
                viewModel.duplicateTransaction(dupTx, targetDays)
                duplicatingTransaction = null
            }
        )
    }

    if (showCalendarImportDialog) {
        AlertDialog(
            onDismissRequest = { showCalendarImportDialog = false },
            title = { Text("Đồng bộ ghi chú từ Lịch điện thoại") },
            text = {
                Text(
                    "Lấy toàn bộ sự kiện/ghi chú từ Lịch Xiaomi vào KMH (tự bỏ qua các mục đã nhập trước đó). Bạn muốn nhập theo cách nào?"
                )
            },
            confirmButton = {
                Button(onClick = {
                    showCalendarImportDialog = false
                    viewModel.importDeviceCalendar(autoCreateIncomeForAmounts = false)
                }) {
                    Text("Nhập tất cả làm Ghi chú")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showCalendarImportDialog = false
                    viewModel.importDeviceCalendar(autoCreateIncomeForAmounts = true)
                }) {
                    Text("Tạo Thu nếu có số tiền")
                }
            }
        )
    }
    } // CompositionLocalProvider(LocalJobHistory)
}

@Composable
private fun CalendarTopHeader(
    state: CalendarUiState,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onToday: () -> Unit,
    onModeChange: (CalendarViewMode) -> Unit,
    displayMode: CalendarDisplayMode,
    onDisplayModeChange: (CalendarDisplayMode) -> Unit,
    onOpenSearch: () -> Unit,
    onSyncCalendar: () -> Unit
) {
    val colors = LocalMyMoneyColors.current
    val todayDayNumber = DateUtils.toLocalDate(state.todayEpochDay).dayOfMonth
    val showTodayPill = state.selectedEpochDay != state.todayEpochDay ||
        DateUtils.toYearMonth(state.todayEpochDay) != state.currentMonth

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.weight(1f)) {
                Text(
                    text = DateUtils.formatHeaderYearMonth(state.currentMonth),
                    color = colors.primaryText,
                    fontSize = 25.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = DateUtils.formatRelativeDayLabel(state.selectedEpochDay, state.todayEpochDay),
                    color = colors.secondaryText,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(bottom = 3.dp)
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (showTodayPill) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = colors.primaryAccent,
                        modifier = Modifier
                            .padding(end = 4.dp)
                            .clickable(onClick = onToday)
                    ) {
                        Text(
                            text = "$todayDayNumber",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
                IconButton(onClick = onSyncCalendar, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.Sync, contentDescription = "Đồng bộ Lịch", tint = colors.primaryAccent, modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = onOpenSearch, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.Search, contentDescription = "Tìm kiếm", tint = colors.primaryText, modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = onPrev, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.ChevronLeft, contentDescription = "Tháng trước", tint = colors.primaryText)
                }
                IconButton(onClick = onNext, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.ChevronRight, contentDescription = "Tháng sau", tint = colors.primaryText)
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(colors.secondaryBg)
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            CalendarViewMode.entries.forEach { mode ->
                val selected = state.viewMode == mode
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (selected) colors.cardBg else Color.Transparent)
                        .clickable { onModeChange(mode) }
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = mode.labelVi,
                        color = if (selected) colors.primaryText else colors.secondaryText,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(colors.secondaryBg)
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            CalendarDisplayMode.entries.forEach { mode ->
                val selected = displayMode == mode
                val accent = when (mode) {
                    CalendarDisplayMode.INCOME -> colors.incomeGreen
                    CalendarDisplayMode.EXPENSE -> colors.expenseRed
                    CalendarDisplayMode.ACTUAL -> colors.primaryAccent
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (selected) accent.copy(alpha = 0.22f) else Color.Transparent)
                        .border(
                            width = if (selected) 1.dp else 0.dp,
                            color = if (selected) accent else Color.Transparent,
                            shape = RoundedCornerShape(9.dp)
                        )
                        .clickable { onDisplayModeChange(mode) }
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = mode.label,
                        color = if (selected) accent else colors.secondaryText,
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }
    }
}

@Composable
private fun DayOfWeekHeaderRow(firstDayOfWeek: DayOfWeek) {
    val colors = LocalMyMoneyColors.current
    val days = remember(firstDayOfWeek) { DateUtils.orderedDaysOfWeek(firstDayOfWeek) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 4.dp)
    ) {
        days.forEach { dow ->
            val isWeekend = dow == DayOfWeek.SATURDAY || dow == DayOfWeek.SUNDAY
            Text(
                text = DateUtils.formatDayOfWeekShortVi(dow),
                color = if (isWeekend) colors.primaryAccent else colors.secondaryText,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun SwipeableCalendarSection(
    state: CalendarUiState,
    displayMode: CalendarDisplayMode,
    onSelectDay: (Long) -> Unit,
    onSelectMonth: (YearMonth) -> Unit
) {
    val anchorToday = state.todayEpochDay
    val anchorTodayMonth = remember(anchorToday) { DateUtils.toYearMonth(anchorToday) }
    val anchorWeekStart = remember(anchorToday, state.preferences.firstDayOfWeek) {
        DateUtils.weekRange(anchorToday, state.preferences.firstDayOfWeek).first
    }

    val targetPage = remember(
        state.viewMode,
        state.currentMonth,
        state.selectedEpochDay,
        anchorToday,
        anchorTodayMonth,
        anchorWeekStart,
        state.preferences.firstDayOfWeek
    ) {
        val offset = when (state.viewMode) {
            CalendarViewMode.MONTH -> ChronoUnit.MONTHS.between(anchorTodayMonth, state.currentMonth).toInt()
            CalendarViewMode.WEEK -> {
                val curWeekStart = DateUtils.weekRange(state.selectedEpochDay, state.preferences.firstDayOfWeek).first
                ((curWeekStart - anchorWeekStart) / 7L).toInt()
            }
            CalendarViewMode.DAY -> (state.selectedEpochDay - anchorToday).toInt()
        }
        (CALENDAR_CENTER_PAGE + offset).coerceIn(0, CALENDAR_PAGER_COUNT - 1)
    }

    val latestState by rememberUpdatedState(state)

    key(state.viewMode, state.preferences.firstDayOfWeek) {
        val pagerState = rememberPagerState(
            initialPage = targetPage,
            pageCount = { CALENDAR_PAGER_COUNT }
        )

        LaunchedEffect(pagerState) {
            snapshotFlow { pagerState.settledPage }
                .distinctUntilChanged()
                .collect { page ->
                    val offset = page - CALENDAR_CENTER_PAGE
                    val cur = latestState
                    when (cur.viewMode) {
                        CalendarViewMode.MONTH -> {
                            val pageMonth = anchorTodayMonth.plusMonths(offset.toLong())
                            if (pageMonth != cur.currentMonth) {
                                onSelectMonth(pageMonth)
                            }
                        }
                        CalendarViewMode.WEEK -> {
                            val pageWeekStart = anchorWeekStart + offset * 7L
                            val curWeekStart = DateUtils.weekRange(cur.selectedEpochDay, cur.preferences.firstDayOfWeek).first
                            if (pageWeekStart != curWeekStart) {
                                onSelectDay(pageWeekStart)
                            }
                        }
                        CalendarViewMode.DAY -> {
                            val pageDay = anchorToday + offset.toLong()
                            if (pageDay != cur.selectedEpochDay) {
                                onSelectDay(pageDay)
                            }
                        }
                    }
                }
        }

        LaunchedEffect(targetPage) {
            if (pagerState.currentPage != targetPage && !pagerState.isScrollInProgress) {
                pagerState.animateScrollToPage(targetPage)
            }
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            if (state.viewMode != CalendarViewMode.DAY) {
                DayOfWeekHeaderRow(state.preferences.firstDayOfWeek)
            }
            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 1,
                modifier = Modifier.fillMaxWidth()
            ) { page ->
                val offset = page - CALENDAR_CENTER_PAGE
                when (state.viewMode) {
                    CalendarViewMode.MONTH -> {
                        val pageMonth = anchorTodayMonth.plusMonths(offset.toLong())
                        val pageCells = remember(pageMonth, state.preferences.firstDayOfWeek) {
                            DateUtils.buildMonthCalendarCells(pageMonth, state.preferences.firstDayOfWeek)
                        }
                        MonthCalendarGrid(
                            pageMonth = pageMonth,
                            monthCells = pageCells,
                            selectedEpochDay = state.selectedEpochDay,
                            todayEpochDay = state.todayEpochDay,
                            transactionsByDay = state.transactionsByDay,
                            notesByDay = state.notesByDay,
                            displayMode = displayMode,
                            onSelectDay = onSelectDay
                        )
                    }
                    CalendarViewMode.WEEK -> {
                        val weekStart = anchorWeekStart + offset * 7L
                        val weekCells = remember(weekStart) { (weekStart until weekStart + 7L).toList() }
                        WeekCalendarStrip(
                            weekCells = weekCells,
                            selectedEpochDay = state.selectedEpochDay,
                            todayEpochDay = state.todayEpochDay,
                            transactionsByDay = state.transactionsByDay,
                            notesByDay = state.notesByDay,
                            displayMode = displayMode,
                            onSelectDay = onSelectDay
                        )
                    }
                    CalendarViewMode.DAY -> {
                        val pageDay = anchorToday + offset.toLong()
                        DayFocusCard(
                            epochDay = pageDay,
                            onPrevDay = { onSelectDay(pageDay - 1) },
                            onNextDay = { onSelectDay(pageDay + 1) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthCalendarGrid(
    pageMonth: YearMonth,
    monthCells: List<Long>,
    selectedEpochDay: Long,
    todayEpochDay: Long,
    transactionsByDay: Map<Long, List<TransactionRecord>>,
    notesByDay: Map<Long, List<CalendarNote>>,
    displayMode: CalendarDisplayMode,
    onSelectDay: (Long) -> Unit
) {
    val weeks = remember(monthCells) { monthCells.chunked(7) }
    Column(modifier = Modifier.fillMaxWidth()) {
        weeks.forEach { weekDays ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                weekDays.forEach { epochDay ->
                    val date = DateUtils.toLocalDate(epochDay)
                    val inMonth = DateUtils.toYearMonth(epochDay) == pageMonth
                    val isWeekend = date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY
                    val isSelected = epochDay == selectedEpochDay
                    val isToday = epochDay == todayEpochDay
                    val dayTxs = transactionsByDay[epochDay].orEmpty()
                    val dayNotes = notesByDay[epochDay].orEmpty()

                    CalendarDayCell(
                        dayNumber = date.dayOfMonth,
                        inMonth = inMonth,
                        isWeekend = isWeekend,
                        isSelected = isSelected,
                        isToday = isToday,
                        transactions = dayTxs,
                        notes = dayNotes,
                        displayMode = displayMode,
                        onClick = { onSelectDay(epochDay) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
        }
    }
}

@Composable
private fun WeekCalendarStrip(
    weekCells: List<Long>,
    selectedEpochDay: Long,
    todayEpochDay: Long,
    transactionsByDay: Map<Long, List<TransactionRecord>>,
    notesByDay: Map<Long, List<CalendarNote>>,
    displayMode: CalendarDisplayMode,
    onSelectDay: (Long) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        weekCells.forEach { epochDay ->
            val date = DateUtils.toLocalDate(epochDay)
            val isWeekend = date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY
            val isSelected = epochDay == selectedEpochDay
            val isToday = epochDay == todayEpochDay
            val dayTxs = transactionsByDay[epochDay].orEmpty()
            val dayNotes = notesByDay[epochDay].orEmpty()
            CalendarDayCell(
                dayNumber = date.dayOfMonth,
                inMonth = true,
                isWeekend = isWeekend,
                isSelected = isSelected,
                isToday = isToday,
                transactions = dayTxs,
                notes = dayNotes,
                displayMode = displayMode,
                maxVisibleItems = 4,
                cellHeightDp = 112,
                onClick = { onSelectDay(epochDay) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun DayFocusCard(
    epochDay: Long,
    onPrevDay: () -> Unit,
    onNextDay: () -> Unit
) {
    val colors = LocalMyMoneyColors.current
    MyMoneyCard(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onPrevDay) {
                Icon(Icons.Rounded.ChevronLeft, contentDescription = "Ngày trước", tint = colors.primaryText)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = DateUtils.formatDayOfWeekFullVi(epochDay),
                    color = colors.primaryAccent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = DateUtils.formatDate(epochDay),
                    color = colors.primaryText,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            IconButton(onClick = onNextDay) {
                Icon(Icons.Rounded.ChevronRight, contentDescription = "Ngày sau", tint = colors.primaryText)
            }
        }
    }
}

private data class CellTag(
    val text: String,
    val bg: Color,
    val fg: Color
)

@Composable
private fun CalendarDayCell(
    dayNumber: Int,
    inMonth: Boolean,
    isWeekend: Boolean,
    isSelected: Boolean,
    isToday: Boolean,
    transactions: List<TransactionRecord>,
    notes: List<CalendarNote>,
    displayMode: CalendarDisplayMode,
    maxVisibleItems: Int = 2,
    cellHeightDp: Int = 66,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalMyMoneyColors.current

    val numberColor = when {
        isSelected -> Color.White
        !inMonth -> colors.secondaryText.copy(alpha = 0.35f)
        isWeekend -> colors.primaryAccent
        else -> colors.primaryText
    }

    val noteBg = if (colors.isDark) Color(0xFF1C2B45) else Color(0xFFE0ECFF)
    val noteFg = if (colors.isDark) Color(0xFFBFDBFE) else Color(0xFF1E40AF)
    // Màu xám cho khoản CHƯA về tiền
    val grayBg = if (colors.isDark) Color(0xFF2B3140) else Color(0xFFE5E7EB)
    val grayFg = if (colors.isDark) Color(0xFF9AA4B5) else Color(0xFF6B7280)

    val allTags = remember(transactions, notes, colors, inMonth, displayMode) {
        when (displayMode) {
            // Thu: chỉ hiện TÊN việc. Chưa về tiền = xám, đã về tiền = xanh
            CalendarDisplayMode.INCOME -> {
                val incTags = transactions.filter { it.type == TransactionType.INCOME }.map { tx ->
                    if (tx.actualAmount > 0L) {
                        CellTag(text = tx.title, bg = colors.incomeChipBg, fg = colors.incomeChipText)
                    } else {
                        CellTag(text = tx.title, bg = grayBg, fg = grayFg)
                    }
                }
                val noteTags = notes.map { n -> CellTag(text = n.title, bg = noteBg, fg = noteFg) }
                incTags + noteTags
            }
            // Chi: chỉ hiện TÊN khoản chi
            CalendarDisplayMode.EXPENSE -> {
                transactions.filter { it.type == TransactionType.EXPENSE }.map { tx ->
                    CellTag(text = tx.title, bg = colors.expenseChipBg, fg = colors.expenseChipText)
                }
            }
            // Thực tế: dòng XÁM = tổng có thể nhận (cả tiền chưa về) - chi, dòng XANH = đã nhận - chi
            CalendarDisplayMode.ACTUAL -> {
                val incomes = transactions.filter { it.type == TransactionType.INCOME }
                val actualIncome = incomes.sumOf { it.actualAmount }
                val potentialIncome = incomes.sumOf { maxOf(it.expectedAmount ?: it.actualAmount, it.actualAmount) }
                val expense = transactions.filter { it.type == TransactionType.EXPENSE }.sumOf { it.actualAmount }
                val actualNet = actualIncome - expense
                val potentialNet = potentialIncome - expense
                fun fmt(v: Long): String {
                    val sign = if (v > 0L) "+" else if (v < 0L) "-" else ""
                    return sign + MoneyFormatter.formatCompact(kotlin.math.abs(v))
                }
                val tags = mutableListOf<CellTag>()
                if (potentialIncome != actualIncome) {
                    tags.add(CellTag(text = fmt(potentialNet), bg = grayBg, fg = grayFg))
                }
                if (actualIncome != 0L || expense != 0L) {
                    tags.add(
                        CellTag(
                            text = fmt(actualNet),
                            bg = if (actualNet >= 0L) colors.incomeChipBg else colors.expenseChipBg,
                            fg = if (actualNet >= 0L) colors.incomeChipText else colors.expenseChipText
                        )
                    )
                }
                tags
            }
        }
    }

    val visibleTags = allTags.take(maxVisibleItems)
    val overflowCount = (allTags.size - visibleTags.size).coerceAtLeast(0)

    Column(
        modifier = modifier
            .height(cellHeightDp.dp)
            .clip(RoundedCornerShape(10.dp))
            .then(
                if (isToday && !isSelected) {
                    Modifier.border(1.dp, colors.primaryAccent.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                } else Modifier
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 2.dp, vertical = 3.dp)
            .clipToBounds(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(if (isSelected) colors.primaryAccent else Color.Transparent),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = dayNumber.toString(),
                color = numberColor,
                fontSize = 13.sp,
                fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1
            )
        }

        Spacer(modifier = Modifier.height(2.dp))

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            visibleTags.forEach { tag ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp))
                        .background(tag.bg.copy(alpha = if (inMonth) 0.94f else 0.45f))
                        .padding(horizontal = 3.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = tag.text,
                        color = tag.fg,
                        fontSize = 9.sp,
                        lineHeight = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (overflowCount > 0) {
                Text(
                    text = "+$overflowCount",
                    color = colors.secondaryText,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun CalendarNoteRowCard(
    note: CalendarNote,
    currencyStyle: CurrencyStyle,
    onConvertIncome: () -> Unit,
    onConvertExpense: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = LocalMyMoneyColors.current
    MyMoneyCard(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CategoryAvatar(iconName = "event", colorHex = 0xFF60A5FAL)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = note.title,
                    color = colors.primaryText,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val sub = buildString {
                    if (note.timeLabel.isNotBlank()) append(note.timeLabel)
                    if (note.description.isNotBlank()) {
                        if (isNotEmpty()) append(" • ")
                        append(note.description)
                    }
                    if (note.parsedAmount != null) {
                        if (isNotEmpty()) append(" • ")
                        append("Gợi ý: ${MoneyFormatter.formatAmount(note.parsedAmount, currencyStyle)}")
                    }
                }
                if (sub.isNotBlank()) {
                    Text(
                        text = sub,
                        color = colors.secondaryText,
                        fontSize = 12.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Rounded.Close, contentDescription = "Xóa", tint = colors.secondaryText, modifier = Modifier.size(16.dp))
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = onConvertIncome,
                border = BorderStroke(0.8.dp, colors.incomeGreen.copy(alpha = 0.6f)),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                modifier = Modifier.height(32.dp)
            ) {
                Text("+ Khoản thu", color = colors.incomeGreen, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
            OutlinedButton(
                onClick = onConvertExpense,
                border = BorderStroke(0.8.dp, colors.expenseRed.copy(alpha = 0.6f)),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                modifier = Modifier.height(32.dp)
            ) {
                Text("+ Khoản chi", color = colors.expenseRed, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun SelectedDayDetailHeader(
    summary: DaySummary,
    todayEpochDay: Long,
    currencyStyle: CurrencyStyle,
    onAddClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalMyMoneyColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        HorizontalDivider(color = colors.divider.copy(alpha = 0.7f))
        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "${DateUtils.formatDayOfWeekFullVi(summary.epochDay)}, ${DateUtils.formatDate(summary.epochDay)}",
                    color = colors.primaryText,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = DateUtils.formatRelativeDayLabel(summary.epochDay, todayEpochDay),
                    color = colors.secondaryText,
                    fontSize = 12.sp
                )
            }

            Surface(
                shape = CircleShape,
                color = colors.primaryAccent,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onAddClick)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Thêm giao dịch",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

    }
}

/** Khối tổng tiền của ngày – đặt cuối danh sách nên chỉ thấy khi kéo xuống. */
@Composable
private fun DayTotalsSection(
    mode: CalendarDisplayMode,
    summary: DaySummary,
    currencyStyle: CurrencyStyle,
    modifier: Modifier = Modifier
) {
    val colors = LocalMyMoneyColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (mode == CalendarDisplayMode.ACTUAL) {
            DaySummaryMetricBox(
                label = "Có thể nhận (cả tiền chưa về)",
                amountText = MoneyFormatter.formatAmount(summary.expectedIncome, currencyStyle),
                valueColor = colors.secondaryText,
                modifier = Modifier.fillMaxWidth()
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        when (mode) {
            CalendarDisplayMode.INCOME, CalendarDisplayMode.EXPENSE -> {
                DaySummaryMetricBox(
                    label = "Tổng thu hôm nay",
                    amountText = MoneyFormatter.formatAmount(summary.actualIncome, currencyStyle),
                    valueColor = colors.incomeGreen,
                    modifier = Modifier.weight(1f)
                )
                DaySummaryMetricBox(
                    label = "Tổng chi hôm nay",
                    amountText = MoneyFormatter.formatAmount(summary.expense, currencyStyle),
                    valueColor = colors.expenseRed,
                    modifier = Modifier.weight(1f)
                )
            }
            CalendarDisplayMode.ACTUAL -> {
                DaySummaryMetricBox(
                    label = "Thu thực nhận",
                    amountText = MoneyFormatter.formatAmount(summary.actualIncome, currencyStyle),
                    valueColor = colors.incomeGreen,
                    modifier = Modifier.weight(1f)
                )
                DaySummaryMetricBox(
                    label = "Tổng chi",
                    amountText = MoneyFormatter.formatAmount(summary.expense, currencyStyle),
                    valueColor = colors.expenseRed,
                    modifier = Modifier.weight(1f)
                )
                DaySummaryMetricBox(
                    label = "Thực tế (thu - chi)",
                    amountText = MoneyFormatter.formatSigned(summary.netDifference, style = currencyStyle),
                    valueColor = if (summary.netDifference >= 0L) colors.incomeGreen else colors.expenseRed,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        }
    }
}

@Composable
private fun DaySummaryMetricBox(
    label: String,
    amountText: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    val colors = LocalMyMoneyColors.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = colors.cardBg,
        border = BorderStroke(0.7.dp, colors.divider.copy(alpha = 0.6f))
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)) {
            Text(
                text = label,
                color = colors.secondaryText,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = amountText,
                color = valueColor,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SectionLabel(title: String, color: Color) {
    Text(
        text = title,
        color = color,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
    )
}

@Composable
fun TransactionRowCard(
    tx: TransactionRecord,
    category: Category?,
    walletName: String?,
    currencyStyle: CurrencyStyle,
    onClick: () -> Unit,
    onQuickReceive: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = LocalMyMoneyColors.current
    val isIncome = tx.type == TransactionType.INCOME
    val isUnpaid = isIncome && tx.actualAmount <= 0L
    val amountColor = when {
        isUnpaid -> colors.secondaryText
        isIncome -> colors.incomeGreen
        else -> colors.expenseRed
    }

    MyMoneyCard(
        onClick = onClick,
        modifier = modifier.padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CategoryAvatar(
                iconName = category?.iconName ?: if (isIncome) "payments" else "category",
                colorHex = if (isUnpaid) 0xFF9AA4B5L else category?.colorHex ?: if (isIncome) 0xFF4ADE80L else 0xFFFB7185L
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tx.title,
                    color = if (isUnpaid) colors.secondaryText else colors.primaryText,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                val timeRange = DateUtils.formatTimeRange(tx.startTimeMinutes, tx.endTimeMinutes)
                val meta = buildString {
                    if (timeRange.isNotBlank()) append("🕒 $timeRange • ")
                    append(category?.name ?: "Khác")
                    if (!walletName.isNullOrBlank()) append(" • $walletName")
                    if (isIncome && tx.expectedAmount != null && tx.actualAmount < tx.expectedAmount) {
                        append(" • Dự kiến ${MoneyFormatter.formatCompact(tx.expectedAmount)}")
                    }
                    if (tx.receiptUri != null) append(" • Có hóa đơn")
                }
                Text(
                    text = meta,
                    color = colors.secondaryText,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = MoneyFormatter.formatSigned(tx.actualAmount, isIncome = isIncome, style = currencyStyle),
                    color = amountColor,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                if (isIncome) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (onQuickReceive != null && FinancialCalculator.computeUnpaidAmount(tx.actualAmount, tx.expectedAmount) > 0L) {
                            QuickReceiveButton(
                                label = "Đã nhận đủ",
                                onClick = onQuickReceive
                            )
                        }
                        IncomeStatusBadge(
                            FinancialCalculator.computeIncomeStatus(tx.actualAmount, tx.expectedAmount)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PendingRecurringBanner(
    items: List<PendingRecurringItem>,
    currencyStyle: CurrencyStyle,
    onConfirm: (Long) -> Unit,
    onSkip: (Long) -> Unit,
    onOpenAll: () -> Unit
) {
    val colors = LocalMyMoneyColors.current
    val first = items.first()
    MyMoneyCard(
        containerColor = colors.elevatedCardBg,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Định kỳ đến hạn (${items.size})",
                color = colors.warningAmber,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
            TextButton(onClick = onOpenAll, contentPadding = PaddingValues(0.dp)) {
                Text("Xem tất cả", color = colors.primaryAccent, fontSize = 12.sp)
            }
        }
        Text(
            text = "${first.title} • ${MoneyFormatter.formatAmount(first.amount, currencyStyle)} (${DateUtils.formatDate(first.dueEpochDay)})",
            color = colors.primaryText,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { onConfirm(first.id) },
                colors = ButtonDefaults.buttonColors(containerColor = colors.primaryAccent),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.height(34.dp)
            ) {
                Text("Xác nhận", fontSize = 12.sp, color = Color.White)
            }
            OutlinedButton(
                onClick = { onSkip(first.id) },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.height(34.dp)
            ) {
                Text("Bỏ qua", fontSize = 12.sp, color = colors.secondaryText)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DaySummaryBottomSheet(
    displayMode: CalendarDisplayMode,
    summary: DaySummary,
    notes: List<CalendarNote>,
    todayEpochDay: Long,
    categoryMap: Map<Long, Category>,
    walletMap: Map<Long, WalletWithBalance>,
    currencyStyle: CurrencyStyle,
    onDismiss: () -> Unit,
    onAddIncome: () -> Unit,
    onAddExpense: () -> Unit,
    onTransactionClick: (Long) -> Unit,
    onQuickReceive: (TransactionRecord) -> Unit,
    onConvertNoteIncome: (CalendarNote) -> Unit,
    onConvertNoteExpense: (CalendarNote) -> Unit,
    onDeleteNote: (Long) -> Unit
) {
    val colors = LocalMyMoneyColors.current
    val incomes = if (displayMode == CalendarDisplayMode.INCOME) {
        summary.transactions.filter { it.type == TransactionType.INCOME }
    } else emptyList()
    val expenses = if (displayMode == CalendarDisplayMode.EXPENSE) {
        summary.transactions.filter { it.type == TransactionType.EXPENSE }
    } else emptyList()
    val shownNotes = if (displayMode == CalendarDisplayMode.INCOME) notes else emptyList()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.secondaryBg,
        dragHandle = { BottomSheetDefaults.DragHandle(color = colors.divider) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${DateUtils.formatDayOfWeekFullVi(summary.epochDay)}, ${DateUtils.formatDate(summary.epochDay)}",
                        color = colors.primaryText,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = DateUtils.formatRelativeDayLabel(summary.epochDay, todayEpochDay),
                        color = colors.secondaryText,
                        fontSize = 12.sp
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilledTonalButton(
                        onClick = onAddIncome,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text("+ Thu", color = colors.incomeGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    FilledTonalButton(
                        onClick = onAddExpense,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text("+ Chi", color = colors.expenseRed, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (displayMode == CalendarDisplayMode.ACTUAL) {
                DayTotalsSection(mode = displayMode, summary = summary, currencyStyle = currencyStyle)
            } else if (incomes.isEmpty() && expenses.isEmpty() && shownNotes.isEmpty()) {
                EmptyStateBox(
                    icon = Icons.AutoMirrored.Rounded.EventNote,
                    title = if (displayMode == CalendarDisplayMode.INCOME) "Chưa có công việc" else "Chưa có khoản chi",
                    subtitle = "Nhấn + Thu hoặc + Chi ở góc phải để ghi chép ngay",
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                DayTotalsSection(mode = displayMode, summary = summary, currencyStyle = currencyStyle)
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    if (incomes.isNotEmpty()) {
                        item {
                            SectionLabel(title = "Khoản thu / công việc (${incomes.size})", color = colors.incomeGreen)
                        }
                        items(incomes, key = { "pop_inc_${it.id}" }) { tx ->
                            val unpaid = FinancialCalculator.computeUnpaidAmount(tx.actualAmount, tx.expectedAmount)
                            TransactionRowCard(
                                tx = tx,
                                category = tx.categoryId?.let { categoryMap[it] },
                                walletName = tx.walletId?.let { walletMap[it]?.wallet?.name },
                                currencyStyle = currencyStyle,
                                onClick = { onTransactionClick(tx.id) },
                                onQuickReceive = if (unpaid > 0L) {
                                    { onQuickReceive(tx) }
                                } else null
                            )
                        }
                    }
                    if (expenses.isNotEmpty()) {
                        item {
                            SectionLabel(title = "Khoản chi (${expenses.size})", color = colors.expenseRed)
                        }
                        items(expenses, key = { "pop_exp_${it.id}" }) { tx ->
                            TransactionRowCard(
                                tx = tx,
                                category = tx.categoryId?.let { categoryMap[it] },
                                walletName = tx.walletId?.let { walletMap[it]?.wallet?.name },
                                currencyStyle = currencyStyle,
                                onClick = { onTransactionClick(tx.id) }
                            )
                        }
                    }
                    if (shownNotes.isNotEmpty()) {
                        item {
                            SectionLabel(title = "Ghi chú từ Lịch (${shownNotes.size})", color = Color(0xFF93C5FD))
                        }
                        items(shownNotes, key = { "pop_note_${it.id}" }) { note ->
                            CalendarNoteRowCard(
                                note = note,
                                currencyStyle = currencyStyle,
                                onConvertIncome = { onConvertNoteIncome(note) },
                                onConvertExpense = { onConvertNoteExpense(note) },
                                onDelete = { onDeleteNote(note.id) }
                            )
                        }
                    }
                    item {
                        DayTotalsSection(mode = displayMode, summary = summary, currencyStyle = currencyStyle)
                    }
                }
            }
        }
    }
}

@Composable
private fun DuplicateTransactionDialog(
    transaction: TransactionRecord,
    currencyStyle: CurrencyStyle,
    onDismiss: () -> Unit,
    onConfirm: (List<Long>) -> Unit
) {
    val colors = LocalMyMoneyColors.current
    var isWeekly by remember { mutableStateOf(false) }
    var targetDay by remember { mutableStateOf(transaction.dateEpochDay + 1L) }
    var weeksCount by remember { mutableStateOf(4) }
    var showDatePicker by remember { mutableStateOf(false) }

    val previewDays = remember(isWeekly, targetDay, weeksCount, transaction.dateEpochDay) {
        if (isWeekly) {
            (1..weeksCount).map { transaction.dateEpochDay + it * 7L }
        } else {
            listOf(targetDay)
        }
    }
    val timeText = DateUtils.formatTimeRange(transaction.startTimeMinutes, transaction.endTimeMinutes)
    val amountRef = (transaction.expectedAmount ?: transaction.actualAmount).takeIf { it > 0L }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.secondaryBg,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Lặp lại việc này", color = colors.primaryText, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                val info = buildString {
                    append(transaction.title)
                    if (timeText.isNotBlank()) append(" • $timeText")
                    if (amountRef != null) append(" • ${MoneyFormatter.formatAmount(amountRef, currencyStyle)}")
                }
                Text(info, color = colors.secondaryText, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(false to "Ngày khác", true to "Hằng tuần").forEach { (weekly, label) ->
                        val sel = isWeekly == weekly
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (sel) colors.primaryAccent.copy(alpha = 0.2f) else colors.cardBg,
                            border = BorderStroke(if (sel) 1.2.dp else 0.7.dp, if (sel) colors.primaryAccent else colors.divider),
                            modifier = Modifier.weight(1f).clickable { isWeekly = weekly }
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 8.dp)) {
                                Text(
                                    label,
                                    color = if (sel) colors.primaryAccent else colors.secondaryText,
                                    fontSize = 13.sp,
                                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                if (!isWeekly) {
                    val today = DateUtils.todayEpochDay()
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            "Ngày mai" to (today + 1L),
                            "Sau 1 tuần" to (transaction.dateEpochDay + 7L),
                            "Chọn ngày" to null
                        ).forEach { (label, dayOpt) ->
                            val sel = dayOpt != null && targetDay == dayOpt
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (sel) colors.primaryAccent else colors.cardBg,
                                border = BorderStroke(0.7.dp, if (sel) colors.primaryAccent else colors.divider),
                                modifier = Modifier.weight(1f).clickable {
                                    if (dayOpt != null) targetDay = dayOpt else showDatePicker = true
                                }
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)) {
                                    Text(label, color = if (sel) Color.White else colors.primaryText, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                }
                            }
                        }
                    }
                    Text(
                        "Ngày sao chép: ${DateUtils.formatDayOfWeekFullVi(targetDay)}, ${DateUtils.formatDate(targetDay)}",
                        color = colors.primaryAccent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                } else {
                    Text("Số tuần lặp lại", color = colors.secondaryText, fontSize = 12.sp)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(2, 4, 6, 8, 12).forEach { cnt ->
                            val sel = weeksCount == cnt
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (sel) colors.primaryAccent else colors.cardBg,
                                border = BorderStroke(0.7.dp, if (sel) colors.primaryAccent else colors.divider),
                                modifier = Modifier.weight(1f).clickable { weeksCount = cnt }
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 8.dp)) {
                                    Text("$cnt", color = if (sel) Color.White else colors.primaryText, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                    val datesPreview = previewDays.joinToString(", ") { DateUtils.formatShortDate(it) }
                    Text(
                        "Sẽ tạo vào: $datesPreview",
                        color = colors.primaryAccent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                if (transaction.type == TransactionType.INCOME) {
                    Text(
                        "Các bản sao khoản thu sẽ ở trạng thái Chưa nhận (màu xám) để không cộng trùng tiền.",
                        color = colors.secondaryText,
                        fontSize = 11.sp
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Hủy") }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(previewDays) },
                colors = ButtonDefaults.buttonColors(containerColor = colors.primaryAccent)
            ) {
                Text(
                    if (previewDays.size == 1) "Tạo bản sao" else "Tạo ${previewDays.size} việc",
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    )

    if (showDatePicker) {
        SimpleDatePickerDialog(
            initialEpochDay = targetDay,
            onDismiss = { showDatePicker = false },
            onConfirm = { picked ->
                targetDay = picked
                showDatePicker = false
            }
        )
    }
}
