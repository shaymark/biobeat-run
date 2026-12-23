package com.biobeat.run

import com.biobeat.run.domain.IntervalPhase
import com.biobeat.run.domain.LiveDistanceTracker
import com.biobeat.run.domain.RoutePoint
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GpsCurrentSpeedTest {
    private val startMs = 1_700_000_000_000L
    private val baseLat = 32.0853
    private val baseLon = 34.7818

    @Test
    fun walkingWithPocketAccuracyAndDopplerShowsLiveSpeedWhileDistanceAccrues() {
        val tracker = LiveDistanceTracker(workoutStartedAtMs = startMs)
        feedStraight(
            tracker = tracker,
            speedMps = 1.35f,
            accuracyMeters = 28f,
            phase = IntervalPhase.WALK,
            seconds = 16,
            reportSpeed = true,
        )
        assertTrue(tracker.walkDistanceMeters > 12.0, "walk distance ${tracker.walkDistanceMeters}")
        assertTrue(
            tracker.currentSpeedKmh in 3.0..7.0,
            "walking current speed ${tracker.currentSpeedKmh} km/h",
        )
    }

    @Test
    fun walkingWithoutInstantaneousSpeedStillShowsLiveSpeed() {
        val tracker = LiveDistanceTracker(workoutStartedAtMs = startMs)
        feedStraight(
            tracker = tracker,
            speedMps = 1.30f,
            accuracyMeters = 26f,
            phase = IntervalPhase.WALK,
            seconds = 16,
            reportSpeed = false,
        )
        assertTrue(tracker.walkDistanceMeters > 10.0, "walk distance ${tracker.walkDistanceMeters}")
        assertTrue(
            tracker.currentSpeedKmh in 2.8..7.0,
            "walking current speed without doppler ${tracker.currentSpeedKmh} km/h",
        )
    }

    @Test
    fun runningWithCoarseFusedAccuracyAndZeroReportedSpeedShowsLiveSpeed() {
        val tracker = LiveDistanceTracker(workoutStartedAtMs = startMs)
        feedStraight(
            tracker = tracker,
            speedMps = 3.05f,
            accuracyMeters = 38f,
            phase = IntervalPhase.RUN,
            seconds = 14,
            reportSpeed = true,
            reportedSpeedMps = 0f,
        )
        assertTrue(tracker.runDistanceMeters > 20.0, "run distance ${tracker.runDistanceMeters}")
        assertTrue(
            tracker.currentSpeedKmh in 7.0..14.0,
            "running current speed ${tracker.currentSpeedKmh} km/h",
        )
    }

    @Test
    fun runningWithMissingSpeedAndNoisyPocketFixesShowsLiveSpeed() {
        val tracker = LiveDistanceTracker(workoutStartedAtMs = startMs)
        val rng = Random(19)
        val speedMps = 3.0
        val dLat = speedMps / 111_320.0
        var lat = baseLat
        var t = startMs
        repeat(14) { i ->
            val noiseLat = (rng.nextDouble() - 0.5) * 0.00004
            val noiseLon = (rng.nextDouble() - 0.5) * 0.00004
            val accuracy = if (i % 2 == 0) 29f else 37f
            tracker.addPoint(
                RoutePoint(
                    lat = lat + noiseLat,
                    lon = baseLon + noiseLon,
                    phase = IntervalPhase.RUN,
                    timestampMs = t,
                    accuracyMeters = accuracy,
                    speedMps = null,
                ),
                receivedAtMs = t + 180,
            )
            tracker.tick(t)
            lat += dLat
            t += 1_000
        }
        assertTrue(tracker.runDistanceMeters > 20.0, "run distance ${tracker.runDistanceMeters}")
        assertTrue(
            tracker.currentSpeedKmh > 6.0,
            "noisy running current speed ${tracker.currentSpeedKmh} km/h",
        )
    }

    @Test
    fun infrequentFusedWalkingFixesWithoutSpeedStillShowLiveSpeed() {
        val tracker = LiveDistanceTracker(workoutStartedAtMs = startMs)
        val speedMps = 1.35
        val stepMs = 2_000L
        val dLat = (speedMps * (stepMs / 1000.0)) / 111_320.0
        var lat = baseLat
        var t = startMs
        repeat(10) {
            tracker.addPoint(
                RoutePoint(
                    lat = lat,
                    lon = baseLon,
                    phase = IntervalPhase.WALK,
                    timestampMs = t,
                    accuracyMeters = 27f,
                    speedMps = null,
                ),
                receivedAtMs = t + 400,
            )
            tracker.tick(t + 400)
            lat += dLat
            t += stepMs
        }
        assertTrue(tracker.walkDistanceMeters > 12.0, "walk distance ${tracker.walkDistanceMeters}")
        assertTrue(
            tracker.currentSpeedKmh in 2.8..7.0,
            "infrequent fused walking speed ${tracker.currentSpeedKmh} km/h",
        )
    }

    @Test
    fun delayedFusedFixesKeepLiveSpeedWhenWallClockTickFollows() {
        val tracker = LiveDistanceTracker(workoutStartedAtMs = startMs)
        val speedMps = 2.8f
        val dLat = speedMps / 111_320.0
        var lat = baseLat
        var t = startMs
        repeat(12) {
            val receivedAt = t + 8_000L
            tracker.addPoint(
                RoutePoint(
                    lat = lat,
                    lon = baseLon,
                    phase = IntervalPhase.RUN,
                    timestampMs = t,
                    accuracyMeters = 24f,
                    speedMps = speedMps,
                ),
                receivedAtMs = receivedAt,
            )
            tracker.tick(receivedAt)
            lat += dLat
            t += 1_000
        }
        assertTrue(tracker.totalDistanceMeters > 15.0, "distance ${tracker.totalDistanceMeters}")
        assertTrue(
            tracker.currentSpeedKmh > 6.0,
            "delayed fused current speed ${tracker.currentSpeedKmh} km/h",
        )
    }

    @Test
    fun coarseStationaryJitterStillReportsZeroSpeed() {
        val tracker = LiveDistanceTracker(workoutStartedAtMs = startMs)
        val rng = Random(7)
        repeat(20) { i ->
            val dLat = (rng.nextDouble() - 0.5) * 0.00008
            val dLon = (rng.nextDouble() - 0.5) * 0.00008
            val t = startMs + i * 1_000L
            tracker.addPoint(
                RoutePoint(
                    lat = baseLat + dLat,
                    lon = baseLon + dLon,
                    phase = IntervalPhase.WALK,
                    timestampMs = t,
                    accuracyMeters = 30f,
                    speedMps = 0.3f,
                ),
                receivedAtMs = t + 120,
            )
            tracker.tick(t)
            assertEquals(0.0, tracker.currentSpeedKmh, 0.001, "tick $i speed ${tracker.currentSpeedKmh}")
        }
        assertTrue(tracker.totalDistanceMeters < 8.0, "jitter distance ${tracker.totalDistanceMeters}")
    }

    private fun feedStraight(
        tracker: LiveDistanceTracker,
        speedMps: Float,
        accuracyMeters: Float,
        phase: IntervalPhase,
        seconds: Int,
        reportSpeed: Boolean,
        reportedSpeedMps: Float? = speedMps,
    ) {
        val dLat = speedMps / 111_320.0
        var lat = baseLat
        var t = startMs
        repeat(seconds) {
            tracker.addPoint(
                RoutePoint(
                    lat = lat,
                    lon = baseLon,
                    phase = phase,
                    timestampMs = t,
                    accuracyMeters = accuracyMeters,
                    speedMps = if (reportSpeed) reportedSpeedMps else null,
                ),
                receivedAtMs = t + 150,
            )
            tracker.tick(t)
            lat += dLat
            t += 1_000
        }
    }
}
