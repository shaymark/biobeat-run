package com.biobeat.run

import com.biobeat.run.platform.AnnouncementDucking
import com.biobeat.run.radio.RadioCategory
import com.biobeat.run.radio.RadioController
import com.biobeat.run.radio.RadioDuckingBridge
import com.biobeat.run.radio.RadioEngine
import com.biobeat.run.radio.RadioPlaybackListener
import com.biobeat.run.radio.RadioStation
import com.biobeat.run.radio.RadioStations
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RadioPlayerTest {
    @AfterTest
    fun tearDown() {
        RadioDuckingBridge.detach()
    }

    @Test
    fun stationCatalogHasValidHttpsStreamsAndBothCategories() {
        val all = RadioStations.all
        assertTrue(all.size >= 10, "Expected at least 10 curated stations")

        val israeli = RadioStations.byCategory(RadioCategory.ISRAELI)
        val running = RadioStations.byCategory(RadioCategory.RUNNING)
        assertTrue(israeli.size >= 5, "Expected at least 5 Israeli stations")
        assertTrue(running.size >= 4, "Expected at least 4 Running/Workout stations")

        val uniqueIds = all.map { it.id }.toSet()
        assertEquals(all.size, uniqueIds.size, "Station IDs must be unique")

        all.forEach { station ->
            assertTrue(station.id.isNotBlank())
            assertTrue(station.nameHe.isNotBlank())
            assertTrue(station.subtitleHe.isNotBlank())
            assertTrue(station.streamUrl.startsWith("https://"), "Stream must use HTTPS: ${station.id}")
            station.fallbackUrl?.let { fb ->
                assertTrue(fb.startsWith("https://"), "Fallback stream must use HTTPS: ${station.id}")
            }
            assertEquals(station, RadioStations.byId(station.id))
        }
    }

    @Test
    fun controllerManagesPlayPauseStopNextPrevAndPersistence() {
        val engine = FakeRadioEngine()
        val savedIds = mutableListOf<String>()
        val controller = RadioController(
            engine = engine,
            saveLastStationId = { savedIds += it },
            initialLastStationId = "kan88",
        )

        assertEquals("kan88", controller.state.value.lastStationId)
        assertFalse(controller.state.value.isPlaying)

        // Toggle play starts the persisted last station.
        controller.togglePlayPause()
        assertEquals("kan88", controller.state.value.currentStation?.id)
        assertTrue(controller.state.value.isBuffering)
        assertEquals(RadioStations.byId("kan88")?.streamUrl, engine.lastPlayedUrl)

        engine.simulatePrepared()
        assertTrue(controller.state.value.isPlaying)
        assertFalse(controller.state.value.isBuffering)

        // Next & prev cycle cleanly.
        controller.nextStation()
        val afterNext = assertNotNull(controller.state.value.currentStation)
        assertTrue(afterNext.id != "kan88")
        assertEquals(afterNext.id, savedIds.last())

        controller.prevStation()
        assertEquals("kan88", controller.state.value.currentStation?.id)

        // Toggle pause stops stream while remembering station.
        engine.simulatePrepared()
        controller.togglePlayPause()
        assertFalse(controller.state.value.isPlaying)
        assertFalse(controller.state.value.isBuffering)
        assertEquals("kan88", controller.state.value.currentStation?.id)

        // Turn off clears currentStation.
        controller.turnOff()
        assertNull(controller.state.value.currentStation)
        assertFalse(controller.isActive())
    }

    @Test
    fun announcementDuckingLowersRadioVolumeAndRestoresWithoutPausing() {
        val engine = FakeRadioEngine()
        val controller = RadioController(engine = engine)
        RadioDuckingBridge.attach(
            onDuckChanged = { controller.setDucked(it) },
            isRadioActive = { controller.isActive() },
        )

        controller.play(RadioStations.defaultStation)
        engine.simulatePrepared()
        assertTrue(controller.state.value.isPlaying)
        assertEquals(RadioController.FULL_VOLUME, controller.state.value.volume)

        val ducking = AnnouncementDucking(
            acquire = { RadioDuckingBridge.notifyDucking(true) },
            release = { RadioDuckingBridge.notifyDucking(false) },
        )

        val speechToken = ducking.begin()
        val beepToken = ducking.begin()
        assertTrue(controller.state.value.isDucked)
        assertEquals(RadioController.DUCKED_VOLUME, controller.state.value.volume)
        assertEquals(RadioController.DUCKED_VOLUME, engine.lastVolume)
        assertTrue(controller.state.value.isPlaying)

        ducking.end(beepToken)
        assertTrue(controller.state.value.isDucked)
        assertEquals(RadioController.DUCKED_VOLUME, engine.lastVolume)

        ducking.end(speechToken)
        assertFalse(controller.state.value.isDucked)
        assertEquals(RadioController.FULL_VOLUME, controller.state.value.volume)
        assertEquals(RadioController.FULL_VOLUME, engine.lastVolume)
        assertTrue(controller.state.value.isPlaying)
    }

    @Test
    fun fallsBackToFallbackUrlOnFirstErrorBeforeReportingFailure() {
        val engine = FakeRadioEngine()
        val station = RadioStation(
            id = "test-fb",
            nameHe = "תחנת בדיקה",
            subtitleHe = "בדיקה",
            category = RadioCategory.ISRAELI,
            streamUrl = "https://primary.example.com/stream.mp3",
            fallbackUrl = "https://fallback.example.com/stream.mp3",
        )
        val controller = RadioController(engine = engine, stations = listOf(station))

        controller.play(station)
        assertEquals(station.streamUrl, engine.lastPlayedUrl)

        engine.simulateError("primary failed")
        assertEquals(station.fallbackUrl, engine.lastPlayedUrl)
        assertTrue(controller.state.value.isBuffering)
        assertNull(controller.state.value.errorMessage)

        engine.simulateError("fallback failed")
        assertFalse(controller.state.value.isPlaying)
        assertFalse(controller.state.value.isBuffering)
        assertEquals("fallback failed", controller.state.value.errorMessage)
    }
}

private class FakeRadioEngine : RadioEngine {
    var lastPlayedUrl: String? = null
    var lastVolume: Float = 1.0f
    var stopCount: Int = 0
    private var listener: RadioPlaybackListener? = null

    override fun play(url: String, volume: Float) {
        lastPlayedUrl = url
        lastVolume = volume
    }

    override fun stop() {
        stopCount++
    }

    override fun setVolume(volume: Float) {
        lastVolume = volume
    }

    override fun setListener(listener: RadioPlaybackListener?) {
        this.listener = listener
    }

    override fun release() {
        stop()
    }

    fun simulatePrepared() {
        listener?.onBuffering(false)
        listener?.onPlayingChanged(true)
    }

    fun simulateError(msg: String) {
        listener?.onError(msg)
    }
}
