package io.github.ambroal.climer.ui.stopwatch

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.ambroal.climer.R
import io.github.ambroal.climer.data.db.entity.StopwatchRecordEntity
import io.github.ambroal.climer.domain.format.formatDate
import io.github.ambroal.climer.domain.format.formatStopwatch
import io.github.ambroal.climer.timer.lapRows
import io.github.ambroal.climer.ui.components.MenuAction
import io.github.ambroal.climer.ui.components.OverflowMenu
import java.time.Instant
import java.time.ZoneId

/** Un tempo salvato; toccandolo si aprono nota e giri. */
@Composable
fun SavedTimeCard(
    record: StopwatchRecordEntity,
    expanded: Boolean,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onToggle,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(record.name, fontWeight = FontWeight.Bold, maxLines = if (expanded) 4 else 1, overflow = TextOverflow.Ellipsis)
                val date = formatDate(Instant.ofEpochMilli(record.savedAt).atZone(ZoneId.systemDefault()).toLocalDate())
                val laps = record.laps.size.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.laps_count, it, it) }
                Text(
                    listOfNotNull(date, laps).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                formatStopwatch(record.elapsedMs),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 12.dp)
            )
            OverflowMenu(listOf(MenuAction(stringResource(R.string.edit), onEdit), MenuAction(stringResource(R.string.delete), onDelete)))
        }
        if (expanded) {
            Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp)) {
                if (record.note.isNotEmpty()) Text(record.note, Modifier.padding(bottom = 8.dp))
                lapRows(record.laps).forEach { LapLine(it) }
            }
        }
    }
}

/** Nome e nota di un tempo, sia per salvarlo sia per modificarlo. */
@Composable
fun SavedTimeDialog(title: String, name: String, note: String, onConfirm: (name: String, note: String) -> Unit, onDismiss: () -> Unit) {
    var newName by rememberSaveable { mutableStateOf(name) }
    var newNote by rememberSaveable { mutableStateOf(note) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.name)) },
                    placeholder = { Text(stringResource(R.string.stopwatch)) }
                )
                OutlinedTextField(
                    value = newNote,
                    onValueChange = { newNote = it },
                    maxLines = 4,
                    label = { Text(stringResource(R.string.note)) }
                )
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(newName, newNote) }) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}
