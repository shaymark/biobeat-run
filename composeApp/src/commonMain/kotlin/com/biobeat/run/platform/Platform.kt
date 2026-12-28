package com.biobeat.run.platform

import com.biobeat.run.domain.IntervalPhase
import com.biobeat.run.domain.RoutePoint
import com.biobeat.run.domain.RouteShareImageSpec

expect fun currentTimeMillis(): Long

expect fun systemLanguageCode(): String

expect class FileStore() {
    fun read(name: String): String?
    fun write(name: String, content: String)
}

interface VoiceOutput {
    fun speak(text: String)
    /**
     * Interrupt any in-flight utterance and speak [text] immediately.
     * Used for the 10..1 countdown and for segment-start / finish cues so
     * numbers never queue behind each other or delay the next announcement.
     */
    fun speakNow(text: String) {
        speak(text)
    }
    fun beep()
    fun vibrate()
    fun shutdown()
}

expect class VoiceCoach() : VoiceOutput {
    override fun speak(text: String)
    override fun speakNow(text: String)
    override fun beep()
    override fun vibrate()
    override fun shutdown()
}

interface LocationListener {
    fun onPoint(point: RoutePoint)
}

interface LocationSource {
    fun start(phaseProvider: () -> IntervalPhase, listener: LocationListener)
    fun stop()
    fun providerName(): String? = null
}

expect class LocationTracker() : LocationSource {
    override fun start(phaseProvider: () -> IntervalPhase, listener: LocationListener)
    override fun stop()
    override fun providerName(): String?
}

interface WorkoutKeepAlive {
    fun start(status: String)
    fun update(status: String)
    fun stop()
}

object PlatformWorkoutKeepAlive : WorkoutKeepAlive {
    override fun start(status: String) = startWorkoutKeepAlive(status)
    override fun update(status: String) = updateWorkoutKeepAlive(status)
    override fun stop() = stopWorkoutKeepAlive()
}

fun interface TimeProvider {
    fun nowMs(): Long
}

val SystemTimeProvider = TimeProvider { currentTimeMillis() }

expect fun startWorkoutKeepAlive(status: String)
expect fun updateWorkoutKeepAlive(status: String)
expect fun stopWorkoutKeepAlive()

expect fun scheduleIndoorIntervalNotifications(transitions: List<com.biobeat.run.workout.ScheduledIntervalCue>)
expect fun cancelIndoorIntervalNotifications()

expect fun shareWorkout(title: String, text: String, imagePng: ByteArray?, imageFileName: String = "route.png")

expect fun renderRouteSharePng(spec: RouteShareImageSpec): ByteArray?

expect fun openUrl(url: String)

@androidx.compose.runtime.Composable
expect fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit)

@androidx.compose.runtime.Composable
expect fun ApplySystemBars(isDarkTheme: Boolean, headerIsDark: Boolean, followSystem: Boolean)

expect fun randomId(): String
