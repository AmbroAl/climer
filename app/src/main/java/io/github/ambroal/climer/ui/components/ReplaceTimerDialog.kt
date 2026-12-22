package io.github.ambroal.climer.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.ambroal.climer.R

/** Avviare altro mentre un timer o il cronometro è in corso lo ferma: prima si chiede. */
@Composable
fun ReplaceTimerDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    ConfirmDialog(
        stringResource(R.string.replace_timer_title),
        stringResource(R.string.replace_timer_text),
        stringResource(R.string.replace_timer_confirm),
        onConfirm,
        onDismiss
    )
}
