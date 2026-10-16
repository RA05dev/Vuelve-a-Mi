package com.example.aplicacionesmoviles.ui

import com.example.aplicacionesmoviles.R

internal fun reportStatusLabel(status: String): Int = when (status) {
    "ACTIVA" -> R.string.reports_active
    "RETIRADA" -> R.string.reports_withdrawn
    "RECUPERADA" -> R.string.reports_recovered_state
    else -> R.string.reports_draft
}
internal fun reportDate(date: String) = date.split('-').reversed().joinToString("/")
