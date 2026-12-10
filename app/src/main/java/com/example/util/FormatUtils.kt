package com.example.util

import com.example.data.LetterCode
import com.google.firebase.Timestamp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val localeId = Locale("in", "ID")

fun formatRupiah(amount: Long): String {
    val formatter = NumberFormat.getNumberInstance(localeId)
    val prefix = if (amount < 0) "-Rp " else "Rp "
    return prefix + formatter.format(kotlin.math.abs(amount))
}

fun formatTimestampShort(ts: Timestamp?): String {
    val date = ts?.toDate() ?: Date()
    return SimpleDateFormat("dd MMM yyyy, HH:mm", localeId).format(date)
}

fun todayIndoDate(): String {
    return SimpleDateFormat("dd MMMM yyyy", localeId).format(Date())
}

fun todayShortDate(): String {
    return SimpleDateFormat("dd MMM yyyy", localeId).format(Date())
}

fun monthToRoman(monthOneBased: Int): String = when (monthOneBased) {
    1 -> "I"
    2 -> "II"
    3 -> "III"
    4 -> "IV"
    5 -> "V"
    6 -> "VI"
    7 -> "VII"
    8 -> "VIII"
    9 -> "IX"
    10 -> "X"
    11 -> "XI"
    12 -> "XII"
    else -> "I"
}

fun buildSystematicLetterNumber(code: LetterCode, sequence: Long): String {
    val cal = Calendar.getInstance()
    val roman = monthToRoman(cal.get(Calendar.MONTH) + 1)
    val year = cal.get(Calendar.YEAR)
    val padded = sequence.coerceAtLeast(1L).toString().padStart(3, '0')
    return "$padded/${code.code}/HISBAN-LIRBOYO/$roman/$year"
}
