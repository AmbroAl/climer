package io.github.ambroal.climer.data.repo

import io.github.ambroal.climer.data.db.AppDatabase
import io.github.ambroal.climer.data.db.entity.StopwatchRecordEntity
import io.github.ambroal.climer.domain.time.WallClock
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

class StopwatchRecordRepository @Inject constructor(db: AppDatabase, private val clock: WallClock) {
    private val dao = db.stopwatchRecordDao()

    fun observeAll(): Flow<List<StopwatchRecordEntity>> = dao.observeAll()

    suspend fun save(name: String, note: String, elapsedMs: Long, laps: List<Long>): Long =
        dao.insert(StopwatchRecordEntity(name = name, note = note, elapsedMs = elapsedMs, laps = laps, savedAt = clock.nowMs()))

    suspend fun edit(id: Long, name: String, note: String) = dao.edit(id, name, note)

    suspend fun delete(id: Long) = dao.delete(id)
}
