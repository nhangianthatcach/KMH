package com.mymoney.app.presentation.screens.stats

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mymoney.app.core.theme.LocalMyMoneyColors
import com.mymoney.app.core.util.DateUtils
import com.mymoney.app.core.util.MoneyFormatter
import com.mymoney.app.domain.model.StatsPeriod
import com.mymoney.app.domain.model.TransactionType
import com.mymoney.app.presentation.components.*
import com.mymoney.app.presentation.screens.calendar.TransactionRowCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatisticsScreen(
    viewModel: StatisticsViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsState()
    val colors = LocalMyMoneyColors.current
    val style = state.preferences.currencyStyle

    var pickStartDialog by remember { mutableStateOf(false) }
    var pickEndDialog by remember { mutableStateOf(false) }
    var tempStart by remember { mutableStateOf(state.startEpochDay) }

    val categoryMap = remember(state.categories) { state.categories.associateBy { it.id } }
    val walletMap = remember(state.wallets) { state.wallets.associateBy { it.id } }

    Scaffold(
        containerColor = colors.primaryBg,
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
                Text(
                    text = "Thống kê tài chính",
                    color = colors.primaryText,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            // Period filter chips
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatsPeriod.entries.forEach { p ->
                        FilterChip(
                            selected = state.period == p,
                            onClick = {
                                if (p == StatsPeriod.CUSTOM) {
                                    tempStart = state.startEpochDay
                                    pickStartDialog = true
                                } else {
                                    viewModel.selectPeriod(p)
                                }
                            },
                            label = { Text(p.labelVi, fontSize = 12.sp) }
                        )
                    }
                }
            }

            // Date range navigator
            item {
                MyMoneyCard(
                    modifier = Modifier.onHorizontalSwipe(
                        onSwipeLeft = { viewModel.shiftAnchor(1) },
                        onSwipeRight = { viewModel.shiftAnchor(-1) }
                    )
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        if (state.period != StatsPeriod.CUSTOM) {
                            IconButton(onClick = { viewModel.shiftAnchor(-1) }) {
                                Icon(Icons.Rounded.ChevronLeft, contentDescription = null, tint = colors.primaryText)
                            }
                        }
                        Text(
                            text = "${DateUtils.formatDate(state.startEpochDay)} — ${DateUtils.formatDate(state.endEpochDay)}",
                            color = colors.primaryText,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        if (state.period != StatsPeriod.CUSTOM) {
                            IconButton(onClick = { viewModel.shiftAnchor(1) }) {
                                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.primaryText)
                            }
                        } else {
                            TextButton(onClick = {
                                tempStart = state.startEpochDay
                                pickStartDialog = true
                            }) {
                                Text("Đổi ngày", color = colors.primaryAccent)
                            }
                        }
                    }
                }
            }

            // 6 Required Financial KPI Cards
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        KpiMetricCard(
                            title = "Tổng thu thực nhận",
                            value = MoneyFormatter.formatAmount(state.overview.actualIncome, style),
                            valueColor = colors.incomeGreen,
                            modifier = Modifier.weight(1f)
                        )
                        KpiMetricCard(
                            title = "Tổng chi",
                            value = MoneyFormatter.formatAmount(state.overview.totalExpense, style),
                            valueColor = colors.expenseRed,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        KpiMetricCard(
                            title = "Chênh lệch thu chi",
                            value = MoneyFormatter.formatSigned(state.overview.netDifference, style = style),
                            valueColor = if (state.overview.netDifference >= 0L) colors.incomeGreen else colors.expenseRed,
                            modifier = Modifier.weight(1f)
                        )
                        KpiMetricCard(
                            title = "Khoản thu chưa nhận",
                            value = MoneyFormatter.formatAmount(state.overview.unpaidIncome, style),
                            valueColor = colors.warningAmber,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        KpiMetricCard(
                            title = "Tổng số dư hiện tại",
                            value = MoneyFormatter.formatAmount(state.overview.totalCurrentBalance, style),
                            valueColor = colors.primaryAccent,
                            modifier = Modifier.weight(1f)
                        )
                        KpiMetricCard(
                            title = "Tỷ lệ tiết kiệm",
                            value = "${state.overview.savingsRatePercent}%",
                            valueColor = if (state.overview.savingsRatePercent >= 0) colors.incomeGreen else colors.expenseRed,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Chart 1: Chi tiêu / Thu nhập theo danh mục (clickable for drill-down)
            item {
                var showIncomeBreakdown by remember(state.expenseCategoryStats, state.incomeCategoryStats) {
                    mutableStateOf(state.expenseCategoryStats.isEmpty() && state.incomeCategoryStats.isNotEmpty())
                }
                MyMoneyCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                if (showIncomeBreakdown) "Thu nhập theo danh mục" else "Chi tiêu theo danh mục",
                                color = colors.primaryText,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Nhấn vào danh mục để xem danh sách giao dịch",
                                color = colors.secondaryText,
                                fontSize = 11.sp
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = !showIncomeBreakdown,
                                onClick = { showIncomeBreakdown = false },
                                label = { Text("Chi", fontSize = 11.sp) }
                            )
                            FilterChip(
                                selected = showIncomeBreakdown,
                                onClick = { showIncomeBreakdown = true },
                                label = { Text("Thu", fontSize = 11.sp) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    CategoryDonutChart(
                        stats = if (showIncomeBreakdown) state.incomeCategoryStats else state.expenseCategoryStats,
                        currencyStyle = style,
                        onCategoryClick = { stat -> viewModel.openCategoryDrillDown(stat.categoryName) },
                        centerLabel = if (showIncomeBreakdown) "Tổng thu" else "Tổng chi",
                        emptyMessage = if (showIncomeBreakdown) {
                            "Chưa có dữ liệu thu nhập theo danh mục"
                        } else {
                            "Chưa có dữ liệu chi tiêu theo danh mục"
                        }
                    )
                }
            }

            // Chart 2: Thu và chi theo tháng
            item {
                MyMoneyCard {
                    Text(
                        "Thu và chi 6 tháng gần nhất",
                        color = colors.primaryText,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    MonthlyIncomeExpenseBarChart(points = state.monthlyBars)
                }
            }

            // Chart 3: Biến động số dư
            item {
                MyMoneyCard {
                    Text(
                        "Biến động số dư",
                        color = colors.primaryText,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    BalanceTrendLineChart(points = state.balanceTrend)
                }
            }

            // Chart 4: So sánh chênh lệch giữa các tháng
            item {
                MyMoneyCard {
                    Text(
                        "So sánh chênh lệch giữa các tháng",
                        color = colors.primaryText,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    MonthlyNetComparisonChart(points = state.monthlyBars)
                }
            }

            // Chart 5: Xu hướng tài chính
            item {
                MyMoneyCard {
                    Text(
                        "Xu hướng tài chính",
                        color = colors.primaryText,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    FinancialTrendDualLineChart(points = state.monthlyBars)
                }
            }
        }
    }

    // Category drill-down bottom sheet
    val drill = state.drillDownCategoryStat
    if (drill != null) {
        ModalBottomSheet(
            onDismissRequest = { viewModel.openCategoryDrillDown(null) },
            containerColor = colors.secondaryBg
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp)
            ) {
                Text(
                    text = "${drill.categoryName} • ${MoneyFormatter.formatAmount(drill.totalAmount, style)} (${drill.percentage}%)",
                    color = colors.primaryText,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyColumn(
                    modifier = Modifier.heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(drill.transactions, key = { it.id }) { tx ->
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

    if (pickStartDialog) {
        SimpleDatePickerDialog(
            initialEpochDay = tempStart,
            onDismiss = { pickStartDialog = false },
            onConfirm = { picked ->
                tempStart = picked
                pickStartDialog = false
                pickEndDialog = true
            }
        )
    }
    if (pickEndDialog) {
        SimpleDatePickerDialog(
            initialEpochDay = state.endEpochDay,
            onDismiss = { pickEndDialog = false },
            onConfirm = { pickedEnd ->
                pickEndDialog = false
                viewModel.setCustomRange(tempStart, pickedEnd)
            }
        )
    }
}

@Composable
private fun KpiMetricCard(
    title: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    val colors = LocalMyMoneyColors.current
    MyMoneyCard(modifier = modifier) {
        Text(title, color = colors.secondaryText, fontSize = 11.sp)
        Spacer(modifier = Modifier.height(4.dp))
        Text(value, color = valueColor, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}
