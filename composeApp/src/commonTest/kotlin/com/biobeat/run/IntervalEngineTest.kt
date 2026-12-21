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
}
