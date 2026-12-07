package com.paincave.app.ui.train

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DirectionsBike
import androidx.compose.material.icons.rounded.EditCalendar
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paincave.app.domain.model.Routine
import com.paincave.app.domain.model.WorkoutCategory
import com.paincave.app.service.BleConnectionState
import com.paincave.app.service.BleUiState
import com.paincave.app.ui.MainUiState
import com.paincave.app.ui.components.AthleticCard
import com.paincave.app.ui.components.RoutineProfileBar
import com.paincave.app.ui.components.SectionLabel
import com.paincave.app.ui.theme.LocalPainCavePalette
import com.paincave.app.ui.theme.StravaOrange

@Composable
fun TrainScreen(
    uiState: MainUiState,
    bleState: BleUiState,
    lastResistanceHint: String?,
    onRefreshResistanceHint: (Routine?) -> Unit,
    onToggleDarkMode: () -> Unit,
    onOpenBleSheet: () -> Unit,
    onToggleVoice: () -> Unit,
    onStartRoutine: (Routine, Boolean) -> Unit,
    onOpenOutdoorGpx: () -> Unit,
    onOpenRoutineEditor: () -> Unit,
    onSaveWeight: (Double) -> Unit
) {
    val palette = LocalPainCavePalette.current
    var selectedFilter by remember { mutableStateOf<WorkoutCategory?>(null) }
    var useExtendedHero by remember { mutableStateOf(false) }
    var expandedRoutineId by remember { mutableStateOf<String?>(null) }

    val todayRoutine = uiState.cycleStatus.routine
    LaunchedEffect(todayRoutine?.id) {
        useExtendedHero = false
        onRefreshResistanceHint(todayRoutine)
    }

    val filteredRoutines = remember(uiState.routines, selectedFilter) {
        if (selectedFilter == null) uiState.routines
        else uiState.routines.filter { it.category == selectedFilter }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1) Compact Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(StravaOrange)
                    )
                    Column {
                        Text(
                            text = "Entrenar",
                            color = palette.textPrimary,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.4).sp
                        )
                        Text(
                            text = "Día ${uiState.cycleStatus.todayCycleDay} de ${uiState.cycleStatus.cycleLength} · ${uiState.cycleStatus.dayConfig?.label ?: "Plan activo"}",
                            color = palette.textSecondary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = onToggleDarkMode,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(palette.surface)
                            .border(1.dp, palette.border, CircleShape)
                    ) {
                        Icon(
                            imageVector = if (uiState.settings.isDarkMode) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = "Tema",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    val bleConnected = bleState.connectionState == BleConnectionState.CONNECTED
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (bleConnected) palette.positiveSoft else palette.surface)
                            .border(
                                1.dp,
                                if (bleConnected) palette.positive else palette.border,
                                CircleShape
                            )
                            .clickable(onClick = onOpenBleSheet)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (bleConnected) Icons.Rounded.BluetoothConnected else Icons.Rounded.Bluetooth,
                            contentDescription = "BLE",
                            tint = if (bleConnected) palette.positive else StravaOrange,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (bleConnected && bleState.currentBpm != null) "${bleState.currentBpm}" else "BLE",
                            color = if (bleConnected) palette.positive else palette.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = if (bleConnected) FontFamily.Monospace else FontFamily.Default
                        )
                    }
                }
            }
        }

        // 2) Weekly Summary Card + L..D pills
        item {
            val analytics = uiState.analytics
            AthleticCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        SectionLabel("Esta semana")
                        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "${analytics?.thisWeekMinutes ?: 0}",
                                color = palette.textPrimary,
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Black,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(
                                text = "min",
                                color = palette.textSecondary,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                        }
                        Text(
                            text = "${analytics?.thisWeekSessions ?: 0} sesiones · TRIMP ${(analytics?.thisWeekTrimp ?: 0.0).toInt()}",
                            color = palette.positive,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.Bottom) {
                        uiState.weekPills.forEach { day ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                val capsuleColor = when {
                                    day.hasWorkout && day.isOutdoor -> palette.positive
                                    day.hasWorkout -> StravaOrange
                                    day.isToday -> StravaOrange.copy(alpha = 0.40f)
                                    else -> palette.surfaceElevated
                                }
                                Box(
                                    modifier = Modifier
                                        .width(9.dp)
                                        .height(34.dp)
                                        .clip(CircleShape)
                                        .background(capsuleColor)
                                )
                                Text(
                                    text = day.label,
                                    color = if (day.isToday) StravaOrange else palette.textMuted,
                                    fontSize = 10.sp,
                                    fontWeight = if (day.isToday) FontWeight.ExtraBold else FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3) Hero Today Card (Active Session OR Rest Day with Weight Logger)
        item {
            if (uiState.cycleStatus.isRestDay || todayRoutine == null) {
                RestDayHeroCard(
                    dayNum = uiState.cycleStatus.todayCycleDay,
                    todayWeightKg = uiState.todayWeightLogged?.kg,
                    latestWeightKg = uiState.weights.lastOrNull()?.kg,
                    onSaveWeight = onSaveWeight
                )
            } else {
                ActiveTodayHeroCard(
                    dayNum = uiState.cycleStatus.todayCycleDay,
                    routine = todayRoutine,
                    useExtended = useExtendedHero,
                    onToggleExtended = { useExtendedHero = it },
                    lastResistanceHint = lastResistanceHint,
                    onStart = { onStartRoutine(todayRoutine, useExtendedHero) }
                )
            }
        }

        // 4) Quick Actions: Outdoor GPX + Plan/Routine Editor
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenOutdoorGpx,
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                ) {
                    Icon(Icons.Rounded.Terrain, contentDescription = null, tint = palette.positive, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Salida GPX", color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                }

                OutlinedButton(
                    onClick = onOpenRoutineEditor,
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                ) {
                    Icon(Icons.Rounded.EditCalendar, contentDescription = null, tint = StravaOrange, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Editar Plan", color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                }
            }
        }

        // 5) Category Filters + Voice Chip
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChipPill("Todas", selectedFilter == null) { selectedFilter = null }
                FilterChipPill("Calidad", selectedFilter == WorkoutCategory.CALIDAD) {
                    selectedFilter = WorkoutCategory.CALIDAD
                }
                FilterChipPill("Fondo Z2", selectedFilter == WorkoutCategory.FONDO) {
                    selectedFilter = WorkoutCategory.FONDO
                }
                FilterChipPill("Fuerza / SFR", selectedFilter == WorkoutCategory.FUERZA) {
                    selectedFilter = WorkoutCategory.FUERZA
                }

                Spacer(Modifier.width(4.dp))

                val voiceOn = uiState.settings.voiceEnabled
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (voiceOn) palette.accentSoft else palette.surface)
                        .border(1.dp, if (voiceOn) StravaOrange else palette.border, CircleShape)
                        .clickable(onClick = onToggleVoice)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = if (voiceOn) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                        contentDescription = null,
                        tint = if (voiceOn) StravaOrange else palette.textMuted,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = if (voiceOn) "Voz ON" else "Voz OFF",
                        color = if (voiceOn) StravaOrange else palette.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // 6) Routine Catalog Cards
        items(filteredRoutines, key = { it.id }) { routine ->
            val isToday = routine.id == todayRoutine?.id
            val isExpanded = expandedRoutineId == routine.id
            RoutineCatalogCard(
                routine = routine,
                isToday = isToday,
                isExpanded = isExpanded,
                onClick = {
                    if (routine.extendedSteps != null) {
                        expandedRoutineId = if (isExpanded) null else routine.id
                    } else {
                        onStartRoutine(routine, false)
                    }
                },
                onStartVariant = { ext -> onStartRoutine(routine, ext) }
            )
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun ActiveTodayHeroCard(
    dayNum: Int,
    routine: Routine,
    useExtended: Boolean,
    onToggleExtended: (Boolean) -> Unit,
    lastResistanceHint: String?,
    onStart: () -> Unit
) {
    val palette = LocalPainCavePalette.current
    val activeSteps = routine.activeSteps(useExtended)
    val durationMin = if (useExtended) routine.extendedMinutes ?: routine.totalMinutes else routine.totalMinutes

    AthleticCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.DirectionsBike, contentDescription = null, tint = StravaOrange, modifier = Modifier.size(15.dp))
                    Text(
                        text = "DÍA $dayNum · HOY",
                        color = StravaOrange,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.8.sp
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.surfaceElevated)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "$durationMin min",
                        color = palette.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = routine.name,
                    color = palette.textPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = routine.subtitle,
                    color = palette.textSecondary,
                    fontSize = 13.sp
                )
            }

            RoutineProfileBar(steps = activeSteps, height = 34.dp)

            if (!routine.extendedSteps.isNullOrEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DurationToggleChip(
                        label = "${routine.totalMinutes} min · Base",
                        selected = !useExtended,
                        modifier = Modifier.weight(1f),
                        onClick = { onToggleExtended(false) }
                    )
                    DurationToggleChip(
                        label = "${routine.extendedMinutes} min · Extra",
                        selected = useExtended,
                        modifier = Modifier.weight(1f),
                        onClick = { onToggleExtended(true) }
                    )
                }
            }

            if (!lastResistanceHint.isNullOrBlank()) {
                Text(
                    text = "Última resistencia usada: $lastResistanceHint",
                    color = palette.positive,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Button(
                onClick = onStart,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = StravaOrange, contentColor = Color.White)
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Iniciar Sesión", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
            }
        }
    }
}

@Composable
private fun RestDayHeroCard(
    dayNum: Int,
    todayWeightKg: Double?,
    latestWeightKg: Double?,
    onSaveWeight: (Double) -> Unit
) {
    val palette = LocalPainCavePalette.current
    var weightInput by remember(todayWeightKg, latestWeightKg) {
        mutableStateOf(
            (todayWeightKg ?: latestWeightKg)?.let { "%.1f".format(it).replace(',', '.') }.orEmpty()
        )
    }

    AthleticCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.NightsStay, contentDescription = null, tint = StravaOrange, modifier = Modifier.size(18.dp))
                Text(
                    text = "DÍA $dayNum · DESCANSO TOTAL",
                    color = StravaOrange,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.8.sp
                )
            }
            Text(
                text = "Asimilación y recuperación muscular",
                color = palette.textPrimary,
                fontSize = 19.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = "Día ideal para registrar tu peso matutino en ayunas y seguir tu evolución W/kg en Progreso.",
                color = palette.textSecondary,
                fontSize = 13.sp
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = weightInput,
                    onValueChange = { weightInput = it },
                    label = { Text("Peso (kg)", maxLines = 1) },
                    leadingIcon = { Icon(Icons.Rounded.MonitorWeight, contentDescription = null) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                )
                Button(
                    onClick = {
                        weightInput.replace(',', '.').toDoubleOrNull()?.let(onSaveWeight)
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(54.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = StravaOrange)
                ) {
                    Text(if (todayWeightKg != null) "Guardar" else "Guardar", fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }

            if (todayWeightKg != null) {
                Text(
                    text = "Registrado hoy: $todayWeightKg kg",
                    color = palette.positive,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun RoutineCatalogCard(
    routine: Routine,
    isToday: Boolean,
    isExpanded: Boolean,
    onClick: () -> Unit,
    onStartVariant: (Boolean) -> Unit
) {
    val palette = LocalPainCavePalette.current
    AthleticCard(onClick = onClick) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    if (isToday) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(palette.accentSoft)
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text("SESIÓN DE HOY", color = StravaOrange, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                    Text(
                        text = routine.name,
                        color = palette.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = routine.subtitle,
                        color = palette.textSecondary,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.surfaceElevated)
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    val badge = if (routine.extendedMinutes != null) {
                        "${routine.totalMinutes}/${routine.extendedMinutes}m"
                    } else {
                        "${routine.totalMinutes}m"
                    }
                    Text(
                        text = badge,
                        color = palette.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                RoutineProfileBar(
                    steps = routine.steps,
                    height = 22.dp,
                    modifier = Modifier.weight(1f)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (routine.extendedSteps != null) "Elegir" else "Iniciar",
                        color = StravaOrange,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Icon(
                        Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = StravaOrange,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            if (isExpanded && !routine.extendedSteps.isNullOrEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onStartVariant(false) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = StravaOrange)
                    ) {
                        Text("Iniciar ${routine.totalMinutes}m", fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { onStartVariant(true) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                    ) {
                        Text("Iniciar ${routine.extendedMinutes}m", fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterChipPill(label: String, selected: Boolean, onClick: () -> Unit) {
    val palette = LocalPainCavePalette.current
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) StravaOrange else palette.surface)
            .border(1.dp, if (selected) StravaOrange else palette.border, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else palette.textSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun DurationToggleChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val palette = LocalPainCavePalette.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) palette.accentSoft else palette.surfaceElevated)
            .border(1.dp, if (selected) StravaOrange else palette.border, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) StravaOrange else palette.textSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}
