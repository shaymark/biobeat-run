package com.biobeat.run.data

import com.biobeat.run.domain.ThemeMode
import com.biobeat.run.domain.parseThemeMode
import com.biobeat.run.platform.FileStore
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class ThemePreferencePayload(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
)

class ThemePreferences(
    private val store: FileStore = FileStore(),
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun load(): ThemeMode {
        val raw = store.read(FILE) ?: return ThemeMode.SYSTEM
        return decodeThemePreference(raw)
    }

    fun save(mode: ThemeMode) {
        store.write(FILE, encodeThemePreference(mode))
    }

    companion object {
        const val FILE = "biobeat-run-theme.json"
    }
}

fun encodeThemePreference(mode: ThemeMode): String {
    val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    return json.encodeToString(ThemePreferencePayload(mode))
}

fun decodeThemePreference(raw: String?): ThemeMode {
    if (raw.isNullOrBlank()) return ThemeMode.SYSTEM
    val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    val payload = runCatching { json.decodeFromString<ThemePreferencePayload>(raw) }.getOrNull()
    if (payload != null) return payload.themeMode
    return parseThemeMode(raw)
}
