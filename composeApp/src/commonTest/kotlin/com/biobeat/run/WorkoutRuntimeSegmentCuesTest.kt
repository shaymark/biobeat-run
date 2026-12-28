package com.biobeat.run

import com.biobeat.run.domain.IntervalPhase
import com.biobeat.run.domain.WorkoutDefinition
import com.biobeat.run.platform.LocationListener
import com.biobeat.run.platform.LocationSource
import com.biobeat.run.platform.TimeProvider
import com.biobeat.run.platform.VoiceOutput
import com.biobeat.run.platform.WorkoutKeepAlive
import com.biobeat.run.workout.ActiveWorkoutCheckpoint
import com.biobeat.run.workout.ActiveWorkoutCheckpointStore
import com.biobeat.run.workout.SEGMENT_HALFWAY_VOICE
import com.biobeat.run.workout.WorkoutRuntime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WorkoutRuntimeSegmentCuesTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @AfterTest
    fun tearDown() {
        scope.cancel()
    }

    @Test
    fun halfwayAndCountdownFireOnEveryRunAndWalkSegment() {
        val clock = CueClock(1_000_000L)
        val voice = RecordingCueVoice()
        val runtime = runtime(clock, voice)
        runtime.start(fourByTwo(), outdoor = false, withWarmupCooldown = false)

        advance(runtime, clock, 120)
        assertEquals(1, voice.spoken.count { it == SEGMENT_HALFWAY_VOICE })
        assertFalse(voice.spoken.contains("Halfway there! Keep it up!"))

        advance(runtime, clock, 110) // elapsed 230, remaining 10 of first RUN
        assertEquals("10", voice.spoken.last())
        advance(runtime, clock, 9)
        assertEquals((10 downTo 1).map { it.toString() }, voice.countdownTail(10))

        advance(runtime, clock, 1) // walk starts
        assertTrue(voice.spoken.any { it.startsWith("Walk.") })

        advance(runtime, clock, 60) // walk midpoint: 240 + 60
        assertEquals(2, voice.spoken.count { it == SEGMENT_HALFWAY_VOICE })

        advance(runtime, clock, 50) // walk remaining 10
        advance(runtime, clock, 9)
        val walkCountdown = voice.spoken.takeLast(10)
        assertEquals((10 downTo 1).map { it.toString() }, walkCountdown)

        runtime.discard()
    }

    @Test
    fun repeatedSubSecondTicksAndPauseResumeDoNotDuplicateCues() {
        val clock = CueClock(2_000_000L)
        val voice = RecordingCueVoice()
        val runtime = runtime(clock, voice)
        runtime.start(fourByTwo(), outdoor = false, withWarmupCooldown = false)

        advance(runtime, clock, 120)
        clock.nowMs += 400
        runtime.onTimerTick()
        clock.nowMs += 400
        runtime.onTimerTick()
        assertEquals(1, voice.spoken.count { it == SEGMENT_HALFWAY_VOICE })

        runtime.pause()
        clock.nowMs += 5_000
        runtime.onTimerTick()
        runtime.resume()
        clock.nowMs += 1_000
        runtime.onTimerTick()
        assertEquals(1, voice.spoken.count { it == SEGMENT_HALFWAY_VOICE })

        advance(runtime, clock, 108) // 120 + 1 + 108 = 229, remaining 11
        advance(runtime, clock, 1)
        assertEquals("10", voice.spoken.last { it.toIntOrNull() != null })
        runtime.pause()
        runtime.resume()
        clock.nowMs += 200
        runtime.onTimerTick()
        assertEquals(1, voice.spoken.count { it == "10" })
        advance(runtime, clock, 1)
        assertEquals("9", voice.spoken.last { it.toIntOrNull() != null })

        runtime.discard()
    }

    @Test
    fun checkpointRestoreDoesNotReplayHalfwayOrCountdown() {
        val store = CueCheckpointStore()
        val clock = CueClock(3_000_000L)
        val voice1 = RecordingCueVoice()
        val runtime1 = runtime(clock, voice1, store)
        runtime1.start(fourByTwo(), outdoor = false, withWarmupCooldown = false)
        advance(runtime1, clock, 120)
        assertEquals(1, voice1.spoken.count { it == SEGMENT_HALFWAY_VOICE })
        runtime1.pause()

        val voice2 = RecordingCueVoice()
        val runtime2 = runtime(clock, voice2, store)
        assertTrue(runtime2.restoreIfNeeded())
        runtime2.resume()
        clock.nowMs += 1_000
        runtime2.onTimerTick()
        assertEquals(0, voice2.spoken.count { it == SEGMENT_HALFWAY_VOICE })

        runtime2.discard()

        val store2 = CueCheckpointStore()
        val clock2 = CueClock(4_000_000L)
        val voice3 = RecordingCueVoice()
        val runtime3 = runtime(clock2, voice3, store2)
        runtime3.start(fourByTwo(), outdoor = false, withWarmupCooldown = false)
        advance(runtime3, clock2, 232) // remaining 8, countdown 10/9/8 already spoken
        runtime3.pause()

        val voice4 = RecordingCueVoice()
        val runtime4 = runtime(clock2, voice4, store2)
        assertTrue(runtime4.restoreIfNeeded())
        runtime4.resume()
        clock2.nowMs += 1_000
        runtime4.onTimerTick()
        assertFalse(voice4.spoken.contains("10"))
        assertFalse(voice4.spoken.contains("9"))
        assertFalse(voice4.spoken.contains("8"))
        assertEquals("7", voice4.spoken.last { it.toIntOrNull() != null })
        runtime4.discard()
    }

    @Test
    fun workoutWideHalfwayAnnouncementIsReplacedByPerSegmentCues() {
        val clock = CueClock(5_000_000L)
        val voice = RecordingCueVoice()
        val runtime = runtime(clock, voice)
        runtime.start(fourByTwo(), outdoor = false, withWarmupCooldown = false)
        // Two 4-min runs + two 2-min walks = 12 min. Old cue fired at 6 min.
        advance(runtime, clock, 360)
        assertFalse(voice.spoken.contains("Halfway there! Keep it up!"))
        assertTrue(voice.spoken.count { it == SEGMENT_HALFWAY_VOICE } >= 2)
        runtime.discard()
    }

    private fun runtime(
        clock: CueClock,
        voice: RecordingCueVoice,
        store: ActiveWorkoutCheckpointStore = CueCheckpointStore(),
    ) = WorkoutRuntime(
        scope = scope,
        voice = voice,
        location = CueLocation(),
        clock = clock,
        keepAlive = CueKeepAlive(),
        checkpointStore = store,
    )

    private fun fourByTwo() = WorkoutDefinition(
        id = "segment-cues",
        titleHe = "אימון מקטעים",
        runMin = 4,
        walkMin = 2,
        repeats = 2,
        warmupMin = 0,
        cooldownMin = 0,
    )

    private fun advance(runtime: WorkoutRuntime, clock: CueClock, seconds: Int) {
        repeat(seconds) {
            clock.nowMs += 1_000
            runtime.onTimerTick()
        }
    }
}

private class CueClock(var nowMs: Long) : TimeProvider {
    override fun nowMs(): Long = nowMs
}

private class RecordingCueVoice : VoiceOutput {
    val spoken = mutableListOf<String>()
    override fun speak(text: String) {
        spoken += text
    }
    override fun speakNow(text: String) {
        spoken += text
    }
    override fun beep() = Unit
    override fun vibrate() = Unit
    override fun shutdown() = Unit

    fun countdownTail(count: Int): List<String> =
        spoken.filter { it.toIntOrNull() != null }.takeLast(count)
}

private class CueLocation : LocationSource {
    override fun start(phaseProvider: () -> IntervalPhase, listener: LocationListener) = Unit
    override fun stop() = Unit
}

private class CueKeepAlive : WorkoutKeepAlive {
    override fun start(status: String) = Unit
    override fun update(status: String) = Unit
    override fun stop() = Unit
}

private class CueCheckpointStore : ActiveWorkoutCheckpointStore {
    var saved: ActiveWorkoutCheckpoint? = null
    override fun load(): ActiveWorkoutCheckpoint? = saved
    override fun save(checkpoint: ActiveWorkoutCheckpoint) {
        saved = checkpoint
    }
    override fun clear() {
        saved = null
    }
}
