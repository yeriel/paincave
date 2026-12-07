package com.paincave.app.ui.profile

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EditCalendar
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paincave.app.domain.model.ZoneRange
import com.paincave.app.domain.model.ZoneType
import com.paincave.app.service.BleConnectionState
import com.paincave.app.service.BleUiState
import com.paincave.app.ui.MainUiState
import com.paincave.app.ui.components.AthleticCard
import com.paincave.app.ui.components.SectionLabel
import com.paincave.app.ui.components.ZonePill
import com.paincave.app.ui.theme.LocalPainCavePalette
import com.paincave.app.ui.theme.StravaOrange
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

@Composable
fun ProfileScreen(
    uiState: MainUiState,
    bleState: BleUiState,
    onSaveHrConfig: (maxHr: Int, restHr: Int, customZones: Map<String, ZoneRange>) -> Unit,
    onSetDarkMode: (Boolean) -> Unit,
    onSetVoiceEnabled: (Boolean) -> Unit,
    onSetZoneAlertsEnabled: (Boolean) -> Unit,
    onSetHydrationInterval: (Int) -> Unit,
    onOpenBleSheet: () -> Unit,
    onOpenRoutineEditor: () -> Unit,
    onExportBackupJson: suspend () -> String,
    onImportBackupJson: (String) -> Unit,
    onExportPlanJson: suspend () -> String,
    onImportPlanJson: (String) -> Unit
) {
    val palette = LocalPainCavePalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings = uiState.settings

    var maxHrStr by remember(settings.maxHr) { mutableStateOf(settings.maxHr.toString()) }
    var restHrStr by remember(settings.restHr) { mutableStateOf(settings.restHr.toString()) }
    var customZones by remember(settings.customZones) { mutableStateOf(settings.customZones) }
    var showCustomBounds by remember { mutableStateOf(false) }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val payload = onExportBackupJson()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(payload.toByteArray(Charsets.UTF_8))
                    }
                }
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val text = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                }
                if (!text.isNullOrBlank()) onImportBackupJson(text)
            }
        }
    }

    val exportPlanLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val payload = onExportPlanJson()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(payload.toByteArray(Charsets.UTF_8))
                    }
                }
            }
        }
    }

    val importPlanLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val text = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                }
                if (!text.isNullOrBlank()) onImportPlanJson(text)
            }
        }
    }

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
                    text = "Perfil y Ajustes",
                    color = palette.textPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.4).sp
                )
                Text(
                    text = "Zonas editables, entrenador de voz, plan JSON y migración",
                    color = palette.textSecondary,
                    fontSize = 12.sp
                )
            }
        }

        // 1) Editable Physiological Zones
        item {
            val previewConfig = settings.zoneConfig.copy(
                maxHr = maxHrStr.toIntOrNull()?.coerceIn(130, 225) ?: settings.maxHr,
                restHr = restHrStr.toIntOrNull()?.coerceIn(30, 110) ?: settings.restHr,
                customBounds = customZones
            )
            AthleticCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SectionLabel("Fisiología y Zonas Cardíacas")
                        TextButton(onClick = { showCustomBounds = !showCustomBounds }) {
                            Text(if (showCustomBounds) "Ocultar ajuste fino" else "Ajuste fino", color = StravaOrange, fontSize = 12.sp)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = maxHrStr,
                            onValueChange = { maxHrStr = it.filter { c -> c.isDigit() } },
                            label = { Text("FC Máxima", maxLines = 1) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        )
                        OutlinedTextField(
                            value = restHrStr,
                            onValueChange = { restHrStr = it.filter { c -> c.isDigit() } },
                            label = { Text("FC Reposo", maxLines = 1) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ZoneType.entries.forEach { zone ->
                            val b = previewConfig.boundsFor(zone)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(palette.surfaceElevated)
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        ZonePill(zone)
                                        Text(
                                            zone.label.substringAfter("· "),
                                            color = palette.textPrimary,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1
                                        )
                                    }
                                    if (!showCustomBounds) {
                                        Text(
                                            previewConfig.rangeLabel(zone),
                                            color = palette.textSecondary,
                                            fontSize = 12.sp,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                    }
                                }
                                if (showCustomBounds) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        var minTxt by remember(zone, b.minBpm) { mutableStateOf(b.minBpm.toString()) }
                                        var maxTxt by remember(zone, b.maxBpm) { mutableStateOf(b.maxBpm.toString()) }
                                        OutlinedTextField(
                                            value = minTxt,
                                            onValueChange = { v ->
                                                val clean = v.filter { it.isDigit() }
                                                minTxt = clean
                                                clean.toIntOrNull()?.let { n ->
                                                    customZones = customZones + (zone.code to ZoneRange(n, b.maxBpm))
                                                }
                                            },
                                            label = { Text("Mín BPM", maxLines = 1) },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                        OutlinedTextField(
                                            value = maxTxt,
                                            onValueChange = { v ->
                                                val clean = v.filter { it.isDigit() }
                                                maxTxt = clean
                                                clean.toIntOrNull()?.let { n ->
                                                    customZones = customZones + (zone.code to ZoneRange(b.minBpm, n))
                                                }
                                            },
                                            label = { Text("Máx BPM", maxLines = 1) },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        if (customZones.isNotEmpty()) {
                            OutlinedButton(
                                onClick = { customZones = emptyMap() },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp)
                            ) {
                                Text("Auto %", fontSize = 13.sp, maxLines = 1)
                            }
                        }
                        Button(
                            onClick = {
                                val mx = maxHrStr.toIntOrNull()?.coerceIn(130, 225) ?: settings.maxHr
                                val rs = restHrStr.toIntOrNull()?.coerceIn(30, 110) ?: settings.restHr
                                onSaveHrConfig(mx, rs, customZones)
                            },
                            modifier = Modifier.weight(1.6f),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = StravaOrange)
                        ) {
                            Text("Guardar Zonas", fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
            }
        }

        // 2) Coach, Alerts & Appearance
        item {
            AthleticCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionLabel("Entrenador de Voz y Cockpit")

                    SettingSwitchRow(
                        title = "Voz Coach (con ducking Spotify)",
                        subtitle = "Anuncia cambios de bloque, cadencia y rangos BPM reales",
                        checked = settings.voiceEnabled,
                        onCheckedChange = onSetVoiceEnabled
                    )
                    SettingSwitchRow(
                        title = "Alertas fuera de zona (45s)",
                        subtitle = "Avisa si sales de tu zona objetivo durante 45s (cooldown 2.5m)",
                        checked = settings.zoneAlertsEnabled,
                        onCheckedChange = onSetZoneAlertsEnabled
                    )
                    SettingSwitchRow(
                        title = "Modo Oscuro (Strava Dark)",
                        subtitle = "Desactiva para usar Athletic Light al aire libre",
                        checked = settings.isDarkMode,
                        onCheckedChange = onSetDarkMode
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Recordatorio de hidratación", color = palette.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            listOf(0 to "Off", 15 to "15m", 20 to "20m", 30 to "30m").forEach { (mins, lbl) ->
                                val active = settings.hydrationIntervalMin == mins
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (active) StravaOrange else palette.surfaceElevated)
                                        .clickable { onSetHydrationInterval(mins) }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(lbl, color = if (active) Color.White else palette.textSecondary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3) BLE Sensor Shortcut
        item {
            AthleticCard(onClick = onOpenBleSheet) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.Bluetooth, contentDescription = null, tint = StravaOrange)
                        Column {
                            Text(
                                "Pulsómetro BLE",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = palette.textPrimary,
                                maxLines = 1
                            )
                            Text(
                                text = when (bleState.connectionState) {
                                    BleConnectionState.CONNECTED -> "Conectado · ${bleState.connectedDeviceName}"
                                    else -> settings.lastBleDeviceName?.let { "Último sensor: $it" } ?: "Ningún sensor emparejado"
                                },
                                color = palette.textSecondary,
                                fontSize = 12.sp,
                                maxLines = 2
                            )
                        }
                    }
                    Text(
                        "Gestionar",
                        color = StravaOrange,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        // 4) Plan & Routines JSON
        item {
            AthleticCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionLabel("Plan de Entrenamiento (Editable y Portable)")
                    Button(
                        onClick = onOpenRoutineEditor,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = StravaOrange)
                    ) {
                        Icon(Icons.Rounded.EditCalendar, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Editor de Rutinas y Ciclo", fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { exportPlanLauncher.launch("paincave-plan-${LocalDate.now()}.json") },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 11.dp)
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Exportar Plan", fontSize = 12.sp, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { importPlanLauncher.launch(arrayOf("application/json", "*/*")) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 11.dp)
                        ) {
                            Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Importar Plan", fontSize = 12.sp, maxLines = 1)
                        }
                    }
                }
            }
        }

        // 5) Full Backup & Web Migration
        item {
            AthleticCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionLabel("Backup Completo y Migración desde Web")
                    Text(
                        "Importa tu archivo paincave-backup-*.json de la versión web (sesiones, pulso, zonas y pesos) o guarda un respaldo completo Android.",
                        color = palette.textSecondary,
                        fontSize = 12.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { exportBackupLauncher.launch("paincave-android-backup-${LocalDate.now()}.json") },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 11.dp)
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Exportar Todo", fontSize = 12.sp, maxLines = 1)
                        }
                        Button(
                            onClick = { importBackupLauncher.launch(arrayOf("application/json", "*/*")) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 11.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = palette.surfaceElevated, contentColor = palette.textPrimary)
                        ) {
                            Icon(Icons.Rounded.Upload, contentDescription = null, tint = StravaOrange, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Importar JSON", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(18.dp)) }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LocalPainCavePalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = palette.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(subtitle, color = palette.textSecondary, fontSize = 11.sp)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
