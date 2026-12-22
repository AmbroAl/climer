package io.github.ambroal.climer.data.db

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.ambroal.climer.data.db.entity.StopwatchRecordEntity
import java.io.File
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Parte da un file creato con lo schema pubblicato nella 0.3 e lo apre con l'app di oggi. */
@RunWith(RobolectricTestRunner::class)
class MigrationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun createVersion1(name: String) {
        val schema = File("schemas/io.github.ambroal.climer.data.db.AppDatabase/1.json").readText()
        val database = Json.parseToJsonElement(schema).jsonObject.getValue("database").jsonObject
        val file = context.getDatabasePath(name).apply { parentFile?.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            for (entity in database.getValue("entities").jsonArray.map { it.jsonObject }) {
                val table = entity.getValue("tableName").jsonPrimitive.content
                fun sql(json: kotlinx.serialization.json.JsonObject) =
                    json.getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", table)
                db.execSQL(sql(entity))
                entity["indices"]?.jsonArray?.forEach { db.execSQL(sql(it.jsonObject)) }
            }
            database.getValue("setupQueries").jsonArray.forEach { db.execSQL(it.jsonPrimitive.content) }
            db.execSQL(
                "INSERT INTO saved_timers(name, colorArgb, createdAt, cfg_prepareSec, cfg_workSec, cfg_restSec, cfg_rounds, cfg_cycles, " +
                    "cfg_restBetweenCyclesSec, cfg_cooldownSec) VALUES('DITA VOLUME', 1, 1, 10, 7, 3, 30, 6, 10, 0)"
            )
            db.execSQL(
                "INSERT INTO workout_logs(programName, sessionName, startedAt, status, note) VALUES('No-hang', 'Venerdì', 5, 'DONE', 'bene')"
            )
            db.version = 1
        }
    }

    @Test
    fun `aggiornando dalla 0_3 i dati restano e i tempi salvati funzionano`() = runTest {
        createVersion1("migrazione.db")
        val db = Room.databaseBuilder(context, AppDatabase::class.java, "migrazione.db").allowMainThreadQueries().build()
        try {
            assertEquals(listOf("DITA VOLUME"), db.savedTimerDao().all().map { it.name })
            assertEquals(listOf("bene"), db.workoutDao().allWorkouts().map { it.note })
            db.stopwatchRecordDao().insert(StopwatchRecordEntity(name = "Trazioni", elapsedMs = 1, laps = listOf(1, 2), savedAt = 3))
            assertEquals(listOf(1L, 2L), db.stopwatchRecordDao().all().single().laps)
        } finally {
            db.close()
        }
    }
}
