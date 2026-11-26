package com.penny.app.domain.util

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs

/**
 * Strict integer-paise INR formatting and parsing utilities.
 * Never uses Double/Float for monetary storage or arithmetic.
 */
object MoneyUtils {

    fun parseRupeesToPaise(input: String): Long? {
        val cleaned = input
            .replace("₹", "")
            .replace("INR", "", ignoreCase = true)
            .replace("Rs.", "", ignoreCase = true)
            .replace("Rs", "", ignoreCase = true)
            .replace(",", "")
            .trim()
        if (cleaned.isEmpty()) return null
        return try {
            val bd = BigDecimal(cleaned)
            bd.multiply(BigDecimal(100))
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact()
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Formats integer paise in Indian numbering system: e.g. 12345678 -> "₹1,23,456.78".
     */
    fun formatInr(paise: Long, includePaise: Boolean = true, showSign: Boolean = false): String {
        val isNegative = paise < 0
        val absPaise = abs(paise)
        val rupees = absPaise / 100L
        val remPaise = absPaise % 100L
        val formattedRupees = formatIndianGrouping(rupees)
        val signPrefix = when {
            isNegative -> "-"
            showSign && paise > 0 -> "+"
            else -> ""
        }
        return if (includePaise && remPaise > 0L) {
            "$signPrefix₹$formattedRupees.${remPaise.toString().padStart(2, '0')}"
        } else if (includePaise) {
            "$signPrefix₹$formattedRupees.00"
        } else {
            "$signPrefix₹$formattedRupees"
        }
    }

    /**
     * Compact INR format for floating bubble: e.g. ₹420, ₹1.2k, ₹12.4k.
     */
    fun formatCompactInr(paise: Long): String {
        val isNegative = paise < 0
        val absRupees = abs(paise) / 100L
        val sign = if (isNegative) "-" else ""
        return when {
            absRupees >= 100_000L -> {
                val lakhs = absRupees / 100_000.0
                "${sign}₹${String.format(java.util.Locale.US, "%.1fL", lakhs)}"
            }
            absRupees >= 10_000L -> {
                val k = absRupees / 1_000.0
                "${sign}₹${String.format(java.util.Locale.US, "%.1fk", k)}"
            }
            else -> "${sign}₹${formatIndianGrouping(absRupees)}"
        }
    }

    fun formatIndianGrouping(rupees: Long): String {
        val s = rupees.toString()
        if (s.length <= 3) return s
        val lastThree = s.takeLast(3)
        val rest = s.dropLast(3)
        val groupedRest = rest.reversed().chunked(2).joinToString(",").reversed()
        return "$groupedRest,$lastThree"
    }
}
