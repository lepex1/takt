package app.takt

import android.content.Context
import app.takt.widget.WidgetScheduler
import app.takt.widget.WidgetUpdater
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.io.IOException
import java.util.UUID

/**
 * Single source of truth for profiles and lessons.
 * The working copy lives in filesDir/schedule.json; every save refreshes widgets.
 */
class ScheduleRepository private constructor(context: Context) {
    private val appContext = context.applicationContext
    private val file = File(appContext.filesDir, FILE_NAME)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    private val _data = MutableStateFlow(loadInitial())
    val data: StateFlow<ScheduleData> = _data.asStateFlow()

    @Synchronized
    fun get(): ScheduleData = _data.value

    @Synchronized
    fun save(newData: ScheduleData) {
        val normalized = newData.normalized()
        writeInternal(normalized)
        _data.value = normalized
        notifyWidgets()
    }

    @Synchronized
    fun setActiveProfile(profileId: String) {
        val current = get()
        if (current.profiles.none { it.id == profileId }) return
        if (current.activeProfileId == profileId) return
        save(current.copy(activeProfileId = profileId))
    }

    @Synchronized
    fun addProfile(name: String): Profile {
        val current = get()
        val profile = emptyProfile(name.trim().ifBlank { "Профиль ${current.profiles.size + 1}" })
        save(current.copy(profiles = current.profiles + profile, activeProfileId = profile.id))
        return profile
    }

    @Synchronized
    fun duplicateProfile(profileId: String): Profile? {
        val current = get()
        val source = current.profiles.firstOrNull { it.id == profileId } ?: return null
        val copy = source.copy(
            id = UUID.randomUUID().toString(),
            name = uniqueProfileName(current.profiles, "${source.name} (копия)"),
            days = source.days.map { day ->
                day.copy(lessons = day.lessons.map { it.copy(id = UUID.randomUUID().toString()) })
            }
        )
        save(current.copy(profiles = current.profiles + copy, activeProfileId = copy.id))
        return copy
    }

    @Synchronized
    fun renameProfile(profileId: String, newName: String) {
        val clean = newName.trim()
        if (clean.isEmpty()) return
        val current = get()
        save(current.copy(profiles = current.profiles.map {
            if (it.id == profileId) it.copy(name = clean) else it
        }))
    }

    @Synchronized
    fun deleteProfile(profileId: String) {
        val current = get()
        if (current.profiles.size <= 1) return
        val remaining = current.profiles.filterNot { it.id == profileId }
        val active = if (current.activeProfileId == profileId) remaining.first().id else current.activeProfileId
        save(current.copy(profiles = remaining, activeProfileId = active))
    }

    @Synchronized
    fun upsertLesson(profileId: String, dayOfWeek: Int, lesson: Lesson) {
        val current = get()
        val clean = lesson.copy(
            id = lesson.id.ifBlank { UUID.randomUUID().toString() },
            subject = lesson.subject.trim(),
            short = lesson.short.trim().ifBlank { lesson.subject.trim() },
            room = if (lesson.tutor) "" else lesson.room.trim(),
            start = ScheduleFormat.formatMinutes(ScheduleFormat.toMinutes(lesson.start).coerceAtLeast(0)),
            end = ScheduleFormat.formatMinutes(ScheduleFormat.toMinutes(lesson.end).coerceAtLeast(0))
        )
        val profiles = current.profiles.map { profile ->
            if (profile.id != profileId) return@map profile
            val lessons = profile.lessonsFor(dayOfWeek).filterNot { it.id == clean.id } + clean
            profile.withDay(dayOfWeek, lessons)
        }
        save(current.copy(profiles = profiles))
    }

    @Synchronized
    fun deleteLesson(profileId: String, dayOfWeek: Int, lessonId: String) {
        val current = get()
        val profiles = current.profiles.map { profile ->
            if (profile.id != profileId) return@map profile
            profile.withDay(dayOfWeek, profile.lessonsFor(dayOfWeek).filterNot { it.id == lessonId })
        }
        save(current.copy(profiles = profiles))
    }

    fun exportJson(): String = json.encodeToString(ScheduleData.serializer(), get())

    @Synchronized
    fun importJson(text: String): Result<ScheduleData> = runCatching {
        val parsed = parseAny(text) ?: throw IllegalArgumentException(appContext.getString(R.string.invalid_schedule))
        val normalized = parsed.normalized()
        writeInternal(normalized)
        _data.value = normalized
        notifyWidgets()
        normalized
    }

    private fun notifyWidgets() {
        WidgetUpdater.updateAll(appContext)
        WidgetScheduler.scheduleNext(appContext)
    }

    private fun loadInitial(): ScheduleData {
        val loaded = if (file.exists()) {
            runCatching { parseNew(file.readText(Charsets.UTF_8)) }.getOrNull()
        } else {
            val fromAsset = runCatching {
                appContext.assets.open(DEFAULT_ASSET).bufferedReader(Charsets.UTF_8).use { it.readText() }
                    .let { parseNew(it) }
            }.getOrNull()
            fromAsset?.normalized() ?: ScheduleData(profiles = listOf(emptyProfile("Основное"))).normalized()
        }
        val result = (loaded ?: ScheduleData(profiles = listOf(emptyProfile("Основное")))).normalized()
        if (!file.exists()) {
            runCatching { writeInternal(result) }
        }
        return result
    }

    private fun writeInternal(data: ScheduleData) {
        try {
            val tmp = File(file.parentFile, "$FILE_NAME.tmp")
            tmp.writeText(json.encodeToString(ScheduleData.serializer(), data), Charsets.UTF_8)
            if (!tmp.renameTo(file)) {
                file.writeText(json.encodeToString(ScheduleData.serializer(), data), Charsets.UTF_8)
                tmp.delete()
            }
        } catch (_: IOException) {
            // A failed write must not crash the editor; the previous state stays in memory.
        }
    }

    private fun parseNew(text: String): ScheduleData? =
        runCatching { json.decodeFromString(ScheduleData.serializer(), text) }.getOrNull()

    private fun parseAny(text: String): ScheduleData? {
        val trimmed = text.trim()
        if (trimmed.startsWith("{")) {
            val obj = runCatching { json.parseToJsonElement(trimmed).jsonObject }.getOrNull()
            if (obj != null) {
                if (obj["profiles"] is JsonArray) {
                    parseNew(trimmed)?.let { return it }
                }
                if (obj["schedule"] is JsonArray) return parseLegacy(obj)
            }
        }
        return parseNew(trimmed)
    }

    /** Imports the v1 schedule.json exported from the old hardcoded app. */
    private fun parseLegacy(root: JsonObject): ScheduleData? {
        val idToDay = mapOf(
            "monday" to 1, "tuesday" to 2, "wednesday" to 3, "thursday" to 4,
            "friday" to 5, "saturday" to 6, "sunday" to 7
        )
        val schedule = root["schedule"] as? JsonArray ?: return null
        val byDay = mutableMapOf<Int, List<Lesson>>()
        for (element in schedule) {
            val obj = element as? JsonObject ?: continue
            val dayKey = obj["id"]?.jsonPrimitive?.contentOrNull?.lowercase() ?: continue
            val day = idToDay[dayKey] ?: continue
            val lessonsArr = obj["lessons"] as? JsonArray ?: JsonArray(emptyList())
            val lessons = lessonsArr.mapNotNull { item ->
                val lo = item as? JsonObject ?: return@mapNotNull null
                val subject = lo["subject"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                val tutor = lo["tutor"]?.jsonPrimitive?.booleanOrNull ?: false
                Lesson(
                    id = UUID.randomUUID().toString(),
                    subject = subject,
                    short = lo["short"]?.jsonPrimitive?.contentOrNull ?: subject,
                    room = lo["room"]?.jsonPrimitive?.contentOrNull ?: "",
                    start = lo["start"]?.jsonPrimitive?.contentOrNull ?: "08:30",
                    end = lo["end"]?.jsonPrimitive?.contentOrNull ?: "09:10",
                    tutor = tutor
                )
            }.sortedBy { it.startMin }
            byDay[day] = lessons
        }
        if (byDay.isEmpty()) return null
        val profile = Profile(
            id = UUID.randomUUID().toString(),
            name = "Импортированное",
            days = (1..7).map { DaySchedule(it, byDay[it].orEmpty()) }
        )
        return ScheduleData(version = 1, activeProfileId = profile.id, profiles = listOf(profile))
    }

    private fun uniqueProfileName(existing: List<Profile>, base: String): String {
        if (existing.none { it.name == base }) return base
        var i = 2
        while (existing.any { it.name == "$base $i" }) i++
        return "$base $i"
    }

    companion object {
        private const val FILE_NAME = "schedule.json"
        private const val DEFAULT_ASSET = "default_schedule.json"

        @Volatile
        private var instance: ScheduleRepository? = null

        fun get(context: Context): ScheduleRepository =
            instance ?: synchronized(this) {
                instance ?: ScheduleRepository(context.applicationContext).also { instance = it }
            }
    }
}
