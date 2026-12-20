package com.mymoney.app.presentation.screens.budgets

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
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
import com.mymoney.app.presentation.components.AmountInputField
import com.mymoney.app.presentation.components.EmptyStateBox
import com.mymoney.app.presentation.components.MyMoneyCard
import com.mymoney.app.presentation.components.onHorizontalSwipe

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetsScreen(
    viewModel: BudgetsViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val colors = LocalMyMoneyColors.current
    val snackbarHostState = remember { SnackbarHostState() }

    var showSheet by remember { mutableStateOf(false) }
    var editingBudget by remember { mutableStateOf<Budget?>(null) }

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
                title = { Text("Quản lý ngân sách", color = colors.primaryText, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Quay lại", tint = colors.primaryText)
                    }
                },
                actions = {
                    IconButton(onClick = {
                        editingBudget = null
                        showSheet = true
                    }) {
                        Icon(Icons.Rounded.Add, contentDescription = "Thêm ngân sách", tint = colors.primaryAccent)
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
                MyMoneyCard(
                    modifier = Modifier.onHorizontalSwipe(
                        onSwipeLeft = viewModel::nextMonth,
                        onSwipeRight = viewModel::prevMonth
                    )
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = viewModel::prevMonth) {
                            Icon(Icons.Rounded.ChevronLeft, contentDescription = null, tint = colors.primaryText)
                        }
                        Text(
                            DateUtils.formatVietnameseMonthYear(state.currentMonth),
                            color = colors.primaryText,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(onClick = viewModel::nextMonth) {
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.primaryText)
                        }
                    }
                }
            }

            if (state.budgetStatuses.isEmpty()) {
                item {
                    EmptyStateBox(
                        icon = Icons.Rounded.PieChart,
                        title = "Chưa thiết lập ngân sách",
                        subtitle = "Nhấn + để đặt hạn mức toàn tháng, theo danh mục hoặc theo nhóm"
                    )
                }
            } else {
                items(state.budgetStatuses, key = { it.budget.id }) { status ->
                    BudgetStatusCard(
                        status = status,
                        currencyStyle = state.preferences.currencyStyle,
                        onEdit = {
                            editingBudget = status.budget
                            showSheet = true
                        },
                        onDelete = { viewModel.deleteBudget(status.budget.id) }
                    )
                }
            }
        }
    }

    if (showSheet) {
        BudgetFormSheet(
            existing = editingBudget,
            categories = state.categories.filter { it.type == TransactionType.EXPENSE },
            currencyStyle = state.preferences.currencyStyle,
            onDismiss = { showSheet = false },
            onSave = { name, catId, grp, limit ->
                viewModel.saveBudget(editingBudget?.id, name, catId, grp, limit)
                showSheet = false
            }
        )
    }
}

@Composable
private fun BudgetStatusCard(
    status: BudgetStatus,
    currencyStyle: CurrencyStyle,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = LocalMyMoneyColors.current
    val progressColor = when (status.alertLevel) {
        BudgetAlertLevel.NORMAL -> colors.primaryAccent
        BudgetAlertLevel.WARNING_80 -> colors.warningAmber
        BudgetAlertLevel.REACHED_100, BudgetAlertLevel.EXCEEDED -> colors.expenseRed
    }
    val alertLabel = when (status.alertLevel) {
        BudgetAlertLevel.NORMAL -> null
        BudgetAlertLevel.WARNING_80 -> "Cảnh báo ≥80%"
        BudgetAlertLevel.REACHED_100 -> "Chạm 100%"
        BudgetAlertLevel.EXCEEDED -> "Vượt ngân sách!"
    }

    MyMoneyCard(onClick = onEdit) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(status.budget.name, color = colors.primaryText, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                val scope = when {
                    status.category != null -> "Danh mục: ${status.category.name}"
                    status.budget.categoryGroup != null -> "Nhóm: ${status.budget.categoryGroup.labelVi}"
                    else -> "Ngân sách toàn tháng"
                }
                Text(scope, color = colors.secondaryText, fontSize = 12.sp)
            }
            if (alertLabel != null) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(progressColor.copy(alpha = 0.18f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(alertLabel, color = progressColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Xóa", tint = colors.secondaryText, modifier = Modifier.size(18.dp))
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        LinearProgressIndicator(
            progress = { (status.usagePercent / 100f).coerceIn(0f, 1f) },
            color = progressColor,
            trackColor = colors.divider,
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                "Đã chi: ${MoneyFormatter.formatAmount(status.spentAmount, currencyStyle)} (${status.usagePercent}%)",
                color = colors.primaryText,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = if (status.remainingAmount >= 0L) {
                    "Còn: ${MoneyFormatter.formatAmount(status.remainingAmount, currencyStyle)}"
                } else {
                    "Vượt: ${MoneyFormatter.formatAmount(-status.remainingAmount, currencyStyle)}"
                },
                color = if (status.remainingAmount >= 0L) colors.incomeGreen else colors.expenseRed,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        Text(
            "Hạn mức: ${MoneyFormatter.formatAmount(status.budget.limitAmount, currencyStyle)}",
            color = colors.secondaryText,
            fontSize = 11.sp
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BudgetFormSheet(
    existing: Budget?,
    categories: List<Category>,
    currencyStyle: CurrencyStyle,
    onDismiss: () -> Unit,
    onSave: (String, Long?, CategoryGroup?, Long?) -> Unit
) {
    val colors = LocalMyMoneyColors.current
    var scopeMode by remember {
        mutableStateOf(
            when {
                existing?.categoryId != null -> 1
                existing?.categoryGroup != null -> 2
                else -> 0
            }
        )
    }
    var selectedCategoryId by remember { mutableStateOf(existing?.categoryId ?: categories.firstOrNull()?.id) }
    var selectedGroup by remember { mutableStateOf(existing?.categoryGroup ?: CategoryGroup.ESSENTIAL) }
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var limitDigits by remember { mutableStateOf(existing?.limitAmount?.toString() ?: "") }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = colors.secondaryBg) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                if (existing == null) "Thiết lập ngân sách" else "Sửa ngân sách",
                color = colors.primaryText,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Text("Phạm vi áp dụng", color = colors.secondaryText, fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0 to "Toàn tháng", 1 to "Danh mục", 2 to "Nhóm chi").forEach { (idx, label) ->
                    FilterChip(
                        selected = scopeMode == idx,
                        onClick = { scopeMode = idx },
                        label = { Text(label, fontSize = 12.sp) }
                    )
                }
            }

            if (scopeMode == 1) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    categories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategoryId == cat.id,
                            onClick = {
                                selectedCategoryId = cat.id
                                if (name.isBlank()) name = cat.name
                            },
                            label = { Text(cat.name, fontSize = 12.sp) }
                        )
                    }
                }
            } else if (scopeMode == 2) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        CategoryGroup.ESSENTIAL,
                        CategoryGroup.PERSONAL,
                        CategoryGroup.GROWTH,
                        CategoryGroup.OTHER
                    ).forEach { grp ->
                        FilterChip(
                            selected = selectedGroup == grp,
                            onClick = {
                                selectedGroup = grp
                                if (name.isBlank()) name = "Nhóm ${grp.labelVi}"
                            },
                            label = { Text(grp.labelVi, fontSize = 12.sp) }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Tên ngân sách") },
                placeholder = { Text("VD: Ăn uống tháng này") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            AmountInputField(
                label = "Hạn mức chi tiêu *",
                rawDigits = limitDigits,
                onRawDigitsChange = { limitDigits = it },
                currencyStyle = currencyStyle
            )

            Button(
                onClick = {
                    val catId = if (scopeMode == 1) selectedCategoryId else null
                    val grp = if (scopeMode == 2) selectedGroup else null
                    val autoName = name.ifBlank {
                        when (scopeMode) {
                            1 -> categories.firstOrNull { it.id == catId }?.name ?: "Ngân sách danh mục"
                            2 -> "Nhóm ${grp?.labelVi ?: ""}"
                            else -> "Ngân sách toàn tháng"
                        }
                    }
                    onSave(autoName, catId, grp, limitDigits.toLongOrNull())
                },
                colors = ButtonDefaults.buttonColors(containerColor = colors.primaryAccent),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("Lưu ngân sách", color = Color.White, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
