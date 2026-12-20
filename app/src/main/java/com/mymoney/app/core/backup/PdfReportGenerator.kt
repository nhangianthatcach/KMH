package com.mymoney.app.core.backup

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.mymoney.app.core.util.DateUtils
import com.mymoney.app.core.util.MoneyFormatter
import com.mymoney.app.data.local.MyMoneyDatabase
import com.mymoney.app.domain.calculator.FinancialCalculator
import com.mymoney.app.domain.model.TransactionType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.YearMonth

class PdfReportGenerator(
    private val context: Context,
    private val db: MyMoneyDatabase
) {
    suspend fun exportPdfReportToUri(uri: Uri, yearMonth: YearMonth): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val wallets = db.walletDao().getAllWalletsOnce().map { it.toDomain() }
            val categories = db.categoryDao().getAllOnce().map { it.toDomain() }
            val categoryMap = categories.associateBy { it.id }
            val allTx = db.transactionDao().getAllOnce().map { it.toDomain() }.filter { !it.isDeleted }
            val start = yearMonth.atDay(1).toEpochDay()
            val end = yearMonth.atEndOfMonth().toEpochDay()
            val monthTx = allTx.filter { it.dateEpochDay in start..end }.sortedByDescending { it.dateEpochDay }

            val totalBalance = FinancialCalculator.computeTotalSystemBalance(wallets, allTx)
            val overview = FinancialCalculator.computeFinancialOverview(monthTx, totalBalance)
            val expenseStats = FinancialCalculator.computeCategoryStats(monthTx, categories, TransactionType.EXPENSE)

            val doc = PdfDocument()
            var pageNum = 1
            var pageInfo = PdfDocument.PageInfo.Builder(595, 842, pageNum).create()
            var page = doc.startPage(pageInfo)
            var canvas = page.canvas

            val titlePaint = Paint().apply {
                color = Color.parseColor("#0F172A")
                textSize = 20f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val sectionPaint = Paint().apply {
                color = Color.parseColor("#2866D9")
                textSize = 14f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val bodyPaint = Paint().apply {
                color = Color.parseColor("#1E293B")
                textSize = 11f
            }
            val mutedPaint = Paint().apply {
                color = Color.parseColor("#64748B")
                textSize = 10f
            }
            val linePaint = Paint().apply {
                color = Color.parseColor("#CBD5E1")
                strokeWidth = 1f
            }

            var y = 48f
            canvas.drawText("BÁO CÁO TÀI CHÍNH MYMONEY", 40f, y, titlePaint)
            y += 20f
            canvas.drawText("Kỳ báo cáo: ${DateUtils.formatVietnameseMonthYear(yearMonth)} • Xuất ngày ${DateUtils.formatDate(DateUtils.todayEpochDay())}", 40f, y, mutedPaint)
            y += 14f
            canvas.drawLine(40f, y, 555f, y, linePaint)
            y += 24f

            canvas.drawText("1. TỔNG QUAN TÀI CHÍNH", 40f, y, sectionPaint)
            y += 20f
            val summaryLines = listOf(
                "Tổng thu thực nhận: ${MoneyFormatter.formatAmount(overview.actualIncome)}",
                "Tổng chi tiêu: ${MoneyFormatter.formatAmount(overview.totalExpense)}",
                "Chênh lệch thu chi: ${MoneyFormatter.formatSigned(overview.netDifference)}",
                "Khoản thu chưa nhận: ${MoneyFormatter.formatAmount(overview.unpaidIncome)}",
                "Tổng số dư hiện tại: ${MoneyFormatter.formatAmount(overview.totalCurrentBalance)}",
                "Tỷ lệ tiết kiệm: ${overview.savingsRatePercent}%"
            )
            for (line in summaryLines) {
                canvas.drawText(line, 48f, y, bodyPaint)
                y += 18f
            }

            y += 10f
            canvas.drawText("2. CHI TIÊU THEO DANH MỤC", 40f, y, sectionPaint)
            y += 20f
            if (expenseStats.isEmpty()) {
                canvas.drawText("Chưa có khoản chi trong tháng này.", 48f, y, mutedPaint)
                y += 18f
            } else {
                for (stat in expenseStats.take(10)) {
                    canvas.drawText(
                        "• ${stat.categoryName}: ${MoneyFormatter.formatAmount(stat.totalAmount)} (${stat.percentage}% - ${stat.transactionCount} GD)",
                        48f,
                        y,
                        bodyPaint
                    )
                    y += 17f
                }
            }

            y += 12f
            canvas.drawText("3. CHI TIẾT GIAO DỊCH (${monthTx.size})", 40f, y, sectionPaint)
            y += 20f
            for (tx in monthTx) {
                if (y > 790f) {
                    doc.finishPage(page)
                    pageNum++
                    pageInfo = PdfDocument.PageInfo.Builder(595, 842, pageNum).create()
                    page = doc.startPage(pageInfo)
                    canvas = page.canvas
                    y = 48f
                }
                val dateStr = DateUtils.formatDate(tx.dateEpochDay)
                val typeStr = if (tx.type == TransactionType.INCOME) "[THU]" else "[CHI]"
                val catStr = tx.categoryId?.let { categoryMap[it]?.name } ?: "Khác"
                val amountStr = MoneyFormatter.formatSigned(tx.actualAmount, isIncome = tx.type == TransactionType.INCOME)
                val lineText = "$dateStr  $typeStr  ${tx.title.take(26)} ($catStr)  $amountStr"
                canvas.drawText(lineText, 44f, y, bodyPaint)
                y += 16f
            }

            doc.finishPage(page)
            context.contentResolver.openOutputStream(uri)?.use { out ->
                doc.writeTo(out)
                out.flush()
            } ?: throw IllegalStateException("Không thể mở file PDF để ghi")
            doc.close()
        }
    }
}
