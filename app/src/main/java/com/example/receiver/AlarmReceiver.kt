package com.example.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.data.AppDatabase
import com.example.service.AlarmScheduler
import com.example.service.AlarmService
import com.example.ui.mission.AlarmMissionActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        Log.d(TAG, "AlarmReceiver onReceive action: ${intent.action}")

        if (intent.action == AlarmScheduler.ACTION_TURN_OFF_ENTIRE_ALARM) {
            val chainId = intent.getLongExtra(AlarmScheduler.EXTRA_CHAIN_ID, -1L)
            AlarmService.stopAlarm(context)
            AlarmService.dismissTurnOffNotification(context)

            if (chainId != -1L) {
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        AlarmScheduler.cancelChainById(context, chainId)
                        AppDatabase.getDatabase(context).alarmDao().setChainEnabled(chainId, false)
                    } catch (e: Exception) {
                        Log.e(TAG, "Failed to turn off entire alarm #$chainId: ${e.message}")
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
            return
        }

        val chainId = intent.getLongExtra(AlarmScheduler.EXTRA_CHAIN_ID, -1L)
        val chainLabel = intent.getStringExtra(AlarmScheduler.EXTRA_CHAIN_LABEL) ?: "IZ Onek Alarm"
        val subIndex = intent.getIntExtra(AlarmScheduler.EXTRA_SUB_INDEX, 1)
        val totalCount = intent.getIntExtra(AlarmScheduler.EXTRA_TOTAL_COUNT, 1)
        val hour = intent.getIntExtra(AlarmScheduler.EXTRA_HOUR, 7)
        val minute = intent.getIntExtra(AlarmScheduler.EXTRA_MINUTE, 0)
        val mathEnabled = intent.getBooleanExtra(AlarmScheduler.EXTRA_MATH_ENABLED, true)
        val mathCount = intent.getIntExtra(AlarmScheduler.EXTRA_MATH_COUNT, 3)
        val mathDifficulty = intent.getStringExtra(AlarmScheduler.EXTRA_MATH_DIFFICULTY) ?: "MEDIUM"
        val vibrate = intent.getBooleanExtra(AlarmScheduler.EXTRA_VIBRATE, true)
        val reminderNote = intent.getStringExtra(AlarmScheduler.EXTRA_REMINDER_NOTE) ?: ""
        val nextAlarmTime = intent.getStringExtra(AlarmScheduler.EXTRA_NEXT_ALARM_TIME) ?: ""

        // 1. Start Alarm Foreground Service (Sound + Vibrator + Sticky Heads-up Notification)
        val serviceIntent = Intent(context, AlarmService::class.java).apply {
            action = AlarmService.ACTION_START_ALARM
            putExtra(AlarmScheduler.EXTRA_CHAIN_ID, chainId)
            putExtra(AlarmScheduler.EXTRA_CHAIN_LABEL, chainLabel)
            putExtra(AlarmScheduler.EXTRA_SUB_INDEX, subIndex)
            putExtra(AlarmScheduler.EXTRA_TOTAL_COUNT, totalCount)
            putExtra(AlarmScheduler.EXTRA_HOUR, hour)
            putExtra(AlarmScheduler.EXTRA_MINUTE, minute)
            putExtra(AlarmScheduler.EXTRA_MATH_ENABLED, mathEnabled)
            putExtra(AlarmScheduler.EXTRA_MATH_COUNT, mathCount)
            putExtra(AlarmScheduler.EXTRA_MATH_DIFFICULTY, mathDifficulty)
            putExtra(AlarmScheduler.EXTRA_VIBRATE, vibrate)
            putExtra(AlarmScheduler.EXTRA_REMINDER_NOTE, reminderNote)
            putExtra(AlarmScheduler.EXTRA_NEXT_ALARM_TIME, nextAlarmTime)
        }

        try {
            ContextCompat.startForegroundService(context, serviceIntent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start foreground service: ${e.message}")
        }

        // 2. Launch AlarmMissionActivity full screen directly
        val activityIntent = Intent(context, AlarmMissionActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(AlarmScheduler.EXTRA_CHAIN_ID, chainId)
            putExtra(AlarmScheduler.EXTRA_CHAIN_LABEL, chainLabel)
            putExtra(AlarmScheduler.EXTRA_SUB_INDEX, subIndex)
            putExtra(AlarmScheduler.EXTRA_TOTAL_COUNT, totalCount)
            putExtra(AlarmScheduler.EXTRA_HOUR, hour)
            putExtra(AlarmScheduler.EXTRA_MINUTE, minute)
            putExtra(AlarmScheduler.EXTRA_MATH_ENABLED, mathEnabled)
            putExtra(AlarmScheduler.EXTRA_MATH_COUNT, mathCount)
            putExtra(AlarmScheduler.EXTRA_MATH_DIFFICULTY, mathDifficulty)
            putExtra(AlarmScheduler.EXTRA_REMINDER_NOTE, reminderNote)
            putExtra(AlarmScheduler.EXTRA_NEXT_ALARM_TIME, nextAlarmTime)
        }

        try {
            context.startActivity(activityIntent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to launch AlarmMissionActivity: ${e.message}")
        }
    }

    companion object {
        private const val TAG = "AlarmReceiver"
    }
}
