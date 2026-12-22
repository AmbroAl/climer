package io.github.ambroal.climer.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

/** Un tempo del cronometro salvato; [laps] è il tempo trascorso a ogni giro. */
@Serializable
@Entity(tableName = "stopwatch_records")
data class StopwatchRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val note: String = "",
    val elapsedMs: Long,
    val laps: List<Long> = emptyList(),
    val savedAt: Long
)
