package com.paincave.app.domain.model

data class DailyLoadPoint(
    val date: String,
    val trimp: Double,
    val ctl: Double, // Fitness (42d EMA)
    val atl: Double, // Fatigue (7d EMA)
    val tsb: Double  // Form (CTL - ATL)
)

data class FitnessSummary(
    val currentCtl: Double,
    val currentAtl: Double,
    val currentTsb: Double,
    val ctlDelta14d: Double = 0.0,
    val formLabel: String,
    val formAdvice: String = "",
    val weeklyTrimp: Double,
    val series: List<DailyLoadPoint>
)

data class WeeklyVolumePoint(
    val weekStartDate: String,
    val label: String,
    val indoorMinutes: Int,
    val outdoorMinutes: Int,
    val totalTrimp: Double,
    val sessionsCount: Int
) {
    val totalMinutes: Int get() = indoorMinutes + outdoorMinutes
}

data class RouteComparison(
    val routeTag: String,
    val attempts: Int,
    val bestVam: Double?,
    val bestDurationMin: Int?,
    val bestAvgSpeedKmh: Double?,
    val bestDistanceKm: Double?,
    val latest: WorkoutRecord,
    val history: List<WorkoutRecord>
)

data class EfficiencyPoint(
    val date: String,
    val title: String,
    val avgBpm: Int,
    val driftPct: Double?,
    val compliancePct: Int?,
    val resistanceLevel: String?
)

data class PersonalRecords(
    val longestSessionMin: Int,
    val longestSessionTitle: String?,
    val highestTrimp: Double,
    val highestTrimpTitle: String?,
    val lowestZ2DriftPct: Double?,
    val lowestZ2DriftDate: String?,
    val bestOutdoorVam: Double?,
    val bestOutdoorVamRoute: String?,
    val longestOutdoorKm: Double?,
    val longestOutdoorRoute: String?
)

data class CycleStatus(
    val todayCycleDay: Int,
    val cycleLength: Int,
    val dayConfig: CycleDayConfig?,
    val routine: Routine?,
    val isRestDay: Boolean
)

data class TrainingLogDay(
    val date: String,
    val dayOfWeekLabel: String,
    val totalMinutes: Int,
    val totalTrimp: Double,
    val hasIndoor: Boolean,
    val hasOutdoor: Boolean
)

data class AnalyticsSnapshot(
    val streakWeeks: Int,
    val totalWorkouts: Int,
    val totalMinutes: Int,
    val totalOutdoorKm: Double,
    val thisWeekMinutes: Int,
    val thisWeekSessions: Int,
    val thisWeekTrimp: Double,
    val adherencePct28d: Int,
    val fitness: FitnessSummary,
    val weeklyVolume: List<WeeklyVolumePoint>,
    val zoneSeconds30d: Map<ZoneType, Int>,
    val routeComparisons: List<RouteComparison>,
    val z2Efficiency: List<EfficiencyPoint>,
    val ssEfficiency: List<EfficiencyPoint>,
    val trainingLog28d: List<TrainingLogDay>,
    val personalRecords: PersonalRecords,
    val latestWeight: WeightEntry?,
    val weightDelta30d: Double?
)
