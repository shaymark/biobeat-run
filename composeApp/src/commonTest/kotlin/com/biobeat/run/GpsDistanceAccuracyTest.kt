package com.biobeat.run

import com.biobeat.run.domain.GpsMath
import com.biobeat.run.domain.IntervalPhase
import com.biobeat.run.domain.LiveDistanceTracker
import com.biobeat.run.domain.RoutePoint
import kotlin.math.abs
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class GpsDistanceAccuracyTest {
    private val startMs = 1_700_000_000_000L
    private val baseLat = 32.0853
    private val baseLon = 34.7818

    @Test
    fun slowWalkingWithNoisyOutdoorAccuracyKeepsPathDistance() {
        val tracker = LiveDistanceTracker(workoutStartedAtMs = startMs)
        val speedMps = 1.25f // 4.5 km/h
        val metersPerStep = speedMps * 1.0
        val dLat = metersPerStep / 111_320.0
        val rng = Random(21)
        var lat = baseLat
        var t = startMs
        var truePath = 0.0
        repeat(60) { i ->
            val noiseLat = (rng.nextDouble() - 0.5) * 0.000018 // ~1 m
            val noiseLon = (rng.nextDouble() - 0.5) * 0.000018
            val accuracy = if (i % 2 == 0) 18f else 25f
            assertTrue(
                tracker.addPoint(
                    RoutePoint(
                        lat = lat + noiseLat,
                        lon = baseLon + noiseLon,
                        phase = IntervalPhase.WALK,
                        timestampMs = t,
                        accuracyMeters = accuracy,
                        speedMps = speedMps,
                    ),
                    receivedAtMs = t + 250,
                ),
            )
            if (i > 0) truePath += metersPerStep
            lat += dLat
            t += 1_000
        }
        tracker.addPhaseSeconds(IntervalPhase.WALK, 60)
        assertTrue(
            tracker.walkDistanceMeters > truePath * 0.75,
            "walk ${tracker.walkDistanceMeters} vs true $truePath",
        )
        assertTrue(
            tracker.totalDistanceMeters > truePath * 0.75,
            "total ${tracker.totalDistanceMeters} vs true $truePath",
        )
        assertEquals(tracker.totalDistanceMeters, tracker.runDistanceMeters + tracker.walkDistanceMeters, 0.01)
        val walkKmh = tracker.walkStats().kmh
        assertTrue(walkKmh > 3.0, "avg walk $walkKmh km/h should not collapse toward 2.6")
    }

    @Test
    fun runningTurnsOutAndBackAndPausesDoNotDropMostDistance() {
        val tracker = LiveDistanceTracker(workoutStartedAtMs = startMs)
        var lat = baseLat
        var lon = baseLon
        var t = startMs
        var truePath = 0.0
        val runStepM = 3.0
        val dLat = runStepM / 111_320.0
        val dLon = runStepM / (111_320.0 * 0.848)

        fun add(phase: IntervalPhase, accuracy: Float, speed: Float) {
            assertTrue(
                tracker.addPoint(
                    RoutePoint(lat, lon, phase, t, accuracyMeters = accuracy, speedMps = speed),
                    receivedAtMs = t + 200,
                ),
            )
            t += 1_000
        }

        repeat(20) {
            add(IntervalPhase.RUN, 22f, 3.0f)
            lat += dLat
            truePath += runStepM
        }
        repeat(12) {
            add(IntervalPhase.RUN, 28f, 3.0f)
            lon += dLon
            truePath += runStepM
        }
        repeat(12) {
            add(IntervalPhase.RUN, 32f, 3.0f)
            lat -= dLat
            truePath += runStepM
        }
        val pauseLat = lat
        val pauseLon = lon
        val rng = Random(4)
        repeat(5) {
            lat = pauseLat + (rng.nextDouble() - 0.5) * 0.00002
            lon = pauseLon + (rng.nextDouble() - 0.5) * 0.00002
            add(IntervalPhase.RUN, 24f, 0.2f)
        }
        lat = pauseLat
        lon = pauseLon
        repeat(16) {
            add(IntervalPhase.WALK, 26f, 1.3f)
            lon -= dLon * 0.45
            truePath += runStepM * 0.45
        }

        tracker.addPhaseSeconds(IntervalPhase.RUN, 49)
        tracker.addPhaseSeconds(IntervalPhase.WALK, 16)
        assertTrue(
            tracker.totalDistanceMeters > truePath * 0.70,
            "kept ${tracker.totalDistanceMeters} of true path $truePath",
        )
        assertTrue(tracker.runDistanceMeters > truePath * 0.45, "run ${tracker.runDistanceMeters}")
        assertEquals(tracker.totalDistanceMeters, tracker.runDistanceMeters + tracker.walkDistanceMeters, 0.05)
        assertTrue(tracker.runStats().kmh > tracker.walkStats().kmh)
    }

    @Test
    fun restorePreservesDistanceAnchorAndContinuesFromLastRoutePoint() {
        val original = LiveDistanceTracker(workoutStartedAtMs = startMs)
        var lat = baseLat
        var t = startMs
        repeat(10) {
            original.addPoint(
                RoutePoint(lat, baseLon, IntervalPhase.RUN, t, accuracyMeters = 8f, speedMps = 3.1f),
                receivedAtMs = t + 100,
            )
            lat += 0.000028
            t += 1_000
        }
        val savedDistance = original.totalDistanceMeters
        assertTrue(savedDistance > 20.0)
        val last = original.route.last()
        assertEquals(last, original.distanceAnchorPoint)

        val restored = LiveDistanceTracker(workoutStartedAtMs = startMs)
        restored.restore(
            savedRoute = original.route,
            savedTotalDistanceMeters = original.totalDistanceMeters,
            savedRunDistanceMeters = original.runDistanceMeters,
            savedWalkDistanceMeters = original.walkDistanceMeters,
            savedRunDurationSec = 10,
            savedWalkDurationSec = 0,
        )
        assertEquals(savedDistance, restored.totalDistanceMeters, 0.001)
        assertEquals(last.lat, restored.distanceAnchorPoint!!.lat)
        assertEquals(last.lon, restored.distanceAnchorPoint!!.lon)
        assertEquals(last.timestampMs, restored.distanceAnchorPoint!!.timestampMs)

        restored.addPoint(
            RoutePoint(
                lat = last.lat + 0.000002,
                lon = last.lon,
                phase = IntervalPhase.RUN,
                timestampMs = last.timestampMs + 1_000,
                accuracyMeters = 8f,
                speedMps = 0.2f,
            ),
            receivedAtMs = last.timestampMs + 1_100,
        )
        assertEquals(savedDistance, restored.totalDistanceMeters, 0.4)

        val nextLat = last.lat + 0.000030
        restored.addPoint(
            RoutePoint(nextLat, last.lon, IntervalPhase.RUN, last.timestampMs + 2_000, accuracyMeters = 8f, speedMps = 3.1f),
            receivedAtMs = last.timestampMs + 2_100,
        )
        assertTrue(restored.totalDistanceMeters > savedDistance + 2.0)
        assertNotNull(restored.distanceAnchorPoint)
        assertEquals(nextLat, restored.distanceAnchorPoint!!.lat, 0.0000001)
    }

    @Test
    fun accumulateDoesNotDeadlockAfterALongBackgroundGap() {
        val route = listOf(
            RoutePoint(baseLat, baseLon, IntervalPhase.RUN, startMs, accuracyMeters = 8f),
            RoutePoint(baseLat + 0.00027, baseLon, IntervalPhase.RUN, startMs + 10_000, accuracyMeters = 8f),
            RoutePoint(baseLat + 0.00054, baseLon, IntervalPhase.RUN, startMs + 20_000, accuracyMeters = 10f),
            // Impossible teleport relative to the previous accepted point, after a long gap.
            RoutePoint(baseLat + 0.02000, baseLon, IntervalPhase.RUN, startMs + 40_000, accuracyMeters = 12f),
            RoutePoint(baseLat + 0.02027, baseLon, IntervalPhase.RUN, startMs + 50_000, accuracyMeters = 10f),
        )
        val breakdown = GpsMath.accumulate(route)
        assertTrue(breakdown.totalMeters > 50.0, "pre-gap distance ${breakdown.totalMeters}")
        assertTrue(breakdown.totalMeters < 120.0, "teleport hop must not be added: ${breakdown.totalMeters}")
        val afterRelock = GpsMath.haversineMeters(route[3].lat, route[3].lon, route[4].lat, route[4].lon)
        assertTrue(abs(breakdown.totalMeters - (60.0 + afterRelock)) < 8.0, "got ${breakdown.totalMeters}")
    }
}
