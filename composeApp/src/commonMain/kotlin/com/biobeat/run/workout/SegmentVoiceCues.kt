package com.biobeat.run.workout

import com.biobeat.run.domain.IntervalPhase
import com.biobeat.run.domain.IntervalSnapshot
import kotlinx.serialization.Serializable

/** Spoken halfway cue for every RUN and WALK segment. Workout TTS stays English. */
const val SEGMENT_HALFWAY_VOICE = "You're halfway there, keep going!"

/** Countdown starts this many seconds before a RUN/WALK segment ends. */
const val SEGMENT_COUNTDOWN_START_SEC = 10

/**
 * Halfway is skipped when a segment is this short or shorter, so it cannot land
 * on the same second as the 10-second countdown (20s midpoint == remaining 10).
 */
const val SEGMENT_HALFWAY_MIN_DURATION_SEC = 21

@Serializable
data class SegmentCueState(
    val intervalIndex: Int = -1,
    val halfwaySpoken: Boolean = false,
    val lastCountdownSpoken: Int = 0,
)

data class SegmentCueResult(
    val halfway: Boolean = false,
    val countdown: Int? = null,
    val state: SegmentCueState,
)

fun isRunOrWalkPhase(phase: IntervalPhase): Boolean =
    phase == IntervalPhase.RUN || phase == IntervalPhase.WALK

fun segmentHalfwayElapsedSec(durationSec: Int): Int = durationSec / 2

/**
 * Highest remaining-second value that should be spoken for this duration.
 * Segments of 10s or less start from remaining (duration - 1) so the opening
 * second is reserved for the segment-start cue.
 */
fun countdownStartForDuration(durationSec: Int): Int {
    if (durationSec <= 1) return 0
    return minOf(SEGMENT_COUNTDOWN_START_SEC, durationSec - 1)
}

/**
 * Per-segment halfway + countdown tracker. Each cue fires at most once for a
 * given interval index, including across repeated ticks, pause/resume, and restore.
 */
class SegmentVoiceCues(
    initial: SegmentCueState = SegmentCueState(),
) {
    var state: SegmentCueState = initial
        private set

    fun reset() {
        state = SegmentCueState()
    }

    fun restore(saved: SegmentCueState) {
        state = saved
    }

    /**
     * After a silent restore or wall-clock catch-up, mark cues that already
     * passed so they are not replayed on the next live tick.
     */
    fun markPassedCues(snapshot: IntervalSnapshot) {
        val spec = snapshot.current
        if (spec == null || snapshot.completed || snapshot.isOpenEnded || !isRunOrWalkPhase(spec.phase)) {
            state = SegmentCueState(intervalIndex = snapshot.currentIndex)
            return
        }
        val duration = spec.durationSec
        val halfwayDue = duration >= SEGMENT_HALFWAY_MIN_DURATION_SEC &&
            snapshot.elapsedInIntervalSec >= segmentHalfwayElapsedSec(duration)
        val countdownStart = countdownStartForDuration(duration)
        val remaining = snapshot.remainingSec
        val lastCountdown = if (
            snapshot.elapsedInIntervalSec > 0 && remaining in 1..countdownStart
        ) {
            remaining
        } else {
            0
        }
        state = SegmentCueState(
            intervalIndex = snapshot.currentIndex,
            halfwaySpoken = halfwayDue || lastCountdown > 0,
            lastCountdownSpoken = lastCountdown,
        )
    }

    fun onTick(before: IntervalSnapshot, after: IntervalSnapshot): SegmentCueResult {
        if (after.completed || after.paused) {
            return SegmentCueResult(state = state)
        }
        val spec = after.current ?: return SegmentCueResult(state = state)
        if (after.currentIndex != state.intervalIndex) {
            state = SegmentCueState(intervalIndex = after.currentIndex)
        }
        if (after.isOpenEnded || !isRunOrWalkPhase(spec.phase) || after.elapsedInIntervalSec <= 0) {
            return SegmentCueResult(state = state)
        }

        val duration = spec.durationSec
        val remaining = after.remainingSec
        val countdownStart = countdownStartForDuration(duration)
        var halfway = false
        var countdown: Int? = null
        var next = state

        if (
            !next.halfwaySpoken &&
            duration >= SEGMENT_HALFWAY_MIN_DURATION_SEC &&
            after.elapsedInIntervalSec >= segmentHalfwayElapsedSec(duration) &&
            remaining > SEGMENT_COUNTDOWN_START_SEC
        ) {
            halfway = true
            next = next.copy(halfwaySpoken = true)
        }

        if (remaining in 1..countdownStart && remaining != next.lastCountdownSpoken) {
            countdown = remaining
            next = next.copy(
                lastCountdownSpoken = remaining,
                halfwaySpoken = true,
            )
        }

        state = next
        return SegmentCueResult(
            halfway = halfway && countdown == null,
            countdown = countdown,
            state = next,
        )
    }
}
