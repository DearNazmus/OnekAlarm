package com.example.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.example.MainActivity
import com.example.data.AlarmChain
import com.example.data.AlarmPreferences
import com.example.receiver.AlarmReceiver
import java.util.Calendar

object AlarmScheduler {
    private const val TAG = "AlarmScheduler"

    const val ACTION_TRIGGER_ALARM = "com.example.chimechain.ACTION_TRIGGER_ALARM"
    const val ACTION_TURN_OFF_ENTIRE_ALARM = "com.example.chimechain.ACTION_TURN_OFF_ENTIRE_ALARM"

    const val EXTRA_CHAIN_ID = "extra_chain_id"
    const val EXTRA_CHAIN_LABEL = "extra_chain_label"
    const val EXTRA_SUB_INDEX = "extra_sub_index"
    const val EXTRA_TOTAL_COUNT = "extra_total_count"
    const val EXTRA_HOUR = "extra_hour"
    const val EXTRA_MINUTE = "extra_minute"
    const val EXTRA_MATH_ENABLED = "extra_math_enabled"
    const val EXTRA_MATH_COUNT = "extra_math_count"
    const val EXTRA_MATH_DIFFICULTY = "extra_math_difficulty"
    const val EXTRA_VIBRATE = "extra_vibrate"
    const val EXTRA_REMINDER_NOTE = "extra_reminder_note"
    const val EXTRA_NEXT_ALARM_TIME = "extra_next_alarm_time"

    fun getRequestCode(chainId: Long, subIndex: Int): Int {
        // Safe integer hashing for request codes
        return ((chainId % 10000) * 100 + (subIndex % 100)).toInt()
    }

    fun canScheduleExact(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun scheduleChain(context: Context, chain: AlarmChain) {
        if (!chain.isEnabled) {
            cancelChain(context, chain)
            return
        }

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val subAlarms = chain.calculateSubAlarms()
        if (subAlarms.isEmpty()) return

        val now = System.currentTimeMillis()

        // Determine base anchor date for the chain start
        val firstSub = subAlarms.first()

        // Check if the chain should ring today or start tomorrow / next repeat day
        var baseDateCal = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        // If the entire chain for today has already passed, advance baseDate
        val lastSub = subAlarms.last()
        val lastCalToday = Calendar.getInstance().apply {
            timeInMillis = baseDateCal.timeInMillis
            // Account for possible overnight rollover
            if (lastSub.hour < firstSub.hour || (lastSub.hour == firstSub.hour && lastSub.minute < firstSub.minute)) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
            set(Calendar.HOUR_OF_DAY, lastSub.hour)
            set(Calendar.MINUTE, lastSub.minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        if (now >= lastCalToday.timeInMillis) {
            baseDateCal.add(Calendar.DAY_OF_YEAR, 1)
        }

        // Adjust for repeat days if configured
        baseDateCal = findNextMatchingDay(baseDateCal, chain.repeatDays)

        val trackedCodes = AlarmPreferences.getScheduledRequestCodes(context).toMutableSet()

        subAlarms.forEachIndexed { idx, sub ->
            val nextAlarmFormatted = subAlarms.getOrNull(idx + 1)?.timeFormatted ?: ""

            val subCal = Calendar.getInstance().apply {
                timeInMillis = baseDateCal.timeInMillis
                // If sub-alarm hour is less than start hour, it rolls over to next morning (overnight chain)
                if (sub.hour < firstSub.hour || (sub.hour == firstSub.hour && sub.minute < firstSub.minute)) {
                    add(Calendar.DAY_OF_YEAR, 1)
                }
                set(Calendar.HOUR_OF_DAY, sub.hour)
                set(Calendar.MINUTE, sub.minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }

            var triggerTimeMs = subCal.timeInMillis

            // If single-sub trigger already passed right now, advance by 1 day or next cycle
            if (triggerTimeMs <= now) {
                subCal.add(Calendar.DAY_OF_YEAR, 1)
                val adjustedCal = findNextMatchingDay(subCal, chain.repeatDays)
                triggerTimeMs = adjustedCal.timeInMillis
            }

            val requestCode = getRequestCode(chain.id, sub.index)
            trackedCodes.add(requestCode)

            val intent = Intent(context, AlarmReceiver::class.java).apply {
                action = ACTION_TRIGGER_ALARM
                putExtra(EXTRA_CHAIN_ID, chain.id)
                putExtra(EXTRA_CHAIN_LABEL, chain.label)
                putExtra(EXTRA_SUB_INDEX, sub.index)
                putExtra(EXTRA_TOTAL_COUNT, sub.totalCount)
                putExtra(EXTRA_HOUR, sub.hour)
                putExtra(EXTRA_MINUTE, sub.minute)
                putExtra(EXTRA_MATH_ENABLED, chain.isMathDismissalEnabled)
                putExtra(EXTRA_MATH_COUNT, chain.mathProblemCount)
                putExtra(EXTRA_MATH_DIFFICULTY, chain.mathDifficulty)
                putExtra(EXTRA_VIBRATE, chain.vibrate)
                putExtra(EXTRA_REMINDER_NOTE, chain.reminderNote)
                putExtra(EXTRA_NEXT_ALARM_TIME, nextAlarmFormatted)
            }

            val pendingIntent = PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val showIntent = Intent(context, MainActivity::class.java)
            val showPendingIntent = PendingIntent.getActivity(
                context,
                requestCode,
                showIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            try {
                val alarmClockInfo = AlarmManager.AlarmClockInfo(triggerTimeMs, showPendingIntent)
                alarmManager.setAlarmClock(alarmClockInfo, pendingIntent)
                Log.d(TAG, "Scheduled alarm chain #${chain.id} sub ${sub.index}/${sub.totalCount} at $triggerTimeMs")
            } catch (e: SecurityException) {
                Log.e(TAG, "Exact alarm permission denied: ${e.message}")
                // Fallback to inexact / normal set
                alarmManager.set(AlarmManager.RTC_WAKEUP, triggerTimeMs, pendingIntent)
            }
        }
        AlarmPreferences.setScheduledRequestCodes(context, trackedCodes)
    }

    fun cancelChain(context: Context, chain: AlarmChain) {
        cancelChainById(context, chain.id)
    }

    fun cancelChainById(context: Context, chainId: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val trackedCodes = AlarmPreferences.getScheduledRequestCodes(context).toMutableSet()
        // Cancel all potential sub-alarms (up to 120 sub intervals)
        for (i in 1..120) {
            val requestCode = getRequestCode(chainId, i)
            cancelRequestCode(context, alarmManager, requestCode)
            trackedCodes.remove(requestCode)
        }
        AlarmPreferences.setScheduledRequestCodes(context, trackedCodes)
        Log.d(TAG, "Cancelled alarm chain #$chainId")
    }

    /**
     * Cancels all previously tracked (and legacy orphan) alarms in AlarmManager,
     * then schedules only the currently enabled chains in Room.
     */
    fun syncAllChains(context: Context, enabledChains: List<AlarmChain>) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return

        val trackedCodes = AlarmPreferences.getScheduledRequestCodes(context)
        trackedCodes.forEach { code ->
            cancelRequestCode(context, alarmManager, code)
        }

        if (!AlarmPreferences.hasCleanedLegacyOrphans(context)) {
            for (cId in 1L..30L) {
                for (sub in 1..30) {
                    cancelRequestCode(context, alarmManager, getRequestCode(cId, sub))
                }
            }
            AlarmPreferences.markCleanedLegacyOrphans(context)
        }

        AlarmPreferences.setScheduledRequestCodes(context, emptySet())
        enabledChains.forEach { chain ->
            if (chain.isEnabled) {
                scheduleChain(context, chain)
            }
        }
    }

    private fun cancelRequestCode(context: Context, alarmManager: AlarmManager, requestCode: Int) {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_TRIGGER_ALARM
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    private fun findNextMatchingDay(startCal: Calendar, repeatDays: String): Calendar {
        if (repeatDays.isEmpty() || repeatDays == "ONCE" || repeatDays == "EVERYDAY") {
            return startCal
        }
        val allowedDays = repeatDays.split(",").map { it.trim().uppercase() }
        val testCal = startCal.clone() as Calendar

        for (i in 0..7) {
            val dayName = when (testCal.get(Calendar.DAY_OF_WEEK)) {
                Calendar.SUNDAY -> "SUN"
                Calendar.MONDAY -> "MON"
                Calendar.TUESDAY -> "TUE"
                Calendar.WEDNESDAY -> "WED"
                Calendar.THURSDAY -> "THU"
                Calendar.FRIDAY -> "FRI"
                Calendar.SATURDAY -> "SAT"
                else -> ""
            }
            if (allowedDays.contains(dayName)) {
                return testCal
            }
            testCal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return startCal
    }
}
