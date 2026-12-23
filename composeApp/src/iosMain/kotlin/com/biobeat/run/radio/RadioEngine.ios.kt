package com.biobeat.run.radio

import kotlinx.cinterop.ExperimentalForeignApi
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryPlayback
import platform.AVFAudio.AVAudioSessionRouteChangeNotification
import platform.AVFAudio.AVAudioSessionRouteChangeReasonKey
import platform.AVFAudio.AVAudioSessionRouteChangeReasonOldDeviceUnavailable
import platform.AVFAudio.setActive
import platform.AVFoundation.AVPlayer
import platform.AVFoundation.AVPlayerItem
import platform.AVFoundation.AVPlayerItemFailedToPlayToEndTimeNotification
import platform.AVFoundation.pause
import platform.AVFoundation.play
import platform.AVFoundation.replaceCurrentItemWithPlayerItem
import platform.AVFoundation.volume
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSNumber
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSURL
import platform.darwin.NSObjectProtocol
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

@OptIn(ExperimentalForeignApi::class)
actual class PlatformRadioEngine actual constructor() : RadioEngine {
    private var player: AVPlayer? = null
    private var listener: RadioPlaybackListener? = null
    private var requestedVolume: Float = RadioController.FULL_VOLUME
    private var routeObserver: NSObjectProtocol? = null
    private var failObserver: NSObjectProtocol? = null

    actual override fun setListener(listener: RadioPlaybackListener?) {
        this.listener = listener
    }

    actual override fun play(url: String, volume: Float) {
        dispatch_async(dispatch_get_main_queue()) {
            requestedVolume = volume.coerceIn(0f, 1f)
            val nsUrl = NSURL.URLWithString(url)
            if (nsUrl == null) {
                listener?.onError("כתובת תחנה לא תקינה.")
                return@dispatch_async
            }

            configurePlaybackSession()
            registerRouteChangeObserver()

            val item = AVPlayerItem.playerItemWithURL(nsUrl)
            val currentPlayer = player
            if (currentPlayer == null) {
                player = AVPlayer.playerWithPlayerItem(item)
            } else {
                currentPlayer.replaceCurrentItemWithPlayerItem(item)
            }
            registerFailObserver(item)

            player?.volume = requestedVolume
            player?.play()
            listener?.onBuffering(false)
            listener?.onPlayingChanged(true)
        }
    }

    actual override fun stop() {
        dispatch_async(dispatch_get_main_queue()) {
            stopInternal(notifyStopped = false)
        }
    }

    actual override fun setVolume(volume: Float) {
        dispatch_async(dispatch_get_main_queue()) {
            requestedVolume = volume.coerceIn(0f, 1f)
            player?.volume = requestedVolume
        }
    }

    actual override fun release() {
        dispatch_async(dispatch_get_main_queue()) {
            stopInternal(notifyStopped = false)
            player = null
            listener = null
        }
    }

    /**
     * Uses pure Playback category (no PlayAndRecord / DefaultToSpeaker) so audio routes
     * cleanly to Bluetooth A2DP / AirPods / wired headphones and continues with screen locked.
     */
    private fun configurePlaybackSession() {
        val session = AVAudioSession.sharedInstance()
        session.setCategory(
            category = AVAudioSessionCategoryPlayback,
            error = null,
        )
        session.setActive(active = true, error = null)
    }

    private fun registerRouteChangeObserver() {
        if (routeObserver != null) return
        routeObserver = NSNotificationCenter.defaultCenter.addObserverForName(
            name = AVAudioSessionRouteChangeNotification,
            `object` = AVAudioSession.sharedInstance(),
            queue = NSOperationQueue.mainQueue,
        ) { notification ->
            val reasonNum = notification?.userInfo?.get(AVAudioSessionRouteChangeReasonKey) as? NSNumber
            val reason = reasonNum?.unsignedLongValue
            if (reason == AVAudioSessionRouteChangeReasonOldDeviceUnavailable) {
                stopInternal(notifyStopped = true)
            }
        }
    }

    private fun registerFailObserver(item: AVPlayerItem) {
        failObserver?.let { NSNotificationCenter.defaultCenter.removeObserver(it) }
        failObserver = NSNotificationCenter.defaultCenter.addObserverForName(
            name = AVPlayerItemFailedToPlayToEndTimeNotification,
            `object` = item,
            queue = NSOperationQueue.mainQueue,
        ) { _ ->
            stopInternal(notifyStopped = false)
            listener?.onError("לא ניתן להתחבר לתחנה כרגע. נסה תחנה אחרת.")
        }
    }

    private fun stopInternal(notifyStopped: Boolean) {
        routeObserver?.let { NSNotificationCenter.defaultCenter.removeObserver(it) }
        routeObserver = null
        failObserver?.let { NSNotificationCenter.defaultCenter.removeObserver(it) }
        failObserver = null
        player?.pause()
        player?.replaceCurrentItemWithPlayerItem(null)
        if (notifyStopped) {
            listener?.onBuffering(false)
            listener?.onPlayingChanged(false)
        }
    }
}
