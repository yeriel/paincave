package com.paincave.app.service

import android.os.SystemClock
import com.paincave.app.data.local.UserSettings
import com.paincave.app.domain.analytics.TrainingLoadCalculator
import com.paincave.app.domain.model.HrZoneStatus
import com.paincave.app.domain.model.Routine
import com.paincave.app.domain.model.WorkoutCategory
import com.paincave.app.domain.model.WorkoutStep
import com.paincave.app.domain.model.ZoneType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.roundToInt

enum class SessionPhaseState {
    IDLE,
    RUNNING,
    PAUSED,
    SUMMARY
}

data class CompletedSessionDraft(
    val routineId: String,
    val title: String,
    val category: WorkoutCategory,
    val date: String,
    val timestamp: Long,
    val durationMinutes: Int,
    val avgBpm: Int?,
    val maxBpm: Int?,
    val zoneSeconds: Map<String, Int>,
    val targetCompliancePct: Int?,
    val cardiacDriftPct: Double?,
    val trimpLoad: Double,
    val suggestedResistance: String?
)

data class ActiveSessionState(
    val phaseState: SessionPhaseState = SessionPhaseState.IDLE,
    val routine: Routine? = null,
    val useExtended: Boolean = false,
    val steps: List<WorkoutStep> = emptyList(),
    val currentStepIndex: Int = 0,
    val stepElapsedSec: Int = 0,
    val totalElapsedSec: Int = 0,
    val totalDurationSec: Int = 0,
    val hydrationBannerVisible: Boolean = false,
    val lastZoneCueText: String? = null,
    val summaryDraft: CompletedSessionDraft? = null
) {
    val currentStep: WorkoutStep? get() = steps.getOrNull(currentStepIndex)
    val nextStep: WorkoutStep? get() = steps.getOrNull(currentStepIndex + 1)
    val stepRemainingSec: Int
        get() = ((currentStep?.durationSec ?: 0) - stepElapsedSec).coerceAtLeast(0)
    val totalRemainingSec: Int
        get() = (totalDurationSec - totalElapsedSec).coerceAtLeast(0)
    val stepProgress: Float
        get() {
            val dur = currentStep?.durationSec ?: return 0f
            return if (dur <= 0) 0f else (stepElapsedSec.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
        }
    val totalProgress: Float
        get() = if (totalDurationSec <= 0) 0f else (totalElapsedSec.toFloat() / totalDurationSec.toFloat()).coerceIn(0f, 1f)
}

/**
 * Wall-clock accurate indoor workout timer & live physiological telemetry collector.
 * Driven by WorkoutForegroundService so it stays alive with screen off or backgrounded.
 */
class WorkoutSessionEngine(
    private val bleManager: BleHeartRateManager,
    private val audioManager: CoachAudioManager,
    private val settingsProvider: () -> UserSettings,
    private val onRequestStartForeground: () -> Unit,
    private val onRequestStopForeground: () -> Unit,
    private val onNotificationUpdate: (title: String, subtitle: String, isPaused: Boolean) -> Unit
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(ActiveSessionState())
    val state: StateFlow<ActiveSessionState> = _state.asStateFlow()

    private var timerJob: Job? = null
    private var hydrationHideJob: Job? = null
    private var lastTickRealtimeMs: Long = 0L
    private var accumulatedMs: Long = 0L

    // Telemetry accumulators for current session
    private val bpmSamples = mutableListOf<Int>()
    private val zoneSeconds = mutableMapOf<String, Int>()
    private var hrTargetHits = 0
    private var hrTargetTotal = 0
    private var maxBpmObserved = 0
    private var outOfZoneStreakSec = 0
    private var lastZoneAlertElapsedSec = -999
    private var lastHydrationElapsedSec = 0
    private var announcedUpcomingForStep = -1
    private var suggestedResistanceForSession: String? = null

    fun startSession(routine: Routine, useExtended: Boolean = false, lastResistance: String? = null) {
        val steps = routine.activeSteps(useExtended)
        if (steps.isEmpty()) return

        stopTimerInternal()
        resetTelemetry()
        suggestedResistanceForSession = lastResistance

        val totalSec = steps.sumOf { it.durationSec }
        _state.value = ActiveSessionState(
            phaseState = SessionPhaseState.RUNNING,
            routine = routine,
            useExtended = useExtended,
            steps = steps,
            currentStepIndex = 0,
            stepElapsedSec = 0,
            totalElapsedSec = 0,
            totalDurationSec = totalSec
        )

        onRequestStartForeground()
        announceStep(steps.first(), isStart = true)
        startTimerLoop()
    }

    fun togglePause() {
        val cur = _state.value
        when (cur.phaseState) {
            SessionPhaseState.RUNNING -> {
                stopTimerInternal()
                _state.update { it.copy(phaseState = SessionPhaseState.PAUSED) }
                pushNotification()
            }
            SessionPhaseState.PAUSED -> {
                _state.update { it.copy(phaseState = SessionPhaseState.RUNNING) }
                startTimerLoop()
                pushNotification()
            }
            else -> Unit
        }
    }

    fun seekDelta(deltaSec: Int) {
        val cur = _state.value
        val step = cur.currentStep ?: return
        if (cur.phaseState != SessionPhaseState.RUNNING && cur.phaseState != SessionPhaseState.PAUSED) return

        val newStepElapsed = (cur.stepElapsedSec + deltaSec).coerceIn(0, (step.durationSec - 1).coerceAtLeast(0))
        val appliedDelta = newStepElapsed - cur.stepElapsedSec
        val newTotalElapsed = (cur.totalElapsedSec + appliedDelta).coerceIn(0, cur.totalDurationSec)
        _state.update {
            it.copy(
                stepElapsedSec = newStepElapsed,
                totalElapsedSec = newTotalElapsed
            )
        }
        pushNotification()
    }

    fun skipToNextStep() {
        val cur = _state.value
        if (cur.phaseState != SessionPhaseState.RUNNING && cur.phaseState != SessionPhaseState.PAUSED) return
        val nextIdx = cur.currentStepIndex + 1
        if (nextIdx >= cur.steps.size) {
            completeSession()
            return
        }
        val elapsedBeforeNext = cur.steps.take(nextIdx).sumOf { it.durationSec }
        outOfZoneStreakSec = 0
        _state.update {
            it.copy(
                currentStepIndex = nextIdx,
                stepElapsedSec = 0,
                totalElapsedSec = elapsedBeforeNext
            )
        }
        announceStep(cur.steps[nextIdx], isStart = false)
        pushNotification()
    }

    fun finishEarly() {
        val cur = _state.value
        if (cur.phaseState == SessionPhaseState.IDLE || cur.phaseState == SessionPhaseState.SUMMARY) return
        completeSession()
    }

    fun cancelWithoutSaving() {
        stopTimerInternal()
        onRequestStopForeground()
        resetTelemetry()
        _state.value = ActiveSessionState()
    }

    fun dismissSummary() {
        _state.value = ActiveSessionState()
    }

    private fun startTimerLoop() {
        stopTimerInternal()
        lastTickRealtimeMs = SystemClock.elapsedRealtime()
        accumulatedMs = 0L

        timerJob = scope.launch {
            while (isActive) {
                delay(250L)
                val now = SystemClock.elapsedRealtime()
                val delta = (now - lastTickRealtimeMs).coerceAtLeast(0L)
                lastTickRealtimeMs = now
                accumulatedMs += delta

                while (accumulatedMs >= 1000L) {
                    accumulatedMs -= 1000L
                    onOneSecondTick()
                    if (_state.value.phaseState != SessionPhaseState.RUNNING) break
                }
            }
        }
    }

    private fun stopTimerInternal() {
        timerJob?.cancel()
        timerJob = null
    }

    private fun onOneSecondTick() {
        val cur = _state.value
        if (cur.phaseState != SessionPhaseState.RUNNING) return
        val step = cur.currentStep ?: return
        val settings = settingsProvider()

        // 1) Collect live BLE HR sample
        val bpm = bleManager.state.value.currentBpm
        if (bpm != null && bpm in 35..235) {
            bpmSamples.add(bpm)
            if (bpm > maxBpmObserved) maxBpmObserved = bpm

            val classified = settings.zoneConfig.classifyBpm(bpm, step.targetZone)
            zoneSeconds[classified.code] = (zoneSeconds[classified.code] ?: 0) + 1

            val status = settings.zoneConfig.statusFor(bpm, step.targetZone)
            hrTargetTotal++
            if (status == HrZoneStatus.IN_ZONE) {
                hrTargetHits++
                outOfZoneStreakSec = 0
            } else {
                outOfZoneStreakSec++
                if (settings.zoneAlertsEnabled &&
                    outOfZoneStreakSec >= 45 &&
                    (cur.totalElapsedSec - lastZoneAlertElapsedSec) >= 150
                ) {
                    lastZoneAlertElapsedSec = cur.totalElapsedSec
                    outOfZoneStreakSec = 0
                    val range = settings.zoneConfig.spokenRange(step.targetZone)
                    val cue = if (status == HrZoneStatus.HIGH) {
                        "Pulso alto en $bpm. Baja un punto la resistencia para volver a $range."
                    } else {
                        "Pulso bajo en $bpm. Sube cadencia o carga para entrar en $range."
                    }
                    audioManager.speak(cue, enabled = settings.voiceEnabled)
                    _state.update { it.copy(lastZoneCueText = cue) }
                }
            }
        }

        // 2) Advance timers
        val nextStepElapsed = cur.stepElapsedSec + 1
        val nextTotalElapsed = cur.totalElapsedSec + 1
        val remaining = step.durationSec - nextStepElapsed

        // 3) Hydration check
        val hydIntervalSec = settings.hydrationIntervalMin * 60
        if (hydIntervalSec > 0 && nextTotalElapsed > 0 && (nextTotalElapsed - lastHydrationElapsedSec) >= hydIntervalSec) {
            lastHydrationElapsedSec = nextTotalElapsed
            triggerHydrationReminder(settings.voiceEnabled)
        }

        // 4) Upcoming phase cue at 10s & 3-2-1 beeps
        val nextStep = cur.nextStep
        if (remaining == 10 && nextStep != null && announcedUpcomingForStep != cur.currentStepIndex) {
            announcedUpcomingForStep = cur.currentStepIndex
            audioManager.speak(
                "En diez segundos: ${nextStep.name}, a ${nextStep.cadenceLabel}.",
                enabled = settings.voiceEnabled
            )
        }
        if (remaining in 1..3) {
            audioManager.playCountdownTick(finalStep = false)
        }

        // 5) Step transition or finish
        if (nextStepElapsed >= step.durationSec) {
            audioManager.playCountdownTick(finalStep = true)
            val nextIdx = cur.currentStepIndex + 1
            if (nextIdx >= cur.steps.size) {
                _state.update { it.copy(totalElapsedSec = cur.totalDurationSec) }
                completeSession()
                return
            }
            outOfZoneStreakSec = 0
            _state.update {
                it.copy(
                    currentStepIndex = nextIdx,
                    stepElapsedSec = 0,
                    totalElapsedSec = nextTotalElapsed,
                    lastZoneCueText = null
                )
            }
            announceStep(cur.steps[nextIdx], isStart = false)
        } else {
            _state.update {
                it.copy(
                    stepElapsedSec = nextStepElapsed,
                    totalElapsedSec = nextTotalElapsed
                )
            }
        }

        pushNotification()
    }

    private fun announceStep(step: WorkoutStep, isStart: Boolean) {
        val settings = settingsProvider()
        val zoneRange = settings.zoneConfig.spokenRange(step.targetZone)
        val prefix = if (isStart) "Iniciando sesión. " else ""
        val extraCue = step.coachCue.takeIf { it.isNotBlank() }?.let { " $it" }.orEmpty()
        val text = "$prefix${step.name}. ${step.posture.label}, ${step.cadenceLabel}. Objetivo ${step.targetZone.shortLabel}, $zoneRange.$extraCue"
        audioManager.speak(text, enabled = settings.voiceEnabled)
    }

    private fun triggerHydrationReminder(voiceEnabled: Boolean) {
        audioManager.playHydrationChime()
        audioManager.speak("Recuerda beber agua.", enabled = voiceEnabled)
        _state.update { it.copy(hydrationBannerVisible = true) }
        hydrationHideJob?.cancel()
        hydrationHideJob = scope.launch {
            delay(8_000L)
            _state.update { it.copy(hydrationBannerVisible = false) }
        }
    }

    private fun completeSession() {
        stopTimerInternal()
        onRequestStopForeground()

        val cur = _state.value
        val routine = cur.routine ?: return
        val settings = settingsProvider()

        audioManager.speak("Sesión completada. Excelente entrenamiento.", enabled = settings.voiceEnabled)

        val actualMinutes = (cur.totalElapsedSec / 60.0).roundToInt().coerceAtLeast(1)
        val avgBpm = bpmSamples.takeIf { it.isNotEmpty() }?.average()?.roundToInt()
        val maxBpm = maxBpmObserved.takeIf { it > 0 }
        val compliance = if (hrTargetTotal >= 20) {
            ((hrTargetHits.toDouble() / hrTargetTotal.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
        } else null
        val drift = TrainingLoadCalculator.calculateCardiacDrift(bpmSamples)
        val zonesCopy = zoneSeconds.toMap()
        val trimp = TrainingLoadCalculator.calculateTrimp(
            durationMinutes = actualMinutes,
            avgBpm = avgBpm,
            zoneSeconds = zonesCopy,
            category = routine.category,
            zoneConfig = settings.zoneConfig
        )

        val draft = CompletedSessionDraft(
            routineId = routine.id,
            title = if (cur.useExtended && routine.extendedLabel != null) {
                "${routine.name} (${routine.extendedLabel})"
            } else {
                routine.name
            },
            category = routine.category,
            date = LocalDate.now().toString(),
            timestamp = System.currentTimeMillis(),
            durationMinutes = actualMinutes,
            avgBpm = avgBpm,
            maxBpm = maxBpm,
            zoneSeconds = zonesCopy,
            targetCompliancePct = compliance,
            cardiacDriftPct = drift,
            trimpLoad = trimp,
            suggestedResistance = suggestedResistanceForSession
        )

        _state.update {
            it.copy(
                phaseState = SessionPhaseState.SUMMARY,
                summaryDraft = draft
            )
        }
    }

    private fun pushNotification() {
        val cur = _state.value
        val step = cur.currentStep ?: return
        val bpm = bleManager.state.value.currentBpm
        val bpmText = bpm?.let { " · $it BPM" }.orEmpty()
        val remMin = cur.stepRemainingSec / 60
        val remSec = cur.stepRemainingSec % 60
        val remFmt = "%d:%02d".format(remMin, remSec)
        val title = "${cur.routine?.name ?: "Pain Cave"} ($remFmt)"
        val subtitle = "${step.name} · ${step.cadenceLabel}$bpmText"
        onNotificationUpdate(title, subtitle, cur.phaseState == SessionPhaseState.PAUSED)
    }

    private fun resetTelemetry() {
        bpmSamples.clear()
        zoneSeconds.clear()
        hrTargetHits = 0
        hrTargetTotal = 0
        maxBpmObserved = 0
        outOfZoneStreakSec = 0
        lastZoneAlertElapsedSec = -999
        lastHydrationElapsedSec = 0
        announcedUpcomingForStep = -1
        hydrationHideJob?.cancel()
    }
}
