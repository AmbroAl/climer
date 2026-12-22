package io.github.ambroal.climer.ui.nav

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.ambroal.climer.R
import io.github.ambroal.climer.timer.RunMode
import io.github.ambroal.climer.timer.phaseNameRes
import io.github.ambroal.climer.ui.components.ConfirmDialog
import kotlinx.coroutines.launch

/**
 * Legge il tempo da sé: a ogni secondo si ridisegna la barra, non tutta l'app.
 * [lowest] = sotto non c'è altro: va lasciato libero lo spazio dei tasti di sistema.
 */
@Composable
fun RunningTimerBar(viewModel: AppViewModel, onOpen: () -> Unit, lowest: Boolean) {
    val state by viewModel.bar.collectAsStateWithLifecycle()
    val bar = state ?: return
    val scope = rememberCoroutineScope()
    var confirm by rememberSaveable { mutableStateOf(false) }
    RunningTimerBar(bar, onOpen, lowest, onClose = {
        scope.launch { confirm = !viewModel.requestClose() }
    })
    if (confirm) {
        val stopwatch = bar.mode == RunMode.STOPWATCH
        ConfirmDialog(
            title = stringResource(if (stopwatch) R.string.close_stopwatch_title else R.string.stop_timer_title),
            text = stringResource(if (stopwatch) R.string.close_stopwatch_text else R.string.stop_timer_text),
            confirmLabel = stringResource(if (stopwatch) R.string.close else R.string.action_stop),
            onConfirm = viewModel::close,
            onDismiss = { confirm = false }
        )
    }
}

@Composable
private fun RunningTimerBar(bar: RunningBarState, onOpen: () -> Unit, lowest: Boolean, onClose: () -> Unit) {
    val content = MaterialTheme.colorScheme.onPrimary
    Row(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.primary)
            .clickable(onClickLabel = stringResource(R.string.back_to_timer), role = Role.Button, onClick = onOpen)
            .then(if (lowest) Modifier.navigationBarsPadding() else Modifier)
            .padding(start = 16.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.Timer, contentDescription = null, tint = content)
        Row(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(
                bar.title,
                color = content,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            // Il nome si accorcia, fase e tempo no.
            val phase = when {
                bar.phase != null -> stringResource(phaseNameRes(bar.phase))
                bar.mode == RunMode.TIMER -> stringResource(R.string.speech_finished)
                else -> null
            }
            Text(
                listOfNotNull(phase, bar.time.ifEmpty { null }).joinToString(" ", prefix = " · "),
                color = content,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
        IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.close), tint = content)
        }
    }
}
