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
import com.biobeat.run.domain.formatDuration
import com.biobeat.run.domain.phaseLabel
import com.biobeat.run.platform.LocationListener
import com.biobeat.run.platform.LocationTracker
import com.biobeat.run.platform.VoiceCoach
import com.biobeat.run.platform.currentTimeMillis
import com.biobeat.run.platform.randomId
import com.biobeat.run.platform.startWorkoutKeepAlive
import com.biobeat.run.platform.stopWorkoutKeepAlive
import com.biobeat.run.platform.systemLanguageCode
import com.biobeat.run.platform.updateWorkoutKeepAlive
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

class WorkoutRuntime(
    private val scope: CoroutineScope,
    private val voice: VoiceCoach = VoiceCoach(),
    private val location: LocationTracker = LocationTracker(),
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

    fun start(definition: WorkoutDefinition, outdoor: Boolean, withWarmupCooldown: Boolean) {
        stopInternal(clear = true)
        this.definition = definition
        this.outdoor = outdoor
        this.startedAt = currentTimeMillis()
        tracker = LiveDistanceTracker(workoutStartedAtMs = startedAt)
        engine = IntervalEngine(definition.buildIntervals(withWarmupCooldown && definition.kind != WorkoutKind.FREE_RUN))
        lastPhase = engine?.snapshot()?.phase
        halfwaySpoken = false
        lastSpokenPace = false
        startWorkoutKeepAlive(definition.displayTitle(uiHebrew()))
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
        ticker = scope.launch {
            while (isActive) {
                delay(1000)
                val eng = engine ?: break
                tracker.tick(currentTimeMillis())
                if (!eng.snapshot().paused && !eng.snapshot().completed) {
                    val before = eng.snapshot()
                    val after = eng.tick()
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
                        tracker.tick(currentTimeMillis())
                        publish(uiStrings().workoutComplete)
                        stopSensors()
                        break
                    }
                    publish(null)
                    updateWorkoutKeepAlive("${phaseLabel(after.phase, uiHebrew())} · ${after.displayTimerLabel}")
                } else if (eng.snapshot().paused) {
                    publish(_state.value?.encouragement)
                }
            }
        }
    }

    fun pause() {
        engine?.pause()
        voice.speak("Workout paused.")
        publish(uiStrings().pausedStatus)
    }

    fun resume() {
        engine?.resume()
        voice.speak("Let's keep going.")
        publish(null)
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
            stopSensors()
        } else {
            publish(null)
        }
    }

    fun finishEarly(): CompletedWorkout? = complete(manualDistanceMeters = null)

    fun discard() {
        stopInternal(clear = true)
    }

    fun complete(manualDistanceMeters: Double?): CompletedWorkout? {
        val def = definition ?: return null
        val eng = engine ?: return null
        eng.finish()
        if (manualDistanceMeters != null && tracker.totalDistanceMeters < 5) {
            val runShare = if (tracker.runDurationSec + tracker.walkDurationSec == 0) 0.7
            else tracker.runDurationSec.toDouble() / (tracker.runDurationSec + tracker.walkDurationSec)
            tracker.applyManualDistance(manualDistanceMeters, runShare)
        }
        stopSensors()
        val ended = currentTimeMillis()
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
        tracker.addPoint(point, receivedAtMs = currentTimeMillis())
        tracker.tick(point.timestampMs)
        publish(null)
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

    private fun stopSensors() {
        ticker?.cancel()
        ticker = null
        location.stop()
        stopWorkoutKeepAlive()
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
