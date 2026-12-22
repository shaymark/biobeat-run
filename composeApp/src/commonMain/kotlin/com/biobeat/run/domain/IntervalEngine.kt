package com.biobeat.run.domain

data class IntervalSnapshot(
    val intervals: List<IntervalSpec>,
    val currentIndex: Int,
    val remainingSec: Int,
    val elapsedInIntervalSec: Int,
    val totalElapsedSec: Int,
    val paused: Boolean,
    val completed: Boolean,
    val skippedWarmup: Boolean,
) {
    val current: IntervalSpec? get() = intervals.getOrNull(currentIndex)
    val next: IntervalSpec? get() = intervals.getOrNull(currentIndex + 1)
    val phase: IntervalPhase get() = current?.phase ?: IntervalPhase.COOLDOWN
    val isOpenEnded: Boolean
        get() = current?.isOpenEnded() == true || phase == IntervalPhase.FREE_RUN
    val displayTimerSec: Int
        get() = if (isOpenEnded) totalElapsedSec else remainingSec
    val displayTimerLabel: String
        get() = formatDuration(displayTimerSec)
    val setLabel: String?
        get() {
            val spec = current ?: return null
            val set = spec.setIndex ?: return null
            val total = spec.totalSets ?: return null
            return "סט $set מתוך $total"
        }

    fun setLabel(hebrew: Boolean): String? {
        val spec = current ?: return null
        val set = spec.setIndex ?: return null
        val total = spec.totalSets ?: return null
        return if (hebrew) "סט $set מתוך $total" else "Set $set of $total"
    }
}

class IntervalEngine(
    intervals: List<IntervalSpec>,
) {
    private val timeline = intervals.ifEmpty {
        listOf(IntervalSpec(IntervalPhase.FREE_RUN, Int.MAX_VALUE / 4))
    }
    private var index = 0
    private var remaining = timeline.first().durationSec
    private var elapsedInInterval = 0
    private var totalElapsed = 0
    private var paused = false
    private var completed = false
    private var skippedWarmup = false

    fun snapshot(): IntervalSnapshot = IntervalSnapshot(
        intervals = timeline,
        currentIndex = index,
        remainingSec = remaining.coerceAtLeast(0),
        elapsedInIntervalSec = elapsedInInterval,
        totalElapsedSec = totalElapsed,
        paused = paused,
        completed = completed,
        skippedWarmup = skippedWarmup,
    )

    fun pause() {
        paused = true
    }

    fun resume() {
        if (!completed) paused = false
    }

    fun tick(seconds: Int = 1): IntervalSnapshot {
        if (paused || completed || seconds <= 0) return snapshot()
        var left = seconds
        while (left > 0 && !completed) {
            val step = minOf(left, remaining)
            remaining -= step
            elapsedInInterval += step
            totalElapsed += step
            left -= step
            if (remaining <= 0) {
                advance()
            }
        }
        return snapshot()
    }

    fun skip(): IntervalSnapshot {
        if (completed) return snapshot()
        if (currentPhase() == IntervalPhase.WARMUP) skippedWarmup = true
        val leftover = remaining
        remaining = 0
        elapsedInInterval += leftover
        // Skipping does not count leftover as elapsed training time beyond what already ran.
        elapsedInInterval -= leftover
        advance()
        return snapshot()
    }

    fun restore(
        currentIndex: Int,
        remainingSec: Int,
        elapsedInIntervalSec: Int,
        totalElapsedSec: Int,
        paused: Boolean,
        completed: Boolean,
        skippedWarmup: Boolean,
    ) {
        this.index = currentIndex.coerceIn(0, timeline.lastIndex)
        this.remaining = remainingSec.coerceAtLeast(0)
        this.elapsedInInterval = elapsedInIntervalSec.coerceAtLeast(0)
        this.totalElapsed = totalElapsedSec.coerceAtLeast(0)
        this.paused = paused
        this.completed = completed
        this.skippedWarmup = skippedWarmup
    }

    fun finish(): IntervalSnapshot {
        completed = true
        paused = true
        remaining = 0
        return snapshot()
    }

    private fun currentPhase(): IntervalPhase = timeline.getOrNull(index)?.phase ?: IntervalPhase.COOLDOWN

    private fun advance() {
        if (index >= timeline.lastIndex) {
            completed = true
            paused = true
            remaining = 0
            return
        }
        index += 1
        remaining = timeline[index].durationSec
        elapsedInInterval = 0
        if (timeline[index].phase == IntervalPhase.FREE_RUN) {
            remaining = timeline[index].durationSec
        }
    }
}
