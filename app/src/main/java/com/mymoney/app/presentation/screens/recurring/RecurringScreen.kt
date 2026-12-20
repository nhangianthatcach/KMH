package com.mymoney.app.presentation.screens.recurring

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mymoney.app.core.theme.LocalMyMoneyColors
import com.mymoney.app.core.util.CurrencyStyle
import com.mymoney.app.core.util.DateUtils
import com.mymoney.app.core.util.MoneyFormatter
import com.mymoney.app.domain.model.*
import com.mymoney.app.presentation.components.AmountInputField
import com.mymoney.app.presentation.components.EmptyStateBox
import com.mymoney.app.presentation.components.MyMoneyCard
import com.mymoney.app.presentation.components.SimpleDatePickerDialog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecurringScreen(
    viewModel: RecurringViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val colors = LocalMyMoneyColors.current
    val style = state.preferences.currencyStyle
    val snackbarHostState = remember { SnackbarHostState() }

    var showSheet by remember { mutableStateOf(false) }
    var editingRule by remember { mutableStateOf<RecurringTransaction?>(null) }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    Scaffold(
        containerColor = colors.primaryBg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Giao dịch định kỳ", color = colors.primaryText, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Quay lại", tint = colors.primaryText)
                    }
                },
                actions = {
                    IconButton(onClick = viewModel::checkDueNow) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Kiểm tra đến hạn", tint = colors.secondaryText)
                    }
                    IconButton(onClick = {
                        editingRule = null
                        showSheet = true
                    }) {
                        Icon(Icons.Rounded.Add, contentDescription = "Thêm định kỳ", tint = colors.primaryAccent)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.primaryBg)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 28.dp)
        ) {
            item {
                MyMoneyCard(containerColor = colors.elevatedCardBg) {
                    Text(
                        "An toàn tài chính: Khoản thu & khoản chi định kỳ chỉ nhắc nhở và chờ bạn xác nhận, không tự động cộng/trừ tiền ngoài ý muốn.",
                        color = colors.secondaryText,
                        fontSize = 12.sp
                    )
                }
            }

            if (state.pendingItems.isNotEmpty()) {
                item {
                    Text(
                        "Chờ xác nhận (${state.pendingItems.size})",
                        color = colors.warningAmber,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }
                items(state.pendingItems, key = { "p_${it.id}" }) { item ->
                    MyMoneyCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.title, color = colors.primaryText, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text(
                                    "Đến hạn ${DateUtils.formatDate(item.dueEpochDay)} • ${if (item.type == TransactionType.INCOME) "Khoản thu" else "Khoản chi"}",
                                    color = colors.secondaryText,
                                    fontSize = 12.sp
                                )
                            }
                            Text(
                                MoneyFormatter.formatSigned(item.amount, isIncome = item.type == TransactionType.INCOME, style = style),
                                color = if (item.type == TransactionType.INCOME) colors.incomeGreen else colors.expenseRed,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { viewModel.confirmPending(item.id) },
                                colors = ButtonDefaults.buttonColors(containerColor = colors.primaryAccent),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    if (item.type == TransactionType.INCOME) "Xác nhận đã nhận" else "Xác nhận đã chi",
                                    color = Color.White,
                                    fontSize = 12.sp
                                )
                            }
                            OutlinedButton(
                                onClick = { viewModel.skipPending(item.id) },
                                modifier = Modifier.weight(0.6f)
                            ) {
                                Text("Bỏ qua", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    "Quy tắc định kỳ (${state.rules.size})",
                    color = colors.primaryText,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp
                )
            }

            if (state.rules.isEmpty()) {
                item {
                    EmptyStateBox(
                        icon = Icons.Rounded.Repeat,
                        title = "Chưa có giao dịch định kỳ",
                        subtitle = "VD: Lương ngày 5, Thuê nhà ngày 1, Internet ngày 15..."
                    )
                }
            } else {
                items(state.rules, key = { "r_${it.id}" }) { rule ->
                    MyMoneyCard(onClick = {
                        editingRule = rule
                        showSheet = true
                    }) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rule.title, color = colors.primaryText, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                val freqText = if (rule.frequency == RecurrenceFrequency.CUSTOM_DAYS) {
                                    "Mỗi ${rule.intervalValue} ngày"
                                } else {
                                    rule.frequency.labelVi
                                }
                                Text(
                                    "$freqText • Kế tiếp: ${DateUtils.formatDate(rule.nextDueEpochDay)}",
                                    color = colors.secondaryText,
                                    fontSize = 12.sp
                                )
                                Text(
                                    MoneyFormatter.formatSigned(rule.amount, isIncome = rule.type == TransactionType.INCOME, style = style),
                                    color = if (rule.type == TransactionType.INCOME) colors.incomeGreen else colors.expenseRed,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp
                                )
                            }
                            Switch(
                                checked = rule.isActive,
                                onCheckedChange = { viewModel.toggleRuleActive(rule) }
                            )
                            IconButton(onClick = { viewModel.deleteRule(rule.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Xóa", tint = colors.secondaryText)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSheet) {
        RecurringFormSheet(
            existing = editingRule,
            categories = state.categories,
            wallets = state.wallets,
            currencyStyle = style,
            onDismiss = { showSheet = false },
            onSave = { rule ->
                viewModel.saveRule(rule)
                showSheet = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecurringFormSheet(
    existing: RecurringTransaction?,
    categories: List<Category>,
    wallets: List<Wallet>,
    currencyStyle: CurrencyStyle,
    onDismiss: () -> Unit,
    onSave: (RecurringTransaction) -> Unit
) {
    val colors = LocalMyMoneyColors.current
    var type by remember { mutableStateOf(existing?.type ?: TransactionType.EXPENSE) }
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var amountDigits by remember { mutableStateOf(existing?.amount?.toString() ?: "") }
    var frequency by remember { mutableStateOf(existing?.frequency ?: RecurrenceFrequency.MONTHLY) }
    var intervalDigits by remember { mutableStateOf((existing?.intervalValue ?: 1).toString()) }
    var nextDue by remember { mutableStateOf(existing?.nextDueEpochDay ?: DateUtils.todayEpochDay()) }
    var selectedCatId by remember { mutableStateOf(existing?.categoryId) }
    var selectedWalletId by remember { mutableStateOf(existing?.walletId ?: wallets.firstOrNull()?.id) }
    var note by remember { mutableStateOf(existing?.note ?: "") }
    var showDatePicker by remember { mutableStateOf(false) }

    val matchingCategories = remember(categories, type) {
        categories.filter { it.type == type }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = colors.secondaryBg) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                if (existing == null) "Thêm giao dịch định kỳ" else "Sửa giao dịch định kỳ",
                color = colors.primaryText,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = type == TransactionType.EXPENSE,
                    onClick = { type = TransactionType.EXPENSE; selectedCatId = null },
                    label = { Text("Khoản chi") }
                )
                FilterChip(
                    selected = type == TransactionType.INCOME,
                    onClick = { type = TransactionType.INCOME; selectedCatId = null },
                    label = { Text("Khoản thu") }
                )
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Tên giao dịch *") },
                placeholder = { Text("VD: Tiền thuê nhà, Lương, Internet...") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            AmountInputField(
                label = "Số tiền *",
                rawDigits = amountDigits,
                onRawDigitsChange = { amountDigits = it },
                currencyStyle = currencyStyle
            )

            Text("Chu kỳ", color = colors.secondaryText, fontSize = 12.sp)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RecurrenceFrequency.entries.forEach { freq ->
                    FilterChip(
                        selected = frequency == freq,
                        onClick = { frequency = freq },
                        label = { Text(freq.labelVi, fontSize = 12.sp) }
                    )
                }
            }

            if (frequency == RecurrenceFrequency.CUSTOM_DAYS) {
                OutlinedTextField(
                    value = intervalDigits,
                    onValueChange = { intervalDigits = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Lặp lại mỗi (số ngày)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Ngày đến hạn tiếp theo", color = colors.secondaryText, fontSize = 13.sp)
                TextButton(onClick = { showDatePicker = true }) {
                    Text(DateUtils.formatDate(nextDue), color = colors.primaryAccent)
                }
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                matchingCategories.forEach { cat ->
                    FilterChip(
                        selected = selectedCatId == cat.id,
                        onClick = { selectedCatId = cat.id },
                        label = { Text(cat.name, fontSize = 12.sp) }
                    )
                }
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                wallets.forEach { w ->
                    FilterChip(
                        selected = selectedWalletId == w.id,
                        onClick = { selectedWalletId = w.id },
                        label = { Text(w.name, fontSize = 12.sp) }
                    )
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Ghi chú") },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    val amt = amountDigits.toLongOrNull() ?: 0L
                    val anchor = DateUtils.toLocalDate(nextDue).dayOfMonth
                    val interval = (intervalDigits.toIntOrNull() ?: 1).coerceAtLeast(1)
                    onSave(
                        RecurringTransaction(
                            id = existing?.id ?: 0L,
                            type = type,
                            title = title.trim(),
                            amount = amt,
                            expectedAmount = if (type == TransactionType.INCOME) amt else null,
                            categoryId = selectedCatId ?: matchingCategories.firstOrNull()?.id,
                            walletId = selectedWalletId,
                            frequency = frequency,
                            intervalValue = interval,
                            anchorDayOfMonth = anchor,
                            nextDueEpochDay = nextDue,
                            isActive = existing?.isActive ?: true,
                            note = note.trim()
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = colors.primaryAccent),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("Lưu quy tắc", color = Color.White, fontWeight = FontWeight.SemiBold)
            }
        }
    }

    if (showDatePicker) {
        SimpleDatePickerDialog(
            initialEpochDay = nextDue,
            onDismiss = { showDatePicker = false },
            onConfirm = {
                nextDue = it
                showDatePicker = false
            }
        )
    }
}
