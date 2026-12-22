package io.github.ambroal.climer.timer

import io.github.ambroal.climer.data.settings.AppSettings
import org.junit.Assert.assertEquals
import org.junit.Test

class CueOutputTest {
    @Test
    fun `i suoni non dipendono dalla suoneria`() =
        assertEquals(CueOutput(sound = true, voice = true, vibrate = false), cueOutputFor(AppSettings()))

    @Test
    fun `voce e vibrazione seguono le impostazioni`() =
        assertEquals(CueOutput(sound = true, voice = false, vibrate = true), cueOutputFor(AppSettings(voice = false, vibration = true)))

    @Test
    fun `senza sintesi vocale la voce lascia il posto ai toni`() {
        assertEquals(false, cueOutputFor(AppSettings(), voiceAvailable = false).voice)
    }

    @Test
    fun `cronometro con la sola voce non resta muto se la voce manca`() {
        val s = AppSettings(stopwatchSound = false, stopwatchVoice = true, stopwatchVibrate = false)
        val output = cueOutputFor(s, voiceAvailable = false)
        assertEquals(
            listOf(CueAction.Tone(ToneKind.WORK)),
            planStopwatchActions(listOf(Cue.Interval(1)), 60_000, s, output, voiceAvailable = false)
        )
    }
}
