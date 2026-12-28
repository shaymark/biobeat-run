package com.biobeat.run

import com.biobeat.run.domain.IntervalEngine
import com.biobeat.run.domain.IntervalPhase
import com.biobeat.run.domain.IntervalSpec
import com.biobeat.run.workout.SEGMENT_HALFWAY_VOICE
import com.biobeat.run.workout.SegmentVoiceCues
import com.biobeat.run.workout.countdownStartForDuration
import com.biobeat.run.workout.segmentHalfwayElapsedSec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SegmentVoiceCuesTest {
    @Test
    fun halfwayFiresAtMidpointOfRunAndWalk() {
        assertEquals(120, segmentHalfwayElapsedSec(240))
        val runCues = collectCues(
            listOf(IntervalSpec(IntervalPhase.RUN, 240)),
        )
        assertEquals(listOf(120), runCues.halfwayAtElapsed)
        val walkCues = collectCues(
            listOf(IntervalSpec(IntervalPhase.WALK, 240)),
        )
        assertEquals(listOf(120), walkCues.halfwayAtElapsed)
    }

    @Test
    fun countdownTenToOneFiresOnRunAndWalk() {
        val expected = (10 downTo 1).toList()
        val runCues = collectCues(listOf(IntervalSpec(IntervalPhase.RUN, 240)))
        assertEquals(expected, runCues.countdown)
        val walkCues = collectCues(listOf(IntervalSpec(IntervalPhase.WALK, 180)))
        assertEquals(expected, walkCues.countdown)
    }

    @Test
    fun consecutiveRunAndWalkSegmentsEachGetTheirOwnCues() {
        val cues = collectCues(
            listOf(
                IntervalSpec(IntervalPhase.RUN, 240),
                IntervalSpec(IntervalPhase.WALK, 120),
                IntervalSpec(IntervalPhase.RUN, 60),
            ),
        )
        assertEquals(listOf(120, 240 + 60, 360 + 30), cues.halfwayAtElapsed)
        assertEquals(
            (10 downTo 1).toList() + (10 downTo 1).toList() + (10 downTo 1).toList(),
            cues.countdown,
        )
        assertEquals(3, cues.halfwayAtElapsed.size)
        assertFalse(cues.spoken.contains("Halfway there! Keep it up!"))
    }

    @Test
    fun warmupAndCooldownDoNotGetHalfwayOrCountdown() {
        val cues = collectCues(
            listOf(
                IntervalSpec(IntervalPhase.WARMUP, 300),
                IntervalSpec(IntervalPhase.RUN, 60),
                IntervalSpec(IntervalPhase.COOLDOWN, 300),
            ),
        )
        assertEquals(listOf(300 + 30), cues.halfwayAtElapsed)
        assertEquals((10 downTo 1).toList(), cues.countdown)
    }

    @Test
    fun cuesFireAtMostOnceWhenTheSameTickIsEvaluatedTwice() {
        val engine = IntervalEngine(listOf(IntervalSpec(IntervalPhase.RUN, 240)))
        val tracker = SegmentVoiceCues()
        engine.tick(119)
        val before = engine.snapshot()
        val after = engine.tick(1)
        val first = tracker.onTick(before, after)
        val second = tracker.onTick(before, after)
        assertTrue(first.halfway)
        assertFalse(second.halfway)
        assertNull(second.countdown)

        engine.tick(109) // elapsed 229, remaining 11
        val beforeTen = engine.snapshot()
        val atTen = engine.tick(1)
        assertEquals(10, tracker.onTick(beforeTen, atTen).countdown)
        assertNull(tracker.onTick(beforeTen, atTen).countdown)
    }

    @Test
    fun restoreMarksPassedCuesSoTheyAreNotReplayed() {
        val engine = IntervalEngine(listOf(IntervalSpec(IntervalPhase.RUN, 240)))
        engine.tick(120)
        val tracker = SegmentVoiceCues()
        tracker.markPassedCues(engine.snapshot())
        val before = engine.snapshot()
        val after = engine.tick(1)
        val cue = tracker.onTick(before, after)
        assertFalse(cue.halfway)
        assertNull(cue.countdown)

        engine.tick(108) // elapsed 229, remaining 11
        tracker.markPassedCues(engine.snapshot())
        val beforeTen = engine.snapshot()
        val atTen = engine.tick(1)
        assertEquals(10, tracker.onTick(beforeTen, atTen).countdown)

        engine.restore(
            currentIndex = 0,
            remainingSec = 8,
            elapsedInIntervalSec = 232,
            totalElapsedSec = 232,
            paused = false,
            completed = false,
            skippedWarmup = false,
        )
        tracker.markPassedCues(engine.snapshot())
        val beforeSeven = engine.snapshot()
        val atSeven = engine.tick(1)
        assertEquals(7, tracker.onTick(beforeSeven, atSeven).countdown)
    }

    @Test
    fun shortSegmentsSkipHalfwayAndCountDownFromRemainingSeconds() {
        assertEquals(9, countdownStartForDuration(10))
        assertEquals(7, countdownStartForDuration(8))
        assertEquals(10, countdownStartForDuration(20))
        assertEquals(10, countdownStartForDuration(21))

        val twenty = collectCues(listOf(IntervalSpec(IntervalPhase.RUN, 20)))
        assertTrue(twenty.halfwayAtElapsed.isEmpty())
        assertEquals((10 downTo 1).toList(), twenty.countdown)

        val ten = collectCues(listOf(IntervalSpec(IntervalPhase.WALK, 10)))
        assertTrue(ten.halfwayAtElapsed.isEmpty())
        assertEquals((9 downTo 1).toList(), ten.countdown)

        val eight = collectCues(listOf(IntervalSpec(IntervalPhase.RUN, 8)))
        assertTrue(eight.halfwayAtElapsed.isEmpty())
        assertEquals((7 downTo 1).toList(), eight.countdown)

        val twentyOne = collectCues(listOf(IntervalSpec(IntervalPhase.WALK, 21)))
        assertEquals(listOf(10), twentyOne.halfwayAtElapsed)
        assertEquals((10 downTo 1).toList(), twentyOne.countdown)
    }

    @Test
    fun pauseDoesNotAdvanceCuesAndFreeRunHasNone() {
        val engine = IntervalEngine(listOf(IntervalSpec(IntervalPhase.RUN, 240)))
        val tracker = SegmentVoiceCues()
        engine.tick(120)
        tracker.markPassedCues(engine.snapshot())
        engine.pause()
        val pausedBefore = engine.snapshot()
        val pausedAfter = engine.tick(5)
        val pausedCue = tracker.onTick(pausedBefore, pausedAfter)
        assertFalse(pausedCue.halfway)
        assertNull(pausedCue.countdown)
        assertEquals(120, engine.snapshot().elapsedInIntervalSec)

        val free = collectCues(listOf(IntervalSpec(IntervalPhase.FREE_RUN, Int.MAX_VALUE / 4)), ticks = 30)
        assertTrue(free.halfwayAtElapsed.isEmpty())
        assertTrue(free.countdown.isEmpty())
    }

    @Test
    fun halfwayVoiceCopyIsTheEncouragingEnglishCue() {
        assertEquals("You're halfway there, keep going!", SEGMENT_HALFWAY_VOICE)
    }

    private fun collectCues(intervals: List<IntervalSpec>, ticks: Int? = null): CollectedCues {
        val engine = IntervalEngine(intervals)
        val tracker = SegmentVoiceCues()
        val halfwayAt = mutableListOf<Int>()
        val countdown = mutableListOf<Int>()
        val spoken = mutableListOf<String>()
        val total = ticks ?: intervals.sumOf { if (it.durationSec > 12 * 3600) 0 else it.durationSec }
        repeat(total) {
            val before = engine.snapshot()
            if (before.completed) return@repeat
            val after = engine.tick(1)
            val cue = tracker.onTick(before, after)
            if (cue.halfway) {
                halfwayAt += after.totalElapsedSec
                spoken += SEGMENT_HALFWAY_VOICE
            }
            cue.countdown?.let {
                countdown += it
                spoken += it.toString()
            }
        }
        return CollectedCues(halfwayAt, countdown, spoken)
    }

    private data class CollectedCues(
        val halfwayAtElapsed: List<Int>,
        val countdown: List<Int>,
        val spoken: List<String>,
    )
}
