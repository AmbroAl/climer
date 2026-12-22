package io.github.ambroal.climer.timer

/** Il cronometro usa il motore del timer con un'unica fase molto lunga: oltre le 100 ore si ferma. */
const val STOPWATCH_MAX_MS = 100L * 3_600_000

fun stopwatchPhases(): List<Phase> = listOf(Phase(PhaseType.WORK, STOPWATCH_MAX_MS, 0, 0))

/**
 * Avviso a ogni multiplo di [everyMs] attraversato tra [prevElapsed] ed [elapsed]; dopo un salto lungo
 * (app chiusa, schermo spento) un solo avviso con il conteggio attuale, non una raffica.
 */
fun stopwatchCues(prevElapsed: Long?, elapsed: Long, everyMs: Long): List<Cue> {
    if (prevElapsed == null || everyMs <= 0) return emptyList()
    val before = prevElapsed / everyMs
    val now = elapsed / everyMs
    return if (now > before) listOf(Cue.Interval(now.toInt())) else emptyList()
}

/** Il display mostra i decimi: ci si sveglia a ogni decimo esatto (gli avvisi, a secondi interi, cadono lì). */
fun nextStopwatchDelayMs(elapsed: Long): Long = 100 - elapsed % 100

data class LapRow(val number: Int, val splitMs: Long, val totalMs: Long)

/** Giri dal più recente: per ognuno il tempo del giro e il totale. */
fun lapRows(laps: List<Long>): List<LapRow> =
    laps.mapIndexed { i, total -> LapRow(i + 1, total - (laps.getOrNull(i - 1) ?: 0), total) }.reversed()

/** Tempo a cui scatterà il prossimo avviso; null se gli avvisi sono spenti. */
fun nextAlertMs(ui: RunningUi): Long? = if (ui.alertEveryMs > 0) (ui.elapsedMs / ui.alertEveryMs + 1) * ui.alertEveryMs else null
