package com.biobeat.run.domain

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

object GpsMath {
    private const val EARTH_RADIUS_M = 6_371_000.0
    const val MAX_ACCURACY_METERS = 25f
    const val MAX_PLAUSIBLE_MPS = 12.0
    const val MAX_PLAUSIBLE_KMH = MAX_PLAUSIBLE_MPS * 3.6
    const val MAX_FIX_AGE_MS = 10_000L
    const val TINY_ELAPSED_MS = 400L
    const val TINY_ELAPSED_JUMP_M = 12.0
    const val WINDOW_MS = 6_000L
    const val WINDOW_KEEP_MS = 8_000L
    const val STATIONARY_DISPLACEMENT_M = 6.0
    const val STATIONARY_SPEED_KMH = 1.2
    const val STALE_MOVEMENT_MS = 6_000L

    fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = (lat2 - lat1).toRadians()
        val dLon = (lon2 - lon1).toRadians()
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(lat1.toRadians()) * cos(lat2.toRadians()) *
            sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return EARTH_RADIUS_M * c
    }

    fun speedKmh(meters: Double, dtMs: Long): Double {
        if (dtMs <= 0L) return 0.0
        return (meters / 1000.0) / (dtMs / 3_600_000.0)
    }

    fun speedMps(meters: Double, dtMs: Long): Double {
        if (dtMs <= 0L) return 0.0
        return meters / (dtMs / 1000.0)
    }

    fun isUsableAccuracy(accuracyMeters: Float?): Boolean {
        val accuracy = accuracyMeters ?: return false
        return accuracy > 0f && accuracy <= MAX_ACCURACY_METERS
    }

    fun isStaleFix(timestampMs: Long, receivedAtMs: Long, workoutStartedAtMs: Long?): Boolean {
        if (workoutStartedAtMs != null && timestampMs < workoutStartedAtMs) return true
        return receivedAtMs - timestampMs > MAX_FIX_AGE_MS
    }

    fun isImpossibleJump(meters: Double, dtMs: Long): Boolean {
        if (dtMs <= 0L) return true
        if (speedMps(meters, dtMs) > MAX_PLAUSIBLE_MPS) return true
        return dtMs <= TINY_ELAPSED_MS && meters > TINY_ELAPSED_JUMP_M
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
            val dt = next.timestampMs - prev.timestampMs
            if (dt <= 0L) continue
            if (isImpossibleJump(meters, dt)) continue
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

class LiveDistanceTracker(
    private val workoutStartedAtMs: Long? = null,
) {
    private val points = mutableListOf<RoutePoint>()
    private val window = ArrayDeque<RoutePoint>()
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
    var currentSpeedKmh: Double = 0.0
        private set

    private var lastMovementAtMs: Long = 0L

    val route: List<RoutePoint> get() = points.toList()

    fun addPoint(point: RoutePoint, receivedAtMs: Long = point.timestampMs): Boolean {
        if (!GpsMath.isUsableAccuracy(point.accuracyMeters)) {
            return false
        }
        if (GpsMath.isStaleFix(point.timestampMs, receivedAtMs, workoutStartedAtMs)) {
            return false
        }
        val last = points.lastOrNull()
        if (last != null) {
            val dt = point.timestampMs - last.timestampMs
            val hop = GpsMath.haversineMeters(last.lat, last.lon, point.lat, point.lon)
            if (GpsMath.isImpossibleJump(hop, dt)) {
                return false
            }
        }
        points += point
        window.addLast(point)
        trimWindow(point.timestampMs)
        val moving = recomputeSpeed(point.timestampMs)
        if (moving && last != null) {
            val meters = GpsMath.haversineMeters(last.lat, last.lon, point.lat, point.lon)
            if (meters > 0.0) {
                totalDistanceMeters += meters
                when (point.phase) {
                    IntervalPhase.RUN, IntervalPhase.FREE_RUN -> runDistanceMeters += meters
                    else -> walkDistanceMeters += meters
                }
            }
        }
        return true
    }

    fun tick(nowMs: Long) {
        trimWindow(nowMs)
        if (lastMovementAtMs == 0L || nowMs - lastMovementAtMs > GpsMath.STALE_MOVEMENT_MS) {
            currentSpeedKmh = 0.0
            return
        }
        recomputeSpeed(nowMs)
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

    fun restore(
        savedRoute: List<RoutePoint>,
        savedTotalDistanceMeters: Double,
        savedRunDistanceMeters: Double,
        savedWalkDistanceMeters: Double,
        savedRunDurationSec: Int,
        savedWalkDurationSec: Int,
    ) {
        points.clear()
        points.addAll(savedRoute)
        window.clear()
        savedRoute.takeLast(6).forEach { window.addLast(it) }
        totalDistanceMeters = savedTotalDistanceMeters.coerceAtLeast(0.0)
        runDistanceMeters = savedRunDistanceMeters.coerceAtLeast(0.0)
        walkDistanceMeters = savedWalkDistanceMeters.coerceAtLeast(0.0)
        runDurationSec = savedRunDurationSec.coerceAtLeast(0)
        walkDurationSec = savedWalkDurationSec.coerceAtLeast(0)
        currentSpeedKmh = 0.0
        lastMovementAtMs = savedRoute.lastOrNull()?.timestampMs ?: 0L
    }

    fun runStats(): SpeedStats = SpeedStats(runDistanceMeters, runDurationSec)
    fun walkStats(): SpeedStats = SpeedStats(walkDistanceMeters, walkDurationSec)

    private fun trimWindow(nowMs: Long) {
        while (window.size > 1 && nowMs - window.first().timestampMs > GpsMath.WINDOW_KEEP_MS) {
            window.removeFirst()
        }
        while (window.size > 2 && nowMs - window.first().timestampMs > GpsMath.WINDOW_MS &&
            nowMs - window.elementAt(1).timestampMs >= GpsMath.WINDOW_MS - 1_000L
        ) {
            window.removeFirst()
        }
    }

    private fun recomputeSpeed(nowMs: Long): Boolean {
        if (window.size < 2) {
            currentSpeedKmh = 0.0
            return false
        }
        val first = window.first()
        val last = window.last()
        val durationMs = (last.timestampMs - first.timestampMs).coerceAtLeast(1L)
        val net = GpsMath.haversineMeters(first.lat, first.lon, last.lat, last.lon)
        var path = 0.0
        for (i in 1 until window.size) {
            val a = window.elementAt(i - 1)
            val b = window.elementAt(i)
            path += GpsMath.haversineMeters(a.lat, a.lon, b.lat, b.lon)
        }
        val accuracy = last.accuracyMeters ?: first.accuracyMeters
        val accuracyGate = accuracy?.let { 0.5 * it } ?: 0.0
        val rollingKmh = GpsMath.speedKmh(path, durationMs)
        val netKmh = GpsMath.speedKmh(net, durationMs)
        val dopplerKmh = last.speedMps?.takeIf { it >= 0f }?.times(3.6)?.toDouble()
        val blended = when {
            dopplerKmh != null && dopplerKmh >= GpsMath.STATIONARY_SPEED_KMH ->
                0.55 * rollingKmh + 0.45 * dopplerKmh
            else -> rollingKmh
        }
        val stationary = net < GpsMath.STATIONARY_DISPLACEMENT_M ||
            (accuracy != null && net < accuracyGate) ||
            blended < GpsMath.STATIONARY_SPEED_KMH ||
            netKmh < GpsMath.STATIONARY_SPEED_KMH
        if (stationary) {
            currentSpeedKmh = 0.0
            return false
        }
        currentSpeedKmh = blended.coerceAtLeast(0.0)
        lastMovementAtMs = max(nowMs, last.timestampMs)
        return true
    }
}
