package app.takt

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ProfileShareExportTest {
    private val json = Json { encodeDefaults = true }

    @Test
    fun exportsOnlyActiveProfileWithItsLessonsAndBells() {
        val other = emptyProfile("Other").copy(bellSlots = listOf(BellSlot("07:30", "08:00")))
        val active = emptyProfile("Школа")
            .copy(bellSlots = listOf(BellSlot("08:30", "09:10")))
            .withDay(1, listOf(Lesson(id = "math", subject = "Математика")))
        val data = ScheduleData(activeProfileId = active.id, profiles = listOf(other, active))

        assertEquals(data.copy(profiles = listOf(active)), parseScheduleImport(encodeActiveProfileExport(data, json), json))
    }

    @Test
    fun neverExportsAnotherProfileWhenActiveProfileIsMissing() {
        val data = ScheduleData(activeProfileId = "missing", profiles = listOf(emptyProfile("Other")))

        assertThrows(IllegalStateException::class.java) { encodeActiveProfileExport(data, json) }
    }
}
