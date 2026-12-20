package com.mymoney.app.widget

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.*
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.mymoney.app.MainActivity
import com.mymoney.app.MyMoneyApplication
import com.mymoney.app.core.util.DateUtils
import com.mymoney.app.core.util.MoneyFormatter
import com.mymoney.app.domain.model.TransactionType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.YearMonth

class MyMoneyWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val currentMonth = YearMonth.now()
        val (monthlyIncome, monthlyExpense) = withContext(Dispatchers.IO) {
            val app = context.applicationContext as? MyMoneyApplication
            val db = app?.container?.database
            if (db == null) {
                0L to 0L
            } else {
                val start = DateUtils.monthStartEpochDay(currentMonth)
                val end = DateUtils.monthEndEpochDay(currentMonth)
                val active = db.transactionDao().getAllOnce()
                    .filter { !it.isDeleted && it.dateEpochDay in start..end }
                val inc = active.filter { it.type == TransactionType.INCOME.name }.sumOf { it.actualAmount }
                val exp = active.filter { it.type == TransactionType.EXPENSE.name }.sumOf { it.actualAmount }
                inc to exp
            }
        }
        val net = monthlyIncome - monthlyExpense

        provideContent {
            val bgColor = ColorProvider(Color(0xFF080B12))
            val cardColor = ColorProvider(Color(0xFF171F2D))
            val accentColor = ColorProvider(Color(0xFF2866D9))
            val greenColor = ColorProvider(Color(0xFF4ADE80))
            val redColor = ColorProvider(Color(0xFFFB7185))
            val whiteColor = ColorProvider(Color(0xFFFFFFFF))
            val mutedColor = ColorProvider(Color(0xFFAAB4C5))

            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(bgColor)
                    .cornerRadius(16.dp)
                    .padding(12.dp)
                    .clickable(actionStartActivity<MainActivity>())
            ) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "KMH • T${currentMonth.monthValue}/${currentMonth.year}",
                        style = TextStyle(
                            color = whiteColor,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        modifier = GlanceModifier.defaultWeight()
                    )
                    Box(
                        modifier = GlanceModifier
                            .background(accentColor)
                            .cornerRadius(10.dp)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                            .clickable(actionStartActivity<MainActivity>())
                    ) {
                        Text(
                            text = "Mở app",
                            style = TextStyle(
                                color = whiteColor,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        )
                    }
                }

                Spacer(modifier = GlanceModifier.height(10.dp))

                Row(modifier = GlanceModifier.fillMaxWidth()) {
                    Column(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .background(cardColor)
                            .cornerRadius(10.dp)
                            .padding(8.dp)
                    ) {
                        Text("Thu tháng", style = TextStyle(color = mutedColor, fontSize = 10.sp))
                        Spacer(modifier = GlanceModifier.height(2.dp))
                        Text(
                            text = "+${MoneyFormatter.formatCompact(monthlyIncome)}",
                            style = TextStyle(color = greenColor, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        )
                    }
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    Column(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .background(cardColor)
                            .cornerRadius(10.dp)
                            .padding(8.dp)
                    ) {
                        Text("Chi tháng", style = TextStyle(color = mutedColor, fontSize = 10.sp))
                        Spacer(modifier = GlanceModifier.height(2.dp))
                        Text(
                            text = "-${MoneyFormatter.formatCompact(monthlyExpense)}",
                            style = TextStyle(color = redColor, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        )
                    }
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    Column(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .background(cardColor)
                            .cornerRadius(10.dp)
                            .padding(8.dp)
                    ) {
                        Text("Chênh lệch", style = TextStyle(color = mutedColor, fontSize = 10.sp))
                        Spacer(modifier = GlanceModifier.height(2.dp))
                        Text(
                            text = MoneyFormatter.formatCompact(net),
                            style = TextStyle(
                                color = if (net >= 0) greenColor else redColor,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
            }
        }
    }
}

class MyMoneyWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MyMoneyWidget()
}
