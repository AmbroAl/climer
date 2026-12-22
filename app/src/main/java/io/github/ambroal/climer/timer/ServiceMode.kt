package io.github.ambroal.climer.timer

/** [AWAKE] = CPU sveglia; [IDLE] = in pausa, resta solo la notifica; [STOP] = non serve più. */
enum class ServiceMode { AWAKE, IDLE, STOP }

/**
 * A fine blocco con altri in coda il servizio non si chiude: Android 12+ non permette di riavviarlo
 * con l'app in background, e il blocco successivo resterebbe senza protezione.
 */
fun serviceModeFor(ui: RunningUi?): ServiceMode = when {
    ui == null -> ServiceMode.STOP
    ui.snapshot.isFinished -> if (ui.nextBlockName != null) ServiceMode.AWAKE else ServiceMode.STOP
    ui.snapshot.isRunning -> ServiceMode.AWAKE
    else -> ServiceMode.IDLE
}
