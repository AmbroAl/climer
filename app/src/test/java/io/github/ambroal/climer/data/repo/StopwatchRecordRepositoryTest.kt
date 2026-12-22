package io.github.ambroal.climer.data.repo

import io.github.ambroal.climer.data.db.DbTestBase
import io.github.ambroal.climer.data.db.entity.StopwatchRecordEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class StopwatchRecordRepositoryTest : DbTestBase() {
    private var now = 100L
    private val repo by lazy { StopwatchRecordRepository(db) { now } }

    @Test
    fun `salva tempo e giri, il piu recente in alto`() = runTest {
        val first = repo.save("Trazioni", "alla sbarra", 252_800, listOf(122_400, 252_800))
        now = 200
        repo.save("Corsa", "", 60_000, emptyList())
        val all = repo.observeAll().first()
        assertEquals(listOf("Corsa", "Trazioni"), all.map { it.name })
        assertEquals(StopwatchRecordEntity(first, "Trazioni", "alla sbarra", 252_800, listOf(122_400, 252_800), 100), all.last())
    }

    @Test
    fun `modificare nome e nota non tocca tempo e giri`() = runTest {
        val id = repo.save("Trazioni", "", 252_800, listOf(1))
        repo.edit(id, "Sospensioni", "20 mm")
        assertEquals(StopwatchRecordEntity(id, "Sospensioni", "20 mm", 252_800, listOf(1), 100), repo.observeAll().first().single())
        repo.delete(id)
        assertEquals(emptyList<StopwatchRecordEntity>(), repo.observeAll().first())
    }
}
