package com.paincave.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paincave.app.domain.model.WorkoutSource
import com.paincave.app.domain.model.WorkoutStep
import com.paincave.app.domain.model.ZoneType
import com.paincave.app.service.BleConnectionState
import com.paincave.app.service.BleUiState
import com.paincave.app.ui.theme.LocalPainCavePalette
import com.paincave.app.ui.theme.StravaOrange
import com.paincave.app.ui.theme.composeColor

fun formatDurationSec(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val h = safe / 3600
    val m = (safe % 3600) / 60
    val s = safe % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}

fun formatMinutesHuman(minutes: Int): String {
    if (minutes < 60) return "${minutes}m"
    val h = minutes / 60
    val m = minutes % 60
    return if (m == 0) "${h}h" else "${h}h ${m}m"
}

@Composable
fun RoutineProfileBar(
    steps: List<WorkoutStep>,
    modifier: Modifier = Modifier,
    height: Dp = 28.dp,
    progressFraction: Float? = null
) {
    val palette = LocalPainCavePalette.current
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
    ) {
        val totalSec = steps.sumOf { it.durationSec }.coerceAtLeast(1).toFloat()
        val gap = 1.5.dp.toPx()
        var x = 0f

        steps.forEach { step ->
            val w = ((step.durationSec / totalSec) * size.width - gap).coerceAtLeast(2f)
            val heightRatio = when (step.targetZone) {
                ZoneType.Z1 -> 0.30f
                ZoneType.Z2 -> 0.50f
                ZoneType.Z3 -> 0.68f
                ZoneType.SS -> 0.80f
                ZoneType.Z4 -> 0.90f
                ZoneType.Z5 -> 1.00f
            }
            val barH = size.height * heightRatio
            val topY = size.height - barH
            val isCompleted = progressFraction != null && (x + w) <= (size.width * progressFraction)
            val color = step.targetZone.composeColor().copy(
                alpha = if (progressFraction == null) 0.92f else if (isCompleted) 1f else 0.38f
            )

            drawRoundRect(
                color = color,
                topLeft = Offset(x, topY),
                size = Size(w, barH),
                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
            )
            x += w + gap
        }

        if (progressFraction != null) {
            val cursorX = (size.width * progressFraction.coerceIn(0f, 1f))
            drawLine(
                color = palette.textPrimary,
                start = Offset(cursorX, 0f),
                end = Offset(cursorX, size.height),
                strokeWidth = 2.dp.toPx()
            )
        }
    }
}

@Composable
fun ZonePill(zone: ZoneType, text: String = zone.shortLabel) {
    val color = zone.composeColor()
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.16f))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            color = color,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun SourcePill(source: WorkoutSource) {
    val palette = LocalPainCavePalette.current
    val isOutdoor = source == WorkoutSource.OUTDOOR
    val bg = if (isOutdoor) palette.positiveSoft else palette.accentSoft
    val fg = if (isOutdoor) palette.positive else palette.accent
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = if (isOutdoor) "EXTERIOR" else "INDOOR",
            color = fg,
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.5.sp
        )
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    val palette = LocalPainCavePalette.current
    Text(
        text = text.uppercase(),
        color = palette.textMuted,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.9.sp,
        modifier = modifier
    )
}

@Composable
fun AthleticCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val palette = LocalPainCavePalette.current
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.surface)
            .border(1.dp, palette.border, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(16.dp)
    ) {
        content()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BleScannerSheet(
    bleState: BleUiState,
    lastSavedAddress: String?,
    lastSavedName: String?,
    onDismiss: () -> Unit,
    onStartScan: (filterHrOnly: Boolean) -> Unit,
    onConnect: (address: String, name: String?) -> Unit,
    onDisconnect: () -> Unit
) {
    val palette = LocalPainCavePalette.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        contentColor = palette.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val icon = when (bleState.connectionState) {
                        BleConnectionState.CONNECTED -> Icons.Rounded.BluetoothConnected
                        BleConnectionState.SCANNING, BleConnectionState.CONNECTING -> Icons.Rounded.BluetoothSearching
                        BleConnectionState.DISCONNECTED -> Icons.Rounded.Bluetooth
                    }
                    Icon(icon, contentDescription = null, tint = StravaOrange)
                    Column {
                        Text("Pulsómetro BLE", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text(
                            text = when (bleState.connectionState) {
                                BleConnectionState.CONNECTED -> "Conectado · ${bleState.connectedDeviceName ?: "Sensor"}"
                                BleConnectionState.CONNECTING -> "Conectando..."
                                BleConnectionState.SCANNING -> "Buscando sensores de pulso..."
                                BleConnectionState.DISCONNECTED -> "Desconectado"
                            },
                            color = palette.textSecondary,
                            fontSize = 12.sp
                        )
                    }
                }
                if (bleState.currentBpm != null) {
                    Text(
                        text = "${bleState.currentBpm} BPM",
                        color = palette.positive,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 20.sp
                    )
                }
            }

            if (!bleState.errorMessage.isNullOrBlank()) {
                Text(
                    text = bleState.errorMessage,
                    color = palette.danger,
                    fontSize = 12.sp
                )
            }

            if (bleState.connectionState == BleConnectionState.CONNECTED) {
                OutlinedButton(
                    onClick = onDisconnect,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Desconectar sensor")
                }
            } else if (!lastSavedAddress.isNullOrBlank()) {
                Button(
                    onClick = { onConnect(lastSavedAddress, lastSavedName) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = StravaOrange)
                ) {
                    Text("Reconectar a ${lastSavedName ?: lastSavedAddress}")
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { onStartScan(true) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.surfaceElevated, contentColor = palette.textPrimary)
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Buscar HRM", fontSize = 13.sp)
                }
                OutlinedButton(
                    onClick = { onStartScan(false) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Ver todos BLE", fontSize = 13.sp)
                }
            }

            if (bleState.connectionState == BleConnectionState.SCANNING) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = StravaOrange)
                    Text("Escaneando dispositivos cercanos...", color = palette.textSecondary, fontSize = 12.sp)
                }
            }

            if (bleState.scannedDevices.isEmpty() && bleState.connectionState != BleConnectionState.SCANNING) {
                Text(
                    text = "Asegúrate de humedecer los electrodos de tu banda pectoral o activar el brazalete óptico antes de buscar.",
                    color = palette.textMuted,
                    fontSize = 12.sp
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    bleState.scannedDevices.forEach { dev ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.surfaceElevated)
                                .clickable { onConnect(dev.address, dev.name) }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                Text(dev.name, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1)
                                Text(dev.address, color = palette.textMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace, maxLines = 1)
                            }
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(palette.accentSoft)
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text("Conectar", color = StravaOrange, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }
        }
    }
}
