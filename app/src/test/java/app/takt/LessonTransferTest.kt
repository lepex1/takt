package app.takt

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.UUID

class LessonTransferTest {
    private val lesson = Lesson(
        id = "lesson",
        subject = "Mathematics",
        short = "Math",
        room = "101",
        start = "09:00",
        end = "10:00",
        tutor = true
    )
    private val before = lesson.copy(id = "before", start = "08:00", end = "09:00")
    private val after = lesson.copy(id = "after", start = "10:00", end = "11:00")
    private val profile = Profile(id = "profile", name = "School").withDay(1, listOf(lesson))

    @Test
    fun copyPreservesFieldsAndSortsBetweenAdjacentLessons() {
        val source = profile.withDay(2, listOf(after, before))
        val result = source.transferLesson(1, lesson, 2, move = false) as LessonTransferResult.Applied
        val target = result.profile.lessonsFor(2)
        val copied = target[1]

        assertNotEquals(lesson.id, copied.id)
        assertEquals(copied.id, UUID.fromString(copied.id).toString())
        assertEquals(lesson.copy(id = copied.id), copied)
        assertEquals(source.withDay(2, listOf(before, copied, after)), result.profile)
    }

    @Test
    fun moveKeepsIdAndRemovesOnlyTheSourceLesson() {
        val source = profile.withDay(1, listOf(before, lesson))
        val result = source.transferLesson(1, lesson, 2, move = true) as LessonTransferResult.Applied

        assertEquals(source.withDay(1, listOf(before)).withDay(2, listOf(lesson)), result.profile)
        assertEquals(
            LessonTransferResult.Unavailable,
            result.profile.transferLesson(1, lesson, 2, move = true)
        )
    }

    @Test
    fun moveUsesFreshIdWhenTargetAlreadyHasIt() {
        val existing = after.copy(id = lesson.id)
        val source = profile.withDay(2, listOf(existing))
        val result = source.transferLesson(1, lesson, 2, move = true) as LessonTransferResult.Applied
        val moved = result.profile.lessonsFor(2).first()

        assertNotEquals(lesson.id, moved.id)
        assertEquals(moved.id, UUID.fromString(moved.id).toString())
        assertEquals(source.withDay(1, emptyList()).withDay(2, listOf(lesson.copy(id = moved.id), existing)), result.profile)
    }

    @Test
    fun overlappingTargetWithSameIdBlocksCopyAndMoveAndAllowsRetryToAnotherDay() {
        val blocking = lesson.copy(start = "09:59", end = "11:00", tutor = false)
        val source = profile.withDay(2, listOf(blocking))

        assertEquals(LessonTransferResult.Conflict(blocking), source.transferLesson(1, lesson, 2, move = false))
        assertEquals(LessonTransferResult.Conflict(blocking), source.transferLesson(1, lesson, 2, move = true))
        val retry = source.transferLesson(1, lesson, 3, move = true) as LessonTransferResult.Applied
        assertEquals(source.withDay(1, emptyList()).withDay(3, listOf(lesson)), retry.profile)
    }

    @Test
    fun invalidDaysAndMissingOrInvalidSourceAreUnavailable() {
        val unavailable = LessonTransferResult.Unavailable
        assertEquals(unavailable, profile.transferLesson(0, lesson, 2, move = false))
        assertEquals(unavailable, profile.transferLesson(1, lesson, 8, move = false))
        assertEquals(unavailable, profile.transferLesson(1, lesson, 1, move = false))
        assertEquals(unavailable, profile.transferLesson(1, lesson.copy(id = "missing"), 2, move = false))

        for (invalid in listOf(
            lesson.copy(id = ""),
            lesson.copy(subject = ""),
            lesson.copy(start = "invalid"),
            lesson.copy(end = lesson.start)
        )) {
            val source = profile.withDay(1, listOf(invalid))
            assertEquals(unavailable, source.transferLesson(1, invalid, 2, move = false))
        }
    }

    @Test
    fun transferRejectsAnEditedSourceWithTheSameId() {
        val updated = profile.withDay(1, listOf(lesson.copy(room = "102")))

        assertEquals(LessonTransferResult.Unavailable, updated.transferLesson(1, lesson, 2, move = true))
    }

    @Test
    fun undoDeletionPreservesAnIdOrTimeTakenByALaterTransfer() {
        val deleted = profile.withDay(1, listOf(before))

        assertEquals(profile.withDay(1, listOf(before, lesson)), deleted.withRestoredLesson(1, lesson))
        assertNull(deleted.withDay(1, listOf(after.copy(id = lesson.id))).withRestoredLesson(1, lesson))
        assertNull(deleted.withDay(1, listOf(lesson.copy(id = "other"))).withRestoredLesson(1, lesson))
    }
}
