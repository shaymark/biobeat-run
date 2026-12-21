package com.biobeat.run.domain

import kotlin.concurrent.Volatile
import kotlinx.serialization.Serializable

@Serializable
enum class AppLanguage {
    SYSTEM,
    ENGLISH,
    HEBREW,
}

enum class ResolvedLanguage {
    ENGLISH,
    HEBREW,
}

fun parseAppLanguage(raw: String?): AppLanguage {
    val value = raw?.trim()?.uppercase().orEmpty()
    return AppLanguage.entries.firstOrNull { it.name == value } ?: AppLanguage.SYSTEM
}

fun isHebrewLanguageCode(systemLanguageCode: String?): Boolean {
    val code = systemLanguageCode?.trim()?.lowercase().orEmpty()
    if (code.isEmpty()) return false
    val language = code.substringBefore('-').substringBefore('_')
    return language.startsWith("he") || language.startsWith("iw")
}

fun resolveAppLanguage(language: AppLanguage, systemLanguageCode: String?): ResolvedLanguage = when (language) {
    AppLanguage.ENGLISH -> ResolvedLanguage.ENGLISH
    AppLanguage.HEBREW -> ResolvedLanguage.HEBREW
    AppLanguage.SYSTEM -> if (isHebrewLanguageCode(systemLanguageCode)) {
        ResolvedLanguage.HEBREW
    } else {
        ResolvedLanguage.ENGLISH
    }
}

fun ResolvedLanguage.isHebrew(): Boolean = this == ResolvedLanguage.HEBREW

fun appLanguageSelectorLabel(mode: AppLanguage, uiLanguage: ResolvedLanguage): String = when (mode) {
    AppLanguage.SYSTEM -> if (uiLanguage.isHebrew()) "לפי המכשיר" else "System"
    AppLanguage.ENGLISH -> "English"
    AppLanguage.HEBREW -> "עברית"
}

fun themeModeLabel(mode: ThemeMode, uiLanguage: ResolvedLanguage): String = when (mode) {
    ThemeMode.SYSTEM -> if (uiLanguage.isHebrew()) "לפי המכשיר" else "System"
    ThemeMode.LIGHT -> if (uiLanguage.isHebrew()) "מצב יום" else "Light"
    ThemeMode.DARK -> if (uiLanguage.isHebrew()) "מצב לילה" else "Dark"
}

object AppLocale {
    @Volatile
    var preference: AppLanguage = AppLanguage.SYSTEM

    fun resolved(systemLanguageCode: String): ResolvedLanguage =
        resolveAppLanguage(preference, systemLanguageCode)

    fun isHebrew(systemLanguageCode: String): Boolean = resolved(systemLanguageCode).isHebrew()
}

fun containsHebrew(text: String): Boolean = text.any { it in '\u0590'..'\u05FF' }
