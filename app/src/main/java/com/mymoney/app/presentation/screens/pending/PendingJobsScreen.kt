package com.mymoney.app.presentation.screens.pending

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mymoney.app.core.theme.LocalMyMoneyColors
import com.mymoney.app.core.util.DateUtils
import com.mymoney.app.core.util.MoneyFormatter
import com.mymoney.app.domain.model.TransactionType
import com.mymoney.app.presentation.components.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PendingJobsScreen(
    viewModel: PendingJobsViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsState()
    val colors = LocalMyMoneyColors.current
    val style = state.preferences.currencyStyle
    val snackbarHostState = remember { SnackbarHostState() }

    var selectionMode by remember { mutableStateOf(false) }
    var selectedKeys by remember { mutableStateOf<Set<String>>(emptySet()) }

    val selectableJobs = remember(state.filteredJobs) {
        state.filteredJobs.filter { it.suggestedAmount != null && it.suggestedAmount!! > 0L }
    }
    LaunchedEffect(state.filteredJobs) {
        val validKeys = state.filteredJobs.map { it.stableKey }.toSet()
        selectedKeys = selectedKeys.intersect(validKeys)
        if (state.filteredJobs.isEmpty()) selectionMode = false
    }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    CompositionLocalProvider(LocalJobHistory provides state.allTransactions) {
    Scaffold(
        containerColor = colors.primaryBg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding()),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = if (selectionMode) 168.dp else 110.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Việc chờ điền tiền",
                            color = colors.primaryText,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (state.allJobs.isEmpty()) {
                                "Tuyệt vời! Mọi công việc đều đã điền đủ tiền"
                            } else {
                                "Còn ${state.allJobs.size} công việc cần bạn điền số tiền"
                            },
                            color = if (state.allJobs.isEmpty()) colors.incomeGreen else colors.warningAmber,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    if (state.allJobs.isNotEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(
                                onClick = {
                                    selectionMode = !selectionMode
                                    if (!selectionMode) selectedKeys = emptySet()
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    if (selectionMode) "Hủy" else "Chọn nhiều",
                                    color = if (selectionMode) colors.expenseRed else colors.incomeGreen,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            // Filter chips + actions
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PendingFilter.entries.forEach { f ->
                        FilterChip(
                            selected = state.filter == f,
                            onClick = { viewModel.setFilter(f) },
                            label = { Text(f.label, fontSize = 12.sp) }
                        )
                    }
                    if (selectionMode && selectableJobs.isNotEmpty()) {
                        val allSelected = selectableJobs.all { it.stableKey in selectedKeys }
                        FilterChip(
                            selected = allSelected,
                            onClick = {
                                selectedKeys = if (allSelected) emptySet()
                                else selectableJobs.map { it.stableKey }.toSet()
                            },
                            label = { Text(if (allSelected) "Bỏ chọn hết" else "Chọn hết (${selectableJobs.size})", fontSize = 12.sp) }
                        )
                    } else if (state.allJobs.isNotEmpty()) {
                        TextButton(onClick = viewModel::resetSkips, contentPadding = PaddingValues(horizontal = 6.dp)) {
                            Text("Hiện lại tất cả", color = colors.primaryAccent, fontSize = 12.sp)
                        }
                    }
                }
            }

            val active = state.activeJob
            if (active == null) {
                item {
                    EmptyStateBox(
                        icon = Icons.Rounded.CheckCircleOutline,
                        title = "Không còn công việc chờ điền tiền",
                        subtitle = "Khi có ghi chú Lịch mới hoặc khoản thu chưa nhận, chúng sẽ hiện tại đây để nhắc bạn"
                    )
                }
            } else {
                // Interactive Step-by-Step Prompt Card (ẩn gọn khi đang ở chế độ chọn nhiều)
                if (!selectionMode) {
                    item(key = "wizard_${active.stableKey}") {
                        ActivePendingPromptCard(
                            job = active,
                            indexInQueue = (state.filteredJobs.indexOfFirst { it.stableKey == active.stableKey } + 1)
                                .coerceAtLeast(1),
                            totalInQueue = state.filteredJobs.size,
                            state = state,
                            onSaveIncome = { tx, amt, sMin, eMin, wId ->
                                viewModel.fillUnpaidIncome(tx, amt, sMin, eMin, wId)
                            },
                            onSaveNote = { note, type, amt, sMin, eMin, catId, wId ->
                                viewModel.convertCalendarNote(note, type, amt, sMin, eMin, catId, wId)
                            },
                            onSkipTemp = { viewModel.skipTemporarily(active.stableKey) },
                            onDismissNote = { noteId -> viewModel.dismissCalendarNote(noteId) }
                        )
                    }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (selectionMode) {
                                "Chọn các việc có sẵn tiền để đánh dấu nhận đủ cùng lúc"
                            } else {
                                "Danh sách chờ (${state.filteredJobs.size}) — chạm để điền"
                            },
                            color = colors.secondaryText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (!selectionMode) {
                            Text(
                                text = "Vuốt phải: đã nhận đủ  •  Vuốt trái: để sau",
                                color = colors.secondaryText.copy(alpha = 0.72f),
                                fontSize = 11.sp
                            )
                        }
                    }
                }

                items(state.filteredJobs, key = { it.stableKey }) { job ->
                    val isCurrent = !selectionMode && job.stableKey == active.stableKey
                    val isSelected = job.stableKey in selectedKeys
                    val canQuickReceive = job.suggestedAmount != null && job.suggestedAmount!! > 0L
                    val timeText = DateUtils.formatTimeRange(job.startTimeMinutes, job.endTimeMinutes)

                    val cardContent: @Composable () -> Unit = {
                        MyMoneyCard(
                            onClick = {
                                if (selectionMode) {
                                    if (canQuickReceive) {
                                        selectedKeys = if (isSelected) selectedKeys - job.stableKey
                                        else selectedKeys + job.stableKey
                                    }
                                } else {
                                    viewModel.focusJob(job.stableKey)
                                }
                            },
                            containerColor = when {
                                isSelected -> colors.incomeGreen.copy(alpha = 0.14f)
                                isCurrent -> colors.elevatedCardBg
                                else -> colors.cardBg
                            }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (selectionMode) {
                                    Checkbox(
                                        checked = isSelected,
                                        enabled = canQuickReceive,
                                        onCheckedChange = { checked ->
                                            if (canQuickReceive) {
                                                selectedKeys = if (checked) selectedKeys + job.stableKey
                                                else selectedKeys - job.stableKey
                                            }
                                        },
                                        colors = CheckboxDefaults.colors(checkedColor = colors.incomeGreen)
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (job is PendingJobItem.UnpaidIncomeJob) {
                                            Icons.Rounded.Payments
                                        } else {
                                            Icons.Rounded.EventNote
                                        },
                                        contentDescription = null,
                                        tint = if (job is PendingJobItem.UnpaidIncomeJob) colors.incomeGreen else Color(0xFF60A5FA),
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = job.title,
                                        color = colors.primaryText,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 15.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val sub = buildString {
                                        append(DateUtils.formatDate(job.dateEpochDay))
                                        if (timeText.isNotBlank()) append(" • $timeText")
                                        if (job is PendingJobItem.UnpaidIncomeJob) append(" • Thu chưa nhận")
                                        else append(" • Ghi chú Lịch")
                                    }
                                    Text(sub, color = colors.secondaryText, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    if (canQuickReceive) {
                                        Text(
                                            text = MoneyFormatter.formatCompact(job.suggestedAmount!!),
                                            color = colors.warningAmber,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        )
                                        if (!selectionMode) {
                                            QuickReceiveButton(
                                                label = "Nhận đủ",
                                                onClick = { viewModel.quickReceiveJob(job) }
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = "Chưa có tiền",
                                            color = colors.expenseRed,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (selectionMode) {
                        cardContent()
                    } else {
                        val dismissState = rememberSwipeToDismissBoxState(
                            confirmValueChange = { value ->
                                when (value) {
                                    SwipeToDismissBoxValue.StartToEnd -> {
                                        viewModel.quickReceiveJob(job)
                                        false
                                    }
                                    SwipeToDismissBoxValue.EndToStart -> {
                                        viewModel.skipTemporarily(job.stableKey)
                                        false
                                    }
                                    SwipeToDismissBoxValue.Settled -> false
                                }
                            }
                        )
                        SwipeToDismissBox(
                            state = dismissState,
                            enableDismissFromStartToEnd = true,
                            enableDismissFromEndToStart = true,
                            backgroundContent = {
                                val dir = dismissState.dismissDirection
                                val isRight = dir == SwipeToDismissBoxValue.StartToEnd
                                val bg = when (dir) {
                                    SwipeToDismissBoxValue.StartToEnd -> colors.incomeGreen.copy(alpha = 0.24f)
                                    SwipeToDismissBoxValue.EndToStart -> colors.divider.copy(alpha = 0.6f)
                                    SwipeToDismissBoxValue.Settled -> Color.Transparent
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(bg)
                                        .padding(horizontal = 20.dp),
                                    horizontalArrangement = if (isRight) Arrangement.Start else Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (dir == SwipeToDismissBoxValue.StartToEnd) {
                                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = colors.incomeGreen, modifier = Modifier.size(20.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            if (canQuickReceive) "Nhận đủ (${MoneyFormatter.formatCompact(job.suggestedAmount!!)})" else "Cần nhập tiền",
                                            color = colors.incomeGreen,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        )
                                    } else if (dir == SwipeToDismissBoxValue.EndToStart) {
                                        Text("Để sau", color = colors.primaryText, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Icon(Icons.Rounded.Schedule, contentDescription = null, tint = colors.primaryText, modifier = Modifier.size(20.dp))
                                    }
                                }
                            },
                            content = { cardContent() }
                        )
                    }
                }
            }
        }

        if (selectionMode) {
            val selectedJobs = state.filteredJobs.filter { it.stableKey in selectedKeys }
            val totalSelected = selectedJobs.sumOf { it.suggestedAmount ?: 0L }
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = colors.elevatedCardBg,
                border = BorderStroke(1.dp, colors.incomeGreen.copy(alpha = 0.6f)),
                shadowElevation = 8.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 92.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Đã chọn ${selectedJobs.size} việc",
                            color = colors.primaryText,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        Text(
                            text = "Tổng: ${MoneyFormatter.formatAmount(totalSelected, style)}",
                            color = colors.incomeGreen,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp
                        )
                    }
                    Button(
                        enabled = selectedJobs.isNotEmpty(),
                        onClick = {
                            viewModel.quickReceiveBatch(selectedJobs)
                            selectedKeys = emptySet()
                            selectionMode = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.incomeGreen),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.DoneAll, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Đã nhận đủ (${selectedJobs.size})", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
        }
        }
    }
    }
}

@Composable
private fun ActivePendingPromptCard(
    job: PendingJobItem,
    indexInQueue: Int,
    totalInQueue: Int,
    state: PendingJobsUiState,
    onSaveIncome: (com.mymoney.app.domain.model.TransactionRecord, Long, Int?, Int?, Long?) -> Unit,
    onSaveNote: (com.mymoney.app.domain.model.CalendarNote, TransactionType, Long, Int?, Int?, Long?, Long?) -> Unit,
    onSkipTemp: () -> Unit,
    onDismissNote: (Long) -> Unit
) {
    val colors = LocalMyMoneyColors.current
    val style = state.preferences.currencyStyle

    var txType by remember(job.stableKey) { mutableStateOf(TransactionType.INCOME) }
    var amountDigits by remember(job.stableKey) { mutableStateOf(job.suggestedAmount?.toString() ?: "") }
    var startMins by remember(job.stableKey) { mutableStateOf(job.startTimeMinutes) }
    var endMins by remember(job.stableKey) { mutableStateOf(job.endTimeMinutes) }
    var selectedWalletId by remember(job.stableKey, state.walletsWithBalances) {
        mutableStateOf(
            when (job) {
                is PendingJobItem.UnpaidIncomeJob -> job.transaction.walletId
                is PendingJobItem.CalendarNoteJob -> state.walletsWithBalances.firstOrNull()?.wallet?.id
            } ?: state.walletsWithBalances.firstOrNull()?.wallet?.id
        )
    }
    var selectedCatId by remember(job.stableKey, txType, state.categories) {
        mutableStateOf(state.categories.firstOrNull { it.type == txType }?.id)
    }
    var errorMsg by remember(job.stableKey) { mutableStateOf<String?>(null) }

    val timeText = DateUtils.formatTimeRange(startMins, endMins)

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = colors.elevatedCardBg,
        border = BorderStroke(1.2.dp, colors.primaryAccent.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.primaryAccent.copy(alpha = 0.2f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "Việc $indexInQueue / $totalInQueue",
                        color = colors.primaryAccent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "${DateUtils.formatDayOfWeekFullVi(job.dateEpochDay)}, ${DateUtils.formatDate(job.dateEpochDay)}",
                    color = colors.secondaryText,
                    fontSize = 12.sp
                )
            }

            Text(
                text = job.title,
                color = colors.primaryText,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )

            if (timeText.isNotBlank() || job is PendingJobItem.CalendarNoteJob && job.note.description.isNotBlank()) {
                val info = buildString {
                    if (timeText.isNotBlank()) append("🕒 $timeText")
                    if (job is PendingJobItem.CalendarNoteJob && job.note.description.isNotBlank()) {
                        if (isNotEmpty()) append(" • ")
                        append(job.note.description)
                    }
                }
                Text(info, color = colors.secondaryText, fontSize = 13.sp)
            }

            if (job is PendingJobItem.CalendarNoteJob) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = txType == TransactionType.INCOME,
                        onClick = {
                            txType = TransactionType.INCOME
                            selectedCatId = state.categories.firstOrNull { it.type == TransactionType.INCOME }?.id
                        },
                        label = { Text("Khoản thu", fontSize = 12.sp) }
                    )
                    FilterChip(
                        selected = txType == TransactionType.EXPENSE,
                        onClick = {
                            txType = TransactionType.EXPENSE
                            selectedCatId = state.categories.firstOrNull { it.type == TransactionType.EXPENSE }?.id
                        },
                        label = { Text("Khoản chi", fontSize = 12.sp) }
                    )
                }
            }

            TimeRangePickerRow(
                startTimeMinutes = startMins,
                endTimeMinutes = endMins,
                onStartChange = { startMins = it },
                onEndChange = { endMins = it }
            )

            AmountInputField(
                label = if (job is PendingJobItem.UnpaidIncomeJob) "Số tiền đã nhận cho việc này *" else "Số tiền của công việc *",
                rawDigits = amountDigits,
                onRawDigitsChange = {
                    amountDigits = it
                    errorMsg = null
                },
                accentColor = if (txType == TransactionType.INCOME) colors.incomeGreen else colors.expenseRed,
                currencyStyle = style,
                extraQuickChip = job.suggestedAmount?.let { sug ->
                    "= Gợi ý (${MoneyFormatter.formatCompact(sug)})" to {
                        amountDigits = sug.toString()
                        errorMsg = null
                    }
                }
            )

            WalletSourceSelector(
                label = "Nguồn tiền (Tiền mặt / Tài khoản)",
                wallets = state.walletsWithBalances,
                selectedWalletId = selectedWalletId,
                onSelectWallet = { selectedWalletId = it },
                allowUnassigned = false
            )

            if (errorMsg != null) {
                Text(errorMsg!!, color = colors.expenseRed, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }

            Button(
                onClick = {
                    val amt = amountDigits.toLongOrNull() ?: 0L
                    if (amt <= 0L) {
                        errorMsg = "Vui lòng nhập số tiền lớn hơn 0"
                        return@Button
                    }
                    when (job) {
                        is PendingJobItem.UnpaidIncomeJob -> {
                            onSaveIncome(job.transaction, amt, startMins, endMins, selectedWalletId)
                        }
                        is PendingJobItem.CalendarNoteJob -> {
                            onSaveNote(job.note, txType, amt, startMins, endMins, selectedCatId, selectedWalletId)
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = colors.primaryAccent),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("Lưu & Qua việc tiếp theo", color = Color.White, fontWeight = FontWeight.SemiBold)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onSkipTemp,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Để sau", fontSize = 12.sp, color = colors.secondaryText)
                }
                if (job is PendingJobItem.CalendarNoteJob) {
                    OutlinedButton(
                        onClick = { onDismissNote(job.note.id) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Không có tiền", fontSize = 12.sp, color = colors.expenseRed, maxLines = 1)
                    }
                }
            }
        }
    }
}
