package com.mymoney.app.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mymoney.app.core.theme.LocalMyMoneyColors
import com.mymoney.app.core.util.CurrencyStyle
import com.mymoney.app.core.util.MoneyFormatter
import com.mymoney.app.domain.model.IncomeStatus

object CategoryIcons {
    val allIcons: List<Pair<String, ImageVector>> = listOf(
        "restaurant" to Icons.Rounded.Restaurant,
        "directions_car" to Icons.Rounded.DirectionsCar,
        "shopping_bag" to Icons.Rounded.ShoppingBag,
        "home" to Icons.Rounded.Home,
        "sports_esports" to Icons.Rounded.SportsEsports,
        "favorite" to Icons.Rounded.Favorite,
        "school" to Icons.Rounded.School,
        "card_giftcard" to Icons.Rounded.CardGiftcard,
        "category" to Icons.Rounded.Category,
        "payments" to Icons.Rounded.Payments,
        "emoji_events" to Icons.Rounded.EmojiEvents,
        "storefront" to Icons.Rounded.Storefront,
        "work" to Icons.Rounded.Work,
        "redeem" to Icons.Rounded.Redeem,
        "add_card" to Icons.Rounded.AddCard,
        "wallet" to Icons.Rounded.AccountBalanceWallet,
        "flight" to Icons.Rounded.Flight,
        "pets" to Icons.Rounded.Pets,
        "medical_services" to Icons.Rounded.MedicalServices,
        "bolt" to Icons.Rounded.Bolt,
        "wifi" to Icons.Rounded.Wifi,
        "local_cafe" to Icons.Rounded.LocalCafe,
        "event" to Icons.Rounded.Event
    )

    fun resolve(name: String): ImageVector =
        allIcons.firstOrNull { it.first == name }?.second ?: Icons.Rounded.Category
}

@Composable
fun MyMoneyCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    containerColor: Color = LocalMyMoneyColors.current.cardBg,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalMyMoneyColors.current
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        border = BorderStroke(0.8.dp, colors.divider.copy(alpha = 0.65f))
    ) {
        Column(modifier = Modifier.padding(14.dp), content = content)
    }
}

@Composable
fun IncomeStatusBadge(status: IncomeStatus, modifier: Modifier = Modifier) {
    val colors = LocalMyMoneyColors.current
    val (label, bg, fg) = when (status) {
        IncomeStatus.UNPAID -> Triple("Chưa nhận", if (colors.isDark) androidx.compose.ui.graphics.Color(0xFF2B3140) else androidx.compose.ui.graphics.Color(0xFFE5E7EB), colors.secondaryText)
        IncomeStatus.PARTIALLY_PAID -> Triple("Nhận một phần", colors.warningBg, colors.warningAmber)
        IncomeStatus.PAID -> Triple("Đã nhận đủ", colors.incomeChipBg, colors.incomeChipText)
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = label,
            color = fg,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

class ThousandSeparatorVisualTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val digits = text.text
        if (digits.isEmpty()) {
            return TransformedText(AnnotatedString(""), OffsetMapping.Identity)
        }
        val formatted = buildString {
            val len = digits.length
            for (i in 0 until len) {
                append(digits[i])
                val remaining = len - 1 - i
                if (remaining > 0 && remaining % 3 == 0) {
                    append('.')
                }
            }
        }
        val offsetMapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int {
                val clamped = offset.coerceIn(0, digits.length)
                if (clamped == 0) return 0
                val totalDots = (digits.length - 1) / 3
                val remainingAfterCursor = digits.length - clamped
                val dotsAfterCursor = if (remainingAfterCursor == 0) 0 else remainingAfterCursor / 3
                val dotsBeforeCursor = totalDots - dotsAfterCursor
                return (clamped + dotsBeforeCursor).coerceIn(0, formatted.length)
            }

            override fun transformedToOriginal(offset: Int): Int {
                val clamped = offset.coerceIn(0, formatted.length)
                var digitCount = 0
                for (i in 0 until clamped) {
                    if (formatted[i] != '.') digitCount++
                }
                return digitCount.coerceIn(0, digits.length)
            }
        }
        return TransformedText(AnnotatedString(formatted), offsetMapping)
    }
}

@Composable
fun AmountInputField(
    label: String,
    rawDigits: String,
    onRawDigitsChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "0",
    accentColor: Color = LocalMyMoneyColors.current.primaryAccent,
    showQuickChips: Boolean = true,
    currencyStyle: CurrencyStyle = CurrencyStyle.VND_TEXT,
    extraQuickChip: Pair<String, () -> Unit>? = null
) {
    val colors = LocalMyMoneyColors.current
    val parsed = rawDigits.toLongOrNull() ?: 0L

    Column(modifier = modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = rawDigits,
            onValueChange = { input ->
                val filtered = input.filter { it.isDigit() }.take(13)
                val normalized = if (filtered.length > 1) filtered.trimStart('0').ifEmpty { "0" } else filtered
                onRawDigitsChange(normalized)
            },
            label = { Text(label) },
            placeholder = { Text(placeholder) },
            visualTransformation = ThousandSeparatorVisualTransformation(),
            trailingIcon = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(end = 6.dp)
                ) {
                    Text(
                        text = if (currencyStyle == CurrencyStyle.VND_TEXT) "VNĐ" else "₫",
                        color = colors.secondaryText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (rawDigits.isNotEmpty()) {
                        IconButton(
                            onClick = { onRawDigitsChange("") },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Xóa số tiền",
                                tint = colors.secondaryText,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            },
            supportingText = if (parsed > 0L) {
                {
                    Text(
                        text = MoneyFormatter.formatAmount(parsed, currencyStyle),
                        color = accentColor,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            } else null,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = accentColor,
                unfocusedBorderColor = colors.divider,
                focusedLabelColor = accentColor,
                unfocusedLabelColor = colors.secondaryText,
                focusedTextColor = colors.primaryText,
                unfocusedTextColor = colors.primaryText
            ),
            modifier = Modifier.fillMaxWidth()
        )

        val smartSuggestions = remember(rawDigits, showQuickChips) {
            if (showQuickChips) MoneyFormatter.smartAmountSuggestions(rawDigits) else emptyList()
        }

        if (showQuickChips || extraQuickChip != null) {
            Spacer(modifier = Modifier.height(6.dp))
            val quickValues = listOf(
                30_000L to "30k",
                50_000L to "50k",
                100_000L to "100k",
                200_000L to "200k",
                500_000L to "500k",
                1_000_000L to "1tr",
                5_000_000L to "5tr"
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (extraQuickChip != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = accentColor.copy(alpha = 0.18f),
                        border = BorderStroke(0.8.dp, accentColor.copy(alpha = 0.6f)),
                        modifier = Modifier.clickable { extraQuickChip.second() }
                    ) {
                        Text(
                            text = extraQuickChip.first,
                            color = accentColor,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
                if (smartSuggestions.isNotEmpty()) {
                    smartSuggestions.forEach { (value, labelText) ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = accentColor.copy(alpha = 0.16f),
                            border = BorderStroke(0.9.dp, accentColor.copy(alpha = 0.7f)),
                            modifier = Modifier.clickable {
                                onRawDigitsChange(value.toString())
                            }
                        ) {
                            Text(
                                text = labelText,
                                color = colors.primaryText,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                } else if (showQuickChips) {
                    quickValues.forEach { (value, text) ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = colors.elevatedCardBg,
                            border = BorderStroke(0.7.dp, colors.divider),
                            modifier = Modifier.clickable {
                                val current = rawDigits.toLongOrNull() ?: 0L
                                onRawDigitsChange((current + value).toString())
                            }
                        ) {
                            Text(
                                text = "+$text",
                                color = colors.primaryText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CategoryAvatar(
    iconName: String,
    colorHex: Long,
    sizeDp: Int = 38
) {
    val tint = Color(colorHex)
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = CategoryIcons.resolve(iconName),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size((sizeDp * 0.54f).dp)
        )
    }
}

@Composable
fun EmptyStateBox(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    val colors = LocalMyMoneyColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 28.dp, horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .background(colors.elevatedCardBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.secondaryText,
                modifier = Modifier.size(28.dp)
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = title,
            color = colors.primaryText,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = subtitle,
            color = colors.secondaryText,
            fontSize = 13.sp
        )
    }
}

fun Modifier.onHorizontalSwipe(
    thresholdPx: Float = 80f,
    onSwipeLeft: () -> Unit,
    onSwipeRight: () -> Unit
): Modifier = pointerInput(thresholdPx) {
    var totalDrag = 0f
    detectHorizontalDragGestures(
        onDragStart = { totalDrag = 0f },
        onHorizontalDrag = { _, dragAmount -> totalDrag += dragAmount },
        onDragEnd = {
            if (totalDrag <= -thresholdPx) {
                onSwipeLeft()
            } else if (totalDrag >= thresholdPx) {
                onSwipeRight()
            }
            totalDrag = 0f
        },
        onDragCancel = { totalDrag = 0f }
    )
}

