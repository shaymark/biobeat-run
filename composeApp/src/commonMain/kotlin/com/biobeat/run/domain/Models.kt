package com.biobeat.run.domain

import kotlinx.serialization.Serializable

@Serializable
enum class IntervalPhase {
    WARMUP,
    RUN,
    WALK,
    COOLDOWN,
    FREE_RUN,
}

@Serializable
enum class WorkoutKind {
    PLAN,
    CUSTOM,
    FREE_RUN,
    TEAM_EXTRA,
}

const val OPEN_ENDED_DURATION_SEC = 12 * 3600

@Serializable
data class IntervalSpec(
    val phase: IntervalPhase,
    val durationSec: Int,
    val setIndex: Int? = null,
    val totalSets: Int? = null,
) {
    fun isOpenEnded(): Boolean = phase == IntervalPhase.FREE_RUN || durationSec >= OPEN_ENDED_DURATION_SEC
}

@Serializable
data class WorkoutDefinition(
    val id: String,
    val titleHe: String,
    val titleEn: String = "",
    val subtitleHe: String = "",
    val subtitleEn: String = "",
    val kind: WorkoutKind = WorkoutKind.PLAN,
    val week: Int? = null,
    val day: Int? = null,
    val runMin: Int = 0,
    val walkMin: Int = 0,
    val repeats: Int = 0,
    val warmupMin: Int = 0,
    val cooldownMin: Int = 0,
    val continuousRunMin: Int = 0,
    val totalMin: Int = 0,
    val runTotalMin: Int = 0,
    val isGroup: Boolean = false,
    val isAssessment: Boolean = false,
    val isFlexible: Boolean = false,
    val notesHe: String = "",
    val notesEn: String = "",
    val includeWarmupCooldown: Boolean = true,
) {
    fun buildIntervals(withWarmupCooldown: Boolean = includeWarmupCooldown): List<IntervalSpec> {
        if (kind == WorkoutKind.FREE_RUN) {
            return listOf(IntervalSpec(IntervalPhase.FREE_RUN, durationSec = Int.MAX_VALUE / 4))
        }
        val intervals = mutableListOf<IntervalSpec>()
        val warmup = if (withWarmupCooldown) warmupMin else 0
        val cooldown = if (withWarmupCooldown) cooldownMin else 0
        if (warmup > 0) {
            intervals += IntervalSpec(IntervalPhase.WARMUP, warmup * 60)
        }
        if (continuousRunMin > 0) {
            intervals += IntervalSpec(IntervalPhase.RUN, continuousRunMin * 60, setIndex = 1, totalSets = 1)
        } else {
            repeat(repeats.coerceAtLeast(0)) { index ->
                if (runMin > 0) {
                    intervals += IntervalSpec(
                        phase = IntervalPhase.RUN,
                        durationSec = runMin * 60,
                        setIndex = index + 1,
                        totalSets = repeats,
                    )
                }
                if (walkMin > 0) {
                    intervals += IntervalSpec(
                        phase = IntervalPhase.WALK,
                        durationSec = walkMin * 60,
                        setIndex = index + 1,
                        totalSets = repeats,
                    )
                }
            }
        }
        if (cooldown > 0) {
            intervals += IntervalSpec(IntervalPhase.COOLDOWN, cooldown * 60)
        }
        return intervals
    }
}

@Serializable
data class RoutePoint(
    val lat: Double,
    val lon: Double,
    val phase: IntervalPhase,
    val timestampMs: Long,
    val accuracyMeters: Float? = null,
    val speedMps: Float? = null,
    val provider: String? = null,
)

@Serializable
data class CompletedWorkout(
    val id: String,
    val definitionId: String,
    val titleHe: String,
    val kind: WorkoutKind,
    val startedAtMs: Long,
    val endedAtMs: Long,
    val durationSec: Int,
    val totalDistanceMeters: Double,
    val runDistanceMeters: Double,
    val walkDistanceMeters: Double,
    val runDurationSec: Int,
    val walkDurationSec: Int,
    val outdoor: Boolean,
    val route: List<RoutePoint> = emptyList(),
    val week: Int? = null,
    val day: Int? = null,
    val synced: Boolean = false,
    val remoteId: String? = null,
    val kudosCount: Int = 0,
)

@Serializable
data class UserProfile(
    val name: String,
    val department: String = "",
    val avatarEmoji: String = "🏃",
    val avatarColor: String = "#00B4D8",
    val deviceId: String,
    val token: String? = null,
    val userId: String? = null,
    val email: String? = null,
) {
    val hasVerifiedEmail: Boolean
        get() = !email.isNullOrBlank()
}

@Serializable
data class CustomWorkoutDraft(
    val id: String,
    val title: String,
    val warmupMin: Int,
    val runMin: Int,
    val walkMin: Int,
    val repeats: Int,
    val cooldownMin: Int,
)

fun CustomWorkoutDraft.toDefinition(): WorkoutDefinition {
    val intervalMin = (runMin + walkMin) * repeats
    return WorkoutDefinition(
        id = id,
        titleHe = title,
        subtitleHe = "אימון מותאם אישית",
        subtitleEn = "Custom workout",
        titleEn = title,
        kind = WorkoutKind.CUSTOM,
        runMin = runMin,
        walkMin = walkMin,
        repeats = repeats,
        warmupMin = warmupMin,
        cooldownMin = cooldownMin,
        totalMin = warmupMin + intervalMin + cooldownMin,
        runTotalMin = runMin * repeats,
        includeWarmupCooldown = true,
    )
}

data class SpeedStats(
    val distanceMeters: Double,
    val durationSec: Int,
) {
    val kmh: Double
        get() = if (durationSec <= 0) 0.0 else (distanceMeters / 1000.0) / (durationSec / 3600.0)

    val paceMinPerKm: Double
        get() = if (distanceMeters <= 1.0) 0.0 else (durationSec / 60.0) / (distanceMeters / 1000.0)
}

fun overallAverageKmh(distanceMeters: Double, elapsedSec: Int): Double {
    if (elapsedSec <= 0 || distanceMeters <= 0.0 || distanceMeters.isNaN()) return 0.0
    return (distanceMeters / 1000.0) / (elapsedSec / 3600.0)
}

fun formatFreeRunPace(distanceMeters: Double, elapsedSec: Int): String {
    val km = distanceMeters / 1000.0
    if (km < 0.02 || elapsedSec <= 0) return "--:--"
    val kmh = overallAverageKmh(distanceMeters, elapsedSec)
    if (kmh <= 0.0 || kmh.isNaN() || kmh.isInfinite()) return "--:--"
    val paceMinPerKm = (elapsedSec / 60.0) / km
    if (paceMinPerKm <= 0.0 || paceMinPerKm.isNaN() || paceMinPerKm.isInfinite()) return "--:--"
    val totalSec = (paceMinPerKm * 60).toInt()
    val min = totalSec / 60
    val sec = totalSec % 60
    return "$min:${sec.toString().padStart(2, '0')}"
}

fun formatPace(paceMinPerKm: Double, hebrew: Boolean = true): String {
    if (paceMinPerKm <= 0.0 || paceMinPerKm.isNaN() || paceMinPerKm.isInfinite()) return "—"
    val totalSec = (paceMinPerKm * 60).toInt()
    val min = totalSec / 60
    val sec = totalSec % 60
    val unit = if (hebrew) "דק'/ק\"מ" else "min/km"
    return "$min:${sec.toString().padStart(2, '0')} $unit"
}

fun formatKmh(kmh: Double, hebrew: Boolean = true): String {
    if (kmh <= 0.0 || kmh.isNaN()) return "—"
    val rounded = (kmh * 10).toInt() / 10.0
    val unit = if (hebrew) "קמ\"ש" else "km/h"
    return "$rounded $unit"
}

fun formatDistanceKm(meters: Double, hebrew: Boolean = true): String {
    val km = meters / 1000.0
    val rounded = (km * 100).toInt() / 100.0
    val unit = if (hebrew) "ק\"מ" else "km"
    return "$rounded $unit"
}

fun formatDuration(totalSec: Int): String {
    val sec = totalSec.coerceAtLeast(0)
    val h = sec / 3600
    val m = (sec % 3600) / 60
    val s = sec % 60
    return if (h > 0) {
        "$h:${m.toString().padStart(2, '0')}:${s.toString().padStart(2, '0')}"
    } else {
        "${m.toString().padStart(2, '0')}:${s.toString().padStart(2, '0')}"
    }
}

fun phaseLabelHe(phase: IntervalPhase): String = phaseLabel(phase, hebrew = true)

fun phaseLabel(phase: IntervalPhase, hebrew: Boolean): String = when (phase) {
    IntervalPhase.WARMUP -> if (hebrew) "חימום" else "Warm-up"
    IntervalPhase.RUN -> if (hebrew) "ריצה קלה" else "Easy run"
    IntervalPhase.WALK -> if (hebrew) "הליכה" else "Walk"
    IntervalPhase.COOLDOWN -> if (hebrew) "שחרור" else "Cool-down"
    IntervalPhase.FREE_RUN -> if (hebrew) "ריצה חופשית" else "Free run"
}
