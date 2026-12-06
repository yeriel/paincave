package com.paincave.app.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class WorkoutCategory(val id: String, val label: String) {
    CALIDAD("calidad", "Calidad"),
    FONDO("fondo", "Fondo Z2"),
    FUERZA("fuerza", "Fuerza / SFR"),
    OUTDOOR("outdoor", "Exterior");

    companion object {
        fun fromId(raw: String?): WorkoutCategory {
            val v = raw?.trim()?.lowercase() ?: return FONDO
            return entries.firstOrNull { it.id == v } ?: when {
                v.contains("calidad") || v.contains("sweet") || v.contains("umbral") || v.contains("vo2") -> CALIDAD
                v.contains("fuerza") || v.contains("sfr") || v.contains("cadencia") || v.contains("neuro") -> FUERZA
                v.contains("outdoor") || v.contains("exterior") || v.contains("ruta") -> OUTDOOR
                else -> FONDO
            }
        }
    }
}

@Serializable
enum class Posture(val label: String) {
    SENTADO("Sentado"),
    AERO("Aero / Acople"),
    DE_PIE("De pie")
}

@Serializable
data class WorkoutStep(
    val id: String,
    val name: String,
    val durationSec: Int,
    val targetZone: ZoneType,
    val cadenceLabel: String,
    val cadenceRpm: Int = 90,
    val posture: Posture = Posture.SENTADO,
    val coachCue: String = ""
)

@Serializable
data class Routine(
    val id: String,
    val name: String,
    val subtitle: String,
    val category: WorkoutCategory,
    val steps: List<WorkoutStep>,
    val extendedSteps: List<WorkoutStep>? = null,
    val extendedLabel: String? = null,
    val isSystem: Boolean = false
) {
    val totalDurationSec: Int get() = steps.sumOf { it.durationSec }
    val totalMinutes: Int get() = (totalDurationSec / 60).coerceAtLeast(1)
    val extendedDurationSec: Int? get() = extendedSteps?.sumOf { it.durationSec }
    val extendedMinutes: Int? get() = extendedDurationSec?.let { (it / 60).coerceAtLeast(1) }

    fun activeSteps(useExtended: Boolean): List<WorkoutStep> {
        return if (useExtended && !extendedSteps.isNullOrEmpty()) extendedSteps else steps
    }
}

@Serializable
data class CycleDayConfig(
    val dayIndex: Int,
    val label: String,
    val routineId: String? = null,
    val isRestDay: Boolean = false
)

@Serializable
data class PlanExportBundle(
    val schemaVersion: Int = 2,
    val exportedAt: String,
    val maxHr: Int = 189,
    val restHr: Int = 55,
    val customZones: Map<String, ZoneRange> = emptyMap(),
    val routines: List<Routine>,
    val cycleDays: List<CycleDayConfig>
)
