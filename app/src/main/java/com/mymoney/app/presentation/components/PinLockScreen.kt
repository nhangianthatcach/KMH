package com.mymoney.app.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mymoney.app.core.theme.LocalMyMoneyColors
import com.mymoney.app.core.util.PinHasher

@Composable
fun PinLockScreen(
    pinHash: String,
    pinSalt: String,
    biometricEnabled: Boolean,
    onUnlockSuccess: () -> Unit,
    onRequestBiometric: () -> Unit
) {
    val colors = LocalMyMoneyColors.current
    var entered by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        if (biometricEnabled) {
            onRequestBiometric()
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = colors.primaryBg
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(colors.primaryAccent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = colors.primaryAccent,
                        modifier = Modifier.size(30.dp)
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "KMH đã khóa",
                    color = colors.primaryText,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Nhập mã PIN để truy cập dữ liệu tài chính",
                    color = colors.secondaryText,
                    fontSize = 14.sp
                )
                Spacer(modifier = Modifier.height(24.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    repeat(4) { idx ->
                        val filled = idx < entered.length
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(
                                    if (filled) colors.primaryAccent else colors.divider
                                )
                        )
                    }
                }
                if (errorMsg != null) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = errorMsg!!,
                        color = colors.expenseRed,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf(if (biometricEnabled) "BIO" else "", "0", "DEL")
                )
                rows.forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        row.forEach { key ->
                            if (key.isEmpty()) {
                                Spacer(modifier = Modifier.size(72.dp))
                            } else {
                                Surface(
                                    shape = CircleShape,
                                    color = colors.cardBg,
                                    border = BorderStroke(0.8.dp, colors.divider),
                                    modifier = Modifier
                                        .size(72.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            errorMsg = null
                                            when (key) {
                                                "BIO" -> onRequestBiometric()
                                                "DEL" -> if (entered.isNotEmpty()) {
                                                    entered = entered.dropLast(1)
                                                }
                                                else -> {
                                                    if (entered.length < 4) {
                                                        val next = entered + key
                                                        entered = next
                                                        if (next.length == 4) {
                                                            if (PinHasher.verifyPin(next, pinHash, pinSalt)) {
                                                                onUnlockSuccess()
                                                            } else {
                                                                errorMsg = "Mã PIN không đúng, vui lòng thử lại"
                                                                entered = ""
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        when (key) {
                                            "BIO" -> Icon(
                                                imageVector = Icons.Rounded.Fingerprint,
                                                contentDescription = "Sinh trắc học",
                                                tint = colors.primaryAccent,
                                                modifier = Modifier.size(28.dp)
                                            )
                                            "DEL" -> Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.Backspace,
                                                contentDescription = "Xóa",
                                                tint = colors.secondaryText,
                                                modifier = Modifier.size(22.dp)
                                            )
                                            else -> Text(
                                                text = key,
                                                color = colors.primaryText,
                                                fontSize = 24.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
