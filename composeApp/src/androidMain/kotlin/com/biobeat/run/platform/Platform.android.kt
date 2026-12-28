package com.biobeat.run.platform

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.core.content.FileProvider
import com.biobeat.run.BiobeatApp
import com.biobeat.run.WorkoutForegroundService
import com.biobeat.run.domain.IntervalPhase
import com.biobeat.run.domain.RoutePoint
import com.biobeat.run.radio.RadioDuckingBridge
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
    private val mainHandler = Handler(Looper.getMainLooper())
    private val audioManager =
        BiobeatApp.instance.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    /**
     * Navigation-guidance speech attributes: the usage Android's audio policy treats as a
     * spoken prompt, so other apps (Spotify, YouTube Music, etc.) duck instead of pausing.
     */
    private val speechAttributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    private val focusListener = AudioManager.OnAudioFocusChangeListener { /* ducking only; nothing to pause */ }

    // minSdk is 26, so AudioFocusRequest is always available.
    private val focusRequest: AudioFocusRequest =
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(speechAttributes)
            .setOnAudioFocusChangeListener(focusListener, mainHandler)
            .setWillPauseWhenDucked(false)
            .build()

    private val ducking = AnnouncementDucking(
        acquire = {
            RadioDuckingBridge.notifyDucking(true)
            try {
                audioManager.requestAudioFocus(focusRequest)
            } catch (_: Exception) {
            }
        },
        release = {
            RadioDuckingBridge.notifyDucking(false)
            try {
                audioManager.abandonAudioFocusRequest(focusRequest)
            } catch (_: Exception) {
            }
        },
    )

    private val utteranceTokens = HashMap<String, Long>()
    private val utteranceTimeouts = HashMap<String, Runnable>()
    private var utteranceSeq = 0L

    init {
        tts.setAudioAttributes(speechAttributes)
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = Unit

            override fun onDone(utteranceId: String?) = finishUtterance(utteranceId)

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) = finishUtterance(utteranceId)

            override fun onError(utteranceId: String?, errorCode: Int) = finishUtterance(utteranceId)

            override fun onStop(utteranceId: String?, interrupted: Boolean) = finishUtterance(utteranceId)
        })
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts.language = Locale.US
            tts.setAudioAttributes(speechAttributes)
            ready = true
        }
    }

    actual override fun speak(text: String) {
        speakInternal(text, flush = false)
    }

    actual override fun speakNow(text: String) {
        speakInternal(text, flush = true)
    }

    private fun speakInternal(text: String, flush: Boolean) {
        if (!ready || text.isBlank()) return
        if (flush) {
            try {
                tts.stop()
            } catch (_: Exception) {
            }
        }
        val token = ducking.begin()
        val id = "biobeat-${++utteranceSeq}-${System.currentTimeMillis()}"
        synchronized(utteranceTokens) { utteranceTokens[id] = token }
        val params = Bundle().apply {
            putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_MUSIC)
        }
        val queueMode = if (flush) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
        val result = try {
            tts.speak(text, queueMode, params, id)
        } catch (_: Exception) {
            TextToSpeech.ERROR
        }
        if (result != TextToSpeech.SUCCESS) {
            finishUtterance(id)
            return
        }
        // Fallback in case the engine never calls onDone/onError/onStop.
        val timeout = Runnable { finishUtterance(id) }
        synchronized(utteranceTokens) {
            if (utteranceTokens.containsKey(id)) utteranceTimeouts[id] = timeout
            else return
        }
        mainHandler.postDelayed(timeout, AnnouncementDucking.speechTimeoutMs(text))
    }

    private fun finishUtterance(utteranceId: String?) {
        if (utteranceId == null) return
        val token: Long
        synchronized(utteranceTokens) {
            token = utteranceTokens.remove(utteranceId) ?: return
            utteranceTimeouts.remove(utteranceId)?.let { mainHandler.removeCallbacks(it) }
        }
        ducking.end(token)
    }

    actual override fun beep() {
        val token = ducking.begin()
        try {
            tone.startTone(ToneGenerator.TONE_PROP_BEEP, 180)
        } catch (_: Exception) {
        }
        mainHandler.postDelayed({ ducking.end(token) }, AnnouncementDucking.BEEP_HOLD_MS)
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
        synchronized(utteranceTokens) {
            utteranceTimeouts.values.forEach { mainHandler.removeCallbacks(it) }
            utteranceTimeouts.clear()
            utteranceTokens.clear()
        }
        ducking.endAll()
    }
}

actual class LocationTracker actual constructor() : LocationSource {
    private val manager = BiobeatApp.instance.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    private var listener: LocationListener? = null
    private var activeProvider: String? = null

    actual override fun providerName(): String? = activeProvider

    @SuppressLint("MissingPermission")
    actual override fun start(phaseProvider: () -> IntervalPhase, listener: com.biobeat.run.platform.LocationListener) {
        stop()
        val androidListener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                val provider = location.provider?.takeIf { it.isNotBlank() } ?: activeProvider
                if (!provider.isNullOrBlank()) activeProvider = provider
                listener.onPoint(
                    RoutePoint(
                        lat = location.latitude,
                        lon = location.longitude,
                        phase = phaseProvider(),
                        timestampMs = location.time.takeIf { it > 0 } ?: System.currentTimeMillis(),
                        accuracyMeters = if (location.hasAccuracy()) location.accuracy else 0f,
                        speedMps = location.speed.takeIf { location.hasSpeed() && it > 0.05f },
                        provider = provider,
                    ),
                )
            }

            @Deprecated("Deprecated in Java")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
            override fun onProviderEnabled(provider: String) = Unit
            override fun onProviderDisabled(provider: String) = Unit
        }
        this.listener = androidListener
        val looper = Looper.getMainLooper()
        val minTimeMs = 1000L
        val minDistanceM = 0f
        val providers = buildList {
            add(LocationManager.GPS_PROVIDER)
            if (Build.VERSION.SDK_INT >= 31) {
                add(LocationManager.FUSED_PROVIDER)
            }
            add(LocationManager.NETWORK_PROVIDER)
        }
        var registered = false
        for (provider in providers) {
            val available = runCatching { manager.allProviders.contains(provider) }.getOrDefault(false)
            if (!available) continue
            val enabled = runCatching { manager.isProviderEnabled(provider) }.getOrDefault(false)
            if (!enabled && provider != LocationManager.FUSED_PROVIDER) continue
            val started = runCatching {
                manager.requestLocationUpdates(provider, minTimeMs, minDistanceM, androidListener, looper)
                true
            }.getOrDefault(false)
            if (started) {
                registered = true
                activeProvider = provider
                break
            }
        }
        if (!registered) {
            runCatching {
                manager.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER,
                    minTimeMs,
                    minDistanceM,
                    androidListener,
                    looper,
                )
                activeProvider = LocationManager.GPS_PROVIDER
            }
        }
    }

    actual override fun stop() {
        listener?.let { manager.removeUpdates(it) }
        listener = null
        activeProvider = null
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
