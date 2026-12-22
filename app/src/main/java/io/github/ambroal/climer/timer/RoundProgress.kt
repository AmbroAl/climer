package io.github.ambroal.climer.timer

/** Round e ciclo contati dal primo, come in "Round 12/30 · Ciclo 2/6". */
data class RoundProgress(val round: Int, val rounds: Int, val cycle: Int, val cycles: Int)

/** In "Prepara" e nella pausa tra i cicli indica ciò che sta per iniziare; null quando di round non ce ne sono più. */
fun roundProgress(ui: RunningUi): RoundProgress? {
    val phase = ui.snapshot.phase ?: return null
    val (round, cycle) = when (phase.type) {
        PhaseType.PREPARE -> 1 to 1
        PhaseType.WORK, PhaseType.REST -> phase.round to phase.cycle
        PhaseType.CYCLE_REST -> 1 to phase.cycle + 1
        PhaseType.COOLDOWN -> return null
    }
    return RoundProgress(round, ui.phases.maxOf { it.round }, cycle, ui.phases.maxOf { it.cycle })
}
