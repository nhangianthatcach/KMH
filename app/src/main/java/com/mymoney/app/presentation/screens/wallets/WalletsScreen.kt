package com.mymoney.app.presentation.screens.wallets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mymoney.app.core.theme.LocalMyMoneyColors
import com.mymoney.app.core.util.CurrencyStyle
import com.mymoney.app.core.util.DateUtils
import com.mymoney.app.core.util.MoneyFormatter
import com.mymoney.app.domain.model.*
import com.mymoney.app.presentation.components.*

@Composable
fun WalletsScreen(
    viewModel: WalletsViewModel,
    onOpenBudgets: () -> Unit,
    onOpenRecurring: () -> Unit,
    onOpenCategories: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsState()
    val colors = LocalMyMoneyColors.current
    val snackbarHostState = remember { SnackbarHostState() }

    var showWalletDialog by remember { mutableStateOf(false) }
    var editingWallet by remember { mutableStateOf<Wallet?>(null) }
    var showTransferSheet by remember { mutableStateOf(false) }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    val walletMap = remember(state.walletsWithBalances) {
        state.walletsWithBalances.associateBy { it.wallet.id }
    }

    Scaffold(
        containerColor = colors.primaryBg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding()),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Ví tiền & Tài khoản",
                        color = colors.primaryText,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilledTonalButton(
                            onClick = { showTransferSheet = true },
                            enabled = state.walletsWithBalances.size >= 2,
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Chuyển tiền", fontSize = 13.sp, maxLines = 1, softWrap = false)
                        }
                        Button(
                            onClick = {
                                editingWallet = null
                                showWalletDialog = true
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = colors.primaryAccent),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Thêm ví mới", color = Color.White, fontSize = 13.sp, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }

            item {
                MyMoneyCard(containerColor = colors.elevatedCardBg) {
                    Text("Tổng tài sản hiện tại", color = colors.secondaryText, fontSize = 13.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = MoneyFormatter.formatAmount(state.totalCurrentBalance, state.preferences.currencyStyle),
                        color = if (state.totalCurrentBalance >= 0L) colors.incomeGreen else colors.expenseRed,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Tổng số dư ban đầu: ${MoneyFormatter.formatAmount(state.totalInitialBalance, state.preferences.currencyStyle)}",
                        color = colors.secondaryText,
                        fontSize = 12.sp
                    )
                }
            }

            // Quick shortcuts to Budgets, Recurring, Categories
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickFeatureTile(
                        title = "Ngân sách",
                        icon = Icons.Rounded.PieChart,
                        tint = colors.primaryAccent,
                        onClick = onOpenBudgets,
                        modifier = Modifier.weight(1f)
                    )
                    QuickFeatureTile(
                        title = "Định kỳ",
                        icon = Icons.Rounded.Repeat,
                        tint = colors.incomeGreen,
                        onClick = onOpenRecurring,
                        modifier = Modifier.weight(1f)
                    )
                    QuickFeatureTile(
                        title = "Danh mục",
                        icon = Icons.Rounded.Category,
                        tint = colors.warningAmber,
                        onClick = onOpenCategories,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Text(
                    text = "Danh sách tài khoản (${state.walletsWithBalances.size})",
                    color = colors.primaryText,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            items(state.walletsWithBalances, key = { it.wallet.id }) { wb ->
                WalletDetailCard(
                    wb = wb,
                    currencyStyle = state.preferences.currencyStyle,
                    canDelete = state.walletsWithBalances.size > 1,
                    onEdit = {
                        editingWallet = wb.wallet
                        showWalletDialog = true
                    },
                    onDelete = { viewModel.deleteWallet(wb.wallet.id) }
                )
            }

            if (state.transfers.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Lịch sử chuyển tiền nội bộ (${state.transfers.size})",
                        color = colors.primaryText,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                items(state.transfers.take(20), key = { "tr_${it.id}" }) { tr ->
                    val fromName = walletMap[tr.fromWalletId]?.wallet?.name ?: "Ví nguồn"
                    val toName = walletMap[tr.toWalletId]?.wallet?.name ?: "Ví đích"
                    MyMoneyCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "$fromName → $toName",
                                    color = colors.primaryText,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = "${DateUtils.formatDate(tr.dateEpochDay)}${if (tr.note.isNotBlank()) " • ${tr.note}" else ""}",
                                    color = colors.secondaryText,
                                    fontSize = 12.sp
                                )
                            }
                            Text(
                                text = MoneyFormatter.formatAmount(tr.amount, state.preferences.currencyStyle),
                                color = colors.primaryAccent,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            }
        }
    }

    if (showWalletDialog) {
        WalletFormSheet(
            existing = editingWallet,
            currencyStyle = state.preferences.currencyStyle,
            onDismiss = { showWalletDialog = false },
            onSave = { name, type, initial, startDay, note, colorHex ->
                viewModel.saveWallet(editingWallet?.id, name, type, initial, startDay, note, colorHex)
                showWalletDialog = false
            }
        )
    }

    if (showTransferSheet) {
        WalletTransferSheet(
            wallets = state.walletsWithBalances,
            currencyStyle = state.preferences.currencyStyle,
            onDismiss = { showTransferSheet = false },
            onConfirm = { fromId, toId, amt, day, note ->
                viewModel.transfer(fromId, toId, amt, day, note)
                showTransferSheet = false
            }
        )
    }
}

@Composable
private fun QuickFeatureTile(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalMyMoneyColors.current
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = colors.cardBg,
        border = BorderStroke(0.8.dp, colors.divider.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = title, tint = tint, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.height(6.dp))
            Text(title, color = colors.primaryText, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun WalletDetailCard(
    wb: WalletWithBalance,
    currencyStyle: CurrencyStyle,
    canDelete: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = LocalMyMoneyColors.current
    val accent = Color(wb.wallet.colorHex)
    MyMoneyCard(onClick = onEdit) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, tint = accent)
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(wb.wallet.name, color = colors.primaryText, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(
                    "${wb.wallet.type.labelVi} • Từ ${DateUtils.formatDate(wb.wallet.startDateEpochDay)}",
                    color = colors.secondaryText,
                    fontSize = 12.sp
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = MoneyFormatter.formatAmount(wb.currentBalance, currencyStyle),
                    color = if (wb.currentBalance >= 0L) colors.primaryText else colors.expenseRed,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                if (canDelete) {
                    IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Xóa ví",
                            tint = colors.secondaryText,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = colors.divider.copy(alpha = 0.5f))
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Ban đầu: ${MoneyFormatter.formatCompact(wb.wallet.initialBalance)}", color = colors.secondaryText, fontSize = 11.sp)
            Text("Thu: +${MoneyFormatter.formatCompact(wb.actualIncomeTotal)}", color = colors.incomeGreen, fontSize = 11.sp)
            Text("Chi: -${MoneyFormatter.formatCompact(wb.expenseTotal)}", color = colors.expenseRed, fontSize = 11.sp)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WalletFormSheet(
    existing: Wallet?,
    currencyStyle: CurrencyStyle,
    onDismiss: () -> Unit,
    onSave: (String, WalletType, Long, Long, String, Long) -> Unit
) {
    val colors = LocalMyMoneyColors.current
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var type by remember { mutableStateOf(existing?.type ?: WalletType.BANK) }
    var initialDigits by remember { mutableStateOf(existing?.initialBalance?.toString() ?: "0") }
    var startEpochDay by remember { mutableStateOf(existing?.startDateEpochDay ?: DateUtils.todayEpochDay()) }
    var note by remember { mutableStateOf(existing?.note ?: "") }
    var selectedColor by remember { mutableStateOf(existing?.colorHex ?: 0xFF2866D9L) }
    var showDatePicker by remember { mutableStateOf(false) }

    val walletColors = listOf(0xFF2866D9L, 0xFF4ADE80L, 0xFFF59E0BL, 0xFF0EA5E9L, 0xFFC084FCL, 0xFFFB7185L)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.secondaryBg,
        dragHandle = { BottomSheetDefaults.DragHandle(color = colors.divider) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (existing == null) "Thêm nguồn tiền mới" else "Chỉnh sửa nguồn tiền",
                color = colors.primaryText,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Tên tài khoản *") },
                placeholder = { Text("VD: MB Bank, Vietcombank, Ví MoMo...") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Text("Loại tài khoản", color = colors.secondaryText, fontSize = 12.sp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WalletType.entries.forEach { wt ->
                    FilterChip(
                        selected = type == wt,
                        onClick = { type = wt },
                        label = { Text(wt.labelVi, fontSize = 12.sp) }
                    )
                }
            }
            AmountInputField(
                label = "Số dư ban đầu",
                rawDigits = initialDigits,
                onRawDigitsChange = { initialDigits = it },
                showQuickChips = false,
                currencyStyle = currencyStyle
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Ngày bắt đầu quản lý", color = colors.secondaryText, fontSize = 13.sp)
                TextButton(onClick = { showDatePicker = true }) {
                    Text(DateUtils.formatDate(startEpochDay), color = colors.primaryAccent)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                walletColors.forEach { c ->
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color(c))
                            .clickable { selectedColor = c },
                        contentAlignment = Alignment.Center
                    ) {
                        if (selectedColor == c) {
                            Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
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
                    onSave(name, type, initialDigits.toLongOrNull() ?: 0L, startEpochDay, note, selectedColor)
                },
                colors = ButtonDefaults.buttonColors(containerColor = colors.primaryAccent),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("Lưu nguồn tiền", color = Color.White, fontWeight = FontWeight.SemiBold)
            }
        }
    }
    if (showDatePicker) {
        SimpleDatePickerDialog(
            initialEpochDay = startEpochDay,
            onDismiss = { showDatePicker = false },
            onConfirm = {
                startEpochDay = it
                showDatePicker = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WalletTransferSheet(
    wallets: List<WalletWithBalance>,
    currencyStyle: CurrencyStyle,
    onDismiss: () -> Unit,
    onConfirm: (Long, Long, Long?, Long, String) -> Unit
) {
    val colors = LocalMyMoneyColors.current
    var fromId by remember { mutableStateOf(wallets.firstOrNull()?.wallet?.id ?: 0L) }
    var toId by remember { mutableStateOf(wallets.getOrNull(1)?.wallet?.id ?: wallets.firstOrNull()?.wallet?.id ?: 0L) }
    var amountDigits by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.secondaryBg,
        dragHandle = { BottomSheetDefaults.DragHandle(color = colors.divider) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "Chuyển tiền giữa các tài khoản",
                color = colors.primaryText,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Text("Không tính giao dịch chuyển nội bộ vào thu hoặc chi", color = colors.secondaryText, fontSize = 12.sp)

            Text("Tài khoản nguồn", color = colors.secondaryText, fontSize = 12.sp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                wallets.forEach { wb ->
                    FilterChip(
                        selected = fromId == wb.wallet.id,
                        onClick = { fromId = wb.wallet.id; errorText = null },
                        label = { Text("${wb.wallet.name} (${MoneyFormatter.formatCompact(wb.currentBalance)})", fontSize = 12.sp) }
                    )
                }
            }

            Text("Tài khoản đích", color = colors.secondaryText, fontSize = 12.sp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                wallets.forEach { wb ->
                    FilterChip(
                        selected = toId == wb.wallet.id,
                        onClick = { toId = wb.wallet.id; errorText = null },
                        label = { Text("${wb.wallet.name} (${MoneyFormatter.formatCompact(wb.currentBalance)})", fontSize = 12.sp) }
                    )
                }
            }

            AmountInputField(
                label = "Số tiền chuyển *",
                rawDigits = amountDigits,
                onRawDigitsChange = { amountDigits = it; errorText = null },
                currencyStyle = currencyStyle
            )

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Ghi chú") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            if (errorText != null) {
                Text(errorText!!, color = colors.expenseRed, fontSize = 13.sp)
            }

            Button(
                onClick = {
                    val amt = amountDigits.toLongOrNull()
                    if (fromId == toId) {
                        errorText = "Tài khoản nguồn và đích không được trùng nhau"
                    } else if (amt == null || amt <= 0L) {
                        errorText = "Số tiền chuyển phải lớn hơn 0"
                    } else {
                        onConfirm(fromId, toId, amt, DateUtils.todayEpochDay(), note)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = colors.primaryAccent),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("Xác nhận chuyển tiền", color = Color.White, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
