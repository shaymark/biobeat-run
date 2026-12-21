package com.biobeat.run.platform

import com.biobeat.run.domain.IntervalPhase
import com.biobeat.run.domain.RoutePoint
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.AVFAudio.AVSpeechSynthesisVoice
import platform.AVFAudio.AVSpeechSynthesizer
import platform.AVFAudio.AVSpeechUtterance
import platform.AudioToolbox.AudioServicesPlaySystemSound
import platform.CoreLocation.CLLocation
import platform.CoreLocation.CLLocationManager
import platform.CoreLocation.CLLocationManagerDelegateProtocol
import platform.CoreLocation.kCLLocationAccuracyBest
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSString
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.NSUserDomainMask
import platform.Foundation.NSUUID
import platform.Foundation.create
import platform.Foundation.writeToFile
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication
import platform.UIKit.UIImpactFeedbackGenerator
import platform.UIKit.UIImpactFeedbackStyle
import platform.darwin.NSObject
import platform.posix.memcpy

actual fun currentTimeMillis(): Long =
    (platform.Foundation.NSDate().timeIntervalSince1970 * 1000.0).toLong()

@OptIn(ExperimentalForeignApi::class)
actual class FileStore actual constructor() {
    private val dir: String = run {
        val paths = NSSearchPathForDirectoriesInDomains(NSDocumentDirectory, NSUserDomainMask, true)
        (paths.firstOrNull() as? String) ?: NSTemporaryDirectory()
    }

    actual fun read(name: String): String? {
        val path = "$dir/$name"
        return if (NSFileManager.defaultManager.fileExistsAtPath(path)) {
            NSString.create(contentsOfFile = path, encoding = platform.Foundation.NSUTF8StringEncoding, error = null) as String?
        } else {
            null
        }
    }

    actual fun write(name: String, content: String) {
        val path = "$dir/$name"
        (content as NSString).writeToFile(path, atomically = true, encoding = platform.Foundation.NSUTF8StringEncoding, error = null)
    }
}

actual class VoiceCoach actual constructor() {
    private val synthesizer = AVSpeechSynthesizer()

    actual fun speak(text: String) {
        val utterance = AVSpeechUtterance.speechUtteranceWithString(text)
        utterance.voice = AVSpeechSynthesisVoice.voiceWithLanguage("he-IL")
        utterance.rate = 0.48f
        synthesizer.speakUtterance(utterance)
    }

    actual fun beep() {
        AudioServicesPlaySystemSound(1057u)
    }

    actual fun vibrate() {
        UIImpactFeedbackGenerator(UIImpactFeedbackStyle.UIImpactFeedbackStyleMedium).impactOccurred()
    }

    actual fun shutdown() {
        synthesizer.stopSpeakingAtBoundary(platform.AVFAudio.AVSpeechBoundary.AVSpeechBoundaryImmediate)
    }
}

private class IosLocationDelegate(
    private val phaseProvider: () -> IntervalPhase,
    private val listener: LocationListener,
) : NSObject(), CLLocationManagerDelegateProtocol {
    override fun locationManager(manager: CLLocationManager, didUpdateLocations: List<*>) {
        val location = didUpdateLocations.lastOrNull() as? CLLocation ?: return
        listener.onPoint(
            RoutePoint(
                lat = location.coordinate.latitude,
                lon = location.coordinate.longitude,
                phase = phaseProvider(),
                timestampMs = currentTimeMillis(),
            ),
        )
    }
}

actual class LocationTracker actual constructor() {
    private val manager = CLLocationManager()
    private var delegate: IosLocationDelegate? = null

    actual fun start(phaseProvider: () -> IntervalPhase, listener: LocationListener) {
        val iosDelegate = IosLocationDelegate(phaseProvider, listener)
        delegate = iosDelegate
        manager.delegate = iosDelegate
        manager.desiredAccuracy = kCLLocationAccuracyBest
        manager.distanceFilter = 2.0
        manager.allowsBackgroundLocationUpdates = true
        manager.pausesLocationUpdatesAutomatically = false
        manager.requestWhenInUseAuthorization()
        manager.startUpdatingLocation()
    }

    actual fun stop() {
        manager.stopUpdatingLocation()
        manager.delegate = null
        delegate = null
    }
}

actual fun startWorkoutKeepAlive(status: String) = Unit
actual fun updateWorkoutKeepAlive(status: String) = Unit
actual fun stopWorkoutKeepAlive() = Unit

@OptIn(ExperimentalForeignApi::class)
actual fun shareWorkout(title: String, text: String, imagePng: ByteArray?) {
    val items = mutableListOf<Any>(text)
    if (imagePng != null) {
        val path = NSTemporaryDirectory() + "biobeat-workout.png"
        imagePng.usePinned { pinned ->
            val data = platform.Foundation.NSData.create(bytes = pinned.addressOf(0), length = imagePng.size.toULong())
            data.writeToFile(path, atomically = true)
        }
        items += NSURL.fileURLWithPath(path)
    }
    val controller = UIActivityViewController(activityItems = items, applicationActivities = null)
    val root = UIApplication.sharedApplication.keyWindow?.rootViewController
    root?.presentViewController(controller, animated = true, completion = null)
}

actual fun randomId(): String = NSUUID().UUIDString()
