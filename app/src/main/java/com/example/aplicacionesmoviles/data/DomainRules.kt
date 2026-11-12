package com.example.aplicacionesmoviles.data

import java.text.SimpleDateFormat
import java.util.Locale

/** Reglas puras compartidas por la interfaz y las pruebas de regresión. */
object SearchFilterRules {
    fun normalize(filters: SearchFilters, catalogs: SearchCatalogs): SearchFilters = filters.copy(
        text = filters.text.trim(),
        category = filters.category.takeIf { id -> catalogs.categories.any { it.id == id } }.orEmpty(),
        station = filters.station.takeIf { id -> catalogs.stations.any { it.id == id } }.orEmpty(),
        type = filters.type.takeIf { it == "PERDIDO" || it == "ENCONTRADO" }.orEmpty(),
    )
}

object ReportFilterRules {
    fun validScope(scope: String) = scope in setOf("COMUNIDAD", "MIAS")
    fun validType(type: String) = type in setOf("TODOS", "PERDIDO", "ENCONTRADO")
    fun validStatus(scope: String, status: String) =
        status in setOf("ACTIVA", "RECUPERADA", "RETIRADA") && (status != "RETIRADA" || scope == "MIAS")
}

enum class EditValidationError { TITLE, DESCRIPTION, OPTIONS, DATE }

object PublicationEditRules {
    fun validate(
        title: String,
        description: String,
        category: String,
        station: String,
        validCategories: Set<String>,
        validStations: Set<String>,
        date: String,
        today: String,
    ): EditValidationError? {
        if (title.trim().length !in 3..100) return EditValidationError.TITLE
        if (description.trim().length !in 10..1500) return EditValidationError.DESCRIPTION
        if (category !in validCategories || station !in validStations) return EditValidationError.OPTIONS
        val formatter = SimpleDateFormat("yyyy-MM-dd",Locale.US).apply { isLenient = false }
        val parsed = runCatching { formatter.parse(date) }.getOrNull()
        val now = runCatching { formatter.parse(today) }.getOrNull()
        if (parsed == null || now == null || parsed.after(now)) return EditValidationError.DATE
        return null
    }
}

object MessageRules {
    fun normalized(text: String): String? = text.trim().takeIf { it.length in 1..500 }
    fun canSend(conversation: Conversation?) = conversation?.status == "ACTIVA" && !conversation.blocked
}

object MatchRules {
    private fun date(value: String) = runCatching {
        SimpleDateFormat("yyyy-MM-dd",Locale.US).apply { isLenient = false }.parse(value)
    }.getOrNull()
    fun withinFiveDays(first: String, second: String): Boolean {
        val a = date(first) ?: return false
        val b = date(second) ?: return false
        return kotlin.math.abs(a.time - b.time) <= 5L * 24 * 60 * 60 * 1000
    }
    fun reviewDates(sourceType: String, sourceDate: String, candidateDate: String): Boolean {
        val source = date(sourceDate) ?: return true
        val candidate = date(candidateDate) ?: return true
        if (!withinFiveDays(sourceDate, candidateDate)) return true
        return if (sourceType == "PERDIDO") candidate.before(source) else source.before(candidate)
    }
}

object ReportStateRules {
    fun canRecover(item: ReportDetail?, currentUid: String?) =
        item != null && currentUid != null && item.author == currentUid && item.status == "ACTIVA"
}
