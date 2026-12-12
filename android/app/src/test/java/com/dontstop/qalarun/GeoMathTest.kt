package com.dontstop.qalarun

import com.dontstop.qalarun.data.api.PointDto
import com.dontstop.qalarun.model.Formatters
import com.dontstop.qalarun.run.GeoMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GeoMathTest {

    @Test
    fun `stationary drift under 2 meters is rejected`() {
        val p0 = PointDto(lat = 42.4531, lon = 59.6103, ts = 100.0, accuracy = 8.0)
        val drift = PointDto(lat = 42.453105, lon = 59.610305, ts = 102.0, accuracy = 8.0)
        assertFalse(GeoMath.shouldAcceptPoint(p0, drift))
    }

    @Test
    fun `multipath teleport faster than 16 m per s is rejected`() {
        val p0 = PointDto(lat = 42.4531, lon = 59.6103, ts = 100.0, accuracy = 8.0)
        val jump = PointDto(lat = 42.4550, lon = 59.6103, ts = 102.0, accuracy = 8.0)
        assertFalse(GeoMath.shouldAcceptPoint(p0, jump))
    }

    @Test
    fun `normal running step is accepted`() {
        val p0 = PointDto(lat = 42.4531, lon = 59.6103, ts = 100.0, accuracy = 10.0)
        val step = PointDto(lat = 42.45316, lon = 59.6103, ts = 102.0, accuracy = 10.0)
        assertTrue(GeoMath.shouldAcceptPoint(p0, step))
    }

    @Test
    fun `a closed square loop is detected as ready and estimates area`() {
        val loop = listOf(
            PointDto(42.4530, 59.6100, 0.0),
            PointDto(42.4530, 59.6106, 15.0),
            PointDto(42.4535, 59.6106, 30.0),
            PointDto(42.4535, 59.6100, 45.0),
            PointDto(42.45305, 59.61002, 60.0),
        )
        assertTrue(GeoMath.isLoopReady(loop))
        val area = GeoMath.estimateAreaM2(loop)
        assertTrue("Expected > 2000 m² but got $area", area > 2000.0)
    }

    @Test
    fun `formatters format distance, area and duration cleanly`() {
        assertEquals("450 m", Formatters.distance(450.2))
        assertEquals("1.25 km", Formatters.distance(1250.0))
        assertEquals("850 m²", Formatters.area(850.0))
        assertEquals("1.50 ha", Formatters.area(15_000.0))
        assertEquals("05:09", Formatters.duration(309))
        assertEquals("1:01:05", Formatters.duration(3665))
    }
}
