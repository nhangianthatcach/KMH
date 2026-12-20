package com.mymoney.app.presentation.screens.backup

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mymoney.app.core.backup.BackupManager
import com.mymoney.app.core.backup.BackupValidationResult
import com.mymoney.app.core.backup.PdfReportGenerator
import com.mymoney.app.core.theme.LocalMyMoneyColors
import com.mymoney.app.core.util.DateUtils
import com.mymoney.app.presentation.components.MyMoneyCard
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.YearMonth

data class BackupUiState(
    val isBusy: Boolean = false,
    val pendingRestoreValidation: BackupValidationResult? = null,
    val message: String? = null
)

class BackupRestoreViewModel(
    private val backupManager: BackupManager,
    private val pdfReportGenerator: PdfReportGenerator
) : ViewModel() {

    private val _uiState = MutableStateFlow(BackupUiState())
    val uiState: StateFlow<BackupUiState> = _uiState.asStateFlow()

    fun exportJson(uri: Uri) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isBusy = true)
            val res = backupManager.exportJsonToUri(uri)
            _uiState.value = _uiState.value.copy(
                isBusy = false,
                message = if (res.isSuccess) "Đã xuất file sao lưu JSON đầy đủ" else "Lỗi xuất JSON: ${res.exceptionOrNull()?.message}"
            )
        }
    }

    fun exportCsv(uri: Uri) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isBusy = true)
            val res = backupManager.exportCsvToUri(uri)
            _uiState.value = _uiState.value.copy(
                isBusy = false,
                message = if (res.isSuccess) "Đã xuất file giao dịch CSV" else "Lỗi xuất CSV: ${res.exceptionOrNull()?.message}"
            )
        }
    }

    fun exportPdf(uri: Uri) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isBusy = true)
            val res = pdfReportGenerator.exportPdfReportToUri(uri, YearMonth.now())
            _uiState.value = _uiState.value.copy(
                isBusy = false,
                message = if (res.isSuccess) "Đã xuất báo cáo PDF tháng hiện tại" else "Lỗi xuất PDF: ${res.exceptionOrNull()?.message}"
            )
        }
    }

    fun exportReceiptsZip(uri: Uri) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isBusy = true)
            val res = backupManager.exportReceiptsZipToUri(uri)
            _uiState.value = _uiState.value.copy(
                isBusy = false,
                message = res.fold(
                    onSuccess = { count -> "Đã sao lưu $count ảnh hóa đơn & dữ liệu vào ZIP" },
                    onFailure = { e -> "Lỗi sao lưu ZIP: ${e.message}" }
                )
            )
        }
    }

    fun inspectBackupFile(uri: Uri) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isBusy = true)
            val validation = backupManager.readAndValidateBackupUri(uri)
            _uiState.value = if (validation.isValid) {
                _uiState.value.copy(isBusy = false, pendingRestoreValidation = validation)
            } else {
                _uiState.value.copy(isBusy = false, message = validation.errorMessage ?: "File sao lưu không hợp lệ")
            }
        }
    }

    fun confirmRestore(autoBackupCurrent: Boolean) {
        val envelope = _uiState.value.pendingRestoreValidation?.envelope ?: return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isBusy = true, pendingRestoreValidation = null)
            val res = backupManager.restoreFromValidatedBackup(envelope, autoSaveCurrentCopyFirst = autoBackupCurrent)
            _uiState.value = _uiState.value.copy(
                isBusy = false,
                message = res.fold(
                    onSuccess = { safetyFile ->
                        if (safetyFile != null) {
                            "Khôi phục thành công (đã lưu bản dự phòng trước ghi đè)"
                        } else {
                            "Khôi phục dữ liệu thành công"
                        }
                    },
                    onFailure = { e -> "Khôi phục thất bại (dữ liệu hiện tại được giữ nguyên): ${e.message}" }
                )
            )
        }
    }

    fun dismissRestoreDialog() {
        _uiState.value = _uiState.value.copy(pendingRestoreValidation = null)
    }

    fun clearMessage() {
        _uiState.value = _uiState.value.copy(message = null)
    }

    class Factory(
        private val backupManager: BackupManager,
        private val pdfReportGenerator: PdfReportGenerator
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            BackupRestoreViewModel(backupManager, pdfReportGenerator) as T
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupRestoreScreen(
    viewModel: BackupRestoreViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val colors = LocalMyMoneyColors.current
    val snackbarHostState = remember { SnackbarHostState() }
    var autoBackupCurrent by remember { mutableStateOf(true) }

    val dateTag = remember { DateUtils.formatDate(DateUtils.todayEpochDay()).replace("/", "-") }

    val jsonExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> uri?.let(viewModel::exportJson) }

    val csvExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri -> uri?.let(viewModel::exportCsv) }

    val pdfExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri -> uri?.let(viewModel::exportPdf) }

    val zipExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri -> uri?.let(viewModel::exportReceiptsZip) }

    val restoreOpenLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let(viewModel::inspectBackupFile) }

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
                title = { Text("Sao lưu & Khôi phục", color = colors.primaryText, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Quay lại", tint = colors.primaryText)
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
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (state.isBusy) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            Text("Xuất dữ liệu (Storage Access Framework)", color = colors.secondaryText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)

            BackupActionCard(
                icon = Icons.Rounded.DataObject,
                title = "Xuất dữ liệu JSON đầy đủ",
                subtitle = "Bao gồm ví, giao dịch, lịch sử trả thu, ngân sách, định kỳ & ảnh hóa đơn",
                accent = colors.primaryAccent,
                onClick = { jsonExportLauncher.launch("MyMoney_Backup_$dateTag.json") }
            )

            BackupActionCard(
                icon = Icons.Rounded.TableChart,
                title = "Xuất giao dịch CSV (Excel)",
                subtitle = "Bảng thu chi chuẩn UTF-8 mở trực tiếp bằng Excel / Google Sheets",
                accent = colors.incomeGreen,
                onClick = { csvExportLauncher.launch("MyMoney_GiaoDich_$dateTag.csv") }
            )

            BackupActionCard(
                icon = Icons.Rounded.PictureAsPdf,
                title = "Xuất báo cáo PDF",
                subtitle = "Báo cáo tổng quan tài chính, danh mục và chi tiết giao dịch tháng này",
                accent = colors.expenseRed,
                onClick = { pdfExportLauncher.launch("MyMoney_BaoCao_$dateTag.pdf") }
            )

            BackupActionCard(
                icon = Icons.Rounded.FolderZip,
                title = "Sao lưu ảnh hóa đơn (ZIP)",
                subtitle = "Đóng gói toàn bộ ảnh hóa đơn đính kèm cùng file dữ liệu JSON",
                accent = colors.warningAmber,
                onClick = { zipExportLauncher.launch("MyMoney_HoaDon_$dateTag.zip") }
            )

            Spacer(modifier = Modifier.height(6.dp))
            Text("Khôi phục dữ liệu", color = colors.secondaryText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)

            BackupActionCard(
                icon = Icons.Rounded.RestorePage,
                title = "Nhập file sao lưu JSON",
                subtitle = "Kiểm tra checksum toàn vẹn, phiên bản dữ liệu và xác nhận trước khi ghi đè",
                accent = colors.primaryAccent,
                onClick = { restoreOpenLauncher.launch(arrayOf("application/json", "*/*")) }
            )
        }
    }

    val pending = state.pendingRestoreValidation
    if (pending != null) {
        AlertDialog(
            onDismissRequest = viewModel::dismissRestoreDialog,
            title = { Text("Xác nhận khôi phục dữ liệu?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("File hợp lệ (Phiên bản dữ liệu v${pending.schemaVersion})")
                    Text("Xuất lúc: ${DateUtils.formatDateTime(pending.exportedAtMillis)}")
                    Text("Nội dung: ${pending.walletCount} ví • ${pending.categoryCount} danh mục • ${pending.transactionCount} giao dịch")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = autoBackupCurrent, onCheckedChange = { autoBackupCurrent = it })
                        Text("Tự động sao lưu dữ liệu hiện tại trước khi ghi đè", fontSize = 13.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.confirmRestore(autoBackupCurrent) },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.primaryAccent)
                ) {
                    Text("Khôi phục ngay", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissRestoreDialog) { Text("Hủy") }
            }
        )
    }
}

@Composable
private fun BackupActionCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit
) {
    val colors = LocalMyMoneyColors.current
    MyMoneyCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(28.dp))
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = colors.primaryText, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Text(subtitle, color = colors.secondaryText, fontSize = 12.sp)
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.secondaryText)
        }
    }
}
