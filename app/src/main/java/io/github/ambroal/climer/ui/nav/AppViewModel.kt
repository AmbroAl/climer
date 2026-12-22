package io.github.ambroal.climer.ui.nav

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.ambroal.climer.data.repo.TimerRepository
import io.github.ambroal.climer.data.repo.WorkoutRepository
import io.github.ambroal.climer.data.settings.SettingsRepository
import io.github.ambroal.climer.domain.format.formatClock
import io.github.ambroal.climer.domain.format.formatStopwatch
import io.github.ambroal.climer.timer.PhaseType
import io.github.ambroal.climer.timer.RunMode
import io.github.ambroal.climer.timer.RunningUi
import io.github.ambroal.climer.timer.TimerController
import io.github.ambroal.climer.ui.running.discardIfUnstarted
import io.github.ambroal.climer.ui.timers.startSavedTimer
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** Ciò che mostra la barra "in corso": [phase] manca nel cronometro e a timer finito. */
data class RunningBarState(val title: String, val mode: RunMode, val phase: PhaseType?, val time: String)

private fun runningBarState(ui: RunningUi): RunningBarState {
    val phase = ui.snapshot.phase?.type
    return if (ui.mode == RunMode.STOPWATCH) {
        RunningBarState(ui.title, ui.mode, null, formatStopwatch(ui.elapsedMs).substringBefore('.'))
    } else {
        RunningBarState(ui.title, ui.mode, phase, if (phase == null) "" else formatClock(ui.snapshot.phaseRemainingMs))
    }
}

@HiltViewModel
class AppViewModel @Inject constructor(
    private val controller: TimerController,
    private val settings: SettingsRepository,
    private val timers: TimerRepository,
    private val workouts: WorkoutRepository
) : ViewModel() {
    private var launched = false

    /** Serve a mostrare "Timer in corso" ovunque, così uscire dalla schermata del timer non fa perdere mano e peso. */
    val timerActive: StateFlow<Boolean> = controller.state
        .map { it != null }
        .stateIn(viewModelScope, SharingStarted.Eagerly, controller.state.value != null)

    /** Timer o cronometro in corso: decide dove porta la barra "in corso" e la notifica. */
    val activeMode: StateFlow<RunMode?> = controller.state
        .map { it?.mode }
        .stateIn(viewModelScope, SharingStarted.Eagerly, controller.state.value?.mode)

    val bar: StateFlow<RunningBarState?> = controller.state
        .map { it?.let(::runningBarState) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, controller.state.value?.let(::runningBarState))

    /** La ✕ della barra. False se c'è qualcosa da perdere: prima di [close] va chiesta conferma. */
    suspend fun requestClose(): Boolean {
        val ui = controller.state.value ?: return true
        if (ui.snapshot.isFinished && ui.nextBlockName == null) {
            controller.stop()
            return true
        }
        return discardIfUnstarted(controller, workouts)
    }

    fun close() = controller.stop()

    /** All'avvio: riprende un timer interrotto, oppure apre l'ultimo timer se richiesto. True se c'è un timer da mostrare. */
    suspend fun onAppStart(): Boolean {
        if (launched) return false
        launched = true
        controller.restoreIfAny()
        if (controller.state.value != null) return true
        val s = settings.settings.first()
        val last = s.lastTimerId?.takeIf { s.openLastTimer }?.let { timers.get(it) } ?: return false
        startSavedTimer(controller, last, autoStart = false)
        return true
    }
}
