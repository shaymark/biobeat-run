package com.biobeat.run.domain

private val versionPattern = Regex("^\\d+(\\.\\d+)*$")


/** The app version of this build. Keep in sync with versionName / CFBundleShortVersionString. */
const val APP_VERSION_NAME = "1.22.0"

/** Short label shown in the profile screen, e.g. "v1.18". */
val APP_VERSION_LABEL: String = "v" + normalizeVersion(APP_VERSION_NAME).split(".").let { parts ->
    if (parts.size >= 3 && parts.last() == "0") parts.dropLast(1).joinToString(".") else parts.joinToString(".")
}

const val WEBSITE_URL = "https://biobeat-run.vercel.app/"

/**
 * Normalizes a version string: trims, strips a leading "v"/"V" and any pre-release/build suffix,
 * and drops trailing ".0" parts, so "v1.20", "1.20.0" and " 1.20 " all become "1.20".
 * Returns "" for blank or malformed input.
 */
fun normalizeVersion(raw: String?): String {
    var s = raw?.trim() ?: return ""
    if (s.startsWith("v") || s.startsWith("V")) s = s.substring(1).trim()
    s = s.substringBefore("-").substringBefore("+").trim()
    if (s.isEmpty() || !versionPattern.matches(s)) return ""
    val parts = s.split(".").map { it.trimStart('0').ifEmpty { "0" } }.toMutableList()
    while (parts.size > 1 && parts.last() == "0") parts.removeAt(parts.size - 1)
    return parts.joinToString(".")
}

private fun versionParts(normalized: String): List<Long> = normalized.split(".").map { it.toLongOrNull() ?: 0L }

/** Numeric part-by-part comparison. False when either version is blank or malformed, or they are equal. */
fun isNewerVersion(latest: String?, current: String?): Boolean {
    val l = normalizeVersion(latest)
    val c = normalizeVersion(current)
    if (l.isEmpty() || c.isEmpty()) return false
    val lp = versionParts(l)
    val cp = versionParts(c)
    for (i in 0 until maxOf(lp.size, cp.size)) {
        val a = lp.getOrElse(i) { 0L }
        val b = cp.getOrElse(i) { 0L }
        if (a != b) return a > b
    }
    return false
}

/** Show the update popup only for a version newer than this build that the user has not dismissed yet. */
fun shouldShowUpdateDialog(latest: String?, current: String, dismissedVersion: String?): Boolean {
    if (!isNewerVersion(latest, current)) return false
    val dismissed = normalizeVersion(dismissedVersion)
    return dismissed.isEmpty() || dismissed != normalizeVersion(latest)
}
