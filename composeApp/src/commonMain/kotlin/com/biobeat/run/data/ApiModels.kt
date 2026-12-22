package com.biobeat.run.data

import kotlinx.serialization.Serializable

@Serializable
data class JoinRequest(
    val name: String,
    val department: String = "",
    val avatarEmoji: String,
    val avatarColor: String,
    val deviceId: String,
)

@Serializable
data class JoinResponse(
    val user: RemoteUser,
    val token: String,
)

@Serializable
data class RemoteUser(
    val id: String,
    val name: String = "",
    val department: String = "",
    val avatarEmoji: String = "🏃",
    val avatarColor: String = "#00B4D8",
    val email: String? = null,
    val joinedAt: String? = null,
)

@Serializable
data class ApiErrorBody(
    val ok: Boolean = false,
    val error: String? = null,
)

@Serializable
data class AuthRequestCodeRequest(
    val email: String,
)

@Serializable
data class AuthRequestCodeResponse(
    val ok: Boolean = false,
    val email: String? = null,
    val expiresInSec: Int = 600,
    val error: String? = null,
)

@Serializable
data class AuthVerifyCodeRequest(
    val email: String,
    val code: String,
    val deviceId: String,
    val existingToken: String? = null,
)

@Serializable
data class AuthVerifyCodeResponse(
    val ok: Boolean = false,
    val isNewUser: Boolean = false,
    val needsProfileSetup: Boolean = false,
    val email: String? = null,
    val token: String? = null,
    val user: RemoteUser? = null,
    val workouts: List<RemoteWorkout> = emptyList(),
    val error: String? = null,
)

@Serializable
data class ProfileUpdateRequest(
    val name: String,
    val department: String = "",
    val avatarEmoji: String,
    val avatarColor: String,
)

@Serializable
data class ProfileUpdateResponse(
    val ok: Boolean = false,
    val user: RemoteUser? = null,
    val error: String? = null,
)

@Serializable
data class WorkoutSyncRequest(
    val localId: String,
    val titleHe: String,
    val definitionId: String,
    val kind: String,
    val startedAtMs: Long,
    val endedAtMs: Long,
    val durationSec: Int,
    val totalDistanceMeters: Double,
    val runDistanceMeters: Double,
    val walkDistanceMeters: Double,
    val runDurationSec: Int,
    val walkDurationSec: Int,
    val avgRunKmh: Double,
    val avgWalkKmh: Double,
    val outdoor: Boolean,
    val week: Int? = null,
    val day: Int? = null,
)

@Serializable
data class WorkoutSyncResponse(
    val id: String? = null,
    val ok: Boolean = true,
    val error: String? = null,
)

@Serializable
data class LeaderboardResponse(
    val teamStats: TeamStats = TeamStats(),
    val members: List<LeaderboardMember> = emptyList(),
    val feed: List<FeedItem> = emptyList(),
    /** null = server did not evaluate a token; false = the sent token is stale/invalid. */
    val tokenValid: Boolean? = null,
)

@Serializable
data class TeamStats(
    val weeklyKm: Double = 0.0,
    val weeklyWorkouts: Int = 0,
    val weeklyGoalKm: Double = 80.0,
    val weeklyGoalWorkouts: Int = 30,
    val memberCount: Int = 0,
)

@Serializable
data class LeaderboardMember(
    val id: String,
    val name: String,
    val department: String = "",
    val avatarEmoji: String = "🏃",
    val avatarColor: String = "#00B4D8",
    val planAdherencePct: Int = 0,
    val planWorkoutsCompleted: Int = 0,
    val adherenceScore: Int = 0,
    val totalKm: Double = 0.0,
    val totalWorkouts: Int = 0,
    val streak: Int = 0,
    val lastWorkoutTitle: String? = null,
    val lastWorkoutAtMs: Long? = null,
)

@Serializable
data class FeedItem(
    val workoutId: String,
    val userId: String,
    val userName: String,
    val avatarEmoji: String = "🏃",
    val titleHe: String,
    val distanceKm: Double = 0.0,
    val avgRunKmh: Double = 0.0,
    val avgWalkKmh: Double = 0.0,
    val durationSec: Int = 0,
    val createdAtMs: Long = 0,
    val kudosCount: Int = 0,
    val liked: Boolean = false,
)

@Serializable
data class KudosRequest(val workoutId: String)

@Serializable
data class KudosResponse(
    val ok: Boolean = true,
    val workoutId: String,
    val kudosCount: Int = 0,
    val liked: Boolean = true,
    val error: String? = null,
)

@Serializable
data class VersionResponse(
    val ok: Boolean = true,
    val latestVersion: String = "",
    val tag: String? = null,
    val url: String = "https://biobeat-run.vercel.app/",
)

@Serializable
data class TeamPlanResponse(
    val workouts: List<TeamExtraWorkout> = emptyList(),
)

@Serializable
data class TeamExtraWorkout(
    val id: String,
    val title: String,
    val warmupMin: Int = 5,
    val runMin: Int = 5,
    val walkMin: Int = 2,
    val repeats: Int = 4,
    val cooldownMin: Int = 5,
    val createdBy: String? = null,
)

@Serializable
data class CreateTeamWorkoutRequest(
    val title: String,
    val warmupMin: Int,
    val runMin: Int,
    val walkMin: Int,
    val repeats: Int,
    val cooldownMin: Int,
)
