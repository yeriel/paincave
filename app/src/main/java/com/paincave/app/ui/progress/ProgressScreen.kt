package com.paincave.app.ui.progress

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paincave.app.domain.model.DailyLoadPoint
import com.paincave.app.domain.model.EfficiencyPoint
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
import kotlin.math.max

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
                    text = "Indoor + Exterior unificados · Métricas de carga y rendimiento",
                    color = palette.textSecondary,
                    fontSize = 12.sp
                )
            }
        }

        if (analytics != null) {
            // 1) Top Strava-Pro KPI Strip (NO XP / NO Ranks)
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    KpiMiniCard(
                        label = "FITNESS (CTL)",
                        value = "%.1f".format(analytics.fitness.currentCtl),
                        sub = analytics.fitness.formLabel,
                        accent = StravaOrange,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMiniCard(
                        label = "FORMA (TSB)",
                        value = "${if (analytics.fitness.currentTsb > 0) "+" else ""}%.1f".format(analytics.fitness.currentTsb),
                        sub = "Fatiga ${"%.1f".format(analytics.fitness.currentAtl)}",
                        accent = if (analytics.fitness.currentTsb >= -10) EmeraldGreen else CrimsonRed,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    KpiMiniCard(
                        label = "RACHA SEMANAL",
                        value = "${analytics.streakWeeks} sem",
                        sub = "${analytics.totalWorkouts} sesiones totales",
                        accent = AmberGold,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMiniCard(
                        label = "ADHERENCIA 28D",
                        value = "${analytics.adherencePct28d}%",
                        sub = "${formatMinutesHuman(analytics.totalMinutes)} acum.",
                        accent = SkyBlue,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 2) Fitness / Fatigue / Form Chart (42d)
            item {
                AthleticCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SectionLabel("Fitness (42d) · Fatiga (7d) · Forma")
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                LegendDot("CTL", StravaOrange)
                                LegendDot("ATL", AmberGold)
                                LegendDot("TSB", EmeraldGreen)
                            }
                        }
                        FitnessChartCanvas(series = analytics.fitness.series)
                    }
                }
            }

            // 3) Outdoor Route Comparison (San Cristóbal, etc.)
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

            // 4) Real Personal Records (PRs)
            item {
                AthleticCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = AmberGold, modifier = Modifier.size(16.dp))
                            SectionLabel("Récords Personales (PRs)")
                        }
                        val prs = analytics.personalRecords
                        PrRow("Sesión más larga", if (prs.longestSessionMin > 0) "${prs.longestSessionMin} min" else "--", prs.longestSessionTitle)
                        PrRow("Mayor carga TRIMP", if (prs.highestTrimp > 0) "${prs.highestTrimp.toInt()} pts" else "--", prs.highestTrimpTitle)
                        PrRow(
                            "Mejor deriva Z2 (≥45m)",
                            prs.lowestZ2DriftPct?.let { "${if (it > 0) "+" else ""}$it%" } ?: "--",
                            prs.lowestZ2DriftDate
                        )
                        PrRow(
                            "Mejor VAM exterior",
                            prs.bestOutdoorVam?.let { "${it.toInt()} m/h" } ?: "--",
                            prs.bestOutdoorVamRoute
                        )
                        PrRow(
                            "Salida más larga",
                            prs.longestOutdoorKm?.let { "$it km" } ?: "--",
                            prs.longestOutdoorRoute
                        )
                    }
                }
            }

            // 5) Training Log 28d Visual Matrix
            item {
                AthleticCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SectionLabel("Training Log · Últimas 4 semanas")
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                LegendDot("Indoor", StravaOrange)
                                LegendDot("Exterior", EmeraldGreen)
                            }
                        }
                        TrainingLogMatrix(days = analytics.trainingLog28d)
                    }
                }
            }

            // 6) Weekly Volume (8 weeks, Indoor vs Outdoor stacked)
            item {
                AthleticCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionLabel("Volumen Semanal (8 semanas · min)")
                        WeeklyVolumeChart(weeks = analytics.weeklyVolume)
                    }
                }
            }

            // 7) Zone Distribution (30d)
            item {
                val totalZoneSec = analytics.zoneSeconds30d.values.sum()
                AthleticCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionLabel("Distribución de Zonas · 30 días")
                        if (totalZoneSec < 60) {
                            Text("Conecta tu pulsómetro BLE en sesiones indoor para ver tu distribución real por zona.", color = palette.textMuted, fontSize = 12.sp)
                        } else {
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
                                        modifier = Modifier.width(68.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 8) Aerobic Efficiency (Z2 & Sweet Spot)
            if (analytics.z2Efficiency.isNotEmpty() || analytics.ssEfficiency.isNotEmpty()) {
                item {
                    AthleticCard {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            SectionLabel("Eficiencia Aeróbica y Resistencia")
                            if (analytics.z2Efficiency.isNotEmpty()) {
                                Text("Fondo Z2 (últimas sesiones)", color = EmeraldGreen, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                analytics.z2Efficiency.takeLast(4).reversed().forEach { EfficiencyRow(it) }
                            }
                            if (analytics.ssEfficiency.isNotEmpty()) {
                                Spacer(Modifier.height(4.dp))
                                Text("Sweet Spot / Umbral", color = StravaOrange, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                analytics.ssEfficiency.takeLast(4).reversed().forEach { EfficiencyRow(it) }
                            }
                        }
                    }
                }
            }

            // 9) Body Weight Sparkline (Rest-Day W/kg tracking)
            item {
                AthleticCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                SectionLabel("Peso Corporal (W/kg)")
                                val wTxt = analytics.latestWeight?.let { "${it.kg} kg" } ?: "Sin registros"
                                val deltaTxt = analytics.weightDelta30d?.let {
                                    " (${if (it > 0) "+" else ""}$it kg)"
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
                                Text("Peso", color = StravaOrange, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                        if (uiState.weights.size >= 2) {
                            WeightSparkline(entries = uiState.weights.takeLast(14))
                        } else {
                            Text(
                                "Registra tu peso los días de descanso para visualizar la tendencia aquí.",
                                color = palette.textMuted,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }

            // 10) Cycle Day Aligner
            item {
                AthleticCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionLabel("Alinear Día del Ciclo (Hoy = Día ${uiState.cycleStatus.todayCycleDay})")
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            uiState.cycleDays.forEach { day ->
                                val active = day.dayIndex == uiState.cycleStatus.todayCycleDay
                                Column(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (active) StravaOrange else palette.surfaceElevated)
                                        .clickable { onAlignCycleDay(day.dayIndex) }
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        "D${day.dayIndex}",
                                        color = if (active) Color.White else palette.textPrimary,
                                        fontWeight = FontWeight.Black,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 13.sp
                                    )
                                    Text(
                                        if (day.isRestDay) "Desc." else day.label.take(8),
                                        color = if (active) Color.White.copy(alpha = 0.85f) else palette.textMuted,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 11) Unified Recent Activity Feed
        item {
            SectionLabel("Historial Unificado (${uiState.workouts.size})", modifier = Modifier.padding(top = 4.dp))
        }

        if (uiState.workouts.isEmpty()) {
            item {
                AthleticCard {
                    Text(
                        "Aún no hay entrenamientos registrados. Inicia una sesión indoor, registra una salida GPX o importa tu backup desde Perfil.",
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
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(label, color = palette.textMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun FitnessChartCanvas(series: List<DailyLoadPoint>) {
    val palette = LocalPainCavePalette.current
    if (series.size < 2) {
        Text("Completa entrenamientos para graficar tu curva CTL / ATL / TSB.", color = palette.textMuted, fontSize = 12.sp)
        return
    }
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(145.dp)
    ) {
        val maxVal = max(
            10.0,
            series.maxOf { max(max(it.ctl, it.atl), it.tsb) }
        )
        val minVal = series.minOf { minOf(minOf(it.ctl, it.atl), minOf(it.tsb, 0.0)) }
        val range = (maxVal - minVal).coerceAtLeast(10.0)

        fun yFor(v: Double): Float = size.height - (((v - minVal) / range).toFloat() * (size.height - 16f)) - 8f
        val stepX = size.width / (series.size - 1).coerceAtLeast(1)

        // Zero baseline
        val zeroY = yFor(0.0)
        drawLine(
            color = palette.border,
            start = Offset(0f, zeroY),
            end = Offset(size.width, zeroY),
            strokeWidth = 1.dp.toPx()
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

        drawLineSeries({ it.tsb }, EmeraldGreen.copy(alpha = 0.7f), 1.8f)
        drawLineSeries({ it.atl }, AmberGold, 2f)
        drawLineSeries({ it.ctl }, StravaOrange, 2.8f)
    }
}

@Composable
private fun OutdoorRoutesCard(
    routes: List<RouteComparison>,
    selected: RouteComparison,
    onSelectRoute: (String) -> Unit
) {
    val palette = LocalPainCavePalette.current
    AthleticCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.Terrain, contentDescription = null, tint = EmeraldGreen, modifier = Modifier.size(16.dp))
                SectionLabel("Comparativa de Rutas Exteriores")
            }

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
                RoutePrBox("MEJOR VAM", selected.bestVam?.let { "${it.toInt()} m/h" } ?: "--", Modifier.weight(1f))
                RoutePrBox("MEJOR TIEMPO", selected.bestDurationMin?.let { "${it}m" } ?: "--", Modifier.weight(1f))
                RoutePrBox("VEL. MÁX MEDIA", selected.bestAvgSpeedKmh?.let { "$it km/h" } ?: "--", Modifier.weight(1f))
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                selected.history.take(4).forEach { w ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.surfaceElevated)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(w.date, color = palette.textSecondary, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                        Text(
                            buildString {
                                append("${w.durationMinutes}m")
                                w.distanceKm?.let { append(" · ${it}km") }
                                w.elevationGainM?.takeIf { it > 0 }?.let { append(" · +${it.toInt()}m") }
                                w.vam?.let { append(" · ${it.toInt()} VAM") }
                            },
                            color = palette.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RoutePrBox(label: String, value: String, modifier: Modifier = Modifier) {
    val palette = LocalPainCavePalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(palette.surfaceElevated)
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, color = palette.textMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        Text(value, color = EmeraldGreen, fontSize = 14.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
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
            .height(120.dp),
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
                    Text("${w.totalMinutes}", color = palette.textMuted, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(palette.surfaceElevated)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(point.date, color = palette.textSecondary, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
        Text(
            buildString {
                append("${point.avgBpm} BPM")
                point.driftPct?.let { append(" · Deriva ${if (it > 0) "+" else ""}$it%") }
                point.resistanceLevel?.let { append(" · $it") }
            },
            color = palette.textPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
    }
}

@Composable
private fun WeightSparkline(entries: List<WeightEntry>) {
    val palette = LocalPainCavePalette.current
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(90.dp)
    ) {
        val minW = entries.minOf { it.kg } - 0.5
        val maxW = entries.maxOf { it.kg } + 0.5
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
                        if (workout.trimpLoad > 0) append(" · TRIMP ${workout.trimpLoad.toInt()}")
                        workout.avgBpm?.let { append(" · $it BPM") }
                        if (workout.source == WorkoutSource.OUTDOOR) {
                            workout.distanceKm?.takeIf { it > 0 }?.let { append(" · ${it} km") }
                            workout.elevationGainM?.takeIf { it > 0 }?.let { append(" · +${it.toInt()}m") }
                            workout.vam?.let { append(" · ${it.toInt()} VAM") }
                        } else {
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
