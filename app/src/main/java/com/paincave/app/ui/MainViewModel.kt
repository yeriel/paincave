package com.paincave.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.paincave.app.AppContainer
import com.paincave.app.data.local.UserSettings
import com.paincave.app.domain.analytics.AnalyticsEngine
import com.paincave.app.domain.analytics.TrainingLoadCalculator
import com.paincave.app.domain.model.AnalyticsSnapshot
import com.paincave.app.domain.model.CycleDayConfig
import com.paincave.app.domain.model.CycleStatus
import com.paincave.app.domain.model.Feeling
import com.paincave.app.domain.model.Routine
import com.paincave.app.domain.model.WeightEntry
import com.paincave.app.domain.model.WorkoutCategory
import com.paincave.app.domain.model.WorkoutRecord
import com.paincave.app.domain.model.WorkoutSource
import com.paincave.app.domain.model.ZoneRange
import com.paincave.app.domain.parser.GpxParser
import com.paincave.app.domain.parser.ParsedGpxSummary
import com.paincave.app.service.ActiveSessionState
import com.paincave.app.service.BleUiState
import com.paincave.app.service.CompletedSessionDraft
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

data class WeekPillDay(
    val date: String,
    val label: String,
    val isToday: Boolean,
    val hasWorkout: Boolean,
    val isOutdoor: Boolean
)

data class MainUiState(
    val settings: UserSettings = UserSettings(),
    val routines: List<Routine> = emptyList(),
    val cycleDays: List<CycleDayConfig> = emptyList(),
    val workouts: List<WorkoutRecord> = emptyList(),
    val weights: List<WeightEntry> = emptyList(),
    val cycleStatus: CycleStatus = CycleStatus(1, 8, null, null, false),
    val weekPills: List<WeekPillDay> = emptyList(),
    val analytics: AnalyticsSnapshot? = null,
    val todayWeightLogged: WeightEntry? = null
)

class MainViewModel(private val container: AppContainer) : ViewModel() {

    private val repo = container.repository
    val bleState: StateFlow<BleUiState> = container.bleManager.state
    val sessionState: StateFlow<ActiveSessionState> = container.sessionEngine.state

    private val _toastMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastMessages: SharedFlow<String> = _toastMessages.asSharedFlow()

    private val _pendingGpxSummary = MutableStateFlow<ParsedGpxSummary?>(null)
    val pendingGpxSummary: StateFlow<ParsedGpxSummary?> = _pendingGpxSummary.asStateFlow()

    private val _showGpxSheet = MutableStateFlow(false)
    val showGpxSheet: StateFlow<Boolean> = _showGpxSheet.asStateFlow()

    private val _lastResistanceHint = MutableStateFlow<String?>(null)
    val lastResistanceHint: StateFlow<String?> = _lastResistanceHint.asStateFlow()

    val uiState: StateFlow<MainUiState> = combine(
        repo.settingsFlow,
        repo.routinesFlow,
        repo.cycleDaysFlow,
        repo.workoutsFlow,
        repo.weightsFlow
    ) { settings, routines, cycleDays, workouts, weights ->
        val today = LocalDate.now()
        val anchorDate = TrainingLoadCalculator.parseLocalDateSafe(settings.cycleAnchorDate) ?: today
        val cycleLen = cycleDays.size.coerceAtLeast(1)
        val todayDayNum = TrainingLoadCalculator.getCycleDayForDate(
            targetDate = today,
            anchorDate = anchorDate,
            anchorDay = settings.cycleAnchorDay,
            cycleLength = cycleLen
        )
        val dayCfg = cycleDays.firstOrNull { it.dayIndex == todayDayNum }
        val todayRoutine = dayCfg?.routineId?.let { id -> routines.firstOrNull { it.id == id } }
        val cycleStatus = CycleStatus(
            todayCycleDay = todayDayNum,
            cycleLength = cycleLen,
            dayConfig = dayCfg,
            routine = todayRoutine,
            isRestDay = dayCfg?.isRestDay == true || todayRoutine == null
        )

        val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val labels = arrayOf("L", "M", "X", "J", "V", "S", "D")
        val byDate = workouts.groupBy { it.date }
        val weekPills = (0 until 7).map { i ->
            val d = monday.plusDays(i.toLong())
            val key = d.toString()
            val list = byDate[key].orEmpty()
            WeekPillDay(
                date = key,
                label = labels[i],
                isToday = d == today,
                hasWorkout = list.isNotEmpty(),
                isOutdoor = list.any { it.source == WorkoutSource.OUTDOOR }
            )
        }

        val analytics = AnalyticsEngine.buildSnapshot(
            workouts = workouts,
            weights = weights,
            cycleDays = cycleDays,
            anchorDate = anchorDate,
            anchorDay = settings.cycleAnchorDay,
            zoneConfig = settings.zoneConfig,
            today = today
        )

        val todayWeight = weights.firstOrNull { it.date == today.toString() }

        MainUiState(
            settings = settings,
            routines = routines,
            cycleDays = cycleDays,
            workouts = workouts,
            weights = weights,
            cycleStatus = cycleStatus,
            weekPills = weekPills,
            analytics = analytics,
            todayWeightLogged = todayWeight
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MainUiState()
    )

    fun refreshResistanceHintFor(routine: Routine?) {
        if (routine == null) {
            _lastResistanceHint.value = null
            return
        }
        viewModelScope.launch {
            _lastResistanceHint.value = repo.getLastResistanceFor(routine.id, routine.name)
        }
    }

    fun startIndoorWorkout(routine: Routine, useExtended: Boolean = false) {
        viewModelScope.launch {
            val lastRes = repo.getLastResistanceFor(routine.id, routine.name)
            container.sessionEngine.startSession(routine, useExtended, lastRes)
        }
    }

    fun togglePause() = container.sessionEngine.togglePause()
    fun seekDelta(deltaSec: Int) = container.sessionEngine.seekDelta(deltaSec)
    fun skipStep() = container.sessionEngine.skipToNextStep()
    fun finishEarly() = container.sessionEngine.finishEarly()
    fun cancelSession() = container.sessionEngine.cancelWithoutSaving()

    fun saveCompletedIndoorSession(
        draft: CompletedSessionDraft,
        feeling: Feeling?,
        resistanceLevel: String?
    ) {
        viewModelScope.launch {
            val record = WorkoutRecord(
                source = WorkoutSource.INDOOR,
                date = draft.date,
                timestamp = draft.timestamp,
                title = draft.title,
                durationMinutes = draft.durationMinutes,
                avgBpm = draft.avgBpm,
                maxBpm = draft.maxBpm,
                zoneSeconds = draft.zoneSeconds,
                targetCompliancePct = draft.targetCompliancePct,
                cardiacDriftPct = draft.cardiacDriftPct,
                trimpLoad = draft.trimpLoad,
                feeling = feeling,
                resistanceLevel = resistanceLevel?.trim()?.takeIf { it.isNotEmpty() },
                routineId = draft.routineId,
                category = draft.category
            )
            repo.saveWorkout(record)
            container.sessionEngine.dismissSummary()
            notify("Sesión guardada en tu historial")
        }
    }

    fun discardSummary() {
        container.sessionEngine.dismissSummary()
    }

    // --- Outdoor GPX ---

    fun openGpxSheet(summary: ParsedGpxSummary? = null) {
        _pendingGpxSummary.value = summary
        _showGpxSheet.value = true
    }

    fun closeGpxSheet() {
        _showGpxSheet.value = false
        _pendingGpxSummary.value = null
    }

    fun parseGpxStream(inputStream: InputStream) {
        viewModelScope.launch {
            try {
                val summary = withContext(Dispatchers.IO) {
                    inputStream.use { GpxParser.parse(it) }
                }
                _pendingGpxSummary.value = summary
                _showGpxSheet.value = true
                notify("GPX leído: ${summary.distanceKm} km")
            } catch (e: Exception) {
                notify("No se pudo leer el archivo GPX: ${e.message ?: "formato inválido"}")
            }
        }
    }

    fun saveOutdoorWorkout(
        title: String,
        routeTag: String,
        date: String,
        durationMinutes: Int,
        distanceKm: Double?,
        elevationGainM: Double?,
        avgBpm: Int?,
        maxBpm: Int?,
        feeling: Feeling?,
        replaceTodayCycleDay: Boolean,
        notes: String?
    ) {
        viewModelScope.launch {
            val safeDuration = durationMinutes.coerceAtLeast(1)
            val avgSpeed = if (distanceKm != null && distanceKm > 0.0) {
                ((distanceKm / (safeDuration / 60.0)) * 10.0).toInt() / 10.0
            } else null
            val vam = TrainingLoadCalculator.calculateVam(elevationGainM, safeDuration)
            val ts = runCatching {
                LocalDate.parse(date).atTime(10, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            }.getOrElse { System.currentTimeMillis() }

            val curCycle = uiState.value.cycleStatus
            val replacedDay = if (replaceTodayCycleDay) curCycle.todayCycleDay else null

            val record = WorkoutRecord(
                source = WorkoutSource.OUTDOOR,
                date = date,
                timestamp = ts,
                title = title.trim().ifEmpty { routeTag.trim().ifEmpty { "Salida Exterior" } },
                durationMinutes = safeDuration,
                avgBpm = avgBpm,
                maxBpm = maxBpm,
                category = WorkoutCategory.OUTDOOR,
                feeling = feeling,
                distanceKm = distanceKm,
                elevationGainM = elevationGainM,
                avgSpeedKmh = avgSpeed,
                vam = vam,
                routeTag = routeTag.trim().takeIf { it.isNotEmpty() },
                replacedCycleDay = replacedDay,
                notes = notes?.trim()?.takeIf { it.isNotEmpty() }
            )
            repo.saveWorkout(record)
            closeGpxSheet()
            notify("Salida exterior registrada")
        }
    }

    fun deleteWorkout(id: Long) {
        viewModelScope.launch {
            repo.deleteWorkout(id)
            notify("Entrenamiento eliminado")
        }
    }

    // --- Body Weight ---

    fun saveWeight(kg: Double, date: String = LocalDate.now().toString()) {
        if (kg !in 30.0..250.0) {
            notify("Ingresa un peso válido entre 30 y 250 kg")
            return
        }
        viewModelScope.launch {
            repo.saveWeight(date, kg)
            notify("Peso registrado: $kg kg")
        }
    }

    // --- Routines & Cycle Editor ---

    fun saveRoutine(routine: Routine) {
        viewModelScope.launch {
            repo.upsertRoutine(routine)
            notify("Rutina guardada: ${routine.name}")
        }
    }

    fun deleteRoutine(routineId: String) {
        viewModelScope.launch {
            repo.deleteRoutine(routineId)
            notify("Rutina eliminada")
        }
    }

    fun saveCycleDays(days: List<CycleDayConfig>) {
        viewModelScope.launch {
            repo.saveCycleDays(days)
            notify("Ciclo actualizado (${days.size} días)")
        }
    }

    fun alignCycleToday(dayIndex: Int) {
        viewModelScope.launch {
            repo.alignCycleToday(dayIndex)
            notify("Hoy alineado al Día $dayIndex del ciclo")
        }
    }

    fun resetDefaultPlan() {
        viewModelScope.launch {
            repo.resetDefaultPlan()
            notify("Plan base de 8 días restaurado")
        }
    }

    // --- Preferences & Zones ---

    fun setDarkMode(enabled: Boolean) {
        viewModelScope.launch { repo.preferences.setDarkMode(enabled) }
    }

    fun setVoiceEnabled(enabled: Boolean) {
        viewModelScope.launch { repo.preferences.setVoiceEnabled(enabled) }
    }

    fun setZoneAlertsEnabled(enabled: Boolean) {
        viewModelScope.launch { repo.preferences.setZoneAlertsEnabled(enabled) }
    }

    fun setHydrationInterval(minutes: Int) {
        viewModelScope.launch { repo.preferences.setHydrationInterval(minutes) }
    }

    fun saveHeartRateConfig(maxHr: Int, restHr: Int, customZones: Map<String, ZoneRange>) {
        viewModelScope.launch {
            repo.updateHeartRateConfig(maxHr, restHr, customZones)
            notify("Zonas cardíacas actualizadas")
        }
    }

    // --- BLE ---

    fun startBleScan(filterHrOnly: Boolean = true) = container.bleManager.startScan(filterHrOnly)
    fun stopBleScan() = container.bleManager.stopScan()
    fun connectBle(address: String, name: String? = null) = container.bleManager.connect(address, name)
    fun disconnectBle() = container.bleManager.disconnect()

    // --- Backup & Plan JSON ---

    suspend fun exportFullBackupJson(): String = repo.exportFullBackupJson()
    suspend fun exportPlanJson(): String = repo.exportPlanJson()

    fun importBackupJson(rawJson: String) {
        viewModelScope.launch {
            try {
                val res = repo.importBackupJson(rawJson)
                notify("Importado (${res.formatLabel}): ${res.workouts.size} sesiones, ${res.weights.size} pesos")
            } catch (e: Exception) {
                notify("Error al importar backup: ${e.message ?: "JSON inválido"}")
            }
        }
    }

    fun importPlanJson(rawJson: String) {
        viewModelScope.launch {
            try {
                val bundle = repo.importPlanJson(rawJson)
                notify("Plan importado: ${bundle.routines.size} rutinas, ciclo de ${bundle.cycleDays.size} días")
            } catch (e: Exception) {
                notify("Error al importar plan: ${e.message ?: "JSON inválido"}")
            }
        }
    }

    private fun notify(msg: String) {
        _toastMessages.tryEmit(msg)
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(container) as T
        }
    }
}
