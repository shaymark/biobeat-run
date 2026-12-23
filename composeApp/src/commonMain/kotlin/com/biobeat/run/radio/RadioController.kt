package com.biobeat.run.radio

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.concurrent.Volatile

data class RadioState(
    val currentStation: RadioStation? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val errorMessage: String? = null,
    val volume: Float = RadioController.FULL_VOLUME,
    val isDucked: Boolean = false,
    val lastStationId: String = RadioStations.defaultStation.id,
)

interface RadioPlaybackListener {
    fun onBuffering(buffering: Boolean)
    fun onPlayingChanged(playing: Boolean)
    fun onError(message: String)
}

interface RadioEngine {
    fun play(url: String, volume: Float)
    fun stop()
    fun setVolume(volume: Float)
    fun setListener(listener: RadioPlaybackListener?)
    fun release()
}

expect class PlatformRadioEngine() : RadioEngine {
    override fun play(url: String, volume: Float)
    override fun stop()
    override fun setVolume(volume: Float)
    override fun setListener(listener: RadioPlaybackListener?)
    override fun release()
}

/**
 * Coordinates built-in radio ducking with platform [VoiceCoach] / [AnnouncementDucking]
 * without introducing circular dependencies between platform speech and the radio controller.
 */
object RadioDuckingBridge {
    @Volatile
    private var duckHandler: ((Boolean) -> Unit)? = null

    @Volatile
    private var activeProvider: (() -> Boolean)? = null

    fun attach(
        onDuckChanged: (Boolean) -> Unit,
        isRadioActive: () -> Boolean,
    ) {
        duckHandler = onDuckChanged
        activeProvider = isRadioActive
    }

    fun detach() {
        duckHandler = null
        activeProvider = null
    }

    fun notifyDucking(ducked: Boolean) {
        duckHandler?.invoke(ducked)
    }

    fun isRadioActive(): Boolean = activeProvider?.invoke() == true
}

class RadioController(
    private val engine: RadioEngine,
    private val stations: List<RadioStation> = RadioStations.all,
    private val saveLastStationId: (String) -> Unit = {},
    initialLastStationId: String? = null,
) {
    private val initialId = stations.firstOrNull { it.id == initialLastStationId }?.id
        ?: stations.firstOrNull()?.id
        ?: RadioStations.defaultStation.id

    private val _state = MutableStateFlow(RadioState(lastStationId = initialId))
    val state: StateFlow<RadioState> = _state.asStateFlow()

    private var triedFallbackForStationId: String? = null

    init {
        engine.setListener(object : RadioPlaybackListener {
            override fun onBuffering(buffering: Boolean) {
                _state.update { it.copy(isBuffering = buffering) }
            }

            override fun onPlayingChanged(playing: Boolean) {
                _state.update {
                    it.copy(
                        isPlaying = playing,
                        isBuffering = if (playing) false else it.isBuffering && playing,
                        errorMessage = if (playing) null else it.errorMessage,
                    )
                }
            }

            override fun onError(message: String) {
                val current = _state.value.currentStation
                val fallback = current?.fallbackUrl
                if (current != null && !fallback.isNullOrBlank() && triedFallbackForStationId != current.id) {
                    triedFallbackForStationId = current.id
                    _state.update { it.copy(isBuffering = true, isPlaying = false, errorMessage = null) }
                    engine.play(fallback, _state.value.volume)
                    return
                }
                _state.update {
                    it.copy(
                        isPlaying = false,
                        isBuffering = false,
                        errorMessage = message,
                    )
                }
            }
        })
    }

    fun play(station: RadioStation) {
        triedFallbackForStationId = null
        saveLastStationId(station.id)
        val vol = effectiveVolume(_state.value.isDucked)
        _state.update {
            it.copy(
                currentStation = station,
                isPlaying = false,
                isBuffering = true,
                errorMessage = null,
                volume = vol,
                lastStationId = station.id,
            )
        }
        engine.play(station.streamUrl, vol)
    }

    fun togglePlayPause() {
        val current = _state.value
        if (current.isPlaying || current.isBuffering) {
            stop()
            return
        }
        val target = current.currentStation
            ?: stations.firstOrNull { it.id == current.lastStationId }
            ?: stations.firstOrNull()
            ?: return
        play(target)
    }

    fun stop() {
        triedFallbackForStationId = null
        engine.stop()
        _state.update {
            it.copy(
                isPlaying = false,
                isBuffering = false,
                errorMessage = null,
            )
        }
    }

    fun turnOff() {
        triedFallbackForStationId = null
        engine.stop()
        _state.update {
            it.copy(
                currentStation = null,
                isPlaying = false,
                isBuffering = false,
                errorMessage = null,
            )
        }
    }

    fun nextStation() {
        if (stations.isEmpty()) return
        val activeId = _state.value.currentStation?.id ?: _state.value.lastStationId
        val idx = stations.indexOfFirst { it.id == activeId }
        val next = stations[(idx + 1).mod(stations.size)]
        play(next)
    }

    fun prevStation() {
        if (stations.isEmpty()) return
        val activeId = _state.value.currentStation?.id ?: _state.value.lastStationId
        val idx = stations.indexOfFirst { it.id == activeId }
        val prevIdx = if (idx <= 0) stations.lastIndex else idx - 1
        play(stations[prevIdx])
    }

    fun setDucked(ducked: Boolean) {
        val vol = effectiveVolume(ducked)
        _state.update {
            it.copy(
                isDucked = ducked,
                volume = vol,
            )
        }
        engine.setVolume(vol)
    }

    fun isActive(): Boolean {
        val s = _state.value
        return s.isPlaying || s.isBuffering
    }

    fun release() {
        stop()
        engine.setListener(null)
        engine.release()
    }

    private fun effectiveVolume(ducked: Boolean): Float =
        if (ducked) DUCKED_VOLUME else FULL_VOLUME

    companion object {
        const val FULL_VOLUME: Float = 1.0f
        const val DUCKED_VOLUME: Float = 0.20f
    }
}
