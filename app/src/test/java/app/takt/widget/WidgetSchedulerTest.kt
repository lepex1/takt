package app.takt.widget

import app.takt.Lesson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.ZonedDateTime

class WidgetSchedulerTest {
    private val lessons = listOf(
        Lesson(start = "09:00", end = "09:40"),
        Lesson(start = "10:00", end = "10:40"),
        Lesson(start = "14:00", end = "14:40")
    )

    @Test
    fun updatesEveryMinuteOnlyDuringTheCountdownLessonOrBreak() {
        assertEquals(480, WidgetScheduler.nextUpdateMinute(lessons, 0))
        assertEquals(481, WidgetScheduler.nextUpdateMinute(lessons, 480))
        assertEquals(541, WidgetScheduler.nextUpdateMinute(lessons, 540))
        assertEquals(581, WidgetScheduler.nextUpdateMinute(lessons, 580))
        assertEquals(780, WidgetScheduler.nextUpdateMinute(lessons, 640))
    }

    @Test
    fun leavesTheRestOfTheDayToTheMidnightAlarm() {
        assertEquals(880, WidgetScheduler.nextUpdateMinute(lessons, 879))
        assertNull(WidgetScheduler.nextUpdateMinute(lessons, 880))
        assertNull(WidgetScheduler.nextUpdateMinute(emptyList(), 540))
    }

    @Test
    fun datesTakePriorityOverCountdowns() {
        val time = ZonedDateTime.parse("2026-12-31T00:01:00Z")

        assertEquals(time.toInstant(), WidgetScheduler.nextAlarmTime(time, true, lessons))
        assertEquals(
            Instant.parse("2027-01-01T00:00:00Z"),
            WidgetScheduler.nextAlarmTime(time, false, null)
        )
    }

    @Test
    fun schedulesFromTheRenderedMinuteAtLessonEnd() {
        val renderedAt = ZonedDateTime.parse("2026-12-31T14:39:59Z")

        assertEquals(
            Instant.parse("2026-12-31T14:40:00Z"),
            WidgetScheduler.nextAlarmTime(renderedAt, false, lessons)
        )
    }
}
