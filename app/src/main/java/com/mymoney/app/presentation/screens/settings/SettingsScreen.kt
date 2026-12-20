package com.mymoney.app.presentation.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mymoney.app.BuildConfig
import com.mymoney.app.core.security.BiometricHelper
import com.mymoney.app.core.theme.AccentColorOptions
import com.mymoney.app.core.theme.LocalMyMoneyColors
import com.mymoney.app.core.util.CurrencyStyle
import com.mymoney.app.domain.model.UserPreferences
import com.mymoney.app.domain.repository.PreferencesRepository
import com.mymoney.app.presentation.components.MyMoneyCard
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek

class SettingsViewModel(
    private val preferencesRepository: PreferencesRepository
) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = preferencesRepository.observePreferences()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserPreferences())

    fun setDarkMode(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setDarkMode(enabled) }
    }

    fun setAccentColor(colorHex: Long) {
        viewModelScope.launch { preferencesRepository.setAccentColor(colorHex) }
    }

    fun setCurrencyStyle(style: CurrencyStyle) {
        viewModelScope.launch { preferencesRepository.setCurrencyStyle(style) }
    }

    fun setFirstDayOfWeek(dayOfWeek: DayOfWeek) {
        viewModelScope.launch { preferencesRepository.setFirstDayOfWeek(dayOfWeek) }
    }

    fun enablePinLock(pin: String) {
        viewModelScope.launch { preferencesRepository.setAppLockPin(pin) }
    }

    fun disablePinLock() {
        viewModelScope.launch { preferencesRepository.disableAppLock() }
    }

    fun setBiometricEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setBiometricEnabled(enabled) }
    }

    fun updateNotifications(dailyLog: Boolean, incomeConfirm: Boolean, recurring: Boolean, budgetAlert: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setNotificationPreferences(dailyLog, incomeConfirm, recurring, budgetAlert)
        }
    }

    class Factory(private val repo: PreferencesRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = SettingsViewModel(repo) as T
    }
}

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onOpenCategories: () -> Unit,
    onOpenBudgets: () -> Unit,
    onOpenRecurring: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenAuditLog: () -> Unit,
    onOpenBackupRestore: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    val prefs by viewModel.preferences.collectAsState()
    val colors = LocalMyMoneyColors.current
    val context = LocalContext.current
    val biometricAvailable = remember(context) { BiometricHelper.isBiometricAvailable(context) }

    var showPinSetupDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.primaryBg)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Cài đặt", color = colors.primaryText, fontSize = 24.sp, fontWeight = FontWeight.Bold)

        // Appearance
        Text("Giao diện & Hiển thị", color = colors.secondaryText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        MyMoneyCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Chế độ Tối (Dark Mode)", color = colors.primaryText, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    Text("Mặc định tối giản theo Xiaomi Calendar", color = colors.secondaryText, fontSize = 12.sp)
                }
                Switch(checked = prefs.isDarkMode, onCheckedChange = viewModel::setDarkMode)
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text("Màu chủ đạo", color = colors.primaryText, fontWeight = FontWeight.Medium, fontSize = 13.sp)
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AccentColorOptions.forEach { (hex, _) ->
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color(hex))
                            .clickable { viewModel.setAccentColor(hex) },
                        contentAlignment = Alignment.Center
                    ) {
                        if (prefs.accentColorHex == hex) {
                            Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text("Định dạng tiền tệ", color = colors.primaryText, fontWeight = FontWeight.Medium, fontSize = 13.sp)
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = prefs.currencyStyle == CurrencyStyle.VND_TEXT,
                    onClick = { viewModel.setCurrencyStyle(CurrencyStyle.VND_TEXT) },
                    label = { Text("100.000 VNĐ", fontSize = 12.sp) }
                )
                FilterChip(
                    selected = prefs.currencyStyle == CurrencyStyle.VND_SYMBOL,
                    onClick = { viewModel.setCurrencyStyle(CurrencyStyle.VND_SYMBOL) },
                    label = { Text("100.000 ₫", fontSize = 12.sp) }
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text("Ngày đầu tuần trên lịch", color = colors.primaryText, fontWeight = FontWeight.Medium, fontSize = 13.sp)
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = prefs.firstDayOfWeek == DayOfWeek.MONDAY,
                    onClick = { viewModel.setFirstDayOfWeek(DayOfWeek.MONDAY) },
                    label = { Text("Thứ Hai", fontSize = 12.sp) }
                )
                FilterChip(
                    selected = prefs.firstDayOfWeek == DayOfWeek.SUNDAY,
                    onClick = { viewModel.setFirstDayOfWeek(DayOfWeek.SUNDAY) },
                    label = { Text("Chủ Nhật", fontSize = 12.sp) }
                )
            }
        }

        // Management modules
        Text("Quản lý nghiệp vụ", color = colors.secondaryText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        MyMoneyCard {
            SettingsNavRow(Icons.Rounded.Search, "Tìm kiếm & Lọc nâng cao", "Tìm theo nội dung, số tiền, ngày, danh mục", onOpenSearch)
            HorizontalDivider(color = colors.divider.copy(alpha = 0.5f), modifier = Modifier.padding(vertical = 8.dp))
            SettingsNavRow(Icons.Rounded.Category, "Quản lý danh mục", "Thêm, sửa, xóa danh mục thu chi", onOpenCategories)
            HorizontalDivider(color = colors.divider.copy(alpha = 0.5f), modifier = Modifier.padding(vertical = 8.dp))
            SettingsNavRow(Icons.Rounded.PieChart, "Quản lý ngân sách", "Đặt hạn mức tháng, danh mục và cảnh báo", onOpenBudgets)
            HorizontalDivider(color = colors.divider.copy(alpha = 0.5f), modifier = Modifier.padding(vertical = 8.dp))
            SettingsNavRow(Icons.Rounded.Repeat, "Giao dịch định kỳ", "Lương, tiền nhà, điện nước, nhắc nhở", onOpenRecurring)
        }

        // Notifications
        Text("Nhắc nhở & Thông báo", color = colors.secondaryText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        MyMoneyCard {
            SettingsToggleRow(
                title = "Nhắc ghi chép chi tiêu hằng ngày",
                checked = prefs.notifyDailyLog,
                onCheckedChange = {
                    if (it) onRequestNotificationPermission()
                    viewModel.updateNotifications(it, prefs.notifyIncomeConfirm, prefs.notifyRecurring, prefs.notifyBudgetAlert)
                }
            )
            SettingsToggleRow(
                title = "Nhắc xác nhận khoản thu chưa nhận",
                checked = prefs.notifyIncomeConfirm,
                onCheckedChange = {
                    if (it) onRequestNotificationPermission()
                    viewModel.updateNotifications(prefs.notifyDailyLog, it, prefs.notifyRecurring, prefs.notifyBudgetAlert)
                }
            )
            SettingsToggleRow(
                title = "Nhắc khoản thu/chi định kỳ",
                checked = prefs.notifyRecurring,
                onCheckedChange = {
                    if (it) onRequestNotificationPermission()
                    viewModel.updateNotifications(prefs.notifyDailyLog, prefs.notifyIncomeConfirm, it, prefs.notifyBudgetAlert)
                }
            )
            SettingsToggleRow(
                title = "Cảnh báo khi gần/vượt ngân sách",
                checked = prefs.notifyBudgetAlert,
                onCheckedChange = {
                    if (it) onRequestNotificationPermission()
                    viewModel.updateNotifications(prefs.notifyDailyLog, prefs.notifyIncomeConfirm, prefs.notifyRecurring, it)
                }
            )
        }

        // Security & Data
        Text("Bảo mật & Dữ liệu", color = colors.secondaryText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        MyMoneyCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Khóa ứng dụng bằng mã PIN", color = colors.primaryText, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Text("Mã hóa PBKDF2-SHA256 an toàn", color = colors.secondaryText, fontSize = 12.sp)
                }
                Switch(
                    checked = prefs.appLockEnabled,
                    onCheckedChange = { enable ->
                        if (enable) showPinSetupDialog = true else viewModel.disablePinLock()
                    }
                )
            }
            if (prefs.appLockEnabled) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Mở khóa vân tay / sinh trắc học", color = colors.primaryText, fontSize = 14.sp)
                        if (!biometricAvailable) {
                            Text("Thiết bị chưa thiết lập sinh trắc học", color = colors.secondaryText, fontSize = 11.sp)
                        }
                    }
                    Switch(
                        checked = prefs.biometricEnabled,
                        enabled = biometricAvailable,
                        onCheckedChange = viewModel::setBiometricEnabled
                    )
                }
            }
            HorizontalDivider(color = colors.divider.copy(alpha = 0.5f), modifier = Modifier.padding(vertical = 8.dp))
            SettingsNavRow(Icons.Rounded.Backup, "Sao lưu & Khôi phục", "JSON, CSV, PDF, ảnh hóa đơn (SAF)", onOpenBackupRestore)
            HorizontalDivider(color = colors.divider.copy(alpha = 0.5f), modifier = Modifier.padding(vertical = 8.dp))
            SettingsNavRow(Icons.Rounded.DeleteOutline, "Thùng rác", "Khôi phục hoặc xóa vĩnh viễn giao dịch", onOpenTrash)
            HorizontalDivider(color = colors.divider.copy(alpha = 0.5f), modifier = Modifier.padding(vertical = 8.dp))
            SettingsNavRow(Icons.Rounded.History, "Lịch sử thao tác", "Nhật ký thêm, sửa, xóa, số dư ban đầu", onOpenAuditLog)
        }

        // App Info
        MyMoneyCard {
            Text("Thông tin ứng dụng", color = colors.primaryText, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Spacer(modifier = Modifier.height(4.dp))
            Text("KMH v${BuildConfig.VERSION_NAME} • Offline Personal Finance", color = colors.secondaryText, fontSize = 12.sp)
            Text("Dữ liệu lưu cục bộ 100% trên thiết bị (Room SQLite). Không thu thập hay gửi dữ liệu ra ngoài.", color = colors.secondaryText, fontSize = 12.sp)
            Text("Nhà phát triển: KMH Personal Finance", color = colors.primaryAccent, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
    }

    if (showPinSetupDialog) {
        var pin1 by remember { mutableStateOf("") }
        var pin2 by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showPinSetupDialog = false },
            title = { Text("Thiết lập mã PIN 4 số") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pin1,
                        onValueChange = { pin1 = it.filter { c -> c.isDigit() }.take(4); err = null },
                        label = { Text("Nhập mã PIN (4 chữ số)") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = pin2,
                        onValueChange = { pin2 = it.filter { c -> c.isDigit() }.take(4); err = null },
                        label = { Text("Xác nhận mã PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true
                    )
                    if (err != null) Text(err!!, color = colors.expenseRed, fontSize = 12.sp)
                }
            },
            confirmButton = {
                Button(onClick = {
                    when {
                        pin1.length != 4 -> err = "Mã PIN phải đủ 4 chữ số"
                        pin1 != pin2 -> err = "Mã PIN xác nhận không khớp"
                        else -> {
                            viewModel.enablePinLock(pin1)
                            showPinSetupDialog = false
                        }
                    }
                }) { Text("Lưu PIN") }
            },
            dismissButton = {
                TextButton(onClick = { showPinSetupDialog = false }) { Text("Hủy") }
            }
        )
    }
}

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val colors = LocalMyMoneyColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = colors.primaryAccent, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = colors.primaryText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = colors.secondaryText, fontSize = 12.sp)
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.secondaryText)
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = LocalMyMoneyColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, color = colors.primaryText, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
