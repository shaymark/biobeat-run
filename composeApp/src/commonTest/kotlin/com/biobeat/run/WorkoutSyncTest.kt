package com.biobeat.run

import com.biobeat.run.data.ApiException
import com.biobeat.run.data.AppRepository
import com.biobeat.run.data.AuthVerifyCodeResponse
import com.biobeat.run.data.BiobeatApi
import com.biobeat.run.data.PersistedState
import com.biobeat.run.data.RemoteUser
import com.biobeat.run.data.WorkoutSyncRequest
import com.biobeat.run.domain.CompletedWorkout
import com.biobeat.run.domain.CustomWorkoutDraft
import com.biobeat.run.data.RemoteWorkout
import com.biobeat.run.domain.UserProfile
import com.biobeat.run.domain.WorkoutKind
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respondError
import io.ktor.http.HttpMethod
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WorkoutSyncTest {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private fun mockApi(
        status: HttpStatusCode,
        body: String,
    ): BiobeatApi {
        val engine = MockEngine {
            respond(
                content = body,
                status = status,
                headers = headersOf(HttpHeaders.ContentType, "application/json"),
            )
        }
        val client = HttpClient(engine) {
            expectSuccess = false
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true; isLenient = true; encodeDefaults = true; explicitNulls = false })
            }
        }
        return BiobeatApi(client)
    }

    private fun sampleSyncRequest(localId: String = "local-1") = WorkoutSyncRequest(
        localId = localId,
        titleHe = "אימון 1",
        definitionId = "w1d1",
        kind = WorkoutKind.PLAN.name,
        startedAtMs = 1_000_000L,
        endedAtMs = 2_800_000L,
        durationSec = 1800,
        totalDistanceMeters = 3200.0,
        runDistanceMeters = 2400.0,
        walkDistanceMeters = 800.0,
        runDurationSec = 1200,
        walkDurationSec = 600,
        avgRunKmh = 7.2,
        avgWalkKmh = 4.8,
        outdoor = true,
        week = 1,
        day = 1,
    )

    private fun sampleWorkout(
        id: String = "local-1",
        synced: Boolean = false,
        remoteId: String? = null,
    ) = CompletedWorkout(
        id = id,
        definitionId = "w1d1",
        titleHe = "אימון 1",
        kind = WorkoutKind.PLAN,
        startedAtMs = 1_000_000L,
        endedAtMs = 2_800_000L,
        durationSec = 1800,
        totalDistanceMeters = 3200.0,
        runDistanceMeters = 2400.0,
        walkDistanceMeters = 800.0,
        runDurationSec = 1200,
        walkDurationSec = 600,
        outdoor = true,
        week = 1,
        day = 1,
        synced = synced,
        remoteId = remoteId,
    )

    private fun sampleProfile(token: String = "tok-1") = UserProfile(
        name = "שי",
        department = "R&D",
        deviceId = "dev-1",
        token = token,
        userId = "u-1",
        email = "shay@bio-beat.com",
    )


    private class Call(val method: HttpMethod, val path: String, val token: String?)

    private fun routingApi(
        calls: MutableList<Call>,
        route: (Call) -> Pair<HttpStatusCode, String>,
    ): BiobeatApi {
        val engine = MockEngine { req ->
            val call = Call(req.method, req.url.encodedPath, req.headers["X-Runner-Token"])
            calls += call
            val (status, body) = route(call)
            respond(content = body, status = status, headers = headersOf(HttpHeaders.ContentType, "application/json"))
        }
        val client = HttpClient(engine) {
            expectSuccess = false
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true; isLenient = true; encodeDefaults = true; explicitNulls = false })
            }
        }
        return BiobeatApi(client)
    }

    private fun legacyWorkout(id: String, remoteId: String?) = sampleWorkout(id = id, synced = remoteId != null, remoteId = remoteId)

    @Test
    fun syncWorkoutThrowsOnHttp500(): Unit = runBlocking {
        val api = mockApi(HttpStatusCode.InternalServerError, """{"ok":false,"error":"internal error"}""")
        val ex = assertFailsWith<ApiException> {
            api.syncWorkout("tok-1", sampleSyncRequest())
        }
        assertEquals(500, ex.statusCode)
    }

    @Test
    fun syncWorkoutThrowsOnHttp401(): Unit = runBlocking {
        val api = mockApi(HttpStatusCode.Unauthorized, """{"ok":false,"error":"invalid or missing X-Runner-Token"}""")
        val ex = assertFailsWith<ApiException> {
            api.syncWorkout("bad-tok", sampleSyncRequest())
        }
        assertEquals(401, ex.statusCode)
    }

    @Test
    fun syncWorkoutThrowsOnOkFalseOrMissingId(): Unit = runBlocking {
        val apiOkFalse = mockApi(HttpStatusCode.OK, """{"ok":false,"error":"rejected"}""")
        assertFailsWith<ApiException> {
            apiOkFalse.syncWorkout("tok-1", sampleSyncRequest())
        }

        val apiMissingId = mockApi(HttpStatusCode.OK, """{"ok":true}""")
        assertFailsWith<ApiException> {
            apiMissingId.syncWorkout("tok-1", sampleSyncRequest())
        }
    }

    @Test
    fun leaderboardAndPlanThrowOnHttp503(): Unit = runBlocking {
        val api = mockApi(HttpStatusCode.ServiceUnavailable, """{"ok":false,"error":"storage unavailable"}""")
        assertEquals(503, assertFailsWith<ApiException> { api.leaderboard() }.statusCode)
        assertEquals(503, assertFailsWith<ApiException> { api.teamPlan() }.statusCode)
    }

    @Test
    fun syncPendingKeepsWorkoutQueuedOnHttp500(): Unit = runBlocking {
        val files = mutableMapOf<String, String>()
        val initial = PersistedState(
            profile = sampleProfile(),
            workouts = listOf(sampleWorkout(id = "w-fail", synced = false, remoteId = null)),
            queuedWorkoutIds = listOf("w-fail"),
        )
        files["biobeat-run-state.json"] = json.encodeToString(initial)

        val repo = AppRepository(
            readFile = { files[it] },
            writeFile = { k, v -> files[k] = v },
            api = mockApi(HttpStatusCode.InternalServerError, """{"ok":false,"error":"internal error"}"""),
        )

        val ok = repo.syncPending()
        assertFalse(ok)
        assertEquals(listOf("w-fail"), repo.state.value.queuedWorkoutIds)
        assertFalse(repo.state.value.workouts.single().synced)
        assertFalse(repo.state.value.needsReauth)
    }

    @Test
    fun syncPendingSetsNeedsReauthAndKeepsWorkoutQueuedOnHttp401(): Unit = runBlocking {
        val files = mutableMapOf<String, String>()
        val initial = PersistedState(
            profile = sampleProfile("stale-token"),
            workouts = listOf(sampleWorkout(id = "w-401", synced = false, remoteId = null)),
            queuedWorkoutIds = listOf("w-401"),
        )
        files["biobeat-run-state.json"] = json.encodeToString(initial)

        val repo = AppRepository(
            readFile = { files[it] },
            writeFile = { k, v -> files[k] = v },
            api = mockApi(HttpStatusCode.Unauthorized, """{"ok":false,"error":"invalid or missing X-Runner-Token"}"""),
        )

        val ok = repo.syncPending()
        assertFalse(ok)
        assertTrue(repo.state.value.needsReauth)
        assertEquals(listOf("w-401"), repo.state.value.queuedWorkoutIds)
        assertFalse(repo.state.value.workouts.single().synced)
    }

    @Test
    fun legacySyncedWithoutRemoteIdIsAutoRecoveredAndUploaded(): Unit = runBlocking {
        val files = mutableMapOf<String, String>()
        // Simulates v1.13 outage state: workout wrongly marked synced=true with remoteId=null and removed from queue
        val legacy = PersistedState(
            profile = sampleProfile("valid-token"),
            workouts = listOf(sampleWorkout(id = "w-legacy", synced = true, remoteId = null)),
            queuedWorkoutIds = emptyList(),
        )
        files["biobeat-run-state.json"] = json.encodeToString(legacy)

        val repo = AppRepository(
            readFile = { files[it] },
            writeFile = { k, v -> files[k] = v },
            api = mockApi(HttpStatusCode.OK, """{"ok":true,"id":"remote-99"}"""),
        )

        // Immediately recovered on startup
        assertEquals(listOf("w-legacy"), repo.state.value.queuedWorkoutIds)
        assertFalse(repo.state.value.workouts.single().synced)

        // Uploads cleanly on syncPending
        val ok = repo.syncPending()
        assertTrue(ok)
        assertTrue(repo.state.value.queuedWorkoutIds.isEmpty())
        val syncedWorkout = repo.state.value.workouts.single()
        assertTrue(syncedWorkout.synced)
        assertEquals("remote-99", syncedWorkout.remoteId)
        assertFalse(repo.state.value.needsReauth)
    }

    @Test
    fun reloginPreservesLocalWorkoutsClearsNeedsReauthAndRequeuesUnsynced(): Unit = runBlocking {
        val files = mutableMapOf<String, String>()
        val initial = PersistedState(
            profile = sampleProfile("old-token"),
            workouts = listOf(sampleWorkout(id = "w-local", synced = false, remoteId = null)),
            queuedWorkoutIds = emptyList(),
            needsReauth = true,
        )
        files["biobeat-run-state.json"] = json.encodeToString(initial)

        val repo = AppRepository(
            readFile = { files[it] },
            writeFile = { k, v -> files[k] = v },
            api = mockApi(HttpStatusCode.OK, """{"ok":true,"id":"remote-100"}"""),
        )

        repo.applyVerifiedLogin(
            response = AuthVerifyCodeResponse(
                ok = true,
                token = "new-redis-token",
                email = "shay@bio-beat.com",
                user = RemoteUser(id = "u-new", name = "שי"),
                workouts = emptyList(),
            ),
            deviceId = "dev-1",
            email = "shay@bio-beat.com",
        )

        assertFalse(repo.state.value.needsReauth)
        assertEquals("new-redis-token", repo.state.value.profile?.token)
        assertEquals(1, repo.state.value.workouts.size)
        assertEquals(listOf("w-local"), repo.state.value.queuedWorkoutIds)

        assertTrue(repo.syncPending())
        assertEquals("remote-100", repo.state.value.workouts.single().remoteId)
        assertTrue(repo.state.value.workouts.single().synced)
    }

    @Test
    fun refreshSocialSendsTokenAndSetsNeedsReauthWhenServerSaysTokenInvalid(): Unit = runBlocking {
        val files = mutableMapOf<String, String>()
        files["biobeat-run-state.json"] = json.encodeToString(
            PersistedState(
                profile = sampleProfile("stale-blob-token"),
                workouts = listOf(legacyWorkout("old-1", "blob-remote-1")),
            ),
        )
        val calls = mutableListOf<Call>()
        val repo = AppRepository(
            readFile = { files[it] },
            writeFile = { k, v -> files[k] = v },
            api = routingApi(calls) { HttpStatusCode.OK to """{"members":[],"feed":[],"tokenValid":false}""" },
        )
        repo.refreshSocial()
        assertEquals("stale-blob-token", calls.single().token)
        assertTrue(repo.state.value.needsReauth)
    }

    @Test
    fun refreshSocialWithoutTokenOrWithValidTokenDoesNotAskReauth(): Unit = runBlocking {
        val files = mutableMapOf<String, String>()
        files["biobeat-run-state.json"] = json.encodeToString(PersistedState(profile = sampleProfile("good"), needsReauth = true))
        val calls = mutableListOf<Call>()
        val repo = AppRepository(
            readFile = { files[it] },
            writeFile = { k, v -> files[k] = v },
            api = routingApi(calls) { HttpStatusCode.OK to """{"members":[],"feed":[],"tokenValid":true}""" },
        )
        repo.refreshSocial()
        assertFalse(repo.state.value.needsReauth)

        val files2 = mutableMapOf<String, String>()
        files2["biobeat-run-state.json"] = json.encodeToString(PersistedState())
        val calls2 = mutableListOf<Call>()
        val repo2 = AppRepository(
            readFile = { files2[it] },
            writeFile = { k, v -> files2[k] = v },
            api = routingApi(calls2) { HttpStatusCode.OK to """{"members":[],"feed":[],"tokenValid":null}""" },
        )
        repo2.refreshSocial()
        assertEquals(null, calls2.single().token)
        assertFalse(repo2.state.value.needsReauth)
    }

    @Test
    fun reverifyAgainstFreshServerReuploadsWorkoutsWithStaleBlobRemoteIds(): Unit = runBlocking {
        val files = mutableMapOf<String, String>()
        files["biobeat-run-state.json"] = json.encodeToString(
            PersistedState(
                profile = sampleProfile("stale-blob-token"),
                workouts = listOf(
                    legacyWorkout("local-a", "blob-a"),
                    legacyWorkout("local-b", "blob-b"),
                    sampleWorkout(id = "local-c", synced = false, remoteId = null),
                ),
                needsReauth = true,
            ),
        )
        var uploads = 0
        val calls = mutableListOf<Call>()
        val repo = AppRepository(
            readFile = { files[it] },
            writeFile = { k, v -> files[k] = v },
            api = routingApi(calls) { call ->
                if (call.path.endsWith("/api/workouts")) {
                    uploads++
                    HttpStatusCode.OK to """{"ok":true,"id":"redis-$uploads"}"""
                } else {
                    HttpStatusCode.OK to """{"workouts":[]}"""
                }
            },
        )
        repo.applyVerifiedLogin(
            response = AuthVerifyCodeResponse(
                ok = true,
                token = "fresh-redis-token",
                email = "shay@bio-beat.com",
                user = RemoteUser(id = "u-new", name = "שי"),
                workouts = emptyList(),
            ),
            deviceId = "dev-1",
            email = "shay@bio-beat.com",
        )
        assertFalse(repo.state.value.needsReauth)
        assertEquals(setOf("local-a", "local-b", "local-c"), repo.state.value.queuedWorkoutIds.toSet())
        assertTrue(repo.state.value.workouts.all { it.remoteId == null && !it.synced })

        assertTrue(repo.syncPending())
        assertEquals(3, uploads)
        assertTrue(repo.state.value.queuedWorkoutIds.isEmpty())
        assertTrue(repo.state.value.workouts.all { it.synced && it.remoteId?.startsWith("redis-") == true })
        assertTrue(calls.filter { it.path.endsWith("/api/workouts") }.all { it.token == "fresh-redis-token" })
    }

    @Test
    fun reverifyKeepsWorkoutsTheServerAlreadyHas(): Unit = runBlocking {
        val files = mutableMapOf<String, String>()
        files["biobeat-run-state.json"] = json.encodeToString(
            PersistedState(
                profile = sampleProfile("tok"),
                workouts = listOf(legacyWorkout("local-a", "srv-a"), legacyWorkout("local-b", "stale-b")),
            ),
        )
        val repo = AppRepository(
            readFile = { files[it] },
            writeFile = { k, v -> files[k] = v },
            api = mockApi(HttpStatusCode.OK, "{}"),
        )
        repo.applyVerifiedLogin(
            response = AuthVerifyCodeResponse(
                ok = true,
                token = "tok2",
                email = "shay@bio-beat.com",
                user = RemoteUser(id = "u-1", name = "שי"),
                workouts = listOf(RemoteWorkout(id = "srv-a", localId = "local-a", startedAtMs = 1_000_000L)),
            ),
            deviceId = "dev-1",
            email = "shay@bio-beat.com",
        )
        val a = repo.state.value.workouts.first { it.id == "local-a" }
        val b = repo.state.value.workouts.first { it.id == "local-b" }
        assertEquals("srv-a", a.remoteId)
        assertEquals(null, b.remoteId)
        assertEquals(listOf("local-b"), repo.state.value.queuedWorkoutIds)
    }

    @Test
    fun failedTeamWorkoutPublishIsRetriedAfterReauth(): Unit = runBlocking {
        val files = mutableMapOf<String, String>()
        files["biobeat-run-state.json"] = json.encodeToString(PersistedState(profile = sampleProfile("stale")))
        var planPosts = 0
        var rejectAuth = true
        val calls = mutableListOf<Call>()
        val repo = AppRepository(
            readFile = { files[it] },
            writeFile = { k, v -> files[k] = v },
            api = routingApi(calls) { call ->
                when {
                    call.path.endsWith("/api/plan") && call.method == HttpMethod.Post -> {
                        planPosts++
                        if (rejectAuth) HttpStatusCode.Unauthorized to """{"ok":false,"error":"invalid or missing X-Runner-Token"}"""
                        else HttpStatusCode.OK to """{"ok":true,"id":"team-1","title":"אימון צוות"}"""
                    }
                    else -> HttpStatusCode.OK to """{"workouts":[]}"""
                }
            },
        )
        val draft = CustomWorkoutDraft(id = "draft-1", title = "אימון צוות", warmupMin = 5, runMin = 5, walkMin = 2, repeats = 4, cooldownMin = 5)
        repo.saveCustomWorkout(draft, publishToTeam = true)
        assertFalse(repo.publishTeamWorkout(draft))
        assertTrue(repo.state.value.needsReauth)
        assertEquals(listOf("draft-1"), repo.state.value.pendingTeamWorkoutIds)

        rejectAuth = false
        repo.applyVerifiedLogin(
            response = AuthVerifyCodeResponse(ok = true, token = "fresh", email = "shay@bio-beat.com", user = RemoteUser(id = "u-1", name = "שי")),
            deviceId = "dev-1",
            email = "shay@bio-beat.com",
        )
        assertTrue(repo.syncPending())
        assertEquals(2, planPosts)
        assertTrue(repo.state.value.pendingTeamWorkoutIds.isEmpty())
        assertEquals(1, repo.state.value.customWorkouts.size)
    }

    @Test
    fun verifiedEmailWithoutTokenTriggersNeedsReauth(): Unit = runBlocking {
        val files = mutableMapOf<String, String>()
        files["biobeat-run-state.json"] = json.encodeToString(
            PersistedState(profile = sampleProfile("x").copy(token = null)),
        )
        val calls = mutableListOf<Call>()
        val repo = AppRepository(
            readFile = { files[it] },
            writeFile = { k, v -> files[k] = v },
            api = routingApi(calls) { HttpStatusCode.OK to """{"members":[],"feed":[],"tokenValid":null}""" },
        )
        repo.refreshSocial()
        assertEquals(null, calls.single().token)
        assertTrue(repo.state.value.needsReauth)
    }

    @Test
    fun refreshSocialReportsServerFailureInsteadOfSwallowingIt(): Unit = runBlocking {
        val files = mutableMapOf<String, String>()
        files["biobeat-run-state.json"] = json.encodeToString(PersistedState(profile = sampleProfile("tok")))
        val repo = AppRepository(
            readFile = { files[it] },
            writeFile = { k, v -> files[k] = v },
            api = mockApi(HttpStatusCode.ServiceUnavailable, """{"ok":false,"error":"storage unavailable"}"""),
        )
        assertFalse(repo.socialLoadFailed.value)
        repo.refreshSocial()
        assertTrue(repo.socialLoadFailed.value)
    }

    @Test
    fun refreshSocialWithLiveStaleTokenResponseSetsNeedsReauth(): Unit = runBlocking {
        val files = mutableMapOf<String, String>()
        files["biobeat-run-state.json"] = json.encodeToString(
            PersistedState(
                profile = sampleProfile("stale-blob-token"),
                workouts = listOf(legacyWorkout("local-new-v14", null).copy(synced = false)),
            ),
        )
        val calls = mutableListOf<Call>()
        val repo = AppRepository(
            readFile = { files[it] },
            writeFile = { k, v -> files[k] = v },
            api = routingApi(calls) {
                HttpStatusCode.OK to """{"teamStats":{"totalRunners":0,"totalWorkouts":0,"totalDistanceKm":0,"weeklyDistanceKm":0,"weeklyWorkouts":0,"weeklyGoalKm":100,"weeklyKm":0,"weeklyGoalWorkouts":30,"memberCount":0},"members":[],"feed":[],"generatedAt":"2026-12-22T09:57:40.113Z","tokenValid":false}"""
            },
        )
        repo.refreshSocial()
        assertEquals("stale-blob-token", calls.single().token)
        assertTrue(repo.state.value.needsReauth)
        assertFalse(repo.socialLoadFailed.value)
    }
}
