package com.paincave.app.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DirectionsBike
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paincave.app.service.SessionPhaseState
import com.paincave.app.ui.MainViewModel
import com.paincave.app.ui.cockpit.CockpitScreen
import com.paincave.app.ui.components.BleScannerSheet
import com.paincave.app.ui.profile.ProfileScreen
import com.paincave.app.ui.progress.ProgressScreen
import com.paincave.app.ui.theme.LocalPainCavePalette
import com.paincave.app.ui.theme.StravaOrange
import com.paincave.app.ui.train.OutdoorGpxSheet
import com.paincave.app.ui.train.RoutineEditorScreen
import com.paincave.app.ui.train.TrainScreen

enum class MainTab(val label: String, val icon: ImageVector) {
    TRAIN("Entrenar", Icons.Rounded.DirectionsBike),
    PROGRESS("Progreso", Icons.Rounded.Insights),
    PROFILE("Perfil", Icons.Rounded.Person)
}

@Composable
fun MainShell(
    viewModel: MainViewModel,
    onRequestBlePermissions: (onGranted: () -> Unit) -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val bleState by viewModel.bleState.collectAsState()
    val sessionState by viewModel.sessionState.collectAsState()
    val showGpxSheet by viewModel.showGpxSheet.collectAsState()
    val pendingGpx by viewModel.pendingGpxSummary.collectAsState()
    val lastResistanceHint by viewModel.lastResistanceHint.collectAsState()

    val palette = LocalPainCavePalette.current
    val snackbarHostState = remember { SnackbarHostState() }

    var activeTab by remember { mutableStateOf(MainTab.TRAIN) }
    var showBleSheet by remember { mutableStateOf(false) }
    var showRoutineEditor by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.toastMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val openBleWithPermissions = {
        onRequestBlePermissions {
            showBleSheet = true
        }
    }

    // 1) Fullscreen Cockpit mode hides bottom nav bar completely
    if (sessionState.phaseState != SessionPhaseState.IDLE) {
        CockpitScreen(
            sessionState = sessionState,
            bleState = bleState,
            zoneConfig = uiState.settings.zoneConfig,
            onTogglePause = viewModel::togglePause,
            onSeekDelta = viewModel::seekDelta,
            onSkipStep = viewModel::skipStep,
            onFinishEarly = viewModel::finishEarly,
            onCancelWithoutSaving = viewModel::cancelSession,
            onOpenBleSheet = openBleWithPermissions,
            onSaveSummary = viewModel::saveCompletedIndoorSession,
            onDiscardSummary = viewModel::discardSummary
        )
    } else if (showRoutineEditor) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            RoutineEditorScreen(
                routines = uiState.routines,
                cycleDays = uiState.cycleDays,
                onBack = { showRoutineEditor = false },
                onSaveRoutine = viewModel::saveRoutine,
                onDeleteRoutine = viewModel::deleteRoutine,
                onSaveCycleDays = viewModel::saveCycleDays,
                onResetDefaultPlan = viewModel::resetDefaultPlan
            )
        }
    } else {
        Scaffold(
            containerColor = palette.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                NavigationBar(
                    containerColor = palette.surface,
                    tonalElevation = 0.dp
                ) {
                    MainTab.entries.forEach { tab ->
                        val selected = activeTab == tab
                        NavigationBarItem(
                            selected = selected,
                            onClick = { activeTab = tab },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = {
                                Text(
                                    tab.label,
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = StravaOrange,
                                selectedTextColor = StravaOrange,
                                indicatorColor = palette.accentSoft,
                                unselectedIconColor = palette.textMuted,
                                unselectedTextColor = palette.textMuted
                            )
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                when (activeTab) {
                    MainTab.TRAIN -> TrainScreen(
                        uiState = uiState,
                        bleState = bleState,
                        lastResistanceHint = lastResistanceHint,
                        onRefreshResistanceHint = viewModel::refreshResistanceHintFor,
                        onToggleDarkMode = { viewModel.setDarkMode(!uiState.settings.isDarkMode) },
                        onOpenBleSheet = openBleWithPermissions,
                        onToggleVoice = { viewModel.setVoiceEnabled(!uiState.settings.voiceEnabled) },
                        onStartRoutine = viewModel::startIndoorWorkout,
                        onOpenOutdoorGpx = { viewModel.openGpxSheet() },
                        onOpenRoutineEditor = { showRoutineEditor = true },
                        onSaveWeight = { kg -> viewModel.saveWeight(kg) }
                    )

                    MainTab.PROGRESS -> ProgressScreen(
                        uiState = uiState,
                        onAlignCycleDay = viewModel::alignCycleToday,
                        onSaveWeight = { kg -> viewModel.saveWeight(kg) },
                        onDeleteWorkout = viewModel::deleteWorkout
                    )

                    MainTab.PROFILE -> ProfileScreen(
                        uiState = uiState,
                        bleState = bleState,
                        onSaveHrConfig = viewModel::saveHeartRateConfig,
                        onSetDarkMode = viewModel::setDarkMode,
                        onSetVoiceEnabled = viewModel::setVoiceEnabled,
                        onSetZoneAlertsEnabled = viewModel::setZoneAlertsEnabled,
                        onSetHydrationInterval = viewModel::setHydrationInterval,
                        onOpenBleSheet = openBleWithPermissions,
                        onOpenRoutineEditor = { showRoutineEditor = true },
                        onExportBackupJson = viewModel::exportFullBackupJson,
                        onImportBackupJson = viewModel::importBackupJson,
                        onExportPlanJson = viewModel::exportPlanJson,
                        onImportPlanJson = viewModel::importPlanJson
                    )
                }
            }
        }
    }

    if (showBleSheet) {
        BleScannerSheet(
            bleState = bleState,
            lastSavedAddress = uiState.settings.lastBleDeviceAddress,
            lastSavedName = uiState.settings.lastBleDeviceName,
            onDismiss = {
                viewModel.stopBleScan()
                showBleSheet = false
            },
            onStartScan = viewModel::startBleScan,
            onConnect = { addr, name ->
                viewModel.connectBle(addr, name)
            },
            onDisconnect = viewModel::disconnectBle
        )
    }

    if (showGpxSheet) {
        OutdoorGpxSheet(
            parsedGpx = pendingGpx,
            todayCycleLabel = uiState.cycleStatus.dayConfig?.label,
            todayIsRestDay = uiState.cycleStatus.isRestDay,
            onPickGpxStream = viewModel::parseGpxStream,
            onDismiss = viewModel::closeGpxSheet,
            onSave = viewModel::saveOutdoorWorkout
        )
    }
}
