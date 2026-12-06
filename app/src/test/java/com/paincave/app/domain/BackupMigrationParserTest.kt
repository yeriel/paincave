package com.paincave.app.domain

import com.paincave.app.data.local.DefaultPlanSeeder
import com.paincave.app.domain.model.HeartRateZoneConfig
import com.paincave.app.domain.model.PlanExportBundle
import com.paincave.app.domain.parser.BackupMigrationParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupMigrationParserTest {

    @Test
    fun importsWebBackupWithLegacyAndRichWorkouts() {
        val webBackupJson = """
            {
              "version": 2,
              "stats": {
                "workouts": [
                  {
                    "date": "2026-06-18",
                    "session": "Sweet Spot",
                    "level": "intermedio"
                  },
                  {
                    "date": "2026-11-26",
                    "timestamp": 1764190000000,
                    "session": "Fondo Aeróbico Z2",
                    "durationMinutes": 75,
                    "avgBpm": 131,
                    "maxBpm": 144,
                    "zoneSeconds": { "1": 480, "2": 3900, "3": 120 },
                    "targetCompliancePct": 89,
                    "cardiacDriftPct": 2.4,
                    "feeling": "justa",
                    "resistanceLevel": "Nivel 10"
                  }
                ],
                "weights": [
                  { "date": "2026-11-25", "kg": 74.2 }
                ]
              },
              "plan": {
                "cycleAnchorDate": "2026-11-24",
                "cycleAnchorDay": 2
              }
            }
        """.trimIndent()

        val result = BackupMigrationParser.importBackup(webBackupJson, HeartRateZoneConfig())

        assertEquals(2, result.workouts.size)
        assertEquals(60, result.workouts[0].durationMinutes)
        assertEquals(75, result.workouts[1].durationMinutes)
        assertEquals(131, result.workouts[1].avgBpm)
        assertEquals(2.4, result.workouts[1].cardiacDriftPct ?: 0.0, 0.01)
        assertEquals("Nivel 10", result.workouts[1].resistanceLevel)
        assertTrue(result.workouts[1].trimpLoad > 50.0)
        assertEquals(1, result.weights.size)
        assertEquals(74.2, result.weights[0].kg, 0.01)
        assertEquals("2026-11-24", result.cycleAnchorDate)
        assertEquals(2, result.cycleAnchorDay)
    }

    @Test
    fun roundTripsPortablePlanJson() {
        val bundle = PlanExportBundle(
            exportedAt = "2026-12-06T20:00:00Z",
            maxHr = 189,
            restHr = 55,
            routines = DefaultPlanSeeder.defaultRoutines(),
            cycleDays = DefaultPlanSeeder.defaultCycleDays()
        )
        val encoded = BackupMigrationParser.exportPlan(bundle)
        val decoded = BackupMigrationParser.importPlan(encoded)

        assertEquals(6, decoded.routines.size)
        assertEquals(8, decoded.cycleDays.size)
        assertEquals(189, decoded.maxHr)
    }
}
