package com.example.aplicacionesmoviles.ui

import android.content.Context
import com.example.aplicacionesmoviles.R
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.TimeUnit

internal fun reportStatusLabel(status: String): Int = when (status) {
    "ACTIVA" -> R.string.reports_active
    "RETIRADA" -> R.string.reports_withdrawn
    "RECUPERADA" -> R.string.reports_recovered_state
    else -> R.string.reports_draft
}

internal fun reportDate(date: String) = date.split('-').reversed().joinToString("/")

internal fun reportRelativeTime(context: Context, createdAt: String?, fallbackDate: String): String {
    if (!createdAt.isNullOrBlank()) {
        val parsed = runCatching {
            SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US)
                .parse(createdAt.replace(Regex("""\.\d+"""), ""))
        }.getOrNull()
        if (parsed != null) {
            val diffMs = (System.currentTimeMillis() - parsed.time).coerceAtLeast(0L)
            val hours = TimeUnit.MILLISECONDS.toHours(diffMs)
            val days = TimeUnit.MILLISECONDS.toDays(diffMs)
            return when {
                hours < 1L -> context.getString(R.string.detail_time_just_now)
                hours < 24L -> context.getString(R.string.detail_time_hours, hours)
                days == 1L -> context.getString(R.string.detail_time_yesterday)
                days < 30L -> context.getString(R.string.detail_time_days, days)
                else -> reportDate(fallbackDate)
            }
        }
    }
    return reportDate(fallbackDate)
}
