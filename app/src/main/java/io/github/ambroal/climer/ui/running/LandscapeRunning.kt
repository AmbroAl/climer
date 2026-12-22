package io.github.ambroal.climer.ui.running

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.ambroal.climer.R
import io.github.ambroal.climer.timer.phaseNameRes
import io.github.ambroal.climer.ui.components.BlackPill
import io.github.ambroal.climer.ui.components.CircleButton
import io.github.ambroal.climer.ui.components.FittedClock
import io.github.ambroal.climer.ui.components.FittingText
import io.github.ambroal.climer.ui.components.LandscapeFrame
import io.github.ambroal.climer.ui.components.MainPillButton
import io.github.ambroal.climer.ui.components.StatusBarIcons
import io.github.ambroal.climer.ui.theme.FinishedColor

/** Timer e blocchi in orizzontale: il colore della fase riempie lo schermo e il tempo è il più grande possibile. */
@Composable
fun LandscapeRunning(
    state: RunningUiState,
    phaseColor: Color,
    onPhase: Color,
    onClose: () -> Unit,
    onEditTimer: () -> Unit,
    onEditSounds: () -> Unit,
    onShowIntervals: () -> Unit,
    onToggle: () -> Unit,
    onRestart: () -> Unit
) {
    StatusBarIcons(dark = onPhase == Color.Black)
    LandscapeFrame(
        color = phaseColor,
        overlay = { PhaseFlash(state.currentIndex, enabled = state.settings.screenFlash) },
        top = {
            CircleButton(Icons.Default.Close, stringResource(R.string.action_stop), onPhase, onClose)
            MoreMenu(onEditTimer, onEditSounds) { open ->
                CircleButton(Icons.Default.MoreVert, stringResource(R.string.more_options), onPhase, open)
            }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { LoadPill(state) }
            // Largo almeno quanto i due pulsanti: la pillola resta al centro dello schermo.
            Box(Modifier.widthIn(min = 120.dp), contentAlignment = Alignment.CenterEnd) {
                if (!state.isFinished) {
                    Text(state.totalRemaining, color = onPhase, fontSize = 34.sp, fontWeight = FontWeight.Black, maxLines = 1)
                }
            }
        },
        bottom = {
            Box(Modifier.weight(1f)) { RoundText(state, onPhase) }
            NextText(state, onPhase, onShowIntervals)
            Row(Modifier.weight(1f), Arrangement.spacedBy(8.dp, Alignment.End), Alignment.CenterVertically) {
                CircleButton(Icons.Default.Replay, stringResource(R.string.restart_block), onPhase, onRestart)
                when {
                    state.isFinished -> MainPillButton(Icons.Default.Close, stringResource(R.string.close), onClose)
                    state.isRunning -> MainPillButton(Icons.Default.Pause, stringResource(R.string.action_pause), onToggle)
                    else -> MainPillButton(Icons.Default.PlayArrow, stringResource(R.string.action_resume), onToggle)
                }
            }
        }
    ) {
        val name = state.phaseType?.let { stringResource(phaseNameRes(it)) } ?: stringResource(R.string.speech_finished)
        FittedClock(name, state.phaseRemaining.takeUnless { state.isFinished }, onPhase, Modifier.weight(1f).fillMaxWidth())
    }
}

/** Mano e peso, con "CAMBIA" al cambio mano; senza carico il nome del timer. */
@Composable
private fun LoadPill(state: RunningUiState) {
    val load = state.banner?.let { loadText(it) }.orEmpty()
    val title = state.blockLabel?.let { stringResource(R.string.block_of, state.title, it) } ?: state.title
    val text = load.ifEmpty { title.uppercase() }
    if (text.isBlank()) return
    BlackPill {
        if (load.isNotEmpty() && state.banner?.change == true) {
            Text(
                stringResource(R.string.notification_change).uppercase(),
                color = FinishedColor,
                fontSize = 20.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1
            )
        }
        FittingText(text, Color.White, maxSp = 34)
    }
}

@Composable
private fun RoundText(state: RunningUiState, color: Color) {
    val progress = state.progress ?: return
    val round = stringResource(R.string.round_of, progress.round, progress.rounds)
    val cycle = if (progress.cycles > 1) stringResource(R.string.cycle_of, progress.cycle, progress.cycles) else null
    FittingText(listOfNotNull(round, cycle).joinToString(" · "), color, maxSp = 26)
}

/** "Poi RIPOSA": toccandolo si vedono tutti gli intervalli. */
@Composable
private fun NextText(state: RunningUiState, color: Color, onShowIntervals: () -> Unit) {
    if (state.isFinished) return
    val next = state.nextType?.let { stringResource(phaseNameRes(it)) } ?: state.nextBlockName
    Box(
        Modifier
            .heightIn(min = 48.dp)
            .widthIn(max = 260.dp)
            .clickable(onClickLabel = stringResource(R.string.see_intervals), role = Role.Button, onClick = onShowIntervals)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        val text = next?.let { stringResource(R.string.notification_next, it.uppercase()) } ?: stringResource(R.string.see_intervals)
        FittingText(text, color, maxSp = 20)
    }
}
