package com.paincave.app.ui.cockpit

import android.app.Activity
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paincave.app.domain.model.Feeling
import com.paincave.app.domain.model.HeartRateZoneConfig
import com.paincave.app.domain.model.HrZoneStatus
import com.paincave.app.service.ActiveSessionState
import com.paincave.app.service.BleUiState
import com.paincave.app.service.CompletedSessionDraft
import com.paincave.app.service.SessionPhaseState
import com.paincave.app.ui.components.RoutineProfileBar
import com.paincave.app.ui.components.formatDurationSec
import com.paincave.app.ui.theme.LocalPainCavePalette
import com.paincave.app.ui.theme.StravaOrange
import com.paincave.app.ui.theme.composeColor

@Composable
fun CockpitScreen(
    sessionState: ActiveSessionState,
    bleState: BleUiState,
    zoneConfig: HeartRateZoneConfig,
    onTogglePause: () -> Unit,
    onSeekDelta: (Int) -> Unit,
    onSkipStep: () -> Unit,
    onFinishEarly: () -> Unit,
    onCancelWithoutSaving: () -> Unit,
    onOpenBleSheet: () -> Unit,
    onSaveSummary: (CompletedSessionDraft, Feeling?, String?) -> Unit,
    onDiscardSummary: () -> Unit
) {
    val palette = LocalPainCavePalette.current
    val context = LocalContext.current

    // Keep screen awake while training on handlebar
    DisposableEffect(Unit) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    if (sessionState.phaseState == SessionPhaseState.SUMMARY && sessionState.summaryDraft != null) {
        SessionSummaryScreen(
            draft = sessionState.summaryDraft,
            onSave = { feeling, res -> onSaveSummary(sessionState.summaryDraft, feeling, res) },
            onDiscard = onDiscardSummary
        )
        return
    }

    val step = sessionState.currentStep ?: return
    val isPaused = sessionState.phaseState == SessionPhaseState.PAUSED
    var showRemainingTotal by remember { mutableStateOf(true) }
    var showStopConfirm by remember { mutableStateOf(false) }

    val hrStatus = zoneConfig.statusFor(bleState.currentBpm, step.targetZone)
    val zoneColor = step.targetZone.composeColor()

    // Visual cadence metronome pacer (beats at target RPM)
    val periodMs = (60_000f / step.cadenceRpm.coerceIn(50, 140)).toInt()
    val infiniteTransition = rememberInfiniteTransition(label = "cadence")
    val pacerPos by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = periodMs, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pacer"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // 1) Top Bar: Routine name + clickable Total Elapsed / Remaining + Exit
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = sessionState.routine?.name ?: "Sesión Activa",
                        color = palette.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Bloque ${sessionState.currentStepIndex + 1} de ${sessionState.steps.size}",
                        color = palette.textMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                // Clickable total time toggle (Restante / Transcurrido)
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.surface)
                        .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                        .clickable { showRemainingTotal = !showRemainingTotal }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = if (showRemainingTotal) "RESTANTE" else "TRANSCURRIDO",
                        color = palette.textMuted,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp
                    )
                    Text(
                        text = formatDurationSec(
                            if (showRemainingTotal) sessionState.totalRemainingSec else sessionState.totalElapsedSec
                        ),
                        color = palette.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace
                    )
                }

                Spacer(Modifier.width(6.dp))

                IconButton(
                    onClick = { showStopConfirm = true },
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(palette.surface)
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Finalizar", tint = palette.textSecondary)
                }
            }

            // Hydration Toast Banner
            AnimatedVisibility(visible = sessionState.hydrationBannerVisible) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF0EA5E9).copy(alpha = 0.18f))
                        .border(1.dp, Color(0xFF38BDF8), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.WaterDrop, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(18.dp))
                    Text("Hidratación · Da un sorbo de agua", color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }

            // Live Profile Bar
            RoutineProfileBar(
                steps = sessionState.steps,
                height = 24.dp,
                progressFraction = sessionState.totalProgress
            )
        }

        // 2) Center Phase Header + Circular Timer + 3 Handlebar Metrics
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Full-width phase title so it never collides with the circular ring
            Text(
                text = step.name,
                color = palette.textPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
            )

            val timeText = formatDurationSec(sessionState.stepRemainingSec)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(204.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokeW = 12.dp.toPx()
                    val pad = strokeW / 2f
                    val arcSize = Size(size.width - strokeW, size.height - strokeW)
                    drawArc(
                        color = palette.surfaceElevated,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(pad, pad),
                        size = arcSize,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = if (isPaused) palette.warning else zoneColor,
                        startAngle = -90f,
                        sweepAngle = 360f * (1f - sessionState.stepProgress),
                        useCenter = false,
                        topLeft = Offset(pad, pad),
                        size = arcSize,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(zoneColor.copy(alpha = 0.18f))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (isPaused) "EN PAUSA" else step.posture.label.uppercase(),
                            color = if (isPaused) palette.warning else zoneColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.7.sp,
                            maxLines = 1
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = timeText,
                        color = palette.textPrimary,
                        fontSize = if (timeText.length > 5) 36.sp else 46.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1
                    )
                }
            }

            // 3) EXACTLY 3 ESSENTIAL HANDLEBAR METRICS (No RPE tile!)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Tile 1: Cadence + Visual Pacer
                CockpitMetricTile(
                    title = "CADENCIA",
                    value = "${step.cadenceRpm}",
                    subtitle = "RPM",
                    accent = StravaOrange,
                    modifier = Modifier.weight(1f),
                    footer = {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp)
                                .height(7.dp)
                                .clip(CircleShape)
                                .background(palette.surfaceInput)
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val r = size.height / 2f
                                val cx = r + (size.width - 2 * r) * (if (isPaused) 0.5f else pacerPos)
                                drawCircle(color = StravaOrange, radius = r, center = Offset(cx, r))
                            }
                        }
                    }
                )

                // Tile 2: Target Zone + Dynamic BPM Range
                val bounds = zoneConfig.boundsFor(step.targetZone)
                val compactRange = if (step.targetZone == com.paincave.app.domain.model.ZoneType.Z1 && bounds.minBpm <= 0) {
                    "< ${bounds.maxBpm + 1} bpm"
                } else {
                    "${bounds.minBpm}–${bounds.maxBpm} bpm"
                }
                CockpitMetricTile(
                    title = "OBJETIVO",
                    value = step.targetZone.shortLabel,
                    subtitle = compactRange,
                    accent = zoneColor,
                    modifier = Modifier.weight(1f)
                )

                // Tile 3: Live BLE HR + Status Arrow (Tap to connect BLE)
                val hrColor = when (hrStatus) {
                    HrZoneStatus.IN_ZONE -> palette.positive
                    HrZoneStatus.HIGH -> palette.danger
                    HrZoneStatus.LOW -> palette.warning
                    HrZoneStatus.NO_SIGNAL -> palette.textMuted
                }
                val hrSub = when (hrStatus) {
                    HrZoneStatus.IN_ZONE -> "En zona ✓"
                    HrZoneStatus.HIGH -> "Alto ↑"
                    HrZoneStatus.LOW -> "Bajo ↓"
                    HrZoneStatus.NO_SIGNAL -> "Conectar"
                }
                CockpitMetricTile(
                    title = "PULSO BLE",
                    value = bleState.currentBpm?.toString() ?: "--",
                    subtitle = hrSub,
                    accent = hrColor,
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onOpenBleSheet),
                    footer = if (bleState.currentBpm == null) {
                        {
                            Icon(
                                Icons.Rounded.Bluetooth,
                                contentDescription = null,
                                tint = StravaOrange,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    } else null
                )
            }

            // Next block preview
            sessionState.nextStep?.let { next ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.surface)
                        .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("SIGUIENTE BLOQUE", color = palette.textMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp)
                        Text(
                            "${formatDurationSec(next.durationSec)} · ${next.targetZone.shortLabel} · ${next.cadenceRpm} RPM",
                            color = next.targetZone.composeColor(),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1
                        )
                    }
                    Text(
                        next.name,
                        color = palette.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // 4) Sweat-Friendly Bottom Control Dock
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CockpitControlButton(
                onClick = { onSeekDelta(-15) },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.FastRewind, contentDescription = "-15s", tint = palette.textPrimary, modifier = Modifier.size(20.dp))
                Text("-15s", color = palette.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }

            Button(
                onClick = onTogglePause,
                modifier = Modifier
                    .weight(1.7f)
                    .height(56.dp),
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(horizontal = 10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isPaused) palette.positive else StravaOrange,
                    contentColor = Color.White
                )
            ) {
                Icon(
                    imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(if (isPaused) "Seguir" else "Pausar", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, maxLines = 1)
            }

            CockpitControlButton(
                onClick = { onSeekDelta(15) },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.FastForward, contentDescription = "+15s", tint = palette.textPrimary, modifier = Modifier.size(20.dp))
                Text("+15s", color = palette.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }

            CockpitControlButton(
                onClick = onSkipStep,
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.SkipNext, contentDescription = "Saltar", tint = palette.textPrimary, modifier = Modifier.size(20.dp))
                Text("Saltar", color = palette.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
    }

    if (showStopConfirm) {
        AlertDialog(
            onDismissRequest = { showStopConfirm = false },
            title = { Text("¿Finalizar sesión?") },
            text = { Text("Puedes guardar el tiempo completado hasta ahora en tu historial o descartar la sesión.") },
            confirmButton = {
                TextButton(onClick = {
                    showStopConfirm = false
                    onFinishEarly()
                }) {
                    Text("Terminar y Guardar", color = StravaOrange, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        showStopConfirm = false
                        onCancelWithoutSaving()
                    }) {
                        Text("Descartar", color = palette.danger)
                    }
                    TextButton(onClick = { showStopConfirm = false }) {
                        Text("Seguir")
                    }
                }
            }
        )
    }
}

@Composable
private fun CockpitMetricTile(
    title: String,
    value: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier,
    footer: (@Composable () -> Unit)? = null
) {
    val palette = LocalPainCavePalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(palette.surface)
            .border(1.dp, palette.border, RoundedCornerShape(16.dp))
            .padding(horizontal = 6.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = title,
            color = palette.textMuted,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.5.sp,
            maxLines = 1
        )
        Text(
            text = value,
            color = accent,
            fontSize = 26.sp,
            fontWeight = FontWeight.Black,
            fontFamily = FontFamily.Monospace,
            maxLines = 1
        )
        Text(
            text = subtitle,
            color = palette.textSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (footer != null) {
            Spacer(Modifier.height(2.dp))
            footer()
        }
    }
}

@Composable
private fun CockpitControlButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val palette = LocalPainCavePalette.current
    Column(
        modifier = modifier
            .height(56.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(palette.surface)
            .border(1.dp, palette.border, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        content()
    }
}

@Composable
private fun SessionSummaryScreen(
    draft: CompletedSessionDraft,
    onSave: (Feeling?, String?) -> Unit,
    onDiscard: () -> Unit
) {
    val palette = LocalPainCavePalette.current
    var feeling by remember { mutableStateOf<Feeling?>(Feeling.JUSTA) }
    var resistance by remember(draft.suggestedResistance) {
        mutableStateOf(draft.suggestedResistance.orEmpty())
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("SESIÓN COMPLETADA", color = palette.positive, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
            Text(draft.title, color = palette.textPrimary, fontSize = 24.sp, fontWeight = FontWeight.Black)
            Text("Carga TRIMP: ${draft.trimpLoad.toInt()} pts", color = StravaOrange, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }

        // Core Telemetry Grid
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            SummaryStatTile("DURACIÓN", "${draft.durationMinutes} min", Modifier.weight(1f))
            SummaryStatTile("FC MEDIA", draft.avgBpm?.let { "$it BPM" } ?: "--", Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            SummaryStatTile("EN ZONA", draft.targetCompliancePct?.let { "$it%" } ?: "--", Modifier.weight(1f))
            SummaryStatTile(
                "DERIVA CARDÍACA",
                draft.cardiacDriftPct?.let { "${if (it > 0) "+" else ""}$it%" } ?: "--",
                Modifier.weight(1f)
            )
        }

        // Feeling Picker
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("¿Cómo sentiste la sesión?", color = palette.textSecondary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Feeling.entries.forEach { f ->
                    val active = feeling == f
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (active) palette.accentSoft else palette.surface)
                            .border(1.dp, if (active) StravaOrange else palette.border, RoundedCornerShape(12.dp))
                            .clickable { feeling = f }
                            .padding(horizontal = 4.dp, vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            f.label,
                            color = if (active) StravaOrange else palette.textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Matrix Resistance Input (auto-recalled on next run)
        OutlinedTextField(
            value = resistance,
            onValueChange = { resistance = it },
            label = { Text("Resistencia bicicleta (ej. Nivel 12 / 14)") },
            supportingText = { Text("Se recordará automáticamente la próxima vez que abras esta rutina.") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        )

        Spacer(Modifier.height(8.dp))

        Button(
            onClick = { onSave(feeling, resistance) },
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = StravaOrange)
        ) {
            Text("Guardar en Historial", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
        }

        OutlinedButton(
            onClick = onDiscard,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(Icons.Rounded.Stop, contentDescription = null, tint = palette.danger, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Descartar sin guardar", color = palette.danger)
        }
    }
}

@Composable
private fun SummaryStatTile(label: String, value: String, modifier: Modifier = Modifier) {
    val palette = LocalPainCavePalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(palette.surface)
            .border(1.dp, palette.border, RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(label, color = palette.textMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp)
        Text(value, color = palette.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
    }
}
