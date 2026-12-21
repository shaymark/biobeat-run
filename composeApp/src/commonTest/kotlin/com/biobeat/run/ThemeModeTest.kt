package com.biobeat.run

import com.biobeat.run.data.PersistedState
import com.biobeat.run.data.decodeThemePreference
import com.biobeat.run.data.encodeThemePreference
import com.biobeat.run.domain.ThemeMode
import com.biobeat.run.domain.parseThemeMode
import com.biobeat.run.domain.resolveDarkTheme
import com.biobeat.run.domain.themeModeLabelHe
import com.biobeat.run.domain.toggledLightDarkMode
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ThemeModeTest {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Test
    fun themeModeDefaultsToSystemWhenMissing() {
        assertEquals(ThemeMode.SYSTEM, PersistedState().themeMode)
        assertEquals(ThemeMode.SYSTEM, decodeThemePreference(null))
        assertEquals(ThemeMode.SYSTEM, decodeThemePreference(""))
        assertEquals(ThemeMode.SYSTEM, parseThemeMode("unknown"))
        assertEquals(ThemeMode.SYSTEM, json.decodeFromString<PersistedState>("{}").themeMode)
    }

    @Test
    fun themeModeRoundTripsThroughJsonAndPlatformStoragePayload() {
        ThemeMode.entries.forEach { mode ->
            val encodedPreference = encodeThemePreference(mode)
            assertEquals(mode, decodeThemePreference(encodedPreference))
            assertEquals(mode, parseThemeMode(mode.name.lowercase()))

            val encodedState = json.encodeToString(PersistedState(themeMode = mode))
            val decodedState = json.decodeFromString<PersistedState>(encodedState)
            assertEquals(mode, decodedState.themeMode)
        }
    }

    @Test
    fun persistedThemePreferenceSurvivesReloadFromStorageMap() {
        val storage = mutableMapOf<String, String>()
        fun save(mode: ThemeMode) {
            storage["biobeat-run-theme.json"] = encodeThemePreference(mode)
        }
        fun load(): ThemeMode = decodeThemePreference(storage["biobeat-run-theme.json"])

        assertEquals(ThemeMode.SYSTEM, load())
        save(ThemeMode.DARK)
        assertEquals(ThemeMode.DARK, load())
        save(ThemeMode.LIGHT)
        assertEquals(ThemeMode.LIGHT, load())
        save(ThemeMode.SYSTEM)
        assertEquals(ThemeMode.SYSTEM, load())
    }

    @Test
    fun resolveDarkThemeHonorsOverrideAndSystemSetting() {
        assertTrue(resolveDarkTheme(ThemeMode.DARK, systemInDarkTheme = false))
        assertTrue(resolveDarkTheme(ThemeMode.DARK, systemInDarkTheme = true))
        assertFalse(resolveDarkTheme(ThemeMode.LIGHT, systemInDarkTheme = true))
        assertFalse(resolveDarkTheme(ThemeMode.LIGHT, systemInDarkTheme = false))
        assertTrue(resolveDarkTheme(ThemeMode.SYSTEM, systemInDarkTheme = true))
        assertFalse(resolveDarkTheme(ThemeMode.SYSTEM, systemInDarkTheme = false))
    }

    @Test
    fun lightDarkToggleSwitchesImmediatelyAndPersistsExplicitChoice() {
        assertEquals(ThemeMode.DARK, toggledLightDarkMode(currentlyDark = false))
        assertEquals(ThemeMode.LIGHT, toggledLightDarkMode(currentlyDark = true))

        var stored = ThemeMode.SYSTEM
        fun toggle(systemDark: Boolean) {
            val currentlyDark = resolveDarkTheme(stored, systemDark)
            stored = toggledLightDarkMode(currentlyDark)
        }

        toggle(systemDark = false)
        assertEquals(ThemeMode.DARK, stored)
        toggle(systemDark = false)
        assertEquals(ThemeMode.LIGHT, stored)
        stored = ThemeMode.SYSTEM
        toggle(systemDark = true)
        assertEquals(ThemeMode.LIGHT, stored)
    }

    @Test
    fun hebrewLabelsMatchProfileSelectorCopy() {
        assertEquals("לפי המכשיר", themeModeLabelHe(ThemeMode.SYSTEM))
        assertEquals("מצב יום", themeModeLabelHe(ThemeMode.LIGHT))
        assertEquals("מצב לילה", themeModeLabelHe(ThemeMode.DARK))
    }
}
