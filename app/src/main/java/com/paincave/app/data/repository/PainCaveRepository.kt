package com.paincave.app.data.repository

import com.paincave.app.data.local.CycleDayEntity
import com.paincave.app.data.local.DefaultPlanSeeder
import com.paincave.app.data.local.PainCaveDatabase
import com.paincave.app.data.local.RoutineEntity
import com.paincave.app.data.local.UserPreferences
import com.paincave.app.data.local.UserSettings
import com.paincave.app.data.local.WeightEntity
import com.paincave.app.data.local.WorkoutEntity
import com.paincave.app.domain.analytics.TrainingLoadCalculator
import com.paincave.app.domain.model.CycleDayConfig
import com.paincave.app.domain.model.PlanExportBundle
import com.paincave.app.domain.model.Routine
import com.paincave.app.domain.model.WeightEntry
import com.paincave.app.domain.model.WorkoutRecord
import com.paincave.app.domain.model.ZoneRange
import com.paincave.app.domain.parser.BackupMigrationParser
import com.paincave.app.domain.parser.FullAndroidBackup
import com.paincave.app.domain.parser.ImportedBackupResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.LocalDate

class PainCaveRepository(
    private val db: PainCaveDatabase,
    val preferences: UserPreferences
) {
    private val workoutDao = db.workoutDao()
    private val routineDao = db.routineDao()
    private val cycleDayDao = db.cycleDayDao()
    private val weightDao = db.weightDao()

    val workoutsFlow: Flow<List<WorkoutRecord>> =
        workoutDao.observeAll().map { list -> list.map { it.toDomain() } }

    val routinesFlow: Flow<List<Routine>> =
        routineDao.observeAll().map { list -> list.map { it.toDomain() } }

    val cycleDaysFlow: Flow<List<CycleDayConfig>> =
        cycleDayDao.observeAll().map { list -> list.map { it.toDomain() } }

    val weightsFlow: Flow<List<WeightEntry>> =
        weightDao.observeAll().map { list -> list.map { it.toDomain() } }

    val settingsFlow: Flow<UserSettings> = preferences.settingsFlow

    suspend fun ensureSeeded() {
        if (routineDao.count() == 0) {
            val defaults = DefaultPlanSeeder.defaultRoutines()
            routineDao.upsertAll(defaults.mapIndexed { idx, r -> RoutineEntity.fromDomain(r, idx) })
        }
        if (cycleDayDao.count() == 0) {
            val defaultDays = DefaultPlanSeeder.defaultCycleDays()
            cycleDayDao.upsertAll(defaultDays.map { CycleDayEntity.fromDomain(it) })
        }
    }

    suspend fun resetDefaultPlan() {
        routineDao.deleteAll()
        cycleDayDao.deleteAll()
        val defaults = DefaultPlanSeeder.defaultRoutines()
        routineDao.upsertAll(defaults.mapIndexed { idx, r -> RoutineEntity.fromDomain(r, idx) })
        cycleDayDao.upsertAll(DefaultPlanSeeder.defaultCycleDays().map { CycleDayEntity.fromDomain(it) })
    }

    suspend fun saveWorkout(record: WorkoutRecord): Long {
        val settings = preferences.getSettings()
        val trimp = if (record.trimpLoad > 0.0) {
            record.trimpLoad
        } else {
            TrainingLoadCalculator.calculateTrimp(
                durationMinutes = record.durationMinutes,
                avgBpm = record.avgBpm,
                zoneSeconds = record.zoneSeconds,
                category = record.category,
                zoneConfig = settings.zoneConfig
            )
        }
        val vam = record.vam ?: TrainingLoadCalculator.calculateVam(
            elevationGainM = record.elevationGainM,
            durationMinutes = record.durationMinutes
        )
        return workoutDao.insert(WorkoutEntity.fromDomain(record.copy(trimpLoad = trimp, vam = vam)))
    }

    suspend fun deleteWorkout(id: Long) {
        workoutDao.deleteById(id)
    }

    suspend fun getLastResistanceFor(routineId: String, title: String): String? {
        return workoutDao.getLastResistanceFor(routineId, title)
    }

    suspend fun saveWeight(date: String, kg: Double) {
        weightDao.upsert(WeightEntity(date = date, kg = kg))
    }

    suspend fun deleteWeight(date: String) {
        weightDao.deleteByDate(date)
    }

    suspend fun upsertRoutine(routine: Routine) {
        val existing = routineDao.getAll()
        val idx = existing.indexOfFirst { it.id == routine.id }.takeIf { it >= 0 } ?: existing.size
        routineDao.upsert(RoutineEntity.fromDomain(routine, sortOrder = idx))
    }

    suspend fun deleteRoutine(routineId: String) {
        routineDao.deleteById(routineId)
        val updatedCycle = cycleDayDao.getAll().map { day ->
            if (day.routineId == routineId) {
                day.copy(routineId = null, isRestDay = true, label = "Descanso Total")
            } else {
                day
            }
        }
        cycleDayDao.deleteAll()
        cycleDayDao.upsertAll(updatedCycle)
    }

    suspend fun saveCycleDays(days: List<CycleDayConfig>) {
        val normalized = days.mapIndexed { idx, d -> d.copy(dayIndex = idx + 1) }
        cycleDayDao.deleteAll()
        cycleDayDao.upsertAll(normalized.map { CycleDayEntity.fromDomain(it) })
    }

    suspend fun alignCycleToday(dayIndex: Int) {
        preferences.setCycleAnchor(LocalDate.now().toString(), dayIndex)
    }

    suspend fun updateHeartRateConfig(
        maxHr: Int,
        restHr: Int,
        customZones: Map<String, ZoneRange>
    ) {
        preferences.updateHeartRateConfig(maxHr, restHr, customZones)
    }

    suspend fun exportFullBackupJson(): String {
        val settings = preferences.getSettings()
        val workouts = workoutDao.getAll().map { it.toDomain() }
        val weights = weightDao.getAll().map { it.toDomain() }
        val routines = routineDao.getAll().map { it.toDomain() }
        val cycleDays = cycleDayDao.getAll().map { it.toDomain() }

        return BackupMigrationParser.exportFullBackup(
            FullAndroidBackup(
                exportedAt = Instant.now().toString(),
                maxHr = settings.maxHr,
                restHr = settings.restHr,
                customZones = settings.customZones,
                cycleAnchorDate = settings.cycleAnchorDate,
                cycleAnchorDay = settings.cycleAnchorDay,
                workouts = workouts,
                weights = weights,
                routines = routines,
                cycleDays = cycleDays
            )
        )
    }

    suspend fun exportPlanJson(): String {
        val settings = preferences.getSettings()
        val routines = routineDao.getAll().map { it.toDomain() }
        val cycleDays = cycleDayDao.getAll().map { it.toDomain() }
        return BackupMigrationParser.exportPlan(
            PlanExportBundle(
                exportedAt = Instant.now().toString(),
                maxHr = settings.maxHr,
                restHr = settings.restHr,
                customZones = settings.customZones,
                routines = routines,
                cycleDays = cycleDays
            )
        )
    }

    suspend fun importPlanJson(rawJson: String): PlanExportBundle {
        val bundle = BackupMigrationParser.importPlan(rawJson)
        if (bundle.routines.isNotEmpty()) {
            routineDao.deleteAll()
            routineDao.upsertAll(bundle.routines.mapIndexed { idx, r -> RoutineEntity.fromDomain(r, idx) })
        }
        if (bundle.cycleDays.isNotEmpty()) {
            saveCycleDays(bundle.cycleDays)
        }
        preferences.updateHeartRateConfig(bundle.maxHr, bundle.restHr, bundle.customZones)
        return bundle
    }

    suspend fun importBackupJson(rawJson: String, replaceExistingWorkouts: Boolean = false): ImportedBackupResult {
        val settings = preferences.getSettings()
        val imported = BackupMigrationParser.importBackup(rawJson, settings.zoneConfig)

        if (replaceExistingWorkouts) {
            workoutDao.deleteAll()
        }

        val existingKeys = if (replaceExistingWorkouts) {
            emptySet()
        } else {
            workoutDao.getAll().map { "${it.date}|${it.title}|${it.durationMinutes}|${it.timestamp}" }.toSet()
        }

        val toInsert = imported.workouts
            .filter { w ->
                val key = "${w.date}|${w.title}|${w.durationMinutes}|${w.timestamp}"
                key !in existingKeys
            }
            .map { WorkoutEntity.fromDomain(it.copy(id = 0L)) }

        if (toInsert.isNotEmpty()) {
            workoutDao.insertAll(toInsert)
        }

        if (imported.weights.isNotEmpty()) {
            weightDao.upsertAll(imported.weights.map { WeightEntity.fromDomain(it) })
        }

        if (!imported.routines.isNullOrEmpty()) {
            routineDao.deleteAll()
            routineDao.upsertAll(imported.routines.mapIndexed { idx, r -> RoutineEntity.fromDomain(r, idx) })
        }

        if (!imported.cycleDays.isNullOrEmpty()) {
            saveCycleDays(imported.cycleDays)
        }

        if (imported.maxHr != null || imported.restHr != null || imported.customZones != null) {
            preferences.updateHeartRateConfig(
                maxHr = imported.maxHr ?: settings.maxHr,
                restHr = imported.restHr ?: settings.restHr,
                customZones = imported.customZones ?: settings.customZones
            )
        }

        if (!imported.cycleAnchorDate.isNullOrBlank() && imported.cycleAnchorDay != null) {
            preferences.setCycleAnchor(imported.cycleAnchorDate, imported.cycleAnchorDay)
        }

        return imported
    }
}
