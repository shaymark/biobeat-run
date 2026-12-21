package com.biobeat.run.data

import com.biobeat.run.domain.CompletedWorkout
import com.biobeat.run.domain.WorkoutKind
import kotlinx.serialization.Serializable
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

@Serializable
data class RemoteWorkout(
    val id: String? = null,
    val localId: String? = null,
    val definitionId: String? = null,
    val planWorkoutId: String? = null,
    val titleHe: String? = null,
    val title: String? = null,
    val kind: String? = null,
    val startedAtMs: Long? = null,
    val endedAtMs: Long? = null,
    val startedAt: String? = null,
    val endedAt: String? = null,
    val durationSec: Int? = null,
    val totalDurationSec: Int? = null,
    val totalDistanceMeters: Double = 0.0,
    val runDistanceMeters: Double = 0.0,
    val walkDistanceMeters: Double = 0.0,
    val runDurationSec: Int = 0,
    val walkDurationSec: Int = 0,
    val outdoor: Boolean? = null,
    val isIndoor: Boolean? = null,
    val week: Int? = null,
    val day: Int? = null,
    val synced: Boolean? = null,
    val remoteId: String? = null,
    val kudosCount: Int = 0,
)

@OptIn(ExperimentalTime::class)
fun parseIsoToEpochMs(value: String?): Long? {
    if (value.isNullOrBlank()) return null
    value.toLongOrNull()?.let { return it }
    return runCatching { Instant.parse(value).toEpochMilliseconds() }.getOrNull()
}

fun RemoteWorkout.toCompletedWorkout(): CompletedWorkout? {
    val local = localId?.takeIf { it.isNotBlank() } ?: id?.takeIf { it.isNotBlank() } ?: return null
    val remote = remoteId?.takeIf { it.isNotBlank() } ?: id?.takeIf { it.isNotBlank() }
    val start = startedAtMs ?: parseIsoToEpochMs(startedAt) ?: 0L
    val end = endedAtMs ?: parseIsoToEpochMs(endedAt) ?: start
    val duration = durationSec
        ?: totalDurationSec
        ?: ((end - start) / 1000L).toInt().coerceAtLeast(0)
    val definition = definitionId?.takeIf { it.isNotBlank() }
        ?: planWorkoutId?.takeIf { it.isNotBlank() }
        ?: local
    val kindEnum = runCatching { WorkoutKind.valueOf((kind ?: "").uppercase()) }.getOrElse {
        when {
            definition.startsWith("w") -> WorkoutKind.PLAN
            definition == "free-run" -> WorkoutKind.FREE_RUN
            else -> WorkoutKind.CUSTOM
        }
    }
    return CompletedWorkout(
        id = local,
        definitionId = definition,
        titleHe = titleHe?.takeIf { it.isNotBlank() } ?: title?.takeIf { it.isNotBlank() } ?: "Workout",
        kind = kindEnum,
        startedAtMs = start,
        endedAtMs = end,
        durationSec = duration,
        totalDistanceMeters = totalDistanceMeters,
        runDistanceMeters = runDistanceMeters,
        walkDistanceMeters = walkDistanceMeters,
        runDurationSec = runDurationSec,
        walkDurationSec = walkDurationSec,
        outdoor = outdoor ?: !(isIndoor ?: false),
        week = week,
        day = day,
        synced = true,
        remoteId = remote,
        kudosCount = kudosCount,
    )
}

fun workoutIdentityKeys(workout: CompletedWorkout): Set<String> =
    setOfNotNull(
        workout.id.takeIf { it.isNotBlank() },
        workout.remoteId?.takeIf { it.isNotBlank() },
    )

fun mergeRestoredWorkouts(
    local: List<CompletedWorkout>,
    restored: List<CompletedWorkout>,
): List<CompletedWorkout> {
    val merged = local.toMutableList()
    val seen = local.flatMap { workoutIdentityKeys(it) }.toMutableSet()
    restored.forEach { incoming ->
        val keys = workoutIdentityKeys(incoming)
        if (keys.isEmpty()) return@forEach
        val matchIndex = merged.indexOfFirst { existing ->
            workoutIdentityKeys(existing).any { it in keys }
        }
        if (matchIndex < 0) {
            merged += incoming
            seen += keys
        } else {
            val existing = merged[matchIndex]
            merged[matchIndex] = existing.copy(
                remoteId = existing.remoteId ?: incoming.remoteId ?: incoming.id.takeIf { it != existing.id },
                synced = existing.synced || incoming.synced,
                kudosCount = maxOf(existing.kudosCount, incoming.kudosCount),
            )
            seen += keys
        }
    }
    return merged.sortedByDescending { it.startedAtMs }
}
