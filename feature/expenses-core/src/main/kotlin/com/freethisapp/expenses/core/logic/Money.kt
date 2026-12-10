package com.freethisapp.expenses.core.logic

import com.freethisapp.expenses.core.model.Paise
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale

object Money {

    /** "1234.5" or "1,234.50" to paise. Returns null for anything that is not a positive amount. */
    fun parse(text: String): Paise? {
        val clean = text.replace(",", "").replace("₹", "").trim()
        if (clean.isEmpty()) return null
        val value = clean.toBigDecimalOrNull() ?: return null
        if (value.signum() < 0 || value.scale() > 2) return null
        return value.movePointRight(2).setScale(0, RoundingMode.UNNECESSARY).longValueExact()
    }

    /** ₹1,23,456 or ₹1,23,456.50 (paise only when non-zero). */
    fun format(paise: Paise, symbol: Boolean = true): String {
        val negative = paise < 0
        val abs = kotlin.math.abs(paise)
        val rupees = group(abs / 100)
        val fraction = abs % 100
        val text = if (fraction == 0L) rupees else rupees + "." + fraction.toString().padStart(2, '0')
        return (if (negative) "−" else "") + (if (symbol) "₹" else "") + text
    }

    /** Indian digit grouping: 1234567 -> "12,34,567". Done by hand so every device agrees. */
    private fun group(value: Long): String {
        val digits = value.toString()
        if (digits.length <= 3) return digits
        val head = digits.dropLast(3)
        val pairs = head.reversed().chunked(2).joinToString(",").reversed()
        return pairs + "," + digits.takeLast(3)
    }

    /** Plain text for an edit field, e.g. 123450 -> "1234.5". */
    fun toInput(paise: Paise): String =
        BigDecimal.valueOf(paise).movePointLeft(2).stripTrailingZeros().toPlainString()

    /** Compact form for charts: ₹950, ₹1.2K, ₹3.4L, ₹1.1Cr. */
    fun compact(paise: Paise): String {
        val rupees = paise / 100.0
        val abs = kotlin.math.abs(rupees)
        val sign = if (rupees < 0) "−" else ""
        return sign + "₹" + when {
            abs >= 1_00_00_000 -> trim(abs / 1_00_00_000) + "Cr"
            abs >= 1_00_000 -> trim(abs / 1_00_000) + "L"
            abs >= 1_000 -> trim(abs / 1_000) + "K"
            else -> abs.toLong().toString()
        }
    }

    private fun trim(v: Double): String {
        val s = String.format(Locale.US, "%.1f", v)
        return if (s.endsWith(".0")) s.dropLast(2) else s
    }
}
