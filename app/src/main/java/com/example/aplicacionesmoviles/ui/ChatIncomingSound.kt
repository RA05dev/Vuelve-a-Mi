package com.example.aplicacionesmoviles.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.Ringtone
import android.media.RingtoneManager

/** A local cue only; never posts a notification or changes the phone's audio settings. */
class ChatIncomingSound(private val context: Context) {
    private var tone: Ringtone? = null
    fun play() {
        try {
            val audio = context.getSystemService(AudioManager::class.java) ?: return
            if (audio.ringerMode != AudioManager.RINGER_MODE_NORMAL ||
                audio.getStreamVolume(AudioManager.STREAM_NOTIFICATION) == 0) return
            val uri = RingtoneManager.getActualDefaultRingtoneUri(context,RingtoneManager.TYPE_NOTIFICATION) ?: return
            stop()
            tone = RingtoneManager.getRingtone(context,uri)?.apply {
                audioAttributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
                play()
            }
        } catch (_: Exception) { /* Audio failure must not interrupt messaging. */ }
    }
    fun stop() {
        try { tone?.stop() } catch (_: Exception) { /* Best-effort cleanup. */ }
        tone = null
    }
}
