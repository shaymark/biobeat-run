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
    fun sparseWalkingFixesEightToTwelveSecondsApartKeepLiveSpeedWithDoppler() {
        assertSparseMovingSpeed(
            speedMps = 1.35f,
            accuracyMeters = 27f,
            phase = IntervalPhase.WALK,
            stepMs = 8_000L,
            reportSpeed = true,
            minKmh = 2.8,
            maxKmh = 7.0,
        )
        assertSparseMovingSpeed(
            speedMps = 1.35f,
            accuracyMeters = 28f,
            phase = IntervalPhase.WALK,
            stepMs = 12_000L,
            reportSpeed = true,
            minKmh = 2.8,
            maxKmh = 7.0,
        )
    }

    @Test
    fun sparseWalkingFixesWithoutDopplerKeepLiveSpeed() {
        assertSparseMovingSpeed(
            speedMps = 1.30f,
            accuracyMeters = 26f,
            phase = IntervalPhase.WALK,
            stepMs = 10_000L,
            reportSpeed = false,
            minKmh = 2.6,
            maxKmh = 7.0,
        )
    }

    @Test
    fun sparseRunningFixesEightToTwelveSecondsApartKeepLiveSpeedWithAndWithoutDoppler() {
        assertSparseMovingSpeed(
            speedMps = 3.05f,
            accuracyMeters = 24f,
            phase = IntervalPhase.RUN,
            stepMs = 8_000L,
            reportSpeed = true,
            minKmh = 7.0,
            maxKmh = 14.0,
        )
        assertSparseMovingSpeed(
            speedMps = 3.00f,
            accuracyMeters = 30f,
            phase = IntervalPhase.RUN,
            stepMs = 12_000L,
            reportSpeed = false,
            minKmh = 6.5,
            maxKmh = 14.0,
        )
    }

    @Test
    fun sparseMovingFixesDoNotFlashZeroBetweenTenSecondGaps() {
        val tracker = LiveDistanceTracker(workoutStartedAtMs = startMs)
        val speedMps = 1.35
        val stepMs = 10_000L
        val dLat = (speedMps * (stepMs / 1000.0)) / 111_320.0
        var lat = baseLat
        var t = startMs
        repeat(5) { index ->
            tracker.addPoint(
                RoutePoint(
                    lat = lat,
                    lon = baseLon,
                    phase = IntervalPhase.WALK,
                    timestampMs = t,
                    accuracyMeters = 27f,
                    speedMps = null,
                    provider = "gps",
                ),
                receivedAtMs = t + 200,
            )
            if (index > 0) {
                tracker.tick(t + 200)
                assertTrue(
                    tracker.currentSpeedKmh > 2.5,
                    "speed after sparse fix $index: ${tracker.currentSpeedKmh}",
                )
                tracker.tick(t + 9_000L)
                assertTrue(
                    tracker.currentSpeedKmh > 2.5,
                    "speed held across 9s gap after fix $index: ${tracker.currentSpeedKmh}",
                )
            }
            lat += dLat
            t += stepMs
        }
    }

    @Test
    fun diagnosticCountersTrackOkAccStaleAndJump() {
        val tracker = LiveDistanceTracker(workoutStartedAtMs = startMs)
        assertEquals("none", tracker.lastRejectReason)
        assertEquals(0, tracker.acceptedCount)
        assertEquals(0, tracker.rejectedCount)

        assertTrue(
            tracker.addPoint(
                RoutePoint(
                    lat = baseLat,
                    lon = baseLon,
                    phase = IntervalPhase.RUN,
                    timestampMs = startMs,
                    accuracyMeters = 8f,
                    speedMps = 3.1f,
                    provider = "gps",
                ),
                receivedAtMs = startMs + 100,
            ),
        )
        assertEquals("ok", tracker.lastRejectReason)
        assertEquals(1, tracker.acceptedCount)
        assertEquals(8f, tracker.lastAccuracyMeters)
        assertEquals(3.1f, tracker.lastRawSpeedMps)

        assertTrue(
            !tracker.addPoint(
                RoutePoint(baseLat, baseLon, IntervalPhase.RUN, startMs + 1_000, accuracyMeters = 48f, speedMps = 3.0f),
                receivedAtMs = startMs + 1_100,
            ),
        )
        assertEquals("acc", tracker.lastRejectReason)
        assertEquals(1, tracker.rejectedCount)

        assertTrue(
            !tracker.addPoint(
                RoutePoint(baseLat, baseLon, IntervalPhase.RUN, startMs - 40_000, accuracyMeters = 8f),
                receivedAtMs = startMs + 1_200,
            ),
        )
        assertEquals("stale", tracker.lastRejectReason)
        assertEquals(2, tracker.rejectedCount)

        assertTrue(
            !tracker.addPoint(
                RoutePoint(baseLat + 0.02, baseLon, IntervalPhase.RUN, startMs + 2_000, accuracyMeters = 7f, speedMps = 3.0f),
                receivedAtMs = startMs + 2_100,
            ),
        )
        assertEquals("jump", tracker.lastRejectReason)
        assertEquals(3, tracker.rejectedCount)
        assertEquals(1, tracker.acceptedCount)
        assertEquals(2_000L, tracker.lastFixDtMs)

        val line = tracker.gpsDebugLine("gps", IntervalPhase.RUN)
        assertTrue(line.startsWith("GPS[gps]"), line)
        assertTrue(line.contains("ok:1"), line)
        assertTrue(line.contains("rej:3"), line)
        assertTrue(line.contains("last:jump"), line)
        assertTrue(line.contains("ph:R"), line)
        assertTrue(line.contains("lph:R"), line)
        assertTrue(line.contains("r:"), line)
        assertTrue(line.contains("w:"), line)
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

    private fun assertSparseMovingSpeed(
        speedMps: Float,
        accuracyMeters: Float,
        phase: IntervalPhase,
        stepMs: Long,
        reportSpeed: Boolean,
        minKmh: Double,
        maxKmh: Double,
    ) {
        val tracker = LiveDistanceTracker(workoutStartedAtMs = startMs)
        val dLat = (speedMps * (stepMs / 1000.0)) / 111_320.0
        var lat = baseLat
        var t = startMs
        repeat(6) {
            tracker.addPoint(
                RoutePoint(
                    lat = lat,
                    lon = baseLon,
                    phase = phase,
                    timestampMs = t,
                    accuracyMeters = accuracyMeters,
                    speedMps = if (reportSpeed) speedMps else null,
                    provider = "gps",
                ),
                receivedAtMs = t + 250,
            )
            tracker.tick(t + 250)
            lat += dLat
            t += stepMs
        }
        assertTrue(
            tracker.totalDistanceMeters > 10.0,
            "sparse distance ${tracker.totalDistanceMeters} step=${stepMs}ms",
        )
        assertTrue(
            tracker.currentSpeedKmh in minKmh..maxKmh,
            "sparse current speed ${tracker.currentSpeedKmh} km/h step=${stepMs}ms doppler=$reportSpeed",
        )
        tracker.tick(t - stepMs + 9_000L)
        assertTrue(
            tracker.currentSpeedKmh > minKmh * 0.8,
            "speed held 9s after last sparse fix: ${tracker.currentSpeedKmh}",
        )
    }
}
