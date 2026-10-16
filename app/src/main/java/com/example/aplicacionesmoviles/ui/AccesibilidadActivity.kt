package com.example.aplicacionesmoviles.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.RadioGroup
import android.widget.TextView
import androidx.appcompat.app.AppCompatDelegate
import com.example.aplicacionesmoviles.R
import com.example.aplicacionesmoviles.data.AccessibilityPreferences
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar

class AccesibilidadActivity : BaseActivity() {
    private lateinit var theme: RadioGroup
    private lateinit var text: RadioGroup
    private fun themeChoice() = when (theme.checkedRadioButtonId) { R.id.accThemeLight -> "LIGHT"; R.id.accThemeDark -> "DARK"; else -> "SYSTEM" }
    private fun textChoice() = when (text.checkedRadioButtonId) { R.id.accTextLarge -> "LARGE"; R.id.accTextLarger -> "LARGER"; else -> "SYSTEM" }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_accesibilidad)
        theme = findViewById(R.id.accTheme)
        text = findViewById(R.id.accText)
        showChoices(savedInstanceState?.getString("themeDraft") ?: AccessibilityPreferences.theme(this),
            savedInstanceState?.getString("textDraft") ?: AccessibilityPreferences.text(this))
        findViewById<View>(R.id.btnVolverAccesibilidad).setOnClickListener { finish() }
        theme.setOnCheckedChangeListener { _, _ -> updateStatus() }
        text.setOnCheckedChangeListener { _, _ -> updateStatus() }
        findViewById<View>(R.id.btnGuardarAccesibilidad).setOnClickListener { save(themeChoice(),textChoice()) }
        findViewById<View>(R.id.accReset).setOnClickListener {
            MaterialAlertDialogBuilder(this).setTitle(R.string.acc_reset_title).setMessage(R.string.acc_reset_body)
                .setPositiveButton(R.string.acc_reset) { _, _ -> showChoices("SYSTEM","SYSTEM"); save("SYSTEM","SYSTEM") }
                .setNegativeButton(R.string.reports_cancel,null).show()
        }
        findViewById<View>(R.id.accSystemSettings).setOnClickListener {
            try { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
            catch (_: ActivityNotFoundException) { Snackbar.make(findViewById(android.R.id.content),R.string.acc_system_unavailable,Snackbar.LENGTH_LONG).show() }
        }
        updateStatus()
    }
    private fun showChoices(mode: String,size: String) {
        theme.check(when (mode) { "LIGHT" -> R.id.accThemeLight; "DARK" -> R.id.accThemeDark; else -> R.id.accThemeSystem })
        text.check(when (size) { "LARGE" -> R.id.accTextLarge; "LARGER" -> R.id.accTextLarger; else -> R.id.accTextSystem })
    }
    private fun updateStatus() {
        val pending = themeChoice() != AccessibilityPreferences.theme(this) || textChoice() != AccessibilityPreferences.text(this)
        findViewById<View>(R.id.btnGuardarAccesibilidad).isEnabled = pending
        findViewById<TextView>(R.id.accStatus).text = when {
            pending -> getString(R.string.acc_pending)
            intent.getBooleanExtra("preferencesSaved",false) -> getString(R.string.acc_saved)
            else -> ""
        }
    }
    private fun save(mode: String,size: String) {
        AccessibilityPreferences.save(this,mode,size)
        intent.putExtra("preferencesSaved",true)
        updateStatus()
        AppCompatDelegate.setDefaultNightMode(AccessibilityPreferences.mode(this))
        // A theme change may already have scheduled recreation; otherwise refresh the font resources.
        window.decorView.post { if (!isChangingConfigurations) refreshTextPreferences() }
    }
    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("themeDraft",themeChoice()); outState.putString("textDraft",textChoice())
        super.onSaveInstanceState(outState)
    }
}
