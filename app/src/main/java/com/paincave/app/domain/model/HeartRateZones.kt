package com.paincave.app.domain.model

import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

@Serializable
enum class ZoneType(
    val code: String,
    val label: String,
    val shortLabel: String,
    val colorHex: Long,
    val trimpFactor: Double
) {
    Z1("1", "Zona 1 · Recuperación", "Z1", 0xFF3B82F6, 0.7),
    Z2("2", "Zona 2 · Fondo Aeróbico", "Z2", 0xFF10B981, 1.15),
    Z3("3", "Zona 3 · Tempo", "Z3", 0xFFF59E0B, 1.85),
    SS("SS", "Sweet Spot", "SS", 0xFFFC5200, 2.55),
    Z4("4", "Zona 4 · Umbral", "Z4", 0xFFEF4444, 3.25),
    Z5("5", "Zona 5 · VO2 Máx", "Z5", 0xFFA855F7, 4.3);

    companion object {
        fun fromCode(raw: String?): ZoneType {
            val normalized = raw?.trim()?.uppercase() ?: return Z2
            return when (normalized) {
                "1", "Z1" -> Z1
                "2", "Z2" -> Z2
                "3", "Z3" -> Z3
                "SS", "SWEET_SPOT", "SWEETSPOT" -> SS
                "4", "Z4" -> Z4
                "5", "Z5" -> Z5
                else -> Z2
            }
        }
    }
}

enum class HrZoneStatus {
    NO_SIGNAL,
    LOW,
    IN_ZONE,
    HIGH
}

@Serializable
data class ZoneRange(
    val minBpm: Int,
    val maxBpm: Int
)

@Serializable
data class HeartRateZoneConfig(
    val maxHr: Int = 189,
    val restHr: Int = 55,
    val customBounds: Map<String, ZoneRange> = emptyMap()
) {
    fun boundsFor(zone: ZoneType): ZoneRange {
        customBounds[zone.code]?.let { return it }
        val max = maxHr.coerceIn(130, 225)
        return when (zone) {
            ZoneType.Z1 -> ZoneRange(0, (max * 0.60).roundToInt() - 1)
            ZoneType.Z2 -> ZoneRange((max * 0.60).roundToInt(), (max * 0.74).roundToInt())
            ZoneType.Z3 -> ZoneRange((max * 0.75).roundToInt(), (max * 0.85).roundToInt())
            ZoneType.SS -> ZoneRange((max * 0.83).roundToInt(), (max * 0.88).roundToInt())
            ZoneType.Z4 -> ZoneRange((max * 0.85).roundToInt(), (max * 0.94).roundToInt())
            ZoneType.Z5 -> ZoneRange((max * 0.94).roundToInt(), max)
        }
    }

    fun rangeLabel(zone: ZoneType): String {
        val b = boundsFor(zone)
        return if (zone == ZoneType.Z1 && b.minBpm <= 0) {
            "< ${b.maxBpm + 1} BPM"
        } else {
            "${b.minBpm}-${b.maxBpm} BPM"
        }
    }

    fun spokenRange(zone: ZoneType): String {
        val b = boundsFor(zone)
        return if (zone == ZoneType.Z1 && b.minBpm <= 0) {
            "menos de ${b.maxBpm + 1} latidos"
        } else {
            "${b.minBpm} a ${b.maxBpm} latidos"
        }
    }

    fun statusFor(bpm: Int?, target: ZoneType): HrZoneStatus {
        if (bpm == null || bpm <= 0) return HrZoneStatus.NO_SIGNAL
        val b = boundsFor(target)
        return when {
            target == ZoneType.Z1 -> if (bpm <= b.maxBpm) HrZoneStatus.IN_ZONE else HrZoneStatus.HIGH
            bpm < b.minBpm -> HrZoneStatus.LOW
            bpm > b.maxBpm -> HrZoneStatus.HIGH
            else -> HrZoneStatus.IN_ZONE
        }
    }

    fun classifyBpm(bpm: Int, target: ZoneType? = null): ZoneType {
        if (target == ZoneType.SS) {
            val ss = boundsFor(ZoneType.SS)
            if (bpm in ss.minBpm..ss.maxBpm) return ZoneType.SS
        }
        val z5 = boundsFor(ZoneType.Z5)
        val z4 = boundsFor(ZoneType.Z4)
        val z3 = boundsFor(ZoneType.Z3)
        val z2 = boundsFor(ZoneType.Z2)
        return when {
            bpm >= z5.minBpm -> ZoneType.Z5
            bpm >= z4.minBpm -> ZoneType.Z4
            bpm >= z3.minBpm -> ZoneType.Z3
            bpm >= z2.minBpm -> ZoneType.Z2
            else -> ZoneType.Z1
        }
    }
}
