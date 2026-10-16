package com.example.aplicacionesmoviles.ui

import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

internal fun messageTime(raw: String): String = runCatching {
    val source = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX",Locale.US)
    val date = source.parse(raw.replace(Regex("""\.\d+"""),"")) ?: return@runCatching raw
    SimpleDateFormat("dd/MM/yyyy HH:mm",Locale.getDefault()).apply { timeZone = TimeZone.getTimeZone("America/Lima") }.format(date)
}.getOrDefault(raw)
