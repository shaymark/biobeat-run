package com.biobeat.run.radio

import com.biobeat.run.platform.FileStore
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class RadioPreferencePayload(
    val lastStationId: String = RadioStations.defaultStation.id,
)

class RadioPreferences(
    private val store: FileStore = FileStore(),
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun loadLastStationId(): String {
        val raw = store.read(FILE) ?: return RadioStations.defaultStation.id
        val parsed = runCatching { json.decodeFromString<RadioPreferencePayload>(raw) }.getOrNull()
        val id = parsed?.lastStationId
        return if (RadioStations.byId(id) != null && id != null) id else RadioStations.defaultStation.id
    }

    fun saveLastStationId(stationId: String) {
        store.write(FILE, json.encodeToString(RadioPreferencePayload(stationId)))
    }

    companion object {
        const val FILE = "biobeat-run-radio.json"
    }
}
