package com.biobeat.run

import com.biobeat.run.domain.STRETCH_PAGE_HOST
import com.biobeat.run.domain.STRETCH_PAGE_URL
import com.biobeat.run.domain.isAllowedStretchNavigation
import com.biobeat.run.domain.stretchEmbedUrl
import com.biobeat.run.ui.englishAppStrings
import com.biobeat.run.ui.hebrewAppStrings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StretchUrlTest {
    @Test
    fun stretchEmbedUrlIncludesEmbedThemeAndLanguage() {
        assertEquals(
            "https://biobeat-run.vercel.app/stretch?embed=1&theme=dark&lang=he",
            stretchEmbedUrl(darkTheme = true, hebrew = true),
        )
        assertEquals(
            "https://biobeat-run.vercel.app/stretch?embed=1&theme=dark&lang=en",
            stretchEmbedUrl(darkTheme = true, hebrew = false),
        )
        assertEquals(
            "https://biobeat-run.vercel.app/stretch?embed=1&theme=light&lang=he",
            stretchEmbedUrl(darkTheme = false, hebrew = true),
        )
        assertEquals(
            "https://biobeat-run.vercel.app/stretch?embed=1&theme=light&lang=en",
            stretchEmbedUrl(darkTheme = false, hebrew = false),
        )
        assertTrue(stretchEmbedUrl(darkTheme = true, hebrew = true).startsWith("$STRETCH_PAGE_URL?"))
        assertTrue(stretchEmbedUrl(darkTheme = false, hebrew = false).contains("embed=1"))
    }

    @Test
    fun stretchNavigationStaysOnBiobeatHost() {
        assertTrue(isAllowedStretchNavigation(stretchEmbedUrl(darkTheme = true, hebrew = true)))
        assertTrue(isAllowedStretchNavigation("https://$STRETCH_PAGE_HOST/stretch"))
        assertTrue(isAllowedStretchNavigation("https://$STRETCH_PAGE_HOST/"))
        assertFalse(isAllowedStretchNavigation("https://example.com/stretch"))
        assertFalse(isAllowedStretchNavigation("https://biobeat-run-api.vercel.app/"))
        assertFalse(isAllowedStretchNavigation(null))
        assertFalse(isAllowedStretchNavigation(""))
    }

    @Test
    fun stretchStringsAreLocalizedInHebrewAndEnglish() {
        val hebrew = hebrewAppStrings()
        val english = englishAppStrings()
        assertEquals("עכשיו מתיחות", hebrew.stretchNow)
        assertEquals("Stretch Now", english.stretchNow)
        assertEquals("4 מתיחות קצרות לשחרור אחרי הריצה", hebrew.stretchNowSubtitle)
        assertEquals("4 quick post-run stretches", english.stretchNowSubtitle)
        assertEquals("סיום", hebrew.stretchDone)
        assertEquals("Done", english.stretchDone)
        assertEquals("פתח בדפדפן", hebrew.stretchOpenInBrowser)
        assertEquals("Open in browser", english.stretchOpenInBrowser)
        assertEquals("טוען מתיחות…", hebrew.stretchLoading)
        assertEquals("Loading stretches…", english.stretchLoading)
        assertEquals("אין חיבור. בדקו את הרשת ונסו שוב.", hebrew.stretchOffline)
        assertEquals("No connection. Check your network and try again.", english.stretchOffline)
        assertEquals("נסה שוב", hebrew.stretchRetry)
        assertEquals("Try again", english.stretchRetry)
        assertTrue(hebrew.stretchNow.any { it in '\u0590'..'\u05FF' })
        assertFalse(english.stretchNow.any { it in '\u0590'..'\u05FF' })
        assertFalse(english.stretchNowSubtitle.any { it in '\u0590'..'\u05FF' })
    }
}
