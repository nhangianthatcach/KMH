package com.mymoney.app.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mymoney.app.core.theme.LocalMyMoneyColors
import com.mymoney.app.core.util.DateUtils
import com.mymoney.app.core.util.MoneyFormatter
import com.mymoney.app.domain.model.TransactionRecord
import com.mymoney.app.domain.model.TransactionType

/**
 * Lịch sử các việc / khoản đã ghi. Được cung cấp ở màn hình Lịch và Chờ tiền để các biểu mẫu
 * gợi ý tên việc (tự điền giờ, tiền, nguồn tiền, danh mục) và gợi ý khung giờ hay dùng.
 */
val LocalJobHistory = staticCompositionLocalOf<List<TransactionRecord>> { emptyList() }

object JobSuggestions {
    private val DEFAULT_RANGES = listOf(
        8 * 60 to 12 * 60,
        13 * 60 to 17 * 60,
        8 * 60 to 17 * 60,
        18 * 60 to 22 * 60,
        19 * 60 to 22 * 60
    )

    /**
     * Gợi ý theo tên: mỗi tên chỉ lấy lần ghi gần nhất. Ô trống -> hiện các việc hay dùng nhất.
     * Gõ chữ -> ưu tiên tên bắt đầu bằng chữ đó, sau đó đến tên chứa chữ đó.
     */
    fun byName(
        history: List<TransactionRecord>,
        type: TransactionType,
        query: String,
        limit: Int = 6
    ): List<TransactionRecord> {
        val q = query.trim().lowercase()
        val groups = history
            .filter { it.type == type && !it.isDeleted && it.title.isNotBlank() }
            .groupBy { it.title.trim().lowercase() }

        data class Candidate(val latest: TransactionRecord, val count: Int, val startsWith: Boolean)

        return groups.entries
            .filter { (key, _) -> q.isEmpty() || (key.contains(q) && key != q) }
            .map { (key, list) ->
                val latest = list.maxWithOrNull(
                    compareBy<TransactionRecord>({ it.dateEpochDay }, { it.createdAtMillis })
                )!!
                Candidate(latest, list.size, q.isNotEmpty() && key.startsWith(q))
            }
            .sortedWith(
                compareByDescending<Candidate> { it.startsWith }
                    .thenByDescending { it.count }
                    .thenByDescending { it.latest.dateEpochDay }
            )
            .take(limit)
            .map { it.latest }
    }

    /** Các khung giờ dùng nhiều nhất, bù thêm khung giờ phổ biến nếu chưa đủ. */
    fun recentRanges(history: List<TransactionRecord>, limit: Int = 5): List<Pair<Int, Int>> {
        val used = history
            .filter { it.startTimeMinutes != null && it.endTimeMinutes != null && it.endTimeMinutes >= it.startTimeMinutes }
            .groupingBy { it.startTimeMinutes!! to it.endTimeMinutes!! }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .map { it.key }
            .take(4)
            .toMutableList()
        DEFAULT_RANGES.forEach { r ->
            if (used.size < limit && r !in used) used.add(r)
        }
        return used
    }

    /** Thời lượng (phút) hay gặp nhất trong lịch sử; mặc định 2 giờ nếu chưa có dữ liệu. */
    fun defaultDuration(history: List<TransactionRecord>): Int {
        val mode = history
            .filter { it.startTimeMinutes != null && it.endTimeMinutes != null && it.endTimeMinutes > it.startTimeMinutes }
            .groupingBy { it.endTimeMinutes!! - it.startTimeMinutes!! }
            .eachCount()
            .maxByOrNull { it.value }
            ?.key
        return mode ?: 120
    }
}

fun formatDurationLabel(minutes: Int): String {
    val h = minutes / 60
    val m = minutes % 60
    return when {
        h == 0 -> "$m phút"
        m == 0 -> "$h giờ"
        else -> "$h giờ $m"
    }
}

/** Hàng chip gợi ý tên việc: chạm một lần để tự điền giờ, tiền, nguồn tiền, danh mục của lần gần nhất. */
@Composable
fun NameSuggestionRow(
    suggestions: List<TransactionRecord>,
    isQueryBlank: Boolean,
    accent: Color,
    onPick: (TransactionRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalMyMoneyColors.current
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = if (isQueryBlank) "Hay dùng — chạm để điền nhanh" else "Gợi ý từ lần trước",
            color = colors.secondaryText,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            suggestions.forEach { tx ->
                val meta = buildString {
                    val time = DateUtils.formatTimeRange(tx.startTimeMinutes, tx.endTimeMinutes)
                    if (time.isNotBlank()) append(time)
                    val amount = (tx.expectedAmount ?: tx.actualAmount).takeIf { it > 0L }
                    if (amount != null) {
                        if (isNotEmpty()) append(" • ")
                        append(MoneyFormatter.formatCompact(amount))
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = accent.copy(alpha = 0.12f),
                    border = BorderStroke(0.8.dp, accent.copy(alpha = 0.55f)),
                    modifier = Modifier.clickable { onPick(tx) }
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)) {
                        Text(
                            text = tx.title,
                            color = colors.primaryText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 180.dp)
                        )
                        if (meta.isNotBlank()) {
                            Text(
                                text = meta,
                                color = colors.secondaryText,
                                fontSize = 10.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Nút nhỏ "Nhận đủ" 1 chạm đặt trên thẻ việc chưa nhận. */
@Composable
fun QuickReceiveButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalMyMoneyColors.current
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = colors.incomeGreen.copy(alpha = 0.16f),
        border = BorderStroke(0.8.dp, colors.incomeGreen.copy(alpha = 0.7f)),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = colors.incomeGreen,
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
                text = label,
                color = colors.incomeGreen,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}
