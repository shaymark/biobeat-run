package com.biobeat.run.workout

import com.biobeat.run.domain.IntervalSpec
import com.biobeat.run.domain.RoutePoint
import com.biobeat.run.domain.WorkoutDefinition
import com.biobeat.run.platform.FileStore
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class ActiveWorkoutCheckpoint(
    val definition: WorkoutDefinition,
    val intervals: List<IntervalSpec>,
    val currentIndex: Int,
    val remainingSec: Int,
    val elapsedInIntervalSec: Int,
    val totalElapsedSec: Int,
    val paused: Boolean,
    val completed: Boolean,
    val skippedWarmup: Boolean,
    val outdoor: Boolean,
    val startedAtMs: Long,
    val lastTickAtMs: Long,
    val totalDistanceMeters: Double,
    val runDistanceMeters: Double,
    val walkDistanceMeters: Double,
    val runDurationSec: Int,
    val walkDurationSec: Int,
    val route: List<RoutePoint> = emptyList(),
    val halfwaySpoken: Boolean = false,
    val lastSpokenPace: Boolean = false,
    val segmentCueIndex: Int = -1,
    val segmentHalfwaySpoken: Boolean = false,
    val lastCountdownSpoken: Int = 0,
    val savedAtMs: Long,
)

interface ActiveWorkoutCheckpointStore {
    fun load(): ActiveWorkoutCheckpoint?
    fun save(checkpoint: ActiveWorkoutCheckpoint)
    fun clear()
}

object NoOpActiveWorkoutCheckpointStore : ActiveWorkoutCheckpointStore {
    override fun load(): ActiveWorkoutCheckpoint? = null
    override fun save(checkpoint: ActiveWorkoutCheckpoint) = Unit
    override fun clear() = Unit
}

class FileActiveWorkoutCheckpointStore(
    private val store: FileStore = FileStore(),
) : ActiveWorkoutCheckpointStore {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    override fun load(): ActiveWorkoutCheckpoint? {
        val raw = store.read(FILE) ?: return null
        if (raw.isBlank()) return null
        return runCatching { json.decodeFromString<ActiveWorkoutCheckpoint>(raw) }.getOrNull()
    }

    override fun save(checkpoint: ActiveWorkoutCheckpoint) {
        runCatching { store.write(FILE, json.encodeToString(checkpoint)) }
    }

    override fun clear() {
        runCatching { store.write(FILE, "") }
    }

    companion object {
        const val FILE = "biobeat-run-active-workout.json"
        const val MAX_AGE_MS: Long = 12L * 60L * 60L * 1000L
    }
}
