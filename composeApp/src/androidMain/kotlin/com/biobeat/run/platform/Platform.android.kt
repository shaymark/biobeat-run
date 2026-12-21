package com.biobeat.run.platform

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import androidx.core.content.FileProvider
import com.biobeat.run.BiobeatApp
import com.biobeat.run.WorkoutForegroundService
import com.biobeat.run.domain.IntervalPhase
import com.biobeat.run.domain.RoutePoint
import java.io.File
import java.util.Locale
import java.util.UUID

actual fun currentTimeMillis(): Long = System.currentTimeMillis()

actual fun systemLanguageCode(): String = Locale.getDefault().language

actual class FileStore actual constructor() {
    private val dir = BiobeatApp.instance.filesDir

    actual fun read(name: String): String? {
        val file = File(dir, name)
        return if (file.exists()) file.readText() else null
    }

    actual fun write(name: String, content: String) {
        File(dir, name).writeText(content)
    }
}

actual class VoiceCoach actual constructor() : VoiceOutput, TextToSpeech.OnInitListener {
    private val tts = TextToSpeech(BiobeatApp.instance, this)
    private var ready = false
    private val tone = ToneGenerator(AudioManager.STREAM_MUSIC, 80)

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts.language = Locale.US
            ready = true
        }
    }

    actual override fun speak(text: String) {
        if (ready) {
            tts.speak(text, TextToSpeech.QUEUE_ADD, null, "biobeat-${System.currentTimeMillis()}")
        }
    }

    actual override fun beep() {
        tone.startTone(ToneGenerator.TONE_PROP_BEEP, 180)
    }

    actual override fun vibrate() {
        val vibrator = if (Build.VERSION.SDK_INT >= 31) {
            BiobeatApp.instance.getSystemService(VibratorManager::class.java).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            BiobeatApp.instance.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        if (Build.VERSION.SDK_INT >= 26) {
            vibrator.vibrate(VibrationEffect.createOneShot(80, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(80)
        }
    }

    actual override fun shutdown() {
        tts.stop()
        tts.shutdown()
        tone.release()
    }
}

actual class LocationTracker actual constructor() : LocationSource {
    private val manager = BiobeatApp.instance.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    private var listener: LocationListener? = null

    @SuppressLint("MissingPermission")
    actual override fun start(phaseProvider: () -> IntervalPhase, listener: com.biobeat.run.platform.LocationListener) {
        stop()
        val androidListener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                listener.onPoint(
                    RoutePoint(
                        lat = location.latitude,
                        lon = location.longitude,
                        phase = phaseProvider(),
                        timestampMs = location.time.takeIf { it > 0 } ?: System.currentTimeMillis(),
                        accuracyMeters = if (location.hasAccuracy()) location.accuracy else 0f,
                        speedMps = if (location.hasSpeed()) location.speed else null,
                    ),
                )
            }

            @Deprecated("Deprecated in Java")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
            override fun onProviderEnabled(provider: String) = Unit
            override fun onProviderDisabled(provider: String) = Unit
        }
        this.listener = androidListener
        val gpsEnabled = manager.isProviderEnabled(LocationManager.GPS_PROVIDER)
        val provider = if (gpsEnabled) {
            LocationManager.GPS_PROVIDER
        } else if (manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
            LocationManager.NETWORK_PROVIDER
        } else {
            LocationManager.GPS_PROVIDER
        }
        runCatching {
            manager.requestLocationUpdates(provider, 1000L, 0f, androidListener)
        }
    }

    actual override fun stop() {
        listener?.let { manager.removeUpdates(it) }
        listener = null
    }
}

actual fun startWorkoutKeepAlive(status: String) {
    WorkoutForegroundService.start(BiobeatApp.instance, status)
}

actual fun updateWorkoutKeepAlive(status: String) {
    WorkoutForegroundService.update(BiobeatApp.instance, status)
}

actual fun stopWorkoutKeepAlive() {
    WorkoutForegroundService.stop(BiobeatApp.instance)
}

actual fun scheduleIndoorIntervalNotifications(transitions: List<com.biobeat.run.workout.ScheduledIntervalCue>) = Unit

actual fun cancelIndoorIntervalNotifications() = Unit

actual fun shareWorkout(title: String, text: String, imagePng: ByteArray?, imageFileName: String) {
    val context = BiobeatApp.instance
    val intent = Intent(Intent.ACTION_SEND).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        putExtra(Intent.EXTRA_SUBJECT, title)
        putExtra(Intent.EXTRA_TEXT, text)
        if (imagePng != null) {
            val dir = File(context.cacheDir, "shared_routes").apply { mkdirs() }
            val safeName = imageFileName.substringAfterLast('/').ifBlank { "route.png" }
            val file = File(dir, safeName)
            file.writeBytes(imagePng)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri("route", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } else {
            type = "text/plain"
        }
    }
    val chooser = Intent.createChooser(intent, title).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(chooser)
}

actual fun openUrl(url: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    BiobeatApp.instance.startActivity(intent)
}

actual fun randomId(): String = UUID.randomUUID().toString()
