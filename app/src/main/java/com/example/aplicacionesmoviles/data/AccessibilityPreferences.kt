package com.example.aplicacionesmoviles.data

import android.app.UiModeManager
import android.content.Context
import android.os.Build
import androidx.appcompat.app.AppCompatDelegate

/** Device-local visual preferences, independent of account identity. */
object AccessibilityPreferences {
    private const val FILE = "visual_preferences"
    fun theme(context: Context): String = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        .getString("theme", "SYSTEM").orEmpty().takeIf { it in listOf("SYSTEM", "LIGHT", "DARK") } ?: "SYSTEM"
    fun text(context: Context): String = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        .getString("text", "SYSTEM").orEmpty().takeIf { it in listOf("SYSTEM", "LARGE", "LARGER") } ?: "SYSTEM"
    fun multiplier(context: Context): Float = when (text(context)) { "LARGE" -> 1.15f; "LARGER" -> 1.30f; else -> 1f }
    fun mode(context: Context): Int = when (theme(context)) {
        "LIGHT" -> AppCompatDelegate.MODE_NIGHT_NO
        "DARK" -> AppCompatDelegate.MODE_NIGHT_YES
        else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
    }
    fun save(context: Context, theme: String, text: String) {
        require(theme in listOf("SYSTEM", "LIGHT", "DARK") && text in listOf("SYSTEM", "LARGE", "LARGER"))
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString("theme", theme).putString("text", text).apply()
    }
    fun applyTheme(context: Context) {
        val chosen = theme(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(UiModeManager::class.java)
            manager?.setApplicationNightMode(
                when (chosen) {
                    "LIGHT" -> UiModeManager.MODE_NIGHT_NO
                    "DARK" -> UiModeManager.MODE_NIGHT_YES
                    else -> UiModeManager.MODE_NIGHT_AUTO
                }
            )
        }
        AppCompatDelegate.setDefaultNightMode(mode(context))
    }
}
