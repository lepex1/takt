package app.takt.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.ui.res.stringResource
import app.takt.CardPreviewView
import app.takt.DayMoment
import app.takt.Lesson
import app.takt.LessonTransferResult
import app.takt.Profile
import app.takt.R
import app.takt.ScheduleData
import app.takt.ScheduleFormat
import app.takt.ScheduleRepository
import app.takt.shareActiveProfile
import java.time.LocalDateTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private sealed interface ProfilePrompt {
    data object New : ProfilePrompt
    data class Rename(val currentName: String) : ProfilePrompt
}

private data class LessonTransferRequest(val profileId: String, val fromDay: Int, val lesson: Lesson, val move: Boolean)

@Immutable
private data class DisplayLesson(
    val lesson: Lesson,
    val number: Int,
    val icon: ImageVector,
    val chipText: String?,
    val isCurrent: Boolean,
    val isNextOnBreak: Boolean,
    val isPast: Boolean,
    val shape: RoundedCornerShape
)

private val ActiveBadgeShape = CloverBadgeShape(lobes = 8, amplitude = 0.048f)
private val NormalBadgeShape = RoundedCornerShape(16.dp)
private val SelectedChipShape = RoundedCornerShape(14.dp)
private val UnselectedChipShape = CircleShape
private val HeroCardShape = RoundedCornerShape(28.dp)
private val WidgetIconShape = RoundedCornerShape(14.dp)
private val FabShape = RoundedCornerShape(20.dp)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen() {
    val context = LocalContext.current
    val repo = remember(context) { ScheduleRepository.get(context) }
    val data by repo.data.collectAsState()
    val profile = data.activeProfile()

    var dayOverride by rememberSaveable { mutableStateOf<Int?>(null) }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var clock by remember { mutableStateOf(LocalDateTime.now()) }
    val today = clock.dayOfWeek.value
    val nowMinutes = clock.hour * 60 + clock.minute
    val selectedDay = dayOverride ?: today
    val selectDay: (Int) -> Unit = { dayOverride = it.takeUnless { day -> day == today } }
    var topMenuOpen by remember { mutableStateOf(false) }
    var profileMenuOpen by remember { mutableStateOf(false) }
    var lessonDialogDay by remember { mutableStateOf<Int?>(null) }
    var lessonDialogLesson by remember { mutableStateOf<Lesson?>(null) }
    var lessonTransfer by remember { mutableStateOf<LessonTransferRequest?>(null) }
    var bellProfileId by rememberSaveable { mutableStateOf<String?>(null) }
    var profilePrompt by remember { mutableStateOf<ProfilePrompt?>(null) }
    var deleteProfileConfirm by remember { mutableStateOf(false) }
    var pendingImport by remember { mutableStateOf<ScheduleData?>(null) }
    var saveError by remember { mutableStateOf<String?>(null) }

    val scrollState = rememberScrollState()
    var fabExpanded by remember { mutableStateOf(true) }

    // Hysteresis prevents FAB bouncing and repeated Scaffold re-measurement near the threshold.
    LaunchedEffect(scrollState) {
        snapshotFlow { scrollState.value }.collect { y ->
            if (fabExpanded && y > 120) fabExpanded = false
            else if (!fabExpanded && y < 40) fabExpanded = true
        }
    }

    LaunchedEffect(selectedDay) {
        scrollState.scrollTo(0)
        fabExpanded = true
    }

    // Refresh immediately when returning to the app and tick on minute boundaries.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        clock = LocalDateTime.now()
    }
    LaunchedEffect(Unit) {
        while (true) {
            val nowMs = System.currentTimeMillis()
            val delayMs = (60_000L - (nowMs % 60_000L) + 150L).coerceAtLeast(1_000L)
            delay(delayMs)
            clock = LocalDateTime.now()
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    fun showMessage(text: String) {
        scope.launch { snackbarHostState.showSnackbar(text) }
    }

    fun persist(failureMessage: String = "Не удалось сохранить расписание", write: () -> Unit): Boolean {
        return try {
            write()
            true
        } catch (_: Exception) {
            saveError = failureMessage
            false
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            runCatching {
                val stream = context.contentResolver.openOutputStream(uri)
                    ?: error("Не удалось открыть файл")
                stream.use { it.write(repo.exportJson().toByteArray(Charsets.UTF_8)) }
            }.onSuccess { showMessage("Резервная копия сохранена") }
                .onFailure { showMessage("Ошибка экспорта: ${it.message}") }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    ?: error("Не удалось прочитать файл")
            }.getOrNull()
            if (text == null) {
                showMessage("Не удалось прочитать файл")
            } else {
                repo.previewImport(text)
                    .onSuccess { pendingImport = it }
                    .onFailure { showMessage("Ошибка импорта: ${it.message}") }
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Расписание",
                        style = MaterialTheme.typography.headlineSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                ),
                actions = {
                    Box {
                        Surface(
                            onClick = { profileMenuOpen = true },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Person,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    profile.name,
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 104.dp)
                                )
                                Icon(
                                    Icons.Rounded.ArrowDropDown,
                                    contentDescription = "Профили",
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        DropdownMenu(
                            expanded = profileMenuOpen,
                            onDismissRequest = { profileMenuOpen = false },
                            shape = MaterialTheme.shapes.medium,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Text(
                                "Профили",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                            data.profiles.forEach { p ->
                                DropdownMenuItem(
                                    text = { Text(p.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    leadingIcon = {
                                        if (p.id == data.activeProfileId) {
                                            Icon(
                                                Icons.Rounded.Check,
                                                contentDescription = "Активный",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    },
                                    onClick = {
                                        profileMenuOpen = false
                                        persist { repo.setActiveProfile(p.id) }
                                    }
                                )
                            }
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("Новый профиль…") },
                                leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                                onClick = {
                                    profileMenuOpen = false
                                    profilePrompt = ProfilePrompt.New
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Переименовать…") },
                                leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                                onClick = {
                                    profileMenuOpen = false
                                    profilePrompt = ProfilePrompt.Rename(profile.name)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Дублировать") },
                                leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) },
                                onClick = {
                                    profileMenuOpen = false
                                    persist { repo.duplicateProfile(profile.id) }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Удалить профиль") },
                                enabled = data.profiles.size > 1,
                                leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null) },
                                onClick = {
                                    profileMenuOpen = false
                                    deleteProfileConfirm = true
                                }
                            )
                        }
                    }
                    Box {
                        IconButton(onClick = { topMenuOpen = true }) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "Ещё")
                        }
                        DropdownMenu(
                            expanded = topMenuOpen,
                            onDismissRequest = { topMenuOpen = false },
                            shape = MaterialTheme.shapes.medium,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            DropdownMenuItem(
                                text = { Text("Шаблон звонков") },
                                onClick = {
                                    topMenuOpen = false
                                    bellProfileId = profile.id
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Поделиться профилем") },
                                onClick = {
                                    topMenuOpen = false
                                    runCatching { shareActiveProfile(context, repo) }
                                        .onFailure { showMessage("Не удалось поделиться профилем") }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Экспорт JSON") },
                                leadingIcon = { Icon(Icons.Rounded.Download, contentDescription = null) },
                                onClick = {
                                    topMenuOpen = false
                                    runCatching { exportLauncher.launch("takt-backup.json") }
                                        .onFailure { showMessage("Нет приложения для выбора файла") }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Импорт JSON") },
                                leadingIcon = { Icon(Icons.Rounded.Upload, contentDescription = null) },
                                onClick = {
                                    topMenuOpen = false
                                    runCatching {
                                        importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                    }.onFailure { showMessage("Нет приложения для выбора файла") }
                                }
                            )
                        }
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                tonalElevation = 0.dp
            ) {
                val navColors = NavigationBarItemDefaults.colors(
                    indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                    selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                    label = { Text("Расписание") },
                    colors = navColors
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Rounded.Widgets, contentDescription = null) },
                    label = { Text("Виджеты") },
                    colors = navColors
                )
            }
        },
        floatingActionButton = {
            if (selectedTab == 0) {
                ExtendedFloatingActionButton(
                    onClick = {
                        lessonDialogLesson = null
                        lessonDialogDay = selectedDay
                    },
                    expanded = fabExpanded,
                    shape = FabShape,
                    icon = { Icon(Icons.Rounded.Add, contentDescription = "Добавить") },
                    text = { Text("Добавить") },
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    elevation = FloatingActionButtonDefaults.elevation(
                        defaultElevation = 2.dp,
                        pressedElevation = 4.dp
                    )
                )
            }
        }
    ) { innerPadding ->
        // No AnimatedContent clip layer around scrolling content.
        Box(Modifier.padding(innerPadding)) {
            when (selectedTab) {
                0 -> EditorTab(
                    profile = profile,
                    selectedDay = selectedDay,
                    today = today,
                    nowMinutes = nowMinutes,
                    scrollState = scrollState,
                    onDaySelected = selectDay,
                    onEdit = { lesson ->
                        lessonDialogLesson = lesson
                        lessonDialogDay = selectedDay
                    },
                    onTransfer = { lesson, move ->
                        lessonTransfer = LessonTransferRequest(profile.id, selectedDay, lesson, move)
                    },
                    onDelete = delete@{ lesson ->
                        val day = selectedDay
                        if (!persist { repo.deleteLesson(profile.id, day, lesson.id) }) return@delete
                        scope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            val result = snackbarHostState.showSnackbar(
                                message = "«${lesson.subject}» удалено",
                                actionLabel = "Отменить",
                                duration = SnackbarDuration.Short
                            )
                            if (result == SnackbarResult.ActionPerformed) {
                                persist {
                                    if (!repo.restoreLesson(profile.id, day, lesson)) {
                                        showMessage("Не удалось восстановить занятие: расписание изменилось")
                                    }
                                }
                            }
                        }
                    }
                )
                else -> CardTab(
                    profile = profile,
                    selectedDay = selectedDay,
                    today = today,
                    nowMinutes = nowMinutes,
                    onDaySelected = selectDay
                )
            }
        }
    }

    pendingImport?.let { imported ->
        val lessonCount = imported.profiles.sumOf { profile -> profile.days.sumOf { it.lessons.size } }
        AlertDialog(
            onDismissRequest = { pendingImport = null },
            shape = MaterialTheme.shapes.extraLarge,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Импортировать расписание?") },
            text = {
                Text(
                    "Профилей: ${imported.profiles.size}. Занятий: $lessonCount.\n\n" +
                        "Текущее расписание будет заменено."
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (persist("Не удалось сохранить импортированное расписание") { repo.save(imported) }) {
                        pendingImport = null
                        dayOverride = null
                        showMessage("Импортировано: профилей ${imported.profiles.size}")
                    }
                }) { Text("Заменить") }
            },
            dismissButton = {
                TextButton(onClick = { pendingImport = null }) { Text("Отмена") }
            }
        )
    }

    lessonTransfer?.let { request ->
        LessonTransferDialog(
            lesson = request.lesson,
            fromDay = request.fromDay,
            move = request.move,
            onDismiss = { lessonTransfer = null },
            onConfirm = { targetDay ->
                var message: String? = null
                val saved = persist {
                    when (val result = repo.transferLesson(
                        request.profileId, request.fromDay, request.lesson, targetDay, request.move
                    )) {
                        is LessonTransferResult.Applied -> Unit
                        is LessonTransferResult.Conflict ->
                            message = "В это время уже есть «${result.lesson.subject}» (${result.lesson.time})."
                        LessonTransferResult.Unavailable -> message = "Занятие недоступно или у него неверное время."
                    }
                }
                if (saved && message == null) {
                    lessonTransfer = null
                    val action = if (request.move) "Занятие перенесено" else "Занятие скопировано"
                    showMessage("$action. День: ${ScheduleFormat.fullDay(targetDay)}")
                }
                message
            }
        )
    }

    data.profiles.firstOrNull { it.id == bellProfileId }?.let { bellProfile ->
        key(bellProfile.id) {
            BellScheduleDialog(
                profileName = bellProfile.name,
                initialSlots = bellProfile.bellSlots,
                onDismiss = { bellProfileId = null },
                onSave = { slots ->
                    if (persist {
                        check(repo.saveBellSlots(bellProfile.id, slots))
                    }) {
                        bellProfileId = null
                    }
                }
            )
        }
    }

    lessonDialogDay?.let { day ->
        LessonDialog(
            initial = lessonDialogLesson,
            dayLessons = profile.lessonsFor(day),
            bellSlots = profile.bellSlots,
            profileLessons = remember(profile) { profile.days.flatMap { it.lessons } },
            onDismiss = {
                lessonDialogDay = null
                lessonDialogLesson = null
            },
            onSave = { lesson ->
                if (persist { repo.upsertLesson(profile.id, day, lesson) }) {
                    lessonDialogDay = null
                    lessonDialogLesson = null
                }
            }
        )
    }

    profilePrompt?.let { prompt ->
        var name by remember(prompt) {
            mutableStateOf(if (prompt is ProfilePrompt.Rename) prompt.currentName else "")
        }
        AlertDialog(
            onDismissRequest = { profilePrompt = null },
            shape = MaterialTheme.shapes.extraLarge,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(if (prompt is ProfilePrompt.New) "Новый профиль" else "Переименовать профиль") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Название") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    enabled = name.isNotBlank(),
                    onClick = {
                        val saved = persist {
                            if (prompt is ProfilePrompt.New) {
                                repo.addProfile(name)
                            } else {
                                repo.renameProfile(profile.id, name)
                            }
                        }
                        if (saved) profilePrompt = null
                    }
                ) { Text("Сохранить") }
            },
            dismissButton = {
                TextButton(onClick = { profilePrompt = null }) { Text("Отмена") }
            }
        )
    }

    if (deleteProfileConfirm) {
        AlertDialog(
            onDismissRequest = { deleteProfileConfirm = false },
            shape = MaterialTheme.shapes.extraLarge,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Удалить профиль?") },
            text = { Text("Профиль «${profile.name}» и все его занятия будут удалены с устройства.") },
            confirmButton = {
                TextButton(onClick = {
                    if (persist { repo.deleteProfile(profile.id) }) deleteProfileConfirm = false
                }) { Text("Удалить", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { deleteProfileConfirm = false }) { Text("Отмена") }
            }
        )
    }

    saveError?.let { message ->
        AlertDialog(
            onDismissRequest = { saveError = null },
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = { saveError = null }) { Text("ОК") }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DayChips(profile: Profile, selectedDay: Int, today: Int, onDaySelected: (Int) -> Unit) {
    val selectedChip = remember { BringIntoViewRequester() }
    val scroll = rememberScrollState()
    LaunchedEffect(selectedDay, scroll.maxValue) {
        if (scroll.maxValue > 0 && scroll.maxValue != Int.MAX_VALUE) selectedChip.bringIntoView()
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(scroll)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        for (day in 1..7) {
            val count = profile.lessonsFor(day).size
            val title = ScheduleFormat.shortDay(day).replaceFirstChar { it.uppercase() }
            val selected = selectedDay == day
            val isToday = day == today

            val bg by animateColorAsState(
                targetValue = when {
                    selected -> MaterialTheme.colorScheme.primaryContainer
                    isToday -> MaterialTheme.colorScheme.surfaceContainerHighest
                    else -> MaterialTheme.colorScheme.surfaceContainerHigh
                },
                label = "chipBg"
            )
            val fg by animateColorAsState(
                targetValue = when {
                    selected -> MaterialTheme.colorScheme.onPrimaryContainer
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                label = "chipFg"
            )

            Surface(
                onClick = { onDaySelected(day) },
                modifier = if (selected) Modifier.bringIntoViewRequester(selectedChip) else Modifier,
                shape = if (selected) SelectedChipShape else UnselectedChipShape,
                color = bg
            ) {
                Row(
                    modifier = Modifier.padding(
                        start = if (selected) 12.dp else 16.dp,
                        end = 16.dp,
                        top = 10.dp,
                        bottom = 10.dp
                    ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (selected) {
                        Icon(
                            Icons.Rounded.Check,
                            contentDescription = null,
                            tint = fg,
                            modifier = Modifier.size(16.dp)
                        )
                    } else if (isToday) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .background(MaterialTheme.colorScheme.primary, CircleShape)
                        )
                    }
                    Text(
                        if (count > 0) "$title · $count" else title,
                        style = MaterialTheme.typography.labelLarge,
                        color = fg
                    )
                }
            }
        }
    }
}

@Composable
private fun EditorTab(
    profile: Profile,
    selectedDay: Int,
    today: Int,
    nowMinutes: Int,
    scrollState: ScrollState,
    onDaySelected: (Int) -> Unit,
    onEdit: (Lesson) -> Unit,
    onTransfer: (Lesson, Boolean) -> Unit,
    onDelete: (Lesson) -> Unit
) {
    val isToday = selectedDay == today
    val lessons = profile.lessonsFor(selectedDay)
    val moment = remember(lessons, isToday, nowMinutes) {
        if (isToday) ScheduleFormat.dayMoment(lessons, nowMinutes) else DayMoment(-1, -1)
    }
    val upcoming = remember(profile, today, nowMinutes, isToday, moment) {
        if (isToday && moment.currentIndex < 0 && moment.nextIndex < 0) {
            ScheduleFormat.nextLesson(profile, today, nowMinutes)?.takeIf { it.daysAhead > 0 }
        } else null
    }

    val (schoolItems, tutorItems) = remember(lessons, isToday, nowMinutes) {
        val numberById = HashMap<String, Int>(lessons.size)
        lessons.forEachIndexed { idx, l -> numberById[l.id] = idx + 1 }

        val schoolRaw = lessons.filterNot { it.tutor }
        val tutorRaw = lessons.filter { it.tutor }
        val current = lessons.getOrNull(moment.currentIndex)
        val breakNextId = if (moment.isBreak) lessons.getOrNull(moment.nextIndex)?.id else null

        fun build(raw: List<Lesson>): List<DisplayLesson> = raw.mapIndexed { i, l ->
            val chip = when {
                l.tutor -> "репетитор"
                l.room.isNotBlank() -> "каб. ${l.room}"
                else -> null
            }
            DisplayLesson(
                lesson = l,
                number = numberById[l.id] ?: (i + 1),
                icon = subjectIcon(l.subject),
                chipText = chip,
                isCurrent = l === current,
                isNextOnBreak = l.id == breakNextId,
                isPast = isToday && nowMinutes >= l.endMin,
                shape = groupedCardShape(i, raw.size)
            )
        }
        build(schoolRaw) to build(tutorRaw)
    }

    Column(Modifier.fillMaxSize()) {
        DayChips(profile, selectedDay, today, onDaySelected)
        // A day holds ~5–12 lessons: regular Column + verticalScroll composes once and
        // scrolls strictly on the GPU with zero SubcomposeLayout hitches.
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp)
                .padding(top = 6.dp, bottom = 108.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 12.dp, start = 4.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        ScheduleFormat.fullDay(selectedDay),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        daySummary(schoolItems.size, tutorItems.size),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (isToday) {
                    Text(
                        "Сегодня",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape)
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }

            if (upcoming != null) {
                val day = (today - 1 + upcoming.daysAhead) % 7 + 1
                val dateLabel = when (upcoming.daysAhead) {
                    1 -> "Завтра, ${ScheduleFormat.fullDay(day).lowercase()}"
                    7 -> "Через неделю, ${ScheduleFormat.fullDay(day).lowercase()}"
                    else -> ScheduleFormat.fullDay(day)
                }
                val upcomingLessons = profile.lessonsFor(day)
                val tutors = upcomingLessons.count { it.tutor }
                NextSchoolDayCard(
                    day = dateLabel,
                    lesson = upcoming.lesson,
                    summary = daySummary(upcomingLessons.size - tutors, tutors),
                    enabled = day != today,
                    onOpenDay = { onDaySelected(day) }
                )
            } else if (isToday && lessons.isNotEmpty()) {
                NowHeroCard(
                    lessons = lessons,
                    nowMinutes = nowMinutes,
                    onOpenLesson = onEdit,
                    modifier = Modifier.padding(bottom = 14.dp)
                )
            }

            if (lessons.isEmpty() && upcoming == null) {
                Surface(
                    shape = HeroCardShape,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .background(MaterialTheme.colorScheme.secondaryContainer, ActiveBadgeShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.EventBusy,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Text("Нет занятий", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Нажмите «Добавить», чтобы внести урок или репетитора на этот день.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                for (item in schoolItems) {
                    key("s_${item.lesson.id}") {
                        LessonCard(
                            item = item,
                            nowMinutes = nowMinutes,
                            onClick = { onEdit(item.lesson) },
                            onTransfer = { move -> onTransfer(item.lesson, move) },
                            onDelete = { onDelete(item.lesson) }
                        )
                    }
                }

                if (tutorItems.isNotEmpty()) {
                    Text(
                        "Репетиторы и доп. занятия",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.padding(
                            start = 8.dp,
                            top = if (schoolItems.isNotEmpty()) 16.dp else 4.dp,
                            bottom = 6.dp
                        )
                    )
                    for (item in tutorItems) {
                        key("t_${item.lesson.id}") {
                            LessonCard(
                                item = item,
                                nowMinutes = nowMinutes,
                                onClick = { onEdit(item.lesson) },
                                onTransfer = { move -> onTransfer(item.lesson, move) },
                                onDelete = { onDelete(item.lesson) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NextSchoolDayCard(day: String, lesson: Lesson, summary: String, enabled: Boolean, onOpenDay: () -> Unit) {
    Surface(
        onClick = onOpenDay,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
        shape = HeroCardShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("БЛИЖАЙШИЙ УЧЕБНЫЙ ДЕНЬ", style = MaterialTheme.typography.labelLarge)
            Text("$day · ${lesson.start}", style = MaterialTheme.typography.titleMedium)
            Text(lesson.subject, style = MaterialTheme.typography.headlineSmall)
            val location = when {
                lesson.tutor -> "Репетитор / доп. занятие"
                lesson.room.isNotBlank() -> "Кабинет ${lesson.room}"
                else -> null
            }
            location?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            Text(summary, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun NowHeroCard(
    lessons: List<Lesson>,
    nowMinutes: Int,
    onOpenLesson: (Lesson) -> Unit,
    modifier: Modifier = Modifier
) {
    val moment = remember(lessons, nowMinutes) { ScheduleFormat.dayMoment(lessons, nowMinutes) }
    val currentIndex = moment.currentIndex
    val nextIndex = moment.nextIndex

    val activeLesson = when {
        currentIndex >= 0 -> lessons[currentIndex]
        nextIndex >= 0 -> lessons[nextIndex]
        else -> null
    }

    val state = when {
        currentIndex >= 0 -> {
            val l = lessons[currentIndex]
            val left = (l.endMin - nowMinutes).coerceAtLeast(0)
            val frac = ((nowMinutes - l.startMin).toFloat() / l.span.toFloat()).coerceIn(0f, 1f)
            val next = lessons.getOrNull(currentIndex + 1)?.let { n ->
                val tail = when {
                    n.tutor -> n.start
                    n.room.isNotBlank() -> "каб. ${n.room}"
                    else -> ""
                }
                if (tail.isNotEmpty()) "${n.displayShort} · $tail" else n.displayShort
            } ?: "последнее занятие"
            HeroState(
                eyebrow = "СЕЙЧАС ИДЁТ",
                title = l.subject,
                details = buildLessonMeta(l),
                next = "Далее: $next",
                ringValue = left.toString(),
                ringUnit = "мин",
                progress = frac
            )
        }
        moment.isBreak -> {
            val n = lessons[nextIndex]
            val left = moment.breakLeft(nowMinutes)
            HeroState(
                eyebrow = "ПЕРЕМЕНА · ДО ${n.start}",
                title = n.subject,
                details = buildLessonMeta(n),
                next = "Начнётся через ${ScheduleFormat.humanDuration(left)}",
                ringValue = left.toString(),
                ringUnit = "мин",
                progress = moment.breakProgress(nowMinutes)
            )
        }
        nextIndex >= 0 -> {
            val l = lessons[nextIndex]
            val until = (l.startMin - nowMinutes).coerceAtLeast(0)
            HeroState(
                eyebrow = "СЛЕДУЮЩЕЕ ЗАНЯТИЕ",
                title = l.subject,
                details = buildLessonMeta(l),
                next = "Начнётся через ${ScheduleFormat.humanDuration(until)}",
                ringValue = if (until >= 60) "${until / 60}ч" else until.toString(),
                ringUnit = if (until >= 60) "${until % 60}м" else "мин",
                progress = 0f
            )
        }
        else -> {
            HeroState(
                eyebrow = "ДЕНЬ ЗАВЕРШЁН",
                title = "Все занятия прошли",
                details = "Можно отдохнуть",
                next = "Ближайших занятий нет",
                ringValue = "✓",
                ringUnit = "",
                progress = 1f
            )
        }
    }

    val animatedProgress by animateFloatAsState(
        targetValue = state.progress,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "heroProgress"
    )
    val s = MaterialTheme.colorScheme
    val containerColor = when {
        currentIndex >= 0 -> s.primaryContainer
        moment.isBreak -> s.tertiaryContainer
        nextIndex >= 0 -> s.secondaryContainer
        else -> s.surfaceContainerHigh
    }
    val onContainer = when {
        currentIndex >= 0 -> s.onPrimaryContainer
        moment.isBreak -> s.onTertiaryContainer
        nextIndex >= 0 -> s.onSecondaryContainer
        else -> s.onSurface
    }
    val arcColor = if (moment.isBreak) s.tertiary else s.primary
    val trackColor = onContainer.copy(alpha = 0.20f)

    Surface(
        onClick = { activeLesson?.let(onOpenLesson) },
        enabled = activeLesson != null,
        modifier = modifier.fillMaxWidth(),
        shape = HeroCardShape,
        color = containerColor
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier.size(68.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    val strokeWidth = 6.5.dp.toPx()
                    drawCircle(color = trackColor, style = Stroke(width = strokeWidth))
                    if (animatedProgress > 0f) {
                        drawArc(
                            color = arcColor,
                            startAngle = -90f,
                            sweepAngle = animatedProgress * 360f,
                            useCenter = false,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        state.ringValue,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = onContainer
                    )
                    if (state.ringUnit.isNotEmpty()) {
                        Text(
                            state.ringUnit,
                            style = MaterialTheme.typography.labelSmall,
                            color = onContainer.copy(alpha = 0.80f)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    state.eyebrow,
                    style = MaterialTheme.typography.labelSmall,
                    color = onContainer.copy(alpha = 0.86f)
                )
                Text(
                    state.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = onContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    state.details,
                    style = MaterialTheme.typography.bodySmall,
                    color = onContainer.copy(alpha = 0.84f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    state.next,
                    style = MaterialTheme.typography.labelMedium,
                    color = onContainer.copy(alpha = 0.76f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private data class HeroState(
    val eyebrow: String,
    val title: String,
    val details: String,
    val next: String,
    val ringValue: String,
    val ringUnit: String,
    val progress: Float
)

@Composable
private fun LessonCard(
    item: DisplayLesson,
    nowMinutes: Int,
    onClick: () -> Unit,
    onTransfer: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    val lesson = item.lesson
    var menuOpen by remember { mutableStateOf(false) }
    val colors = lessonCardColors(
        isCurrent = item.isCurrent,
        isPast = item.isPast,
        isTutor = lesson.tutor
    )
    val badgeShape = when {
        item.isCurrent -> ActiveBadgeShape
        item.isPast -> CircleShape
        else -> NormalBadgeShape
    }

    Surface(
        onClick = onClick,
        shape = item.shape,
        color = colors.container
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Direct background(shape) instead of clip() avoids offscreen mask layers.
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .background(colors.badge, badgeShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "${item.number}",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.onBadge
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = null,
                            tint = if (item.isCurrent) colors.badge else colors.muted,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            lesson.subject,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (item.isCurrent || item.isNextOnBreak) {
                            Text(
                                if (item.isCurrent) "Сейчас" else "Следующий",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onChip,
                                modifier = Modifier
                                    .background(colors.chip, CircleShape)
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            lesson.time,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.muted
                        )
                        if (item.chipText != null) {
                            Text(
                                item.chipText,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onChip,
                                modifier = Modifier
                                    .background(colors.chip, CircleShape)
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }

                    if (lesson.short.isNotBlank() && lesson.short != lesson.subject) {
                        Text(
                            "В виджете: ${lesson.short}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.muted.copy(alpha = 0.72f)
                        )
                    }
                }

                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(
                            Icons.Rounded.MoreVert,
                            contentDescription = "Действия: ${lesson.subject}",
                            tint = colors.muted
                        )
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Копировать в другой день") },
                            onClick = {
                                menuOpen = false
                                onTransfer(false)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Перенести в другой день") },
                            onClick = {
                                menuOpen = false
                                onTransfer(true)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Удалить") },
                            leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
                            onClick = {
                                menuOpen = false
                                onDelete()
                            }
                        )
                    }
                }
            }

            if (item.isCurrent) {
                val progress = ((nowMinutes - lesson.startMin).toFloat() / lesson.span.toFloat()).coerceIn(0f, 1f)
                LinearProgressIndicator(
                    progress = { progress },
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.14f),
                    strokeCap = StrokeCap.Round,
                    gapSize = 4.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 12.dp)
                        .height(5.dp)
                )
            }
        }
    }
}

@Composable
private fun WidgetInfoRow(icon: ImageVector, title: String, text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(MaterialTheme.colorScheme.secondaryContainer, WidgetIconShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(
            modifier = Modifier.padding(start = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CardTab(
    profile: Profile,
    selectedDay: Int,
    today: Int,
    nowMinutes: Int,
    onDaySelected: (Int) -> Unit
) {
    Column(Modifier.fillMaxSize()) {
        DayChips(profile, selectedDay, today, onDaySelected)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val lessons = profile.lessonsFor(selectedDay)
            val isToday = selectedDay == today
            val palette = materialCardPalette()
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = HeroCardShape,
                color = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "Предпросмотр виджета",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    AndroidView(
                        factory = { ctx ->
                            CardPreviewView(ctx).apply {
                                setData(selectedDay, lessons, isToday, palette, nowMinutes)
                            }
                        },
                        update = { view ->
                            view.setData(selectedDay, lessons, isToday, palette, nowMinutes)
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            Surface(
                shape = HeroCardShape,
                color = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text("Доступные виджеты", style = MaterialTheme.typography.titleLarge)
                    WidgetInfoRow(
                        icon = Icons.Rounded.Today,
                        title = "Сегодня",
                        text = "Карточка на текущий день с живым кольцом прогресса"
                    )
                    WidgetInfoRow(
                        icon = Icons.Rounded.Schedule,
                        title = "Следующий урок",
                        text = "Компактная плашка с иконкой и оставшимся временем"
                    )
                    WidgetInfoRow(
                        icon = Icons.Rounded.DateRange,
                        title = "День недели",
                        text = "Меняет день автоматически или закрепляется за выбранным"
                    )
                    WidgetInfoRow(
                        icon = Icons.Rounded.Widgets,
                        title = "Вся неделя",
                        text = "Обзор всех дней с выделением сегодняшнего"
                    )
                    Text(
                        stringResource(R.string.widget_add_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(16.dp))
                            .padding(14.dp)
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

private fun buildLessonMeta(l: Lesson): String = buildString {
    append(l.time)
    when {
        l.tutor -> append(" · репетитор")
        l.room.isNotBlank() -> append(" · каб. ${l.room}")
    }
}

private fun lessonsCountText(n: Int, one: String, few: String, many: String): String {
    val mod10 = n % 10
    val mod100 = n % 100
    val word = when {
        mod10 == 1 && mod100 != 11 -> one
        mod10 in 2..4 && mod100 !in 12..14 -> few
        else -> many
    }
    return "$n $word"
}

private fun daySummary(lessons: Int, tutors: Int): String {
    val parts = listOfNotNull(
        lessons.takeIf { it > 0 }?.let { lessonsCountText(it, "урок", "урока", "уроков") },
        tutors.takeIf { it > 0 }?.let { lessonsCountText(it, "репетитор", "репетитора", "репетиторов") }
    )
    return if (parts.isEmpty()) "Выходной" else parts.joinToString(" · ")
}
