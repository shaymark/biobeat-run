package com.biobeat.run.data

import com.biobeat.run.domain.AppLocale
import com.biobeat.run.platform.systemLanguageCode
import com.biobeat.run.ui.appStringsFor
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.headers
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.client.statement.readRawBytes
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer

const val API_BASE = "https://biobeat-run-api.vercel.app"

class ApiException(
    val statusCode: Int,
    override val message: String,
) : Exception(message)

class BiobeatApi(
    private val client: HttpClient = defaultHttpClient(),
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
        explicitNulls = false
    }

    suspend fun join(request: JoinRequest): JoinResponse =
        client.post("$API_BASE/api/join") {
            contentType(ContentType.Application.Json)
            setBody(request)
        }.body()

    suspend fun requestAuthCode(email: String): AuthRequestCodeResponse {
        val response = client.post("$API_BASE/api/auth-request-code") {
            contentType(ContentType.Application.Json)
            setBody(AuthRequestCodeRequest(email))
        }
        val parsed = parseBody<AuthRequestCodeResponse>(response)
        if (!response.status.isSuccess() || !parsed.ok) {
            throw ApiException(response.status.value, parsed.error?.takeIf { it.isNotBlank() } ?: fallbackError(response.status.value))
        }
        return parsed
    }

    suspend fun verifyAuthCode(request: AuthVerifyCodeRequest): AuthVerifyCodeResponse {
        val response = client.post("$API_BASE/api/auth-verify-code") {
            contentType(ContentType.Application.Json)
            setBody(request)
        }
        val parsed = parseBody<AuthVerifyCodeResponse>(response)
        if (!response.status.isSuccess() || !parsed.ok) {
            throw ApiException(response.status.value, parsed.error?.takeIf { it.isNotBlank() } ?: fallbackError(response.status.value))
        }
        if (parsed.token.isNullOrBlank()) {
            throw ApiException(response.status.value, apiStrings().missingServerToken)
        }
        return parsed
    }

    suspend fun updateProfile(token: String, request: ProfileUpdateRequest): ProfileUpdateResponse {
        val response = client.post("$API_BASE/api/profile") {
            contentType(ContentType.Application.Json)
            header("X-Runner-Token", token)
            setBody(request)
        }
        val parsed = parseBody<ProfileUpdateResponse>(response)
        if (!response.status.isSuccess() || !parsed.ok) {
            throw ApiException(response.status.value, parsed.error?.takeIf { it.isNotBlank() } ?: fallbackError(response.status.value))
        }
        return parsed
    }

    suspend fun syncWorkout(token: String, request: WorkoutSyncRequest): WorkoutSyncResponse =
        client.post("$API_BASE/api/workouts") {
            contentType(ContentType.Application.Json)
            header("X-Runner-Token", token)
            setBody(request)
        }.body()

    suspend fun leaderboard(): LeaderboardResponse =
        client.get("$API_BASE/api/leaderboard").body()

    suspend fun kudos(token: String, workoutId: String): KudosResponse =
        client.post("$API_BASE/api/kudos") {
            contentType(ContentType.Application.Json)
            header("X-Runner-Token", token)
            setBody(KudosRequest(workoutId))
        }.body()

    suspend fun teamPlan(): TeamPlanResponse =
        client.get("$API_BASE/api/plan").body()

    suspend fun addTeamWorkout(token: String, request: CreateTeamWorkoutRequest): TeamExtraWorkout =
        client.post("$API_BASE/api/plan") {
            contentType(ContentType.Application.Json)
            header("X-Runner-Token", token)
            setBody(request)
        }.body()

    suspend fun fetchBytes(url: String): ByteArray =
        client.get(url) {
            headers { append("User-Agent", "BiobeatRun/1.0 (Walk the Talk)") }
        }.readRawBytes()

    private suspend inline fun <reified T> parseBody(response: HttpResponse): T {
        val text = response.bodyAsText()
        return runCatching { json.decodeFromString(serializer<T>(), text) }.getOrElse {
            if (!response.status.isSuccess()) {
                val error = runCatching { json.decodeFromString(ApiErrorBody.serializer(), text).error }.getOrNull()
                throw ApiException(response.status.value, error?.takeIf { msg -> msg.isNotBlank() } ?: fallbackError(response.status.value))
            }
            throw ApiException(response.status.value, apiStrings().invalidServerResponse)
        }
    }

    private fun fallbackError(status: Int): String {
        val strings = apiStrings()
        return when (status) {
            429 -> strings.tooManyAttempts
            503 -> strings.serverUnavailable
            else -> strings.serverError(status)
        }
    }
}

private fun apiStrings() = appStringsFor(AppLocale.resolved(systemLanguageCode()))

fun defaultHttpClient(): HttpClient = HttpClient {
    expectSuccess = false
    install(ContentNegotiation) {
        json(
            Json {
                ignoreUnknownKeys = true
                isLenient = true
                encodeDefaults = true
                explicitNulls = false
            },
        )
    }
}
