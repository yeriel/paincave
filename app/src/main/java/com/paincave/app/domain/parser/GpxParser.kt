package com.paincave.app.domain.parser

import com.paincave.app.domain.analytics.TrainingLoadCalculator
import org.xml.sax.Attributes
import org.xml.sax.helpers.DefaultHandler
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.xml.parsers.SAXParserFactory
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class ParsedGpxSummary(
    val title: String,
    val date: String, // YYYY-MM-DD
    val distanceKm: Double,
    val elevationGainM: Double,
    val durationMinutes: Int?,
    val avgBpm: Int?,
    val maxBpm: Int?,
    val avgSpeedKmh: Double?,
    val vam: Double?,
    val trackPointCount: Int,
    val isSummaryOnlyExport: Boolean
)

/**
 * Streaming SAX GPX parser (O(1) memory, zero stored trackpoints).
 * Supports both:
 * 1) Mi Fitness / Mi Band 10 summary-only GPX (<totalDistance>, <cumulativeClimb>, empty <trkseg />)
 * 2) Full GPX files with <trkpt>, <ele>, <time>, and <hr> extensions.
 */
object GpxParser {

    private val datePrefixRegex = Regex("^(\\d{4})(\\d{2})(\\d{2})")

    fun parse(xmlContent: String): ParsedGpxSummary {
        return parse(ByteArrayInputStream(xmlContent.toByteArray(Charsets.UTF_8)))
    }

    fun parse(inputStream: InputStream): ParsedGpxSummary {
        val factory = SAXParserFactory.newInstance().apply {
            isNamespaceAware = false
        }
        val saxParser = factory.newSAXParser()
        val handler = GpxSaxHandler()
        saxParser.parse(inputStream, handler)
        return handler.buildSummary()
    }

    private class GpxSaxHandler : DefaultHandler() {
        private val textBuf = StringBuilder()

        var gpxName: String? = null
        var extTotalDistanceM: Double? = null
        var extCumulativeClimbM: Double? = null

        var inTrkPt = false
        var curLat: Double? = null
        var curLon: Double? = null
        var curEle: Double? = null
        var curTimeEpochSec: Long? = null
        var curHr: Int? = null

        var prevLat: Double? = null
        var prevLon: Double? = null
        var lastAnchorEle: Double? = null

        var firstTimeSec: Long? = null
        var lastTimeSec: Long? = null

        var trackDistanceM = 0.0
        var trackClimbM = 0.0
        var hrSum = 0L
        var hrCount = 0
        var hrMax = 0
        var trackPoints = 0

        override fun startElement(uri: String?, localName: String?, qName: String?, attributes: Attributes?) {
            textBuf.setLength(0)
            val tag = stripNamespace(qName ?: localName ?: "")
            if (tag == "trkpt") {
                inTrkPt = true
                curLat = attributes?.getValue("lat")?.toDoubleOrNull()
                curLon = attributes?.getValue("lon")?.toDoubleOrNull()
                curEle = null
                curTimeEpochSec = null
                curHr = null
            }
        }

        override fun characters(ch: CharArray?, start: Int, length: Int) {
            if (ch != null && length > 0) {
                textBuf.append(ch, start, length)
            }
        }

        override fun endElement(uri: String?, localName: String?, qName: String?) {
            val tag = stripNamespace(qName ?: localName ?: "")
            val value = textBuf.toString().trim()

            if (!inTrkPt) {
                when (tag) {
                    "name" -> if (gpxName == null && value.isNotEmpty()) gpxName = value
                    "totaldistance" -> value.toDoubleOrNull()?.let { extTotalDistanceM = it }
                    "cumulativeclimb", "totalascent" -> value.toDoubleOrNull()?.let { extCumulativeClimbM = it }
                }
            } else {
                when (tag) {
                    "ele" -> curEle = value.toDoubleOrNull()
                    "time" -> curTimeEpochSec = parseIsoEpochSeconds(value)
                    "hr", "heartrate" -> curHr = value.toIntOrNull()?.takeIf { it in 35..235 }
                    "trkpt" -> {
                        commitTrackPoint()
                        inTrkPt = false
                    }
                }
            }
            textBuf.setLength(0)
        }

        private fun commitTrackPoint() {
            trackPoints++
            val lat = curLat
            val lon = curLon
            if (lat != null && lon != null) {
                val pLat = prevLat
                val pLon = prevLon
                if (pLat != null && pLon != null) {
                    val seg = haversineMeters(pLat, pLon, lat, lon)
                    if (seg in 1.5..25_000.0) {
                        trackDistanceM += seg
                    }
                }
                prevLat = lat
                prevLon = lon
            }

            val ele = curEle
            if (ele != null) {
                val anchor = lastAnchorEle
                if (anchor == null) {
                    lastAnchorEle = ele
                } else {
                    val diff = ele - anchor
                    if (diff >= 2.0) {
                        trackClimbM += diff
                        lastAnchorEle = ele
                    } else if (diff <= -2.0) {
                        lastAnchorEle = ele
                    }
                }
            }

            val ts = curTimeEpochSec
            if (ts != null) {
                if (firstTimeSec == null) firstTimeSec = ts
                lastTimeSec = ts
            }

            val hr = curHr
            if (hr != null) {
                hrSum += hr
                hrCount++
                if (hr > hrMax) hrMax = hr
            }
        }

        fun buildSummary(): ParsedGpxSummary {
            val rawName = gpxName?.trim().orEmpty()
            val cleanedTitle = rawName.replace(datePrefixRegex, "").trim().ifEmpty { "Salida Exterior" }
            val dateFromTrack = firstTimeSec?.let {
                Instant.ofEpochSecond(it).atZone(ZoneId.systemDefault()).toLocalDate().toString()
            }
            val dateFromName = datePrefixRegex.find(rawName)?.let { match ->
                val (y, m, d) = match.destructured
                try {
                    LocalDate.of(y.toInt(), m.toInt(), d.toInt()).toString()
                } catch (_: Exception) {
                    null
                }
            }
            val finalDate = dateFromTrack ?: dateFromName ?: LocalDate.now().toString()

            val distMeters = when {
                trackDistanceM > 10.0 -> trackDistanceM
                extTotalDistanceM != null && extTotalDistanceM!! > 0.0 -> extTotalDistanceM!!
                else -> 0.0
            }
            val climbMeters = when {
                trackClimbM > 0.0 -> trackClimbM
                extCumulativeClimbM != null && extCumulativeClimbM!! > 0.0 -> extCumulativeClimbM!!
                else -> 0.0
            }

            val durationMin = if (firstTimeSec != null && lastTimeSec != null && lastTimeSec!! > firstTimeSec!!) {
                ((lastTimeSec!! - firstTimeSec!!) / 60.0).roundToInt().coerceAtLeast(1)
            } else {
                null
            }

            val distanceKm = ((distMeters / 1000.0) * 100.0).roundToInt() / 100.0
            val elevationGainM = (climbMeters * 10.0).roundToInt() / 10.0
            val avgBpm = if (hrCount > 0) (hrSum.toDouble() / hrCount).roundToInt() else null
            val maxBpm = if (hrMax > 0) hrMax else null
            val avgSpeedKmh = if (durationMin != null && durationMin > 0 && distanceKm > 0.0) {
                ((distanceKm / (durationMin / 60.0)) * 10.0).roundToInt() / 10.0
            } else {
                null
            }
            val vam = TrainingLoadCalculator.calculateVam(elevationGainM, durationMin)

            return ParsedGpxSummary(
                title = cleanedTitle,
                date = finalDate,
                distanceKm = distanceKm,
                elevationGainM = elevationGainM,
                durationMinutes = durationMin,
                avgBpm = avgBpm,
                maxBpm = maxBpm,
                avgSpeedKmh = avgSpeedKmh,
                vam = vam,
                trackPointCount = trackPoints,
                isSummaryOnlyExport = trackPoints == 0
            )
        }

        private fun stripNamespace(qName: String): String {
            val idx = qName.lastIndexOf(':')
            return (if (idx >= 0) qName.substring(idx + 1) else qName).lowercase()
        }

        private fun parseIsoEpochSeconds(raw: String): Long? {
            return try {
                Instant.parse(raw).epochSecond
            } catch (_: Exception) {
                null
            }
        }

        private fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val r = 6371000.0
            val dLat = Math.toRadians(lat2 - lat1)
            val dLon = Math.toRadians(lon2 - lon1)
            val a = sin(dLat / 2) * sin(dLat / 2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
                sin(dLon / 2) * sin(dLon / 2)
            val c = 2 * atan2(sqrt(a), sqrt(1 - a))
            return r * c
        }
    }
}
