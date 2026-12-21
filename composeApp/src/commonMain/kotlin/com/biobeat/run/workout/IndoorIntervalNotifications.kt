package com.biobeat.run.workout

import com.biobeat.run.domain.IntervalPhase
import com.biobeat.run.domain.IntervalSnapshot
import com.biobeat.run.domain.phaseLabel
import com.biobeat.run.platform.cancelIndoorIntervalNotifications
import com.biobeat.run.platform.scheduleIndoorIntervalNotifications

const val INDOOR_INTERVAL_NOTIFICATION_PREFIX = "biobeat.indoor.interval."

data class ScheduledIntervalCue(
    val identifier: String,
    val fireAfterSec: Int,
    val title: String,
    val body: String,
    val phase: IntervalPhase? = null,
    val workoutComplete: Boolean = false,
)

interface IndoorIntervalNotifier {
    fun schedule(transitions: List<ScheduledIntervalCue>)
    fun cancel()
}

object PlatformIndoorIntervalNotifier : IndoorIntervalNotifier {
    override fun schedule(transitions: List<ScheduledIntervalCue>) {
        scheduleIndoorIntervalNotifications(transitions)
    }

    override fun cancel() {
        cancelIndoorIntervalNotifications()
    }
}

fun indoorIntervalTransitionCues(
    snapshot: IntervalSnapshot,
    hebrew: Boolean,
): List<ScheduledIntervalCue> {
    if (snapshot.completed || snapshot.paused || snapshot.isOpenEnded) return emptyList()
    val intervals = snapshot.intervals
    if (intervals.isEmpty() || snapshot.currentIndex !in intervals.indices) return emptyList()

    val cues = mutableListOf<ScheduledIntervalCue>()
    var fireAfterSec = snapshot.remainingSec.coerceAtLeast(1)
    var index = snapshot.currentIndex
    while (index <= intervals.lastIndex) {
        val next = intervals.getOrNull(index + 1)
        val identifier = "$INDOOR_INTERVAL_NOTIFICATION_PREFIX${cues.size}"
        if (next == null) {
            cues += ScheduledIntervalCue(
                identifier = identifier,
                fireAfterSec = fireAfterSec,
                title = if (hebrew) "Biobeat Run" else "Biobeat Run",
                body = if (hebrew) "אימון הושלם! Walk the Talk!" else "Workout complete! Walk the Talk!",
                workoutComplete = true,
            )
            break
        }
        val nextLabel = phaseLabel(next.phase, hebrew)
        cues += ScheduledIntervalCue(
            identifier = identifier,
            fireAfterSec = fireAfterSec,
            title = nextLabel,
            body = if (hebrew) "עכשיו: $nextLabel" else "Now: $nextLabel",
            phase = next.phase,
        )
        fireAfterSec += next.durationSec.coerceAtLeast(1)
        index += 1
    }
    return cues
}
