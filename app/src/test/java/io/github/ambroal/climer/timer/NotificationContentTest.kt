package io.github.ambroal.climer.timer

import android.app.Notification
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.test.core.app.ApplicationProvider
import io.github.ambroal.climer.data.settings.AppSettings
import io.github.ambroal.climer.domain.interval.IntervalConfig
import io.github.ambroal.climer.domain.load.BlockRunContext
import io.github.ambroal.climer.domain.load.SideMode
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class NotificationContentTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val clock = FakeClock(1_000)
    private val hands = BlockRunContext("Dita volume", "No-hang", "Travetto", SideMode.ALTERNATE_RIGHT_FIRST, 17.5, 16.5, null)
    private val run = ActiveRun("Dita volume", IntervalConfig(10, 7, 3, 30, 6, 10, 5), TimerRunState(), context = hands)
    private val store = object : ActiveRunStore {
        override suspend fun save(run: ActiveRun?) = Unit

        override suspend fun load(): ActiveRun? = null
    }
    private val controller =
        TimerController(clock, store, { }, { }, { _, _ -> }, TestScope(UnconfinedTestDispatcher()))

    private fun ui(run: ActiveRun, elapsedMs: Long): RunningUi {
        controller.start(run)
        clock.now += elapsedMs
        controller.tick()
        return requireNotNull(controller.state.value)
    }

    private fun content(run: ActiveRun, elapsedMs: Long) = notificationContent(context, ui(run, elapsedMs))

    @Test
    fun `nel lavoro dice fase, mano, peso, round, ciclo e tempo alla fine`() {
        val c = content(run, 10_000 + 297_000 + 10_000 + 110_000 + 2_000) // ciclo 2, round 12
        assertEquals("LAVORA · 00:05 · SINISTRA 16,5 kg", c.title)
        assertEquals("Round 12/30 · Ciclo 2/6 · Alla fine 23:38", c.text)
        assertEquals("Dita volume · Poi Riposa", c.subText)
        assertEquals("00:05", c.time)
        assertEquals(PhaseType.WORK, c.phase)
        assertEquals(listOf(NotificationAction.PAUSE, NotificationAction.SKIP, NotificationAction.STOP), c.actions)
    }

    @Test
    fun `nella pausa tra i cicli annuncia il cambio mano e cosa sta per iniziare`() {
        val c = content(run, 10_000 + 297_000 + 2_000)
        assertEquals("CAMBIA · 00:08 · SINISTRA 16,5 kg", c.title)
        assertTrue(c.text.orEmpty(), c.text.orEmpty().startsWith("Round 1/30 · Ciclo 2/6"))
    }

    @Test
    fun `un timer semplice non mostra mano ne un ciclo solo`() {
        val c = content(run.copy(context = null, config = IntervalConfig(10, 7, 3, 4, 1, 0, 0)), 0)
        assertEquals("PREPARA · 00:10", c.title)
        assertEquals("Round 1/4 · Alla fine 00:47", c.text)
    }

    @Test
    fun `pesi diversi per mano compaiono entrambi`() {
        val both = hands.copy(sideMode = SideMode.BOTH)
        assertEquals("LAVORA · 00:07 · Dx 17,5 · Sx 16,5 kg", content(run.copy(context = both), 10_000).title)
    }

    @Test
    fun `in pausa si riprende, e nell'ultima fase di una seduta dice il blocco dopo`() {
        ui(run.copy(workoutId = 1, queue = listOf(QueuedBlock(2, "Core"))), 1_842_000)
        controller.togglePause()
        val c = notificationContent(context, requireNotNull(controller.state.value))
        assertEquals("BREAK · 00:05", c.title)
        assertEquals("Alla fine 00:05", c.text)
        assertEquals("In pausa · Dita volume · Poi Core", c.subText)
        assertEquals(NotificationAction.RESUME, c.actions.first())
    }

    @Test
    fun `cronometro con ultimo giro e prossimo avviso`() {
        controller.start(ActiveRun("Cronometro", IntervalConfig(), TimerRunState(), mode = RunMode.STOPWATCH, alertEverySec = 60))
        clock.now += 20_000
        controller.lap()
        clock.now += 42_100
        controller.lap()
        clock.now += 1_000
        controller.tick()
        val c = notificationContent(context, requireNotNull(controller.state.value))
        assertEquals("CRONOMETRO · 01:03", c.title)
        assertEquals("Giro 2 · 00:42.1 · Avviso a 02:00", c.text)
        assertEquals(listOf(NotificationAction.PAUSE, NotificationAction.LAP, NotificationAction.CLOSE), c.actions)
        assertTrue(c.segments.isEmpty())
        controller.togglePause()
        val paused = notificationContent(context, requireNotNull(controller.state.value))
        assertEquals(listOf(NotificationAction.RESUME, NotificationAction.CLOSE), paused.actions)
    }

    @Test
    fun `cronometro senza giri ne avvisi non ha una seconda riga`() {
        val sw = ActiveRun("Cronometro", IntervalConfig(), TimerRunState(), mode = RunMode.STOPWATCH)
        assertNull(content(sw, 5_000).text)
    }

    @Test
    fun `poche fasi un segmento ciascuna, molte fasi uno per ciclo, troppe uno solo`() {
        val few = progressSegments(buildPhases(IntervalConfig(10, 7, 3, 2, 1, 0, 0)))
        assertEquals(
            listOf(PhaseType.PREPARE to 10, PhaseType.WORK to 7, PhaseType.REST to 3, PhaseType.WORK to 7),
            few.map { it.type to it.seconds }
        )
        val many = progressSegments(buildPhases(run.config))
        assertEquals(listOf(10) + List(5) { 307 } + listOf(297, 5), many.map { it.seconds })
        assertEquals(PhaseType.WORK, many[1].type)
        for (config in listOf(run.config, IntervalConfig(10, 7, 3, 30, 40, 10, 5))) {
            val phases = buildPhases(config)
            val segments = progressSegments(phases)
            assertTrue(segments.size <= MAX_PROGRESS_SEGMENTS)
            assertEquals(phases.sumOf { it.durationMs }, segments.sumOf { it.seconds } * 1_000L)
        }
    }

    private fun assertCommon(n: Notification) {
        assertEquals("LAVORA · 00:07 · DESTRA 17,5 kg", n.extras.getString(Notification.EXTRA_TITLE))
        assertEquals(listOf("Pausa", "Salta fase", "Stop"), n.actions.map { it.title.toString() })
        assertEquals(Notification.VISIBILITY_PUBLIC, n.visibility)
        assertEquals(10, n.extras.getInt(Notification.EXTRA_PROGRESS))
        assertEquals(0xFF4CD964.toInt(), n.color)
    }

    @Test
    @Config(sdk = [36])
    fun `da Android 16 barra a segmenti e richiesta live`() {
        val n = buildTimerNotification(context, ui(run, 10_000), AppSettings())
        assertCommon(n)
        assertEquals("android.app.Notification\$ProgressStyle", n.extras.getString(Notification.EXTRA_TEMPLATE))
        assertTrue(NotificationCompat.isRequestPromotedOngoing(n))
    }

    @Test
    @Config(sdk = [34])
    fun `prima di Android 16 stesso testo con barra semplice`() {
        val n = buildTimerNotification(context, ui(run, 10_000), AppSettings())
        assertCommon(n)
        assertEquals(1_847, n.extras.getInt(Notification.EXTRA_PROGRESS_MAX))
    }

    @Test
    fun `senza timer resta una notifica valida`() {
        assertEquals("Climer", buildTimerNotification(context, null, AppSettings()).extras.getString(Notification.EXTRA_TITLE))
    }
}
