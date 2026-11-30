package com.example.aplicacionesmoviles

import android.app.Application
import com.example.aplicacionesmoviles.data.AccessibilityPreferences

class VuelveAMiApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AccessibilityPreferences.applyTheme(this)
    }
}
