package com.biobeat.run.data

import com.biobeat.run.domain.AppLanguage
import com.biobeat.run.domain.parseAppLanguage
import com.biobeat.run.platform.FileStore
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class LanguagePreferencePayload(
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
)

class LanguagePreferences(
    private val store: FileStore = FileStore(),
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun load(): AppLanguage {
        val raw = store.read(FILE) ?: return AppLanguage.SYSTEM
        return decodeLanguagePreference(raw)
    }

    fun save(language: AppLanguage) {
        store.write(FILE, encodeLanguagePreference(language))
    }

    companion object {
        const val FILE = "biobeat-run-language.json"
    }
}

fun encodeLanguagePreference(language: AppLanguage): String {
    val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    return json.encodeToString(LanguagePreferencePayload(language))
}

fun decodeLanguagePreference(raw: String?): AppLanguage {
    if (raw.isNullOrBlank()) return AppLanguage.SYSTEM
    val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    val payload = runCatching { json.decodeFromString<LanguagePreferencePayload>(raw) }.getOrNull()
    if (payload != null) return payload.appLanguage
    return parseAppLanguage(raw)
}
