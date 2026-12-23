package com.biobeat.run

import com.biobeat.run.domain.IntervalPhase
import com.biobeat.run.domain.RoutePoint
import com.biobeat.run.domain.WorkoutDefinition
import com.biobeat.run.platform.LocationListener
import com.biobeat.run.platform.LocationSource
import com.biobeat.run.platform.TimeProvider
import com.biobeat.run.platform.VoiceOutput
import com.biobeat.run.platform.WorkoutKeepAlive
import com.biobeat.run.workout.ActiveWorkoutCheckpoint
import com.biobeat.run.workout.ActiveWorkoutCheckpointStore
import com.biobeat.run.workout.WorkoutRuntime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WorkoutCheckpointRestoreTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @AfterTest
    fun tearDown() {
        scope.cancel()
    }

    @Test
    fun restoresActiveWorkoutAfterProcessDeathAndCatchesUpWallClockTime() {
        val store = InMemoryCheckpointStore()
        val clock = TestClock(10_000_000L)
        val keepAlive1 = RecordingKeepAlive()

        // 1. User starts a workout and runs for 16 minutes.
        val runtime1 = WorkoutRuntime(
            scope = scope,
            voice = NoOpVoice(),
            location = NoOpLocation(),
            clock = clock,
            keepAlive = keepAlive1,
            checkpointStore = store,
        )
        val def = WorkoutDefinition(
            id = "run-16m",
            titleHe = "אימון 20 דקות",
            runMin = 10,
            walkMin = 10,
            repeats = 1,
            warmupMin = 0,
            cooldownMin = 0,
        )
        runtime1.start(def, outdoor = false, withWarmupCooldown = false)
        clock.nowMs += 16 * 60 * 1000L
        runtime1.onTimerTick()
        assertNotNull(store.saved, "Checkpoint must be saved while workout is running")
        assertEquals(960, store.saved!!.totalElapsedSec)
        assertEquals(IntervalPhase.WALK, store.saved!!.intervals[store.saved!!.currentIndex].phase)

        // 2. Simulate OS process kill (runtime1 gone; 15 seconds pass before OS restarts service/app).
        clock.nowMs += 15_000L
        val keepAlive2 = RecordingKeepAlive()
        val runtime2 = WorkoutRuntime(
            scope = scope,
            voice = NoOpVoice(),
            location = NoOpLocation(),
            clock = clock,
            keepAlive = keepAlive2,
            checkpointStore = store,
        )

        val restored = runtime2.restoreIfNeeded()
        assertTrue(restored, "Active workout must restore from checkpoint")
        val state = assertNotNull(runtime2.state.value)
        assertEquals(975, state.snapshot.totalElapsedSec)
        assertEquals(IntervalPhase.WALK, state.snapshot.phase)
        assertFalse(state.snapshot.paused)
        assertTrue(keepAlive2.startedStatuses.isNotEmpty(), "Foreground service must be updated with real details")
        assertTrue(keepAlive2.startedStatuses.last().contains("16:15"), "Notification status must include real elapsed time")

        // 3. Discarding clears checkpoint so a future restart does not resurrect the workout.
        runtime2.discard()
        assertNull(store.saved)
    }

    @Test
    fun restoreReturnsFalseWhenNoCheckpointExistsSoOrphanServiceStops() {
        val store = InMemoryCheckpointStore()
        val keepAlive = RecordingKeepAlive()
        val runtime = WorkoutRuntime(
            scope = scope,
            voice = NoOpVoice(),
            location = NoOpLocation(),
            clock = TestClock(1_000_000L),
            keepAlive = keepAlive,
            checkpointStore = store,
        )

        assertFalse(runtime.restoreIfNeeded())
        assertNull(runtime.state.value)
        assertTrue(keepAlive.startedStatuses.isEmpty())
    }

    @Test
    fun pausedWorkoutDoesNotAdvanceTimeWhileProcessWasDead() {
        val store = InMemoryCheckpointStore()
        val clock = TestClock(5_000_000L)
        val def = WorkoutDefinition(
            id = "pause-test",
            titleHe = "בדיקת השהיה",
            runMin = 5,
            walkMin = 5,
            repeats = 1,
            warmupMin = 0,
            cooldownMin = 0,
        )

        val runtime1 = WorkoutRuntime(
            scope = scope,
            voice = NoOpVoice(),
            location = NoOpLocation(),
            clock = clock,
            keepAlive = RecordingKeepAlive(),
            checkpointStore = store,
        )
        runtime1.start(def, outdoor = false, withWarmupCooldown = false)
        clock.nowMs += 60_000L
        runtime1.onTimerTick()
        runtime1.pause()

        // 5 minutes pass while paused & process killed.
        clock.nowMs += 300_000L
        val runtime2 = WorkoutRuntime(
            scope = scope,
            voice = NoOpVoice(),
            location = NoOpLocation(),
            clock = clock,
            keepAlive = RecordingKeepAlive(),
            checkpointStore = store,
        )
        assertTrue(runtime2.restoreIfNeeded())
        val state = assertNotNull(runtime2.state.value)
        assertTrue(state.snapshot.paused)
        assertEquals(60, state.snapshot.totalElapsedSec)
        runtime2.discard()
    }

    @Test
    fun restoreIfNeededKeepsSavedDistanceAndRouteAnchor() {
        val store = InMemoryCheckpointStore()
        val clock = TestClock(8_000_000L)
        val def = WorkoutDefinition(
            id = "gps-restore",
            titleHe = "שחזור מרחק",
            runMin = 10,
            walkMin = 10,
            repeats = 1,
            warmupMin = 0,
            cooldownMin = 0,
        )
        val route = listOf(
            RoutePoint(32.0853, 34.7818, IntervalPhase.RUN, 8_000_000L, accuracyMeters = 8f, speedMps = 3.0f),
            RoutePoint(32.0856, 34.7818, IntervalPhase.RUN, 8_001_000L, accuracyMeters = 8f, speedMps = 3.0f),
            RoutePoint(32.0859, 34.7818, IntervalPhase.RUN, 8_002_000L, accuracyMeters = 9f, speedMps = 3.1f),
        )
        store.save(
            ActiveWorkoutCheckpoint(
                definition = def,
                intervals = def.buildIntervals(false),
                currentIndex = 0,
                remainingSec = 590,
                elapsedInIntervalSec = 10,
                totalElapsedSec = 10,
                paused = true,
                completed = false,
                skippedWarmup = false,
                outdoor = true,
                startedAtMs = 8_000_000L,
                lastTickAtMs = 8_010_000L,
                totalDistanceMeters = 66.7,
                runDistanceMeters = 66.7,
                walkDistanceMeters = 0.0,
                runDurationSec = 10,
                walkDurationSec = 0,
                route = route,
                halfwaySpoken = false,
                lastSpokenPace = false,
                savedAtMs = 8_010_000L,
            ),
        )
        val runtime = WorkoutRuntime(
            scope = scope,
            voice = NoOpVoice(),
            location = NoOpLocation(),
            clock = clock,
            keepAlive = RecordingKeepAlive(),
            checkpointStore = store,
        )
        assertTrue(runtime.restoreIfNeeded())
        val state = assertNotNull(runtime.state.value)
        assertEquals(66.7, state.totalDistanceMeters, 0.01)
        assertEquals(66.7, state.runDistanceMeters, 0.01)
        assertEquals(0.0, state.walkDistanceMeters, 0.01)
        assertEquals(route, runtime.currentRoute())
        runtime.discard()
    }
}

private class InMemoryCheckpointStore : ActiveWorkoutCheckpointStore {
    var saved: ActiveWorkoutCheckpoint? = null
    override fun load(): ActiveWorkoutCheckpoint? = saved
    override fun save(checkpoint: ActiveWorkoutCheckpoint) { saved = checkpoint }
    override fun clear() { saved = null }
}

private class TestClock(var nowMs: Long) : TimeProvider {
    override fun nowMs(): Long = nowMs
}

private class NoOpVoice : VoiceOutput {
    override fun speak(text: String) = Unit
    override fun beep() = Unit
    override fun vibrate() = Unit
    override fun shutdown() = Unit
}

private class NoOpLocation : LocationSource {
    override fun start(phaseProvider: () -> IntervalPhase, listener: LocationListener) = Unit
    override fun stop() = Unit
}

private class RecordingKeepAlive : WorkoutKeepAlive {
    val startedStatuses = mutableListOf<String>()
    override fun start(status: String) { startedStatuses += status }
    override fun update(status: String) = Unit
    override fun stop() = Unit
}
