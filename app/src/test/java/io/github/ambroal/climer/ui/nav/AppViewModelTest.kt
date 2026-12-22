package io.github.ambroal.climer.ui.nav

import io.github.ambroal.climer.MainDispatcherRule
import io.github.ambroal.climer.data.db.DbTestBase
import io.github.ambroal.climer.data.db.entity.BlockEntity
import io.github.ambroal.climer.data.db.entity.ProgramEntity
import io.github.ambroal.climer.data.repo.FakeSettingsRepository
import io.github.ambroal.climer.data.repo.ProgramRepository
import io.github.ambroal.climer.data.repo.TimerRepository
import io.github.ambroal.climer.data.repo.WorkoutRepository
import io.github.ambroal.climer.data.repo.toActiveRun
import io.github.ambroal.climer.domain.interval.IntervalConfig
import io.github.ambroal.climer.timer.ActiveRun
import io.github.ambroal.climer.timer.ActiveRunStore
import io.github.ambroal.climer.timer.FakeClock
import io.github.ambroal.climer.timer.PhaseType
import io.github.ambroal.climer.timer.QueuedBlock
import io.github.ambroal.climer.timer.RunMode
import io.github.ambroal.climer.timer.TimerController
import io.github.ambroal.climer.timer.TimerRunState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AppViewModelTest : DbTestBase() {
    @get:Rule
    val main = MainDispatcherRule()

    private val clock = FakeClock()
    private val settings = FakeSettingsRepository()
    private val workouts by lazy { WorkoutRepository(db, settings) { 0L } }

    private fun TestScope.controller() = TimerController(
        clock = clock,
        store = object : ActiveRunStore {
            override suspend fun save(run: ActiveRun?) = Unit

            override suspend fun load(): ActiveRun? = null
        },
        launcher = { },
        completion = { },
        cues = { _, _ -> },
        scope = backgroundScope
    )

    private fun vm(controller: TimerController) = AppViewModel(controller, settings, TimerRepository(db) { 0L }, workouts)

    @Test
    fun `segnala un timer in corso per poterci tornare`() = runTest {
        val controller = controller()
        val vm = vm(controller)
        assertFalse(vm.timerActive.value)
        controller.start(ActiveRun("Round", IntervalConfig(), TimerRunState()))
        assertTrue(vm.timerActive.first { it })
        controller.stop()
        assertFalse(vm.timerActive.first { !it })
        controller.start(ActiveRun("Cronometro", IntervalConfig(), TimerRunState(), mode = RunMode.STOPWATCH))
        assertEquals(RunMode.STOPWATCH, vm.activeMode.first { it != null })
    }

    @Test
    fun `la barra dice nome, fase e tempo, e per il cronometro il tempo trascorso`() = runTest {
        val controller = controller()
        val vm = vm(controller)
        assertNull(vm.bar.value)
        controller.start(ActiveRun("Dita volume", IntervalConfig(10, 7, 3, 2, 1, 0, 0), TimerRunState()))
        clock.now += 12_000
        controller.tick()
        assertEquals(RunningBarState("Dita volume", RunMode.TIMER, PhaseType.WORK, "00:05"), vm.bar.value)
        controller.start(ActiveRun("Cronometro", IntervalConfig(), TimerRunState(), mode = RunMode.STOPWATCH))
        clock.now += 65_400
        controller.tick()
        assertEquals(RunningBarState("Cronometro", RunMode.STOPWATCH, null, "01:05"), vm.bar.value)
    }

    @Test
    fun `chiudere dalla barra un timer partito richiede conferma`() = runTest {
        val controller = controller()
        val vm = vm(controller)
        controller.start(ActiveRun("Round", IntervalConfig(), TimerRunState()))
        controller.togglePause()
        assertFalse(vm.requestClose())
        assertNotNull(controller.state.value)
        vm.close()
        assertNull(controller.state.value)
    }

    @Test
    fun `chiudere dalla barra un blocco mai avviato toglie la registrazione vuota`() = runTest {
        val programs = ProgramRepository(db, settings)
        val session = programs.addSession(programs.saveProgram(ProgramEntity(name = "P")), "S")
        val block = programs.saveBlock(BlockEntity(sessionId = session, position = 0, name = "Round", config = IntervalConfig()))
        val workout = workouts.startWorkout(session)
        val controller = controller()
        controller.start(workouts.startBlock(workout, block).toActiveRun(workout), autoStart = false)
        assertTrue(vm(controller).requestClose())
        assertNull(controller.state.value)
        assertNull(workouts.getWorkout(workout))
    }

    @Test
    fun `un timer finito si chiude senza domande, ma non tra un blocco e l'altro`() = runTest {
        val controller = controller()
        val vm = vm(controller)
        val short = ActiveRun("Round", IntervalConfig(0, 5, 0, 1, 1, 0, 0), TimerRunState())
        controller.start(short.copy(workoutId = 1, queue = listOf(QueuedBlock(2, "Core"))))
        clock.now += 6_000
        controller.tick()
        assertFalse(vm.requestClose())
        controller.start(short)
        clock.now += 6_000
        controller.tick()
        assertTrue(vm.requestClose())
        assertNull(controller.state.value)
    }
}
