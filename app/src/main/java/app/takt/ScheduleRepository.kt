package app.takt

import android.content.Context
import android.util.Log
import app.takt.widget.WidgetScheduler
import app.takt.widget.WidgetUpdater
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.time.ZonedDateTime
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
    fun saveBellSlots(profileId: String, slots: List<BellSlot>): Boolean {
        val current = get()
        val index = current.profiles.indexOfFirst { it.id == profileId }
        if (index < 0 || !ScheduleFormat.validBellSlots(slots)) return false
        val profile = current.profiles[index]
        val sorted = slots.sortedBy { it.startMin }
        if (profile.bellSlots == sorted) return true
        val profiles = current.profiles.toMutableList()
        profiles[index] = profile.copy(bellSlots = sorted)
        save(current.copy(profiles = profiles))
        return true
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

    /** Saves both sides of a transfer together, only if the transfer succeeds. */
    @Synchronized
    fun transferLesson(profileId: String, fromDay: Int, lesson: Lesson, toDay: Int, move: Boolean): LessonTransferResult {
        val current = get()
        val index = current.profiles.indexOfFirst { it.id == profileId }
        if (index < 0) return LessonTransferResult.Unavailable

        val result = current.profiles[index].transferLesson(fromDay, lesson, toDay, move)
        if (result is LessonTransferResult.Applied) {
            val profiles = current.profiles.toMutableList()
            profiles[index] = result.profile
            save(current.copy(profiles = profiles))
        }
        return result
    }

    /** Attempts to undo a deletion without replacing any later changes. */
    @Synchronized
    fun restoreLesson(profileId: String, day: Int, lesson: Lesson): Boolean {
        val current = get()
        val index = current.profiles.indexOfFirst { it.id == profileId }
        if (index < 0) return false
        val restored = current.profiles[index].withRestoredLesson(day, lesson) ?: return false
        val profiles = current.profiles.toMutableList()
        profiles[index] = restored
        save(current.copy(profiles = profiles))
        return true
    }

    fun exportJson(): String = json.encodeToString(ScheduleData.serializer(), get())

    internal fun exportActiveProfileJson(): String = encodeActiveProfileExport(get(), json)

    /** Validates and prepares an import without changing the saved schedule. */
    fun previewImport(text: String): Result<ScheduleData> =
        runCatching { parseScheduleImport(text, json) }.recoverCatching {
            throw IllegalArgumentException(appContext.getString(R.string.invalid_schedule), it)
        }

    private fun notifyWidgets() {
        val clock = ZonedDateTime.now()
        try {
            WidgetUpdater.updateAll(appContext, clock)
        } catch (e: Exception) {
            Log.w(TAG, "Could not update widgets", e)
        }
        try {
            WidgetScheduler.scheduleNext(appContext, clock)
        } catch (e: Exception) {
            Log.w(TAG, "Could not schedule widget updates", e)
        }
    }

    private fun loadInitial(): ScheduleData {
        try {
            val text = file.readText(Charsets.UTF_8)
            return json.decodeFromString(ScheduleData.serializer(), text).normalized()
        } catch (e: Exception) {
            if (e !is FileNotFoundException || file.exists()) {
                Log.w(TAG, "Could not load the saved schedule", e)
                return ScheduleData().normalized()
            }
        }

        val result = runCatching {
            val text = appContext.assets.open(DEFAULT_ASSET).bufferedReader(Charsets.UTF_8).use { it.readText() }
            json.decodeFromString(ScheduleData.serializer(), text)
        }.getOrDefault(ScheduleData()).normalized()
        try {
            writeInternal(result)
        } catch (e: Exception) {
            Log.w(TAG, "Could not save the initial schedule", e)
        }
        return result
    }

    private fun writeInternal(data: ScheduleData) {
        val bytes = json.encodeToString(ScheduleData.serializer(), data).toByteArray(Charsets.UTF_8)
        val tmp = File.createTempFile("schedule-", ".tmp", file.parentFile)
        try {
            FileOutputStream(tmp).use {
                it.write(bytes)
                it.fd.sync()
            }
            Files.move(tmp.toPath(), file.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
        } catch (e: Exception) {
            runCatching { tmp.delete() }
            throw e
        }
    }

    private fun uniqueProfileName(existing: List<Profile>, base: String): String {
        if (existing.none { it.name == base }) return base
        var i = 2
        while (existing.any { it.name == "$base $i" }) i++
        return "$base $i"
    }

    companion object {
        private const val TAG = "ScheduleRepository"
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

internal fun encodeActiveProfileExport(data: ScheduleData, json: Json): String {
    val profile = checkNotNull(data.profiles.firstOrNull { it.id == data.activeProfileId })
    return json.encodeToString(ScheduleData.serializer(), data.copy(profiles = listOf(profile)))
}

/** Parses current and legacy backups without reading or changing app storage. */
internal fun parseScheduleImport(text: String, json: Json): ScheduleData {
    val root = json.parseToJsonElement(text) as JsonObject
    if ("profiles" !in root) return parseLegacy(root).normalized()

    val profiles = root["profiles"] as JsonArray
    require(profiles.isNotEmpty())
    val decoded = json.decodeFromJsonElement(ScheduleData.serializer(), root)
    require(decoded.version == 1)
    requireUniqueIds(decoded.profiles.map { it.id })
    val checkedProfiles = profiles.zip(decoded.profiles) { element, profile ->
        val profileObj = element as JsonObject
        profileObj["bellSlots"]?.let { slots ->
            require(slots is JsonArray && slots.all { slot ->
                slot is JsonObject && listOf("start", "end").all { (slot[it] as? JsonPrimitive)?.isString == true }
            })
        }
        require(ScheduleFormat.validBellSlots(profile.bellSlots))
        val days = profileObj["days"] as JsonArray
        require(profile.days.map { it.dayOfWeek }.distinct().size == days.size)
        profile.copy(days = days.zip(profile.days) { dayElement, day ->
            val obj = dayElement as JsonObject
            val dayNumber = obj["dayOfWeek"] as JsonPrimitive
            require(!dayNumber.isString && day.dayOfWeek in 1..7)
            val lessons = (obj["lessons"] as JsonArray).zip(day.lessons, ::checkedLesson)
            requireUniqueIds(lessons.map { it.id })
            day.copy(lessons = lessons.map { lesson ->
                if (lesson.id.isBlank()) lesson.copy(id = UUID.randomUUID().toString()) else lesson
            })
        })
    }
    return decoded.copy(profiles = checkedProfiles).normalized()
}

private fun requireUniqueIds(ids: List<String>) {
    val present = ids.filter { it.isNotBlank() }
    require(present.distinct().size == present.size)
}

private fun checkedLesson(element: JsonElement, lesson: Lesson): Lesson {
    val obj = element as JsonObject
    require(listOf("subject", "start", "end").all { (obj[it] as? JsonPrimitive)?.isString == true })
    require(lesson.subject.isNotBlank() && lesson.startMin >= 0 && lesson.endMin > lesson.startMin)
    return lesson
}

/** Imports the v1 schedule.json exported from the old hardcoded app. */
private fun parseLegacy(root: JsonObject): ScheduleData {
    val idToDay = mapOf(
        "monday" to 1, "tuesday" to 2, "wednesday" to 3, "thursday" to 4,
        "friday" to 5, "saturday" to 6, "sunday" to 7
    )
    val schedule = root["schedule"] as JsonArray
    require(schedule.isNotEmpty())
    val byDay = mutableMapOf<Int, List<Lesson>>()
    for (element in schedule) {
        val obj = element as JsonObject
        val day = requireNotNull(idToDay[(obj["id"] as JsonPrimitive).content.lowercase()])
        require(day !in byDay)
        byDay[day] = (obj["lessons"] as JsonArray).map { item ->
            val fields = item as JsonObject
            val subject = requireNotNull(fields["subject"]?.jsonPrimitive?.contentOrNull)
            val lesson = Lesson(
                id = UUID.randomUUID().toString(),
                subject = subject,
                short = fields["short"]?.jsonPrimitive?.contentOrNull ?: subject,
                room = fields["room"]?.jsonPrimitive?.contentOrNull ?: "",
                start = requireNotNull(fields["start"]?.jsonPrimitive?.contentOrNull),
                end = requireNotNull(fields["end"]?.jsonPrimitive?.contentOrNull),
                tutor = fields["tutor"]?.jsonPrimitive?.booleanOrNull ?: false
            )
            checkedLesson(item, lesson)
        }
    }
    val profile = Profile(
        id = UUID.randomUUID().toString(),
        name = "Импортированное",
        days = (1..7).map { DaySchedule(it, byDay[it].orEmpty()) }
    )
    return ScheduleData(version = 1, activeProfileId = profile.id, profiles = listOf(profile))
}
