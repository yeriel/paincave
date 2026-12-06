package com.paincave.app.domain.analytics

import com.paincave.app.domain.model.AnalyticsSnapshot
import com.paincave.app.domain.model.CycleDayConfig
import com.paincave.app.domain.model.EfficiencyPoint
import com.paincave.app.domain.model.HeartRateZoneConfig
import com.paincave.app.domain.model.PersonalRecords
import com.paincave.app.domain.model.RouteComparison
import com.paincave.app.domain.model.TrainingLogDay
import com.paincave.app.domain.model.WeeklyVolumePoint
import com.paincave.app.domain.model.WeightEntry
import com.paincave.app.domain.model.WorkoutCategory
import com.paincave.app.domain.model.WorkoutRecord
import com.paincave.app.domain.model.WorkoutSource
import com.paincave.app.domain.model.ZoneType
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt

object AnalyticsEngine {

    private val shortDateFmt = DateTimeFormatter.ofPattern("d/M")

    fun buildSnapshot(
        workouts: List<WorkoutRecord>,
        weights: List<WeightEntry>,
        cycleDays: List<CycleDayConfig>,
        anchorDate: LocalDate,
        anchorDay: Int,
        zoneConfig: HeartRateZoneConfig,
        today: LocalDate = LocalDate.now()
    ): AnalyticsSnapshot {
        val enriched = workouts.map { w ->
            if (w.trimpLoad > 0.0) w else w.copy(
                trimpLoad = TrainingLoadCalculator.calculateTrimp(
                    durationMinutes = w.durationMinutes,
                    avgBpm = w.avgBpm,
                    zoneSeconds = w.zoneSeconds,
                    category = w.category,
                    zoneConfig = zoneConfig
                )
            )
        }.sortedByDescending { it.timestamp }

        val fitness = TrainingLoadCalculator.calculateFitnessSeries(
            workouts = enriched,
            zoneConfig = zoneConfig,
            today = today,
            visibleDays = 42
        )

        val currentMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val thisWeekWorkouts = enriched.filter { w ->
            val d = TrainingLoadCalculator.parseLocalDateSafe(w.date)
            d != null && !d.isBefore(currentMonday) && !d.isAfter(today)
        }

        val weeklyVolume = buildWeeklyVolume(enriched, currentMonday, weeksCount = 8)
        val streakWeeks = computeWeeklyStreak(enriched, currentMonday)
        val adherence28d = computeAdherence28d(enriched, cycleDays, anchorDate, anchorDay, today)
        val zoneSeconds30d = computeZoneSeconds(enriched, today.minusDays(29), today)
        val routeComparisons = buildRouteComparisons(enriched)
        val (z2Eff, ssEff) = buildEfficiencyTrends(enriched)
        val trainingLog28d = buildTrainingLog28d(enriched, today)
        val prs = computePersonalRecords(enriched)

        val sortedWeights = weights.sortedBy { it.date }
        val latestWeight = sortedWeights.lastOrNull()
        val weight30dAgo = sortedWeights.lastOrNull { w ->
            val d = TrainingLoadCalculator.parseLocalDateSafe(w.date)
            d != null && !d.isAfter(today.minusDays(21))
        } ?: sortedWeights.firstOrNull()?.takeIf { sortedWeights.size > 1 }
        val weightDelta = if (latestWeight != null && weight30dAgo != null && latestWeight != weight30dAgo) {
            ((latestWeight.kg - weight30dAgo.kg) * 10.0).roundToInt() / 10.0
        } else null

        val totalOutdoorKm = enriched
            .filter { it.source == WorkoutSource.OUTDOOR }
            .sumOf { it.distanceKm ?: 0.0 }

        return AnalyticsSnapshot(
            streakWeeks = streakWeeks,
            totalWorkouts = enriched.size,
            totalMinutes = enriched.sumOf { it.durationMinutes },
            totalOutdoorKm = (totalOutdoorKm * 10.0).roundToInt() / 10.0,
            thisWeekMinutes = thisWeekWorkouts.sumOf { it.durationMinutes },
            thisWeekSessions = thisWeekWorkouts.size,
            thisWeekTrimp = (thisWeekWorkouts.sumOf { it.trimpLoad } * 10.0).roundToInt() / 10.0,
            adherencePct28d = adherence28d,
            fitness = fitness,
            weeklyVolume = weeklyVolume,
            zoneSeconds30d = zoneSeconds30d,
            routeComparisons = routeComparisons,
            z2Efficiency = z2Eff,
            ssEfficiency = ssEff,
            trainingLog28d = trainingLog28d,
            personalRecords = prs,
            latestWeight = latestWeight,
            weightDelta30d = weightDelta
        )
    }

    private fun buildWeeklyVolume(
        workouts: List<WorkoutRecord>,
        currentMonday: LocalDate,
        weeksCount: Int
    ): List<WeeklyVolumePoint> {
        return (weeksCount - 1 downTo 0).map { offset ->
            val start = currentMonday.minusWeeks(offset.toLong())
            val end = start.plusDays(6)
            val inWeek = workouts.filter { w ->
                val d = TrainingLoadCalculator.parseLocalDateSafe(w.date)
                d != null && !d.isBefore(start) && !d.isAfter(end)
            }
            WeeklyVolumePoint(
                weekStartDate = start.toString(),
                label = if (offset == 0) "Hoy" else start.format(shortDateFmt),
                indoorMinutes = inWeek.filter { it.source == WorkoutSource.INDOOR }.sumOf { it.durationMinutes },
                outdoorMinutes = inWeek.filter { it.source == WorkoutSource.OUTDOOR }.sumOf { it.durationMinutes },
                totalTrimp = (inWeek.sumOf { it.trimpLoad } * 10.0).roundToInt() / 10.0,
                sessionsCount = inWeek.size
            )
        }
    }

    private fun computeWeeklyStreak(workouts: List<WorkoutRecord>, currentMonday: LocalDate): Int {
        val countByWeek = mutableMapOf<LocalDate, Int>()
        workouts.forEach { w ->
            val d = TrainingLoadCalculator.parseLocalDateSafe(w.date) ?: return@forEach
            val monday = d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            countByWeek[monday] = (countByWeek[monday] ?: 0) + 1
        }

        var streak = 0
        val currentCount = countByWeek[currentMonday] ?: 0
        var cursor = if (currentCount >= 2) {
            streak = 1
            currentMonday.minusWeeks(1)
        } else {
            // Current week still in progress; count unbroken streak ending last week
            currentMonday.minusWeeks(1)
        }

        while ((countByWeek[cursor] ?: 0) >= 2) {
            streak++
            cursor = cursor.minusWeeks(1)
        }
        return streak
    }

    private fun computeAdherence28d(
        workouts: List<WorkoutRecord>,
        cycleDays: List<CycleDayConfig>,
        anchorDate: LocalDate,
        anchorDay: Int,
        today: LocalDate
    ): Int {
        val len = cycleDays.size.coerceAtLeast(1)
        val byDayIndex = cycleDays.associateBy { it.dayIndex }
        val workoutDates = workouts.mapNotNull { TrainingLoadCalculator.parseLocalDateSafe(it.date) }.toSet()

        var expectedActive = 0
        var completed = 0
        for (offset in 0 until 28) {
            val d = today.minusDays(offset.toLong())
            val cDay = TrainingLoadCalculator.getCycleDayForDate(d, anchorDate, anchorDay, len)
            val isRest = byDayIndex[cDay]?.isRestDay == true
            if (!isRest) expectedActive++
            if (d in workoutDates) completed++
        }
        if (expectedActive <= 0) return 0
        return ((completed.toDouble() / expectedActive.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
    }

    private fun computeZoneSeconds(
        workouts: List<WorkoutRecord>,
        start: LocalDate,
        end: LocalDate
    ): Map<ZoneType, Int> {
        val acc = linkedMapOf(
            ZoneType.Z1 to 0,
            ZoneType.Z2 to 0,
            ZoneType.Z3 to 0,
            ZoneType.SS to 0,
            ZoneType.Z4 to 0,
            ZoneType.Z5 to 0
        )
        workouts.forEach { w ->
            val d = TrainingLoadCalculator.parseLocalDateSafe(w.date) ?: return@forEach
            if (d.isBefore(start) || d.isAfter(end)) return@forEach
            w.zoneSeconds.forEach { (code, sec) ->
                if (sec > 0) {
                    val z = ZoneType.fromCode(code)
                    acc[z] = (acc[z] ?: 0) + sec
                }
            }
        }
        return acc
    }

    private fun buildRouteComparisons(workouts: List<WorkoutRecord>): List<RouteComparison> {
        val outdoor = workouts.filter { it.source == WorkoutSource.OUTDOOR }
        val grouped = outdoor.groupBy { record ->
            record.routeTag?.trim()?.takeIf { it.isNotEmpty() } ?: record.title.trim()
        }

        return grouped.map { (tag, list) ->
            val sorted = list.sortedByDescending { it.timestamp }
            RouteComparison(
                routeTag = tag,
                attempts = sorted.size,
                bestVam = sorted.mapNotNull { it.vam }.maxOrNull(),
                bestDurationMin = sorted.map { it.durationMinutes }.filter { it > 0 }.minOrNull(),
                bestAvgSpeedKmh = sorted.mapNotNull { it.avgSpeedKmh }.maxOrNull(),
                bestDistanceKm = sorted.mapNotNull { it.distanceKm }.maxOrNull(),
                latest = sorted.first(),
                history = sorted.take(10)
            )
        }.sortedByDescending { it.latest.timestamp }
    }

    private fun buildEfficiencyTrends(workouts: List<WorkoutRecord>): Pair<List<EfficiencyPoint>, List<EfficiencyPoint>> {
        val z2 = workouts
            .filter {
                it.avgBpm != null &&
                    (it.category == WorkoutCategory.FONDO ||
                        it.title.contains("Fondo", ignoreCase = true) ||
                        it.title.contains("Z2", ignoreCase = true))
            }
            .take(8)
            .reversed()
            .map {
                EfficiencyPoint(
                    date = it.date,
                    title = it.title,
                    avgBpm = it.avgBpm ?: 0,
                    driftPct = it.cardiacDriftPct,
                    compliancePct = it.targetCompliancePct,
                    resistanceLevel = it.resistanceLevel
                )
            }

        val ss = workouts
            .filter {
                it.avgBpm != null &&
                    (it.category == WorkoutCategory.CALIDAD ||
                        it.title.contains("Sweet", ignoreCase = true) ||
                        it.title.contains("Umbral", ignoreCase = true))
            }
            .take(8)
            .reversed()
            .map {
                EfficiencyPoint(
                    date = it.date,
                    title = it.title,
                    avgBpm = it.avgBpm ?: 0,
                    driftPct = it.cardiacDriftPct,
                    compliancePct = it.targetCompliancePct,
                    resistanceLevel = it.resistanceLevel
                )
            }

        return z2 to ss
    }

    private fun buildTrainingLog28d(workouts: List<WorkoutRecord>, today: LocalDate): List<TrainingLogDay> {
        val byDate = workouts.groupBy { it.date }
        val dayLabels = arrayOf("L", "M", "X", "J", "V", "S", "D")
        // Align to Monday 3 weeks ago so the 4x7 grid aligns L..D cleanly
        val startMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(3)
        return (0 until 28).map { offset ->
            val d = startMonday.plusDays(offset.toLong())
            val key = d.toString()
            val list = byDate[key].orEmpty()
            TrainingLogDay(
                date = key,
                dayOfWeekLabel = dayLabels[d.dayOfWeek.value - 1],
                totalMinutes = list.sumOf { it.durationMinutes },
                totalTrimp = (list.sumOf { it.trimpLoad } * 10.0).roundToInt() / 10.0,
                hasIndoor = list.any { it.source == WorkoutSource.INDOOR },
                hasOutdoor = list.any { it.source == WorkoutSource.OUTDOOR }
            )
        }
    }

    private fun computePersonalRecords(workouts: List<WorkoutRecord>): PersonalRecords {
        val longest = workouts.maxByOrNull { it.durationMinutes }
        val hardest = workouts.maxByOrNull { it.trimpLoad }
        val bestDrift = workouts
            .filter { it.category == WorkoutCategory.FONDO && it.durationMinutes >= 45 && it.cardiacDriftPct != null }
            .minByOrNull { it.cardiacDriftPct ?: Double.MAX_VALUE }
        val outdoor = workouts.filter { it.source == WorkoutSource.OUTDOOR }
        val bestVam = outdoor.filter { (it.vam ?: 0.0) > 0.0 }.maxByOrNull { it.vam ?: 0.0 }
        val longestRide = outdoor.filter { (it.distanceKm ?: 0.0) > 0.0 }.maxByOrNull { it.distanceKm ?: 0.0 }

        return PersonalRecords(
            longestSessionMin = longest?.durationMinutes ?: 0,
            longestSessionTitle = longest?.title,
            highestTrimp = hardest?.trimpLoad ?: 0.0,
            highestTrimpTitle = hardest?.title,
            lowestZ2DriftPct = bestDrift?.cardiacDriftPct,
            lowestZ2DriftDate = bestDrift?.date,
            bestOutdoorVam = bestVam?.vam,
            bestOutdoorVamRoute = bestVam?.routeTag ?: bestVam?.title,
            longestOutdoorKm = longestRide?.distanceKm,
            longestOutdoorRoute = longestRide?.routeTag ?: longestRide?.title
        )
    }
}
