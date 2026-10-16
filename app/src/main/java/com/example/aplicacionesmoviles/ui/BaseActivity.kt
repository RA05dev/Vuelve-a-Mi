package com.example.aplicacionesmoviles.ui

import android.content.Context
import android.content.res.Configuration
import androidx.appcompat.app.AppCompatActivity
import com.example.aplicacionesmoviles.data.AccessibilityPreferences

/** Adjust resource scaling, preserving every XML text size and the system font preference. */
open class BaseActivity : AppCompatActivity() {
    private var appliedText = "SYSTEM"
    private var recreationRequested = false
    private var appliedSystemScale = 1f
    override fun attachBaseContext(newBase: Context) {
        appliedText = AccessibilityPreferences.text(newBase)
        appliedSystemScale = newBase.resources.configuration.fontScale
        val multiplier = AccessibilityPreferences.multiplier(newBase)
        val context = if (multiplier == 1f) newBase else {
            val fontOverride = Configuration().apply {
                fontScale = appliedSystemScale * multiplier
            }
            newBase.createConfigurationContext(fontOverride)
        }
        super.attachBaseContext(context)
    }
    override fun onResume() {
        super.onResume()
        refreshTextPreferences()
    }
    protected fun refreshTextPreferences() {
        // A screen underneath preferences may still hold resources for the previous size.
        val systemScale = applicationContext.resources.configuration.fontScale
        val changed = appliedText != AccessibilityPreferences.text(this) || kotlin.math.abs(appliedSystemScale - systemScale) > 0.001f
        if (!recreationRequested && !isFinishing && !isDestroyed && changed) {
            recreationRequested = true
            recreate()
        }
    }
}
