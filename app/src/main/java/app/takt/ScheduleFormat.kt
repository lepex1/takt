package app.takt

import java.util.Calendar

/** Gaps up to this many minutes between consecutive lessons are treated as a school break. */
const val MAX_BREAK_MINUTES = 60
const val WIDGET_COUNTDOWN_MINUTES = 60

/** Current position in a day schedule: active lesson, upcoming lesson and optional break. */
data class DayMoment(
    val currentIndex: Int,
    val nextIndex: Int,
    val breakStart: Int = -1,
    val breakEnd: Int = -1
) {
    val isBreak: Boolean
        get() = currentIndex < 0 && breakStart >= 0 && breakEnd > breakStart

    val breakSpan: Int
        get() = (breakEnd - breakStart).coerceAtLeast(1)

    fun breakLeft(nowMinutes: Int): Int = (breakEnd - nowMinutes).coerceAtLeast(0)

    fun breakProgress(nowMinutes: Int): Float =
        ((nowMinutes - breakStart).toFloat() / breakSpan).coerceIn(0f, 1f)
}

data class UpcomingLesson(val lesson: Lesson, val daysAhead: Int)

object ScheduleFormat {
    val dayNames = listOf(
        "ПОНЕДЕЛЬНИК", "ВТОРНИК", "СРЕДА", "ЧЕТВЕРГ",
        "ПЯТНИЦА", "СУББОТА", "ВОСКРЕСЕНЬЕ"
    )
    val shortDays = listOf("пн", "вт", "ср", "чт", "пт", "сб", "вс")
    val fullDayNames = listOf(
        "Понедельник", "Вторник", "Среда", "Четверг",
        "Пятница", "Суббота", "Воскресенье"
    )

    fun toMinutes(hhmm: String): Int {
        val parts = hhmm.trim().split(":")
        if (parts.size != 2) return -1
        val h = parts[0].toIntOrNull() ?: return -1
        val m = parts[1].toIntOrNull() ?: return -1
        if (h !in 0..23 || m !in 0..59) return -1
        return h * 60 + m
    }

    fun formatMinutes(minutes: Int): String {
        val m = ((minutes % 1440) + 1440) % 1440
        return "%02d:%02d".format(m / 60, m % 60)
    }

    fun isValidTime(value: String): Boolean = toMinutes(value) >= 0

    /** Checks positive same-day intervals; consecutive slots may share a boundary. */
    fun validBellSlots(slots: List<BellSlot>): Boolean {
        var previousEnd = 0
        for (slot in slots.sortedBy { it.startMin }) {
            val start = slot.startMin
            val end = slot.endMin
            if (start < previousEnd || end <= start) return false
            previousEnd = end
        }
        return true
    }

    fun nowMinutes(): Int {
        val c = Calendar.getInstance()
        return c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE)
    }

    /** ISO weekday: 1 = Monday ... 7 = Sunday. */
    fun todayDayOfWeek(): Int {
        val c = Calendar.getInstance()
        return ((c.get(Calendar.DAY_OF_WEEK) + 5) % 7) + 1
    }

    fun dayName(dayOfWeek: Int): String = dayNames[(dayOfWeek - 1).coerceIn(0, 6)]
    fun shortDay(dayOfWeek: Int): String = shortDays[(dayOfWeek - 1).coerceIn(0, 6)]
    fun fullDay(dayOfWeek: Int): String = fullDayNames[(dayOfWeek - 1).coerceIn(0, 6)]

    fun humanDuration(minutes: Int): String {
        val m = minutes.coerceAtLeast(0)
        val h = m / 60
        val rest = m % 60
        return when {
            h > 0 && rest > 0 -> "$h ч $rest мин"
            h > 0 -> "$h ч"
            else -> "$rest мин"
        }
    }

    fun overlappingLesson(
        lessons: List<Lesson>,
        editedId: String?,
        startMinutes: Int,
        endMinutes: Int
    ): Lesson? = lessons.firstOrNull {
        it.id != editedId && it.startMin < endMinutes && startMinutes < it.endMin
    }

    fun nextLesson(profile: Profile, today: Int, nowMinutes: Int): UpcomingLesson? {
        profile.lessonsFor(today).firstOrNull { it.startMin > nowMinutes }?.let {
            return UpcomingLesson(it, daysAhead = 0)
        }
        for (daysAhead in 1..7) {
            val day = (today - 1 + daysAhead) % 7 + 1
            profile.lessonsFor(day).firstOrNull()?.let { return UpcomingLesson(it, daysAhead) }
        }
        return null
    }

    /**
     * Resolves the current lesson, the next lesson and a short break between them.
     * A gap longer than [MAX_BREAK_MINUTES] is treated as free time before the next lesson.
     */
    fun dayMoment(lessons: List<Lesson>, nowMinutes: Int): DayMoment {
        var current = -1
        var next = -1
        for (i in lessons.indices) {
            val l = lessons[i]
            if (nowMinutes >= l.startMin && nowMinutes < l.endMin) current = i
            if (nowMinutes < l.startMin && next < 0) next = i
        }
        var breakStart = -1
        var breakEnd = -1
        if (current < 0 && next > 0) {
            val prevEnd = lessons[next - 1].endMin
            val nextStart = lessons[next].startMin
            val gap = nextStart - prevEnd
            if (nowMinutes >= prevEnd && gap in 1..MAX_BREAK_MINUTES) {
                breakStart = prevEnd
                breakEnd = nextStart
            }
        }
        return DayMoment(current, next, breakStart, breakEnd)
    }
}
