package io.github.ambroal.climer.timer

import org.junit.Assert.assertEquals
import org.junit.Test

class ServiceModeTest {
    private fun ui(running: Boolean, finished: Boolean, nextBlock: String? = null) = RunningUi(
        title = "T",
        phases = emptyList(),
        snapshot = TimerSnapshot(0, null, 0, 0, isRunning = running, isFinished = finished),
        current = null,
        next = null,
        context = null,
        savedTimerId = null,
        workoutId = null,
        nextBlockName = nextBlock
    )

    @Test
    fun `tra un blocco e il successivo il servizio resta attivo e sveglio`() {
        assertEquals(ServiceMode.AWAKE, serviceModeFor(ui(running = false, finished = true, nextBlock = "Ripetute")))
    }

    @Test
    fun `a fine timer o seduta il servizio si chiude`() {
        assertEquals(ServiceMode.STOP, serviceModeFor(ui(running = false, finished = true)))
        assertEquals(ServiceMode.STOP, serviceModeFor(null))
    }

    @Test
    fun `sveglio mentre scorre, a riposo in pausa anche con blocchi in coda`() {
        assertEquals(ServiceMode.AWAKE, serviceModeFor(ui(running = true, finished = false)))
        assertEquals(ServiceMode.IDLE, serviceModeFor(ui(running = false, finished = false, nextBlock = "Ripetute")))
    }
}
