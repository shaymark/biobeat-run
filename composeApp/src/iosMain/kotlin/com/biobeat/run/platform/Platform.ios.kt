package com.biobeat.run.platform

import com.biobeat.run.domain.IntervalPhase
import com.biobeat.run.domain.RoutePoint
import com.biobeat.run.radio.RadioDuckingBridge
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCSignatureOverride
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.useContents
import kotlinx.cinterop.usePinned
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryOptionDuckOthers
import platform.AVFAudio.AVAudioSessionCategoryOptionMixWithOthers
import platform.AVFAudio.AVAudioSessionCategoryOptionInterruptSpokenAudioAndMixWithOthers
import platform.AVFAudio.AVAudioSessionCategoryPlayback
import platform.AVFAudio.AVAudioSessionModeVoicePrompt
import platform.AVFAudio.AVAudioSessionSetActiveOptionNotifyOthersOnDeactivation
import platform.AVFAudio.AVSpeechSynthesizerDelegateProtocol
import platform.AVFAudio.AVSpeechBoundary
import platform.AVFAudio.AVSpeechSynthesisVoice
import platform.AVFAudio.AVSpeechSynthesizer
import platform.AVFAudio.AVSpeechUtterance
import platform.AVFAudio.setActive
import platform.AudioToolbox.AudioServicesPlaySystemSound
import platform.CoreLocation.CLLocation
import platform.CoreLocation.CLLocationManager
import platform.CoreLocation.CLLocationManagerDelegateProtocol
import platform.CoreLocation.kCLDistanceFilterNone
import platform.CoreLocation.kCLLocationAccuracyBest
import platform.Foundation.NSData
import platform.Foundation.NSDate
import platform.Foundation.NSLocale
import platform.Foundation.preferredLanguages
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSString
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.NSUserDomainMask
import platform.Foundation.NSUUID
import platform.Foundation.create
import platform.Foundation.timeIntervalSince1970
import platform.Foundation.writeToFile
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication
import platform.UIKit.UIImage
import platform.UIKit.UIImpactFeedbackGenerator
import platform.UIKit.UIImpactFeedbackStyle
import platform.darwin.DISPATCH_TIME_NOW
import platform.darwin.NSObject
import platform.darwin.dispatch_after
import platform.darwin.dispatch_get_main_queue
import platform.darwin.dispatch_time

actual fun currentTimeMillis(): Long =
    (NSDate().timeIntervalSince1970 * 1000.0).toLong()

actual fun systemLanguageCode(): String {
    val preferred = NSLocale.preferredLanguages.firstOrNull()
    return (preferred as? String).orEmpty()
}

@OptIn(ExperimentalForeignApi::class)
actual class FileStore actual constructor() {
    private val dir: String = run {
        val paths = NSSearchPathForDirectoriesInDomains(NSDocumentDirectory, NSUserDomainMask, true)
        (paths.firstOrNull() as? String) ?: NSTemporaryDirectory()
    }

    actual fun read(name: String): String? {
        val path = "$dir/$name"
        return if (NSFileManager.defaultManager.fileExistsAtPath(path)) {
            NSString.create(contentsOfFile = path, encoding = NSUTF8StringEncoding, error = null) as String?
        } else {
            null
        }
    }

    actual fun write(name: String, content: String) {
        val path = "$dir/$name"
        (content as NSString).writeToFile(path, atomically = true, encoding = NSUTF8StringEncoding, error = null)
    }
}

/**
 * iOS ducking for workout announcements.
 *
 * Background music on iPhone is ducked only while our audio session is active with
 * DuckOthers. So the session is activated right before a cue starts and deactivated with
 * NotifyOthersOnDeactivation once the last queued utterance/beep has finished, which tells
 * Spotify / Apple Music to restore full volume. Previously the session was activated once
 * and never deactivated, and nothing tracked when speech ended.
 */
@OptIn(ExperimentalForeignApi::class)
private class IosDuckingSession {
    private val pendingUtterances = HashMap<AVSpeechUtterance, Long>()
    private var generation = 0L

    val ducking = AnnouncementDucking(
        acquire = { activate() },
        release = { deactivate() },
    )

    private fun activate() {
        RadioDuckingBridge.notifyDucking(true)
        if (RadioDuckingBridge.isRadioActive()) {
            // Built-in radio already holds AVAudioSessionCategoryPlayback active;
            // ducking its AVPlayer volume directly avoids interrupting playback.
            return
        }
        val session = AVAudioSession.sharedInstance()
        session.setCategory(
            category = AVAudioSessionCategoryPlayback,
            mode = AVAudioSessionModeVoicePrompt,
            options = AVAudioSessionCategoryOptionDuckOthers or
                AVAudioSessionCategoryOptionMixWithOthers or
                AVAudioSessionCategoryOptionInterruptSpokenAudioAndMixWithOthers,
            error = null,
        )
        session.setActive(active = true, error = null)
    }

    private fun deactivate() {
        RadioDuckingBridge.notifyDucking(false)
        if (RadioDuckingBridge.isRadioActive()) {
            // Do not deactivate the audio session while built-in radio is playing.
            return
        }
        AVAudioSession.sharedInstance().setActive(
            active = false,
            withOptions = AVAudioSessionSetActiveOptionNotifyOthersOnDeactivation,
            error = null,
        )
    }

    fun beginUtterance(utterance: AVSpeechUtterance, text: String) {
        val token = ducking.begin()
        pendingUtterances[utterance] = token
        val gen = generation
        // Fallback if the synthesizer never reports finish/cancel.
        val delayNs = AnnouncementDucking.speechTimeoutMs(text) * 1_000_000L
        dispatch_after(dispatch_time(DISPATCH_TIME_NOW, delayNs), dispatch_get_main_queue()) {
            if (gen == generation) finishUtterance(utterance)
        }
    }

    fun finishUtterance(utterance: AVSpeechUtterance) {
        val token = pendingUtterances.remove(utterance) ?: return
        ducking.end(token)
    }

    fun beginBeep() {
        val token = ducking.begin()
        val gen = generation
        val delayNs = AnnouncementDucking.BEEP_HOLD_MS * 1_000_000L
        dispatch_after(dispatch_time(DISPATCH_TIME_NOW, delayNs), dispatch_get_main_queue()) {
            if (gen == generation) ducking.end(token)
        }
    }

    fun endAll() {
        generation++
        pendingUtterances.clear()
        ducking.endAll()
    }
}

@OptIn(ExperimentalForeignApi::class)
actual class VoiceCoach actual constructor() : VoiceOutput {
    private val synthesizer = AVSpeechSynthesizer()
    private val session = IosDuckingSession()
    private val delegate = SpeechDelegate(session)

    init {
        // Use the app's audio session (with our ducking category) instead of the synthesizer's own.
        synthesizer.usesApplicationAudioSession = true
        synthesizer.delegate = delegate
    }

    actual override fun speak(text: String) {
        speakInternal(text, flush = false)
    }

    actual override fun speakNow(text: String) {
        speakInternal(text, flush = true)
    }

    private fun speakInternal(text: String, flush: Boolean) {
        if (text.isBlank()) return
        if (flush) {
            synthesizer.stopSpeakingAtBoundary(AVSpeechBoundary.AVSpeechBoundaryImmediate)
        }
        val utterance = AVSpeechUtterance.speechUtteranceWithString(text)
        utterance.voice = AVSpeechSynthesisVoice.voiceWithLanguage("en-US")
        utterance.rate = 0.48f
        session.beginUtterance(utterance, text)
        synthesizer.speakUtterance(utterance)
    }

    actual override fun beep() {
        session.beginBeep()
        AudioServicesPlaySystemSound(1057u)
    }

    actual override fun vibrate() {
        UIImpactFeedbackGenerator(UIImpactFeedbackStyle.UIImpactFeedbackStyleMedium).impactOccurred()
    }

    actual override fun shutdown() {
        synthesizer.stopSpeakingAtBoundary(AVSpeechBoundary.AVSpeechBoundaryImmediate)
        session.endAll()
    }

    private class SpeechDelegate(private val session: IosDuckingSession) :
        NSObject(), AVSpeechSynthesizerDelegateProtocol {
        @ObjCSignatureOverride
        override fun speechSynthesizer(synthesizer: AVSpeechSynthesizer, didFinishSpeechUtterance: AVSpeechUtterance) {
            session.finishUtterance(didFinishSpeechUtterance)
        }

        @ObjCSignatureOverride
        override fun speechSynthesizer(synthesizer: AVSpeechSynthesizer, didCancelSpeechUtterance: AVSpeechUtterance) {
            session.finishUtterance(didCancelSpeechUtterance)
        }
    }
}

@OptIn(ExperimentalForeignApi::class)
private class IosLocationDelegate(
    private val phaseProvider: () -> IntervalPhase,
    private val listener: LocationListener,
) : NSObject(), CLLocationManagerDelegateProtocol {
    override fun locationManager(manager: CLLocationManager, didUpdateLocations: List<*>) {
        val location = didUpdateLocations.lastOrNull() as? CLLocation ?: return
        val (lat, lon) = location.coordinate.useContents { latitude to longitude }
        val timestampMs = (location.timestamp.timeIntervalSince1970 * 1000.0).toLong()
            .takeIf { it > 0L } ?: currentTimeMillis()
        listener.onPoint(
            RoutePoint(
                lat = lat,
                lon = lon,
                phase = phaseProvider(),
                timestampMs = timestampMs,
                accuracyMeters = location.horizontalAccuracy.toFloat(),
                speedMps = location.speed.takeIf { it >= 0.0 }?.toFloat(),
                provider = "gps",
            ),
        )
    }
}

actual class LocationTracker actual constructor() : LocationSource {
    private val manager = CLLocationManager()
    private var delegate: IosLocationDelegate? = null

    actual override fun providerName(): String? = "gps"

    actual override fun start(phaseProvider: () -> IntervalPhase, listener: LocationListener) {
        val iosDelegate = IosLocationDelegate(phaseProvider, listener)
        delegate = iosDelegate
        manager.delegate = iosDelegate
        manager.desiredAccuracy = kCLLocationAccuracyBest
        manager.distanceFilter = kCLDistanceFilterNone
        manager.activityType = platform.CoreLocation.CLActivityTypeFitness
        enableBackgroundLocationUpdates()
        manager.requestWhenInUseAuthorization()
        manager.startUpdatingLocation()
    }

    actual override fun stop() {
        manager.stopUpdatingLocation()
        disableBackgroundLocationUpdates()
        manager.delegate = null
        delegate = null
    }

    private fun enableBackgroundLocationUpdates() {
        manager.pausesLocationUpdatesAutomatically = false
        manager.showsBackgroundLocationIndicator = true
        runCatching { manager.allowsBackgroundLocationUpdates = true }
    }

    private fun disableBackgroundLocationUpdates() {
        runCatching { manager.allowsBackgroundLocationUpdates = false }
        manager.pausesLocationUpdatesAutomatically = true
        manager.showsBackgroundLocationIndicator = false
    }
}

actual fun startWorkoutKeepAlive(status: String) = Unit
actual fun updateWorkoutKeepAlive(status: String) = Unit
actual fun stopWorkoutKeepAlive() = Unit

private val indoorIntervalNotificationIds = mutableListOf<String>()

actual fun scheduleIndoorIntervalNotifications(transitions: List<com.biobeat.run.workout.ScheduledIntervalCue>) {
    cancelIndoorIntervalNotifications()
    if (transitions.isEmpty()) return
    val center = platform.UserNotifications.UNUserNotificationCenter.currentNotificationCenter()
    val options = platform.UserNotifications.UNAuthorizationOptionAlert or
        platform.UserNotifications.UNAuthorizationOptionSound
    center.requestAuthorizationWithOptions(options) { granted, _ ->
        if (!granted) return@requestAuthorizationWithOptions
        transitions.forEach { cue ->
            val content = platform.UserNotifications.UNMutableNotificationContent().apply {
                setTitle(cue.title)
                setBody(cue.body)
                setSound(platform.UserNotifications.UNNotificationSound.defaultSound)
            }
            val trigger = platform.UserNotifications.UNTimeIntervalNotificationTrigger.triggerWithTimeInterval(
                timeInterval = cue.fireAfterSec.coerceAtLeast(1).toDouble(),
                repeats = false,
            )
            val request = platform.UserNotifications.UNNotificationRequest.requestWithIdentifier(
                identifier = cue.identifier,
                content = content,
                trigger = trigger,
            )
            indoorIntervalNotificationIds += cue.identifier
            center.addNotificationRequest(request) { _ -> }
        }
    }
}

actual fun cancelIndoorIntervalNotifications() {
    val center = platform.UserNotifications.UNUserNotificationCenter.currentNotificationCenter()
    val ids = indoorIntervalNotificationIds.toList().ifEmpty {
        (0 until 64).map { "biobeat.indoor.interval.$it" }
    }
    center.removePendingNotificationRequestsWithIdentifiers(ids)
    center.removeDeliveredNotificationsWithIdentifiers(ids)
    indoorIntervalNotificationIds.clear()
}

@OptIn(ExperimentalForeignApi::class)
actual fun shareWorkout(title: String, text: String, imagePng: ByteArray?, imageFileName: String) {
    val items = mutableListOf<Any>()
    if (imagePng != null) {
        imagePng.usePinned { pinned ->
            val data = NSData.create(bytes = pinned.addressOf(0), length = imagePng.size.toULong())
            val image = UIImage.imageWithData(data)
            if (image != null) {
                items += image
            } else {
                val path = NSTemporaryDirectory() + imageFileName.substringAfterLast('/').ifBlank { "route.png" }
                data.writeToFile(path, atomically = true)
                items += NSURL.fileURLWithPath(path)
            }
        }
    }
    items += text
    val controller = UIActivityViewController(activityItems = items, applicationActivities = null)
    val root = UIApplication.sharedApplication.keyWindow?.rootViewController
    root?.presentViewController(controller, animated = true, completion = null)
}

actual fun openUrl(url: String) {
    val nsUrl = NSURL.URLWithString(url) ?: return
    UIApplication.sharedApplication.openURL(nsUrl)
}

actual fun randomId(): String = NSUUID().UUIDString()
