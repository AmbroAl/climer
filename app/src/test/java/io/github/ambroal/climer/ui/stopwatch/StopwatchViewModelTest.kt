package io.github.ambroal.climer.ui.stopwatch

import io.github.ambroal.climer.MainDispatcherRule
import io.github.ambroal.climer.data.db.DbTestBase
import io.github.ambroal.climer.data.repo.FakeSettingsRepository
import io.github.ambroal.climer.data.repo.StopwatchRecordRepository
import io.github.ambroal.climer.data.settings.AppSettings
import io.github.ambroal.climer.domain.interval.IntervalConfig
import io.github.ambroal.climer.timer.ActiveRun
import io.github.ambroal.climer.timer.ActiveRunStore
import io.github.ambroal.climer.timer.FakeClock
import io.github.ambroal.climer.timer.LapRow
import io.github.ambroal.climer.timer.RunMode
import io.github.ambroal.climer.timer.TimerController
import io.github.ambroal.climer.timer.TimerRunState
import io.github.ambroal.climer.timer.lapRows
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class StopwatchViewModelTest : DbTestBase() {
    @get:Rule
    val main = MainDispatcherRule()

    private val clock = FakeClock()
    private val records by lazy { StopwatchRecordRepository(db) { 7L } }
    private val settings = FakeSettingsRepository(AppSettings(stopwatchAlertSec = 30))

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

    @Test
    fun `i giri mostrano tempo del giro e totale, il piu recente in alto`() {
        val rows = lapRows(listOf(65_050, 100_000))
        assertEquals(listOf(LapRow(2, 34_950, 100_000), LapRow(1, 65_050, 65_050)), rows)
    }

    @Test
    fun `avvia, pausa e azzera`() = runTest {
        val controller = controller()
        val vm = StopwatchViewModel(controller, settings, records)
        vm.toggle()
        assertEquals(RunMode.STOPWATCH, controller.state.value?.mode)
        clock.now += 5_000
        vm.lap()
        vm.toggle()
        assertEquals(false, controller.state.value?.snapshot?.isRunning)
        assertEquals(listOf(5_000L), controller.state.value?.laps)
        vm.reset()
        assertNull(controller.state.value)
    }

    @Test
    fun `spegnere l avviso lo toglie dal cronometro in corso, riaccenderlo usa lo stesso intervallo`() = runTest {
        val controller = controller()
        val vm = StopwatchViewModel(controller, settings, records)
        vm.toggle()
        clock.now += 31_000
        controller.tick()
        assertEquals(1, controller.state.value?.alertCount)
        vm.setAlertOn(false)
        assertEquals(false, settings.state.value.stopwatchAlertOn)
        assertEquals(30, settings.state.value.stopwatchAlertSec)
        assertEquals(0, controller.state.value?.alertCount)
        vm.setAlertOn(true)
        assertEquals(1, controller.state.value?.alertCount)
    }

    @Test
    fun `con l avviso spento il cronometro parte senza avvisi`() = runTest {
        val controller = controller()
        settings.state.value = settings.state.value.copy(stopwatchAlertOn = false)
        val vm = StopwatchViewModel(controller, settings, records)
        vm.toggle()
        clock.now += 31_000
        controller.tick()
        assertEquals(0, controller.state.value?.alertCount)
    }

    @Test
    fun `scegliere zero spegne l avviso e tiene l intervallo di prima`() = runTest {
        val vm = StopwatchViewModel(controller(), settings, records)
        vm.setAlertEvery(0)
        assertEquals(false, settings.state.value.stopwatchAlertOn)
        assertEquals(30, settings.state.value.stopwatchAlertSec)
        vm.setAlertEvery(45)
        assertEquals(true, settings.state.value.stopwatchAlertOn)
        assertEquals(45, settings.state.value.stopwatchAlertSec)
    }

    @Test
    fun `con un timer in corso chiede conferma prima di sostituirlo`() = runTest {
        val controller = controller()
        controller.start(ActiveRun("Round", IntervalConfig(), TimerRunState()))
        val vm = StopwatchViewModel(controller, settings, records)
        vm.toggle()
        assertEquals(RunMode.TIMER, controller.state.value?.mode)
        assertTrue(vm.state.first { it.confirmReplace }.confirmReplace)
        vm.confirmReplace()
        assertEquals(RunMode.STOPWATCH, controller.state.value?.mode)
    }

    private fun TestScope.pausedAt5s(): Pair<TimerController, StopwatchViewModel> {
        val controller = controller()
        val vm = StopwatchViewModel(controller, settings, records)
        vm.toggle()
        clock.now += 2_000
        vm.lap()
        clock.now += 3_000
        vm.toggle()
        return controller to vm
    }

    @Test
    fun `salva tempo e giri, resta in pausa e non crea doppioni finche non riparte`() = runTest(timeout = 10.seconds) {
        val (controller, vm) = pausedAt5s()
        assertFalse(vm.state.value.saved)
        vm.startSave()
        assertEquals(PendingRecord(5_000, listOf(2_000)), vm.state.first { it.saving != null }.saving)
        vm.confirmSave("Trazioni", " alla sbarra ")
        vm.confirmSave("Trazioni", "")
        val state = vm.state.first { it.saved }
        assertNull(state.saving)
        val record = state.records.single()
        assertEquals(
            listOf("Trazioni", "alla sbarra", 5_000L, listOf(2_000L)),
            listOf(record.name, record.note, record.elapsedMs, record.laps)
        )
        assertEquals(false, controller.state.value?.snapshot?.isRunning)
        vm.startSave()
        assertNull(vm.state.value.saving)
        vm.toggle()
        clock.now += 1_000
        vm.toggle()
        assertFalse(vm.state.first { it.elapsedMs == 6_000L }.saved)
    }

    @Test
    fun `se riparte mentre si scrive il nome si salva il tempo di quando era in pausa`() = runTest(timeout = 10.seconds) {
        val (_, vm) = pausedAt5s()
        vm.startSave()
        vm.toggle()
        clock.now += 9_000
        vm.confirmSave("", "")
        val record = vm.state.first { it.records.isNotEmpty() }.records.single()
        assertEquals("Cronometro" to 5_000L, record.name to record.elapsedMs)
    }

    @Test
    fun `mentre scorre o senza cronometro non si salva`() = runTest(timeout = 10.seconds) {
        val vm = StopwatchViewModel(controller(), settings, records)
        vm.startSave()
        assertNull(vm.state.value.saving)
        vm.toggle()
        clock.now += 1_000
        vm.startSave()
        assertNull(vm.state.value.saving)
    }

    @Test
    fun `un tempo salvato si rinomina e si elimina`() = runTest(timeout = 10.seconds) {
        val vm = StopwatchViewModel(controller(), settings, records)
        val id = records.save("Trazioni", "", 1, emptyList())
        vm.editRecord(id, "", "nota")
        assertEquals("Cronometro", vm.state.first { it.records.singleOrNull()?.note == "nota" }.records.single().name)
        vm.deleteRecord(id)
        assertTrue(vm.state.first { it.records.isEmpty() }.records.isEmpty())
    }
}
