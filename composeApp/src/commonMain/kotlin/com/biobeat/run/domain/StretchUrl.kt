package com.biobeat.run.domain

/** Shared post-run stretching page hosted on the Biobeat Run website. */
const val STRETCH_PAGE_URL = "https://biobeat-run.vercel.app/stretch"

const val STRETCH_PAGE_HOST = "biobeat-run.vercel.app"

/**
 * Builds the in-app stretching URL with embed chrome hidden and the current
 * theme / language applied.
 */
fun stretchEmbedUrl(darkTheme: Boolean, hebrew: Boolean): String {
    val theme = if (darkTheme) "dark" else "light"
    val lang = if (hebrew) "he" else "en"
    return "$STRETCH_PAGE_URL?embed=1&theme=$theme&lang=$lang"
}

/** Keep navigations on the Biobeat Run website inside the in-app WebView. */
fun isAllowedStretchNavigation(url: String?): Boolean {
    val raw = url?.trim().orEmpty()
    if (raw.isEmpty()) return false
    val withoutScheme = raw.substringAfter("://", missingDelimiterValue = raw)
    val host = withoutScheme.substringBefore('/').substringBefore('?').substringBefore('#')
        .substringAfter('@')
        .substringBefore(':')
        .lowercase()
    return host == STRETCH_PAGE_HOST
}
