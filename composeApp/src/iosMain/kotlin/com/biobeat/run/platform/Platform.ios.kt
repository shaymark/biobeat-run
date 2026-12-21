package com.biobeat.run.platform

import com.biobeat.run.domain.IntervalPhase
import com.biobeat.run.domain.RoutePoint
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.useContents
import kotlinx.cinterop.usePinned
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryOptionDuckOthers
import platform.AVFAudio.AVAudioSessionCategoryOptionMixWithOthers
import platform.AVFAudio.AVAudioSessionCategoryPlayback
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
import platform.darwin.NSObject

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

@OptIn(ExperimentalForeignApi::class)
private fun configureWorkoutAudioSession() {
    val session = AVAudioSession.sharedInstance()
    session.setCategory(
        category = AVAudioSessionCategoryPlayback,
        mode = null,
        options = AVAudioSessionCategoryOptionDuckOthers or AVAudioSessionCategoryOptionMixWithOthers,
        error = null,
    )
    session.setActive(active = true, error = null)
}

actual class VoiceCoach actual constructor() : VoiceOutput {
    private val synthesizer = AVSpeechSynthesizer()

    init {
        configureWorkoutAudioSession()
    }

    actual override fun speak(text: String) {
        configureWorkoutAudioSession()
        val utterance = AVSpeechUtterance.speechUtteranceWithString(text)
        utterance.voice = AVSpeechSynthesisVoice.voiceWithLanguage("en-US")
        utterance.rate = 0.48f
        synthesizer.speakUtterance(utterance)
    }

    actual override fun beep() {
        AudioServicesPlaySystemSound(1057u)
    }

    actual override fun vibrate() {
        UIImpactFeedbackGenerator(UIImpactFeedbackStyle.UIImpactFeedbackStyleMedium).impactOccurred()
    }

    actual override fun shutdown() {
        synthesizer.stopSpeakingAtBoundary(AVSpeechBoundary.AVSpeechBoundaryImmediate)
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
            ),
        )
    }
}

actual class LocationTracker actual constructor() : LocationSource {
    private val manager = CLLocationManager()
    private var delegate: IosLocationDelegate? = null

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
