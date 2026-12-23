package com.biobeat.run.radio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import com.biobeat.run.BiobeatApp

actual class PlatformRadioEngine actual constructor() : RadioEngine {
    private val appContext: Context = BiobeatApp.instance
    private val audioManager: AudioManager =
        appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private var player: MediaPlayer? = null
    private var listener: RadioPlaybackListener? = null
    private var requestedVolume: Float = RadioController.FULL_VOLUME
    private var focusDucked: Boolean = false
    private var noisyReceiverRegistered: Boolean = false
    private var activeGeneration: Long = 0L

    private val mediaAttributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                focusDucked = true
                applyEffectiveVolume()
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                focusDucked = false
                applyEffectiveVolume()
            }
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                stopInternal(notifyStopped = true)
            }
        }
    }

    private val mediaFocusRequest: AudioFocusRequest =
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(mediaAttributes)
            .setOnAudioFocusChangeListener(focusListener, mainHandler)
            .setAcceptsDelayedFocusGain(false)
            .setWillPauseWhenDucked(false)
            .build()

    private val becomingNoisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                stopInternal(notifyStopped = true)
            }
        }
    }

    actual override fun setListener(listener: RadioPlaybackListener?) {
        this.listener = listener
    }

    actual override fun play(url: String, volume: Float) {
        mainHandler.post {
            requestedVolume = volume.coerceIn(0f, 1f)
            focusDucked = false
            stopInternal(notifyStopped = false)

            val gen = ++activeGeneration
            requestMediaAudioFocus()
            registerNoisyReceiver()

            val mp = MediaPlayer()
            player = mp
            try {
                mp.setAudioAttributes(mediaAttributes)
                mp.setWakeMode(appContext, PowerManager.PARTIAL_WAKE_LOCK)
                mp.setDataSource(url)
                mp.setOnPreparedListener { prepared ->
                    if (gen != activeGeneration) {
                        runCatching { prepared.release() }
                        return@setOnPreparedListener
                    }
                    applyEffectiveVolume()
                    runCatching { prepared.start() }
                    listener?.onBuffering(false)
                    listener?.onPlayingChanged(true)
                }
                mp.setOnInfoListener { _, what, _ ->
                    if (gen != activeGeneration) return@setOnInfoListener false
                    when (what) {
                        MediaPlayer.MEDIA_INFO_BUFFERING_START -> listener?.onBuffering(true)
                        MediaPlayer.MEDIA_INFO_BUFFERING_END -> listener?.onBuffering(false)
                    }
                    false
                }
                mp.setOnErrorListener { _, _, _ ->
                    if (gen != activeGeneration) return@setOnErrorListener true
                    stopInternal(notifyStopped = false)
                    listener?.onError("לא ניתן להתחבר לתחנה כרגע. נסה תחנה אחרת.")
                    true
                }
                listener?.onBuffering(true)
                mp.prepareAsync()
            } catch (_: Exception) {
                stopInternal(notifyStopped = false)
                listener?.onError("לא ניתן להפעיל את התחנה. בדוק חיבור לאינטרנט.")
            }
        }
    }

    actual override fun stop() {
        mainHandler.post {
            stopInternal(notifyStopped = false)
        }
    }

    actual override fun setVolume(volume: Float) {
        mainHandler.post {
            requestedVolume = volume.coerceIn(0f, 1f)
            applyEffectiveVolume()
        }
    }

    actual override fun release() {
        mainHandler.post {
            stopInternal(notifyStopped = false)
            listener = null
        }
    }

    private fun applyEffectiveVolume() {
        val vol = if (focusDucked) {
            minOf(requestedVolume, RadioController.DUCKED_VOLUME)
        } else {
            requestedVolume
        }
        runCatching { player?.setVolume(vol, vol) }
    }

    private fun stopInternal(notifyStopped: Boolean) {
        activeGeneration++
        focusDucked = false
        unregisterNoisyReceiver()
        abandonMediaAudioFocus()
        val mp = player
        player = null
        if (mp != null) {
            runCatching {
                if (mp.isPlaying) mp.stop()
            }
            runCatching { mp.reset() }
            runCatching { mp.release() }
        }
        if (notifyStopped) {
            listener?.onBuffering(false)
            listener?.onPlayingChanged(false)
        }
    }

    private fun requestMediaAudioFocus() {
        runCatching { audioManager.requestAudioFocus(mediaFocusRequest) }
    }

    private fun abandonMediaAudioFocus() {
        runCatching { audioManager.abandonAudioFocusRequest(mediaFocusRequest) }
    }

    private fun registerNoisyReceiver() {
        if (noisyReceiverRegistered) return
        val filter = IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
        runCatching {
            if (Build.VERSION.SDK_INT >= 33) {
                appContext.registerReceiver(becomingNoisyReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                appContext.registerReceiver(becomingNoisyReceiver, filter)
            }
            noisyReceiverRegistered = true
        }
    }

    private fun unregisterNoisyReceiver() {
        if (!noisyReceiverRegistered) return
        noisyReceiverRegistered = false
        runCatching { appContext.unregisterReceiver(becomingNoisyReceiver) }
    }
}
