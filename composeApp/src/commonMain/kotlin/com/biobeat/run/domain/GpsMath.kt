package com.biobeat.run.domain

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

object GpsMath {
    private const val EARTH_RADIUS_M = 6_371_000.0
    const val MAX_ACCURACY_METERS = 40f
    const val MAX_PLAUSIBLE_MPS = 12.0
    const val MAX_PLAUSIBLE_KMH = MAX_PLAUSIBLE_MPS * 3.6
    const val MAX_FIX_AGE_MS = 30_000L
    const val TINY_ELAPSED_MS = 400L
    const val TINY_ELAPSED_JUMP_M = 12.0
    const val WINDOW_MS = 6_000L
    const val WINDOW_KEEP_MS = 20_000L
    const val SPARSE_PAIR_KEEP_MS = 20_000L
    const val SPARSE_PAIR_MIN_MS = 6_000L
    const val STATIONARY_DISPLACEMENT_M = 6.0
    const val STATIONARY_SPEED_KMH = 1.2
    const val STALE_MOVEMENT_MS = 12_000L
    const val CONFIRMED_MOVEMENT_MPS = 0.55f
    const val CLEAR_DOPPLER_MPS = 0.85f
    const val MIN_HEADING_STRAIGHTNESS = 0.50
    const val BACKGROUND_GAP_MS = 15_000L
    const val JUMP_REANCHOR_STREAK = 3

    fun usableDopplerMps(speedMps: Float?): Float? {
        val speed = speedMps ?: return null
        return speed.takeIf { it > 0.05f }
    }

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

    /**
     * Minimum displacement from the last counted point before a hop is treated as real
     * movement rather than GPS jitter. Coarser outdoor fixes (25–40 m) use a stricter gate.
     */
    fun distanceAnchorThresholdMeters(accuracyMeters: Float?): Double {
        val accuracy = (accuracyMeters ?: 10f).toDouble().coerceAtLeast(1.0)
        return if (accuracy > 25.0) {
            max(8.0, min(accuracy * 0.50, 16.0))
        } else {
            max(4.0, min(accuracy * 0.45, 10.0))
        }
    }

    fun accumulate(route: List<RoutePoint>): DistanceBreakdown {
        if (route.size < 2) return DistanceBreakdown()
        var run = 0.0
        var walk = 0.0
        var total = 0.0
        var lastAccepted = route.first()
        for (i in 1 until route.size) {
            val next = route[i]
            val meters = haversineMeters(lastAccepted.lat, lastAccepted.lon, next.lat, next.lon)
            val dt = next.timestampMs - lastAccepted.timestampMs
            if (dt <= 0L) continue
            if (isImpossibleJump(meters, dt)) {
                // A short glitch hop is ignored and lastAccepted stays put so the next
                // plausible point can still connect. A long background gap that is still
                // an impossible jump is treated as a re-lock: re-anchor without adding
                // the teleport, so later real hops are not measured from a stale origin.
                if (dt >= BACKGROUND_GAP_MS) {
                    lastAccepted = next
                }
                continue
            }
            total += meters
            when (next.phase) {
                IntervalPhase.RUN, IntervalPhase.FREE_RUN -> run += meters
                IntervalPhase.WALK, IntervalPhase.WARMUP, IntervalPhase.COOLDOWN -> walk += meters
            }
            lastAccepted = next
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
    var acceptedCount: Int = 0
        private set
    var rejectedCount: Int = 0
        private set
    var lastAccuracyMeters: Float? = null
        private set
    var lastRawSpeedMps: Float? = null
        private set
    var lastFixDtMs: Long? = null
        private set
    var lastRejectReason: String = "none"
        private set
    var lastProvider: String? = null
        private set

    private var lastMovementAtMs: Long = 0L
    private var lastAcceptedReceivedAtMs: Long = 0L
    private var distanceAnchor: RoutePoint? = null
    private var rejectedJumpStreak: Int = 0
    private var lastRejectedJump: RoutePoint? = null

    val route: List<RoutePoint> get() = points.toList()
    internal val distanceAnchorPoint: RoutePoint? get() = distanceAnchor

    fun gpsDebugLine(providerFallback: String? = null, activePhase: IntervalPhase? = null): String {
        val provider = shortProvider(lastProvider ?: providerFallback)
        val acc = lastAccuracyMeters?.let { "${it.toInt()}m" } ?: "-"
        val dt = lastFixDtMs?.let { "${oneDecimal(it / 1000.0)}s" } ?: "-"
        val spd = lastRawSpeedMps?.let { oneDecimal(it.toDouble()) } ?: "-"
        val lastPhase = phaseCode(points.lastOrNull()?.phase)
        val runM = runDistanceMeters.toInt()
        val walkM = walkDistanceMeters.toInt()
        return "GPS[$provider] ok:$acceptedCount rej:$rejectedCount acc:$acc dt:$dt spd:$spd last:$lastRejectReason ph:${phaseCode(activePhase)} lph:$lastPhase r:${runM}m w:${walkM}m"
    }

    fun addPoint(point: RoutePoint, receivedAtMs: Long = point.timestampMs): Boolean {
        lastAccuracyMeters = point.accuracyMeters
        lastRawSpeedMps = point.speedMps
        point.provider?.takeIf { it.isNotBlank() }?.let { lastProvider = it }
        val last = points.lastOrNull()
        if (last != null) {
            lastFixDtMs = (point.timestampMs - last.timestampMs).takeIf { it >= 0L }
        }
        if (!GpsMath.isUsableAccuracy(point.accuracyMeters)) {
            rejectedCount += 1
            lastRejectReason = "acc"
            return false
        }
        if (GpsMath.isStaleFix(point.timestampMs, receivedAtMs, workoutStartedAtMs)) {
            rejectedCount += 1
            lastRejectReason = "stale"
            return false
        }
        if (last != null) {
            val dt = point.timestampMs - last.timestampMs
            val hop = GpsMath.haversineMeters(last.lat, last.lon, point.lat, point.lon)
            if (GpsMath.isImpossibleJump(hop, dt)) {
                return recoverFromRejectedJump(point, receivedAtMs)
            }
        }
        rejectedJumpStreak = 0
        lastRejectedJump = null
        acceptPoint(point, receivedAtMs = receivedAtMs)
        acceptedCount += 1
        lastRejectReason = "ok"
        return true
    }

    fun tick(nowMs: Long) {
        val lastGpsMs = window.lastOrNull()?.timestampMs
        if (lastGpsMs != null) {
            // Keep the live window on the GPS timeline so delayed fused timestamps are
            // not discarded just because the wall clock has moved on.
            trimWindow(lastGpsMs)
        }
        if (lastMovementAtMs == 0L || nowMs - lastMovementAtMs > GpsMath.STALE_MOVEMENT_MS) {
            currentSpeedKmh = 0.0
            return
        }
        recomputeSpeed(lastGpsMs ?: nowMs, lastAcceptedReceivedAtMs.takeIf { it > 0L } ?: nowMs)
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
        lastAcceptedReceivedAtMs = lastMovementAtMs
        distanceAnchor = savedRoute.lastOrNull()
        rejectedJumpStreak = 0
        lastRejectedJump = null
        lastProvider = savedRoute.lastOrNull()?.provider ?: lastProvider
        lastAccuracyMeters = savedRoute.lastOrNull()?.accuracyMeters
        lastRawSpeedMps = savedRoute.lastOrNull()?.speedMps
        acceptedCount = savedRoute.size
        lastRejectReason = if (savedRoute.isEmpty()) "none" else "ok"
    }

    fun runStats(): SpeedStats = SpeedStats(runDistanceMeters, runDurationSec)
    fun walkStats(): SpeedStats = SpeedStats(walkDistanceMeters, walkDurationSec)

    private fun recoverFromRejectedJump(point: RoutePoint, receivedAtMs: Long): Boolean {
        val previousRejected = lastRejectedJump
        val consistentCluster = if (previousRejected != null) {
            val clusterDt = point.timestampMs - previousRejected.timestampMs
            val clusterHop = GpsMath.haversineMeters(
                previousRejected.lat,
                previousRejected.lon,
                point.lat,
                point.lon,
            )
            clusterDt > 0L &&
                !GpsMath.isImpossibleJump(clusterHop, clusterDt) &&
                clusterHop <= 40.0
        } else {
            false
        }
        rejectedJumpStreak = if (consistentCluster) rejectedJumpStreak + 1 else 1
        lastRejectedJump = point

        // Keep a lone teleport off the route. After several clustered fixes at the new
        // location (typical GPS re-lock after a background gap), re-anchor without adding
        // the impossible hop so later real movement is not measured from a stale origin.
        if (rejectedJumpStreak >= GpsMath.JUMP_REANCHOR_STREAK) {
            acceptPoint(point, receivedAtMs = receivedAtMs, contributeDistance = false)
            rejectedJumpStreak = 0
            lastRejectedJump = null
            acceptedCount += 1
            lastRejectReason = "reanchor"
            return true
        }
        rejectedCount += 1
        lastRejectReason = "jump"
        return false
    }

    private fun acceptPoint(
        point: RoutePoint,
        receivedAtMs: Long,
        contributeDistance: Boolean = true,
    ) {
        points += point
        window.addLast(point)
        lastAcceptedReceivedAtMs = receivedAtMs
        trimWindow(point.timestampMs)
        recomputeSpeed(point.timestampMs, receivedAtMs)
        if (contributeDistance) {
            accumulateFromAnchor(point)
        } else {
            distanceAnchor = point
        }
    }

    private fun accumulateFromAnchor(point: RoutePoint) {
        val anchor = distanceAnchor
        if (anchor == null) {
            distanceAnchor = point
            return
        }
        val meters = GpsMath.haversineMeters(anchor.lat, anchor.lon, point.lat, point.lon)
        val dt = point.timestampMs - anchor.timestampMs
        if (dt <= 0L || meters <= 0.0) return
        if (GpsMath.isImpossibleJump(meters, dt)) return

        val accuracy = point.accuracyMeters ?: anchor.accuracyMeters
        val threshold = GpsMath.distanceAnchorThresholdMeters(accuracy)
        val doppler = GpsMath.usableDopplerMps(point.speedMps)
        val confirmedMovement = doppler != null && doppler >= GpsMath.CONFIRMED_MOVEMENT_MPS
        val displaced = meters >= threshold
        if (!confirmedMovement && !displaced) return

        totalDistanceMeters += meters
        when (point.phase) {
            IntervalPhase.RUN, IntervalPhase.FREE_RUN -> runDistanceMeters += meters
            else -> walkDistanceMeters += meters
        }
        distanceAnchor = point
    }

    private fun trimWindow(nowMs: Long) {
        // Keep at least the last two accepted points while they still span a sparse
        // fused/GPS gap (up to 20 s) so live speed is not computed from a single fix.
        while (window.size > 2 && nowMs - window.first().timestampMs > GpsMath.WINDOW_KEEP_MS) {
            window.removeFirst()
        }
        while (window.size == 2 && nowMs - window.first().timestampMs > GpsMath.SPARSE_PAIR_KEEP_MS) {
            window.removeFirst()
        }
        while (window.size > 2 && nowMs - window.first().timestampMs > GpsMath.WINDOW_MS &&
            nowMs - window.elementAt(1).timestampMs >= GpsMath.WINDOW_MS - 1_000L
        ) {
            window.removeFirst()
        }
    }

    private fun recomputeSpeed(nowMs: Long, receivedAtMs: Long = nowMs): Boolean {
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
        val dopplerMps = GpsMath.usableDopplerMps(last.speedMps)
        val dopplerKmh = dopplerMps?.times(3.6)?.toDouble()
        val blended = when {
            dopplerKmh != null && dopplerKmh >= GpsMath.STATIONARY_SPEED_KMH ->
                0.55 * rollingKmh + 0.45 * dopplerKmh
            netKmh >= GpsMath.STATIONARY_SPEED_KMH ->
                0.65 * netKmh + 0.35 * rollingKmh
            else -> rollingKmh
        }
        val straightness = if (path > 0.5) (net / path).coerceIn(0.0, 1.0) else 0.0
        val dopplerMoving = dopplerMps != null && dopplerMps >= GpsMath.CONFIRMED_MOVEMENT_MPS
        val dopplerClearlyMoving = dopplerMps != null && dopplerMps >= GpsMath.CLEAR_DOPPLER_MPS
        val headingConsistent = window.size >= 3 &&
            durationMs >= 3_000L &&
            straightness >= GpsMath.MIN_HEADING_STRAIGHTNESS
        val displaced = net >= GpsMath.STATIONARY_DISPLACEMENT_M
        val beyondAccuracy = accuracy == null || net >= accuracyGate
        val movingByDoppler = dopplerClearlyMoving ||
            (dopplerMoving && (displaced || headingConsistent || net >= 3.0))
        val movingByPosition = displaced &&
            netKmh >= GpsMath.STATIONARY_SPEED_KMH &&
            (beyondAccuracy || headingConsistent)
        val sparsePair = window.size == 2 &&
            durationMs >= GpsMath.SPARSE_PAIR_MIN_MS &&
            durationMs <= GpsMath.SPARSE_PAIR_KEEP_MS
        val sparseAccuracyFloor = accuracy?.let { max(GpsMath.STATIONARY_DISPLACEMENT_M, it * 0.25) }
            ?: GpsMath.STATIONARY_DISPLACEMENT_M
        val movingBySparsePair = sparsePair &&
            displaced &&
            net >= sparseAccuracyFloor &&
            netKmh >= GpsMath.STATIONARY_SPEED_KMH
        val moving = blended >= GpsMath.STATIONARY_SPEED_KMH &&
            (movingByDoppler || movingByPosition || movingBySparsePair)
        if (!moving) {
            currentSpeedKmh = 0.0
            return false
        }
        val reported = when {
            dopplerClearlyMoving && netKmh < GpsMath.STATIONARY_SPEED_KMH -> dopplerKmh ?: blended
            else -> blended
        }
        currentSpeedKmh = reported.coerceAtLeast(0.0)
        lastMovementAtMs = max(receivedAtMs, max(nowMs, last.timestampMs))
        return true
    }

    private fun phaseCode(phase: IntervalPhase?): String = when (phase) {
        IntervalPhase.RUN -> "R"
        IntervalPhase.WALK -> "W"
        IntervalPhase.WARMUP -> "WU"
        IntervalPhase.COOLDOWN -> "CD"
        IntervalPhase.FREE_RUN -> "FR"
        null -> "-"
    }

    private fun shortProvider(raw: String?): String {
        val value = raw?.trim()?.lowercase().orEmpty()
        return when {
            value.isEmpty() -> "unk"
            value.contains("gps") -> "gps"
            value.contains("fused") -> "fused"
            value.contains("network") || value == "net" -> "net"
            else -> value.filter { it.isLetterOrDigit() }.take(8).ifBlank { "unk" }
        }
    }

    private fun oneDecimal(value: Double): String {
        val scaled = kotlin.math.round(value * 10.0).toLong()
        val sign = if (scaled < 0L) "-" else ""
        val abs = kotlin.math.abs(scaled)
        return "$sign${abs / 10}.${abs % 10}"
    }
}
