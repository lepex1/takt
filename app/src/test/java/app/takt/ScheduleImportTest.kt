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
    fun roundTripsBellSlotsPerProfileInTimeOrder() {
        val first = BellSlot("08:30", "09:10")
        val second = BellSlot("09:10", "09:50")
        val full = emptyProfile("School").copy(bellSlots = listOf(second, first))
        val empty = emptyProfile("Empty")
        val data = ScheduleData(activeProfileId = empty.id, profiles = listOf(full, empty))
        val exported = json.encodeToString(ScheduleData.serializer(), data)

        assertEquals(
            data.copy(profiles = listOf(full.copy(bellSlots = listOf(first, second)), empty)),
            parseScheduleImport(exported, json)
        )
    }

    @Test
    fun acceptsOldProfilesWithoutBellSlotsInStorageAndImport() {
        val old = """{"profiles":[{"id":"school","name":"School","days":[]}]}"""
        val loaded = json.decodeFromString(ScheduleData.serializer(), old).normalized()

        assertEquals(loaded, parseScheduleImport(old, json))
        assertTrue(loaded.activeProfile().bellSlots.isEmpty())
    }

    @Test
    fun rejectsInvalidBellSlots() {
        val invalidSchedules = listOf(
            """null""",
            """{}""",
            """[{"start":"09:00"}]""",
            """[{"start":900,"end":"10:00"}]""",
            """[{"start":"25:00","end":"10:00"}]""",
            """[{"start":"10:00","end":"09:00"}]""",
            """[{"start":"09:30","end":"10:30"},{"start":"09:00","end":"10:00"}]"""
        )
        for (slots in invalidSchedules) {
            assertThrows(Exception::class.java) {
                parseScheduleImport("""{"profiles":[{"days":[],"bellSlots":$slots}]}""", json)
            }
        }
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
        assertTrue(profile.bellSlots.isEmpty())
    }

    private fun currentWithLessons(lessons: String) =
        """{"profiles":[{"days":[{"dayOfWeek":1,"lessons":[$lessons]}]}]}"""
}
