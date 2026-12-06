package com.paincave.app.domain

import com.paincave.app.domain.parser.GpxParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GpxParserTest {

    @Test
    fun parsesMiFitnessSummaryOnlyGpx() {
        val miFitnessXml = """
            <?xml version='1.0' encoding='UTF-8' standalone='yes' ?>
            <gpx version="1.0" xmlns="http://www.topografix.com/GPX/1/1">
              <name>20261202Ciclismo al aire libre</name>
              <desc>Export from Mi Fitness</desc>
              <trk>
                <extensions>
                  <totalDistance>6419</totalDistance>
                  <cumulativeClimb>285.0</cumulativeClimb>
                  <cumulativeDecrease>280.0</cumulativeDecrease>
                </extensions>
                <trkseg />
              </trk>
            </gpx>
        """.trimIndent()

        val summary = GpxParser.parse(miFitnessXml)

        assertEquals("2026-12-02", summary.date)
        assertEquals("Ciclismo al aire libre", summary.title)
        assertEquals(6.42, summary.distanceKm, 0.01)
        assertEquals(285.0, summary.elevationGainM, 0.1)
        assertNull(summary.durationMinutes)
        assertTrue(summary.isSummaryOnlyExport)
        assertEquals(0, summary.trackPointCount)
    }

    @Test
    fun parsesFullTrackGpxWithElevationTimeAndHr() {
        val fullXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <gpx version="1.1" xmlns="http://www.topografix.com/GPX/1/1"
                 xmlns:gpxtpx="http://www.garmin.com/xmlschemas/TrackPointExtension/v1">
              <trk>
                <name>Subida San Cristóbal</name>
                <trkseg>
                  <trkpt lat="-33.4370" lon="-70.6340">
                    <ele>600.0</ele>
                    <time>2026-12-05T11:00:00Z</time>
                    <extensions><gpxtpx:TrackPointExtension><gpxtpx:hr>145</gpxtpx:hr></gpxtpx:TrackPointExtension></extensions>
                  </trkpt>
                  <trkpt lat="-33.4320" lon="-70.6340">
                    <ele>720.0</ele>
                    <time>2026-12-05T11:15:00Z</time>
                    <extensions><gpxtpx:TrackPointExtension><gpxtpx:hr>162</gpxtpx:hr></gpxtpx:TrackPointExtension></extensions>
                  </trkpt>
                  <trkpt lat="-33.4270" lon="-70.6340">
                    <ele>850.0</ele>
                    <time>2026-12-05T11:30:00Z</time>
                    <extensions><gpxtpx:TrackPointExtension><gpxtpx:hr>170</gpxtpx:hr></gpxtpx:TrackPointExtension></extensions>
                  </trkpt>
                </trkseg>
              </trk>
            </gpx>
        """.trimIndent()

        val summary = GpxParser.parse(fullXml)

        assertFalse(summary.isSummaryOnlyExport)
        assertEquals(3, summary.trackPointCount)
        assertEquals(30, summary.durationMinutes)
        assertEquals(250.0, summary.elevationGainM, 0.5)
        assertEquals(500.0, summary.vam ?: 0.0, 1.0)
        assertEquals(159, summary.avgBpm)
        assertEquals(170, summary.maxBpm)
        assertNotNull(summary.avgSpeedKmh)
    }
}
