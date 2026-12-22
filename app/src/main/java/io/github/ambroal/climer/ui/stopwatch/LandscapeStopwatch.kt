package io.github.ambroal.climer.ui.stopwatch

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.ambroal.climer.R
import io.github.ambroal.climer.domain.format.formatClock
import io.github.ambroal.climer.domain.format.formatStopwatch
import io.github.ambroal.climer.ui.components.CircleButton
import io.github.ambroal.climer.ui.components.FittedClock
import io.github.ambroal.climer.ui.components.FittingText
import io.github.ambroal.climer.ui.components.LandscapeFrame
import io.github.ambroal.climer.ui.components.MainPillButton
import io.github.ambroal.climer.ui.components.StatusBarIcons

/** Cronometro in orizzontale, nello stesso stile dei timer. L'elenco dei giri e dei tempi salvati resta in verticale. */
@Composable
fun LandscapeStopwatch(
    state: StopwatchUiState,
    color: Color,
    content: Color,
    onClose: () -> Unit,
    onOpenSettings: () -> Unit,
    onPickInterval: () -> Unit,
    onToggle: () -> Unit,
    onLap: () -> Unit,
    onSave: () -> Unit,
    onReset: () -> Unit,
    menu: @Composable (button: @Composable (onOpen: () -> Unit) -> Unit) -> Unit
) {
    StatusBarIcons(dark = content == Color.Black)
    LandscapeFrame(
        color = color,
        top = {
            CircleButton(Icons.Default.Close, stringResource(R.string.close), content, onClose, enabled = state.active)
            menu { open -> CircleButton(Icons.Default.MoreVert, stringResource(R.string.more_options), content, open) }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                FittingText(stringResource(R.string.stopwatch).uppercase(), content, maxSp = 26)
            }
            Box(Modifier.widthIn(min = 120.dp), contentAlignment = Alignment.CenterEnd) {
                CircleButton(Icons.Default.Settings, stringResource(R.string.settings), content, onOpenSettings)
            }
        },
        bottom = {
            Box(Modifier.weight(1f)) {
                state.laps.firstOrNull()?.let {
                    FittingText(stringResource(R.string.lap_summary, it.number, formatStopwatch(it.splitMs)), content, maxSp = 26)
                }
            }
            NextAlert(state, content, onPickInterval)
            Box(Modifier.weight(0.1f))
            if (state.running) {
                CircleButton(Icons.Default.Flag, stringResource(R.string.lap), content, onLap)
                MainPillButton(Icons.Default.Pause, stringResource(R.string.action_pause), onToggle)
            } else {
                if (state.active) {
                    CircleButton(Icons.Default.Replay, stringResource(R.string.reset), content, onReset)
                    if (state.saved) {
                        CircleButton(Icons.Default.Check, stringResource(R.string.saved), content, onSave, enabled = false)
                    } else {
                        CircleButton(Icons.Default.Save, stringResource(R.string.save), content, onSave)
                    }
                }
                val label = stringResource(if (state.active) R.string.action_resume else R.string.start)
                MainPillButton(Icons.Default.PlayArrow, label, onToggle)
            }
        }
    ) {
        FittedClock(null, formatStopwatch(state.elapsedMs), content, Modifier.weight(1f).fillMaxWidth())
    }
}

/** Il prossimo avviso; toccandolo si cambia l'intervallo. */
@Composable
private fun NextAlert(state: StopwatchUiState, color: Color, onPickInterval: () -> Unit) {
    val next = state.nextAlertMs
    val text = when {
        !state.settings.stopwatchAlertOn -> stringResource(R.string.alert_off)
        next != null -> stringResource(R.string.next_alert_at, formatClock(next))
        else -> "${stringResource(R.string.alert_every)} ${formatClock(state.settings.stopwatchAlertSec * 1_000L)}"
    }
    Box(
        Modifier
            .heightIn(min = 48.dp)
            .clickable(onClickLabel = stringResource(R.string.alert_every), role = Role.Button, onClick = onPickInterval)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) { FittingText(text, color, maxSp = 20) }
}
