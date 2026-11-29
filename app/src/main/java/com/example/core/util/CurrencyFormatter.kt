package com.example.core.util

import java.text.NumberFormat
import java.util.Locale

private val idrFormat: NumberFormat by lazy {
    NumberFormat.getNumberInstance(Locale("id", "ID")).apply {
        maximumFractionDigits = 0
    }
}

fun formatIdr(amount: Long): String {
    return "Rp ${idrFormat.format(amount)}"
}

fun generateSafeDocId(prefix: String): String {
    val cleanPrefix = prefix.lowercase().replace(Regex("[^a-z0-9_\\-]"), "_").take(24)
    val suffix = java.util.UUID.randomUUID().toString().replace("-", "").take(12)
    return "${cleanPrefix}_$suffix"
}

fun formatRating(average: Double): String =
    String.format(Locale.US, "%.1f", average)

fun formatReviewDate(epochSeconds: Long?): String {
    if (epochSeconds == null || epochSeconds <= 0L) return "Baru saja"
    val formatter = java.text.SimpleDateFormat("d MMM yyyy", Locale("id", "ID"))
    return formatter.format(java.util.Date(epochSeconds * 1000L))
}
