package com.paincave.app.data.local

import com.paincave.app.domain.model.CycleDayConfig
import com.paincave.app.domain.model.Posture
import com.paincave.app.domain.model.Routine
import com.paincave.app.domain.model.WorkoutCategory
import com.paincave.app.domain.model.WorkoutStep
import com.paincave.app.domain.model.ZoneType

/**
 * Default calibrated 8-day 100%-bike plan.
 * Stored as editable data in Room so the user can modify routines, blocks,
 * or cycle length directly inside the app at any time.
 */
object DefaultPlanSeeder {

    const val ID_SWEET_SPOT = "sweet_spot_3x11"
    const val ID_FONDO_Z2 = "fondo_z2"
    const val ID_FUERZA_SFR = "fuerza_sfr"
    const val ID_UMBRAL_VO2 = "umbral_vo2"
    const val ID_CADENCIA_NEURO = "cadencia_neuro"
    const val ID_DESCARGA_Z2 = "descarga_z2"

    fun defaultRoutines(): List<Routine> = listOf(
        buildSweetSpot3x11(),
        buildFondoZ2(),
        buildFuerzaSfr(),
        buildUmbralVo2(),
        buildCadenciaNeuro(),
        buildDescargaZ2()
    )

    fun defaultCycleDays(): List<CycleDayConfig> = listOf(
        CycleDayConfig(1, "Sweet Spot 3x11m", ID_SWEET_SPOT, isRestDay = false),
        CycleDayConfig(2, "Fondo Aeróbico Z2", ID_FONDO_Z2, isRestDay = false),
        CycleDayConfig(3, "Fuerza Específica (SFR)", ID_FUERZA_SFR, isRestDay = false),
        CycleDayConfig(4, "Descanso Total", null, isRestDay = true),
        CycleDayConfig(5, "Umbral / VO2 Máx", ID_UMBRAL_VO2, isRestDay = false),
        CycleDayConfig(6, "Fondo Aeróbico Z2", ID_FONDO_Z2, isRestDay = false),
        CycleDayConfig(7, "Cadencia y Neuromuscular", ID_CADENCIA_NEURO, isRestDay = false),
        CycleDayConfig(8, "Descanso Total", null, isRestDay = true)
    )

    // 60m (3600s) — 10m Calentamiento + 3x11m segmentados (c/4m rec) + 9m Enfriamiento
    private fun buildSweetSpot3x11(): Routine {
        val steps = mutableListOf(
            WorkoutStep("ss_w1", "Calentamiento Progresivo", 420, ZoneType.Z1, "85-90 RPM", 88, Posture.SENTADO, "Sube cadencia suavemente y activa piernas."),
            WorkoutStep("ss_w2", "Activación Z2", 180, ZoneType.Z2, "92 RPM", 92, Posture.SENTADO, "Prepara el pulso para la primera serie Sweet Spot.")
        )
        for (i in 1..3) {
            steps += WorkoutStep("ss_${i}_a", "Serie $i · Rampa Z3", 60, ZoneType.Z3, "90 RPM", 90, Posture.SENTADO, "Serie $i. Sube resistencia progresivamente.")
            steps += WorkoutStep("ss_${i}_b", "Serie $i · Sweet Spot Base", 240, ZoneType.SS, "92 RPM", 92, Posture.SENTADO, "Mantén pedaleo redondo y respiración constante.")
            steps += WorkoutStep("ss_${i}_c", "Serie $i · SS con Carga", 120, ZoneType.SS, "76 RPM", 76, Posture.SENTADO, "Sube un punto de carga, empuja firme sentado.")
            steps += WorkoutStep("ss_${i}_d", "Serie $i · SS De pie", 60, ZoneType.SS, "75 RPM", 75, Posture.DE_PIE, "Ponte de pie, relaja hombros y mantén tensión.")
            steps += WorkoutStep("ss_${i}_e", "Serie $i · SS Ágil", 180, ZoneType.SS, "95 RPM", 95, Posture.AERO, "Vuelve a postura aero y cierra la serie con agilidad.")
            if (i < 3) {
                steps += WorkoutStep("ss_${i}_r", "Recuperación Activa", 240, ZoneType.Z1, "88 RPM", 88, Posture.SENTADO, "Baja resistencia, hidrátate y baja el pulso.")
            }
        }
        steps += WorkoutStep("ss_cd1", "Vuelta a la Calma Z2", 240, ZoneType.Z2, "90 RPM", 90, Posture.SENTADO, "Excelente trabajo. Suelta piernas en zona aeróbica.")
        steps += WorkoutStep("ss_cd2", "Enfriamiento Final", 300, ZoneType.Z1, "85 RPM", 85, Posture.SENTADO, "Baja el ritmo hasta terminar.")

        return Routine(
            id = ID_SWEET_SPOT,
            name = "Sweet Spot 3x11m",
            subtitle = "Sub-umbral segmentado · Cadencia y postura variables",
            category = WorkoutCategory.CALIDAD,
            steps = steps,
            isSystem = true
        )
    }

    // 75m (4500s) por defecto + variante extendida de 90m (5400s)
    private fun buildFondoZ2(): Routine {
        fun buildBlocks(blockCount: Int, finalCooldownSec: Int): List<WorkoutStep> {
            val list = mutableListOf(
                WorkoutStep("z2_w", "Calentamiento Aeróbico", 480, ZoneType.Z1, "88 RPM", 88, Posture.SENTADO, "Arranca suave buscando ritmo constante.")
            )
            for (b in 1..blockCount) {
                list += WorkoutStep("z2_${b}_a", "Bloque $b · Fondo Z2", 420, ZoneType.Z2, "90 RPM", 90, Posture.SENTADO, "Controla el pulso dentro de Zona 2 sin picos.")
                list += WorkoutStep("z2_${b}_b", "Bloque $b · Acople Aero", 240, ZoneType.Z2, "92 RPM", 92, Posture.AERO, "Postura baja aerodinámica, core estable.")
                list += WorkoutStep("z2_${b}_c", "Bloque $b · Descarga De pie", 60, ZoneType.Z2, "75 RPM", 75, Posture.DE_PIE, "Un minuto de pie para liberar presión del sillín.")
                list += WorkoutStep("z2_${b}_d", "Bloque $b · Cadencia Ágil", 240, ZoneType.Z2, "95 RPM", 95, Posture.SENTADO, "Sube la cadencia manteniendo el pulso controlado.")
            }
            list += WorkoutStep("z2_cd", "Enfriamiento Z1", finalCooldownSec, ZoneType.Z1, "85 RPM", 85, Posture.SENTADO, "Enfriamiento progresivo y buen cierre de fondo.")
            return list
        }

        // 8m + 4*16m (64m) + 3m = 75m (4500s)
        val steps75 = buildBlocks(blockCount = 4, finalCooldownSec = 180)
        // 8m + 5*16m (80m) + 2m = 90m (5400s)
        val steps90 = buildBlocks(blockCount = 5, finalCooldownSec = 120)

        return Routine(
            id = ID_FONDO_Z2,
            name = "Fondo Aeróbico Z2",
            subtitle = "Resistencia base · Eficiencia aeróbica y acople",
            category = WorkoutCategory.FONDO,
            steps = steps75,
            extendedSteps = steps90,
            extendedLabel = "90 min",
            isSystem = true
        )
    }

    // 58m (3480s) — 10m Calentamiento + 5x(4m Torque 75 RPM + 3m Z2 95 RPM) + 13m Flush/Enfriamiento
    private fun buildFuerzaSfr(): Routine {
        val steps = mutableListOf(
            WorkoutStep("sfr_w1", "Calentamiento Progresivo", 420, ZoneType.Z1, "88 RPM", 88, Posture.SENTADO, "Prepara articulaciones y rodillas antes del torque."),
            WorkoutStep("sfr_w2", "Activación Z2", 180, ZoneType.Z2, "92 RPM", 92, Posture.SENTADO, "Estabiliza la respiración antes de la primera serie SFR.")
        )
        for (i in 1..5) {
            steps += WorkoutStep("sfr_${i}_t", "SFR $i · Torque Sentado", 240, ZoneType.Z3, "75 RPM", 75, Posture.SENTADO, "Serie $i de fuerza. Carga alta, 75 RPM exactas, tren superior relajado.")
            steps += WorkoutStep("sfr_${i}_r", "Soltar Piernas", 180, ZoneType.Z2, "95 RPM", 95, Posture.SENTADO, "Quita carga y gira ágil a 95 RPM para limpiar piernas.")
        }
        steps += WorkoutStep("sfr_fl", "Transferencia Aeróbica Z2", 480, ZoneType.Z2, "92 RPM", 92, Posture.AERO, "Asimila el trabajo de fuerza con pedaleo fluido.")
        steps += WorkoutStep("sfr_cd", "Enfriamiento Z1", 300, ZoneType.Z1, "85 RPM", 85, Posture.SENTADO, "Suelta suavemente hasta finalizar.")

        return Routine(
            id = ID_FUERZA_SFR,
            name = "Fuerza Específica (SFR)",
            subtitle = "5x4m torque sentado a 75 RPM · Transferencia de par",
            category = WorkoutCategory.FUERZA,
            steps = steps,
            isSystem = true
        )
    }

    // 55m (3300s) — 12m Calentamiento + 4x(2m30s Z4 + 1m30s Torque Z4 + 4m Rec Z1) + 11m Enfriamiento
    private fun buildUmbralVo2(): Routine {
        val steps = mutableListOf(
            WorkoutStep("vo2_w1", "Calentamiento Base", 420, ZoneType.Z1, "88 RPM", 88, Posture.SENTADO, "Calentamiento progresivo, prepara el sistema cardiovascular."),
            WorkoutStep("vo2_w2", "Rampa de Activación", 300, ZoneType.Z2, "92 RPM", 92, Posture.SENTADO, "Sube el pulso de forma controlada antes del bloque principal.")
        )
        for (i in 1..4) {
            steps += WorkoutStep("vo2_${i}_a", "Intervalo $i · Umbral Z4", 150, ZoneType.Z4, "94 RPM", 94, Posture.SENTADO, "Intervalo $i en Zona 4. Cadencia alta y respiración profunda.")
            steps += WorkoutStep("vo2_${i}_b", "Intervalo $i · Torque Z4", 90, ZoneType.Z4, "75 RPM", 75, Posture.SENTADO, "Sube carga y sostén el umbral a 75 RPM hasta el final.")
            steps += WorkoutStep("vo2_${i}_r", "Recuperación Z1", 240, ZoneType.Z1, "85 RPM", 85, Posture.SENTADO, "Recupera bien, baja el pulso y toma agua.")
        }
        steps += WorkoutStep("vo2_fl", "Flush Aeróbico Z2", 360, ZoneType.Z2, "90 RPM", 90, Posture.SENTADO, "Buen bloque de umbral. Rodaje aeróbico de limpieza.")
        steps += WorkoutStep("vo2_cd", "Enfriamiento Final", 300, ZoneType.Z1, "85 RPM", 85, Posture.SENTADO, "Enfriamiento suave para cerrar la sesión.")

        return Routine(
            id = ID_UMBRAL_VO2,
            name = "Umbral / VO2 Máx",
            subtitle = "4x4m en Z4 · Potencia aeróbica y tolerancia al lactato",
            category = WorkoutCategory.CALIDAD,
            steps = steps,
            isSystem = true
        )
    }

    // 55m (3300s) — 10m Calentamiento + 6x(20s Arrancada + 3m40s Z2) + 15m Z2 + 6m Enfriamiento
    private fun buildCadenciaNeuro(): Routine {
        val steps = mutableListOf(
            WorkoutStep("neu_w", "Calentamiento Progresivo", 600, ZoneType.Z1, "90 RPM", 90, Posture.SENTADO, "Calienta bien piernas y rodillas antes de las arrancadas.")
        )
        for (i in 1..6) {
            steps += WorkoutStep("neu_${i}_s", "Arrancada $i · Sprint", 20, ZoneType.Z5, "105 RPM", 105, Posture.DE_PIE, "Arrancada $i explosiva de pie a 105 RPM.")
            steps += WorkoutStep("neu_${i}_b", "Rodaje Base Z2", 220, ZoneType.Z2, "93 RPM", 93, Posture.SENTADO, "Vuelve al sillín, estabiliza el pulso en Zona 2.")
        }
        steps += WorkoutStep("neu_z2", "Rodaje Aeróbico Z2", 900, ZoneType.Z2, "94 RPM", 94, Posture.AERO, "Quince minutos continuos en Z2 con cadencia ágil.")
        steps += WorkoutStep("neu_cd", "Enfriamiento Z1", 360, ZoneType.Z1, "85 RPM", 85, Posture.SENTADO, "Suelta piernas suavemente hasta completar.")

        return Routine(
            id = ID_CADENCIA_NEURO,
            name = "Cadencia y Neuromuscular",
            subtitle = "Rodaje Z2 (92-95 RPM) + 6x20s arrancadas máximas",
            category = WorkoutCategory.FUERZA,
            steps = steps,
            isSystem = true
        )
    }

    // 40m (2400s) — 8m Calentamiento + 3x(1m Z3 + 7m Z2) + 8m Enfriamiento
    private fun buildDescargaZ2(): Routine {
        val steps = mutableListOf(
            WorkoutStep("des_w", "Calentamiento Suave", 480, ZoneType.Z1, "88 RPM", 88, Posture.SENTADO, "Sesión de descarga, sin acumular fatiga.")
        )
        for (i in 1..3) {
            steps += WorkoutStep("des_${i}_a", "Activación $i · Tempo", 60, ZoneType.Z3, "94 RPM", 94, Posture.SENTADO, "Un minuto vivo en Z3 para mantener tono.")
            steps += WorkoutStep("des_${i}_b", "Rodaje Z2 Suave", 420, ZoneType.Z2, "90 RPM", 90, Posture.SENTADO, "Vuelve a Zona 2 cómoda y relajada.")
        }
        steps += WorkoutStep("des_cd", "Enfriamiento Z1", 480, ZoneType.Z1, "85 RPM", 85, Posture.SENTADO, "Cierre suave para llegar fresco a la próxima sesión.")

        return Routine(
            id = ID_DESCARGA_Z2,
            name = "Descarga · Rodaje Z2 + Tempo",
            subtitle = "40m descarga aeróbica con 3x1m de activación en Z3",
            category = WorkoutCategory.FONDO,
            steps = steps,
            isSystem = true
        )
    }
}
