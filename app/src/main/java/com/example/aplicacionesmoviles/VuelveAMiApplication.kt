package com.example.aplicacionesmoviles

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import com.example.aplicacionesmoviles.data.AccessibilityPreferences

class VuelveAMiApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AppCompatDelegate.setDefaultNightMode(AccessibilityPreferences.mode(this))
    }
}
