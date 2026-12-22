package com.biobeat.run.data

import com.biobeat.run.domain.AppLanguage
import com.biobeat.run.domain.AppLocale
import com.biobeat.run.domain.AuthValidation
import com.biobeat.run.domain.CompletedWorkout
import com.biobeat.run.domain.CustomWorkoutDraft
import com.biobeat.run.domain.Gamification
import com.biobeat.run.domain.SpeedStats
import com.biobeat.run.domain.ThemeMode
import com.biobeat.run.domain.UserProfile
import com.biobeat.run.domain.normalizeVersion
import com.biobeat.run.domain.containsHebrew
import com.biobeat.run.platform.FileStore
import com.biobeat.run.platform.randomId
import com.biobeat.run.platform.systemLanguageCode
import com.biobeat.run.ui.appStringsFor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class PersistedState(
    val profile: UserProfile? = null,
    val workouts: List<CompletedWorkout> = emptyList(),
    val customWorkouts: List<CustomWorkoutDraft> = emptyList(),
    val unlockedBadges: Set<String> = emptySet(),
    val kudosGiven: Int = 0,
    val queuedWorkoutIds: List<String> = emptyList(),
    val cachedLeaderboard: LeaderboardResponse? = null,
    val cachedTeamPlan: List<TeamExtraWorkout> = emptyList(),
    val deviceId: String? = null,
    val awaitingProfileSetup: Boolean = false,
    val needsReauth: Boolean = false,
    val pendingTeamWorkoutIds: List<String> = emptyList(),
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
    /** Latest app version the user dismissed in the update popup (normalized, e.g. "1.19"). */
    val dismissedUpdateVersion: String? = null,
)

internal fun recoverUnverifiedWorkouts(state: PersistedState): PersistedState {
    val unverifiedIds = state.workouts
        .filter { it.remoteId.isNullOrBlank() }
        .map { it.id }
    val fixedWorkouts = state.workouts.map { w ->
        if (w.remoteId.isNullOrBlank() && w.synced) w.copy(synced = false) else w
    }
    val mergedQueue = (state.queuedWorkoutIds + unverifiedIds)
        .filter { id -> fixedWorkouts.any { it.id == id && it.remoteId.isNullOrBlank() } }
        .distinct()
    return if (fixedWorkouts == state.workouts && mergedQueue == state.queuedWorkoutIds) {
        state
    } else {
        state.copy(workouts = fixedWorkouts, queuedWorkoutIds = mergedQueue)
    }
}

class AppRepository private constructor(
    private val readFile: (String) -> String?,
    private val writeFile: (String, String) -> Unit,
    private val api: BiobeatApi,
    private val loadTheme: () -> ThemeMode,
    private val saveTheme: (ThemeMode) -> Unit,
    private val loadLanguage: () -> AppLanguage,
    private val saveLanguage: (AppLanguage) -> Unit,
) {
    constructor(
        store: FileStore = FileStore(),
        api: BiobeatApi = BiobeatApi(),
        themePreferences: ThemePreferences = ThemePreferences(store),
        languagePreferences: LanguagePreferences = LanguagePreferences(store),
    ) : this(
        readFile = { store.read(it) },
        writeFile = { name, content -> store.write(name, content) },
        api = api,
        loadTheme = { themePreferences.load() },
        saveTheme = { themePreferences.save(it) },
        loadLanguage = { languagePreferences.load() },
        saveLanguage = { languagePreferences.save(it) },
    )

    internal constructor(
        readFile: (String) -> String?,
        writeFile: (String, String) -> Unit,
        api: BiobeatApi,
    ) : this(
        readFile = readFile,
        writeFile = writeFile,
        api = api,
        loadTheme = { decodeThemePreference(readFile(ThemePreferences.FILE)) },
        saveTheme = { writeFile(ThemePreferences.FILE, encodeThemePreference(it)) },
        loadLanguage = { decodeLanguagePreference(readFile(LanguagePreferences.FILE)) },
        saveLanguage = { writeFile(LanguagePreferences.FILE, encodeLanguagePreference(it)) },
    )

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = false }
    private val _state = MutableStateFlow(load())
    val state: StateFlow<PersistedState> = _state

    private val _socialLoadFailed = MutableStateFlow(false)
    /** True when the last leaderboard refresh could not reach the server or got an error. */
    val socialLoadFailed: StateFlow<Boolean> = _socialLoadFailed

    val profile: UserProfile? get() = _state.value.profile
    val workouts: List<CompletedWorkout> get() = _state.value.workouts

    private fun load(): PersistedState {
        val raw = readFile(FILE)
        val decoded = if (raw == null) {
            PersistedState()
        } else {
            runCatching { json.decodeFromString<PersistedState>(raw) }.getOrDefault(PersistedState())
        }
        val themeFile = readFile(ThemePreferences.FILE)
        val theme = if (themeFile != null) loadTheme() else decoded.themeMode
        val languageFile = readFile(LanguagePreferences.FILE)
        val language = if (languageFile != null) loadLanguage() else decoded.appLanguage
        AppLocale.preference = language
        return recoverUnverifiedWorkouts(decoded.copy(themeMode = theme, appLanguage = language))
    }

    fun setThemeMode(mode: ThemeMode) {
        persist(_state.value.copy(themeMode = mode))
    }

    fun setAppLanguage(language: AppLanguage) {
        AppLocale.preference = language
        persist(_state.value.copy(appLanguage = language))
    }

    private fun persist(next: PersistedState) {
        _state.value = next
        AppLocale.preference = next.appLanguage
        writeFile(FILE, json.encodeToString(next))
        saveTheme(next.themeMode)
        saveLanguage(next.appLanguage)
    }

    private fun uiHebrew(): Boolean = AppLocale.isHebrew(systemLanguageCode())

    private fun uiStrings() = appStringsFor(AppLocale.resolved(systemLanguageCode()))

    private fun localizedError(message: String?): String {
        val strings = uiStrings()
        val text = message?.trim().orEmpty()
        if (text.isEmpty()) return strings.noServerConnection
        if (!uiHebrew() && containsHebrew(text)) {
            return when {
                text.contains("יותר מדי") -> strings.tooManyAttempts
                text.contains("אינו זמין") -> strings.serverUnavailable
                text.contains("אסימון") -> strings.missingServerToken
                text.contains("לא תקינה") -> strings.invalidServerResponse
                else -> strings.noServerConnection
            }
        }
        return text
    }

    private fun markNeedsReauthIfUnauthorized(error: Throwable) {
        if (error is ApiException && error.statusCode == 401 && !_state.value.needsReauth) {
            persist(_state.value.copy(needsReauth = true))
        }
    }

    fun saveProfile(profile: UserProfile) {
        persist(
            _state.value.copy(
                profile = profile,
                deviceId = profile.deviceId,
                awaitingProfileSetup = _state.value.awaitingProfileSetup && profile.name.isBlank(),
            ),
        )
    }

    fun ensureDeviceId(): String {
        val existing = _state.value.deviceId ?: _state.value.profile?.deviceId
        if (!existing.isNullOrBlank()) {
            if (_state.value.deviceId != existing) persist(_state.value.copy(deviceId = existing))
            return existing
        }
        val created = randomId()
        persist(_state.value.copy(deviceId = created))
        return created
    }

    fun saveCustomWorkout(draft: CustomWorkoutDraft, publishToTeam: Boolean = false) {
        val list = _state.value.customWorkouts.filterNot { it.id == draft.id } + draft
        val unlocked = Gamification.unlock(_state.value.workouts, list.size, _state.value.kudosGiven, _state.value.unlockedBadges)
        val pending = if (publishToTeam) (_state.value.pendingTeamWorkoutIds + draft.id).distinct() else _state.value.pendingTeamWorkoutIds
        persist(_state.value.copy(customWorkouts = list, unlockedBadges = unlocked, pendingTeamWorkoutIds = pending))
    }

    fun addWorkout(workout: CompletedWorkout): Set<String> {
        val workouts = (_state.value.workouts + workout).sortedByDescending { it.startedAtMs }
        val before = _state.value.unlockedBadges
        val unlocked = Gamification.unlock(workouts, _state.value.customWorkouts.size, _state.value.kudosGiven, before)
        persist(
            _state.value.copy(
                workouts = workouts,
                unlockedBadges = unlocked,
                queuedWorkoutIds = (_state.value.queuedWorkoutIds + workout.id).distinct(),
            ),
        )
        return unlocked - before
    }

    fun markKudosGiven() {
        val kudos = _state.value.kudosGiven + 1
        val unlocked = Gamification.unlock(_state.value.workouts, _state.value.customWorkouts.size, kudos, _state.value.unlockedBadges)
        persist(_state.value.copy(kudosGiven = kudos, unlockedBadges = unlocked))
    }

    suspend fun requestAuthCode(email: String): String? {
        val normalized = AuthValidation.normalizeEmail(email)
        AuthValidation.emailError(normalized, uiHebrew())?.let { return it }
        return try {
            api.requestAuthCode(normalized)
            null
        } catch (error: ApiException) {
            localizedError(error.message)
        } catch (_: Exception) {
            uiStrings().noServerConnection
        }
    }

    suspend fun verifyAuthCode(email: String, code: String): String? {
        val normalized = AuthValidation.normalizeEmail(email)
        AuthValidation.emailError(normalized, uiHebrew())?.let { return it }
        AuthValidation.otpError(code, uiHebrew())?.let { return it }
        val deviceId = ensureDeviceId()
        val existingToken = _state.value.profile?.token?.takeIf { it.isNotBlank() }
        return try {
            val response = api.verifyAuthCode(
                AuthVerifyCodeRequest(
                    email = normalized,
                    code = code.trim(),
                    deviceId = deviceId,
                    existingToken = existingToken,
                ),
            )
            applyVerifiedLogin(response, deviceId, normalized)
            null
        } catch (error: ApiException) {
            localizedError(error.message)
        } catch (_: Exception) {
            uiStrings().noServerConnection
        }
    }

    fun applyVerifiedLogin(response: AuthVerifyCodeResponse, deviceId: String, email: String) {
        val restored = response.workouts.mapNotNull { it.toCompletedWorkout() }
        val mergedFromServer = mergeRestoredWorkouts(_state.value.workouts, restored)
        // After the backend moved to a new database, local workouts can still carry a remoteId
        // from the old store. Anything the server does not know (by remoteId or localId) is
        // treated as not uploaded so it gets re-sent right after re-verification.
        val serverIds = response.workouts.mapNotNull { it.id?.takeIf { id -> id.isNotBlank() } }.toSet()
        val serverLocalIds = response.workouts.mapNotNull { it.localId?.takeIf { id -> id.isNotBlank() } }.toSet()
        val merged = mergedFromServer.map { w ->
            val known = (w.remoteId != null && w.remoteId in serverIds) || w.id in serverLocalIds || (w.remoteId != null && w.remoteId in serverLocalIds)
            if (!known && !w.remoteId.isNullOrBlank()) w.copy(remoteId = null, synced = false) else w
        }
        val existing = _state.value.profile
        val remote = response.user
        val restoredName = remote?.name?.trim().orEmpty().ifBlank { existing?.name.orEmpty() }
        val needsSetup = response.needsProfileSetup || restoredName.isBlank()
        val profile = UserProfile(
            name = restoredName,
            department = remote?.department?.ifBlank { existing?.department.orEmpty() } ?: existing?.department.orEmpty(),
            avatarEmoji = remote?.avatarEmoji?.ifBlank { existing?.avatarEmoji ?: "🏃" } ?: existing?.avatarEmoji ?: "🏃",
            avatarColor = remote?.avatarColor?.ifBlank { existing?.avatarColor ?: "#0099BC" } ?: existing?.avatarColor ?: "#0099BC",
            deviceId = deviceId,
            token = response.token ?: existing?.token,
            userId = remote?.id ?: existing?.userId,
            email = AuthValidation.normalizeEmail(response.email ?: remote?.email ?: email),
        )
        val unlocked = Gamification.unlock(
            merged,
            _state.value.customWorkouts.size,
            _state.value.kudosGiven,
            _state.value.unlockedBadges,
        )
        val next = recoverUnverifiedWorkouts(
            _state.value.copy(
                profile = profile,
                workouts = merged,
                unlockedBadges = unlocked,
                deviceId = deviceId,
                awaitingProfileSetup = needsSetup,
                needsReauth = false,
            ),
        )
        persist(next)
    }

    suspend fun updateRemoteProfile(
        name: String,
        department: String,
        avatarEmoji: String,
        avatarColor: String,
    ): String? {
        val strings = uiStrings()
        val current = _state.value.profile ?: return strings.loginAgain
        val token = current.token?.takeIf { it.isNotBlank() } ?: return strings.missingToken
        if (name.isBlank()) return strings.enterName
        return try {
            val response = api.updateProfile(
                token,
                ProfileUpdateRequest(
                    name = name.trim(),
                    department = department.trim(),
                    avatarEmoji = avatarEmoji,
                    avatarColor = avatarColor,
                ),
            )
            val remote = response.user
            persist(
                _state.value.copy(
                    profile = current.copy(
                        name = remote?.name?.ifBlank { name.trim() } ?: name.trim(),
                        department = remote?.department ?: department.trim(),
                        avatarEmoji = remote?.avatarEmoji ?: avatarEmoji,
                        avatarColor = remote?.avatarColor ?: avatarColor,
                        userId = remote?.id ?: current.userId,
                        email = remote?.email ?: current.email,
                    ),
                    awaitingProfileSetup = false,
                    needsReauth = false,
                ),
            )
            null
        } catch (error: ApiException) {
            markNeedsReauthIfUnauthorized(error)
            localizedError(error.message)
        } catch (_: Exception) {
            uiStrings().noServerConnection
        }
    }

    suspend fun joinIfNeeded(): Boolean {
        val profile = _state.value.profile ?: return false
        if (!profile.token.isNullOrBlank()) return true
        if (profile.name.isBlank()) return false
        return runCatching {
            val response = api.join(
                JoinRequest(
                    name = profile.name,
                    department = profile.department,
                    avatarEmoji = profile.avatarEmoji,
                    avatarColor = profile.avatarColor,
                    deviceId = profile.deviceId,
                ),
            )
            saveProfile(profile.copy(token = response.token, userId = response.user.id))
            true
        }.getOrDefault(false)
    }

    suspend fun syncPending(): Boolean {
        val recovered = recoverUnverifiedWorkouts(_state.value)
        if (recovered != _state.value) {
            persist(recovered)
        }
        val queued = _state.value.queuedWorkoutIds.toList()
        if (queued.isEmpty()) return publishPendingTeamWorkouts()
        joinIfNeeded()
        val token = _state.value.profile?.token?.takeIf { it.isNotBlank() } ?: return false
        var ok = true
        for (id in queued) {
            val workout = _state.value.workouts.find { it.id == id } ?: continue
            val run = SpeedStats(workout.runDistanceMeters, workout.runDurationSec)
            val walk = SpeedStats(workout.walkDistanceMeters, workout.walkDurationSec)
            val result = runCatching {
                api.syncWorkout(
                    token,
                    WorkoutSyncRequest(
                        localId = workout.id,
                        titleHe = workout.titleHe,
                        definitionId = workout.definitionId,
                        kind = workout.kind.name,
                        startedAtMs = workout.startedAtMs,
                        endedAtMs = workout.endedAtMs,
                        durationSec = workout.durationSec,
                        totalDistanceMeters = workout.totalDistanceMeters,
                        runDistanceMeters = workout.runDistanceMeters,
                        walkDistanceMeters = workout.walkDistanceMeters,
                        runDurationSec = workout.runDurationSec,
                        walkDurationSec = workout.walkDurationSec,
                        avgRunKmh = run.kmh,
                        avgWalkKmh = walk.kmh,
                        outdoor = workout.outdoor,
                        week = workout.week,
                        day = workout.day,
                    ),
                )
            }
            val resp = result.getOrNull()
            if (result.isSuccess && resp != null && resp.ok && !resp.id.isNullOrBlank()) {
                persist(
                    _state.value.copy(
                        workouts = _state.value.workouts.map {
                            if (it.id == id) it.copy(synced = true, remoteId = resp.id) else it
                        },
                        queuedWorkoutIds = _state.value.queuedWorkoutIds.filterNot { it == id },
                        needsReauth = false,
                    ),
                )
            } else {
                ok = false
                val err = result.exceptionOrNull()
                if (err != null) {
                    markNeedsReauthIfUnauthorized(err)
                    if (err is ApiException && err.statusCode == 401) {
                        break
                    }
                }
            }
        }
        val teamOk = if (ok && !_state.value.needsReauth) publishPendingTeamWorkouts() else _state.value.pendingTeamWorkoutIds.isEmpty()
        return ok && teamOk
    }

    /** Remembers that the update popup for [version] was shown/dismissed, so it appears only once per version. */
    fun dismissUpdateVersion(version: String) {
        val normalized = normalizeVersion(version)
        if (normalized.isEmpty()) return
        persist(_state.value.copy(dismissedUpdateVersion = normalized))
    }

    /** Latest release info from the server; null on any network/server error so startup is never affected. */
    suspend fun checkForUpdate(): VersionResponse? {
        val result = runCatching { api.latestVersion() }.getOrNull() ?: return null
        return if (result.ok && result.latestVersion.isNotBlank()) result else null
    }

    suspend fun refreshSocial(): LeaderboardResponse? {
        val profile = _state.value.profile
        val token = profile?.token?.takeIf { it.isNotBlank() }
        // Signed in with email but no server token at all -> must re-verify.
        if (profile?.hasVerifiedEmail == true && token == null && !_state.value.needsReauth) {
            persist(_state.value.copy(needsReauth = true))
        }
        val result = runCatching { api.leaderboard(token) }
        val remote = result.getOrNull()
        _socialLoadFailed.value = remote == null
        if (remote != null) {
            val reauth = when {
                token != null && remote.tokenValid == false -> true
                profile?.hasVerifiedEmail == true && token == null -> true
                remote.tokenValid == true -> false
                else -> _state.value.needsReauth
            }
            persist(_state.value.copy(cachedLeaderboard = remote, needsReauth = reauth))
        }
        return remote ?: _state.value.cachedLeaderboard
    }

    suspend fun refreshTeamPlan(): List<TeamExtraWorkout> {
        val remote = runCatching { api.teamPlan().workouts }.getOrNull()
        if (remote != null) persist(_state.value.copy(cachedTeamPlan = remote))
        return remote ?: _state.value.cachedTeamPlan
    }

    suspend fun sendKudos(workoutId: String): KudosResponse? {
        joinIfNeeded()
        val token = _state.value.profile?.token ?: return null
        val result = runCatching { api.kudos(token, workoutId) }
        result.exceptionOrNull()?.let { markNeedsReauthIfUnauthorized(it) }
        val response = result.getOrNull()
        if (response != null) markKudosGiven()
        return response
    }

    /** Publishes team workouts that failed earlier (e.g. stale token) once the user is signed in again. */
    suspend fun publishPendingTeamWorkouts(): Boolean {
        var ok = true
        for (id in _state.value.pendingTeamWorkoutIds.toList()) {
            val draft = _state.value.customWorkouts.find { it.id == id }
            if (draft == null) {
                persist(_state.value.copy(pendingTeamWorkoutIds = _state.value.pendingTeamWorkoutIds.filterNot { it == id }))
                continue
            }
            if (!publishTeamWorkout(draft)) {
                ok = false
                if (_state.value.needsReauth) break
            }
        }
        return ok
    }

    suspend fun publishTeamWorkout(draft: CustomWorkoutDraft): Boolean {
        joinIfNeeded()
        val token = _state.value.profile?.token ?: return false
        // Already on the team plan (e.g. published before a retry) -> don't create a duplicate.
        val already = _state.value.cachedTeamPlan.any { it.title == draft.title && it.createdBy != null && it.createdBy == _state.value.profile?.userId }
        if (already && draft.id in _state.value.pendingTeamWorkoutIds) {
            persist(_state.value.copy(pendingTeamWorkoutIds = _state.value.pendingTeamWorkoutIds.filterNot { it == draft.id }))
            return true
        }
        val result = runCatching {
            api.addTeamWorkout(
                token,
                CreateTeamWorkoutRequest(
                    title = draft.title,
                    warmupMin = draft.warmupMin,
                    runMin = draft.runMin,
                    walkMin = draft.walkMin,
                    repeats = draft.repeats,
                    cooldownMin = draft.cooldownMin,
                ),
            )
            refreshTeamPlan()
            true
        }
        result.exceptionOrNull()?.let { markNeedsReauthIfUnauthorized(it) }
        val ok = result.getOrDefault(false)
        if (ok && draft.id in _state.value.pendingTeamWorkoutIds) {
            persist(_state.value.copy(pendingTeamWorkoutIds = _state.value.pendingTeamWorkoutIds.filterNot { it == draft.id }))
        }
        return ok
    }

    fun newDeviceId(): String = ensureDeviceId()

    companion object {
        private const val FILE = "biobeat-run-state.json"
    }
}
