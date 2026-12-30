package app.takt

import kotlinx.serialization.Serializable
import java.util.UUID

/**
 * One lesson or after-school activity.
 * [start] and [end] are wall-clock "HH:MM" strings so the stored JSON stays human-editable.
 */
@Serializable
data class Lesson(
    val id: String = "",
    val subject: String = "",
    val short: String = "",
    val room: String = "",
    val start: String = "08:30",
    val end: String = "09:10",
    val tutor: Boolean = false
) {
    val startMin: Int get() = ScheduleFormat.toMinutes(start)
    val endMin: Int get() = ScheduleFormat.toMinutes(end)
    val span: Int get() = (endMin - startMin).coerceAtLeast(1)
    val time: String get() = "$start–$end"
    val displayShort: String get() = short.ifBlank { subject }
}

/** dayOfWeek follows ISO: 1 = Monday ... 7 = Sunday. */
@Serializable
data class DaySchedule(
    val dayOfWeek: Int = 1,
    val lessons: List<Lesson> = emptyList()
)

@Serializable
data class Profile(
    val id: String = "",
    val name: String = "",
    val days: List<DaySchedule> = emptyList()
) {
    fun lessonsFor(dayOfWeek: Int): List<Lesson> =
        days.firstOrNull { it.dayOfWeek == dayOfWeek }?.lessons.orEmpty()

    fun withDay(dayOfWeek: Int, lessons: List<Lesson>): Profile {
        val updated = days.toMutableList()
        val index = updated.indexOfFirst { it.dayOfWeek == dayOfWeek }
        val entry = DaySchedule(dayOfWeek, lessons.sortedBy { it.startMin })
        if (index >= 0) updated[index] = entry else updated += entry
        return copy(days = updated.sortedBy { it.dayOfWeek })
    }

    fun normalized(): Profile {
        val byDay = days.groupBy { it.dayOfWeek }
        val full = (1..7).map { day ->
            DaySchedule(day, byDay[day].orEmpty().flatMap { it.lessons }.sortedBy { it.startMin })
        }
        return copy(
            id = id.ifBlank { UUID.randomUUID().toString() },
            name = name.ifBlank { "Основное" },
            days = full
        )
    }
}

@Serializable
data class ScheduleData(
    val version: Int = 1,
    val activeProfileId: String = "",
    val profiles: List<Profile> = emptyList()
) {
    fun activeProfile(): Profile =
        profiles.firstOrNull { it.id == activeProfileId } ?: profiles.firstOrNull() ?: Profile()

    fun normalized(): ScheduleData {
        val fixed = profiles.map { it.normalized() }.ifEmpty { listOf(emptyProfile("Основное")) }
        val active = fixed.firstOrNull { it.id == activeProfileId }?.id ?: fixed.first().id
        return copy(version = 1, activeProfileId = active, profiles = fixed)
    }
}

fun emptyProfile(name: String): Profile = Profile(
    id = UUID.randomUUID().toString(),
    name = name,
    days = (1..7).map { DaySchedule(it, emptyList()) }
)
