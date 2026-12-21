package com.biobeat.run.domain

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

object GpsMath {
    private const val EARTH_RADIUS_M = 6_371_000.0

    fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = (lat2 - lat1).toRadians()
        val dLon = (lon2 - lon1).toRadians()
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(lat1.toRadians()) * cos(lat2.toRadians()) *
            sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return EARTH_RADIUS_M * c
    }

    fun accumulate(route: List<RoutePoint>): DistanceBreakdown {
        if (route.size < 2) return DistanceBreakdown()
        var run = 0.0
        var walk = 0.0
        var total = 0.0
        for (i in 1 until route.size) {
            val prev = route[i - 1]
            val next = route[i]
            val meters = haversineMeters(prev.lat, prev.lon, next.lat, next.lon)
            if (meters > 80) continue // ignore GPS jumps
            total += meters
            when (next.phase) {
                IntervalPhase.RUN, IntervalPhase.FREE_RUN -> run += meters
                IntervalPhase.WALK, IntervalPhase.WARMUP, IntervalPhase.COOLDOWN -> walk += meters
            }
        }
        return DistanceBreakdown(totalMeters = total, runMeters = run, walkMeters = walk)
    }

    private fun Double.toRadians(): Double = this * PI / 180.0
}

data class DistanceBreakdown(
    val totalMeters: Double = 0.0,
    val runMeters: Double = 0.0,
    val walkMeters: Double = 0.0,
)

class LiveDistanceTracker {
    private val points = mutableListOf<RoutePoint>()
    var runDistanceMeters: Double = 0.0
        private set
    var walkDistanceMeters: Double = 0.0
        private set
    var totalDistanceMeters: Double = 0.0
        private set
    var runDurationSec: Int = 0
        private set
    var walkDurationSec: Int = 0
        private set

    val route: List<RoutePoint> get() = points.toList()

    fun addPoint(point: RoutePoint) {
        val last = points.lastOrNull()
        points += point
        if (last != null) {
            val meters = GpsMath.haversineMeters(last.lat, last.lon, point.lat, point.lon)
            if (meters <= 80) {
                totalDistanceMeters += meters
                when (point.phase) {
                    IntervalPhase.RUN, IntervalPhase.FREE_RUN -> runDistanceMeters += meters
                    else -> walkDistanceMeters += meters
                }
            }
        }
    }

    fun addPhaseSeconds(phase: IntervalPhase, seconds: Int) {
        when (phase) {
            IntervalPhase.RUN, IntervalPhase.FREE_RUN -> runDurationSec += seconds
            else -> walkDurationSec += seconds
        }
    }

    fun applyManualDistance(totalMeters: Double, runShare: Double = 0.7) {
        totalDistanceMeters = totalMeters
        runDistanceMeters = totalMeters * runShare
        walkDistanceMeters = totalMeters - runDistanceMeters
    }

    fun runStats(): SpeedStats = SpeedStats(runDistanceMeters, runDurationSec)
    fun walkStats(): SpeedStats = SpeedStats(walkDistanceMeters, walkDurationSec)
}
