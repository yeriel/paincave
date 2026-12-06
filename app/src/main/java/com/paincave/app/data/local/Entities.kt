package com.paincave.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.paincave.app.domain.model.CycleDayConfig
import com.paincave.app.domain.model.Feeling
import com.paincave.app.domain.model.Routine
import com.paincave.app.domain.model.WeightEntry
import com.paincave.app.domain.model.WorkoutCategory
import com.paincave.app.domain.model.WorkoutRecord
import com.paincave.app.domain.model.WorkoutSource
import com.paincave.app.domain.model.WorkoutStep
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

internal val roomJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

@Entity(tableName = "workouts")
data class WorkoutEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val source: String,
    val date: String,
    val timestamp: Long,
    val title: String,
    val durationMinutes: Int,
    val avgBpm: Int?,
    val maxBpm: Int?,
    val zoneSecondsJson: String,
    val targetCompliancePct: Int?,
    val cardiacDriftPct: Double?,
    val trimpLoad: Double,
    val feeling: String?,
    val resistanceLevel: String?,
    val routineId: String?,
    val category: String,
    val distanceKm: Double?,
    val elevationGainM: Double?,
    val avgSpeedKmh: Double?,
    val vam: Double?,
    val routeTag: String?,
    val replacedCycleDay: Int?,
    val notes: String?
) {
    fun toDomain(): WorkoutRecord {
        val zones = try {
            roomJson.decodeFromString<Map<String, Int>>(zoneSecondsJson)
        } catch (_: Exception) {
            emptyMap()
        }
        return WorkoutRecord(
            id = id,
            source = runCatching { WorkoutSource.valueOf(source) }.getOrDefault(WorkoutSource.INDOOR),
            date = date,
            timestamp = timestamp,
            title = title,
            durationMinutes = durationMinutes,
            avgBpm = avgBpm,
            maxBpm = maxBpm,
            zoneSeconds = zones,
            targetCompliancePct = targetCompliancePct,
            cardiacDriftPct = cardiacDriftPct,
            trimpLoad = trimpLoad,
            feeling = Feeling.fromId(feeling),
            resistanceLevel = resistanceLevel,
            routineId = routineId,
            category = WorkoutCategory.fromId(category),
            distanceKm = distanceKm,
            elevationGainM = elevationGainM,
            avgSpeedKmh = avgSpeedKmh,
            vam = vam,
            routeTag = routeTag,
            replacedCycleDay = replacedCycleDay,
            notes = notes
        )
    }

    companion object {
        fun fromDomain(record: WorkoutRecord): WorkoutEntity = WorkoutEntity(
            id = record.id,
            source = record.source.name,
            date = record.date,
            timestamp = record.timestamp,
            title = record.title,
            durationMinutes = record.durationMinutes,
            avgBpm = record.avgBpm,
            maxBpm = record.maxBpm,
            zoneSecondsJson = roomJson.encodeToString(record.zoneSeconds),
            targetCompliancePct = record.targetCompliancePct,
            cardiacDriftPct = record.cardiacDriftPct,
            trimpLoad = record.trimpLoad,
            feeling = record.feeling?.id,
            resistanceLevel = record.resistanceLevel,
            routineId = record.routineId,
            category = record.category.id,
            distanceKm = record.distanceKm,
            elevationGainM = record.elevationGainM,
            avgSpeedKmh = record.avgSpeedKmh,
            vam = record.vam,
            routeTag = record.routeTag,
            replacedCycleDay = record.replacedCycleDay,
            notes = record.notes
        )
    }
}

@Entity(tableName = "routines")
data class RoutineEntity(
    @PrimaryKey val id: String,
    val name: String,
    val subtitle: String,
    val category: String,
    val stepsJson: String,
    val extendedStepsJson: String?,
    val extendedLabel: String?,
    val isSystem: Boolean,
    val sortOrder: Int = 0
) {
    fun toDomain(): Routine {
        val steps = runCatching {
            roomJson.decodeFromString<List<WorkoutStep>>(stepsJson)
        }.getOrDefault(emptyList())
        val ext = extendedStepsJson?.let {
            runCatching { roomJson.decodeFromString<List<WorkoutStep>>(it) }.getOrNull()
        }
        return Routine(
            id = id,
            name = name,
            subtitle = subtitle,
            category = WorkoutCategory.fromId(category),
            steps = steps,
            extendedSteps = ext,
            extendedLabel = extendedLabel,
            isSystem = isSystem
        )
    }

    companion object {
        fun fromDomain(routine: Routine, sortOrder: Int = 0): RoutineEntity = RoutineEntity(
            id = routine.id,
            name = routine.name,
            subtitle = routine.subtitle,
            category = routine.category.id,
            stepsJson = roomJson.encodeToString(routine.steps),
            extendedStepsJson = routine.extendedSteps?.let { roomJson.encodeToString(it) },
            extendedLabel = routine.extendedLabel,
            isSystem = routine.isSystem,
            sortOrder = sortOrder
        )
    }
}

@Entity(tableName = "cycle_days")
data class CycleDayEntity(
    @PrimaryKey val dayIndex: Int,
    val label: String,
    val routineId: String?,
    val isRestDay: Boolean
) {
    fun toDomain(): CycleDayConfig = CycleDayConfig(
        dayIndex = dayIndex,
        label = label,
        routineId = routineId,
        isRestDay = isRestDay
    )

    companion object {
        fun fromDomain(day: CycleDayConfig): CycleDayEntity = CycleDayEntity(
            dayIndex = day.dayIndex,
            label = day.label,
            routineId = day.routineId,
            isRestDay = day.isRestDay
        )
    }
}

@Entity(tableName = "weights")
data class WeightEntity(
    @PrimaryKey val date: String,
    val kg: Double
) {
    fun toDomain(): WeightEntry = WeightEntry(date = date, kg = kg)

    companion object {
        fun fromDomain(entry: WeightEntry): WeightEntity = WeightEntity(date = entry.date, kg = entry.kg)
    }
}
