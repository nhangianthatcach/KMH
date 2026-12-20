package com.mymoney.app.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mymoney.app.core.theme.LocalMyMoneyColors
import com.mymoney.app.core.util.CurrencyStyle
import com.mymoney.app.core.util.MoneyFormatter
import com.mymoney.app.domain.model.BalanceTrendPoint
import com.mymoney.app.domain.model.CategoryStat
import com.mymoney.app.domain.model.MonthlyBarPoint
import kotlin.math.max

/**
 * 1. Biểu đồ thu và chi theo tháng (Grouped Bar Chart)
 */
@Composable
fun MonthlyIncomeExpenseBarChart(
    points: List<MonthlyBarPoint>,
    modifier: Modifier = Modifier
) {
    val colors = LocalMyMoneyColors.current
    if (points.isEmpty()) return
    val maxVal = max(1L, points.maxOf { max(it.income, it.expense) })

    Column(modifier = modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            LegendDot(color = colors.incomeGreen, label = "Thu thực nhận")
            LegendDot(color = colors.expenseRed, label = "Tổng chi")
        }
        Spacer(modifier = Modifier.height(12.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
        ) {
            val groupWidth = size.width / points.size
            val barWidth = (groupWidth * 0.28f).coerceAtMost(24f)
            val gap = 6f
            val baseLine = size.height - 8f
            val chartHeight = size.height - 16f

            // Subtle baseline
            drawLine(
                color = colors.divider,
                start = Offset(0f, baseLine),
                end = Offset(size.width, baseLine),
                strokeWidth = 1.5f
            )

            points.forEachIndexed { idx, p ->
                val centerX = groupWidth * idx + groupWidth / 2f
                val incHeight = (p.income.toFloat() / maxVal.toFloat()) * chartHeight
                val expHeight = (p.expense.toFloat() / maxVal.toFloat()) * chartHeight

                if (incHeight > 0f) {
                    drawRoundRect(
                        color = colors.incomeGreen,
                        topLeft = Offset(centerX - barWidth - gap / 2f, baseLine - incHeight),
                        size = Size(barWidth, incHeight),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                }
                if (expHeight > 0f) {
                    drawRoundRect(
                        color = colors.expenseRed,
                        topLeft = Offset(centerX + gap / 2f, baseLine - expHeight),
                        size = Size(barWidth, expHeight),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            points.forEach { p ->
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(p.label, color = colors.secondaryText, fontSize = 11.sp)
                    if (p.income > 0L) {
                        Text(
                            "+${MoneyFormatter.formatCompact(p.income)}",
                            color = colors.incomeGreen,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                    if (p.expense > 0L) {
                        Text(
                            "-${MoneyFormatter.formatCompact(p.expense)}",
                            color = colors.expenseRed,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

/**
 * 2. Biểu đồ chi tiêu theo danh mục (Donut Chart + Clickable Category Breakdown)
 */
@Composable
fun CategoryDonutChart(
    stats: List<CategoryStat>,
    currencyStyle: CurrencyStyle,
    onCategoryClick: (CategoryStat) -> Unit,
    modifier: Modifier = Modifier,
    centerLabel: String = "Tổng chi",
    emptyMessage: String = "Chưa có dữ liệu chi tiêu theo danh mục"
) {
    val colors = LocalMyMoneyColors.current
    val total = stats.sumOf { it.totalAmount }

    if (stats.isEmpty() || total <= 0L) {
        Text(emptyMessage, color = colors.secondaryText, fontSize = 13.sp)
        return
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(132.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = 26f
                var startAngle = -90f
                stats.forEach { stat ->
                    val sweep = (stat.totalAmount.toFloat() / total.toFloat()) * 360f
                    drawArc(
                        color = Color(stat.colorHex),
                        startAngle = startAngle,
                        sweepAngle = (sweep - 2f).coerceAtLeast(1f),
                        useCenter = false,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                    )
                    startAngle += sweep
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(centerLabel, color = colors.secondaryText, fontSize = 10.sp)
                Text(
                    text = MoneyFormatter.formatCompact(total),
                    color = colors.primaryText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            stats.forEach { stat ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onCategoryClick(stat) }
                        .padding(vertical = 4.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(Color(stat.colorHex))
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stat.categoryName,
                        color = colors.primaryText,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${stat.percentage}%",
                        color = colors.secondaryText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = MoneyFormatter.formatCompact(stat.totalAmount),
                        color = colors.primaryText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

/**
 * 3. Biểu đồ biến động số dư (Line + Area Chart)
 */
@Composable
fun BalanceTrendLineChart(
    points: List<BalanceTrendPoint>,
    modifier: Modifier = Modifier
) {
    val colors = LocalMyMoneyColors.current
    if (points.size < 2) {
        Text("Cần ít nhất 2 mốc ngày để vẽ biểu đồ biến động số dư", color = colors.secondaryText, fontSize = 13.sp)
        return
    }
    val minBal = points.minOf { it.balance }
    val maxBal = points.maxOf { it.balance }
    val span = (maxBal - minBal).coerceAtLeast(1L)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Thấp nhất: ${MoneyFormatter.formatCompact(minBal)}", color = colors.secondaryText, fontSize = 11.sp)
            Text("Cao nhất: ${MoneyFormatter.formatCompact(maxBal)}", color = colors.primaryAccent, fontSize = 11.sp)
        }
        Spacer(modifier = Modifier.height(8.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
        ) {
            val stepX = size.width / (points.size - 1).coerceAtLeast(1)
            val usableH = size.height - 16f
            val linePath = Path()
            val fillPath = Path()

            points.forEachIndexed { i, pt ->
                val x = i * stepX
                val normalized = (pt.balance - minBal).toFloat() / span.toFloat()
                val y = size.height - 8f - (normalized * usableH)
                if (i == 0) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, size.height)
                    fillPath.lineTo(x, y)
                } else {
                    linePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
            }
            fillPath.lineTo(size.width, size.height)
            fillPath.close()

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(colors.primaryAccent.copy(alpha = 0.35f), Color.Transparent)
                )
            )
            drawPath(
                path = linePath,
                color = colors.primaryAccent,
                style = Stroke(width = 4f, cap = StrokeCap.Round)
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(points.first().label, color = colors.secondaryText, fontSize = 11.sp)
            Text(points[points.size / 2].label, color = colors.secondaryText, fontSize = 11.sp)
            Text(points.last().label, color = colors.secondaryText, fontSize = 11.sp)
        }
    }
}

/**
 * 4. Biểu đồ so sánh chênh lệch giữa các tháng (Month-over-Month Net Comparison)
 */
@Composable
fun MonthlyNetComparisonChart(
    points: List<MonthlyBarPoint>,
    modifier: Modifier = Modifier
) {
    val colors = LocalMyMoneyColors.current
    if (points.isEmpty()) return
    val nets = points.map { it.income - it.expense }
    val maxAbs = max(1L, nets.maxOf { kotlin.math.abs(it) })

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(130.dp)
        ) {
            val midY = size.height / 2f
            val halfH = (size.height / 2f) - 10f
            val slotW = size.width / points.size
            val barW = (slotW * 0.42f).coerceAtMost(32f)

            drawLine(
                color = colors.divider,
                start = Offset(0f, midY),
                end = Offset(size.width, midY),
                strokeWidth = 1.5f
            )

            nets.forEachIndexed { idx, net ->
                val centerX = slotW * idx + slotW / 2f
                val h = (kotlin.math.abs(net).toFloat() / maxAbs.toFloat()) * halfH
                if (h > 0f) {
                    val isPos = net >= 0L
                    drawRoundRect(
                        color = if (isPos) colors.incomeGreen else colors.expenseRed,
                        topLeft = Offset(centerX - barW / 2f, if (isPos) midY - h else midY),
                        size = Size(barW, h),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            points.forEach { p ->
                val net = p.income - p.expense
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(p.label, color = colors.secondaryText, fontSize = 11.sp)
                    Text(
                        MoneyFormatter.formatCompact(net),
                        color = if (net >= 0L) colors.incomeGreen else colors.expenseRed,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

/**
 * 5. Biểu đồ xu hướng tài chính (Dual-Line Trend Chart: Income vs Expense)
 */
@Composable
fun FinancialTrendDualLineChart(
    points: List<MonthlyBarPoint>,
    modifier: Modifier = Modifier
) {
    val colors = LocalMyMoneyColors.current
    if (points.size < 2) return
    val maxVal = max(1L, points.maxOf { max(it.income, it.expense) })

    Column(modifier = modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            LegendDot(color = colors.incomeGreen, label = "Xu hướng thu")
            LegendDot(color = colors.expenseRed, label = "Xu hướng chi")
        }
        Spacer(modifier = Modifier.height(10.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(130.dp)
        ) {
            val stepX = size.width / (points.size - 1).coerceAtLeast(1)
            val usableH = size.height - 18f
            val incPath = Path()
            val expPath = Path()

            points.forEachIndexed { idx, p ->
                val x = idx * stepX
                val incY = size.height - 8f - (p.income.toFloat() / maxVal.toFloat()) * usableH
                val expY = size.height - 8f - (p.expense.toFloat() / maxVal.toFloat()) * usableH
                if (idx == 0) {
                    incPath.moveTo(x, incY)
                    expPath.moveTo(x, expY)
                } else {
                    incPath.lineTo(x, incY)
                    expPath.lineTo(x, expY)
                }
                drawCircle(color = colors.incomeGreen, radius = 5f, center = Offset(x, incY))
                drawCircle(color = colors.expenseRed, radius = 5f, center = Offset(x, expY))
            }
            drawPath(incPath, color = colors.incomeGreen, style = Stroke(width = 3.5f, cap = StrokeCap.Round))
            drawPath(expPath, color = colors.expenseRed, style = Stroke(width = 3.5f, cap = StrokeCap.Round))
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            points.forEach { p ->
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(p.label, color = colors.secondaryText, fontSize = 11.sp)
                    if (p.income > 0L) {
                        Text(
                            "+${MoneyFormatter.formatCompact(p.income)}",
                            color = colors.incomeGreen,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                    if (p.expense > 0L) {
                        Text(
                            "-${MoneyFormatter.formatCompact(p.expense)}",
                            color = colors.expenseRed,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    val colors = LocalMyMoneyColors.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(label, color = colors.secondaryText, fontSize = 12.sp)
    }
}
