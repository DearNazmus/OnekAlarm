package com.example

import com.example.data.AlarmChain
import com.example.ui.math.MathPuzzleGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun testMathPuzzleGeneratorSumOnlyAcrossAllDifficulties() {
        listOf("EASY", "MEDIUM", "HARD").forEach { diff ->
            repeat(30) {
                val problem = MathPuzzleGenerator.generateProblem(diff)
                assertTrue("Expression should use +: ${problem.expression}", problem.expression.contains("+"))
                assertFalse("Expression should not use -: ${problem.expression}", problem.expression.contains("-"))
                assertFalse("Expression should not use ×: ${problem.expression}", problem.expression.contains("×"))
                val expectedSum = problem.expression.split("+").sumOf { it.trim().toInt() }
                assertEquals("Answer must match exact sum", expectedSum, problem.answer)
            }
        }
    }

    @Test
    fun testSequentialAlarmGenerationByCountAnd5MinInterval() {
        val chain = AlarmChain(
            startHour = 7,
            startMinute = 0,
            intervalMinutes = 5,
            alarmCount = 5
        )
        val subAlarms = chain.calculateSubAlarms()
        assertEquals(5, subAlarms.size)
        assertEquals("07:00 AM", subAlarms.first().timeFormatted)
        assertEquals("07:20 AM", subAlarms.last().timeFormatted)
        assertEquals("07:20 AM", chain.lastAlarmTimeFormatted)
    }

    @Test
    fun testSequentialAlarmGenerationWith3m10m15mAndSingleAlarm() {
        val singleAlarm = AlarmChain(
            startHour = 7,
            startMinute = 0,
            intervalMinutes = 5,
            alarmCount = 1
        )
        assertEquals(1, singleAlarm.calculateSubAlarms().size)
        assertEquals("07:00 AM", singleAlarm.lastAlarmTimeFormatted)

        val chain3m = AlarmChain(
            startHour = 6,
            startMinute = 30,
            intervalMinutes = 3,
            alarmCount = 5
        )
        val subs3m = chain3m.calculateSubAlarms()
        assertEquals(5, subs3m.size)
        assertEquals("06:30 AM", subs3m.first().timeFormatted)
        assertEquals("06:42 AM", subs3m.last().timeFormatted)
        assertEquals("06:42 AM", chain3m.lastAlarmTimeFormatted)

        val chain10m = AlarmChain(
            startHour = 6,
            startMinute = 40,
            intervalMinutes = 10,
            alarmCount = 4
        )
        val subs10m = chain10m.calculateSubAlarms()
        // 6:40, 6:50, 7:00, 7:10
        assertEquals(4, subs10m.size)
        assertEquals("07:10 AM", chain10m.lastAlarmTimeFormatted)

        val chain15m = AlarmChain(
            startHour = 7,
            startMinute = 0,
            intervalMinutes = 15,
            alarmCount = 4
        )
        val subs15m = chain15m.calculateSubAlarms()
        // 7:00, 7:15, 7:30, 7:45
        assertEquals(4, subs15m.size)
        assertEquals("07:45 AM", chain15m.lastAlarmTimeFormatted)
    }

    @Test
    fun testOvernightSpanSubAlarms() {
        val chain = AlarmChain(
            startHour = 23,
            startMinute = 45,
            intervalMinutes = 15,
            alarmCount = 3
        )
        val subs = chain.calculateSubAlarms()
        // 23:45, 00:00, 00:15
        assertEquals(3, subs.size)
        assertEquals("11:45 PM", subs[0].timeFormatted)
        assertEquals("12:00 AM", subs[1].timeFormatted)
        assertEquals("12:15 AM", subs[2].timeFormatted)
        assertEquals("12:15 AM", chain.lastAlarmTimeFormatted)
    }

    @Test
    fun testReminderNotePreservedOnAlarmChain() {
        val chain = AlarmChain(
            startHour = 8,
            startMinute = 30,
            intervalMinutes = 5,
            alarmCount = 3,
            reminderNote = "Take morning medicine"
        )
        assertEquals("Take morning medicine", chain.reminderNote)
        assertEquals("08:30 AM", chain.startTimeFormatted)
        assertEquals("08:40 AM", chain.lastAlarmTimeFormatted)
    }

    @Test
    fun testRepeatDaysSummaryFormatting() {
        val sevenDaysChain = AlarmChain(repeatDays = "SAT,SUN,MON,TUE,WED,THU,FRI")
        assertEquals("Everyday", sevenDaysChain.repeatDaysSummary)

        val everydayKeywordChain = AlarmChain(repeatDays = "EVERYDAY")
        assertEquals("Everyday", everydayKeywordChain.repeatDaysSummary)

        val onceChain = AlarmChain(repeatDays = "ONCE")
        assertEquals("Once", onceChain.repeatDaysSummary)

        val partialChain = AlarmChain(repeatDays = "SAT,SUN,MON")
        assertEquals("Sat · Sun · Mon", partialChain.repeatDaysSummary)
    }
}
