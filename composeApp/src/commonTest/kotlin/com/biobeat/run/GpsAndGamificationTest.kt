package com.biobeat.run

import com.biobeat.run.domain.CompletedWorkout
import com.biobeat.run.domain.Gamification
import com.biobeat.run.domain.GpsMath
import com.biobeat.run.domain.IntervalPhase
import com.biobeat.run.domain.LiveDistanceTracker
import com.biobeat.run.domain.PlanAdherence
import com.biobeat.run.domain.RoutePoint
import com.biobeat.run.domain.SpeedStats
import com.biobeat.run.domain.WorkoutKind
import com.biobeat.run.domain.formatFreeRunPace
import com.biobeat.run.domain.overallAverageKmh
import kotlin.math.abs
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GpsAndGamificationTest {
    @Test
    fun haversineTelAvivShortHop() {
        // ~111.2m per 0.001 degree latitude
        val meters = GpsMath.haversineMeters(32.0853, 34.7818, 32.0863, 34.7818)
        assertTrue(abs(meters - 111.2) < 2.0, "expected ~111m, got $meters")
    }

    @Test
    fun separateRunAndWalkDistanceAndSpeed() {
        val tracker = LiveDistanceTracker()
        // ~3.3 m/s running, then ~1.3 m/s walking — realistic local hops under 28 km/h
        var t = 0L
        var lat = 32.0853
        repeat(16) {
            tracker.addPoint(RoutePoint(lat, 34.7818, IntervalPhase.RUN, t, accuracyMeters = 6f, speedMps = 3.3f))
            lat += 0.000030
            t += 1000
        }
        var lon = 34.7818
        repeat(20) {
            tracker.addPoint(RoutePoint(lat, lon, IntervalPhase.WALK, t, accuracyMeters = 6f, speedMps = 1.4f))
            lon += 0.000014
            t += 1000
        }
        tracker.addPhaseSeconds(IntervalPhase.RUN, 60)
        tracker.addPhaseSeconds(IntervalPhase.WALK, 90)
        assertTrue(tracker.runDistanceMeters > 35, "run meters ${tracker.runDistanceMeters}")
        assertTrue(tracker.walkDistanceMeters > 20, "walk meters ${tracker.walkDistanceMeters}")
        val run = tracker.runStats()
        val walk = tracker.walkStats()
        assertTrue(run.kmh > walk.kmh)
        assertTrue(run.paceMinPerKm > 0)
        val stats = SpeedStats(1000.0, 360)
        assertEquals(10.0, stats.kmh, 0.01)
        assertEquals(6.0, stats.paceMinPerKm, 0.01)
    }

    @Test
    fun freeRunOverallAverageAndPaceHideEmptyWalkSplit() {
        assertEquals(0.0, overallAverageKmh(0.0, 0), 0.001)
        assertEquals(0.0, overallAverageKmh(120.0, 0), 0.001)
        assertEquals("--:--", formatFreeRunPace(0.0, 30))
        assertEquals("--:--", formatFreeRunPace(19.0, 60))
        assertEquals(10.0, overallAverageKmh(1000.0, 360), 0.01)
        assertEquals("6:00", formatFreeRunPace(1000.0, 360))
        assertEquals("5:00", formatFreeRunPace(2000.0, 600))
    }

    @Test
    fun stationaryGpsJitterStaysAtZeroSpeedAndDistance() {
        val tracker = LiveDistanceTracker()
        val rng = Random(7)
        val baseLat = 32.0853
        val baseLon = 34.7818
        repeat(20) { i ->
            val dLat = (rng.nextDouble() - 0.5) * 0.000036 // ~1–3 m noise
            val dLon = (rng.nextDouble() - 0.5) * 0.000036
            tracker.addPoint(
                RoutePoint(
                    lat = baseLat + dLat,
                    lon = baseLon + dLon,
                    phase = IntervalPhase.RUN,
                    timestampMs = i * 1000L,
                    accuracyMeters = 8f,
                    speedMps = 0.4f,
                ),
            )
            tracker.tick(i * 1000L)
            assertEquals(0.0, tracker.currentSpeedKmh, 0.001, "tick $i speed ${tracker.currentSpeedKmh}")
        }
        assertTrue(tracker.totalDistanceMeters < 0.5, "jitter distance ${tracker.totalDistanceMeters}")
        assertEquals(0.0, tracker.runDistanceMeters, 0.001)
        assertEquals(0.0, tracker.walkDistanceMeters, 0.001)
    }

    @Test
    fun runningThenStoppingReturnsToZeroWithinTwelveSeconds() {
        val tracker = LiveDistanceTracker()
        var lat = 32.0853
        var t = 0L
        repeat(12) {
            tracker.addPoint(
                RoutePoint(lat, 34.7818, IntervalPhase.RUN, t, accuracyMeters = 5f, speedMps = 3.2f),
            )
            lat += 0.000029
            t += 1000
        }
        assertTrue(tracker.currentSpeedKmh > 6.0, "expected running speed, got ${tracker.currentSpeedKmh}")
        assertTrue(tracker.totalDistanceMeters > 20.0)

        val stopLat = lat
        val rng = Random(11)
        repeat(7) { i ->
            val dLat = (rng.nextDouble() - 0.5) * 0.00003
            val dLon = (rng.nextDouble() - 0.5) * 0.00003
            tracker.addPoint(
                RoutePoint(
                    lat = stopLat + dLat,
                    lon = 34.7818 + dLon,
                    phase = IntervalPhase.RUN,
                    timestampMs = t,
                    accuracyMeters = 7f,
                    speedMps = 0.2f,
                ),
            )
            t += 1000
        }
        tracker.tick(t)
        assertEquals(0.0, tracker.currentSpeedKmh, 0.001, "speed after stop ${tracker.currentSpeedKmh}")

        val paused = LiveDistanceTracker()
        lat = 32.0853
        t = 0L
        repeat(10) {
            paused.addPoint(RoutePoint(lat, 34.7818, IntervalPhase.RUN, t, accuracyMeters = 5f, speedMps = 3.0f))
            lat += 0.000028
            t += 1000
        }
        assertTrue(paused.currentSpeedKmh > 5.0)
        paused.tick(t + 8_000L)
        assertTrue(paused.currentSpeedKmh > 5.0, "sparse gap should keep live speed, got ${paused.currentSpeedKmh}")
        paused.tick(t + 13_000L)
        assertEquals(0.0, paused.currentSpeedKmh, 0.001)
    }

    @Test
    fun rejectsPoorAccuracyAndImpossibleJumps() {
        val tracker = LiveDistanceTracker()
        tracker.addPoint(RoutePoint(32.0853, 34.7818, IntervalPhase.RUN, 0, accuracyMeters = 6f))
        assertTrue(!tracker.addPoint(RoutePoint(32.0853, 34.7818, IntervalPhase.RUN, 1000, accuracyMeters = 41f)))
        assertTrue(!tracker.addPoint(RoutePoint(32.0863, 34.7818, IntervalPhase.RUN, 2000, accuracyMeters = 6f)))
        assertEquals(1, tracker.route.size)
        assertEquals(0.0, tracker.totalDistanceMeters, 0.001)
    }

    @Test
    fun planAdherenceAndBadges() {
        val workouts = listOf(
            sample("w1d1", outdoor = true, meters = 4000.0, day = 1),
            sample("w1d2", outdoor = true, meters = 4000.0, day = 2),
            sample("w1d3", outdoor = false, meters = 3000.0, day = 3),
        )
        assertEquals(3, PlanAdherence.planWorkoutsCompleted(workouts))
        assertEquals(23, PlanAdherence.planAdherencePct(workouts))
        val unlocked = Gamification.unlock(workouts, customWorkoutCount = 1, kudosGiven = 1)
        assertTrue("first_workout" in unlocked)
        assertTrue("first_week" in unlocked)
        assertTrue("perfect_week" in unlocked)
        assertTrue("outdoor" in unlocked)
        assertTrue("km_10" in unlocked)
        assertTrue("creator" in unlocked)
        assertTrue("kudos" in unlocked)
        assertTrue("streak_3" in unlocked)
    }

    private fun sample(id: String, outdoor: Boolean, meters: Double, day: Int) = CompletedWorkout(
        id = id,
        definitionId = id,
        titleHe = id,
        kind = WorkoutKind.PLAN,
        startedAtMs = day * 86_400_000L,
        endedAtMs = day * 86_400_000L + 1_800_000L,
        durationSec = 1800,
        totalDistanceMeters = meters,
        runDistanceMeters = meters * 0.7,
        walkDistanceMeters = meters * 0.3,
        runDurationSec = 1200,
        walkDurationSec = 600,
        outdoor = outdoor,
        week = 1,
        day = day,
    )
}
