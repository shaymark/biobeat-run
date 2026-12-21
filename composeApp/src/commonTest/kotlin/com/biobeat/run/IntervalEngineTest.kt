package com.biobeat.run

import com.biobeat.run.domain.IntervalEngine
import com.biobeat.run.domain.IntervalPhase
import com.biobeat.run.domain.TrainingPlan
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class IntervalEngineTest {
    @Test
    fun warmupThenRunWalkRepeatsThenCooldownThenComplete() {
        val intervals = TrainingPlan.workout("w1d1")!!.buildIntervals(true)
        val engine = IntervalEngine(intervals)
        assertEquals(IntervalPhase.WARMUP, engine.snapshot().phase)
        engine.tick(300)
        assertEquals(IntervalPhase.RUN, engine.snapshot().phase)
        assertEquals(1, engine.snapshot().current?.setIndex)
        engine.tick(120)
        assertEquals(IntervalPhase.WALK, engine.snapshot().phase)
        engine.tick(60)
        assertEquals(IntervalPhase.RUN, engine.snapshot().phase)
        assertEquals(2, engine.snapshot().current?.setIndex)
        // finish remaining run/walk pairs: 9 remaining after first pair started? we already completed set 1
        // remaining: 9 runs * 120 + 9 walks * 60 = 1620, then cooldown 300
        engine.tick(9 * 180)
        assertEquals(IntervalPhase.COOLDOWN, engine.snapshot().phase)
        engine.tick(300)
        assertTrue(engine.snapshot().completed)
    }

    @Test
    fun skipWarmupMovesToFirstRun() {
        val engine = IntervalEngine(TrainingPlan.workout("w2d1")!!.buildIntervals(true))
        engine.skip()
        assertEquals(IntervalPhase.RUN, engine.snapshot().phase)
        assertTrue(engine.snapshot().skippedWarmup)
    }

    @Test
    fun pauseDoesNotAdvance() {
        val engine = IntervalEngine(TrainingPlan.workout("w1d2")!!.buildIntervals(false))
        val remaining = engine.snapshot().remainingSec
        engine.pause()
        engine.tick(10)
        assertEquals(remaining, engine.snapshot().remainingSec)
        engine.resume()
        engine.tick(10)
        assertEquals(remaining - 10, engine.snapshot().remainingSec)
        assertFalse(engine.snapshot().paused)
    }

    @Test
    fun assessmentIsContinuousRun() {
        val intervals = TrainingPlan.workout("w5d1")!!.buildIntervals(false)
        assertEquals(1, intervals.size)
        assertEquals(IntervalPhase.RUN, intervals.first().phase)
        assertEquals(15 * 60, intervals.first().durationSec)
    }

    @Test
    fun freeRunDisplaysElapsedCountUpFromZero() {
        val engine = IntervalEngine(TrainingPlan.freeRun().buildIntervals())
        val start = engine.snapshot()
        assertTrue(start.isOpenEnded)
        assertEquals(0, start.displayTimerSec)
        assertEquals("00:00", start.displayTimerLabel)
        assertTrue(start.remainingSec > 12 * 3600, "sentinel remaining ${start.remainingSec}")
        assertTrue(start.displayTimerLabel != formatHugeCountdown(start.remainingSec))

        engine.tick(5)
        val afterFive = engine.snapshot()
        assertEquals(5, afterFive.totalElapsedSec)
        assertEquals(5, afterFive.displayTimerSec)
        assertEquals("00:05", afterFive.displayTimerLabel)
        assertTrue(afterFive.remainingSec > 12 * 3600)

        engine.tick(3600)
        val afterHour = engine.snapshot()
        assertEquals(3605, afterHour.displayTimerSec)
        assertEquals("1:00:05", afterHour.displayTimerLabel)
        assertFalse(afterHour.completed)
    }

    private fun formatHugeCountdown(remainingSec: Int): String {
        val h = remainingSec / 3600
        val m = (remainingSec % 3600) / 60
        val s = remainingSec % 60
        return "$h:${m.toString().padStart(2, '0')}:${s.toString().padStart(2, '0')}"
    }
}
