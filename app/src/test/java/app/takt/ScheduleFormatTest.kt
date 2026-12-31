package app.takt

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScheduleFormatTest {
    private val morning = Lesson(id = "morning", start = "09:00", end = "10:00")
    private val noon = Lesson(id = "noon", start = "12:00", end = "13:00")

    @Test
    fun nextLessonPrefersTodayAndSkipsLessonsThatHaveStarted() {
        val profile = Profile(days = listOf(DaySchedule(1, listOf(morning, noon)), DaySchedule(2, listOf(morning))))

        assertEquals(UpcomingLesson(morning, 0), ScheduleFormat.nextLesson(profile, 1, 539))
        assertEquals(UpcomingLesson(noon, 0), ScheduleFormat.nextLesson(profile, 1, 540))
    }

    @Test
    fun nextLessonCrossesWeekBoundaryAndChecksSevenDaysAhead() {
        val profile = Profile(days = listOf(DaySchedule(1, listOf(morning)), DaySchedule(3, listOf(noon))))
        val weekly = Profile(days = listOf(DaySchedule(7, listOf(noon))))

        assertEquals(UpcomingLesson(morning, 1), ScheduleFormat.nextLesson(profile, 7, 780))
        assertEquals(UpcomingLesson(noon, 7), ScheduleFormat.nextLesson(weekly, 7, 780))
        assertNull(ScheduleFormat.nextLesson(Profile(), 7, 780))
    }

    @Test
    fun overlappingLessonAllowsAdjacentSlotsButDetectsSharedMinutes() {
        val lessons = listOf(morning)

        assertNull(ScheduleFormat.overlappingLesson(lessons, null, 480, 540))
        assertNull(ScheduleFormat.overlappingLesson(lessons, null, 600, 660))
        assertEquals(morning, ScheduleFormat.overlappingLesson(lessons, null, 539, 541))
        assertEquals(morning, ScheduleFormat.overlappingLesson(lessons, null, 540, 600))
    }

    @Test
    fun overlappingLessonSkipsOnlyTheEditedLesson() {
        val lessons = listOf(morning, noon)

        assertNull(ScheduleFormat.overlappingLesson(lessons, morning.id, 540, 600))
        assertEquals(noon, ScheduleFormat.overlappingLesson(lessons, morning.id, 540, 721))
    }

    @Test
    fun dayMomentIncludesLessonStartButNotEnd() {
        val lessons = listOf(morning)

        assertEquals(DayMoment(-1, 0), ScheduleFormat.dayMoment(lessons, 539))
        assertEquals(DayMoment(0, -1), ScheduleFormat.dayMoment(lessons, 540))
        assertEquals(DayMoment(0, -1), ScheduleFormat.dayMoment(lessons, 599))
        assertEquals(DayMoment(-1, -1), ScheduleFormat.dayMoment(lessons, 600))
    }

    @Test
    fun dayMomentTreatsOnlyGapsUpToSixtyMinutesAsBreaks() {
        val lessons = listOf(morning, noon.copy(start = "11:00"))

        assertEquals(DayMoment(-1, 1, 600, 660), ScheduleFormat.dayMoment(lessons, 600))
        assertEquals(DayMoment(1, -1), ScheduleFormat.dayMoment(lessons, 660))
        assertEquals(DayMoment(-1, 1), ScheduleFormat.dayMoment(listOf(morning, noon.copy(start = "11:01")), 600))
    }
}
