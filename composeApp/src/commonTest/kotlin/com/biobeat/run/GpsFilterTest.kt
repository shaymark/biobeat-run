package com.biobeat.run

import com.biobeat.run.domain.GpsMath
import com.biobeat.run.domain.IntervalPhase
import com.biobeat.run.domain.LiveDistanceTracker
import com.biobeat.run.domain.RoutePoint
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GpsFilterTest {
    private val startMs = 1_700_000_000_000L

    @Test
    fun rejectsPoorAccuracyFixes() {
        val tracker = LiveDistanceTracker(workoutStartedAtMs = startMs)
        assertFalse(
            tracker.addPoint(
                point(lat = 32.0853, lon = 34.7818, timestampMs = startMs, accuracyMeters = 40.1f),
                receivedAtMs = startMs,
            ),
        )
        assertFalse(
            tracker.addPoint(
                point(lat = 32.0853, lon = 34.7818, timestampMs = startMs + 500, accuracyMeters = 51f),
                receivedAtMs = startMs + 500,
            ),
        )
        assertFalse(
            tracker.addPoint(
                point(lat = 32.0853, lon = 34.7818, timestampMs = startMs + 1_000, accuracyMeters = 0f),
                receivedAtMs = startMs + 1_000,
            ),
        )
        assertFalse(
            tracker.addPoint(
                point(lat = 32.0853, lon = 34.7818, timestampMs = startMs + 2_000, accuracyMeters = -1f),
                receivedAtMs = startMs + 2_000,
            ),
        )
        assertFalse(
            tracker.addPoint(
                RoutePoint(32.0853, 34.7818, IntervalPhase.RUN, startMs + 3_000, accuracyMeters = null),
                receivedAtMs = startMs + 3_000,
            ),
        )
        assertTrue(tracker.route.isEmpty())
        assertEquals(0.0, tracker.totalDistanceMeters, 0.001)
    }

    @Test
    fun rejectsStalePreWorkoutFixes() {
        val tracker = LiveDistanceTracker(workoutStartedAtMs = startMs)
        assertFalse(
            tracker.addPoint(
                point(lat = 32.0700, lon = 34.7700, timestampMs = startMs - 30_000, accuracyMeters = 8f),
                receivedAtMs = startMs,
            ),
        )
        assertFalse(
            tracker.addPoint(
                point(lat = 32.0700, lon = 34.7700, timestampMs = startMs + 500, accuracyMeters = 8f),
                receivedAtMs = startMs + 35_000,
            ),
        )
        assertTrue(tracker.route.isEmpty())
        assertTrue(
            tracker.addPoint(
                point(lat = 32.0853, lon = 34.7818, timestampMs = startMs + 1_000, accuracyMeters = 7f),
                receivedAtMs = startMs + 1_200,
            ),
        )
        assertEquals(1, tracker.route.size)
        assertEquals(32.0853, tracker.route.first().lat)
    }

    @Test
    fun rejectsTeleportJumpsWithoutAddingDistanceOrRoutePoints() {
        val tracker = LiveDistanceTracker(workoutStartedAtMs = startMs)
        assertTrue(
            tracker.addPoint(
                point(lat = 32.0853, lon = 34.7818, timestampMs = startMs, accuracyMeters = 6f, speedMps = 3.0f),
                receivedAtMs = startMs,
            ),
        )
        val beforeDistance = tracker.totalDistanceMeters
        assertFalse(
            tracker.addPoint(
                point(lat = 32.0953, lon = 34.7818, timestampMs = startMs + 1_000, accuracyMeters = 6f),
                receivedAtMs = startMs + 1_000,
            ),
        )
        assertFalse(
            tracker.addPoint(
                point(lat = 32.0854, lon = 34.7818, timestampMs = startMs + 200, accuracyMeters = 6f),
                receivedAtMs = startMs + 200,
            ),
        )
        assertEquals(1, tracker.route.size)
        assertEquals(beforeDistance, tracker.totalDistanceMeters, 0.001)
        assertEquals(0.0, tracker.totalDistanceMeters, 0.001)
    }

    @Test
    fun acceptsNormalWalkingAndRunningFixes() {
        val tracker = LiveDistanceTracker(workoutStartedAtMs = startMs)
        var lat = 32.0853
        var t = startMs
        repeat(8) {
            assertTrue(
                tracker.addPoint(
                    point(lat = lat, lon = 34.7818, timestampMs = t, accuracyMeters = 6f, speedMps = 3.2f),
                    receivedAtMs = t + 200,
                ),
            )
            lat += 0.000029
            t += 1_000
        }
        var lon = 34.7818
        repeat(8) {
            assertTrue(
                tracker.addPoint(
                    point(
                        lat = lat,
                        lon = lon,
                        timestampMs = t,
                        accuracyMeters = 8f,
                        speedMps = 1.4f,
                        phase = IntervalPhase.WALK,
                    ),
                    receivedAtMs = t + 150,
                ),
            )
            lon += 0.000014
            t += 1_000
        }
        assertEquals(16, tracker.route.size)
        assertTrue(tracker.totalDistanceMeters > 20.0, "distance ${tracker.totalDistanceMeters}")
        assertTrue(GpsMath.isUsableAccuracy(12f))
        assertTrue(GpsMath.isUsableAccuracy(35f))
        assertTrue(GpsMath.isUsableAccuracy(40f))
        assertFalse(GpsMath.isUsableAccuracy(40.1f))
        assertFalse(GpsMath.isUsableAccuracy(51f))
    }

    @Test
    fun acceptsDelayedBackgroundFixesAfterWorkoutStart() {
        val tracker = LiveDistanceTracker(workoutStartedAtMs = startMs)
        assertTrue(
            tracker.addPoint(
                point(lat = 32.0853, lon = 34.7818, timestampMs = startMs + 1_000, accuracyMeters = 18f, speedMps = 2.8f),
                receivedAtMs = startMs + 21_000,
            ),
        )
        assertTrue(
            tracker.addPoint(
                point(lat = 32.085329, lon = 34.7818, timestampMs = startMs + 2_000, accuracyMeters = 22f, speedMps = 2.9f),
                receivedAtMs = startMs + 27_000,
            ),
        )
        assertEquals(2, tracker.route.size)
        assertFalse(
            tracker.addPoint(
                point(lat = 32.0700, lon = 34.7700, timestampMs = startMs - 5_000, accuracyMeters = 10f),
                receivedAtMs = startMs + 1_000,
            ),
        )
        assertEquals(2, tracker.route.size)
    }

    private fun point(
        lat: Double,
        lon: Double,
        timestampMs: Long,
        accuracyMeters: Float,
        speedMps: Float? = null,
        phase: IntervalPhase = IntervalPhase.RUN,
    ) = RoutePoint(
        lat = lat,
        lon = lon,
        phase = phase,
        timestampMs = timestampMs,
        accuracyMeters = accuracyMeters,
        speedMps = speedMps,
    )
}
