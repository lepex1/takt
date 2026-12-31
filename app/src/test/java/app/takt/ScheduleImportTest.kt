package app.takt

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ScheduleImportTest {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Test
    fun rejectsMissingScheduleShape() {
        assertThrows(Exception::class.java) { parseScheduleImport("{}", json) }
        assertThrows(Exception::class.java) { parseScheduleImport("""{"profiles":[{}]}""", json) }
    }

    @Test
    fun rejectsInvalidLessonInsteadOfDroppingOrDefaultingIt() {
        val invalidLessons = listOf(
            """{"subject":"Math"}""",
            """{"subject":" ","start":"09:00","end":"10:00"}""",
            """{"subject":"Math","start":"25:00","end":"10:00"}""",
            """{"subject":"Math","start":"09:00","end":"08:00"}"""
        )
        for (lesson in invalidLessons) {
            assertThrows(Exception::class.java) { parseScheduleImport(currentWithLessons(lesson), json) }
            val legacy = """{"schedule":[{"id":"monday","lessons":[$lesson]}]}"""
            assertThrows(Exception::class.java) { parseScheduleImport(legacy, json) }
        }
    }

    @Test
    fun acceptsCurrentExportIncludingEmptyProfile() {
        val lesson = Lesson(id = "math", subject = "Math", start = "09:00", end = "10:00")
        val full = emptyProfile("School").withDay(1, listOf(lesson))
        val empty = emptyProfile("Empty")
        val data = ScheduleData(activeProfileId = empty.id, profiles = listOf(full, empty))
        val exported = json.encodeToString(ScheduleData.serializer(), data)

        assertEquals(data, parseScheduleImport(exported, json))
        assertTrue(parseScheduleImport("""{"profiles":[{"days":[]}]}""", json)
            .activeProfile().days.all { it.lessons.isEmpty() })
    }

    @Test
    fun assignsDistinctIdsToBlankIdsAndRejectsDuplicateExplicitIds() {
        val lesson = """{"subject":"Math","start":"09:00","end":"10:00"}"""
        val explicit = lesson.replace("{", """{"id":"duplicate",""")
        val imported = parseScheduleImport(currentWithLessons("$lesson,$lesson"), json)
        val ids = imported.activeProfile().lessonsFor(1).map { it.id }

        assertTrue(ids.all { it.isNotBlank() })
        assertEquals(2, ids.toSet().size)
        assertThrows(Exception::class.java) { parseScheduleImport(currentWithLessons("$explicit,$explicit"), json) }
    }

    @Test
    fun acceptsLegacySchedule() {
        val legacy = """
            {"schedule":[
                {"id":"monday","lessons":[{"subject":"Физика","start":"09:00","end":"09:40"}]},
                {"id":"tuesday","lessons":[]}
            ]}
        """.trimIndent()
        val imported = parseScheduleImport(legacy, json)
        val profile = imported.activeProfile()
        val lesson = profile.lessonsFor(1).single()

        assertEquals(1, imported.profiles.size)
        assertEquals("Физика", lesson.subject)
        assertEquals(lesson.subject, lesson.short)
        assertTrue(profile.lessonsFor(2).isEmpty())
    }

    private fun currentWithLessons(lessons: String) =
        """{"profiles":[{"days":[{"dayOfWeek":1,"lessons":[$lessons]}]}]}"""
}
