package io.github.ambroal.climer.ui.stopwatch

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.ambroal.climer.data.db.entity.StopwatchRecordEntity
import io.github.ambroal.climer.data.repo.StopwatchRecordRepository
import io.github.ambroal.climer.data.settings.AppSettings
import io.github.ambroal.climer.data.settings.SettingsRepository
import io.github.ambroal.climer.data.settings.stopwatchAlertEverySec
import io.github.ambroal.climer.domain.interval.IntervalConfig
import io.github.ambroal.climer.timer.ActiveRun
import io.github.ambroal.climer.timer.LapRow
import io.github.ambroal.climer.timer.RunMode
import io.github.ambroal.climer.timer.TimerController
import io.github.ambroal.climer.timer.TimerRunState
import io.github.ambroal.climer.timer.lapRows
import io.github.ambroal.climer.timer.nextAlertMs
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class StopwatchUiState(
    val active: Boolean = false,
    val running: Boolean = false,
    val elapsedMs: Long = 0,
    val laps: List<LapRow> = emptyList(),
    val alertCount: Int = 0,
    /** Tempo a cui scatta il prossimo avviso; null a cronometro fermo o con gli avvisi spenti. */
    val nextAlertMs: Long? = null,
    /** C'è un timer (non il cronometro) in corso: avviare il cronometro lo sostituirebbe. */
    val confirmReplace: Boolean = false,
    val settings: AppSettings = AppSettings(),
    val records: List<StopwatchRecordEntity> = emptyList(),
    /** Il tempo in pausa è già tra quelli salvati. */
    val saved: Boolean = false,
    /** Tempo da salvare mentre si scelgono nome e nota: resta quello anche se il cronometro riparte dalla notifica. */
    val saving: PendingRecord? = null
)

data class PendingRecord(val elapsedMs: Long, val laps: List<Long>)

private const val DEFAULT_NAME = "Cronometro"

@HiltViewModel
class StopwatchViewModel @Inject constructor(
    private val controller: TimerController,
    private val settingsRepo: SettingsRepository,
    private val recordsRepo: StopwatchRecordRepository
) : ViewModel() {
    private val confirm = MutableStateFlow(false)
    private val saving = MutableStateFlow<PendingRecord?>(null)

    val state: StateFlow<StopwatchUiState> = combine(
        controller.state,
        settingsRepo.settings,
        confirm,
        // Il cronometro non aspetta il database: i tempi salvati arrivano quando sono pronti.
        recordsRepo.observeAll().onStart { emit(emptyList()) },
        saving
    ) { ui, s, c, records, pending ->
        val sw = ui?.takeIf { it.mode == RunMode.STOPWATCH }
        StopwatchUiState(
            active = sw != null,
            running = sw?.snapshot?.isRunning == true,
            elapsedMs = sw?.elapsedMs ?: 0,
            laps = lapRows(sw?.laps.orEmpty()),
            alertCount = sw?.alertCount ?: 0,
            nextAlertMs = sw?.let(::nextAlertMs),
            confirmReplace = c,
            settings = s,
            records = records,
            saved = sw != null && !sw.snapshot.isRunning && records.any { it.elapsedMs == sw.elapsedMs && it.laps == sw.laps },
            saving = pending
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, StopwatchUiState())

    private val isStopwatch get() = controller.state.value?.mode == RunMode.STOPWATCH

    fun toggle() {
        when {
            isStopwatch -> controller.togglePause()
            controller.isInProgress() -> confirm.value = true
            else -> startNew()
        }
    }

    fun confirmReplace() {
        confirm.value = false
        startNew()
    }

    fun dismissReplace() {
        confirm.value = false
    }

    private fun startNew() {
        val every = state.value.settings.stopwatchAlertEverySec
        controller.start(ActiveRun(DEFAULT_NAME, IntervalConfig(), TimerRunState(), mode = RunMode.STOPWATCH, alertEverySec = every))
    }

    fun lap() {
        if (isStopwatch) controller.lap()
    }

    fun reset() {
        if (isStopwatch) controller.stop()
    }

    fun startSave() {
        val ui = controller.state.value?.takeIf { isStopwatch && !it.snapshot.isRunning } ?: return
        if (!state.value.saved) saving.value = PendingRecord(ui.elapsedMs, ui.laps)
    }

    fun dismissSave() {
        saving.value = null
    }

    fun confirmSave(name: String, note: String) {
        // Svuotato subito: un doppio tocco sulla conferma non salva due volte.
        val pending = saving.value ?: return
        saving.value = null
        viewModelScope.launch { recordsRepo.save(cleanName(name), note.trim(), pending.elapsedMs, pending.laps) }
    }

    fun editRecord(id: Long, name: String, note: String) {
        viewModelScope.launch { recordsRepo.edit(id, cleanName(name), note.trim()) }
    }

    fun deleteRecord(id: Long) {
        viewModelScope.launch { recordsRepo.delete(id) }
    }

    private fun cleanName(name: String) = name.trim().ifEmpty { DEFAULT_NAME }

    fun setAlertOn(on: Boolean) = updateAlert { it.copy(stopwatchAlertOn = on) }

    /** Zero spegne l'avviso ma tiene l'intervallo di prima, così riaccendendolo si ritrova. */
    fun setAlertEvery(seconds: Int) = updateAlert {
        if (seconds > 0) it.copy(stopwatchAlertOn = true, stopwatchAlertSec = seconds) else it.copy(stopwatchAlertOn = false)
    }

    private fun updateAlert(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch {
            var updated: AppSettings? = null
            settingsRepo.update { transform(it).also { new -> updated = new } }
            val every = updated?.stopwatchAlertEverySec ?: return@launch
            if (isStopwatch) controller.setAlertEvery(every)
        }
    }

    fun update(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch { settingsRepo.update(transform) }
    }
}
