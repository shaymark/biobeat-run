package com.biobeat.run

import com.biobeat.run.domain.IntervalEngine
import com.biobeat.run.domain.IntervalPhase
import com.biobeat.run.domain.TrainingPlan
import com.biobeat.run.domain.WorkoutDefinition
import com.biobeat.run.platform.LocationListener
import com.biobeat.run.platform.LocationSource
import com.biobeat.run.platform.TimeProvider
import com.biobeat.run.platform.VoiceOutput
import com.biobeat.run.platform.WorkoutKeepAlive
import com.biobeat.run.workout.IndoorIntervalNotifier
import com.biobeat.run.workout.ScheduledIntervalCue
import com.biobeat.run.workout.WorkoutRuntime
import com.biobeat.run.workout.indoorIntervalTransitionCues
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class IndoorIntervalNotificationsTest {
    @Test
    fun startSchedulesUpcomingIntervalTransitionsAndCompletion() {
        val engine = IntervalEngine(shortIntervals().buildIntervals(false))
        val cues = indoorIntervalTransitionCues(engine.snapshot(), hebrew = false)

        assertEquals(2, cues.size)
        assertEquals(60, cues[0].fireAfterSec)
        assertEquals(IntervalPhase.WALK, cues[0].phase)
        assertEquals("Walk", cues[0].title)
        assertEquals(120, cues[1].fireAfterSec)
        assertTrue(cues[1].workoutComplete)
        assertEquals("Workout complete! Walk the Talk!", cues[1].body)
    }

    @Test
    fun pausedSnapshotProducesNoCuesSoPendingNotificationsCanBeCancelled() {
        val engine = IntervalEngine(shortIntervals().buildIntervals(false))
        engine.tick(10)
        engine.pause()
        assertTrue(indoorIntervalTransitionCues(engine.snapshot(), hebrew = true).isEmpty())
    }

    @Test
    fun resumeUsesRemainingOffsetsFromTheCurrentInterval() {
        val engine = IntervalEngine(shortIntervals().buildIntervals(false))
        engine.tick(10)
        engine.pause()
        engine.resume()
        val cues = indoorIntervalTransitionCues(engine.snapshot(), hebrew = true)

        assertEquals(2, cues.size)
        assertEquals(50, cues[0].fireAfterSec)
        assertEquals(IntervalPhase.WALK, cues[0].phase)
        assertEquals("הליכה", cues[0].title)
        assertEquals(110, cues[1].fireAfterSec)
        assertTrue(cues[1].workoutComplete)
        assertEquals("אימון הושלם! Walk the Talk!", cues[1].body)
    }

    @Test
    fun runtimeCancelsOnPauseAndReschedulesRemainingOffsetsOnResume() {
        val clock = IndoorFakeClock(1_000_000L)
        val notifier = RecordingNotifier()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val runtime = WorkoutRuntime(
            scope = scope,
            voice = IndoorFakeVoice(),
            location = IndoorFakeLocation(),
            clock = clock,
            keepAlive = IndoorFakeKeepAlive(),
            indoorNotifier = notifier,
        )
        try {
            runtime.start(shortIntervals(), outdoor = false, withWarmupCooldown = false)
            assertEquals(60, notifier.lastScheduled.first().fireAfterSec)

            clock.nowMs = 1_010_000L
            runtime.onTimerTick()
            runtime.pause()
            assertTrue(notifier.cancelled)
            assertTrue(notifier.lastScheduled.isEmpty())

            notifier.cancelled = false
            runtime.resume()
            assertEquals(50, notifier.lastScheduled.first().fireAfterSec)
            runtime.discard()
            assertTrue(notifier.cancelled)
        } finally {
            runtime.discard()
            scope.cancel()
        }
    }

    @Test
    fun freeRunHasNoIntervalTransitionNotifications() {
        val engine = IntervalEngine(TrainingPlan.freeRun().buildIntervals())
        assertTrue(engine.snapshot().isOpenEnded)
        assertTrue(indoorIntervalTransitionCues(engine.snapshot(), hebrew = false).isEmpty())
        engine.tick(30)
        assertTrue(indoorIntervalTransitionCues(engine.snapshot(), hebrew = true).isEmpty())
    }

    private fun shortIntervals(): WorkoutDefinition = WorkoutDefinition(
        id = "indoor-cues",
        titleHe = "אימון פנים",
        runMin = 1,
        walkMin = 1,
        repeats = 1,
        warmupMin = 0,
        cooldownMin = 0,
    )
}

private class IndoorFakeClock(var nowMs: Long) : TimeProvider {
    override fun nowMs(): Long = nowMs
}

private class IndoorFakeVoice : VoiceOutput {
    override fun speak(text: String) = Unit
    override fun beep() = Unit
    override fun vibrate() = Unit
    override fun shutdown() = Unit
}

private class IndoorFakeLocation : LocationSource {
    override fun start(phaseProvider: () -> IntervalPhase, listener: LocationListener) = Unit
    override fun stop() = Unit
}

private class IndoorFakeKeepAlive : WorkoutKeepAlive {
    override fun start(status: String) = Unit
    override fun update(status: String) = Unit
    override fun stop() = Unit
}

private class RecordingNotifier : IndoorIntervalNotifier {
    var lastScheduled: List<ScheduledIntervalCue> = emptyList()
    var cancelled: Boolean = false

    override fun schedule(transitions: List<ScheduledIntervalCue>) {
        lastScheduled = transitions
        cancelled = false
    }

    override fun cancel() {
        lastScheduled = emptyList()
        cancelled = true
    }
}
