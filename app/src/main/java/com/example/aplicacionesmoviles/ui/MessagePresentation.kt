package com.example.aplicacionesmoviles.ui

import android.content.Context
import com.example.aplicacionesmoviles.R
import com.example.aplicacionesmoviles.data.Conversation
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private val limaZone: TimeZone = TimeZone.getTimeZone("America/Lima")
private val spanishPeru: Locale = Locale("es", "PE")

private fun parseMessageDate(raw: String): Date? = runCatching {
    val source = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US)
    source.parse(raw.replace(Regex("""\.\d+"""), ""))
}.getOrNull()

internal fun messageTime(raw: String): String {
    val date = parseMessageDate(raw) ?: return raw
    return SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).apply { timeZone = limaZone }.format(date)
}

internal fun messageClockTime(raw: String): String {
    val date = parseMessageDate(raw) ?: return raw
    return SimpleDateFormat("HH:mm", Locale.getDefault()).apply { timeZone = limaZone }.format(date)
}

internal fun messageShortDate(raw: String): String {
    val date = parseMessageDate(raw) ?: return raw
    val now = Calendar.getInstance(limaZone)
    val target = Calendar.getInstance(limaZone).apply { time = date }
    val sameDay = now.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
        now.get(Calendar.DAY_OF_YEAR) == target.get(Calendar.DAY_OF_YEAR)
    return if (sameDay) {
        SimpleDateFormat("HH:mm", spanishPeru).apply { timeZone = limaZone }.format(date)
    } else {
        SimpleDateFormat("d MMM", spanishPeru).apply { timeZone = limaZone }.format(date).replace(".", "")
    }
}

internal fun messageDayKey(raw: String): String {
    val date = parseMessageDate(raw) ?: return ""
    return SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = limaZone }.format(date)
}

internal fun messageDayLabel(raw: String): String {
    val date = parseMessageDate(raw) ?: return ""
    val now = Calendar.getInstance(limaZone)
    val target = Calendar.getInstance(limaZone).apply { time = date }
    if (now.get(Calendar.YEAR) == target.get(Calendar.YEAR)) {
        val diff = now.get(Calendar.DAY_OF_YEAR) - target.get(Calendar.DAY_OF_YEAR)
        if (diff == 0) return "Hoy"
        if (diff == 1) return "Ayer"
    }
    return SimpleDateFormat("d 'de' MMMM", spanishPeru).apply { timeZone = limaZone }.format(date)
}

internal fun conversationParticipantLabel(context: Context, conversation: Conversation, currentUid: String?): String {
    val otherIsAuthor = conversation.author != currentUid
    if (conversation.otherName.isNotBlank()) {
        return if (otherIsAuthor) {
            context.getString(R.string.messages_participant_author, conversation.otherName)
        } else {
            conversation.otherName
        }
    }
    return context.getString(
        if (otherIsAuthor) R.string.messages_author else R.string.messages_consultant
    )
}
