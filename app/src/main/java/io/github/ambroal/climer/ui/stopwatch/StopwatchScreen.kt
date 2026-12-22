package io.github.ambroal.climer.ui.stopwatch

import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.ambroal.climer.R
import io.github.ambroal.climer.data.db.entity.StopwatchRecordEntity
import io.github.ambroal.climer.data.settings.AppSettings
import io.github.ambroal.climer.domain.format.formatClock
import io.github.ambroal.climer.domain.format.formatStopwatch
import io.github.ambroal.climer.timer.LapRow
import io.github.ambroal.climer.ui.components.ConfirmDialog
import io.github.ambroal.climer.ui.components.DurationPickerDialog
import io.github.ambroal.climer.ui.components.NotificationPermissionRequest
import io.github.ambroal.climer.ui.components.ReplaceTimerDialog
import io.github.ambroal.climer.ui.components.fittingFontSize
import io.github.ambroal.climer.ui.components.isLandscape
import io.github.ambroal.climer.ui.theme.Palette
import io.github.ambroal.climer.ui.theme.contentColorFor

@Composable
fun StopwatchScreen(onOpenSettings: () -> Unit, viewModel: StopwatchViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var pickInterval by rememberSaveable { mutableStateOf(false) }
    var confirmClose by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf<Long?>(null) }
    var deleting by rememberSaveable { mutableStateOf<Long?>(null) }
    val view = LocalView.current
    DisposableEffect(state.running, state.settings.keepScreenOn) {
        view.keepScreenOn = state.running && state.settings.keepScreenOn
        onDispose { view.keepScreenOn = false }
    }
    if (state.active) NotificationPermissionRequest()
    val (background, content) = stopwatchColors(state)
    if (isLandscape()) {
        LandscapeStopwatch(
            state,
            background,
            content,
            onClose = { confirmClose = true },
            onOpenSettings = onOpenSettings,
            onPickInterval = { pickInterval = true },
            onToggle = viewModel::toggle,
            onLap = viewModel::lap,
            onSave = viewModel::startSave,
            onReset = viewModel::reset
        ) { button -> AlertMenu(state.settings, viewModel::update, button) }
    } else {
        Scaffold(
            topBar = {
                TopBar(state.active, onClose = { confirmClose = true }, onOpenSettings = onOpenSettings) { button ->
                    AlertMenu(state.settings, viewModel::update, button)
                }
            }
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding)) {
                TimeArea(state.elapsedMs, background, content, Modifier.fillMaxWidth().height(200.dp))
                Controls(
                    state,
                    onToggle = viewModel::toggle,
                    onLap = viewModel::lap,
                    onSave = viewModel::startSave,
                    onReset = viewModel::reset,
                    modifier = Modifier.fillMaxWidth()
                )
                AlertRow(
                    state.settings,
                    onPickInterval = { pickInterval = true },
                    onAlertOn = viewModel::setAlertOn,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                )
                LapsAndRecords(state, onEdit = { editing = it.id }, onDelete = { deleting = it.id }, Modifier.weight(1f))
            }
        }
    }
    state.saving?.let {
        SavedTimeDialog(
            stringResource(R.string.save_time_title, formatStopwatch(it.elapsedMs)),
            name = "",
            note = "",
            onConfirm = viewModel::confirmSave,
            onDismiss = viewModel::dismissSave
        )
    }
    state.records.find { it.id == editing }?.let { record ->
        SavedTimeDialog(formatStopwatch(record.elapsedMs), record.name, record.note, onConfirm = { name, note ->
            viewModel.editRecord(record.id, name, note)
            editing = null
        }, onDismiss = { editing = null })
    }
    state.records.find { it.id == deleting }?.let { record ->
        ConfirmDialog(
            stringResource(R.string.delete_time_title),
            stringResource(R.string.delete_time_text, record.name),
            stringResource(R.string.delete),
            { viewModel.deleteRecord(record.id) }
        ) { deleting = null }
    }
    if (pickInterval) {
        DurationPickerDialog(stringResource(R.string.alert_every), state.settings.stopwatchAlertSec, { pickInterval = false }) {
            viewModel.setAlertEvery(it)
        }
    }
    if (confirmClose) {
        ConfirmDialog(
            stringResource(R.string.close_stopwatch_title),
            stringResource(R.string.close_stopwatch_text),
            stringResource(R.string.close),
            viewModel::reset
        ) { confirmClose = false }
    }
    if (state.confirmReplace) {
        ReplaceTimerDialog(viewModel::confirmReplace, viewModel::dismissReplace)
    }
}

/** Stessa testata dei timer: X rossa a sinistra per chiudere tutto, ⋮ accanto con le opzioni dell'avviso. */
@Composable
private fun TopBar(
    active: Boolean,
    onClose: () -> Unit,
    onOpenSettings: () -> Unit,
    menu: @Composable (button: @Composable (onOpen: () -> Unit) -> Unit) -> Unit
) {
    Row(Modifier.fillMaxWidth().background(Color.Black).statusBarsPadding().height(96.dp)) {
        Box(
            Modifier
                .width(120.dp)
                .fillMaxHeight()
                .background(CloseRed.copy(alpha = if (active) 1f else 0.35f))
                .clickable(enabled = active, role = Role.Button, onClick = onClose),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.Close,
                contentDescription = stringResource(R.string.close),
                tint = Color.White.copy(alpha = if (active) 1f else 0.5f),
                modifier = Modifier.size(40.dp)
            )
        }
        Box(Modifier.fillMaxHeight(), contentAlignment = Alignment.Center) {
            menu { open ->
                IconButton(onClick = open, modifier = Modifier.size(64.dp)) {
                    Icon(
                        Icons.Default.MoreVert,
                        contentDescription = stringResource(R.string.more_options),
                        tint = Color.White,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
        }
        Text(
            stringResource(R.string.stopwatch).uppercase(),
            color = Color.White,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.weight(1f).align(Alignment.CenterVertically)
        )
        IconButton(onClick = onOpenSettings, modifier = Modifier.align(Alignment.CenterVertically)) {
            Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.settings), tint = Color.White)
        }
    }
}

private val CloseRed = Color(0xFFE53935)

/** Il menu resta aperto a ogni scelta: di solito si accendono o spengono più opzioni di seguito. */
@Composable
private fun AlertMenu(s: AppSettings, onUpdate: ((AppSettings) -> AppSettings) -> Unit, button: @Composable (onOpen: () -> Unit) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        button { open = true }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            Text(
                stringResource(R.string.alert_on_each),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
            AlertMenuItem(R.string.alert_sound, Icons.AutoMirrored.Filled.VolumeUp, s.stopwatchSound) {
                onUpdate { it.copy(stopwatchSound = !it.stopwatchSound) }
            }
            AlertMenuItem(R.string.alert_voice, Icons.Default.RecordVoiceOver, s.stopwatchVoice) {
                onUpdate { it.copy(stopwatchVoice = !it.stopwatchVoice) }
            }
            AlertMenuItem(R.string.vibration, Icons.Default.Vibration, s.stopwatchVibrate) {
                onUpdate { it.copy(stopwatchVibrate = !it.stopwatchVibrate) }
            }
            AlertMenuItem(R.string.alert_color, Icons.Default.Palette, s.stopwatchColor) {
                onUpdate { it.copy(stopwatchColor = !it.stopwatchColor) }
            }
        }
    }
}

@Composable
private fun AlertMenuItem(@StringRes label: Int, icon: ImageVector, checked: Boolean, onToggle: () -> Unit) {
    DropdownMenuItem(
        text = { Text(stringResource(label)) },
        leadingIcon = { Icon(icon, contentDescription = null) },
        trailingIcon = { Checkbox(checked = checked, onCheckedChange = null) },
        onClick = onToggle
    )
}

/** Sfondo e testo: a ogni avviso si passa al colore successivo della palette, un cambio visibile anche da lontano. */
@Composable
private fun stopwatchColors(state: StopwatchUiState): Pair<Color, Color> {
    val colored = state.settings.stopwatchColor && state.alertCount > 0
    val target = if (colored) {
        Color(Palette[(state.alertCount - 1) % Palette.size])
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    val background by animateColorAsState(target, label = "stopwatchBackground")
    return background to if (colored) contentColorFor(background) else Color.White
}

@Composable
private fun TimeArea(elapsedMs: Long, background: Color, content: Color, modifier: Modifier) {
    BoxWithConstraints(modifier.background(background), contentAlignment = Alignment.Center) {
        val text = formatStopwatch(elapsedMs)
        val size = fittingFontSize(text, maxWidth, FontWeight.Black).coerceAtMost(maxHeight.value * 0.6f).coerceAtMost(160f).sp
        Text(text, color = content, fontSize = size, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false)
    }
}

/** Mentre scorre Giro e Pausa; in pausa Azzera, Salva e Riprendi. */
@Composable
private fun Controls(
    state: StopwatchUiState,
    onToggle: () -> Unit,
    onLap: () -> Unit,
    onSave: () -> Unit,
    onReset: () -> Unit,
    modifier: Modifier
) {
    Row(modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        val button = Modifier.weight(1f).height(64.dp)
        val padding = PaddingValues(horizontal = 4.dp)
        if (state.running) {
            OutlinedButton(onLap, button, contentPadding = padding) { ControlLabel(Icons.Default.Flag, R.string.lap) }
        } else {
            OutlinedButton(onReset, button, enabled = state.active, contentPadding = padding) {
                ControlLabel(Icons.Default.Replay, R.string.reset)
            }
        }
        if (state.active && !state.running) {
            OutlinedButton(onSave, button, enabled = !state.saved, contentPadding = padding) {
                if (state.saved) ControlLabel(Icons.Default.Check, R.string.saved) else ControlLabel(Icons.Default.Save, R.string.save)
            }
        }
        Button(onToggle, button, contentPadding = padding) {
            when {
                state.running -> ControlLabel(Icons.Default.Pause, R.string.action_pause)
                state.active -> ControlLabel(Icons.Default.PlayArrow, R.string.action_resume)
                else -> ControlLabel(Icons.Default.PlayArrow, R.string.start)
            }
        }
    }
}

/** Icona sopra il testo: così tre pulsanti stanno in riga anche sui telefoni stretti. */
@Composable
private fun ControlLabel(icon: ImageVector, @StringRes label: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, contentDescription = null)
        Text(stringResource(label), maxLines = 1)
    }
}

@Composable
private fun AlertRow(s: AppSettings, onPickInterval: () -> Unit, onAlertOn: (Boolean) -> Unit, modifier: Modifier) {
    Card(
        onClick = onPickInterval,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = modifier
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.alert_every), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text(
                formatClock(s.stopwatchAlertSec * 1_000L),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = if (s.stopwatchAlertOn) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Switch(checked = s.stopwatchAlertOn, onCheckedChange = onAlertOn, modifier = Modifier.padding(start = 16.dp))
        }
    }
}

@Composable
private fun LapsAndRecords(
    state: StopwatchUiState,
    onEdit: (StopwatchRecordEntity) -> Unit,
    onDelete: (StopwatchRecordEntity) -> Unit,
    modifier: Modifier
) {
    var expanded by rememberSaveable { mutableStateOf<Long?>(null) }
    LazyColumn(modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
        items(state.laps, key = { "lap${it.number}" }) { lap ->
            LapLine(lap)
            HorizontalDivider()
        }
        if (state.records.isNotEmpty()) {
            item(key = "title") {
                Text(
                    stringResource(R.string.saved_times).uppercase(),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 16.dp, bottom = 8.dp).semantics { heading() }
                )
            }
        }
        items(state.records, key = { it.id }) { record ->
            SavedTimeCard(
                record,
                expanded = expanded == record.id,
                onToggle = { expanded = record.id.takeIf { it != expanded } },
                onEdit = { onEdit(record) },
                onDelete = { onDelete(record) },
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
    }
}

/** Una riga con numero del giro, tempo del giro e totale. */
@Composable
internal fun LapLine(lap: LapRow) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.lap_n, lap.number), modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        Text(
            formatStopwatch(lap.splitMs),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            Text(formatStopwatch(lap.totalMs), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
