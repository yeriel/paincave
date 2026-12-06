package com.paincave.app.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class WorkoutSource {
    INDOOR,
    OUTDOOR
}

@Serializable
enum class Feeling(val id: String, val label: String, val shortLabel: String) {
    FACIL("facil", "Fácil", "Fácil"),
    JUSTA("justa", "Justa", "Justa"),
    DURA("dura", "Dura", "Dura"),
    LIMITE("limite", "Límite", "Límite");

    companion object {
        fun fromId(raw: String?): Feeling? {
            if (raw.isNullOrBlank()) return null
            val norm = raw.trim().lowercase()
            return entries.firstOrNull {
                it.id == norm || it.label.lowercase() == norm
            }
        }
    }
}

@Serializable
data class WorkoutRecord(
    val id: Long = 0L,
    val source: WorkoutSource = WorkoutSource.INDOOR,
    val date: String, // YYYY-MM-DD
    val timestamp: Long,
    val title: String,
    val durationMinutes: Int,
    val avgBpm: Int? = null,
    val maxBpm: Int? = null,
    val zoneSeconds: Map<String, Int> = emptyMap(),
    val targetCompliancePct: Int? = null,
    val cardiacDriftPct: Double? = null,
    val trimpLoad: Double = 0.0,
    val feeling: Feeling? = null,
    val resistanceLevel: String? = null,
    val routineId: String? = null,
    val category: WorkoutCategory = WorkoutCategory.FONDO,
    // Outdoor GPX compact summary fields (zero raw trackpoints)
    val distanceKm: Double? = null,
    val elevationGainM: Double? = null,
    val avgSpeedKmh: Double? = null,
    val vam: Double? = null,
    val routeTag: String? = null,
    val replacedCycleDay: Int? = null,
    val notes: String? = null
)

@Serializable
data class WeightEntry(
    val date: String, // YYYY-MM-DD
    val kg: Double
)
