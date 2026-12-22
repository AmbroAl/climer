package io.github.ambroal.climer.domain.time

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WorkoutDurationTest {
    @Test
    fun `durata normale`() = assertEquals(3_600_000L, plausibleDurationMs(1_000, 3_601_000))

    @Test
    fun `seduta chiusa giorni dopo non ha una durata credibile`() = assertNull(plausibleDurationMs(0, 48 * 3_600_000L))

    @Test
    fun `seduta aperta non ha durata`() = assertNull(plausibleDurationMs(0, null))
}
