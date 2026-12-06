package com.paincave.app

import android.app.Application
import com.paincave.app.data.local.PainCaveDatabase
import com.paincave.app.data.local.UserPreferences
import com.paincave.app.data.local.UserSettings
import com.paincave.app.data.repository.PainCaveRepository
import com.paincave.app.service.BleHeartRateManager
import com.paincave.app.service.CoachAudioManager
import com.paincave.app.service.WorkoutForegroundService
import com.paincave.app.service.WorkoutSessionEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class AppContainer(application: Application) {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: PainCaveDatabase = PainCaveDatabase.getInstance(application)
    val preferences: UserPreferences = UserPreferences(application)
    val repository: PainCaveRepository = PainCaveRepository(database, preferences)

    private val latestSettings = MutableStateFlow(UserSettings())

    val bleManager: BleHeartRateManager = BleHeartRateManager(
        context = application,
        onDeviceConnected = { address, name ->
            appScope.launch { preferences.setLastBleDevice(address, name) }
        }
    )

    val audioManager: CoachAudioManager = CoachAudioManager(application)

    val sessionEngine: WorkoutSessionEngine = WorkoutSessionEngine(
        bleManager = bleManager,
        audioManager = audioManager,
        settingsProvider = { latestSettings.value },
        onRequestStartForeground = { WorkoutForegroundService.start(application) },
        onRequestStopForeground = { WorkoutForegroundService.stop(application) },
        onNotificationUpdate = { title, subtitle, isPaused ->
            WorkoutForegroundService.update(application, title, subtitle, isPaused)
        }
    )

    init {
        appScope.launch {
            repository.ensureSeeded()
        }
        appScope.launch {
            preferences.settingsFlow.collect { settings ->
                latestSettings.value = settings
            }
        }
    }
}

class PainCaveApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
