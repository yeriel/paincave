package com.paincave.app.ui.progress

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paincave.app.domain.model.DailyLoadPoint
import com.paincave.app.domain.model.EfficiencyPoint
import com.paincave.app.domain.model.FitnessSummary
import com.paincave.app.domain.model.RouteComparison
import com.paincave.app.domain.model.TrainingLogDay
import com.paincave.app.domain.model.WeeklyVolumePoint
import com.paincave.app.domain.model.WeightEntry
import com.paincave.app.domain.model.WorkoutRecord
import com.paincave.app.domain.model.WorkoutSource
import com.paincave.app.domain.model.ZoneType
import com.paincave.app.ui.MainUiState
import com.paincave.app.ui.components.AthleticCard
import com.paincave.app.ui.components.SectionLabel
import com.paincave.app.ui.components.SourcePill
import com.paincave.app.ui.components.formatMinutesHuman
import com.paincave.app.ui.theme.AmberGold
import com.paincave.app.ui.theme.CrimsonRed
import com.paincave.app.ui.theme.EmeraldGreen
import com.paincave.app.ui.theme.LocalPainCavePalette
import com.paincave.app.ui.theme.SkyBlue
import com.paincave.app.ui.theme.StravaOrange
import com.paincave.app.ui.theme.composeColor
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun ProgressScreen(
    uiState: MainUiState,
    onAlignCycleDay: (Int) -> Unit,
    onSaveWeight: (Double) -> Unit,
    onDeleteWorkout: (Long) -> Unit
) {
    val palette = LocalPainCavePalette.current
    val analytics = uiState.analytics
    var showWeightDialog by remember { mutableStateOf(false) }
    var workoutToDelete by remember { mutableStateOf<WorkoutRecord?>(null) }
    var selectedRouteTag by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(
                    text = "Progreso",
                    color = palette.textPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.4).sp
                )
                Text(
                    text = "Toca el ícono ? en cualquier tarjeta para saber cómo leer cada métrica",
                    color = palette.textSecondary,
                    fontSize = 12.sp
                )
            }
        }

        if (analytics != null) {
            // 1) HERO STATUS CARD ("Tu Estado Hoy" en lenguaje humano)
            item {
                TodayStatusHeroCard(fitness = analytics.fitness)
            }

            // 2) Consistency Row (Racha + Adherencia claros)
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    KpiMiniCard(
                        label = "CONSTANCIA",
                        value = "${analytics.streakWeeks} sem",
                        sub = "${analytics.totalWorkouts} sesiones (${formatMinutesHuman(analytics.totalMinutes)})",
                        accent = AmberGold,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMiniCard(
                        label = "CUMPLIMIENTO 28D",
                        value = "${analytics.adherencePct28d}%",
                        sub = when {
                            analytics.adherencePct28d >= 80 -> "Ritmo excelente"
                            analytics.adherencePct28d >= 55 -> "Buena continuidad"
                            else -> "Retomando ritmo"
                        },
                        accent = SkyBlue,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 3) Fitness / Fatigue / Form Chart with clear axes & legend
            item {
                var showHelp by remember { mutableStateOf(false) }
                AthleticCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        CardHeaderWithHelp(
                            title = "Evolución de Nivel y Fatiga",
                            subtitle = "Últimas 6 semanas",
                            showHelp = showHelp,
                            onToggleHelp = { showHelp = !showHelp }
                        )
                        HelpBox(
                            visible = showHelp,
                            lines = listOf(
                                "• Línea Naranja (Nivel Físico): tu forma acumulada de los últimos 42 días. Si sube gradualmente, estás mejorando.",
                                "• Línea Amarilla (Fatiga 7d): el cansancio de la última semana. Sube tras bloques duros y baja en descansos.",
                                "• Línea Verde (Frescura): Nivel menos Fatiga. Entre -10 y +5 es la zona ideal para entrenar; arriba de +5 estás listo para buscar un PR."
                            )
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            LegendDot("Nivel físico", StravaOrange)
                            LegendDot("Fatiga 7d", AmberGold)
                            LegendDot("Frescura", EmeraldGreen)
                        }
                        FitnessChartWithAxes(series = analytics.fitness.series)
                    }
                }
            }

            // 4) Outdoor Route Comparison (San Cristóbal, etc.)
            if (analytics.routeComparisons.isNotEmpty()) {
                item {
                    val activeRoute = analytics.routeComparisons.firstOrNull { it.routeTag == selectedRouteTag }
                        ?: analytics.routeComparisons.first()
                    OutdoorRoutesCard(
                        routes = analytics.routeComparisons,
                        selected = activeRoute,
                        onSelectRoute = { selectedRouteTag = it }
                    )
                }
            }

            // 5) Aerobic Efficiency (Z2 & Sweet Spot) with instant verdict badges
            if (analytics.z2Efficiency.isNotEmpty() || analytics.ssEfficiency.isNotEmpty()) {
                item {
                    var showHelp by remember { mutableStateOf(false) }
                    AthleticCard {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            CardHeaderWithHelp(
                                title = "Eficiencia Cardíaca",
                                subtitle = "¿Mantienes el pulso estable durante la sesión?",
                                showHelp = showHelp,
                                onToggleHelp = { showHelp = !showHelp }
                            )
                            HelpBox(
                                visible = showHelp,
                                lines = listOf(
                                    "• Deriva Cardíaca: cuánto subió tu pulso en la segunda mitad de la sesión frente a la primera.",
                                    "• Menos de 5% (Verde): excelente base aeróbica, aguantas el esfuerzo estable.",
                                    "• Entre 5% y 8% (Ámbar): esfuerzo exigente o algo de calor/deshidratación.",
                                    "• Más de 8% (Rojo): falta de base, fatiga acumulada o poca agua. Si baja con las semanas usando igual o mayor resistencia, estás mejorando."
                                )
                            )
                            if (analytics.z2Efficiency.isNotEmpty()) {
                                Text("Fondo Aeróbico Z2", color = EmeraldGreen, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                analytics.z2Efficiency.takeLast(4).reversed().forEach { EfficiencyRow(it) }
                            }
                            if (analytics.ssEfficiency.isNotEmpty()) {
                                Spacer(Modifier.height(2.dp))
                                Text("Sweet Spot / Umbral", color = StravaOrange, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                analytics.ssEfficiency.takeLast(4).reversed().forEach { EfficiencyRow(it) }
                            }
                        }
                    }
                }
            }

            // 6) Zone Distribution (30d) + 80/20 Aerobic vs Intensity ratio
            item {
                var showHelp by remember { mutableStateOf(false) }
                val totalZoneSec = analytics.zoneSeconds30d.values.sum()
                AthleticCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        CardHeaderWithHelp(
                            title = "Tiempo por Zona",
                            subtitle = "Últimos 30 días con pulsómetro BLE",
                            showHelp = showHelp,
                            onToggleHelp = { showHelp = !showHelp }
                        )
                        HelpBox(
                            visible = showHelp,
                            lines = listOf(
                                "• Muestra en qué zonas trabajó tu corazón (con pulsómetro BLE) durante el último mes.",
                                "• Regla de oro en ciclismo: busca aprox. 70–80% en Base (Z1–Z2) y 20–30% en Calidad (Z3–Z5/SS) para progresar sin quemarte."
                            )
                        )
                        if (totalZoneSec < 60) {
                            Text(
                                "Conecta tu pulsómetro BLE en tus sesiones indoor para ver cuánto tiempo pasas en base aeróbica vs calidad.",
                                color = palette.textMuted,
                                fontSize = 12.sp
                            )
                        } else {
                            val baseSec = (analytics.zoneSeconds30d[ZoneType.Z1] ?: 0) + (analytics.zoneSeconds30d[ZoneType.Z2] ?: 0)
                            val basePct = ((baseSec.toDouble() / totalZoneSec.toDouble()) * 100.0).roundToInt()
                            val qualityPct = 100 - basePct
                            val balanceText = when {
                                basePct in 65..85 -> "Balance ideal (base sólida + estímulo de calidad)"
                                basePct > 85 -> "Mes muy aeróbico (puedes meter más Sweet Spot / Umbral)"
                                else -> "Mucha intensidad (protege tus fondos Z2 para no sobrecargarte)"
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(palette.surfaceElevated)
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Base (Z1–Z2): $basePct%", color = EmeraldGreen, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    Text("Calidad (Z3–Z5): $qualityPct%", color = StravaOrange, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                                Text(balanceText, color = palette.textSecondary, fontSize = 11.sp)
                            }

                            ZoneType.entries.forEach { z ->
                                val sec = analytics.zoneSeconds30d[z] ?: 0
                                val pct = ((sec.toDouble() / totalZoneSec.toDouble()) * 100.0).toInt()
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(z.shortLabel, color = z.composeColor(), fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, modifier = Modifier.width(28.dp))
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(10.dp)
                                            .clip(CircleShape)
                                            .background(palette.surfaceElevated)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth((sec.toFloat() / totalZoneSec.toFloat()).coerceIn(0f, 1f))
                                                .height(10.dp)
                                                .clip(CircleShape)
                                                .background(z.composeColor())
                                        )
                                    }
                                    Text(
                                        "${sec / 60}m ($pct%)",
                                        color = palette.textSecondary,
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                        textAlign = TextAlign.End,
                                        maxLines = 1,
                                        modifier = Modifier.width(78.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 7) Weekly Volume (8 weeks) with 4-week average context
            item {
                val recent4Avg = analytics.weeklyVolume.takeLast(4).map { it.totalMinutes }.average().roundToInt()
                AthleticCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                SectionLabel("Volumen Semanal (8 semanas)")
                                Text(
                                    "Promedio último mes: ${formatMinutesHuman(recent4Avg)} / sem",
                                    color = palette.textSecondary,
                                    fontSize = 12.sp
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                LegendDot("Gym", StravaOrange)
                                LegendDot("Calle", EmeraldGreen)
                            }
                        }
                        WeeklyVolumeChart(weeks = analytics.weeklyVolume)
                    }
                }
            }

            // 8) Training Log 28d Visual Matrix
            item {
                AthleticCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionLabel("Mapa de Entrenamientos · 4 semanas")
                        Text(
                            "Círculo más grande = sesión más larga · Naranja = Gym/Rodillo · Verde = Calle",
                            color = palette.textMuted,
                            fontSize = 11.sp
                        )
                        TrainingLogMatrix(days = analytics.trainingLog28d)
                    }
                }
            }

            // 9) Personal Records (PRs)
            item {
                var showHelp by remember { mutableStateOf(false) }
                AthleticCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = AmberGold, modifier = Modifier.size(16.dp))
                                SectionLabel("Tus Mejores Marcas (PRs)")
                            }
                            HelpIconButton(showHelp) { showHelp = !showHelp }
                        }
                        HelpBox(
                            visible = showHelp,
                            lines = listOf(
                                "• Carga (TRIMP): puntaje que combina duración e intensidad del corazón (una sesión de 60m de Sweet Spot suele rondar 110–140 pts).",
                                "• VAM: velocidad vertical de subida en metros por hora (ej. 600 m/h significa subir 300m en 30 min)."
                            )
                        )
                        val prs = analytics.personalRecords
                        PrRow("Sesión más larga", if (prs.longestSessionMin > 0) formatMinutesHuman(prs.longestSessionMin) else "--", prs.longestSessionTitle)
                        PrRow("Sesión más exigente (TRIMP)", if (prs.highestTrimp > 0) "${prs.highestTrimp.toInt()} pts" else "--", prs.highestTrimpTitle)
                        PrRow(
                            "Mejor eficiencia en Z2 (≥45m)",
                            prs.lowestZ2DriftPct?.let { "${if (it > 0) "+" else ""}$it% deriva" } ?: "--",
                            prs.lowestZ2DriftDate
                        )
                        PrRow(
                            "Mejor escalada exterior (VAM)",
                            prs.bestOutdoorVam?.let { "${it.toInt()} m/h" } ?: "--",
                            prs.bestOutdoorVamRoute
                        )
                        PrRow(
                            "Salida exterior más larga",
                            prs.longestOutdoorKm?.let { "$it km" } ?: "--",
                            prs.longestOutdoorRoute
                        )
                    }
                }
            }

            // 10) Body Weight Sparkline (Rest-Day W/kg tracking)
            item {
                AthleticCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                SectionLabel("Peso Corporal (Relación W/kg)")
                                val wTxt = analytics.latestWeight?.let { "${it.kg} kg" } ?: "Sin registros"
                                val deltaTxt = analytics.weightDelta30d?.let {
                                    " (${if (it > 0) "+" else ""}$it kg en 30d)"
                                }.orEmpty()
                                Text(
                                    "$wTxt$deltaTxt",
                                    color = palette.textPrimary,
                                    fontWeight = FontWeight.Black,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 18.sp
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(palette.accentSoft)
                                    .clickable { showWeightDialog = true }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, tint = StravaOrange, modifier = Modifier.size(16.dp))
                                Text("Registrar", color = StravaOrange, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                        if (uiState.weights.size >= 2) {
                            WeightSparklineWithBounds(entries = uiState.weights.takeLast(14))
                        } else {
                            Text(
                                "Registra tu peso los días de descanso (Día 4 y Día 8) para ver tu tendencia aquí.",
                                color = palette.textMuted,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }

            // 11) Cycle Day Aligner
            item {
                AthleticCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionLabel("Alinear Ciclo (Hoy = Día ${uiState.cycleStatus.todayCycleDay})")
                        Text(
                            "Si un día cambiaste el orden o saltaste una sesión, toca qué día del ciclo corresponde a HOY.",
                            color = palette.textMuted,
                            fontSize = 11.sp
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            uiState.cycleDays.forEach { day ->
                                val active = day.dayIndex == uiState.cycleStatus.todayCycleDay
                                    val shortCycleLabel = when {
                                        day.isRestDay -> "Descanso"
                                        day.label.contains("Sweet", ignoreCase = true) -> "Sweet Spot"
                                        day.label.contains("Fondo", ignoreCase = true) -> "Fondo Z2"
                                        day.label.contains("Fuerza", ignoreCase = true) || day.label.contains("SFR", ignoreCase = true) -> "Fuerza"
                                        day.label.contains("Umbral", ignoreCase = true) || day.label.contains("VO2", ignoreCase = true) -> "Umbral"
                                        day.label.contains("Cadencia", ignoreCase = true) -> "Cadencia"
                                        else -> day.label.take(10)
                                    }
                                    Column(
                                        modifier = Modifier
                                            .widthIn(min = 68.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (active) StravaOrange else palette.surfaceElevated)
                                            .clickable { onAlignCycleDay(day.dayIndex) }
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            "D${day.dayIndex}",
                                            color = if (active) Color.White else palette.textPrimary,
                                            fontWeight = FontWeight.Black,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 13.sp,
                                            maxLines = 1
                                        )
                                        Text(
                                            shortCycleLabel,
                                            color = if (active) Color.White.copy(alpha = 0.9f) else palette.textMuted,
                                            fontSize = 10.sp,
                                            maxLines = 1
                                        )
                                    }
                            }
                        }
                    }
                }
            }
        }

        // 12) Unified Recent Activity Feed
        item {
            SectionLabel("Historial Unificado (${uiState.workouts.size})", modifier = Modifier.padding(top = 4.dp))
        }

        if (uiState.workouts.isEmpty()) {
            item {
                AthleticCard {
                    Text(
                        "Aún no hay entrenamientos registrados. Inicia una sesión indoor, sube una salida GPX o importa tu backup web desde Perfil.",
                        color = palette.textSecondary,
                        fontSize = 13.sp
                    )
                }
            }
        } else {
            items(uiState.workouts.take(25), key = { it.id }) { w ->
                WorkoutHistoryCard(workout = w, onDelete = { workoutToDelete = w })
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showWeightDialog) {
        var input by remember { mutableStateOf(uiState.weights.lastOrNull()?.kg?.toString().orEmpty()) }
        AlertDialog(
            onDismissRequest = { showWeightDialog = false },
            title = { Text("Registrar Peso Corporal") },
            text = {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text("Peso (kg)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    input.replace(',', '.').toDoubleOrNull()?.let(onSaveWeight)
                    showWeightDialog = false
                }) { Text("Guardar", color = StravaOrange, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showWeightDialog = false }) { Text("Cancelar") }
            }
        )
    }

    workoutToDelete?.let { w ->
        AlertDialog(
            onDismissRequest = { workoutToDelete = null },
            title = { Text("Eliminar entrenamiento") },
            text = { Text("¿Eliminar \"${w.title}\" del ${w.date}?") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteWorkout(w.id)
                    workoutToDelete = null
                }) { Text("Eliminar", color = palette.danger, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { workoutToDelete = null }) { Text("Cancelar") }
            }
        )
    }
}

@Composable
private fun TodayStatusHeroCard(fitness: FitnessSummary) {
    val palette = LocalPainCavePalette.current
    val statusColor = when {
        fitness.currentCtl < 3.0 -> SkyBlue
        fitness.currentTsb > 5.0 -> EmeraldGreen
        fitness.currentTsb >= -10.0 -> EmeraldGreen
        fitness.currentTsb >= -25.0 -> AmberGold
        else -> CrimsonRed
    }

    AthleticCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionLabel("Tu Estado Hoy")
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(statusColor.copy(alpha = 0.16f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = fitness.formLabel,
                        color = statusColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            Text(
                text = fitness.formAdvice,
                color = palette.textPrimary,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Medium
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                val deltaText = when {
                    fitness.ctlDelta14d > 0.2 -> "▲ +${fitness.ctlDelta14d}"
                    fitness.ctlDelta14d < -0.2 -> "▼ ${fitness.ctlDelta14d}"
                    else -> "Estable"
                }
                StatusPillarBox(
                    title = "NIVEL",
                    value = "%.0f".format(fitness.currentCtl),
                    sub = deltaText,
                    accent = StravaOrange,
                    modifier = Modifier.weight(1f)
                )
                StatusPillarBox(
                    title = "FATIGA 7D",
                    value = "%.0f".format(fitness.currentAtl),
                    sub = "Últ. 7 días",
                    accent = AmberGold,
                    modifier = Modifier.weight(1f)
                )
                StatusPillarBox(
                    title = "FRESCURA",
                    value = "${if (fitness.currentTsb > 0) "+" else ""}%.0f".format(fitness.currentTsb),
                    sub = if (fitness.currentTsb >= 0) "Fresco" else "En carga",
                    accent = statusColor,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun StatusPillarBox(
    title: String,
    value: String,
    sub: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val palette = LocalPainCavePalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(palette.surfaceElevated)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(title, color = palette.textMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
        Text(value, color = accent, fontSize = 22.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
        Text(sub, color = palette.textSecondary, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun CardHeaderWithHelp(
    title: String,
    subtitle: String? = null,
    showHelp: Boolean,
    onToggleHelp: () -> Unit
) {
    val palette = LocalPainCavePalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                color = palette.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = palette.textMuted,
                    fontSize = 12.sp
                )
            }
        }
        HelpIconButton(active = showHelp, onClick = onToggleHelp)
    }
}

@Composable
private fun HelpIconButton(active: Boolean, onClick: () -> Unit) {
    val palette = LocalPainCavePalette.current
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(if (active) palette.accentSoft else palette.surfaceElevated)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            Icons.AutoMirrored.Rounded.HelpOutline,
            contentDescription = "Cómo leer esto",
            tint = if (active) StravaOrange else palette.textSecondary,
            modifier = Modifier.size(17.dp)
        )
    }
}

@Composable
private fun HelpBox(visible: Boolean, lines: List<String>) {
    val palette = LocalPainCavePalette.current
    AnimatedVisibility(visible = visible) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(palette.surfaceElevated)
                .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            lines.forEach { line ->
                Text(line, color = palette.textSecondary, fontSize = 12.sp, lineHeight = 17.sp)
            }
        }
    }
}

@Composable
private fun KpiMiniCard(
    label: String,
    value: String,
    sub: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val palette = LocalPainCavePalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(palette.surface)
            .border(1.dp, palette.border, RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(label, color = palette.textMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp)
        Text(value, color = accent, fontSize = 24.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
        Text(sub, color = palette.textSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    val palette = LocalPainCavePalette.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(label, color = palette.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun FitnessChartWithAxes(series: List<DailyLoadPoint>) {
    val palette = LocalPainCavePalette.current
    if (series.size < 2) {
        Text("Completa entrenamientos para graficar tu evolución.", color = palette.textMuted, fontSize = 12.sp)
        return
    }

    val maxVal = max(15.0, series.maxOf { max(max(it.ctl, it.atl), it.tsb) })
    val minVal = series.minOf { minOf(minOf(it.ctl, it.atl), minOf(it.tsb, -10.0)) }
    val range = (maxVal - minVal).coerceAtLeast(15.0)

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            // Left numeric scale
            Column(
                modifier = Modifier
                    .width(28.dp)
                    .height(145.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                Text("${maxVal.roundToInt()}", color = palette.textMuted, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
                Text("0", color = palette.textMuted, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
                Text("${minVal.roundToInt()}", color = palette.textMuted, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
            }
            Spacer(Modifier.width(6.dp))
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(145.dp)
            ) {
                fun yFor(v: Double): Float = size.height - (((v - minVal) / range).toFloat() * (size.height - 14f)) - 7f
                val stepX = size.width / (series.size - 1).coerceAtLeast(1)

                // Zero reference line
                val zeroY = yFor(0.0)
                drawLine(
                    color = palette.border,
                    start = Offset(0f, zeroY),
                    end = Offset(size.width, zeroY),
                    strokeWidth = 1.dp.toPx()
                )

                // Soft gradient fill under CTL (Fitness)
                val fillPath = Path().apply {
                    series.forEachIndexed { i, p ->
                        val x = i * stepX
                        val y = yFor(p.ctl)
                        if (i == 0) moveTo(x, y) else lineTo(x, y)
                    }
                    lineTo(size.width, zeroY)
                    lineTo(0f, zeroY)
                    close()
                }
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(StravaOrange.copy(alpha = 0.22f), Color.Transparent)
                    )
                )

                fun drawLineSeries(extractor: (DailyLoadPoint) -> Double, color: Color, widthDp: Float) {
                    val path = Path()
                    series.forEachIndexed { i, p ->
                        val x = i * stepX
                        val y = yFor(extractor(p))
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(path, color = color, style = Stroke(width = widthDp.dp.toPx(), cap = StrokeCap.Round))
                }

                drawLineSeries({ it.tsb }, EmeraldGreen.copy(alpha = 0.85f), 1.8f)
                drawLineSeries({ it.atl }, AmberGold, 2.0f)
                drawLineSeries({ it.ctl }, StravaOrange, 2.8f)
            }
        }

        // Bottom time axis
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 34.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Hace 6 sem", color = palette.textMuted, fontSize = 10.sp)
            Text("Hace 3 sem", color = palette.textMuted, fontSize = 10.sp)
            Text("Hoy", color = StravaOrange, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun OutdoorRoutesCard(
    routes: List<RouteComparison>,
    selected: RouteComparison,
    onSelectRoute: (String) -> Unit
) {
    val palette = LocalPainCavePalette.current
    var showHelp by remember { mutableStateOf(false) }

    AthleticCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Terrain, contentDescription = null, tint = EmeraldGreen, modifier = Modifier.size(16.dp))
                    SectionLabel("Progreso en Rutas Exteriores")
                }
                HelpIconButton(showHelp) { showHelp = !showHelp }
            }

            HelpBox(
                visible = showHelp,
                lines = listOf(
                    "• Agrupa tus salidas con la misma etiqueta (ej. San Cristóbal) para comparar tu mejora real.",
                    "• VAM = metros de subida por hora. Si subes el mismo cerro con mayor VAM o menor tiempo, estás escalando más fuerte."
                )
            )

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                routes.forEach { rc ->
                    val active = rc.routeTag == selected.routeTag
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (active) EmeraldGreen else palette.surfaceElevated)
                            .clickable { onSelectRoute(rc.routeTag) }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            "${rc.routeTag} (${rc.attempts})",
                            color = if (active) Color.White else palette.textSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                RoutePrBox("MEJOR VAM", selected.bestVam?.let { "${it.toInt()}" } ?: "--", "m/h", Modifier.weight(1f))
                RoutePrBox("MEJOR TIEMPO", selected.bestDurationMin?.let { "${it}m" } ?: "--", "duración", Modifier.weight(1f))
                RoutePrBox("VELOCIDAD", selected.bestAvgSpeedKmh?.let { "$it" } ?: "--", "km/h", Modifier.weight(1f))
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                selected.history.take(5).forEach { w ->
                    val isBestTime = selected.bestDurationMin != null &&
                        w.durationMinutes == selected.bestDurationMin &&
                        selected.attempts > 1
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.surfaceElevated)
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(w.date, color = palette.textSecondary, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                                if (isBestTime) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(AmberGold.copy(alpha = 0.20f))
                                            .padding(horizontal = 5.dp, vertical = 1.dp)
                                    ) {
                                        Text("PR", color = AmberGold, fontSize = 9.sp, fontWeight = FontWeight.Black)
                                    }
                                }
                            }
                            Text(
                                "${w.durationMinutes} min",
                                color = palette.textPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Black,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        Text(
                            buildString {
                                w.distanceKm?.let { append("${it} km") }
                                w.elevationGainM?.takeIf { it > 0 }?.let {
                                    if (isNotEmpty()) append(" · ")
                                    append("+${it.toInt()} m")
                                }
                                w.vam?.let {
                                    if (isNotEmpty()) append(" · ")
                                    append("VAM ${it.toInt()} m/h")
                                }
                                w.avgBpm?.let {
                                    if (isNotEmpty()) append(" · ")
                                    append("$it BPM")
                                }
                            }.ifEmpty { "Sin métricas adicionales" },
                            color = palette.textSecondary,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RoutePrBox(label: String, value: String, unit: String, modifier: Modifier = Modifier) {
    val palette = LocalPainCavePalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(palette.surfaceElevated)
            .padding(horizontal = 6.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(label, color = palette.textMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(value, color = EmeraldGreen, fontSize = 18.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace, maxLines = 1)
        Text(unit, color = palette.textSecondary, fontSize = 10.sp, maxLines = 1)
    }
}

@Composable
private fun PrRow(label: String, value: String, subtitle: String?) {
    val palette = LocalPainCavePalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, color = palette.textMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Text(value, color = StravaOrange, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace, fontSize = 14.sp)
    }
}

@Composable
private fun TrainingLogMatrix(days: List<TrainingLogDay>) {
    val palette = LocalPainCavePalette.current
    val weeks = days.chunked(7)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            listOf("L", "M", "X", "J", "V", "S", "D").forEach { l ->
                Text(l, color = palette.textMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }
        weeks.forEach { week ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                week.forEach { day ->
                    val dotSize = when {
                        day.totalMinutes <= 0 -> 8.dp
                        day.totalMinutes < 45 -> 16.dp
                        day.totalMinutes < 70 -> 22.dp
                        else -> 28.dp
                    }
                    val dotColor = when {
                        day.totalMinutes <= 0 -> palette.surfaceElevated
                        day.hasOutdoor && !day.hasIndoor -> EmeraldGreen
                        day.hasOutdoor && day.hasIndoor -> AmberGold
                        else -> StravaOrange
                    }
                    Box(modifier = Modifier.size(30.dp), contentAlignment = Alignment.Center) {
                        Box(
                            modifier = Modifier
                                .size(dotSize)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WeeklyVolumeChart(weeks: List<WeeklyVolumePoint>) {
    val palette = LocalPainCavePalette.current
    val maxMin = weeks.maxOfOrNull { it.totalMinutes }?.coerceAtLeast(60) ?: 60
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(124.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        weeks.forEach { w ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom,
                modifier = Modifier.weight(1f)
            ) {
                if (w.totalMinutes > 0) {
                    Text(
                        text = if (w.totalMinutes >= 60) "${"%.1f".format(w.totalMinutes / 60.0)}h" else "${w.totalMinutes}m",
                        color = palette.textSecondary,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
                Spacer(Modifier.height(3.dp))
                val totalFraction = (w.totalMinutes.toFloat() / maxMin.toFloat()).coerceIn(0f, 1f)
                val barHeight = (74.dp * totalFraction).coerceAtLeast(if (w.totalMinutes > 0) 6.dp else 2.dp)
                val outdoorRatio = if (w.totalMinutes > 0) w.outdoorMinutes.toFloat() / w.totalMinutes.toFloat() else 0f
                Column(
                    modifier = Modifier
                        .width(18.dp)
                        .height(barHeight)
                        .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                        .background(if (w.totalMinutes > 0) StravaOrange else palette.surfaceElevated)
                ) {
                    if (outdoorRatio > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(barHeight * outdoorRatio)
                                .background(EmeraldGreen)
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(w.label, color = palette.textMuted, fontSize = 9.sp)
            }
        }
    }
}

@Composable
private fun EfficiencyRow(point: EfficiencyPoint) {
    val palette = LocalPainCavePalette.current
    val drift = point.driftPct
    val (verdictLabel, verdictColor) = when {
        drift == null -> null to palette.textMuted
        abs(drift) < 5.0 -> "Sólida" to EmeraldGreen
        abs(drift) <= 8.0 -> "Aceptable" to AmberGold
        else -> "Fatiga" to CrimsonRed
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(palette.surfaceElevated)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(point.date, color = palette.textSecondary, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                if (verdictLabel != null) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(verdictColor.copy(alpha = 0.16f))
                            .padding(horizontal = 6.dp, vertical = 1.dp)
                    ) {
                        Text(verdictLabel, color = verdictColor, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Text(
                buildString {
                    append("${point.avgBpm} BPM")
                    drift?.let { append(" · Deriva ${if (it > 0) "+" else ""}$it%") }
                    point.resistanceLevel?.let { append(" · $it") }
                },
                color = palette.textPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }
        point.compliancePct?.let { pct ->
            Text("$pct% zona", color = palette.textSecondary, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
        }
    }
}

@Composable
private fun WeightSparklineWithBounds(entries: List<WeightEntry>) {
    val palette = LocalPainCavePalette.current
    val minKg = entries.minOf { it.kg }
    val maxKg = entries.maxOf { it.kg }

    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(
            modifier = Modifier
                .width(36.dp)
                .height(90.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.End
        ) {
            Text("%.1f".format(maxKg), color = palette.textMuted, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
            Text("%.1f".format(minKg), color = palette.textMuted, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
        }
        Spacer(Modifier.width(6.dp))
        Canvas(
            modifier = Modifier
                .weight(1f)
                .height(90.dp)
        ) {
            val minW = minKg - 0.5
            val maxW = maxKg + 0.5
            val range = (maxW - minW).coerceAtLeast(1.0)
            val stepX = size.width / (entries.size - 1).coerceAtLeast(1)

            val path = Path()
            entries.forEachIndexed { i, e ->
                val x = i * stepX
                val y = size.height - (((e.kg - minW) / range).toFloat() * (size.height - 16f)) - 8f
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                drawCircle(color = StravaOrange, radius = 3.5.dp.toPx(), center = Offset(x, y))
            }
            drawPath(path, color = StravaOrange, style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round))
        }
    }
}

@Composable
private fun WorkoutHistoryCard(workout: WorkoutRecord, onDelete: () -> Unit) {
    val palette = LocalPainCavePalette.current
    AthleticCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SourcePill(workout.source)
                    Text(workout.date, color = palette.textMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                    workout.feeling?.let { f ->
                        Text("· ${f.label}", color = palette.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Text(workout.title, color = palette.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(
                    buildString {
                        append("${workout.durationMinutes} min")
                        if (workout.trimpLoad > 0) append(" · Carga ${workout.trimpLoad.toInt()}")
                        workout.avgBpm?.let { append(" · $it BPM") }
                        if (workout.source == WorkoutSource.OUTDOOR) {
                            workout.distanceKm?.takeIf { it > 0 }?.let { append(" · ${it} km") }
                            workout.elevationGainM?.takeIf { it > 0 }?.let { append(" · +${it.toInt()}m") }
                            workout.vam?.let { append(" · ${it.toInt()} m/h") }
                        } else {
                            workout.targetCompliancePct?.let { append(" · $it% en zona") }
                            workout.cardiacDriftPct?.let { append(" · Deriva ${if (it > 0) "+" else ""}$it%") }
                            workout.resistanceLevel?.let { append(" · $it") }
                        }
                    },
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Rounded.Delete, contentDescription = "Eliminar", tint = palette.textMuted, modifier = Modifier.size(18.dp))
            }
        }
    }
}
