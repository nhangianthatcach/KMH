package com.mymoney.app.presentation.screens.audit

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.History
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
import com.mymoney.app.domain.model.AuditLog
import com.mymoney.app.domain.repository.AuditLogRepository
import com.mymoney.app.presentation.components.EmptyStateBox
import com.mymoney.app.presentation.components.MyMoneyCard
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AuditLogViewModel(
    private val auditLogRepository: AuditLogRepository
) : ViewModel() {
    val logs: StateFlow<List<AuditLog>> = auditLogRepository.observeLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun clearLogs() {
        viewModelScope.launch { auditLogRepository.clearAll() }
    }

    class Factory(private val repo: AuditLogRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = AuditLogViewModel(repo) as T
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuditLogScreen(
    viewModel: AuditLogViewModel,
    onBack: () -> Unit
) {
    val logs by viewModel.logs.collectAsState()
    val colors = LocalMyMoneyColors.current

    Scaffold(
        containerColor = colors.primaryBg,
        topBar = {
            TopAppBar(
                title = { Text("Lịch sử thao tác", color = colors.primaryText, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Quay lại", tint = colors.primaryText)
                    }
                },
                actions = {
                    if (logs.isNotEmpty()) {
                        IconButton(onClick = viewModel::clearLogs) {
                            Icon(Icons.Rounded.DeleteSweep, contentDescription = "Xóa nhật ký", tint = colors.secondaryText)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.primaryBg)
            )
        }
    ) { innerPadding ->
        if (logs.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                EmptyStateBox(
                    icon = Icons.Rounded.History,
                    title = "Chưa có nhật ký thao tác",
                    subtitle = "Mọi thay đổi thêm/sửa/xóa/khôi phục và số dư sẽ được ghi lại tại đây"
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
                items(logs, key = { it.id }) { log ->
                    MyMoneyCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                log.actionType.labelVi,
                                color = colors.primaryAccent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                DateUtils.formatDateTime(log.createdAtMillis),
                                color = colors.secondaryText,
                                fontSize = 11.sp
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(log.entitySummary, color = colors.primaryText, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        if (log.details.isNotBlank()) {
                            Text(log.details, color = colors.secondaryText, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}
