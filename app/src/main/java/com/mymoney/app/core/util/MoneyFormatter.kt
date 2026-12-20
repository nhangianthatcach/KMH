package com.mymoney.app.core.util

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs

enum class CurrencyStyle {
    VND_TEXT,   // 150.000 VNĐ
    VND_SYMBOL  // 150.000 ₫
}

object MoneyFormatter {
    private val viSymbols = DecimalFormatSymbols(Locale.forLanguageTag("vi-VN")).apply {
        groupingSeparator = '.'
        decimalSeparator = ','
    }

    private fun newDecimalFormat(): DecimalFormat = DecimalFormat("#,##0", viSymbols)

    fun formatAmount(amount: Long, style: CurrencyStyle = CurrencyStyle.VND_TEXT): String {
        val formatted = newDecimalFormat().format(amount)
        return when (style) {
            CurrencyStyle.VND_TEXT -> "$formatted VNĐ"
            CurrencyStyle.VND_SYMBOL -> "$formatted ₫"
        }
    }

    fun formatPlain(amount: Long): String = newDecimalFormat().format(amount)

    fun formatSigned(amount: Long, isIncome: Boolean? = null, style: CurrencyStyle = CurrencyStyle.VND_TEXT): String {
        val sign = when {
            isIncome == true -> "+"
            isIncome == false -> "-"
            amount > 0L -> "+"
            amount < 0L -> "-"
            else -> ""
        }
        return "$sign${formatAmount(abs(amount), style)}"
    }

    /**
     * Compact display for tight spaces (calendar pills, chart axis labels).
     */
    fun formatCompact(amount: Long): String {
        val absVal = abs(amount)
        val sign = if (amount < 0) "-" else ""
        return when {
            absVal >= 1_000_000_000L -> {
                val b = absVal / 100_000_000L
                if (b % 10L == 0L) "$sign${b / 10L}tỷ" else "$sign${b / 10L},${b % 10L}tỷ"
            }
            absVal >= 1_000_000L -> {
                val m = absVal / 100_000L
                if (m % 10L == 0L) "$sign${m / 10L}tr" else "$sign${m / 10L},${m % 10L}tr"
            }
            absVal >= 1_000L -> {
                val k = absVal / 1_000L
                "$sign${k}k"
            }
            else -> "$sign$absVal"
        }
    }

    fun parseDigits(input: String): Long? {
        val digits = input.filter { it.isDigit() }
        if (digits.isEmpty()) return null
        return digits.toLongOrNull()
    }

    /**
     * Generates Vietnamese shorthand suggestions while typing short prefixes:
     * e.g. "2" -> [20k, 200k, 2tr, 20tr]; "18" -> [18k, 180k, 1tr8, 18tr].
     */
    fun smartAmountSuggestions(rawDigits: String): List<Pair<Long, String>> {
        val digits = rawDigits.filter { it.isDigit() }.trimStart('0')
        if (digits.isEmpty() || digits.length > 4) return emptyList()
        val base = digits.toLongOrNull() ?: return emptyList()
        if (base <= 0L) return emptyList()

        return listOf(1_000L, 10_000L, 100_000L, 1_000_000L)
            .map { base * it }
            .filter { it in 10_000L..200_000_000L }
            .map { amount -> amount to formatSuggestionLabel(amount) }
    }

    fun formatSuggestionLabel(amount: Long): String {
        return when {
            amount >= 1_000_000L -> {
                val millions = amount / 1_000_000L
                val remainder = amount % 1_000_000L
                val hundredK = remainder / 100_000L
                when {
                    remainder == 0L -> "${millions}tr"
                    remainder % 100_000L == 0L -> "${millions}tr${hundredK}"
                    else -> formatCompact(amount)
                }
            }
            amount >= 1_000L -> "${amount / 1_000L}k"
            else -> amount.toString()
        }
    }
}
