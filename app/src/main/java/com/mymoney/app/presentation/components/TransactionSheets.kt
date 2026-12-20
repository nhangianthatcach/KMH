package com.mymoney.app.presentation.components

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mymoney.app.core.theme.LocalMyMoneyColors
import com.mymoney.app.core.util.CurrencyStyle
import com.mymoney.app.core.util.DateUtils
import com.mymoney.app.core.util.MoneyFormatter
import com.mymoney.app.domain.calculator.FinancialCalculator
import com.mymoney.app.domain.model.*
import java.io.File
import java.time.Instant
import java.time.ZoneOffset

@Composable
fun TimeRangePickerRow(
    startTimeMinutes: Int?,
    endTimeMinutes: Int?,
    onStartChange: (Int?) -> Unit,
    onEndChange: (Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalMyMoneyColors.current
    val history = LocalJobHistory.current
    val quickRanges = remember(history) { JobSuggestions.recentRanges(history, limit = 5) }
    val defaultDuration = remember(history) { JobSuggestions.defaultDuration(history) }
    var dialogInitialTab by remember { mutableStateOf<Int?>(null) }

    val durationText = if (startTimeMinutes != null && endTimeMinutes != null && endTimeMinutes > startTimeMinutes) {
        formatDurationLabel(endTimeMinutes - startTimeMinutes)
    } else ""

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Giờ công việc (không bắt buộc)",
                color = colors.secondaryText,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
            if (durationText.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.primaryAccent.copy(alpha = 0.16f))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = durationText,
                        color = colors.primaryAccent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TimeChipButton(
                label = "Bắt đầu",
                minutes = startTimeMinutes,
                onClick = { dialogInitialTab = 0 },
                onClear = { onStartChange(null) },
                modifier = Modifier.weight(1f)
            )
            TimeChipButton(
                label = "Kết thúc",
                minutes = endTimeMinutes,
                onClick = { dialogInitialTab = 1 },
                onClear = { onEndChange(null) },
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            quickRanges.forEach { (s, e) ->
                val selected = startTimeMinutes == s && endTimeMinutes == e
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) colors.primaryAccent.copy(alpha = 0.22f) else colors.cardBg,
                    border = BorderStroke(
                        0.8.dp,
                        if (selected) colors.primaryAccent else colors.divider.copy(alpha = 0.7f)
                    ),
                    modifier = Modifier.clickable {
                        onStartChange(s)
                        onEndChange(e)
                    }
                ) {
                    Text(
                        text = "${DateUtils.formatMinutesOfDay(s)}–${DateUtils.formatMinutesOfDay(e)}",
                        color = if (selected) colors.primaryAccent else colors.secondaryText,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }

    dialogInitialTab?.let { initialTab ->
        QuickTimeRangeDialog(
            initialTab = initialTab,
            initialStart = startTimeMinutes,
            initialEnd = endTimeMinutes,
            defaultDurationMinutes = defaultDuration,
            onDismiss = { dialogInitialTab = null },
            onConfirm = { s, e ->
                onStartChange(s)
                onEndChange(e)
                dialogInitialTab = null
            }
        )
    }
}

@Composable
private fun TimeChipButton(
    label: String,
    minutes: Int?,
    onClick: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalMyMoneyColors.current
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (minutes != null) colors.primaryAccent.copy(alpha = 0.14f) else colors.cardBg,
        border = BorderStroke(
            0.8.dp,
            if (minutes != null) colors.primaryAccent.copy(alpha = 0.6f) else colors.divider
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = if (minutes != null) colors.primaryAccent else colors.secondaryText,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (minutes != null) "$label: ${DateUtils.formatMinutesOfDay(minutes)}" else label,
                    color = if (minutes != null) colors.primaryText else colors.secondaryText,
                    fontSize = 12.sp,
                    fontWeight = if (minutes != null) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1
                )
            }
            if (minutes != null) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Xóa giờ",
                    tint = colors.secondaryText,
                    modifier = Modifier
                        .size(16.dp)
                        .clickable(onClick = onClear)
                )
            }
        }
    }
}

@Composable
private fun QuickTimeRangeDialog(
    initialTab: Int,
    initialStart: Int?,
    initialEnd: Int?,
    defaultDurationMinutes: Int,
    onDismiss: () -> Unit,
    onConfirm: (start: Int?, end: Int?) -> Unit
) {
    val colors = LocalMyMoneyColors.current
    var activeTab by remember { mutableStateOf(initialTab) }
    var startMin by remember { mutableStateOf(initialStart) }
    var endMin by remember { mutableStateOf(initialEnd) }

    val currentMinutes = if (activeTab == 0) {
        startMin ?: (19 * 60)
    } else {
        endMin ?: ((startMin ?: 19 * 60) + defaultDurationMinutes).coerceAtMost(23 * 60 + 59)
    }
    val selectedHour = (currentMinutes / 60).coerceIn(0, 23)
    val selectedMinute = (currentMinutes % 60).coerceIn(0, 59)

    fun updateActive(hour: Int, minute: Int) {
        val v = (hour * 60 + minute).coerceIn(0, 23 * 60 + 59)
        if (activeTab == 0) {
            startMin = v
            if (endMin == null || endMin!! <= v) {
                endMin = (v + defaultDurationMinutes).coerceAtMost(23 * 60 + 59)
            }
        } else {
            endMin = v
            if (startMin == null) {
                startMin = (v - defaultDurationMinutes).coerceAtLeast(0)
            }
        }
    }

    val durationBadge = if (startMin != null && endMin != null && endMin!! > startMin!!) {
        formatDurationLabel(endMin!! - startMin!!)
    } else null

    val primaryMinutes = listOf(0, 15, 30, 45)
    val allStepMinutes = listOf(0, 5, 10, 15, 20, 25, 30, 35, 40, 45, 50, 55)
    var showFineMinutes by remember { mutableStateOf(selectedMinute !in primaryMinutes) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.secondaryBg,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Chọn khung giờ",
                        color = colors.primaryText,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (durationBadge != null) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.primaryAccent.copy(alpha = 0.18f))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(durationBadge, color = colors.primaryAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Segmented start / end tabs
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        Triple(0, "Bắt đầu", startMin),
                        Triple(1, "Kết thúc", endMin)
                    ).forEach { (tabIdx, tabLabel, value) ->
                        val isSel = activeTab == tabIdx
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSel) colors.primaryAccent.copy(alpha = 0.2f) else colors.cardBg,
                            border = BorderStroke(
                                if (isSel) 1.2.dp else 0.7.dp,
                                if (isSel) colors.primaryAccent else colors.divider
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { activeTab = tabIdx }
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(tabLabel, color = colors.secondaryText, fontSize = 11.sp)
                                Text(
                                    text = value?.let { DateUtils.formatMinutesOfDay(it) } ?: "--:--",
                                    color = if (isSel) colors.primaryAccent else colors.primaryText,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (activeTab == 1 && startMin != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Thời lượng nhanh", color = colors.secondaryText, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(60, 90, 120, 180, 240, 360, 480).forEach { dur ->
                                val target = (startMin!! + dur).coerceAtMost(23 * 60 + 59)
                                val isSel = endMin == target
                                Surface(
                                    shape = RoundedCornerShape(9.dp),
                                    color = if (isSel) colors.incomeGreen.copy(alpha = 0.22f) else colors.cardBg,
                                    border = BorderStroke(0.8.dp, if (isSel) colors.incomeGreen else colors.divider),
                                    modifier = Modifier.clickable { endMin = target }
                                ) {
                                    Text(
                                        text = "+${if (dur % 60 == 0) "${dur / 60}h" else "${dur / 60}h30"}",
                                        color = if (isSel) colors.incomeGreen else colors.primaryText,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // 4x6 Hours grid
                Text("Giờ", color = colors.secondaryText, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    (0..23).chunked(6).forEach { rowHours ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            rowHours.forEach { h ->
                                val isSel = selectedHour == h && (if (activeTab == 0) startMin != null else endMin != null)
                                Surface(
                                    shape = RoundedCornerShape(9.dp),
                                    color = if (isSel) colors.primaryAccent else colors.cardBg,
                                    border = BorderStroke(
                                        0.6.dp,
                                        if (isSel) colors.primaryAccent else colors.divider.copy(alpha = 0.55f)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { updateActive(h, selectedMinute) }
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(vertical = 8.dp)
                                    ) {
                                        Text(
                                            text = h.toString().padStart(2, '0'),
                                            color = if (isSel) Color.White else colors.primaryText,
                                            fontSize = 13.sp,
                                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Minutes row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Phút", color = colors.secondaryText, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    Text(
                        text = if (showFineMinutes) "Gọn" else "Chi tiết 5 phút",
                        color = colors.primaryAccent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.clickable { showFineMinutes = !showFineMinutes }
                    )
                }

                val minutesToShow = if (showFineMinutes) allStepMinutes else primaryMinutes
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (showFineMinutes) Modifier.horizontalScroll(rememberScrollState()) else Modifier),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    minutesToShow.forEach { m ->
                        val isSel = selectedMinute == m && (if (activeTab == 0) startMin != null else endMin != null)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSel) colors.primaryAccent else colors.cardBg,
                            border = BorderStroke(
                                0.7.dp,
                                if (isSel) colors.primaryAccent else colors.divider
                            ),
                            modifier = (if (showFineMinutes) Modifier else Modifier.weight(1f))
                                .clickable { updateActive(selectedHour, m) }
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = if (showFineMinutes) 12.dp else 4.dp, vertical = 9.dp)
                            ) {
                                Text(
                                    text = ":${m.toString().padStart(2, '0')}",
                                    color = if (isSel) Color.White else colors.primaryText,
                                    fontSize = 13.sp,
                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                TextButton(onClick = { onConfirm(null, null) }) {
                    Text("Xóa giờ", color = colors.secondaryText, fontSize = 13.sp)
                }
                TextButton(onClick = onDismiss) {
                    Text("Hủy", fontSize = 13.sp)
                }
            }
        },
        confirmButton = {
            if (activeTab == 0) {
                Button(
                    onClick = {
                        if (startMin == null) {
                            startMin = currentMinutes
                            if (endMin == null) {
                                endMin = (currentMinutes + defaultDurationMinutes).coerceAtMost(23 * 60 + 59)
                            }
                        }
                        activeTab = 1
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.primaryAccent)
                ) {
                    Text("Chọn giờ kết thúc", color = Color.White, fontSize = 12.sp)
                }
            } else {
                Button(
                    onClick = {
                        val finalStart = startMin
                        val finalEnd = endMin
                        if (finalStart != null && finalEnd != null && finalEnd < finalStart) {
                            onConfirm(finalStart, finalStart)
                        } else {
                            onConfirm(finalStart, finalEnd)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.primaryAccent)
                ) {
                    Text("Xong", color = Color.White)
                }
            }
        }
    )
}

@Composable
fun SimpleTimePickerDialog(
    title: String,
    initialMinutes: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    val colors = LocalMyMoneyColors.current
    val clamped = initialMinutes.coerceIn(0, 23 * 60 + 59)
    var hour by remember { mutableStateOf(clamped / 60) }
    var minute by remember { mutableStateOf(clamped % 60) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.secondaryBg,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, color = colors.primaryText, fontWeight = FontWeight.Bold)
                Text(
                    DateUtils.formatMinutesOfDay(hour * 60 + minute),
                    color = colors.primaryAccent,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                (0..23).chunked(6).forEach { row ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        row.forEach { h ->
                            val sel = hour == h
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (sel) colors.primaryAccent else colors.cardBg,
                                modifier = Modifier.weight(1f).clickable { hour = h }
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 7.dp)) {
                                    Text(h.toString().padStart(2, '0'), color = if (sel) Color.White else colors.primaryText, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0, 15, 30, 45).forEach { m ->
                        val sel = minute == m
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (sel) colors.primaryAccent else colors.cardBg,
                            modifier = Modifier.weight(1f).clickable { minute = m }
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 8.dp)) {
                                Text(":${m.toString().padStart(2, '0')}", color = if (sel) Color.White else colors.primaryText, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(hour * 60 + minute) }) { Text("Chọn") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Hủy") }
        }
    )
}

@Composable
fun WalletSourceSelector(
    label: String,
    wallets: List<WalletWithBalance>,
    selectedWalletId: Long?,
    onSelectWallet: (Long?) -> Unit,
    allowUnassigned: Boolean = false
) {
    val colors = LocalMyMoneyColors.current
    val cashWallets = remember(wallets) { wallets.filter { it.wallet.type == WalletType.CASH } }
    val accountWallets = remember(wallets) { wallets.filter { it.wallet.type != WalletType.CASH } }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, color = colors.secondaryText, fontSize = 12.sp, fontWeight = FontWeight.Medium)

        if (cashWallets.isNotEmpty() || accountWallets.isNotEmpty()) {
            // Quick 2-column summary row when there's 1 Cash + 1+ Bank/Account, or horizontal scroll if many
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                cashWallets.forEach { wb ->
                    val selected = selectedWalletId == wb.wallet.id
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectWallet(wb.wallet.id) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Payments,
                                contentDescription = null,
                                tint = if (selected) colors.incomeGreen else colors.secondaryText,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                text = "Tiền mặt (${wb.wallet.name})",
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = colors.incomeGreen.copy(alpha = 0.18f),
                            selectedLabelColor = colors.primaryText
                        )
                    )
                }
                accountWallets.forEach { wb ->
                    val selected = selectedWalletId == wb.wallet.id
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectWallet(wb.wallet.id) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.AccountBalance,
                                contentDescription = null,
                                tint = if (selected) colors.primaryAccent else colors.secondaryText,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                text = if (wb.wallet.name.contains("Tài khoản", ignoreCase = true)) {
                                    wb.wallet.name
                                } else {
                                    "TK: ${wb.wallet.name}"
                                },
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = colors.primaryAccent.copy(alpha = 0.2f),
                            selectedLabelColor = colors.primaryText
                        )
                    )
                }
                if (allowUnassigned) {
                    FilterChip(
                        selected = selectedWalletId == null,
                        onClick = { onSelectWallet(null) },
                        label = { Text("Không gắn ví", fontSize = 12.sp) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddTransactionChooserSheet(
    selectedEpochDay: Long,
    onDismiss: () -> Unit,
    onAddIncome: () -> Unit,
    onAddExpense: () -> Unit
) {
    val colors = LocalMyMoneyColors.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.secondaryBg,
        dragHandle = { BottomSheetDefaults.DragHandle(color = colors.divider) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Thêm giao dịch • ${DateUtils.formatDate(selectedEpochDay)}",
                color = colors.primaryText,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.incomeChipBg.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, colors.incomeGreen.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        onDismiss()
                        onAddIncome()
                    }
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ArrowDownward,
                        contentDescription = null,
                        tint = colors.incomeGreen,
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Thêm khoản thu / công việc",
                            color = colors.primaryText,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Giờ làm, dự kiến, thực nhận, Tiền mặt hoặc Tài khoản",
                            color = colors.secondaryText,
                            fontSize = 12.sp
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = colors.incomeGreen
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.expenseChipBg.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, colors.expenseRed.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        onDismiss()
                        onAddExpense()
                    }
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ArrowUpward,
                        contentDescription = null,
                        tint = colors.expenseRed,
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Thêm khoản chi",
                            color = colors.primaryText,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Siêu nhanh: chỉ cần số tiền và nội dung đã chi",
                            color = colors.secondaryText,
                            fontSize = 12.sp
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = colors.expenseRed
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickExpenseSheet(
    initialDateEpochDay: Long,
    existingExpense: TransactionRecord? = null,
    prefillTitle: String? = null,
    prefillAmount: Long? = null,
    prefillStartMinutes: Int? = null,
    prefillEndMinutes: Int? = null,
    prefillNote: String? = null,
    categories: List<Category>,
    wallets: List<WalletWithBalance>,
    currencyStyle: CurrencyStyle,
    onCopyReceiptImage: (Uri) -> String?,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        amount: Long?,
        dateEpochDay: Long,
        startTimeMinutes: Int?,
        endTimeMinutes: Int?,
        categoryId: Long?,
        walletId: Long?,
        note: String,
        receiptUri: String?
    ) -> Unit
) {
    val colors = LocalMyMoneyColors.current
    val expenseCategories = remember(categories) {
        categories.filter { it.type == TransactionType.EXPENSE }
    }
    val defaultCategoryId = remember(expenseCategories, existingExpense) {
        existingExpense?.categoryId ?: expenseCategories.lastOrNull { it.name == "Khác" }?.id
        ?: expenseCategories.firstOrNull()?.id
    }
    val defaultWalletId = remember(wallets, existingExpense) {
        existingExpense?.walletId ?: wallets.firstOrNull()?.wallet?.id
    }

    var amountDigits by remember {
        mutableStateOf((existingExpense?.actualAmount ?: prefillAmount)?.toString() ?: "")
    }
    var title by remember { mutableStateOf(existingExpense?.title ?: prefillTitle ?: "") }
    var dateEpochDay by remember { mutableStateOf(existingExpense?.dateEpochDay ?: initialDateEpochDay) }
    var startTimeMinutes by remember { mutableStateOf(existingExpense?.startTimeMinutes ?: prefillStartMinutes) }
    var endTimeMinutes by remember { mutableStateOf(existingExpense?.endTimeMinutes ?: prefillEndMinutes) }
    var selectedCategoryId by remember { mutableStateOf(defaultCategoryId) }
    var selectedWalletId by remember { mutableStateOf(defaultWalletId) }
    var note by remember { mutableStateOf(existingExpense?.note ?: prefillNote ?: "") }
    var receiptPath by remember { mutableStateOf(existingExpense?.receiptUri) }
    var showOptional by remember {
        mutableStateOf(existingExpense != null || prefillStartMinutes != null || prefillEndMinutes != null)
    }
    var showDatePicker by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val imageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            receiptPath = onCopyReceiptImage(uri)
        }
    }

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (existingExpense == null) "Thêm khoản chi" else "Chỉnh sửa khoản chi",
                    color = colors.primaryText,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                TextButton(onClick = { showDatePicker = true }) {
                    Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(DateUtils.formatDate(dateEpochDay), color = colors.primaryAccent)
                }
            }

            AmountInputField(
                label = "Số tiền đã chi *",
                rawDigits = amountDigits,
                onRawDigitsChange = {
                    amountDigits = it
                    errorText = null
                },
                accentColor = colors.expenseRed,
                currencyStyle = currencyStyle
            )

            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it
                    errorText = null
                },
                label = { Text("Nội dung đã chi *") },
                placeholder = { Text("VD: Ăn sáng, Cà phê, Đổ xăng...") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.expenseRed,
                    unfocusedBorderColor = colors.divider,
                    focusedTextColor = colors.primaryText,
                    unfocusedTextColor = colors.primaryText
                ),
                modifier = Modifier.fillMaxWidth()
            )

            val expenseHistory = LocalJobHistory.current
            val expenseSuggestions = remember(expenseHistory, title, existingExpense) {
                if (existingExpense != null) emptyList()
                else JobSuggestions.byName(expenseHistory, TransactionType.EXPENSE, title)
            }
            if (expenseSuggestions.isNotEmpty()) {
                NameSuggestionRow(
                    suggestions = expenseSuggestions,
                    isQueryBlank = title.isBlank(),
                    accent = colors.expenseRed,
                    onPick = { picked ->
                        title = picked.title
                        if (picked.actualAmount > 0L) amountDigits = picked.actualAmount.toString()
                        picked.categoryId?.let { cid ->
                            if (expenseCategories.any { it.id == cid }) selectedCategoryId = cid
                        }
                        picked.walletId?.let { wid ->
                            if (wallets.any { it.wallet.id == wid }) selectedWalletId = wid
                        }
                        startTimeMinutes = picked.startTimeMinutes
                        endTimeMinutes = picked.endTimeMinutes
                        errorText = null
                    }
                )
            }

            Text("Danh mục", color = colors.secondaryText, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                expenseCategories.forEach { cat ->
                    val selected = selectedCategoryId == cat.id
                    FilterChip(
                        selected = selected,
                        onClick = { selectedCategoryId = cat.id },
                        label = { Text(cat.name, fontSize = 12.sp) },
                        leadingIcon = {
                            Icon(
                                imageVector = CategoryIcons.resolve(cat.iconName),
                                contentDescription = null,
                                tint = Color(cat.colorHex),
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = colors.primaryAccent.copy(alpha = 0.22f),
                            selectedLabelColor = colors.primaryText
                        )
                    )
                }
            }

            WalletSourceSelector(
                label = "Nguồn tiền chi (Tiền mặt / Tài khoản)",
                wallets = wallets,
                selectedWalletId = selectedWalletId,
                onSelectWallet = { selectedWalletId = it },
                allowUnassigned = true
            )

            TextButton(
                onClick = { showOptional = !showOptional },
                contentPadding = PaddingValues(0.dp)
            ) {
                Icon(
                    imageVector = if (showOptional) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = colors.primaryAccent
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (showOptional) "Ẩn giờ, ghi chú, ảnh hóa đơn" else "Thêm giờ, ghi chú, ảnh hóa đơn",
                    color = colors.primaryAccent,
                    fontSize = 13.sp
                )
            }

            if (showOptional) {
                TimeRangePickerRow(
                    startTimeMinutes = startTimeMinutes,
                    endTimeMinutes = endTimeMinutes,
                    onStartChange = { startTimeMinutes = it; errorText = null },
                    onEndChange = { endTimeMinutes = it; errorText = null }
                )

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Ghi chú") },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { imageLauncher.launch("image/*") },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (receiptPath == null) "Đính kèm ảnh hóa đơn" else "Đổi ảnh hóa đơn")
                    }
                    if (receiptPath != null) {
                        TextButton(onClick = { receiptPath = null }) {
                            Text("Xóa ảnh", color = colors.expenseRed)
                        }
                    }
                }
            }

            if (errorText != null) {
                Text(errorText!!, color = colors.expenseRed, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }

            Button(
                onClick = {
                    val amount = amountDigits.toLongOrNull()
                    val err = FinancialCalculator.validateExpenseInput(amount, title)
                    if (err != null) {
                        errorText = err
                    } else if (startTimeMinutes != null && endTimeMinutes != null && endTimeMinutes!! < startTimeMinutes!!) {
                        errorText = "Giờ kết thúc phải lớn hơn hoặc bằng giờ bắt đầu"
                    } else {
                        onSave(
                            title.trim(),
                            amount,
                            dateEpochDay,
                            startTimeMinutes,
                            endTimeMinutes,
                            selectedCategoryId,
                            selectedWalletId,
                            note.trim(),
                            receiptPath
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = colors.primaryAccent),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text(
                    text = if (existingExpense == null) "Lưu khoản chi" else "Cập nhật khoản chi",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
            }
        }
    }

    if (showDatePicker) {
        SimpleDatePickerDialog(
            initialEpochDay = dateEpochDay,
            onDismiss = { showDatePicker = false },
            onConfirm = { picked ->
                dateEpochDay = picked
                showDatePicker = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IncomeFormSheet(
    initialDateEpochDay: Long,
    existingIncome: TransactionRecord? = null,
    prefillTitle: String? = null,
    prefillExpectedAmount: Long? = null,
    prefillActualAmount: Long? = null,
    prefillStartMinutes: Int? = null,
    prefillEndMinutes: Int? = null,
    prefillNote: String? = null,
    categories: List<Category>,
    wallets: List<WalletWithBalance>,
    currencyStyle: CurrencyStyle,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        dateEpochDay: Long,
        startTimeMinutes: Int?,
        endTimeMinutes: Int?,
        categoryId: Long?,
        walletId: Long?,
        expectedAmount: Long?,
        actualAmount: Long,
        note: String
    ) -> Unit
) {
    val colors = LocalMyMoneyColors.current
    val incomeCategories = remember(categories) {
        categories.filter { it.type == TransactionType.INCOME }
    }
    var title by remember { mutableStateOf(existingIncome?.title ?: prefillTitle ?: "") }
    var dateEpochDay by remember { mutableStateOf(existingIncome?.dateEpochDay ?: initialDateEpochDay) }
    var startTimeMinutes by remember { mutableStateOf(existingIncome?.startTimeMinutes ?: prefillStartMinutes) }
    var endTimeMinutes by remember { mutableStateOf(existingIncome?.endTimeMinutes ?: prefillEndMinutes) }
    var selectedCategoryId by remember {
        mutableStateOf(existingIncome?.categoryId ?: incomeCategories.firstOrNull()?.id)
    }
    var selectedWalletId by remember {
        mutableStateOf(existingIncome?.walletId ?: wallets.firstOrNull()?.wallet?.id)
    }
    var expectedDigits by remember {
        mutableStateOf((existingIncome?.expectedAmount ?: prefillExpectedAmount)?.takeIf { it > 0L }?.toString() ?: "")
    }
    var actualDigits by remember {
        mutableStateOf((existingIncome?.actualAmount ?: prefillActualAmount)?.takeIf { it > 0L }?.toString() ?: "")
    }
    var note by remember { mutableStateOf(existingIncome?.note ?: prefillNote ?: "") }
    var showDatePicker by remember { mutableStateOf(false) }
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (existingIncome == null) "Thêm khoản thu" else "Chỉnh sửa khoản thu",
                    color = colors.primaryText,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                TextButton(onClick = { showDatePicker = true }) {
                    Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(DateUtils.formatDate(dateEpochDay), color = colors.primaryAccent)
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it
                    errorText = null
                },
                label = { Text("Tên khoản thu / công việc *") },
                placeholder = { Text("VD: Dạy Hà Thu, aeon HD, Lương tháng 12...") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            val incomeHistory = LocalJobHistory.current
            val incomeSuggestions = remember(incomeHistory, title, existingIncome) {
                if (existingIncome != null) emptyList()
                else JobSuggestions.byName(incomeHistory, TransactionType.INCOME, title)
            }
            if (incomeSuggestions.isNotEmpty()) {
                NameSuggestionRow(
                    suggestions = incomeSuggestions,
                    isQueryBlank = title.isBlank(),
                    accent = colors.incomeGreen,
                    onPick = { picked ->
                        title = picked.title
                        startTimeMinutes = picked.startTimeMinutes
                        endTimeMinutes = picked.endTimeMinutes
                        val lastAmt = (picked.expectedAmount ?: picked.actualAmount).takeIf { it > 0L }
                        if (lastAmt != null) expectedDigits = lastAmt.toString()
                        picked.categoryId?.let { cid ->
                            if (incomeCategories.any { it.id == cid }) selectedCategoryId = cid
                        }
                        picked.walletId?.let { wid ->
                            if (wallets.any { it.wallet.id == wid }) selectedWalletId = wid
                        }
                        errorText = null
                    }
                )
            }

            TimeRangePickerRow(
                startTimeMinutes = startTimeMinutes,
                endTimeMinutes = endTimeMinutes,
                onStartChange = { startTimeMinutes = it; errorText = null },
                onEndChange = { endTimeMinutes = it; errorText = null }
            )

            val expectedParsed = expectedDigits.toLongOrNull()
            AmountInputField(
                label = "Số tiền thực nhận",
                rawDigits = actualDigits,
                onRawDigitsChange = {
                    actualDigits = it
                    errorText = null
                },
                accentColor = colors.incomeGreen,
                showQuickChips = true,
                currencyStyle = currencyStyle,
                extraQuickChip = if (expectedParsed != null && expectedParsed > 0L) {
                    "= Dự kiến (${MoneyFormatter.formatCompact(expectedParsed)})" to {
                        actualDigits = expectedParsed.toString()
                        errorText = null
                    }
                } else null
            )

            AmountInputField(
                label = "Số tiền dự kiến (không bắt buộc)",
                rawDigits = expectedDigits,
                onRawDigitsChange = {
                    expectedDigits = it
                    errorText = null
                },
                accentColor = colors.primaryAccent,
                showQuickChips = true,
                currencyStyle = currencyStyle
            )

            WalletSourceSelector(
                label = "Nguồn tiền nhận (Tiền mặt / Tài khoản) *",
                wallets = wallets,
                selectedWalletId = selectedWalletId,
                onSelectWallet = { selectedWalletId = it },
                allowUnassigned = false
            )

            Text("Danh mục thu", color = colors.secondaryText, fontSize = 12.sp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                incomeCategories.forEach { cat ->
                    FilterChip(
                        selected = selectedCategoryId == cat.id,
                        onClick = { selectedCategoryId = cat.id },
                        label = { Text(cat.name, fontSize = 12.sp) }
                    )
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Ghi chú (không bắt buộc)") },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            if (errorText != null) {
                Text(errorText!!, color = colors.expenseRed, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }

            Button(
                onClick = {
                    if (title.isBlank()) {
                        errorText = "Vui lòng nhập tên khoản thu"
                        return@Button
                    }
                    if (startTimeMinutes != null && endTimeMinutes != null && endTimeMinutes!! < startTimeMinutes!!) {
                        errorText = "Giờ kết thúc phải lớn hơn hoặc bằng giờ bắt đầu"
                        return@Button
                    }
                    val actual = actualDigits.toLongOrNull() ?: 0L
                    val expected = expectedDigits.toLongOrNull()
                    val err = FinancialCalculator.validateIncomeAmounts(actual, expected)
                    if (err != null) {
                        errorText = err
                    } else {
                        onSave(
                            title.trim(),
                            dateEpochDay,
                            startTimeMinutes,
                            endTimeMinutes,
                            selectedCategoryId,
                            selectedWalletId,
                            expected,
                            actual,
                            note.trim()
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = colors.primaryAccent),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text(
                    text = if (existingIncome == null) "Lưu khoản thu" else "Cập nhật khoản thu",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
            }
        }
    }

    if (showDatePicker) {
        SimpleDatePickerDialog(
            initialEpochDay = dateEpochDay,
            onDismiss = { showDatePicker = false },
            onConfirm = { picked ->
                dateEpochDay = picked
                showDatePicker = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionDetailSheet(
    transaction: TransactionRecord,
    category: Category?,
    wallet: Wallet?,
    wallets: List<WalletWithBalance>,
    payments: List<IncomePayment>,
    currencyStyle: CurrencyStyle,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: (() -> Unit)? = null,
    onSoftDelete: () -> Unit,
    onAddPayment: (amount: Long, paidAtEpochDay: Long, walletId: Long?, note: String) -> Unit
) {
    val colors = LocalMyMoneyColors.current
    var showAddPaymentForm by remember { mutableStateOf(false) }
    var paymentDigits by remember { mutableStateOf("") }
    var paymentWalletId by remember { mutableStateOf(transaction.walletId ?: wallets.firstOrNull()?.wallet?.id) }
    var paymentNote by remember { mutableStateOf("") }
    var paymentError by remember { mutableStateOf<String?>(null) }

    val timeText = DateUtils.formatTimeRange(transaction.startTimeMinutes, transaction.endTimeMinutes)
    val walletLabel = when {
        wallet == null -> "Không gắn ví"
        wallet.type == WalletType.CASH -> "Tiền mặt (${wallet.name})"
        else -> "Tài khoản (${wallet.name})"
    }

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CategoryAvatar(
                    iconName = category?.iconName ?: "category",
                    colorHex = category?.colorHex ?: if (transaction.type == TransactionType.INCOME) 0xFF4ADE80L else 0xFFFB7185L
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = transaction.title,
                        color = colors.primaryText,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = buildString {
                            append(category?.name ?: "Khác")
                            append(" • ${DateUtils.formatDate(transaction.dateEpochDay)}")
                            if (timeText.isNotBlank()) append(" • $timeText")
                        },
                        color = colors.secondaryText,
                        fontSize = 13.sp
                    )
                }
                if (transaction.type == TransactionType.INCOME) {
                    IncomeStatusBadge(
                        FinancialCalculator.computeIncomeStatus(transaction.actualAmount, transaction.expectedAmount)
                    )
                }
            }

            MyMoneyCard {
                if (transaction.type == TransactionType.INCOME) {
                    val unpaid = FinancialCalculator.computeUnpaidAmount(transaction.actualAmount, transaction.expectedAmount)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Thực nhận", color = colors.secondaryText, fontSize = 12.sp)
                            Text(
                                MoneyFormatter.formatAmount(transaction.actualAmount, currencyStyle),
                                color = colors.incomeGreen,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (transaction.expectedAmount != null) {
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Dự kiến", color = colors.secondaryText, fontSize = 12.sp)
                                Text(
                                    MoneyFormatter.formatAmount(transaction.expectedAmount, currencyStyle),
                                    color = colors.primaryText,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                    if (unpaid > 0L) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "Còn chưa nhận: ${MoneyFormatter.formatAmount(unpaid, currencyStyle)}",
                            color = colors.warningAmber,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                } else {
                    Text("Số tiền đã chi", color = colors.secondaryText, fontSize = 12.sp)
                    Text(
                        MoneyFormatter.formatAmount(transaction.actualAmount, currencyStyle),
                        color = colors.expenseRed,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                if (timeText.isNotBlank()) {
                    Text("Thời gian làm việc: $timeText", color = colors.primaryAccent, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Spacer(modifier = Modifier.height(4.dp))
                }
                Text("Nguồn tiền: $walletLabel", color = colors.secondaryText, fontSize = 13.sp)
                if (transaction.note.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Ghi chú: ${transaction.note}", color = colors.secondaryText, fontSize = 13.sp)
                }
            }

            if (!transaction.receiptUri.isNullOrBlank()) {
                val bitmap = remember(transaction.receiptUri) {
                    runCatching {
                        val file = File(transaction.receiptUri)
                        if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
                    }.getOrNull()
                }
                if (bitmap != null) {
                    Text("Ảnh hóa đơn", color = colors.secondaryText, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "Ảnh hóa đơn",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                }
            }

            if (transaction.type == TransactionType.INCOME) {
                val remaining = FinancialCalculator.computeUnpaidAmount(transaction.actualAmount, transaction.expectedAmount)
                val canReceiveMore = transaction.expectedAmount == null || remaining > 0L

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Lịch sử thanh toán (${payments.size})",
                        color = colors.primaryText,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (canReceiveMore) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (remaining > 0L) {
                                FilledTonalButton(
                                    onClick = {
                                        onAddPayment(
                                            remaining,
                                            DateUtils.todayEpochDay(),
                                            paymentWalletId,
                                            "Nhận đủ"
                                        )
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.height(32.dp)
                                ) {
                                    Text(
                                        "Nhận đủ (${MoneyFormatter.formatCompact(remaining)})",
                                        color = colors.incomeGreen,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            TextButton(
                                onClick = {
                                    if (remaining > 0L && paymentDigits.isEmpty()) {
                                        paymentDigits = remaining.toString()
                                    }
                                    showAddPaymentForm = !showAddPaymentForm
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(3.dp))
                                Text("Nhận thêm", color = colors.incomeGreen, fontSize = 12.sp)
                            }
                        }
                    }
                }

                if (showAddPaymentForm) {
                    MyMoneyCard(containerColor = colors.elevatedCardBg) {
                        AmountInputField(
                            label = "Số tiền nhận thêm",
                            rawDigits = paymentDigits,
                            onRawDigitsChange = {
                                paymentDigits = it
                                paymentError = null
                            },
                            accentColor = colors.incomeGreen,
                            showQuickChips = true,
                            currencyStyle = currencyStyle
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        WalletSourceSelector(
                            label = "Nhận vào nguồn tiền",
                            wallets = wallets,
                            selectedWalletId = paymentWalletId,
                            onSelectWallet = { paymentWalletId = it },
                            allowUnassigned = false
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = paymentNote,
                            onValueChange = { paymentNote = it },
                            label = { Text("Ghi chú lần nhận") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (paymentError != null) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(paymentError!!, color = colors.expenseRed, fontSize = 12.sp)
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = {
                                val amt = paymentDigits.toLongOrNull() ?: 0L
                                if (amt <= 0L) {
                                    paymentError = "Số tiền phải lớn hơn 0"
                                } else if (transaction.expectedAmount != null && amt > remaining) {
                                    paymentError = "Vượt quá phần còn lại (${MoneyFormatter.formatAmount(remaining, currencyStyle)})"
                                } else {
                                    onAddPayment(amt, DateUtils.todayEpochDay(), paymentWalletId, paymentNote)
                                    showAddPaymentForm = false
                                    paymentDigits = ""
                                    paymentNote = ""
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = colors.incomeGreen),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Xác nhận đã nhận", color = Color.Black, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                if (payments.isEmpty()) {
                    Text(
                        "Chưa có lần thanh toán thực nhận nào.",
                        color = colors.secondaryText,
                        fontSize = 13.sp
                    )
                } else {
                    val walletLookup = remember(wallets) { wallets.associateBy { it.wallet.id } }
                    payments.forEach { p ->
                        val pWallet = p.walletId?.let { walletLookup[it]?.wallet }
                        val pWalletTag = when {
                            pWallet == null -> ""
                            pWallet.type == WalletType.CASH -> "Tiền mặt"
                            else -> "TK: ${pWallet.name}"
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = colors.cardBg,
                            border = BorderStroke(0.6.dp, colors.divider),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = buildString {
                                            append(DateUtils.formatDate(p.paidAtEpochDay))
                                            if (pWalletTag.isNotBlank()) append(" • $pWalletTag")
                                        },
                                        color = colors.primaryText,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 13.sp
                                    )
                                    if (p.note.isNotBlank()) {
                                        Text(p.note, color = colors.secondaryText, fontSize = 12.sp)
                                    }
                                }
                                Text(
                                    "+${MoneyFormatter.formatAmount(p.amount, currencyStyle)}",
                                    color = colors.incomeGreen,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }
                }
            }

            if (onDuplicate != null) {
                FilledTonalButton(
                    onClick = onDuplicate,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Lặp lại việc này (ngày khác / hằng tuần)", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onEdit,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Chỉnh sửa")
                }
                OutlinedButton(
                    onClick = onSoftDelete,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.expenseRed),
                    border = BorderStroke(1.dp, colors.expenseRed.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Xóa")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SimpleDatePickerDialog(
    initialEpochDay: Long,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit
) {
    val initialMillis = remember(initialEpochDay) {
        DateUtils.toLocalDate(initialEpochDay)
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
    }
    val state = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                val millis = state.selectedDateMillis
                val pickedEpochDay = if (millis != null) {
                    Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
                } else {
                    initialEpochDay
                }
                onConfirm(pickedEpochDay)
            }) {
                Text("Chọn")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Hủy")
            }
        }
    ) {
        DatePicker(state = state)
    }
}
