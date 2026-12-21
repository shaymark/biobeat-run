package com.biobeat.run.domain

import kotlinx.serialization.Serializable

@Serializable
enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

fun resolveDarkTheme(themeMode: ThemeMode, systemInDarkTheme: Boolean): Boolean = when (themeMode) {
    ThemeMode.DARK -> true
    ThemeMode.LIGHT -> false
    ThemeMode.SYSTEM -> systemInDarkTheme
}

fun toggledLightDarkMode(currentlyDark: Boolean): ThemeMode =
    if (currentlyDark) ThemeMode.LIGHT else ThemeMode.DARK

fun themeModeLabelHe(mode: ThemeMode): String = when (mode) {
    ThemeMode.SYSTEM -> "לפי המכשיר"
    ThemeMode.LIGHT -> "מצב יום"
    ThemeMode.DARK -> "מצב לילה"
}

fun parseThemeMode(raw: String?): ThemeMode {
    val value = raw?.trim()?.uppercase().orEmpty()
    return ThemeMode.entries.firstOrNull { it.name == value } ?: ThemeMode.SYSTEM
}
