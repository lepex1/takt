package app.takt.ui

import app.takt.Lesson
import app.takt.ScheduleFormat

internal fun matchingLessons(
    lessons: List<Lesson>,
    subject: String,
    tutor: Boolean,
    initial: Lesson?
): List<Lesson> {
    val query = subject.trim().lowercase()
    if (query.isEmpty()) return emptyList()

    val currentId = initial?.id?.takeIf { it.isNotBlank() }
    return lessons.asSequence()
        .filter { it.tutor == tutor && it != initial && it.id != currentId }
        .map { it.subject.trim().lowercase() to it }
        .filter { (name, _) -> query in name }
        .distinctBy { (name, _) -> name }
        .sortedWith(compareBy({ it.first != query }, { !it.first.startsWith(query) }, { it.first }))
        .take(3)
        .map { (_, lesson) -> lesson }
        .toList()
}

internal data class LessonTimes(
    val start: String,
    val end: String,
    private val duration: Int? = lessonDuration(start, end)
) {
    fun withStart(start: String): LessonTimes? {
        val minutes = ScheduleFormat.toMinutes(start)
        val shiftedEnd = if (duration != null && minutes >= 0) {
            val newEnd = minutes + duration
            if (newEnd >= 24 * 60) return null
            ScheduleFormat.formatMinutes(newEnd)
        } else {
            end
        }
        return copy(start = start, end = shiftedEnd)
    }

    fun withManualEnd(end: String): LessonTimes = copy(end = end, duration = null)
}

private fun lessonDuration(start: String, end: String): Int? {
    val startMin = ScheduleFormat.toMinutes(start)
    val endMin = ScheduleFormat.toMinutes(end)
    return if (startMin >= 0 && endMin > startMin) endMin - startMin else null
}
