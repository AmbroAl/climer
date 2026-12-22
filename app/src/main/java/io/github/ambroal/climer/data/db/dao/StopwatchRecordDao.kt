package io.github.ambroal.climer.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import io.github.ambroal.climer.data.db.entity.StopwatchRecordEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface StopwatchRecordDao {
    @Query("SELECT * FROM stopwatch_records ORDER BY savedAt DESC, id DESC")
    fun observeAll(): Flow<List<StopwatchRecordEntity>>

    @Insert
    suspend fun insert(record: StopwatchRecordEntity): Long

    @Query("UPDATE stopwatch_records SET name = :name, note = :note WHERE id = :id")
    suspend fun edit(id: Long, name: String, note: String)

    @Query("DELETE FROM stopwatch_records WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM stopwatch_records")
    suspend fun all(): List<StopwatchRecordEntity>

    @Query("DELETE FROM stopwatch_records")
    suspend fun deleteAll()

    @Insert
    suspend fun insertAll(records: List<StopwatchRecordEntity>)
}
