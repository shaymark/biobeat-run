package com.biobeat.run.workout

import com.biobeat.run.domain.AppLocale
import com.biobeat.run.domain.CompletedWorkout
import com.biobeat.run.domain.IntervalEngine
import com.biobeat.run.domain.IntervalPhase
import com.biobeat.run.domain.IntervalSnapshot
import com.biobeat.run.domain.LiveDistanceTracker
import com.biobeat.run.domain.RoutePoint
import com.biobeat.run.domain.WorkoutDefinition
import com.biobeat.run.domain.WorkoutKind
import com.biobeat.run.domain.displayTitle
import com.biobeat.run.domain.formatDistanceKm
import com.biobeat.run.domain.formatDuration
import com.biobeat.run.domain.phaseLabel
import com.biobeat.run.platform.LocationListener
import com.biobeat.run.platform.LocationSource
import com.biobeat.run.platform.LocationTracker
import com.biobeat.run.platform.PlatformWorkoutKeepAlive
import com.biobeat.run.platform.SystemTimeProvider
import com.biobeat.run.platform.TimeProvider
import com.biobeat.run.platform.VoiceCoach
import com.biobeat.run.platform.VoiceOutput
import com.biobeat.run.platform.WorkoutKeepAlive
import com.biobeat.run.platform.randomId
import com.biobeat.run.platform.systemLanguageCode
import com.biobeat.run.ui.appStringsFor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class LiveWorkoutState(
    val definition: WorkoutDefinition,
    val snapshot: IntervalSnapshot,
    val outdoor: Boolean,
    val totalDistanceMeters: Double,
    val runDistanceMeters: Double,
    val walkDistanceMeters: Double,
    val currentSpeedKmh: Double,
    val avgRunKmh: Double,
    val avgWalkKmh: Double,
    val encouragement: String?,
    val finished: Boolean,
    val startedAtMs: Long,
)

fun liveKeepAliveStatus(
    state: LiveWorkoutState,
    hebrew: Boolean,
    pausedLabel: String,
): String {
    val elapsed = formatDuration(state.snapshot.totalElapsedSec)
    val distance = formatDistanceKm(state.totalDistanceMeters, hebrew)
    val phase = if (state.snapshot.paused) pausedLabel else phaseLabel(state.snapshot.phase, hebrew)
    return "$elapsed · $distance · $phase"
}

class WorkoutRuntime(
    private val scope: CoroutineScope,
    private val voice: VoiceOutput = VoiceCoach(),
    private val location: LocationSource = LocationTracker(),
    private val clock: TimeProvider = SystemTimeProvider,
    private val keepAlive: WorkoutKeepAlive = PlatformWorkoutKeepAlive,
    private val indoorNotifier: IndoorIntervalNotifier = PlatformIndoorIntervalNotifier,
) {
    private val _state = MutableStateFlow<LiveWorkoutState?>(null)
    val state: StateFlow<LiveWorkoutState?> = _state

    private var engine: IntervalEngine? = null
    private var tracker = LiveDistanceTracker()
    private var ticker: Job? = null
    private var definition: WorkoutDefinition? = null
    private var outdoor = true
    private var startedAt = 0L
    private var lastPhase: IntervalPhase? = null
    private var halfwaySpoken = false
    private var lastSpokenPace = false
    private var lastTickAtMs = 0L

    fun start(definition: WorkoutDefinition, outdoor: Boolean, withWarmupCooldown: Boolean) {
        stopInternal(clear = true)
        this.definition = definition
        this.outdoor = outdoor
        this.startedAt = clock.nowMs()
        this.lastTickAtMs = startedAt
        tracker = LiveDistanceTracker(workoutStartedAtMs = startedAt)
        engine = IntervalEngine(definition.buildIntervals(withWarmupCooldown && definition.kind != WorkoutKind.FREE_RUN))
        lastPhase = engine?.snapshot()?.phase
        halfwaySpoken = false
        lastSpokenPace = false
        keepAlive.start(definition.displayTitle(uiHebrew()))
        announcePhase(engine!!.snapshot())
        if (outdoor) {
            location.start(
                phaseProvider = { engine?.snapshot()?.phase ?: IntervalPhase.WALK },
                listener = object : LocationListener {
                    override fun onPoint(point: RoutePoint) {
                        onLocation(point)
                    }
                },
            )
        }
        publish(null)
        updateKeepAlive()
        syncIndoorIntervalNotifications()
        ticker = scope.launch {
            while (isActive) {
                delay(1000)
                if (!onTimerTick()) break
            }
        }
    }

    /**
     * Advances elapsed time from the wall clock. Returns false when the ticker should stop.
     * Uses the real millisecond delta so a delayed wakeup (screen off / OS throttle)
     * catches up instead of assuming every [delay] was exactly one second.
     */
    internal fun onTimerTick(): Boolean {
        val eng = engine ?: return false
        val now = clock.nowMs()
        tracker.tick(now)
        val snap = eng.snapshot()
        if (snap.paused) {
            lastTickAtMs = now
            publish(_state.value?.encouragement)
            updateKeepAlive()
            return true
        }
        if (snap.completed) {
            publish(uiStrings().workoutComplete)
            updateKeepAlive()
            return false
        }
        val elapsedMs = (now - lastTickAtMs).coerceAtLeast(0L)
        val seconds = (elapsedMs / 1000L).toInt()
        if (seconds <= 0) {
            publish(null)
            updateKeepAlive()
            return true
        }
        lastTickAtMs += seconds * 1000L
        repeat(seconds) {
            val before = eng.snapshot()
            if (before.paused || before.completed) return@repeat
            val after = eng.tick(1)
            tracker.addPhaseSeconds(before.phase, 1)
            maybeEncourage(before, after)
            if (after.phase != lastPhase) {
                announcePhase(after)
                lastPhase = after.phase
            }
            if (after.completed) {
                voice.speak("Workout complete! Walk the Talk!")
                voice.beep()
                voice.vibrate()
                tracker.tick(clock.nowMs())
                publish(uiStrings().workoutComplete)
                updateKeepAlive()
                stopSensors()
                return false
            }
        }
        publish(null)
        updateKeepAlive()
        return true
    }

    fun pause() {
        onTimerTick()
        engine?.pause()
        lastTickAtMs = clock.nowMs()
        indoorNotifier.cancel()
        voice.speak("Workout paused.")
        publish(uiStrings().pausedStatus)
        updateKeepAlive()
    }

    fun resume() {
        engine?.resume()
        lastTickAtMs = clock.nowMs()
        voice.speak("Let's keep going.")
        publish(null)
        updateKeepAlive()
        syncIndoorIntervalNotifications()
    }

    fun skip() {
        val eng = engine ?: return
        val after = eng.skip()
        if (after.phase != lastPhase) {
            announcePhase(after)
            lastPhase = after.phase
        }
        if (after.completed) {
            publish(uiStrings().workoutComplete)
            updateKeepAlive()
            stopSensors()
        } else {
            publish(null)
            updateKeepAlive()
            syncIndoorIntervalNotifications()
        }
    }

    fun finishEarly(): CompletedWorkout? = complete(manualDistanceMeters = null)

    fun discard() {
        stopInternal(clear = true)
    }

    fun clearFinishedSession() {
        if (_state.value?.finished == true) {
            stopInternal(clear = true)
        }
    }

    fun complete(manualDistanceMeters: Double?): CompletedWorkout? {
        val def = definition ?: return null
        val eng = engine ?: return null
        if (!eng.snapshot().paused && !eng.snapshot().completed) {
            onTimerTick()
        }
        eng.finish()
        if (manualDistanceMeters != null && tracker.totalDistanceMeters < 5) {
            val runShare = if (tracker.runDurationSec + tracker.walkDurationSec == 0) 0.7
            else tracker.runDurationSec.toDouble() / (tracker.runDurationSec + tracker.walkDurationSec)
            tracker.applyManualDistance(manualDistanceMeters, runShare)
        }
        stopSensors()
        indoorNotifier.cancel()
        val ended = clock.nowMs()
        val workout = CompletedWorkout(
            id = randomId(),
            definitionId = def.id,
            titleHe = def.titleHe,
            kind = def.kind,
            startedAtMs = startedAt,
            endedAtMs = ended,
            durationSec = ((ended - startedAt) / 1000L).toInt().coerceAtLeast(eng.snapshot().totalElapsedSec),
            totalDistanceMeters = tracker.totalDistanceMeters,
            runDistanceMeters = tracker.runDistanceMeters,
            walkDistanceMeters = tracker.walkDistanceMeters,
            runDurationSec = tracker.runDurationSec,
            walkDurationSec = tracker.walkDurationSec,
            outdoor = outdoor,
            route = tracker.route,
            week = def.week,
            day = def.day,
        )
        publish(uiStrings().workoutComplete)
        _state.value = _state.value?.copy(finished = true)
        return workout
    }

    fun currentRoute(): List<RoutePoint> = tracker.route

    private fun onLocation(point: RoutePoint) {
        tracker.addPoint(point, receivedAtMs = clock.nowMs())
        tracker.tick(point.timestampMs)
        publish(null)
        updateKeepAlive()
    }

    private fun maybeEncourage(before: IntervalSnapshot, after: IntervalSnapshot) {
        val total = after.intervals.sumOf { if (it.durationSec > 12 * 3600) 0 else it.durationSec }
        if (!halfwaySpoken && total > 0 && after.totalElapsedSec >= total / 2) {
            halfwaySpoken = true
            voice.speak("Halfway there! Keep it up!")
            publish(uiStrings().halfwayEncouragement)
        }
        if (after.currentIndex == after.intervals.lastIndex && before.currentIndex != after.currentIndex) {
            voice.speak("Last interval! You got this!")
            publish(uiStrings().lastIntervalEncouragement)
        }
        val run = tracker.runStats()
        if (!lastSpokenPace && run.kmh >= 7.0 && after.phase == IntervalPhase.RUN) {
            lastSpokenPace = true
            voice.speak("Strong steady pace. Keep it conversational.")
            publish(uiStrings().greatPaceEncouragement)
        }
    }

    private fun announcePhase(snapshot: IntervalSnapshot) {
        val spec = snapshot.current ?: return
        val minutes = (spec.durationSec / 60).coerceAtLeast(1)
        val duration = if (minutes == 1) "1 minute" else "$minutes minutes"
        val text = when (spec.phase) {
            IntervalPhase.WARMUP -> "Warm up. $duration easy walk."
            IntervalPhase.RUN -> "Run! $duration easy pace."
            IntervalPhase.WALK -> "Walk. $duration recovery."
            IntervalPhase.COOLDOWN -> "Cool down. $duration easy walk."
            IntervalPhase.FREE_RUN -> "Free run. Let's go!"
        }
        voice.speak(text)
        voice.beep()
        voice.vibrate()
    }

    private fun publish(encouragement: String?) {
        val def = definition ?: return
        val snap = engine?.snapshot() ?: return
        _state.value = LiveWorkoutState(
            definition = def,
            snapshot = snap,
            outdoor = outdoor,
            totalDistanceMeters = tracker.totalDistanceMeters,
            runDistanceMeters = tracker.runDistanceMeters,
            walkDistanceMeters = tracker.walkDistanceMeters,
            currentSpeedKmh = tracker.currentSpeedKmh,
            avgRunKmh = tracker.runStats().kmh,
            avgWalkKmh = tracker.walkStats().kmh,
            encouragement = encouragement ?: _state.value?.encouragement,
            finished = snap.completed,
            startedAtMs = startedAt,
        )
    }

    private fun updateKeepAlive() {
        val live = _state.value ?: return
        keepAlive.update(liveKeepAliveStatus(live, uiHebrew(), uiStrings().pausedStatus))
    }

    private fun syncIndoorIntervalNotifications() {
        indoorNotifier.cancel()
        if (outdoor) return
        val snap = engine?.snapshot() ?: return
        val cues = indoorIntervalTransitionCues(snap, uiHebrew())
        if (cues.isNotEmpty()) indoorNotifier.schedule(cues)
    }

    private fun stopSensors() {
        ticker?.cancel()
        ticker = null
        location.stop()
        keepAlive.stop()
        indoorNotifier.cancel()
    }

    private fun stopInternal(clear: Boolean) {
        stopSensors()
        if (clear) _state.value = null
    }

    fun shutdown() {
        stopInternal(clear = true)
        voice.shutdown()
    }

    private fun uiHebrew(): Boolean = AppLocale.isHebrew(systemLanguageCode())

    private fun uiStrings() = appStringsFor(AppLocale.resolved(systemLanguageCode()))
}
