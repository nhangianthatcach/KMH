package com.mymoney.app.presentation.screens.trash

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mymoney.app.core.theme.LocalMyMoneyColors
import com.mymoney.app.core.util.DateUtils
import com.mymoney.app.core.util.MoneyFormatter
import com.mymoney.app.domain.model.TransactionRecord
import com.mymoney.app.domain.model.TransactionType
import com.mymoney.app.domain.model.UserPreferences
import com.mymoney.app.domain.repository.PreferencesRepository
import com.mymoney.app.domain.repository.TransactionRepository
import com.mymoney.app.presentation.components.EmptyStateBox
import com.mymoney.app.presentation.components.MyMoneyCard
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class TrashUiState(
    val deletedItems: List<TransactionRecord> = emptyList(),
    val preferences: UserPreferences = UserPreferences(),
    val message: String? = null
)

class TrashViewModel(
    private val transactionRepository: TransactionRepository,
    preferencesRepository: PreferencesRepository
) : ViewModel() {
    private val msgFlow = MutableStateFlow<String?>(null)

    val uiState: StateFlow<TrashUiState> = combine(
        transactionRepository.observeDeletedTransactions(),
        preferencesRepository.observePreferences(),
        msgFlow
    ) { items, prefs, msg ->
        TrashUiState(items, prefs, msg)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TrashUiState())

    fun restore(id: Long) {
        viewModelScope.launch {
            transactionRepository.restoreTransaction(id)
            msgFlow.value = "Đã khôi phục giao dịch"
        }
    }

    fun permanentDelete(id: Long) {
        viewModelScope.launch {
            transactionRepository.permanentDeleteTransaction(id)
            msgFlow.value = "Đã xóa vĩnh viễn"
        }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            transactionRepository.emptyTrash()
            msgFlow.value = "Đã dọn sạch thùng rác"
        }
    }

    fun clearMessage() { msgFlow.value = null }

    class Factory(
        private val transactionRepository: TransactionRepository,
        private val preferencesRepository: PreferencesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            TrashViewModel(transactionRepository, preferencesRepository) as T
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrashScreen(
    viewModel: TrashViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val colors = LocalMyMoneyColors.current
    val style = state.preferences.currencyStyle
    val snackbarHostState = remember { SnackbarHostState() }
    var confirmEmpty by remember { mutableStateOf(false) }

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
                title = { Text("Thùng rác (${state.deletedItems.size})", color = colors.primaryText, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Quay lại", tint = colors.primaryText)
                    }
                },
                actions = {
                    if (state.deletedItems.isNotEmpty()) {
                        IconButton(onClick = { confirmEmpty = true }) {
                            Icon(Icons.Rounded.DeleteSweep, contentDescription = "Xóa tất cả", tint = colors.expenseRed)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.primaryBg)
            )
        }
    ) { innerPadding ->
        if (state.deletedItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                EmptyStateBox(
                    icon = Icons.Rounded.DeleteSweep,
                    title = "Thùng rác trống",
                    subtitle = "Các giao dịch bạn xóa sẽ tạm nằm ở đây để có thể khôi phục"
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 28.dp)
            ) {
                items(state.deletedItems, key = { it.id }) { tx ->
                    val isInc = tx.type == TransactionType.INCOME
                    MyMoneyCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(tx.title, color = colors.primaryText, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text(
                                    "Ngày GD: ${DateUtils.formatDate(tx.dateEpochDay)}",
                                    color = colors.secondaryText,
                                    fontSize = 12.sp
                                )
                                Text(
                                    MoneyFormatter.formatSigned(tx.actualAmount, isInc, style),
                                    color = if (isInc) colors.incomeGreen else colors.expenseRed,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp
                                )
                            }
                            IconButton(onClick = { viewModel.restore(tx.id) }) {
                                Icon(Icons.Rounded.Restore, contentDescription = "Khôi phục", tint = colors.incomeGreen)
                            }
                            IconButton(onClick = { viewModel.permanentDelete(tx.id) }) {
                                Icon(Icons.Rounded.DeleteForever, contentDescription = "Xóa vĩnh viễn", tint = colors.expenseRed)
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmEmpty) {
        AlertDialog(
            onDismissRequest = { confirmEmpty = false },
            title = { Text("Xóa toàn bộ thùng rác?") },
            text = { Text("Tất cả giao dịch trong thùng rác sẽ bị xóa vĩnh viễn và không thể khôi phục.") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmEmpty = false
                        viewModel.emptyTrash()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.expenseRed)
                ) {
                    Text("Xóa vĩnh viễn")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmEmpty = false }) { Text("Hủy") }
            }
        )
    }
}
