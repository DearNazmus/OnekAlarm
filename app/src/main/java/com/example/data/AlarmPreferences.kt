package com.example.data

import android.content.Context
import android.media.RingtoneManager
import android.net.Uri

object AlarmPreferences {
    private const val PREFS_NAME = "onek_alarm_prefs"
    private const val KEY_TONE_URI = "alarm_tone_uri"
    private const val KEY_TONE_TITLE = "alarm_tone_title"
    private const val KEY_SEEDED_DEFAULT = "has_seeded_default_alarm"
    private const val KEY_SCHEDULED_REQUEST_CODES = "scheduled_request_codes"
    private const val KEY_CLEANED_ORPHANS_V4 = "cleaned_orphan_alarms_v4"

    fun getAlarmToneUri(context: Context): Uri? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved = prefs.getString(KEY_TONE_URI, null)
        return if (!saved.isNullOrBlank()) {
            Uri.parse(saved)
        } else {
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        }
    }

    fun getAlarmToneTitle(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedTitle = prefs.getString(KEY_TONE_TITLE, null)
        if (!savedTitle.isNullOrBlank()) {
            return savedTitle
        }
        return try {
            val uri = getAlarmToneUri(context)
            if (uri != null) {
                RingtoneManager.getRingtone(context, uri)?.getTitle(context) ?: "Default Alarm Tone"
            } else {
                "Default Alarm Tone"
            }
        } catch (_: Exception) {
            "Default Alarm Tone"
        }
    }

    fun setAlarmTone(context: Context, uri: Uri?, title: String?) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().apply {
            if (uri != null) {
                putString(KEY_TONE_URI, uri.toString())
                putString(KEY_TONE_TITLE, title?.takeIf { it.isNotBlank() } ?: "Custom Alarm Tone")
            } else {
                remove(KEY_TONE_URI)
                remove(KEY_TONE_TITLE)
            }
            apply()
        }
    }

    fun hasSeededDefault(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_SEEDED_DEFAULT, false)
    }

    fun markSeededDefault(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_SEEDED_DEFAULT, true).apply()
    }

    fun getScheduledRequestCodes(context: Context): Set<Int> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getStringSet(KEY_SCHEDULED_REQUEST_CODES, emptySet())
            ?.mapNotNull { it.toIntOrNull() }
            ?.toSet()
            ?: emptySet()
    }

    fun setScheduledRequestCodes(context: Context, codes: Set<Int>) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putStringSet(KEY_SCHEDULED_REQUEST_CODES, codes.map { it.toString() }.toSet())
            .apply()
    }

    fun hasCleanedLegacyOrphans(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_CLEANED_ORPHANS_V4, false)
    }

    fun markCleanedLegacyOrphans(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_CLEANED_ORPHANS_V4, true).apply()
    }
}
