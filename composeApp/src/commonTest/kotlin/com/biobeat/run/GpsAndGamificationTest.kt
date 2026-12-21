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
import kotlin.math.abs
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
        tracker.addPoint(RoutePoint(32.0853, 34.7818, IntervalPhase.RUN, 0))
        tracker.addPoint(RoutePoint(32.0857, 34.7818, IntervalPhase.RUN, 1000))
        tracker.addPoint(RoutePoint(32.0861, 34.7818, IntervalPhase.RUN, 2000))
        tracker.addPoint(RoutePoint(32.0861, 34.7822, IntervalPhase.WALK, 3000))
        tracker.addPoint(RoutePoint(32.0861, 34.7826, IntervalPhase.WALK, 4000))
        tracker.addPhaseSeconds(IntervalPhase.RUN, 60)
        tracker.addPhaseSeconds(IntervalPhase.WALK, 90)
        assertTrue(tracker.runDistanceMeters > 70)
        assertTrue(tracker.walkDistanceMeters > 50)
        val run = tracker.runStats()
        val walk = tracker.walkStats()
        assertTrue(run.kmh > walk.kmh)
        assertTrue(run.paceMinPerKm > 0)
        val stats = SpeedStats(1000.0, 360)
        assertEquals(10.0, stats.kmh, 0.01)
        assertEquals(6.0, stats.paceMinPerKm, 0.01)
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
