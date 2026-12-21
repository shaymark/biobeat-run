package com.biobeat.run

import com.biobeat.run.domain.IntervalPhase
import com.biobeat.run.domain.WorkoutDefinition
import com.biobeat.run.platform.LocationListener
import com.biobeat.run.platform.LocationSource
import com.biobeat.run.platform.TimeProvider
import com.biobeat.run.platform.VoiceOutput
import com.biobeat.run.platform.WorkoutKeepAlive
import com.biobeat.run.workout.AppWorkoutHolder
import com.biobeat.run.workout.WorkoutRuntime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class WorkoutRuntimeBackgroundTest {
    private val clock = FakeClock(nowMs = 1_000_000L)
    private val voice = FakeVoice()
    private val location = FakeLocation()
    private val keepAlive = FakeKeepAlive()
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @AfterTest
    fun tearDown() {
        AppWorkoutHolder.resetForTest()
        appScope.cancel()
    }

    @Test
    fun appLevelRuntimeRetainsActiveWorkoutAcrossUiDetachAndReattach() {
        val runtime = newRuntime()
        AppWorkoutHolder.replaceForTest(runtime)
        runtime.start(shortIntervals(), outdoor = false, withWarmupCooldown = false)
        clock.nowMs = 1_003_000L
        runtime.onTimerTick()

        val uiScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        uiScope.cancel()

        val reattached = AppWorkoutHolder.runtime
        assertSame(runtime, reattached)
        val live = assertNotNull(reattached.state.value)
        assertEquals(3, live.snapshot.totalElapsedSec)
        assertTrue(!live.finished)
        assertTrue(!live.snapshot.paused)
    }

    @Test
    fun clockDeltaCatchUpAdvancesElapsedAndIntervalPhaseWithoutCountingPausedTime() {
        val runtime = newRuntime()
        runtime.start(shortIntervals(), outdoor = false, withWarmupCooldown = false)

        clock.nowMs = 1_005_000L
        runtime.onTimerTick()
        val afterCatchUp = assertNotNull(runtime.state.value)
        assertEquals(5, afterCatchUp.snapshot.totalElapsedSec)
        assertEquals(IntervalPhase.RUN, afterCatchUp.snapshot.phase)
        assertEquals(55, afterCatchUp.snapshot.remainingSec)

        runtime.pause()
        clock.nowMs = 1_015_000L
        runtime.onTimerTick()
        val paused = assertNotNull(runtime.state.value)
        assertTrue(paused.snapshot.paused)
        assertEquals(5, paused.snapshot.totalElapsedSec)
        assertEquals(55, paused.snapshot.remainingSec)

        runtime.resume()
        clock.nowMs = 1_017_000L
        runtime.onTimerTick()
        val resumed = assertNotNull(runtime.state.value)
        assertEquals(7, resumed.snapshot.totalElapsedSec)
        assertEquals(53, resumed.snapshot.remainingSec)

        clock.nowMs = 1_075_000L
        runtime.onTimerTick()
        val afterPhaseChange = assertNotNull(runtime.state.value)
        assertEquals(65, afterPhaseChange.snapshot.totalElapsedSec)
        assertEquals(IntervalPhase.WALK, afterPhaseChange.snapshot.phase)
        runtime.discard()
    }

    private fun newRuntime(): WorkoutRuntime = WorkoutRuntime(
        scope = appScope,
        voice = voice,
        location = location,
        clock = clock,
        keepAlive = keepAlive,
    )

    private fun shortIntervals(): WorkoutDefinition = WorkoutDefinition(
        id = "bg-test",
        titleHe = "בדיקת רקע",
        runMin = 1,
        walkMin = 1,
        repeats = 1,
        warmupMin = 0,
        cooldownMin = 0,
    )
}

private class FakeClock(var nowMs: Long) : TimeProvider {
    override fun nowMs(): Long = nowMs
}

private class FakeVoice : VoiceOutput {
    override fun speak(text: String) = Unit
    override fun beep() = Unit
    override fun vibrate() = Unit
    override fun shutdown() = Unit
}

private class FakeLocation : LocationSource {
    override fun start(phaseProvider: () -> IntervalPhase, listener: LocationListener) = Unit
    override fun stop() = Unit
}

private class FakeKeepAlive : WorkoutKeepAlive {
    override fun start(status: String) = Unit
    override fun update(status: String) = Unit
    override fun stop() = Unit
}
