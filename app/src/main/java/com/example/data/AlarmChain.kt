package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.Locale

@Entity(tableName = "alarm_chains")
data class AlarmChain(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val label: String = "Alarm",
    val startHour: Int = 7,
    val startMinute: Int = 0,
    val intervalMinutes: Int = 5,
    val alarmCount: Int = 5,
    val isEnabled: Boolean = true,
    val repeatDays: String = "SAT,SUN,MON,TUE,WED,THU,FRI",
    val isMathDismissalEnabled: Boolean = true,
    val mathProblemCount: Int = 3,
    val mathDifficulty: String = "MEDIUM", // EASY, MEDIUM, HARD
    val vibrate: Boolean = true,
    val reminderNote: String = "",
    val createdTimestamp: Long = System.currentTimeMillis()
) {
    /**
     * Calculates [alarmCount] sequential sub-alarms starting from [startHour]:[startMinute]
     * spaced by [intervalMinutes] minutes, wrapping cleanly past midnight.
     */
    fun calculateSubAlarms(): List<SubAlarm> {
        val count = alarmCount.coerceIn(1, 30)
        val step = intervalMinutes.coerceAtLeast(1)
        val startTotalMin = startHour * 60 + startMinute
        val list = mutableListOf<SubAlarm>()

        for (i in 0 until count) {
            val totalMins = startTotalMin + i * step
            val normMins = ((totalMins % (24 * 60)) + (24 * 60)) % (24 * 60)
            val h = normMins / 60
            val m = normMins % 60
            list.add(
                SubAlarm(
                    chainId = id,
                    chainLabel = label,
                    index = i + 1,
                    totalCount = count,
                    hour = h,
                    minute = m
                )
            )
        }
        return list
    }

    val lastAlarmHour: Int
        get() {
            val count = alarmCount.coerceIn(1, 30)
            val step = intervalMinutes.coerceAtLeast(1)
            val totalMins = startHour * 60 + startMinute + (count - 1) * step
            val normMins = ((totalMins % (24 * 60)) + (24 * 60)) % (24 * 60)
            return normMins / 60
        }

    val lastAlarmMinute: Int
        get() {
            val count = alarmCount.coerceIn(1, 30)
            val step = intervalMinutes.coerceAtLeast(1)
            val totalMins = startHour * 60 + startMinute + (count - 1) * step
            val normMins = ((totalMins % (24 * 60)) + (24 * 60)) % (24 * 60)
            return normMins % 60
        }

    val startTimeFormatted: String
        get() = formatTime(startHour, startMinute)

    val lastAlarmTimeFormatted: String
        get() = formatTime(lastAlarmHour, lastAlarmMinute)

    val repeatDaysSummary: String
        get() {
            val trimmed = repeatDays.trim().uppercase()
            if (trimmed == "ONCE" || trimmed.isEmpty()) return "Once"
            if (trimmed == "EVERYDAY") return "Everyday"
            val orderedDays = listOf("SAT", "SUN", "MON", "TUE", "WED", "THU", "FRI")
            val selectedSet = trimmed.split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toSet()
            if (selectedSet.size >= 7 && orderedDays.all { it in selectedSet }) {
                return "Everyday"
            }
            val displayDays = orderedDays.filter { it in selectedSet }
                .ifEmpty { selectedSet.toList() }
                .map { day -> day.lowercase().replaceFirstChar { it.uppercase() } }
            return displayDays.joinToString(" · ")
        }

    companion object {
        fun formatTime(hour: Int, minute: Int): String {
            val period = if (hour < 12) "AM" else "PM"
            val displayHour = when {
                hour == 0 -> 12
                hour > 12 -> hour - 12
                else -> hour
            }
            return String.format(Locale.getDefault(), "%02d:%02d %s", displayHour, minute, period)
        }
    }
}

data class SubAlarm(
    val chainId: Long,
    val chainLabel: String,
    val index: Int,
    val totalCount: Int,
    val hour: Int,
    val minute: Int
) {
    val timeFormatted: String
        get() = AlarmChain.formatTime(hour, minute)
}
