package com.paincave.app.ui.train

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.paincave.app.domain.analytics.TrainingLoadCalculator
import com.paincave.app.domain.model.Feeling
import com.paincave.app.domain.parser.ParsedGpxSummary
import com.paincave.app.ui.theme.LocalPainCavePalette
import com.paincave.app.ui.theme.StravaOrange
import java.io.InputStream
import java.time.LocalDate

private val quickRouteTags = listOf("San Cristóbal", "Farellones", "Costanera", "Pie Andino", "Ruta Libre")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OutdoorGpxSheet(
    parsedGpx: ParsedGpxSummary?,
    todayCycleLabel: String?,
    todayIsRestDay: Boolean,
    onPickGpxStream: (InputStream) -> Unit,
    onDismiss: () -> Unit,
    onSave: (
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
    ) -> Unit
) {
    val palette = LocalPainCavePalette.current
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var title by remember(parsedGpx) { mutableStateOf(parsedGpx?.title ?: "Subida San Cristóbal") }
    var routeTag by remember(parsedGpx) { mutableStateOf("San Cristóbal") }
    var dateStr by remember(parsedGpx) { mutableStateOf(parsedGpx?.date ?: LocalDate.now().toString()) }
    var durationStr by remember(parsedGpx) { mutableStateOf(parsedGpx?.durationMinutes?.toString() ?: "") }
    var distanceStr by remember(parsedGpx) {
        mutableStateOf(parsedGpx?.distanceKm?.takeIf { it > 0 }?.toString() ?: "")
    }
    var climbStr by remember(parsedGpx) {
        mutableStateOf(parsedGpx?.elevationGainM?.takeIf { it > 0 }?.toInt()?.toString() ?: "")
    }
    var avgBpmStr by remember(parsedGpx) { mutableStateOf(parsedGpx?.avgBpm?.toString() ?: "") }
    var maxBpmStr by remember(parsedGpx) { mutableStateOf(parsedGpx?.maxBpm?.toString() ?: "") }
    var feeling by remember { mutableStateOf<Feeling?>(Feeling.JUSTA) }
    var replaceCycle by remember { mutableStateOf(!todayIsRestDay) }
    var notes by remember { mutableStateOf("") }

    val gpxLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            context.contentResolver.openInputStream(uri)?.let(onPickGpxStream)
        }
    }

    val durationVal = durationStr.toIntOrNull()
    val distanceVal = distanceStr.replace(',', '.').toDoubleOrNull()
    val climbVal = climbStr.replace(',', '.').toDoubleOrNull()
    val computedVam = TrainingLoadCalculator.calculateVam(climbVal, durationVal)
    val computedSpeed = if (distanceVal != null && distanceVal > 0 && durationVal != null && durationVal > 0) {
        ((distanceVal / (durationVal / 60.0)) * 10.0).toInt() / 10.0
    } else null

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.surface,
        contentColor = palette.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Rounded.Terrain, contentDescription = null, tint = palette.positive)
                Column {
                    Text("Registrar Salida Exterior", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                    Text(
                        "Importa GPX de Mi Band 10 (50-34T / 11-28T) sin guardar puntos crudos",
                        color = palette.textSecondary,
                        fontSize = 12.sp
                    )
                }
            }

            OutlinedButton(
                onClick = { gpxLauncher.launch(arrayOf("*/*")) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Rounded.FileUpload, contentDescription = null, tint = StravaOrange, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    if (parsedGpx != null) "Cambiar archivo .GPX" else "Importar archivo .GPX",
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }

            if (parsedGpx?.isSummaryOnlyExport == true) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.accentSoft)
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(Icons.Rounded.Info, contentDescription = null, tint = StravaOrange, modifier = Modifier.size(18.dp))
                    Text(
                        text = "Mi Fitness exportó solo el resumen (${parsedGpx.distanceKm} km). Completa duración, desnivel y FC media para calcular VAM y TRIMP.",
                        color = palette.textPrimary,
                        fontSize = 12.sp
                    )
                }
            }

            // Route Tag Quick Chips
            Text("Etiqueta de ruta (para comparar PRs)", color = palette.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickRouteTags.forEach { tag ->
                    val active = routeTag.equals(tag, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (active) palette.positive else palette.surfaceElevated)
                            .clickable {
                                routeTag = tag
                                if (parsedGpx == null || title.contains("Ciclismo", ignoreCase = true)) {
                                    title = tag
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Text(
                            tag,
                            color = if (active) Color.White else palette.textSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Título de la salida") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = durationStr,
                    onValueChange = { durationStr = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Duración (min) *", maxLines = 1) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = distanceStr,
                    onValueChange = { distanceStr = it },
                    label = { Text("Distancia (km)", maxLines = 1) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = climbStr,
                    onValueChange = { climbStr = it },
                    label = { Text("Desnivel (+m)", maxLines = 1) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = dateStr,
                    onValueChange = { dateStr = it },
                    label = { Text("Fecha", maxLines = 1) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = avgBpmStr,
                    onValueChange = { avgBpmStr = it.filter { ch -> ch.isDigit() } },
                    label = { Text("FC Media (opc.)", maxLines = 1) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = maxBpmStr,
                    onValueChange = { maxBpmStr = it.filter { ch -> ch.isDigit() } },
                    label = { Text("FC Máx (opc.)", maxLines = 1) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                )
            }

            if (computedSpeed != null || computedVam != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.surfaceElevated)
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    if (computedSpeed != null) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("VELOCIDAD MEDIA", color = palette.textMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text("$computedSpeed km/h", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 16.sp)
                        }
                    }
                    if (computedVam != null) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("VAM ESCALADA", color = palette.textMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text("${computedVam.toInt()} m/h", color = palette.positive, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 16.sp)
                        }
                    }
                }
            }

            // Feeling selector
            Text("Sensación", color = palette.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Feeling.entries.forEach { f ->
                    val active = feeling == f
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (active) palette.accentSoft else palette.surfaceElevated)
                            .border(1.dp, if (active) StravaOrange else palette.border, RoundedCornerShape(10.dp))
                            .clickable { feeling = f }
                            .padding(horizontal = 4.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            f.label,
                            color = if (active) StravaOrange else palette.textSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }

            if (!todayIsRestDay && !todayCycleLabel.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.surfaceElevated)
                        .clickable { replaceCycle = !replaceCycle }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = replaceCycle, onCheckedChange = { replaceCycle = it })
                    Text(
                        text = "Reemplaza la sesión de hoy ($todayCycleLabel) en el ciclo",
                        color = palette.textPrimary,
                        fontSize = 12.sp
                    )
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notas (desarrollo usado, viento, piernas)") },
                singleLine = false,
                maxLines = 2,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            Spacer(Modifier.height(4.dp))

            Button(
                onClick = {
                    val mins = durationVal ?: 45
                    onSave(
                        title,
                        routeTag,
                        dateStr.trim().ifEmpty { LocalDate.now().toString() },
                        mins,
                        distanceVal,
                        climbVal,
                        avgBpmStr.toIntOrNull(),
                        maxBpmStr.toIntOrNull(),
                        feeling,
                        replaceCycle,
                        notes
                    )
                },
                enabled = (durationVal ?: 0) > 0,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = StravaOrange)
            ) {
                Text("Guardar Salida Exterior", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
            }
        }
    }
}
