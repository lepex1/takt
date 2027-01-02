package app.takt

import app.takt.ui.LessonTimes
import app.takt.ui.matchingLessons
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LessonEditorTest {
    @Test
    fun ranksAndDeduplicatesSuggestionsWithinTheSameLessonType() {
        val current = Lesson(id = "current", subject = "Математика")
        val suggested = current.copy(id = "other", short = "Матем.", room = "101")
        val applied = Lesson(id = "applied", subject = "Прикладная математика")
        val entries = listOf(
            applied,
            current,
            suggested,
            suggested.copy(id = "duplicate", subject = "МАТЕМАТИКА"),
            suggested.copy(id = "tutor", tutor = true)
        )

        assertEquals(listOf(suggested, applied), matchingLessons(entries, " МАТ ", false, current))
        assertEquals(emptyList<Lesson>(), matchingLessons(entries, "", false, null))
    }

    @Test
    fun movesEndWithStartUntilEndIsEditedAndNeverWrapsPastMidnight() {
        val times = LessonTimes("08:30", "09:10")

        assertEquals("10:10", times.withStart("09:30")?.end)
        assertEquals("09:25", times.withManualEnd("09:25").withStart("08:45")?.end)
        assertEquals("23:59", times.withStart("23:19")?.end)
        assertNull(times.withStart("23:20"))
    }
}
