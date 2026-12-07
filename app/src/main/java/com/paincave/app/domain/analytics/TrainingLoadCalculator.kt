package com.paincave.app.domain.analytics

import com.paincave.app.domain.model.DailyLoadPoint
import com.paincave.app.domain.model.FitnessSummary
import com.paincave.app.domain.model.HeartRateZoneConfig
import com.paincave.app.domain.model.WorkoutCategory
import com.paincave.app.domain.model.WorkoutRecord
import com.paincave.app.domain.model.ZoneType
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.exp
import kotlin.math.roundToInt

object TrainingLoadCalculator {

    fun calculateTrimp(
        durationMinutes: Int,
        avgBpm: Int?,
        zoneSeconds: Map<String, Int>,
        category: WorkoutCategory,
        zoneConfig: HeartRateZoneConfig
    ): Double {
        if (durationMinutes <= 0) return 0.0

        val totalZoneSec = zoneSeconds.values.sum()
        if (totalZoneSec >= 60) {
            var score = 0.0
            zoneSeconds.forEach { (code, sec) ->
                if (sec > 0) {
                    val zone = ZoneType.fromCode(code)
                    score += (sec / 60.0) * zone.trimpFactor
                }
            }
            return (score * 10.0).roundToInt() / 10.0
        }

        if (avgBpm != null && avgBpm > zoneConfig.restHr && zoneConfig.maxHr > zoneConfig.restHr) {
            val hrr = ((avgBpm - zoneConfig.restHr).toDouble() / (zoneConfig.maxHr - zoneConfig.restHr).toDouble())
                .coerceIn(0.10, 1.0)
            val banister = durationMinutes * hrr * 0.64 * exp(1.92 * hrr)
            return (banister * 10.0).roundToInt() / 10.0
        }

        val fallbackFactor = when (category) {
            WorkoutCategory.CALIDAD -> 2.15
            WorkoutCategory.FUERZA -> 1.75
            WorkoutCategory.OUTDOOR -> 1.65
            WorkoutCategory.FONDO -> 1.15
        }
        return ((durationMinutes * fallbackFactor) * 10.0).roundToInt() / 10.0
    }

    fun calculateVam(elevationGainM: Double?, durationMinutes: Int?): Double? {
        if (elevationGainM == null || elevationGainM <= 0.0) return null
        if (durationMinutes == null || durationMinutes <= 0) return null
        val hours = durationMinutes / 60.0
        val vam = elevationGainM / hours
        return (vam * 10.0).roundToInt() / 10.0
    }

    fun calculateCardiacDrift(bpmSamples: List<Int>): Double? {
        val valid = bpmSamples.filter { it in 40..230 }
        if (valid.size < 120) return null
        val mid = valid.size / 2
        val firstAvg = valid.subList(0, mid).average()
        val secondAvg = valid.subList(mid, valid.size).average()
        if (firstAvg <= 0.0) return null
        val drift = ((secondAvg - firstAvg) / firstAvg) * 100.0
        return (drift * 10.0).roundToInt() / 10.0
    }

    fun calculateFitnessSeries(
        workouts: List<WorkoutRecord>,
        zoneConfig: HeartRateZoneConfig,
        today: LocalDate = LocalDate.now(),
        visibleDays: Int = 42
    ): FitnessSummary {
        val trimpByDate = mutableMapOf<LocalDate, Double>()
        var earliest = today.minusDays(84)

        workouts.forEach { w ->
            val d = parseLocalDateSafe(w.date) ?: return@forEach
            if (d.isAfter(today)) return@forEach
            if (d.isBefore(earliest)) earliest = d
            val load = if (w.trimpLoad > 0.0) {
                w.trimpLoad
            } else {
                calculateTrimp(w.durationMinutes, w.avgBpm, w.zoneSeconds, w.category, zoneConfig)
            }
            trimpByDate[d] = (trimpByDate[d] ?: 0.0) + load
        }

        // Warm-up at least 84 days so 42d CTL converges cleanly
        val start = if (earliest.isBefore(today.minusDays(84))) earliest else today.minusDays(84)
        val totalDays = ChronoUnit.DAYS.between(start, today).toInt().coerceAtLeast(0)

        var ctl = 0.0
        var atl = 0.0
        val allPoints = ArrayList<DailyLoadPoint>(totalDays + 1)

        for (i in 0..totalDays) {
            val date = start.plusDays(i.toLong())
            val daily = trimpByDate[date] ?: 0.0
            ctl += (daily - ctl) / 42.0
            atl += (daily - atl) / 7.0
            val tsb = ctl - atl
            allPoints.add(
                DailyLoadPoint(
                    date = date.toString(),
                    trimp = (daily * 10.0).roundToInt() / 10.0,
                    ctl = (ctl * 10.0).roundToInt() / 10.0,
                    atl = (atl * 10.0).roundToInt() / 10.0,
                    tsb = (tsb * 10.0).roundToInt() / 10.0
                )
            )
        }

        val visible = if (allPoints.size > visibleDays) {
            allPoints.takeLast(visibleDays)
        } else {
            allPoints
        }

        val latest = visible.lastOrNull()
        val currentCtl = latest?.ctl ?: 0.0
        val currentAtl = latest?.atl ?: 0.0
        val currentTsb = latest?.tsb ?: 0.0
        val ctl14dAgo = visible.getOrNull((visible.size - 15).coerceAtLeast(0))?.ctl ?: 0.0
        val ctlDelta14d = ((currentCtl - ctl14dAgo) * 10.0).roundToInt() / 10.0

        val weekStart = today.minusDays(6)
        val weeklyTrimp = trimpByDate.entries
            .filter { !it.key.isBefore(weekStart) && !it.key.isAfter(today) }
            .sumOf { it.value }

        return FitnessSummary(
            currentCtl = currentCtl,
            currentAtl = currentAtl,
            currentTsb = currentTsb,
            ctlDelta14d = ctlDelta14d,
            formLabel = formLabelFor(currentTsb, currentCtl),
            formAdvice = formAdviceFor(currentTsb, currentCtl),
            weeklyTrimp = (weeklyTrimp * 10.0).roundToInt() / 10.0,
            series = visible
        )
    }

    fun formLabelFor(tsb: Double, ctl: Double): String {
        if (ctl < 3.0) return "Construyendo base"
        return when {
            tsb > 15.0 -> "Muy fresco / Pico"
            tsb >= 5.0 -> "Recuperado"
            tsb >= -10.0 -> "Zona Óptima"
            tsb >= -25.0 -> "Carga Productiva"
            else -> "Alta Fatiga"
        }
    }

    fun formAdviceFor(tsb: Double, ctl: Double): String {
        if (ctl < 3.0) {
            return "Completa 3 o 4 sesiones para calibrar tu curva de nivel físico y fatiga."
        }
        return when {
            tsb > 15.0 -> "Piernas muy descansadas: excelente momento para atacar un PR (ej. San Cristóbal) o subir el volumen."
            tsb >= 5.0 -> "Estás bien recuperado: día ideal para una sesión exigente de Sweet Spot, Umbral o salida fuerte."
            tsb >= -10.0 -> "Equilibrio ideal entre esfuerzo y descanso. Mantén tu ciclo rotativo tal como está."
            tsb >= -25.0 -> "Estás acumulando buena carga para mejorar nivel. Respeta tu próximo Día de Descanso para asimilarla."
            else -> "Mucha fatiga reciente: prioriza dormir bien, descansar o hacer un rodaje suave en Z1/Z2."
        }
    }

    fun getCycleDayForDate(
        targetDate: LocalDate,
        anchorDate: LocalDate,
        anchorDay: Int,
        cycleLength: Int
    ): Int {
        val len = cycleLength.coerceAtLeast(1)
        val safeAnchorDay = ((anchorDay - 1) % len + len) % len
        val diff = ChronoUnit.DAYS.between(anchorDate, targetDate).toInt()
        val zeroBased = ((safeAnchorDay + diff) % len + len) % len
        return zeroBased + 1
    }

    fun parseLocalDateSafe(dateStr: String?): LocalDate? {
        if (dateStr.isNullOrBlank()) return null
        return try {
            LocalDate.parse(dateStr.trim().take(10))
        } catch (_: Exception) {
            null
        }
    }
}
