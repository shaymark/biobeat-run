package com.biobeat.run.radio

enum class RadioCategory {
    ISRAELI,
    RUNNING,
}

data class RadioStation(
    val id: String,
    val nameHe: String,
    val subtitleHe: String,
    val category: RadioCategory,
    val streamUrl: String,
    val fallbackUrl: String? = null,
)

object RadioStations {
    val all: List<RadioStation> = listOf(
        // תחנות ישראליות (אומתו בשידור חי)
        RadioStation(
            id = "galgalatz",
            nameHe = "גלגלצ",
            subtitleHe = "להיטים ומוזיקה ישראלית ולועזית",
            category = RadioCategory.ISRAELI,
            streamUrl = "https://glzwizzlv.bynetcdn.com/glglz_mp3",
        ),
        RadioStation(
            id = "eco99fm",
            nameHe = "Eco 99FM",
            subtitleHe = "מוזיקה רצופה וסטים לאימון",
            category = RadioCategory.ISRAELI,
            streamUrl = "https://99.livecdn.biz/99fm_aac",
            fallbackUrl = "https://eco01.livecdn.biz/ecolive/99fm_aac/icecast.audio",
        ),
        RadioStation(
            id = "kan88",
            nameHe = "כאן 88",
            subtitleHe = "רוק, אינדי ואלטרנטיבי",
            category = RadioCategory.ISRAELI,
            streamUrl = "https://playerservices.streamtheworld.com/api/livestream-redirect/KAN_88.mp3",
        ),
        RadioStation(
            id = "radius100fm",
            nameHe = "רדיוס 100FM",
            subtitleHe = "להיטים עכשוויים ודאנס",
            category = RadioCategory.ISRAELI,
            streamUrl = "https://cdn.cybercdn.live/Radios_100FM/Audio/icecast.audio",
        ),
        RadioStation(
            id = "kangimmel",
            nameHe = "כאן גימל",
            subtitleHe = "מוזיקה ישראלית בלבד",
            category = RadioCategory.ISRAELI,
            streamUrl = "https://playerservices.streamtheworld.com/api/livestream-redirect/KAN_GIMMEL.mp3",
        ),
        RadioStation(
            id = "telaviv102fm",
            nameHe = "רדיו תל אביב 102FM",
            subtitleHe = "מוזיקה קצבית ותוכניות",
            category = RadioCategory.ISRAELI,
            streamUrl = "https://102.livecdn.biz/102fm_aac",
        ),
        // מוזיקת ריצה ואימון (אומתו בשידור חי)
        RadioStation(
            id = "energy98",
            nameHe = "Energy 98 — דאנס וריצה",
            subtitleHe = "ביטים קצביים לריצה ואירובי",
            category = RadioCategory.RUNNING,
            streamUrl = "https://listen.181fm.com/181-energy98_128k.mp3",
        ),
        RadioStation(
            id = "power181",
            nameHe = "Power 181 — להיטי אימון",
            subtitleHe = "טופ 40 ופופ אנרגטי",
            category = RadioCategory.RUNNING,
            streamUrl = "https://listen.181fm.com/181-power_128k.mp3",
        ),
        RadioStation(
            id = "nightride",
            nameHe = "Nightride FM — סינת׳ווייב",
            subtitleHe = "אלקטרוני מהיר וקצב קבוע",
            category = RadioCategory.RUNNING,
            streamUrl = "https://stream.nightride.fm/nightride.mp3",
        ),
        RadioStation(
            id = "beatblender",
            nameHe = "SomaFM Beat Blender",
            subtitleHe = "האוס ואלקטרוניקה חלקה",
            category = RadioCategory.RUNNING,
            streamUrl = "https://ice1.somafm.com/beatblender-128-mp3",
        ),
        RadioStation(
            id = "rprock",
            nameHe = "Radio Paradise Rock",
            subtitleHe = "רוק אנרגטי בלי פרסומות",
            category = RadioCategory.RUNNING,
            streamUrl = "https://stream.radioparadise.com/rock-128",
        ),
    )

    val defaultStation: RadioStation get() = all.first()

    fun byCategory(category: RadioCategory): List<RadioStation> =
        all.filter { it.category == category }

    fun byId(id: String?): RadioStation? =
        if (id.isNullOrBlank()) null else all.firstOrNull { it.id == id }
}
