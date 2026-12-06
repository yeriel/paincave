package com.paincave.app.domain

import com.paincave.app.domain.analytics.TrainingLoadCalculator
import com.paincave.app.domain.model.HeartRateZoneConfig
import com.paincave.app.domain.model.WorkoutCategory
import com.paincave.app.domain.model.WorkoutRecord
import com.paincave.app.domain.model.ZoneRange
import com.paincave.app.domain.model.ZoneType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class TrainingLoadCalculatorTest {

    @Test
    fun defaultZonesMatchCalibrated189MaxHr() {
        val cfg = HeartRateZoneConfig(maxHr = 189, restHr = 55)
        assertEquals(ZoneRange(113, 140), cfg.boundsFor(ZoneType.Z2))
        assertEquals(ZoneRange(157, 166), cfg.boundsFor(ZoneType.SS))
        assertEquals(ZoneRange(161, 178), cfg.boundsFor(ZoneType.Z4))
        assertEquals("157-166 BPM", cfg.rangeLabel(ZoneType.SS))
    }

    @Test
    fun customZoneBoundsOverrideDefaultFormula() {
        val cfg = HeartRateZoneConfig(
            maxHr = 189,
            customBounds = mapOf("SS" to ZoneRange(155, 165))
        )
        assertEquals(ZoneRange(155, 165), cfg.boundsFor(ZoneType.SS))
        assertEquals("155 a 165 latidos", cfg.spokenRange(ZoneType.SS))
    }

    @Test
    fun calculatesZoneWeightedTrimpAndFitnessSeries() {
        val cfg = HeartRateZoneConfig(maxHr = 189, restHr = 55)
        val trimp = TrainingLoadCalculator.calculateTrimp(
            durationMinutes = 60,
            avgBpm = 158,
            zoneSeconds = mapOf("2" to 1200, "SS" to 2400),
            category = WorkoutCategory.CALIDAD,
            zoneConfig = cfg
        )
        assertTrue(trimp > 100.0)

        val today = LocalDate.of(2026, 12, 6)
        val workouts = listOf(
            WorkoutRecord(
                date = today.minusDays(2).toString(),
                timestamp = 1L,
                title = "Sweet Spot 3x11m",
                durationMinutes = 60,
                trimpLoad = 125.0,
                category = WorkoutCategory.CALIDAD
            ),
            WorkoutRecord(
                date = today.toString(),
                timestamp = 2L,
                title = "Fondo Aeróbico Z2",
                durationMinutes = 75,
                trimpLoad = 86.0,
                category = WorkoutCategory.FONDO
            )
        )

        val fitness = TrainingLoadCalculator.calculateFitnessSeries(workouts, cfg, today = today)
        assertTrue(fitness.currentCtl > 0.0)
        assertTrue(fitness.currentAtl > fitness.currentCtl)
        assertTrue(fitness.currentTsb < 0.0)
    }

    @Test
    fun calculatesCardiacDriftAndRotatingCycle() {
        val samples = List(100) { 130 } + List(100) { 136 }
        val drift = TrainingLoadCalculator.calculateCardiacDrift(samples)
        assertNotNull(drift)
        assertEquals(4.6, drift ?: 0.0, 0.2)

        val anchor = LocalDate.of(2026, 12, 1)
        assertEquals(1, TrainingLoadCalculator.getCycleDayForDate(anchor, anchor, 1, 8))
        assertEquals(8, TrainingLoadCalculator.getCycleDayForDate(anchor.plusDays(7), anchor, 1, 8))
        assertEquals(1, TrainingLoadCalculator.getCycleDayForDate(anchor.plusDays(8), anchor, 1, 8))
        assertEquals(8, TrainingLoadCalculator.getCycleDayForDate(anchor.minusDays(1), anchor, 1, 8))
    }
}
