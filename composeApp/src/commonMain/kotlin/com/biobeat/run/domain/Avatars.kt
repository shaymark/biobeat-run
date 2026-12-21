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

    val ALL: List<String> = (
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

    fun isKnown(emoji: String): Boolean = emoji in ALL

    fun pickerChoices(saved: String?): List<String> {
        val current = saved?.takeIf { it.isNotBlank() } ?: return ALL
        return if (current in ALL) ALL else listOf(current) + ALL
    }
}
