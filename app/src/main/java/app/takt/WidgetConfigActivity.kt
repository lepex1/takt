package app.takt

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import app.takt.ui.TaktTheme
import app.takt.ui.materialCardPalette
import app.takt.widget.WidgetPrefs
import app.takt.widget.WidgetScheduler
import app.takt.widget.WidgetType
import app.takt.widget.WidgetUpdater
import java.time.ZonedDateTime

/** Configuration screen shown by the launcher when the weekday widget is added. */
class WidgetConfigActivity : ComponentActivity() {
    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)
        appWidgetId = intent?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        setContent {
            TaktTheme {
                WidgetConfigScreen(
                    initialDay = WidgetPrefs.getDay(this, appWidgetId),
                    onSave = { day ->
                        WidgetPrefs.setDay(this, appWidgetId, day)
                        val clock = ZonedDateTime.now()
                        WidgetUpdater.updateWidgets(this, WidgetType.DAY, intArrayOf(appWidgetId), clock)
                        WidgetScheduler.scheduleNext(this, clock)
                        val result = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                        setResult(RESULT_OK, result)
                        finish()
                    },
                    onCancel = { finish() }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun WidgetConfigScreen(initialDay: Int, onSave: (Int) -> Unit, onCancel: () -> Unit) {
    val context = LocalContext.current
    val repo = remember(context) { ScheduleRepository.get(context) }
    val data by repo.data.collectAsState()
    val profile = data.activeProfile()

    // 0 = automatic "today" mode, 1..7 = pinned weekday.
    var mode by remember { mutableStateOf(initialDay.coerceIn(WidgetPrefs.AUTO_DAY, 7)) }
    val today = ScheduleFormat.todayDayOfWeek()
    val previewDay = if (mode == WidgetPrefs.AUTO_DAY) today else mode
    val lessons = profile.lessonsFor(previewDay)
    val palette = materialCardPalette()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("День недели") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                "Какой день показывать",
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                "По умолчанию виджет показывает расписание на сегодня и сам меняет день недели: во вторник — на вторник, в среду — на среду.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                DayOption(
                    label = "Сегодня (авто)",
                    selected = mode == WidgetPrefs.AUTO_DAY,
                    onClick = { mode = WidgetPrefs.AUTO_DAY }
                )
                for (d in 1..7) {
                    DayOption(
                        label = ScheduleFormat.fullDay(d),
                        selected = mode == d,
                        onClick = { mode = d }
                    )
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val caption = if (mode == WidgetPrefs.AUTO_DAY) {
                        "Предпросмотр • сегодня, ${ScheduleFormat.fullDay(previewDay).lowercase()}"
                    } else {
                        "Предпросмотр • ${ScheduleFormat.fullDay(previewDay).lowercase()}"
                    }
                    Text(
                        caption,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    AndroidView(
                        factory = { ctx ->
                            CardPreviewView(ctx).apply {
                                setData(previewDay, lessons, previewDay == today, palette)
                            }
                        },
                        update = { view ->
                            view.setData(previewDay, lessons, previewDay == today, palette)
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Text(
                "Виджет использует активный профиль «${profile.name}». Смена профиля в приложении сразу обновляет все виджеты.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) {
                    Text("Отмена")
                }
                Button(onClick = { onSave(mode) }, modifier = Modifier.weight(1f)) {
                    Text("Сохранить")
                }
            }
        }
    }
}

@Composable
private fun DayOption(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = if (selected) {
            {
                Icon(
                    Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(FilterChipDefaults.IconSize)
                )
            }
        } else {
            null
        }
    )
}
