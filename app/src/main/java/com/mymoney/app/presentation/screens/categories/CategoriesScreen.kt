package com.mymoney.app.presentation.screens.categories

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import com.mymoney.app.domain.model.Category
import com.mymoney.app.domain.model.CategoryGroup
import com.mymoney.app.domain.model.TransactionType
import com.mymoney.app.presentation.components.CategoryAvatar
import com.mymoney.app.presentation.components.CategoryIcons
import com.mymoney.app.presentation.components.MyMoneyCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesScreen(
    viewModel: CategoriesViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val colors = LocalMyMoneyColors.current
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedTab by remember { mutableStateOf(TransactionType.EXPENSE) }
    var showForm by remember { mutableStateOf(false) }
    var editingCat by remember { mutableStateOf<Category?>(null) }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    val filtered = remember(state.categories, selectedTab) {
        state.categories.filter { it.type == selectedTab }
    }

    Scaffold(
        containerColor = colors.primaryBg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Quản lý danh mục", color = colors.primaryText, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Quay lại", tint = colors.primaryText)
                    }
                },
                actions = {
                    IconButton(onClick = {
                        editingCat = null
                        showForm = true
                    }) {
                        Icon(Icons.Rounded.Add, contentDescription = "Thêm danh mục", tint = colors.primaryAccent)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.primaryBg)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.secondaryBg)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(TransactionType.EXPENSE to "Chi tiêu", TransactionType.INCOME to "Thu nhập").forEach { (type, label) ->
                    val selected = selectedTab == type
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (selected) colors.cardBg else Color.Transparent)
                            .clickable { selectedTab = type }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            label,
                            color = if (selected) colors.primaryText else colors.secondaryText,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            fontSize = 13.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 28.dp)
            ) {
                items(filtered, key = { it.id }) { cat ->
                    MyMoneyCard(onClick = {
                        editingCat = cat
                        showForm = true
                    }) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CategoryAvatar(cat.iconName, cat.colorHex)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(cat.name, color = colors.primaryText, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                Text(cat.group.labelVi, color = colors.secondaryText, fontSize = 12.sp)
                            }
                            if (filtered.size > 1) {
                                IconButton(onClick = { viewModel.requestDeleteCategory(cat) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Xóa", tint = colors.expenseRed)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showForm) {
        CategoryFormSheet(
            existing = editingCat,
            defaultType = selectedTab,
            onDismiss = { showForm = false },
            onSave = { name, type, group, iconName, colorHex ->
                viewModel.saveCategory(editingCat?.id, name, type, group, iconName, colorHex)
                showForm = false
            }
        )
    }

    val delCat = state.pendingDeleteCategory
    if (delCat != null) {
        val replacements = state.categories.filter { it.type == delCat.type && it.id != delCat.id }
        var pickedReplacementId by remember(delCat) { mutableStateOf(replacements.firstOrNull()?.id) }

        AlertDialog(
            onDismissRequest = viewModel::cancelDeleteDialog,
            title = { Text("Danh mục đang có ${state.pendingDeleteUsageCount} giao dịch") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Chọn danh mục thay thế để chuyển toàn bộ giao dịch từ \"${delCat.name}\" trước khi xóa:")
                    replacements.forEach { rep ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { pickedReplacementId = rep.id }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = pickedReplacementId == rep.id,
                                onClick = { pickedReplacementId = rep.id }
                            )
                            Text(rep.name)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { pickedReplacementId?.let(viewModel::confirmDeleteWithReassign) },
                    enabled = pickedReplacementId != null
                ) {
                    Text("Chuyển & Xóa")
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::cancelDeleteDialog) { Text("Hủy") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoryFormSheet(
    existing: Category?,
    defaultType: TransactionType,
    onDismiss: () -> Unit,
    onSave: (String, TransactionType, CategoryGroup, String, Long) -> Unit
) {
    val colors = LocalMyMoneyColors.current
    var name by remember { mutableStateOf(existing?.name ?: "") }
    val type = existing?.type ?: defaultType
    var group by remember {
        mutableStateOf(
            existing?.group ?: if (type == TransactionType.INCOME) CategoryGroup.INCOME else CategoryGroup.ESSENTIAL
        )
    }
    var iconName by remember { mutableStateOf(existing?.iconName ?: "category") }
    var colorHex by remember { mutableStateOf(existing?.colorHex ?: 0xFF2866D9L) }

    val colorOptions = listOf(
        0xFFFB7185L, 0xFF38BDF8L, 0xFFC084FCL, 0xFFFBBF24L,
        0xFFF472B6L, 0xFF34D399L, 0xFF60A5FAL, 0xFF4ADE80L, 0xFF2866D9L
    )

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = colors.secondaryBg) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                if (existing == null) "Thêm danh mục" else "Sửa danh mục",
                color = colors.primaryText,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Tên danh mục *") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            if (type == TransactionType.EXPENSE) {
                Text("Nhóm chi tiêu", color = colors.secondaryText, fontSize = 12.sp)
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
                            selected = group == grp,
                            onClick = { group = grp },
                            label = { Text(grp.labelVi, fontSize = 12.sp) }
                        )
                    }
                }
            }
            Text("Biểu tượng", color = colors.secondaryText, fontSize = 12.sp)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CategoryIcons.allIcons.forEach { (key, vec) ->
                    val selected = iconName == key
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(if (selected) Color(colorHex).copy(alpha = 0.25f) else colors.cardBg)
                            .clickable { iconName = key },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(vec, contentDescription = null, tint = if (selected) Color(colorHex) else colors.secondaryText)
                    }
                }
            }
            Text("Màu sắc", color = colors.secondaryText, fontSize = 12.sp)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                colorOptions.forEach { c ->
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color(c))
                            .clickable { colorHex = c },
                        contentAlignment = Alignment.Center
                    ) {
                        if (colorHex == c) {
                            Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
            Button(
                onClick = { onSave(name, type, group, iconName, colorHex) },
                colors = ButtonDefaults.buttonColors(containerColor = colors.primaryAccent),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("Lưu danh mục", color = Color.White, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
