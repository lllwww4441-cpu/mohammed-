package com.example.util

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

object Formatters {
    private val latinSymbols = DecimalFormatSymbols(Locale.US)
    private val intFormat = DecimalFormat("#,##0", latinSymbols)
    private val decFormat = DecimalFormat("#,##0.##", latinSymbols)

    fun money(amount: Double): String {
        val rounded = if (abs(amount - amount.roundToLong()) < 0.005) {
            intFormat.format(amount.roundToLong())
        } else {
            decFormat.format(amount)
        }
        return "$rounded ر.ي"
    }

    fun number(amount: Double): String {
        return if (abs(amount - amount.roundToLong()) < 0.005) {
            intFormat.format(amount.roundToLong())
        } else {
            decFormat.format(amount)
        }
    }

    fun dateTime(millis: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        return sdf.format(Date(millis))
    }

    fun dateOnly(millis: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(Date(millis))
    }

    fun compactDate(millis: Long): String {
        val sdf = SimpleDateFormat("yyyyMMdd", Locale.US)
        return sdf.format(Date(millis))
    }

    fun journalId(seq: Int): String = String.format(Locale.US, "JV-%05d", seq)
    fun ticketId(seq: Int): String = String.format(Locale.US, "REC-2026-%04d", seq)
    fun invoiceId(seq: Int): String = String.format(Locale.US, "INV-%d", seq)
    fun purchaseId(seq: Int): String = String.format(Locale.US, "PUR-%d", seq)
    fun closingId(millis: Long, seq: Int): String =
        String.format(Locale.US, "CLS-%s-%02d", compactDate(millis), seq)
}
