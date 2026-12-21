package com.biobeat.run

import com.biobeat.run.domain.Avatars
import com.biobeat.run.domain.UserProfile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AvatarsTest {
    @Test
    fun catalogIsNonEmptyAndUnique() {
        assertTrue(Avatars.ALL.isNotEmpty())
        assertEquals(Avatars.ALL.size, Avatars.ALL.toSet().size)
        assertTrue(Avatars.ALL.all { it.isNotBlank() })
        assertTrue(Avatars.ALL.size >= 40)
    }

    @Test
    fun catalogKeepsEveryLegacyAvatar() {
        Avatars.LEGACY.forEach { emoji ->
            assertTrue(emoji in Avatars.ALL, "Missing legacy avatar $emoji")
            assertTrue(Avatars.isKnown(emoji))
        }
        assertEquals("🏃", Avatars.DEFAULT)
        assertEquals("🏃", UserProfile(name = "בודק", deviceId = "device").avatarEmoji)
        assertTrue(Avatars.DEFAULT in Avatars.LEGACY)
    }

    @Test
    fun catalogIncludesWomenAndDiverseAthletes() {
        val requiredWomen = listOf(
            "🏃‍♀️",
            "🚶‍♀️",
            "🚴‍♀️",
            "🏋️‍♀️",
            "🧘‍♀️",
            "🤸‍♀️",
            "👩",
            "👩‍🦰",
            "👩‍🦱",
            "👩‍🦳",
            "🦸‍♀️",
        )
        requiredWomen.forEach { emoji ->
            assertTrue(emoji in Avatars.WOMEN, "Missing women avatar $emoji")
            assertTrue(emoji in Avatars.ALL, "Women avatar $emoji missing from catalog")
        }
        assertTrue(Avatars.WOMEN.size >= 11)
        assertTrue(Avatars.WOMEN.all { it in Avatars.ALL })
        assertTrue("🏃‍♂️" in Avatars.ALL)
        assertTrue("👨" in Avatars.ALL)
        assertTrue("🦸‍♂️" in Avatars.ALL)
        listOf("⚡", "🔥", "🦁", "🦊", "🦅", "🌟", "🏅").forEach { emoji ->
            assertTrue(emoji in Avatars.ALL, "Missing sporty avatar $emoji")
        }
    }

    @Test
    fun pickerChoicesPreserveSavedAvatarsIncludingUnknownValues() {
        Avatars.LEGACY.forEach { emoji ->
            val choices = Avatars.pickerChoices(emoji)
            assertEquals(Avatars.ALL, choices)
            assertTrue(emoji in choices)
        }
        assertEquals(Avatars.ALL, Avatars.pickerChoices(null))
        assertEquals(Avatars.ALL, Avatars.pickerChoices(""))
        assertEquals(Avatars.ALL, Avatars.pickerChoices("🏃‍♀️"))

        val unknown = "🦄"
        val withUnknown = Avatars.pickerChoices(unknown)
        assertEquals(unknown, withUnknown.first())
        assertTrue(Avatars.ALL.all { it in withUnknown })
        assertEquals(withUnknown.size, withUnknown.toSet().size)
        assertFalse(Avatars.isKnown(unknown))
    }
}
