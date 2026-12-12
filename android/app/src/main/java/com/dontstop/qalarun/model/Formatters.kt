package com.dontstop.qalarun.model

import java.util.Locale
import kotlin.math.roundToInt

/** Human-readable formatters for distance, area, duration and pace. */
object Formatters {
    fun distance(meters: Double): String {
        val safe = meters.coerceAtLeast(0.0)
        return if (safe >= 1000.0) {
            String.format(Locale.US, "%.2f km", safe / 1000.0)
        } else {
            "${safe.roundToInt()} m"
        }
    }

    fun area(squareMeters: Double): String {
        val safe = squareMeters.coerceAtLeast(0.0)
        return when {
            safe >= 10_000.0 -> String.format(Locale.US, "%.2f ha", safe / 10_000.0)
            else -> "${safe.roundToInt()} m²"
        }
    }

    fun duration(seconds: Long): String {
        val safe = seconds.coerceAtLeast(0L)
        val hours = safe / 3600
        val mins = (safe % 3600) / 60
        val secs = safe % 60
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, mins, secs)
        } else {
            String.format(Locale.US, "%02d:%02d", mins, secs)
        }
    }

    fun speedKmh(metersPerSecond: Double): String {
        val kmh = (metersPerSecond * 3.6).coerceAtLeast(0.0)
        return String.format(Locale.US, "%.1f km/h", kmh)
    }
}
