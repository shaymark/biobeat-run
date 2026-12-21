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

expect class VoiceCoach() {
    fun speak(text: String)
    fun beep()
    fun vibrate()
    fun shutdown()
}

interface LocationListener {
    fun onPoint(point: RoutePoint)
}

expect class LocationTracker() {
    fun start(phaseProvider: () -> IntervalPhase, listener: LocationListener)
    fun stop()
}

expect fun startWorkoutKeepAlive(status: String)
expect fun updateWorkoutKeepAlive(status: String)
expect fun stopWorkoutKeepAlive()

expect fun shareWorkout(title: String, text: String, imagePng: ByteArray?, imageFileName: String = "route.png")

expect fun renderRouteSharePng(spec: RouteShareImageSpec): ByteArray?

expect fun openUrl(url: String)

@androidx.compose.runtime.Composable
expect fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit)

@androidx.compose.runtime.Composable
expect fun ApplySystemBars(isDarkTheme: Boolean, headerIsDark: Boolean, followSystem: Boolean)

expect fun randomId(): String
