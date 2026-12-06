package com.paincave.app.domain.parser

import com.paincave.app.domain.analytics.TrainingLoadCalculator
import com.paincave.app.domain.model.CycleDayConfig
import com.paincave.app.domain.model.Feeling
import com.paincave.app.domain.model.HeartRateZoneConfig
import com.paincave.app.domain.model.PlanExportBundle
import com.paincave.app.domain.model.Routine
import com.paincave.app.domain.model.WeightEntry
import com.paincave.app.domain.model.WorkoutCategory
import com.paincave.app.domain.model.WorkoutRecord
import com.paincave.app.domain.model.WorkoutSource
import com.paincave.app.domain.model.ZoneRange
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@Serializable
data class FullAndroidBackup(
    val schemaVersion: Int = 2,
    val app: String = "paincave-android",
    val exportedAt: String,
    val maxHr: Int = 189,
    val restHr: Int = 55,
    val customZones: Map<String, ZoneRange> = emptyMap(),
    val cycleAnchorDate: String? = null,
    val cycleAnchorDay: Int? = null,
    val workouts: List<WorkoutRecord> = emptyList(),
    val weights: List<WeightEntry> = emptyList(),
    val routines: List<Routine> = emptyList(),
    val cycleDays: List<CycleDayConfig> = emptyList()
)

data class ImportedBackupResult(
    val workouts: List<WorkoutRecord>,
    val weights: List<WeightEntry>,
    val routines: List<Routine>?,
    val cycleDays: List<CycleDayConfig>?,
    val maxHr: Int?,
    val restHr: Int?,
    val customZones: Map<String, ZoneRange>?,
    val cycleAnchorDate: String?,
    val cycleAnchorDay: Int?,
    val formatLabel: String
)

object BackupMigrationParser {

    val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }

    fun exportFullBackup(backup: FullAndroidBackup): String = json.encodeToString(backup)

    fun exportPlan(bundle: PlanExportBundle): String = json.encodeToString(bundle)

    fun importPlan(rawJson: String): PlanExportBundle = json.decodeFromString(rawJson)

    fun importBackup(rawJson: String, currentZoneConfig: HeartRateZoneConfig): ImportedBackupResult {
        val root = json.parseToJsonElement(rawJson).jsonObject

        // 1) Native Android v2 backup format
        if (root["app"]?.jsonPrimitive?.content == "paincave-android") {
            val parsed = json.decodeFromString<FullAndroidBackup>(rawJson)
            return ImportedBackupResult(
                workouts = parsed.workouts,
                weights = parsed.weights,
                routines = parsed.routines.takeIf { it.isNotEmpty() },
                cycleDays = parsed.cycleDays.takeIf { it.isNotEmpty() },
                maxHr = parsed.maxHr,
                restHr = parsed.restHr,
                customZones = parsed.customZones,
                cycleAnchorDate = parsed.cycleAnchorDate,
                cycleAnchorDay = parsed.cycleAnchorDay,
                formatLabel = "Pain Cave Android v2"
            )
        }

        // 2) Web Pain Cave backup format (paincave-backup-YYYY-MM-DD.json)
        val statsObj = root["stats"]?.jsonObject ?: root
        val planObj = root["plan"]?.jsonObject

        val workouts = statsObj["workouts"]?.jsonArray?.mapNotNull { elem ->
            parseWebWorkout(elem.jsonObject, currentZoneConfig)
        }.orEmpty()

        val weights = statsObj["weights"]?.jsonArray?.mapNotNull { elem ->
            val obj = elem.jsonObject
            val date = obj["date"]?.jsonPrimitive?.content ?: return@mapNotNull null
            val kg = obj["kg"]?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
            if (kg in 30.0..250.0) WeightEntry(date = date.take(10), kg = kg) else null
        }.orEmpty()

        val anchorDate = planObj?.get("cycleAnchorDate")?.jsonPrimitive?.content
        val anchorDay = planObj?.get("cycleAnchorDay")?.jsonPrimitive?.intOrNull
        val maxHr = root["settings"]?.jsonObject?.get("maxHR")?.jsonPrimitive?.intOrNull

        return ImportedBackupResult(
            workouts = workouts,
            weights = weights,
            routines = null,
            cycleDays = null,
            maxHr = maxHr,
            restHr = null,
            customZones = null,
            cycleAnchorDate = anchorDate,
            cycleAnchorDay = anchorDay,
            formatLabel = "Pain Cave Web (migración)"
        )
    }

    private fun parseWebWorkout(obj: JsonObject, zoneConfig: HeartRateZoneConfig): WorkoutRecord? {
        val dateRaw = obj["date"]?.jsonPrimitive?.content?.take(10) ?: return null
        val title = obj["session"]?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotEmpty() }
            ?: obj["title"]?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotEmpty() }
            ?: "Entrenamiento Indoor"

        val zoneSecMap = mutableMapOf<String, Int>()
        obj["zoneSeconds"]?.jsonObject?.forEach { (k, v) ->
            v.jsonPrimitive.intOrNull?.takeIf { it > 0 }?.let { zoneSecMap[k] = it }
        }

        val durationMin = obj["durationMinutes"]?.jsonPrimitive?.intOrNull
            ?: obj["duration"]?.jsonPrimitive?.intOrNull
            ?: (zoneSecMap.values.sum() / 60).takeIf { it > 0 }
            ?: inferDefaultMinutesFromTitle(title)

        val timestamp = obj["timestamp"]?.jsonPrimitive?.longOrNull
            ?: try {
                LocalDate.parse(dateRaw)
                    .atTime(12, 0)
                    .atZone(ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli()
            } catch (_: Exception) {
                Instant.now().toEpochMilli()
            }

        val avgBpm = obj["avgBpm"]?.jsonPrimitive?.intOrNull?.takeIf { it in 40..230 }
        val maxBpm = obj["maxBpm"]?.jsonPrimitive?.intOrNull?.takeIf { it in 40..240 }
        val compliance = obj["targetCompliancePct"]?.jsonPrimitive?.intOrNull?.coerceIn(0, 100)
        val drift = obj["cardiacDriftPct"]?.jsonPrimitive?.doubleOrNull
        val feeling = Feeling.fromId(obj["feeling"]?.jsonPrimitive?.content)
        val resistance = obj["resistanceLevel"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
        val routineId = obj["routineId"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
        val categoryRaw = obj["category"]?.jsonPrimitive?.content ?: title
        val category = WorkoutCategory.fromId(categoryRaw)

        val trimp = TrainingLoadCalculator.calculateTrimp(
            durationMinutes = durationMin,
            avgBpm = avgBpm,
            zoneSeconds = zoneSecMap,
            category = category,
            zoneConfig = zoneConfig
        )

        return WorkoutRecord(
            source = WorkoutSource.INDOOR,
            date = dateRaw,
            timestamp = timestamp,
            title = title,
            durationMinutes = durationMin,
            avgBpm = avgBpm,
            maxBpm = maxBpm,
            zoneSeconds = zoneSecMap,
            targetCompliancePct = compliance,
            cardiacDriftPct = drift,
            trimpLoad = trimp,
            feeling = feeling,
            resistanceLevel = resistance,
            routineId = routineId,
            category = category
        )
    }

    private fun inferDefaultMinutesFromTitle(title: String): Int {
        val lower = title.lowercase()
        return when {
            lower.contains("90") -> 90
            lower.contains("75") || lower.contains("fondo") -> 75
            lower.contains("sweet") || lower.contains("60") -> 60
            lower.contains("sfr") || lower.contains("fuerza") -> 58
            lower.contains("umbral") || lower.contains("vo2") || lower.contains("cadencia") -> 55
            lower.contains("descarga") || lower.contains("40") -> 40
            else -> 50
        }
    }
}
