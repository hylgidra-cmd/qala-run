package com.dontstop.qalarun.run

import com.dontstop.qalarun.data.api.PointDto
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Pure geometry and GPS signal filtering shared by the live tracker and JVM tests. */
object GeoMath {
    private const val EARTH_RADIUS_M = 6_371_000.0
    const val MIN_STEP_M = 2.0
    const val MAX_SPEED_MS = 16.0
    const val MAX_ACCURACY_M = 50.0
    const val LOOP_CLOSE_RADIUS_M = 40.0
    const val MIN_LOOP_PERIMETER_M = 40.0

    fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val rLat1 = Math.toRadians(lat1)
        val rLat2 = Math.toRadians(lat2)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(rLat1) * cos(rLat2) * sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt((1 - a).coerceAtLeast(0.0)))
        return EARTH_RADIUS_M * c
    }

    /**
     * Filters out stationary GPS drift (< 2m), low-accuracy fixes (> 50m),
     * and multipath/vehicle teleports (> 16 m/s).
     */
    fun shouldAcceptPoint(previous: PointDto?, candidate: PointDto): Boolean {
        if (candidate.accuracy != null && candidate.accuracy > MAX_ACCURACY_M) return false
        if (previous == null) return true
        val dist = haversineMeters(previous.lat, previous.lon, candidate.lat, candidate.lon)
        if (dist < MIN_STEP_M) return false
        val dt = (candidate.ts - previous.ts).coerceAtLeast(0.5)
        val speed = dist / dt
        return speed <= MAX_SPEED_MS
    }

    fun pathDistanceMeters(points: List<PointDto>): Double {
        if (points.size < 2) return 0.0
        var total = 0.0
        for (i in 1 until points.size) {
            total += haversineMeters(points[i - 1].lat, points[i - 1].lon, points[i].lat, points[i].lon)
        }
        return total
    }

    /** True when the runner has walked a real loop and returned near the start/anchor. */
    fun isLoopReady(points: List<PointDto>, anchorIndex: Int? = null): Boolean {
        val startIdx = (anchorIndex ?: 0).coerceIn(0, (points.size - 1).coerceAtLeast(0))
        if (points.size - startIdx < 4) return false
        val sub = points.subList(startIdx, points.size)
        val length = pathDistanceMeters(sub)
        if (length < MIN_LOOP_PERIMETER_M) return false
        val gap = haversineMeters(sub.first().lat, sub.first().lon, sub.last().lat, sub.last().lon)
        return gap <= LOOP_CLOSE_RADIUS_M
    }

    /** Local planar projection shoelace area in m² for live HUD preview. */
    fun estimateAreaM2(points: List<PointDto>, anchorIndex: Int? = null): Double {
        val startIdx = (anchorIndex ?: 0).coerceIn(0, (points.size - 1).coerceAtLeast(0))
        if (points.size - startIdx < 3) return 0.0
        val sub = points.subList(startIdx, points.size)
        val refLat = sub.first().lat
        val refLon = sub.first().lon
        val cosLat = cos(refLat * PI / 180.0)
        val xs = DoubleArray(sub.size)
        val ys = DoubleArray(sub.size)
        for (i in sub.indices) {
            xs[i] = (sub[i].lon - refLon) * (PI / 180.0) * EARTH_RADIUS_M * cosLat
            ys[i] = (sub[i].lat - refLat) * (PI / 180.0) * EARTH_RADIUS_M
        }
        var sum = 0.0
        for (i in sub.indices) {
            val j = (i + 1) % sub.size
            sum += xs[i] * ys[j] - xs[j] * ys[i]
        }
        return abs(sum) * 0.5
    }
}
