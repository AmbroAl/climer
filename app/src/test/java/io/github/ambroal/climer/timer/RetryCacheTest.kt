package io.github.ambroal.climer.timer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class RetryCacheTest {
    @Test
    fun `una creazione fallita non propaga l errore e si riprova dopo, poi il valore resta lo stesso`() {
        var attempts = 0
        val cache = RetryCache<Int, Any> {
            attempts++
            if (attempts == 1) throw UnsupportedOperationException("Cannot create AudioTrack")
            Any()
        }
        assertNull(cache[7])
        val value = cache[7]
        assertSame(value, cache[7])
        assertEquals(2, attempts)
    }
}
