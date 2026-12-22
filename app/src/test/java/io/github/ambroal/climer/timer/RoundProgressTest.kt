package io.github.ambroal.climer.timer

import io.github.ambroal.climer.domain.interval.IntervalConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RoundProgressTest {
    private val phases = buildPhases(IntervalConfig(10, 7, 3, 2, 2, 20, 5))

    private fun at(index: Int): RoundProgress? {
        val snapshot = TimerSnapshot(index, phases.getOrNull(index), 1, 1, isRunning = true, isFinished = index >= phases.size)
        return roundProgress(RunningUi("", phases, snapshot, null, null, null, null, null))
    }

    @Test
    fun `round e ciclo contano dal primo, e nelle attese indicano quelli in arrivo`() {
        assertEquals(RoundProgress(1, 2, 1, 2), at(0)) // Prepara
        assertEquals(RoundProgress(1, 2, 1, 2), at(1)) // Lavora
        assertEquals(RoundProgress(1, 2, 1, 2), at(2)) // Riposa
        assertEquals(RoundProgress(2, 2, 1, 2), at(3)) // Lavora
        assertEquals(RoundProgress(1, 2, 2, 2), at(4)) // Pausa tra i cicli
        assertEquals(RoundProgress(2, 2, 2, 2), at(7)) // ultimo Lavora
        assertNull(at(8)) // Break
        assertNull(at(9)) // Fine
    }
}
