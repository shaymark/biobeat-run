package com.biobeat.run

import com.biobeat.run.data.PersistedState
import com.biobeat.run.data.decodeLanguagePreference
import com.biobeat.run.data.encodeLanguagePreference
import com.biobeat.run.domain.AppLanguage
import com.biobeat.run.domain.ResolvedLanguage
import com.biobeat.run.domain.TrainingPlan
import com.biobeat.run.domain.appLanguageSelectorLabel
import com.biobeat.run.domain.containsHebrew
import com.biobeat.run.domain.parseAppLanguage
import com.biobeat.run.domain.resolveAppLanguage
import com.biobeat.run.ui.appStringsFor
import com.biobeat.run.ui.englishAppStrings
import com.biobeat.run.ui.hebrewAppStrings
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppLanguageTest {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Test
    fun appLanguageDefaultsToSystemWhenMissing() {
        assertEquals(AppLanguage.SYSTEM, PersistedState().appLanguage)
        assertEquals(AppLanguage.SYSTEM, decodeLanguagePreference(null))
        assertEquals(AppLanguage.SYSTEM, decodeLanguagePreference(""))
        assertEquals(AppLanguage.SYSTEM, parseAppLanguage("unknown"))
        assertEquals(AppLanguage.SYSTEM, json.decodeFromString<PersistedState>("{}").appLanguage)
    }

    @Test
    fun systemLanguageResolvesHebrewForHeAndIwAndEnglishOtherwise() {
        assertEquals(ResolvedLanguage.HEBREW, resolveAppLanguage(AppLanguage.SYSTEM, "he"))
        assertEquals(ResolvedLanguage.HEBREW, resolveAppLanguage(AppLanguage.SYSTEM, "HE"))
        assertEquals(ResolvedLanguage.HEBREW, resolveAppLanguage(AppLanguage.SYSTEM, "he-IL"))
        assertEquals(ResolvedLanguage.HEBREW, resolveAppLanguage(AppLanguage.SYSTEM, "iw"))
        assertEquals(ResolvedLanguage.HEBREW, resolveAppLanguage(AppLanguage.SYSTEM, "iw-IL"))
        assertEquals(ResolvedLanguage.ENGLISH, resolveAppLanguage(AppLanguage.SYSTEM, "en"))
        assertEquals(ResolvedLanguage.ENGLISH, resolveAppLanguage(AppLanguage.SYSTEM, "en-US"))
        assertEquals(ResolvedLanguage.ENGLISH, resolveAppLanguage(AppLanguage.SYSTEM, "fr"))
        assertEquals(ResolvedLanguage.ENGLISH, resolveAppLanguage(AppLanguage.SYSTEM, "fr-FR"))
        assertEquals(ResolvedLanguage.ENGLISH, resolveAppLanguage(AppLanguage.SYSTEM, ""))
        assertEquals(ResolvedLanguage.ENGLISH, resolveAppLanguage(AppLanguage.SYSTEM, null))
        assertEquals(ResolvedLanguage.ENGLISH, resolveAppLanguage(AppLanguage.SYSTEM, "   "))
    }

    @Test
    fun explicitEnglishAndHebrewOverrideSystemLocale() {
        assertEquals(ResolvedLanguage.ENGLISH, resolveAppLanguage(AppLanguage.ENGLISH, "he"))
        assertEquals(ResolvedLanguage.ENGLISH, resolveAppLanguage(AppLanguage.ENGLISH, "iw"))
        assertEquals(ResolvedLanguage.ENGLISH, resolveAppLanguage(AppLanguage.ENGLISH, "fr"))
        assertEquals(ResolvedLanguage.HEBREW, resolveAppLanguage(AppLanguage.HEBREW, "en"))
        assertEquals(ResolvedLanguage.HEBREW, resolveAppLanguage(AppLanguage.HEBREW, "fr"))
        assertEquals(ResolvedLanguage.HEBREW, resolveAppLanguage(AppLanguage.HEBREW, ""))
    }

    @Test
    fun languagePreferenceRoundTripsAndSurvivesReloadFromStorageMap() {
        AppLanguage.entries.forEach { language ->
            val encodedPreference = encodeLanguagePreference(language)
            assertEquals(language, decodeLanguagePreference(encodedPreference))
            assertEquals(language, parseAppLanguage(language.name.lowercase()))

            val encodedState = json.encodeToString(PersistedState(appLanguage = language))
            val decodedState = json.decodeFromString<PersistedState>(encodedState)
            assertEquals(language, decodedState.appLanguage)
        }

        val storage = mutableMapOf<String, String>()
        fun save(language: AppLanguage) {
            storage["biobeat-run-language.json"] = encodeLanguagePreference(language)
        }
        fun load(): AppLanguage = decodeLanguagePreference(storage["biobeat-run-language.json"])

        assertEquals(AppLanguage.SYSTEM, load())
        save(AppLanguage.ENGLISH)
        assertEquals(AppLanguage.ENGLISH, load())
        save(AppLanguage.HEBREW)
        assertEquals(AppLanguage.HEBREW, load())
        save(AppLanguage.SYSTEM)
        assertEquals(AppLanguage.SYSTEM, load())
    }

    @Test
    fun languageSelectorLabelsMatchEnglishAndHebrewCopy() {
        assertEquals("System", appLanguageSelectorLabel(AppLanguage.SYSTEM, ResolvedLanguage.ENGLISH))
        assertEquals("English", appLanguageSelectorLabel(AppLanguage.ENGLISH, ResolvedLanguage.ENGLISH))
        assertEquals("עברית", appLanguageSelectorLabel(AppLanguage.HEBREW, ResolvedLanguage.ENGLISH))
        assertEquals("לפי המכשיר", appLanguageSelectorLabel(AppLanguage.SYSTEM, ResolvedLanguage.HEBREW))
        assertEquals("English", appLanguageSelectorLabel(AppLanguage.ENGLISH, ResolvedLanguage.HEBREW))
        assertEquals("עברית", appLanguageSelectorLabel(AppLanguage.HEBREW, ResolvedLanguage.HEBREW))
    }

    @Test
    fun trainingTipsTitleDoesNotMentionPoster() {
        assertEquals("טיפים לאימון", TrainingPlan.tipsTitle(hebrew = true))
        assertEquals("Training Tips", TrainingPlan.tipsTitle(hebrew = false))
        assertEquals("טיפים לאימון", hebrewAppStrings().trainingTips)
        assertEquals("Training Tips", englishAppStrings().trainingTips)
        assertFalse(TrainingPlan.TIPS_TITLE_HE.contains("מהפוסטר"))
        assertFalse(TrainingPlan.TIPS_TITLE_EN.contains("poster", ignoreCase = true))
        assertFalse(hebrewAppStrings().trainingTips.contains("מהפוסטר"))
        assertFalse(englishAppStrings().trainingTips.contains("poster", ignoreCase = true))
        assertFalse(TrainingPlan.tipsHe.any { it.contains("מהפוסטר") })
        assertFalse(TrainingPlan.tipsEn.any { it.contains("poster", ignoreCase = true) })
    }

    @Test
    fun englishCatalogAndPlanCopyDoNotLeakHebrew() {
        val english = appStringsFor(ResolvedLanguage.ENGLISH)
        val englishValues = listOf(
            english.tabHome, english.tabPlan, english.tabHistory, english.tabTeam,
            english.back, english.profile, english.appearance, english.language,
            english.startWorkout, english.trainingTips, english.trainingPlan,
            english.liveWorkout, english.workoutSummary, english.historyTitle,
            english.stretchNow, english.stretchNowSubtitle, english.stretchDone,
            english.stretchOpenInBrowser, english.stretchLoading, english.stretchOffline,
            english.stretchRetry,
            english.teamTitle, english.loginTitle, english.verifyTitle,
            english.setupProfile, english.editProfile, english.leaveWorkoutTitle,
            english.emptyHistory, english.noServerConnection, english.tipsSubtitle,
        )
        englishValues.forEach { value ->
            assertFalse(containsHebrew(value), "English string leaked Hebrew: $value")
        }
        assertFalse(containsHebrew(TrainingPlan.programTitle(false)))
        assertFalse(containsHebrew(TrainingPlan.programSubtitle(false)))
        assertFalse(containsHebrew(TrainingPlan.slogan(false)))
        assertFalse(containsHebrew(TrainingPlan.welcome(false)))
        TrainingPlan.tipsEn.forEach { assertFalse(containsHebrew(it), it) }
        TrainingPlan.workouts.forEach { workout ->
            assertFalse(containsHebrew(workout.titleEn), workout.titleEn)
            assertFalse(containsHebrew(workout.subtitleEn), workout.subtitleEn)
            assertFalse(containsHebrew(workout.notesEn), workout.notesEn)
        }
        TrainingPlan.assessmentFollowUpPresets().forEach { workout ->
            assertFalse(containsHebrew(workout.titleEn), workout.titleEn)
            assertFalse(containsHebrew(workout.subtitleEn), workout.subtitleEn)
        }
        assertTrue(containsHebrew(hebrewAppStrings().trainingTips))
        assertTrue(containsHebrew(TrainingPlan.tipsTitle(true)))
    }
}
