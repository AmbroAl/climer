package io.github.ambroal.climer.timer

import android.content.Context
import io.github.ambroal.climer.R
import io.github.ambroal.climer.domain.format.formatClock
import io.github.ambroal.climer.domain.format.formatKg
import io.github.ambroal.climer.domain.format.formatStopwatch
import io.github.ambroal.climer.domain.load.Side
import io.github.ambroal.climer.domain.load.SideMode

data class ProgressSegment(val seconds: Int, val type: PhaseType)

enum class NotificationAction { PAUSE, RESUME, SKIP, LAP, STOP, CLOSE }

/** Ciò che la notifica mostra: due contenuti uguali non richiedono un nuovo invio. */
data class NotificationContent(
    val title: String,
    val time: String = "",
    val text: String? = null,
    val subText: String? = null,
    val actions: List<NotificationAction> = emptyList(),
    val segments: List<ProgressSegment> = emptyList(),
    val progressSec: Int = 0,
    val phase: PhaseType? = null
)

/** Oltre questo numero Android 16 rinuncia ai colori e disegna una barra unica. */
const val MAX_PROGRESS_SEGMENTS = 10

private const val SEPARATOR = " · "

/** Una fase per segmento finché ci stanno, poi un segmento per ciclo (con la sua pausa), poi uno solo. */
fun progressSegments(phases: List<Phase>): List<ProgressSegment> {
    fun seconds(group: List<Phase>) = (group.sumOf { it.durationMs } / 1_000).toInt()
    if (phases.size <= MAX_PROGRESS_SEGMENTS) return phases.map { ProgressSegment(seconds(listOf(it)), it.type) }
    val byCycle = phases.groupBy { if (it.cycle > 0) it.cycle else -it.type.ordinal }.values
        .map { group -> ProgressSegment(seconds(group), if (group.first().cycle > 0) PhaseType.WORK else group.first().type) }
    return if (byCycle.size <= MAX_PROGRESS_SEGMENTS) byCycle else listOf(ProgressSegment(seconds(phases), PhaseType.WORK))
}

fun notificationContent(context: Context, ui: RunningUi): NotificationContent =
    if (ui.mode == RunMode.STOPWATCH) stopwatchContent(context, ui) else timerContent(context, ui)

private fun timerContent(context: Context, ui: RunningUi): NotificationContent {
    val snap = ui.snapshot
    val phase = snap.phase ?: return NotificationContent(
        title = context.getString(R.string.speech_finished).uppercase(),
        text = ui.nextBlockName?.let { context.getString(R.string.notification_next, it) },
        subText = ui.title,
        actions = listOf(NotificationAction.STOP)
    )
    val time = formatClock(snap.phaseRemainingMs)
    val changesSide = phase.type == PhaseType.CYCLE_REST && ui.next?.side != ui.current?.side
    val name = context.getString(if (changesSide) R.string.notification_change else phaseNameRes(phase.type)).uppercase()
    val progress = roundProgress(ui)
    val next = ui.phases.getOrNull(snap.phaseIndex + 1)?.let { context.getString(phaseNameRes(it.type)) } ?: ui.nextBlockName
    return NotificationContent(
        title = listOfNotNull(name, time, loadText(context, ui, phase)).joinToString(SEPARATOR),
        time = time,
        text = listOfNotNull(
            progress?.let { context.getString(R.string.round_of, it.round, it.rounds) },
            progress?.takeIf { it.cycles > 1 }?.let { context.getString(R.string.cycle_of, it.cycle, it.cycles) },
            context.getString(R.string.time_to_end, formatClock(snap.totalRemainingMs))
        ).joinToString(SEPARATOR),
        subText = listOfNotNull(
            pausedLabel(context, ui),
            ui.title.ifBlank { null },
            next?.let { context.getString(R.string.notification_next, it) }
        ).joinToString(SEPARATOR).ifEmpty { null },
        actions = listOf(toggleAction(ui), NotificationAction.SKIP, NotificationAction.STOP),
        segments = progressSegments(ui.phases),
        progressSec = ((ui.phases.sumOf { it.durationMs } - snap.totalRemainingMs) / 1_000).toInt(),
        phase = phase.type
    )
}

private fun stopwatchContent(context: Context, ui: RunningUi): NotificationContent {
    val time = formatStopwatch(ui.elapsedMs).substringBefore('.')
    val lastLap = lapRows(ui.laps).firstOrNull()?.let { context.getString(R.string.lap_summary, it.number, formatStopwatch(it.splitMs)) }
    val alert = nextAlertMs(ui)?.let { context.getString(R.string.next_alert_at, formatClock(it)) }
    return NotificationContent(
        title = context.getString(R.string.stopwatch).uppercase() + SEPARATOR + time,
        time = time,
        text = listOfNotNull(lastLap, alert).joinToString(SEPARATOR).ifEmpty { null },
        subText = pausedLabel(context, ui),
        actions = listOfNotNull(toggleAction(ui), NotificationAction.LAP.takeIf { ui.snapshot.isRunning }, NotificationAction.CLOSE)
    )
}

private fun toggleAction(ui: RunningUi) = if (ui.snapshot.isRunning) NotificationAction.PAUSE else NotificationAction.RESUME

private fun pausedLabel(context: Context, ui: RunningUi): String? =
    if (ui.snapshot.isRunning) null else context.getString(R.string.notification_paused)

/** "SINISTRA 16,5 kg": nella pausa tra i cicli vale per il ciclo in arrivo, nel break non serve più. */
private fun loadText(context: Context, ui: RunningUi, phase: Phase): String? {
    val run = ui.context ?: return null
    if (phase.type == PhaseType.COOLDOWN) return null
    if (run.sideMode == SideMode.BOTH && run.kgSingle == null) {
        val sides = listOfNotNull(
            run.kgRight?.let { context.getString(R.string.right_short, formatKg(it)) },
            run.kgLeft?.let { context.getString(R.string.left_short, formatKg(it)) }
        )
        return if (sides.isEmpty()) null else context.getString(R.string.kg_value, sides.joinToString(SEPARATOR))
    }
    val load = (if (phase.type == PhaseType.CYCLE_REST) ui.next else ui.current) ?: return null
    val side = when (load.side) {
        Side.RIGHT -> context.getString(R.string.side_right).uppercase()
        Side.LEFT -> context.getString(R.string.side_left).uppercase()
        null -> null
    }
    return listOfNotNull(side, load.kg?.let { context.getString(R.string.kg_value, formatKg(it)) }).joinToString(" ").ifEmpty { null }
}
