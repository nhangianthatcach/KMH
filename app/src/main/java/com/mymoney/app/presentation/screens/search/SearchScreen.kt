package com.mymoney.app.presentation.screens.search

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mymoney.app.core.theme.LocalMyMoneyColors
import com.mymoney.app.core.util.DateUtils
import com.mymoney.app.core.util.MoneyFormatter
import com.mymoney.app.domain.model.IncomeStatus
import com.mymoney.app.domain.model.TransactionType
import com.mymoney.app.presentation.components.EmptyStateBox
import com.mymoney.app.presentation.components.MyMoneyCard
import com.mymoney.app.presentation.components.SimpleDatePickerDialog
import com.mymoney.app.presentation.screens.calendar.TransactionRowCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val colors = LocalMyMoneyColors.current
    val style = state.preferences.currencyStyle

    var minAmountText by remember { mutableStateOf("") }
    var maxAmountText by remember { mutableStateOf("") }
    var pickStart by remember { mutableStateOf(false) }
    var pickEnd by remember { mutableStateOf(false) }

    val categoryMap = remember(state.categories) { state.categories.associateBy { it.id } }
    val walletMap = remember(state.wallets) { state.wallets.associateBy { it.id } }

    Scaffold(
        containerColor = colors.primaryBg,
        topBar = {
            TopAppBar(
                title = { Text("Tìm kiếm & Lọc giao dịch", color = colors.primaryText, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Quay lại", tint = colors.primaryText)
                    }
                },
                actions = {
                    TextButton(onClick = {
                        minAmountText = ""
                        maxAmountText = ""
                        viewModel.resetFilter()
                    }) {
                        Text("Đặt lại", color = colors.primaryAccent)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.primaryBg)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(bottom = 28.dp)
        ) {
            item {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = state.filter.query,
                        onValueChange = { q -> viewModel.updateFilter { it.copy(query = q) } },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (state.filter.query.isNotEmpty()) {
                                IconButton(onClick = { viewModel.updateFilter { it.copy(query = "") } }) {
                                    Icon(Icons.Rounded.Clear, contentDescription = null)
                                }
                            }
                        },
                        placeholder = { Text("Tìm nội dung, ghi chú hoặc số tiền...") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = minAmountText,
                            onValueChange = { txt ->
                                minAmountText = txt.filter { it.isDigit() }
                                viewModel.updateFilter { it.copy(minAmount = minAmountText.toLongOrNull()) }
                            },
                            label = { Text("Từ (VNĐ)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = maxAmountText,
                            onValueChange = { txt ->
                                maxAmountText = txt.filter { it.isDigit() }
                                viewModel.updateFilter { it.copy(maxAmount = maxAmountText.toLongOrNull()) }
                            },
                            label = { Text("Đến (VNĐ)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Date range buttons
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { pickStart = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                state.filter.startEpochDay?.let { "Từ: ${DateUtils.formatDate(it)}" } ?: "Từ ngày",
                                fontSize = 12.sp
                            )
                        }
                        OutlinedButton(
                            onClick = { pickEnd = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                state.filter.endEpochDay?.let { "Đến: ${DateUtils.formatDate(it)}" } ?: "Đến ngày",
                                fontSize = 12.sp
                            )
                        }
                    }

                    // Transaction type chips
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = state.filter.type == null,
                            onClick = { viewModel.updateFilter { it.copy(type = null, incomeStatus = null) } },
                            label = { Text("Tất cả loại", fontSize = 12.sp) }
                        )
                        FilterChip(
                            selected = state.filter.type == TransactionType.INCOME,
                            onClick = { viewModel.updateFilter { it.copy(type = TransactionType.INCOME) } },
                            label = { Text("Khoản thu", fontSize = 12.sp) }
                        )
                        FilterChip(
                            selected = state.filter.type == TransactionType.EXPENSE,
                            onClick = { viewModel.updateFilter { it.copy(type = TransactionType.EXPENSE, incomeStatus = null) } },
                            label = { Text("Khoản chi", fontSize = 12.sp) }
                        )
                    }

                    // Income status chips when filtering income or all
                    if (state.filter.type != TransactionType.EXPENSE) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                null to "Mọi trạng thái thu",
                                IncomeStatus.UNPAID to "Chưa nhận",
                                IncomeStatus.PARTIALLY_PAID to "Một phần",
                                IncomeStatus.PAID to "Đã đủ"
                            ).forEach { (st, label) ->
                                FilterChip(
                                    selected = state.filter.incomeStatus == st,
                                    onClick = {
                                        viewModel.updateFilter {
                                            it.copy(
                                                incomeStatus = st,
                                                type = if (st != null) TransactionType.INCOME else it.type
                                            )
                                        }
                                    },
                                    label = { Text(label, fontSize = 12.sp) }
                                )
                            }
                        }
                    }

                    // Category chips
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = state.filter.categoryId == null,
                            onClick = { viewModel.updateFilter { it.copy(categoryId = null) } },
                            label = { Text("Tất cả danh mục", fontSize = 12.sp) }
                        )
                        state.categories.forEach { cat ->
                            FilterChip(
                                selected = state.filter.categoryId == cat.id,
                                onClick = { viewModel.updateFilter { it.copy(categoryId = cat.id) } },
                                label = { Text(cat.name, fontSize = 12.sp) }
                            )
                        }
                    }

                    // Wallet chips
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = state.filter.walletId == null,
                            onClick = { viewModel.updateFilter { it.copy(walletId = null) } },
                            label = { Text("Tất cả ví", fontSize = 12.sp) }
                        )
                        state.wallets.forEach { w ->
                            FilterChip(
                                selected = state.filter.walletId == w.id,
                                onClick = { viewModel.updateFilter { it.copy(walletId = w.id) } },
                                label = { Text(w.name, fontSize = 12.sp) }
                            )
                        }
                    }

                    // Result summary card
                    MyMoneyCard(containerColor = colors.elevatedCardBg) {
                        Text(
                            text = "Tìm thấy ${state.results.size} giao dịch",
                            color = colors.primaryText,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Thu: ${MoneyFormatter.formatAmount(state.totalIncome, style)}", color = colors.incomeGreen, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text("Chi: ${MoneyFormatter.formatAmount(state.totalExpense, style)}", color = colors.expenseRed, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            if (state.results.isEmpty()) {
                item {
                    EmptyStateBox(
                        icon = Icons.Rounded.Search,
                        title = "Không có giao dịch phù hợp",
                        subtitle = "Thử thay đổi từ khóa hoặc bộ lọc phía trên"
                    )
                }
            } else {
                items(state.results, key = { it.id }) { tx ->
                    Column {
                        Text(
                            text = DateUtils.formatDate(tx.dateEpochDay),
                            color = colors.secondaryText,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(start = 18.dp, top = 6.dp)
                        )
                        TransactionRowCard(
                            tx = tx,
                            category = tx.categoryId?.let { categoryMap[it] },
                            walletName = tx.walletId?.let { walletMap[it]?.name },
                            currencyStyle = style,
                            onClick = {}
                        )
                    }
                }
            }
        }
    }

    if (pickStart) {
        SimpleDatePickerDialog(
            initialEpochDay = state.filter.startEpochDay ?: DateUtils.todayEpochDay(),
            onDismiss = { pickStart = false },
            onConfirm = { picked ->
                viewModel.updateFilter { it.copy(startEpochDay = picked) }
                pickStart = false
            }
        )
    }
    if (pickEnd) {
        SimpleDatePickerDialog(
            initialEpochDay = state.filter.endEpochDay ?: DateUtils.todayEpochDay(),
            onDismiss = { pickEnd = false },
            onConfirm = { picked ->
                viewModel.updateFilter { it.copy(endEpochDay = picked) }
                pickEnd = false
            }
        )
    }
}
