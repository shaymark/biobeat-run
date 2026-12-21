package com.biobeat.run.workout

import com.biobeat.run.domain.CompletedWorkout
import com.biobeat.run.domain.IntervalEngine
import com.biobeat.run.domain.IntervalPhase
import com.biobeat.run.domain.IntervalSnapshot
import com.biobeat.run.domain.LiveDistanceTracker
import com.biobeat.run.domain.RoutePoint
import com.biobeat.run.domain.WorkoutDefinition
import com.biobeat.run.domain.WorkoutKind
import com.biobeat.run.domain.formatDuration
import com.biobeat.run.domain.phaseLabelHe
import com.biobeat.run.platform.LocationListener
import com.biobeat.run.platform.LocationTracker
import com.biobeat.run.platform.VoiceCoach
import com.biobeat.run.platform.currentTimeMillis
import com.biobeat.run.platform.randomId
import com.biobeat.run.platform.startWorkoutKeepAlive
import com.biobeat.run.platform.stopWorkoutKeepAlive
import com.biobeat.run.platform.updateWorkoutKeepAlive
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
    private var lastPoint: RoutePoint? = null
    private var lastPointAt = 0L
    private var halfwaySpoken = false
    private var lastSpokenPace = false

    fun start(definition: WorkoutDefinition, outdoor: Boolean, withWarmupCooldown: Boolean) {
        stopInternal(clear = true)
        this.definition = definition
        this.outdoor = outdoor
        this.startedAt = currentTimeMillis()
        tracker = LiveDistanceTracker()
        engine = IntervalEngine(definition.buildIntervals(withWarmupCooldown && definition.kind != WorkoutKind.FREE_RUN))
        lastPhase = engine?.snapshot()?.phase
        halfwaySpoken = false
        lastSpokenPace = false
        startWorkoutKeepAlive(definition.titleHe)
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
                        voice.speak("כל הכבוד! סיימתם את האימון.")
                        voice.beep()
                        voice.vibrate()
                        publish("אימון הושלם!")
                        stopSensors()
                        break
                    }
                    publish(null)
                    updateWorkoutKeepAlive("${phaseLabelHe(after.phase)} · ${formatDuration(after.remainingSec)}")
                }
            }
        }
    }

    fun pause() {
        engine?.pause()
        voice.speak("האימון הושהה")
        publish("מושהה")
    }

    fun resume() {
        engine?.resume()
        voice.speak("ממשיכים")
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
            publish("אימון הושלם!")
            stopSensors()
        } else {
            publish(null)
        }
    }

    fun finishEarly(): CompletedWorkout? = complete(manualDistanceMeters = null)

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
        publish("אימון הושלם!")
        _state.value = _state.value?.copy(finished = true)
        return workout
    }

    fun currentRoute(): List<RoutePoint> = tracker.route

    private fun onLocation(point: RoutePoint) {
        tracker.addPoint(point)
        val now = point.timestampMs
        val prev = lastPoint
        var current = 0.0
        if (prev != null && now > lastPointAt) {
            val meters = com.biobeat.run.domain.GpsMath.haversineMeters(prev.lat, prev.lon, point.lat, point.lon)
            val hours = (now - lastPointAt) / 3_600_000.0
            if (hours > 0) current = (meters / 1000.0) / hours
        }
        lastPoint = point
        lastPointAt = now
        publish(null, current)
    }

    private fun maybeEncourage(before: IntervalSnapshot, after: IntervalSnapshot) {
        val total = after.intervals.sumOf { if (it.durationSec > 12 * 3600) 0 else it.durationSec }
        if (!halfwaySpoken && total > 0 && after.totalElapsedSec >= total / 2) {
            halfwaySpoken = true
            voice.speak("חצי מהאימון מאחוריכם. אתם עושים עבודה מעולה!")
            publish("חצי מהאימון מאחוריכם!")
        }
        if (after.currentIndex == after.intervals.lastIndex && before.currentIndex != after.currentIndex) {
            voice.speak("האינטרוול האחרון! עוד קצת וסיימתם.")
            publish("האינטרוול האחרון!")
        }
        val run = tracker.runStats()
        if (!lastSpokenPace && run.kmh >= 7.0 && after.phase == IntervalPhase.RUN) {
            lastSpokenPace = true
            voice.speak("קצב ריצה חזק ויציב. שמרו על קצב דיבור.")
            publish("קצב ריצה מצוין!")
        }
    }

    private fun announcePhase(snapshot: IntervalSnapshot) {
        val spec = snapshot.current ?: return
        val minutes = spec.durationSec / 60
        val text = when (spec.phase) {
            IntervalPhase.WARMUP -> "מתחילים בחימום. $minutes דקות הליכה."
            IntervalPhase.RUN -> "ריצה קלה. ${snapshot.setLabel ?: ""} $minutes דקות."
            IntervalPhase.WALK -> "הליכה. $minutes דקות להתאוששות."
            IntervalPhase.COOLDOWN -> "שחרור. $minutes דקות הליכה רגועה."
            IntervalPhase.FREE_RUN -> "ריצה חופשית. צאו לדרך!"
        }
        voice.speak(text)
        voice.beep()
        voice.vibrate()
    }

    private fun publish(encouragement: String?, currentSpeed: Double = _state.value?.currentSpeedKmh ?: 0.0) {
        val def = definition ?: return
        val snap = engine?.snapshot() ?: return
        _state.value = LiveWorkoutState(
            definition = def,
            snapshot = snap,
            outdoor = outdoor,
            totalDistanceMeters = tracker.totalDistanceMeters,
            runDistanceMeters = tracker.runDistanceMeters,
            walkDistanceMeters = tracker.walkDistanceMeters,
            currentSpeedKmh = currentSpeed,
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
}
