package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.CombinedVibration
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.receiver.AlarmReceiver
import com.example.ui.mission.AlarmMissionActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AlarmService : Service() {

    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null) {
            stopSelf()
            return START_NOT_STICKY
        }

        val action = intent.action ?: ACTION_START_ALARM
        Log.d(TAG, "AlarmService onStartCommand action: $action")

        if (action == ACTION_STOP_ALARM) {
            stopAlarmInternal()
            return START_NOT_STICKY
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
        val shouldVibrate = intent.getBooleanExtra(AlarmScheduler.EXTRA_VIBRATE, true)
        val reminderNote = intent.getStringExtra(AlarmScheduler.EXTRA_REMINDER_NOTE) ?: ""
        val nextAlarmTime = intent.getStringExtra(AlarmScheduler.EXTRA_NEXT_ALARM_TIME) ?: ""

        // Full screen intent for AlarmMissionActivity
        val fullScreenIntent = Intent(this, AlarmMissionActivity::class.java).apply {
            this.flags = Intent.FLAG_ACTIVITY_NEW_TASK or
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

        val fullScreenPendingIntent = PendingIntent.getActivity(
            this,
            NOTIFICATION_ID,
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val contentText = if (reminderNote.isNotBlank()) {
            reminderNote
        } else {
            "Solve sum puzzles to dismiss this alarm"
        }

        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("IZ Onek Alarm ($subIndex/$totalCount)")
            .setContentText(contentText)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setSilent(true)
            .setSound(null)
            .setOngoing(true)
            .setAutoCancel(false)
            .setFullScreenIntent(fullScreenPendingIntent, true)
            .setContentIntent(fullScreenPendingIntent)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        startAudioPlayback()
        if (shouldVibrate) {
            startVibration()
        }

        _isRinging.value = true
        return START_NOT_STICKY
    }

    private fun startAudioPlayback() {
        if (mediaPlayer != null) return
        try {
            val preferredUri = com.example.data.AlarmPreferences.getAlarmToneUri(this)
            val fallbackUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)

            val uriToPlay = preferredUri ?: fallbackUri ?: return

            mediaPlayer = MediaPlayer().apply {
                try {
                    setDataSource(this@AlarmService, uriToPlay)
                } catch (_: Exception) {
                    if (fallbackUri != null) {
                        setDataSource(this@AlarmService, fallbackUri)
                    }
                }
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                isLooping = true
                prepare()
                start()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to play alarm tone: ${e.message}")
        }
    }

    private fun startVibration() {
        try {
            val pattern = longArrayOf(0, 700, 300, 700, 300)
            @Suppress("DEPRECATION")
            vibrator = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val effect = VibrationEffect.createWaveform(pattern, 0)
                vibrator?.vibrate(effect)
            } else {
                vibrator?.vibrate(pattern, 0)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Vibration failed: ${e.message}")
        }
    }

    private fun stopAlarmInternal() {
        try {
            mediaPlayer?.stop()
            mediaPlayer?.release()
            mediaPlayer = null
        } catch (e: Exception) {
            Log.e(TAG, "Error stopping media player: ${e.message}")
        }

        try {
            vibrator?.cancel()
            vibrator = null
        } catch (e: Exception) {
            Log.e(TAG, "Error stopping vibrator: ${e.message}")
        }

        _isRinging.value = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        stopAlarmInternal()
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            // Remove legacy channel that had notification sound enabled alongside MediaPlayer
            manager.deleteNotificationChannel(LEGACY_CHANNEL_ID)

            val channel = NotificationChannel(
                CHANNEL_ID,
                "IZ Onek Alarm High-Priority Alarms",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Full-screen alerts for IZ Onek Alarm"
                enableVibration(false)
                setSound(null, null)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setBypassDnd(true)
            }
            manager.createNotificationChannel(channel)
        }
    }

    companion object {
        private const val TAG = "AlarmService"
        private const val LEGACY_CHANNEL_ID = "chimechain_alarm_channel_v1"
        const val CHANNEL_ID = "onek_alarm_silent_channel_v2"
        const val WAKEUP_CHANNEL_ID = "onek_alarm_wakeup_channel_v1"
        const val NOTIFICATION_ID = 40401
        const val WAKEUP_NOTIFICATION_ID = 40402

        const val ACTION_START_ALARM = "com.example.chimechain.ACTION_START_ALARM"
        const val ACTION_STOP_ALARM = "com.example.chimechain.ACTION_STOP_ALARM"

        private val _isRinging = MutableStateFlow(false)
        val isRinging: StateFlow<Boolean> = _isRinging.asStateFlow()

        fun stopAlarm(context: Context) {
            try {
                context.stopService(Intent(context, AlarmService::class.java))
            } catch (e: Exception) {
                Log.e(TAG, "Error stopping AlarmService: ${e.message}")
            }
            _isRinging.value = false
        }

        fun showTurnOffEntireAlarmNotification(
            context: Context,
            chainId: Long,
            subIndex: Int,
            totalCount: Int,
            nextAlarmTime: String
        ) {
            if (chainId == -1L || subIndex >= totalCount) return
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val wakeupChannel = NotificationChannel(
                    WAKEUP_CHANNEL_ID,
                    "Wake-Up Alarm Controls",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Quick control to turn off remaining alarms after waking up"
                    setSound(null, null)
                    enableVibration(false)
                }
                manager.createNotificationChannel(wakeupChannel)
            }

            val turnOffIntent = Intent(context, AlarmReceiver::class.java).apply {
                action = AlarmScheduler.ACTION_TURN_OFF_ENTIRE_ALARM
                putExtra(AlarmScheduler.EXTRA_CHAIN_ID, chainId)
            }
            val turnOffPendingIntent = PendingIntent.getBroadcast(
                context,
                (chainId % 10000).toInt() + 80000,
                turnOffIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val openAppIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openAppPendingIntent = PendingIntent.getActivity(
                context,
                80001,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val title = if (nextAlarmTime.isNotBlank()) {
                "Awake? Next alarm at $nextAlarmTime"
            } else {
                "Awake? Remaining alarms active"
            }
            val remaining = totalCount - subIndex
            val body = "$remaining ${if (remaining == 1) "alarm" else "alarms"} still scheduled. Turn off the entire alarm if you're up."

            val notification = NotificationCompat.Builder(context, WAKEUP_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setSilent(true)
                .setAutoCancel(true)
                .setContentIntent(openAppPendingIntent)
                .addAction(
                    0,
                    "Turn Off Entire Alarm",
                    turnOffPendingIntent
                )
                .build()

            manager.notify(WAKEUP_NOTIFICATION_ID, notification)
        }

        fun dismissTurnOffNotification(context: Context) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.cancel(WAKEUP_NOTIFICATION_ID)
        }
    }
}
