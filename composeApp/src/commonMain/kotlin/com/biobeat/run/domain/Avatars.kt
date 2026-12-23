package com.biobeat.run.domain

object Avatars {
    const val DEFAULT = "🏃"

    val LEGACY: List<String> = listOf("🏃", "🚶", "💪", "🔥", "⭐", "🌟", "🎯", "❤️")

    val WOMEN: List<String> = listOf(
        "🏃‍♀️",
        "🚶‍♀️",
        "🚴‍♀️",
        "🏋️‍♀️",
        "🧘‍♀️",
        "🤸‍♀️",
        "🏊‍♀️",
        "🧗‍♀️",
        "⛹️‍♀️",
        "🤾‍♀️",
        "🏄‍♀️",
        "👩",
        "👩‍🦰",
        "👩‍🦱",
        "👩‍🦳",
        "👩‍🦲",
        "👱‍♀️",
        "👵",
        "🦸‍♀️",
    )

    val MEN: List<String> = listOf(
        "🏃‍♂️",
        "🚶‍♂️",
        "🚴‍♂️",
        "🏋️‍♂️",
        "🧘‍♂️",
        "🤸‍♂️",
        "🏊‍♂️",
        "🧗‍♂️",
        "⛹️‍♂️",
        "🤾‍♂️",
        "🏄‍♂️",
        "👨",
        "👨‍🦰",
        "👨‍🦱",
        "👨‍🦳",
        "👨‍🦲",
        "👱‍♂️",
        "👴",
        "🧔",
        "🦸‍♂️",
    )

    private val ORIGINAL: List<String> = (
        LEGACY +
            WOMEN +
            MEN +
            listOf(
                "🧑",
                "🚴",
                "🏊",
                "🧗",
                "⛹️",
                "🤾",
                "🏄",
                "⚡",
                "🦁",
                "🦊",
                "🦅",
                "🏅",
                "🏆",
                "🥇",
                "👟",
                "🎽",
            )
        ).distinct()

    /**
     * v1.19 additions: deer, rainbow / bow & arrow, women running in skin tones, skateboarding and a few
     * related sport/nature emojis. Appended after the original catalog so existing avatars keep their place.
     */
    val NEW_V119: List<String> = listOf(
        "🦌",
        "🌈",
        "🏹",
        "🛹",
        "🏃🏻‍♀️",
        "🏃🏼‍♀️",
        "🏃🏽‍♀️",
        "🏃🏾‍♀️",
        "🏃🏿‍♀️",
        "🛼",
        "🐺",
        "🦋",
        "🐆",
        "🥾",
    )

    /** Emojis shown in the single quick row while the picker is collapsed. */
    val FEATURED: List<String> = listOf("🏃", "🏃‍♀️", "🏃‍♂️", "🦌", "🌈", "🏹", "🛹", "🔥")

    val ALL: List<String> = (ORIGINAL + NEW_V119).distinct()

    fun isKnown(emoji: String): Boolean = emoji in ALL

    /**
     * Quick row for the collapsed picker: the saved/selected avatar first (if any), then featured emojis.
     * A saved avatar that is not in the catalog is kept, so existing users never lose their choice.
     */
    fun collapsedChoices(selected: String?): List<String> {
        val current = selected?.takeIf { it.isNotBlank() }
        return ((if (current != null) listOf(current) else emptyList()) + FEATURED).distinct()
    }

    fun pickerChoices(saved: String?): List<String> {
        val current = saved?.takeIf { it.isNotBlank() } ?: return ALL
        return if (current in ALL) ALL else listOf(current) + ALL
    }
}
