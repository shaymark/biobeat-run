package com.biobeat.run

import com.biobeat.run.domain.Avatars
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AvatarCatalogV119Test {
    /** Catalog as shipped up to v1.18; every one of these must stay available. */
    private val previousCatalog = listOf(
        "🏃", "🚶", "💪", "🔥", "⭐", "🌟", "🎯", "❤️",
        "🏃‍♀️", "🚶‍♀️", "🚴‍♀️", "🏋️‍♀️", "🧘‍♀️", "🤸‍♀️", "🏊‍♀️", "🧗‍♀️", "⛹️‍♀️", "🤾‍♀️", "🏄‍♀️",
        "👩", "👩‍🦰", "👩‍🦱", "👩‍🦳", "👩‍🦲", "👱‍♀️", "👵", "🦸‍♀️",
        "🏃‍♂️", "🚶‍♂️", "🚴‍♂️", "🏋️‍♂️", "🧘‍♂️", "🤸‍♂️", "🏊‍♂️", "🧗‍♂️", "⛹️‍♂️", "🤾‍♂️", "🏄‍♂️",
        "👨", "👨‍🦰", "👨‍🦱", "👨‍🦳", "👨‍🦲", "👱‍♂️", "👴", "🧔", "🦸‍♂️",
        "🧑", "🚴", "🏊", "🧗", "⛹️", "🤾", "🏄", "⚡", "🦁", "🦊", "🦅", "🏅", "🏆", "🥇", "👟", "🎽",
    )

    @Test
    fun allPreviousAvatarsArePreservedInTheirOriginalOrder() {
        previousCatalog.forEach { emoji -> assertTrue(emoji in Avatars.ALL, "Missing previous avatar $emoji") }
        assertEquals(previousCatalog, Avatars.ALL.take(previousCatalog.size))
        previousCatalog.forEach { emoji -> assertEquals(Avatars.ALL, Avatars.pickerChoices(emoji)) }
    }

    @Test
    fun requestedNewEmojisArePresent() {
        listOf("🦌", "🌈", "🏹", "🛹").forEach { emoji ->
            assertTrue(emoji in Avatars.ALL, "Missing requested avatar $emoji")
            assertTrue(Avatars.isKnown(emoji))
        }
        listOf("🏃🏻‍♀️", "🏃🏼‍♀️", "🏃🏽‍♀️", "🏃🏾‍♀️", "🏃🏿‍♀️").forEach { emoji ->
            assertTrue(emoji in Avatars.NEW_V119, "Missing women running skin tone $emoji")
            assertTrue(emoji in Avatars.ALL)
        }
        assertTrue("🏃‍♀️" in Avatars.ALL)
    }

    @Test
    fun catalogHasNoDuplicatesAndZwjEmojisResolveExactly() {
        assertEquals(Avatars.ALL.size, Avatars.ALL.toSet().size)
        assertEquals(previousCatalog.size + Avatars.NEW_V119.size, Avatars.ALL.size)
        // Each skin-tone runner is a distinct entry and is not confused with the base woman runner.
        val runners = listOf("🏃‍♀️", "🏃🏻‍♀️", "🏃🏼‍♀️", "🏃🏽‍♀️", "🏃🏾‍♀️", "🏃🏿‍♀️")
        assertEquals(runners.size, runners.toSet().size)
        runners.forEach { emoji ->
            assertTrue(Avatars.isKnown(emoji))
            assertEquals(Avatars.ALL, Avatars.pickerChoices(emoji))
        }
        // Server stores avatars with a 16 UTF-16 code unit limit; every catalog emoji must fit untruncated.
        Avatars.ALL.forEach { emoji -> assertTrue(emoji.length <= 16, "Avatar too long for server: $emoji") }
        // No Unicode 15.1 facing-right sequences that older fonts may split.
        assertTrue(Avatars.ALL.none { it.contains('\u27A1') })
    }

    @Test
    fun collapsedRowShowsSelectedFirstAndKeepsUnknownSavedAvatars() {
        assertTrue(Avatars.FEATURED.all { it in Avatars.ALL })
        assertEquals(Avatars.FEATURED, Avatars.collapsedChoices(null))
        assertEquals(Avatars.FEATURED, Avatars.collapsedChoices(""))
        val deer = Avatars.collapsedChoices("🦌")
        assertEquals("🦌", deer.first())
        assertEquals(deer.size, deer.toSet().size)
        val uncommon = Avatars.collapsedChoices("🐆")
        assertEquals("🐆", uncommon.first())
        assertTrue(Avatars.FEATURED.all { it in uncommon })
        val unknown = "🫠"
        val withUnknown = Avatars.collapsedChoices(unknown)
        assertEquals(unknown, withUnknown.first())
        assertFalse(Avatars.isKnown(unknown))
        // Selecting in the collapsed row or expanded grid resolves to the same stored value.
        assertTrue(Avatars.pickerChoices("🌈").contains("🌈"))
    }
}
