package com.paincave.app.ui.train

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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paincave.app.domain.model.CycleDayConfig
import com.paincave.app.domain.model.Posture
import com.paincave.app.domain.model.Routine
import com.paincave.app.domain.model.WorkoutCategory
import com.paincave.app.domain.model.WorkoutStep
import com.paincave.app.domain.model.ZoneType
import com.paincave.app.ui.components.AthleticCard
import com.paincave.app.ui.components.RoutineProfileBar
import com.paincave.app.ui.components.ZonePill
import com.paincave.app.ui.theme.LocalPainCavePalette
import com.paincave.app.ui.theme.StravaOrange
import java.util.UUID

@Composable
fun RoutineEditorScreen(
    routines: List<Routine>,
    cycleDays: List<CycleDayConfig>,
    onBack: () -> Unit,
    onSaveRoutine: (Routine) -> Unit,
    onDeleteRoutine: (String) -> Unit,
    onSaveCycleDays: (List<CycleDayConfig>) -> Unit,
    onResetDefaultPlan: () -> Unit
) {
    val palette = LocalPainCavePalette.current
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Rutinas, 1 = Ciclo
    var editingRoutine by remember { mutableStateOf<Routine?>(null) }
    var showResetDialog by remember { mutableStateOf(false) }

    if (editingRoutine != null) {
        SingleRoutineEditor(
            initial = editingRoutine!!,
            onCancel = { editingRoutine = null },
            onSave = { updated ->
                onSaveRoutine(updated)
                editingRoutine = null
            },
            onDelete = {
                onDeleteRoutine(editingRoutine!!.id)
                editingRoutine = null
            }
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver", tint = palette.textPrimary)
                }
                Text("Editor de Plan y Rutinas", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = palette.textPrimary)
            }
            IconButton(onClick = { showResetDialog = true }) {
                Icon(Icons.Rounded.Restore, contentDescription = "Restaurar plan base", tint = palette.textSecondary)
            }
        }

        // Sub-tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("Rutinas (${routines.size})", "Ciclo (${cycleDays.size} días)").forEachIndexed { idx, label ->
                val selected = activeTab == idx
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) StravaOrange else palette.surface)
                        .border(1.dp, if (selected) StravaOrange else palette.border, RoundedCornerShape(12.dp))
                        .clickable { activeTab = idx }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label,
                        color = if (selected) Color.White else palette.textSecondary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            }
        }

        if (activeTab == 0) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    Button(
                        onClick = {
                            editingRoutine = Routine(
                                id = "custom_${UUID.randomUUID().toString().take(8)}",
                                name = "Nueva Rutina",
                                subtitle = "Bloques personalizados",
                                category = WorkoutCategory.CALIDAD,
                                steps = listOf(
                                    WorkoutStep("s1", "Calentamiento", 600, ZoneType.Z1, "88 RPM", 88, Posture.SENTADO),
                                    WorkoutStep("s2", "Bloque Principal", 1200, ZoneType.SS, "90 RPM", 90, Posture.SENTADO),
                                    WorkoutStep("s3", "Enfriamiento", 600, ZoneType.Z1, "85 RPM", 85, Posture.SENTADO)
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = StravaOrange)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Crear Nueva Rutina", fontWeight = FontWeight.Bold)
                    }
                }

                itemsIndexed(routines) { _, routine ->
                    AthleticCard(onClick = { editingRoutine = routine }) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(routine.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = palette.textPrimary)
                                Text(
                                    "${routine.totalMinutes}m · ${routine.steps.size} bloques",
                                    color = palette.textSecondary,
                                    fontSize = 12.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                            RoutineProfileBar(steps = routine.steps, height = 20.dp)
                            Text("Toca para editar bloques, cadencia o zonas", color = StravaOrange, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        } else {
            CycleEditorTab(
                initialDays = cycleDays,
                routines = routines,
                onSaveCycle = onSaveCycleDays
            )
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Restaurar Plan Base") },
            text = { Text("Esto restaurará las 6 rutinas base y el ciclo rotativo de 8 días. Tu historial de sesiones NO se borrará.") },
            confirmButton = {
                TextButton(onClick = {
                    onResetDefaultPlan()
                    showResetDialog = false
                }) { Text("Restaurar", color = StravaOrange, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) { Text("Cancelar") }
            }
        )
    }
}

@Composable
private fun CycleEditorTab(
    initialDays: List<CycleDayConfig>,
    routines: List<Routine>,
    onSaveCycle: (List<CycleDayConfig>) -> Unit
) {
    val palette = LocalPainCavePalette.current
    var editableDays by remember(initialDays) { mutableStateOf(initialDays) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Text(
                "Personaliza el orden y la duración de tu microciclo rotativo (4, 6, 8 o los días que necesites).",
                color = palette.textSecondary,
                fontSize = 12.sp
            )
        }

        itemsIndexed(editableDays) { index, day ->
            var menuExpanded by remember { mutableStateOf(false) }
            AthleticCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "DÍA ${index + 1}",
                            color = StravaOrange,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp,
                            fontFamily = FontFamily.Monospace
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Descanso", color = palette.textSecondary, fontSize = 12.sp)
                            Spacer(Modifier.width(6.dp))
                            Switch(
                                checked = day.isRestDay,
                                onCheckedChange = { rest ->
                                    editableDays = editableDays.toMutableList().also { list ->
                                        list[index] = if (rest) {
                                            day.copy(isRestDay = true, routineId = null, label = "Descanso Total")
                                        } else {
                                            val firstR = routines.firstOrNull()
                                            day.copy(
                                                isRestDay = false,
                                                routineId = firstR?.id,
                                                label = firstR?.name ?: "Entrenamiento"
                                            )
                                        }
                                    }
                                }
                            )
                            if (editableDays.size > 2) {
                                IconButton(
                                    onClick = {
                                        editableDays = editableDays.toMutableList().also { it.removeAt(index) }
                                    }
                                ) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Quitar día", tint = palette.textMuted, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }

                    if (!day.isRestDay) {
                        Box {
                            val assigned = routines.firstOrNull { it.id == day.routineId }
                            OutlinedButton(
                                onClick = { menuExpanded = true },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(assigned?.name ?: "Seleccionar rutina", fontWeight = FontWeight.SemiBold)
                            }
                            DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                                routines.forEach { r ->
                                    DropdownMenuItem(
                                        text = { Text("${r.name} (${r.totalMinutes}m)") },
                                        onClick = {
                                            editableDays = editableDays.toMutableList().also { list ->
                                                list[index] = day.copy(routineId = r.id, label = r.name, isRestDay = false)
                                            }
                                            menuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = {
                        val nextIdx = editableDays.size + 1
                        editableDays = editableDays + CycleDayConfig(nextIdx, "Descanso Total", null, isRestDay = true)
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Añadir Día", maxLines = 1)
                }

                Button(
                    onClick = { onSaveCycle(editableDays) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = StravaOrange)
                ) {
                    Text("Guardar Ciclo", fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun SingleRoutineEditor(
    initial: Routine,
    onCancel: () -> Unit,
    onSave: (Routine) -> Unit,
    onDelete: () -> Unit
) {
    val palette = LocalPainCavePalette.current
    var name by remember { mutableStateOf(initial.name) }
    var subtitle by remember { mutableStateOf(initial.subtitle) }
    var category by remember { mutableStateOf(initial.category) }
    var steps by remember { mutableStateOf(initial.steps) }
    var editingStepIdx by remember { mutableStateOf<Int?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onCancel) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver", tint = palette.textPrimary)
                }
                Text("Editar Rutina", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = palette.textPrimary)
            }
            if (!initial.isSystem) {
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Eliminar", tint = palette.danger)
                }
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            item {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nombre de la rutina") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
            }
            item {
                OutlinedTextField(
                    value = subtitle,
                    onValueChange = { subtitle = it },
                    label = { Text("Descripción corta") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(WorkoutCategory.CALIDAD, WorkoutCategory.FONDO, WorkoutCategory.FUERZA).forEach { cat ->
                        val active = category == cat
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) StravaOrange else palette.surface)
                                .border(1.dp, if (active) StravaOrange else palette.border, RoundedCornerShape(10.dp))
                                .clickable { category = cat }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(cat.label, color = if (active) Color.White else palette.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            item {
                RoutineProfileBar(steps = steps, height = 30.dp)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Duración total: ${steps.sumOf { it.durationSec } / 60} min (${steps.size} bloques)",
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace
                )
            }

            itemsIndexed(steps) { idx, step ->
                AthleticCard(onClick = { editingStepIdx = idx }) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            ZonePill(step.targetZone)
                            Text(
                                step.name,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = palette.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "${step.durationSec / 60}m ${step.durationSec % 60}s · ${step.cadenceLabel} · ${step.posture.label}",
                                color = palette.textSecondary,
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.weight(1f)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                IconButton(
                                    enabled = idx > 0,
                                    modifier = Modifier.size(34.dp),
                                    onClick = {
                                        steps = steps.toMutableList().also { list ->
                                            val tmp = list[idx - 1]
                                            list[idx - 1] = list[idx]
                                            list[idx] = tmp
                                        }
                                    }
                                ) { Icon(Icons.Rounded.ArrowUpward, contentDescription = "Subir", modifier = Modifier.size(18.dp)) }
                                IconButton(
                                    enabled = idx < steps.lastIndex,
                                    modifier = Modifier.size(34.dp),
                                    onClick = {
                                        steps = steps.toMutableList().also { list ->
                                            val tmp = list[idx + 1]
                                            list[idx + 1] = list[idx]
                                            list[idx] = tmp
                                        }
                                    }
                                ) { Icon(Icons.Rounded.ArrowDownward, contentDescription = "Bajar", modifier = Modifier.size(18.dp)) }
                                if (steps.size > 1) {
                                    IconButton(
                                        modifier = Modifier.size(34.dp),
                                        onClick = { steps = steps.toMutableList().also { it.removeAt(idx) } }
                                    ) { Icon(Icons.Rounded.Delete, contentDescription = "Borrar", tint = palette.danger, modifier = Modifier.size(18.dp)) }
                                }
                            }
                        }
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = {
                        steps = steps + WorkoutStep(
                            id = "st_${UUID.randomUUID().toString().take(6)}",
                            name = "Bloque ${steps.size + 1}",
                            durationSec = 300,
                            targetZone = ZoneType.Z2,
                            cadenceLabel = "90 RPM",
                            cadenceRpm = 90,
                            posture = Posture.SENTADO
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Añadir Bloque")
                }
            }
        }

        Button(
            onClick = {
                onSave(
                    initial.copy(
                        name = name.trim().ifEmpty { "Rutina" },
                        subtitle = subtitle.trim(),
                        category = category,
                        steps = steps
                    )
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .height(50.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = StravaOrange)
        ) {
            Text("Guardar Rutina", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
        }
    }

    editingStepIdx?.let { idx ->
        val step = steps[idx]
        StepEditDialog(
            step = step,
            onDismiss = { editingStepIdx = null },
            onConfirm = { updated ->
                steps = steps.toMutableList().also { it[idx] = updated }
                editingStepIdx = null
            }
        )
    }
}

@Composable
private fun StepEditDialog(
    step: WorkoutStep,
    onDismiss: () -> Unit,
    onConfirm: (WorkoutStep) -> Unit
) {
    val palette = LocalPainCavePalette.current
    var name by remember { mutableStateOf(step.name) }
    var minutesStr by remember { mutableStateOf((step.durationSec / 60).toString()) }
    var secondsStr by remember { mutableStateOf((step.durationSec % 60).toString()) }
    var rpmStr by remember { mutableStateOf(step.cadenceRpm.toString()) }
    var zone by remember { mutableStateOf(step.targetZone) }
    var posture by remember { mutableStateOf(step.posture) }
    var cue by remember { mutableStateOf(step.coachCue) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Editar Bloque") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nombre") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = minutesStr,
                        onValueChange = { minutesStr = it.filter { c -> c.isDigit() } },
                        label = { Text("Min") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = secondsStr,
                        onValueChange = { secondsStr = it.filter { c -> c.isDigit() } },
                        label = { Text("Seg") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = rpmStr,
                        onValueChange = { rpmStr = it.filter { c -> c.isDigit() } },
                        label = { Text("RPM") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }

                Text("Zona objetivo", fontSize = 12.sp, color = palette.textSecondary)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ZoneType.entries.chunked(3).forEach { rowZones ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            rowZones.forEach { z ->
                                val active = zone == z
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (active) StravaOrange else palette.surfaceElevated)
                                        .clickable { zone = z }
                                        .padding(vertical = 9.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(z.shortLabel, color = if (active) Color.White else palette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                            }
                        }
                    }
                }

                Text("Postura", fontSize = 12.sp, color = palette.textSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    Posture.entries.forEach { p ->
                        val active = posture == p
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) StravaOrange else palette.surfaceElevated)
                                .clickable { posture = p }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(p.label.substringBefore(" "), color = if (active) Color.White else palette.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                OutlinedTextField(
                    value = cue,
                    onValueChange = { cue = it },
                    label = { Text("Indicación de voz (opcional)") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val dur = ((minutesStr.toIntOrNull() ?: 0) * 60 + (secondsStr.toIntOrNull() ?: 0)).coerceAtLeast(10)
                val rpm = (rpmStr.toIntOrNull() ?: 90).coerceIn(50, 140)
                onConfirm(
                    step.copy(
                        name = name.trim().ifEmpty { "Bloque" },
                        durationSec = dur,
                        targetZone = zone,
                        cadenceRpm = rpm,
                        cadenceLabel = "$rpm RPM",
                        posture = posture,
                        coachCue = cue.trim()
                    )
                )
            }) { Text("Aplicar", color = StravaOrange, fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
