package com.biobeat.run.data

import com.biobeat.run.domain.AppLocale
import com.biobeat.run.platform.systemLanguageCode
import com.biobeat.run.ui.appStringsFor
import io.ktor.client.HttpClient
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

    suspend fun join(request: JoinRequest): JoinResponse {
        val response = client.post("$API_BASE/api/join") {
            contentType(ContentType.Application.Json)
            setBody(request)
        }
        val parsed = parseSuccessBody<JoinResponse>(response)
        if (parsed.token.isBlank()) {
            throw ApiException(response.status.value, apiStrings().missingServerToken)
        }
        return parsed
    }

    suspend fun requestAuthCode(email: String): AuthRequestCodeResponse {
        val response = client.post("$API_BASE/api/auth-request-code") {
            contentType(ContentType.Application.Json)
            setBody(AuthRequestCodeRequest(email))
        }
        val parsed = parseSuccessBody<AuthRequestCodeResponse>(response)
        if (!parsed.ok) {
            throw ApiException(response.status.value, parsed.error?.takeIf { it.isNotBlank() } ?: fallbackError(response.status.value))
        }
        return parsed
    }

    suspend fun verifyAuthCode(request: AuthVerifyCodeRequest): AuthVerifyCodeResponse {
        val response = client.post("$API_BASE/api/auth-verify-code") {
            contentType(ContentType.Application.Json)
            setBody(request)
        }
        val parsed = parseSuccessBody<AuthVerifyCodeResponse>(response)
        if (!parsed.ok) {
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
        val parsed = parseSuccessBody<ProfileUpdateResponse>(response)
        if (!parsed.ok) {
            throw ApiException(response.status.value, parsed.error?.takeIf { it.isNotBlank() } ?: fallbackError(response.status.value))
        }
        return parsed
    }

    suspend fun syncWorkout(token: String, request: WorkoutSyncRequest): WorkoutSyncResponse {
        val response = client.post("$API_BASE/api/workouts") {
            contentType(ContentType.Application.Json)
            header("X-Runner-Token", token)
            setBody(request)
        }
        val parsed = parseSuccessBody<WorkoutSyncResponse>(response)
        if (!parsed.ok || parsed.id.isNullOrBlank()) {
            throw ApiException(
                response.status.value,
                parsed.error?.takeIf { it.isNotBlank() } ?: apiStrings().invalidServerResponse,
            )
        }
        return parsed
    }

    suspend fun leaderboard(token: String? = null): LeaderboardResponse {
        val response = client.get("$API_BASE/api/leaderboard") {
            if (!token.isNullOrBlank()) header("X-Runner-Token", token)
        }
        return parseSuccessBody(response)
    }

    suspend fun kudos(token: String, workoutId: String): KudosResponse {
        val response = client.post("$API_BASE/api/kudos") {
            contentType(ContentType.Application.Json)
            header("X-Runner-Token", token)
            setBody(KudosRequest(workoutId))
        }
        val parsed = parseSuccessBody<KudosResponse>(response)
        if (!parsed.ok) {
            throw ApiException(response.status.value, parsed.error?.takeIf { it.isNotBlank() } ?: fallbackError(response.status.value))
        }
        return parsed
    }

    suspend fun latestVersion(): VersionResponse {
        val response = client.get("$API_BASE/api/version")
        return parseSuccessBody(response)
    }

    suspend fun teamPlan(): TeamPlanResponse {
        val response = client.get("$API_BASE/api/plan")
        return parseSuccessBody(response)
    }

    suspend fun addTeamWorkout(token: String, request: CreateTeamWorkoutRequest): TeamExtraWorkout {
        val response = client.post("$API_BASE/api/plan") {
            contentType(ContentType.Application.Json)
            header("X-Runner-Token", token)
            setBody(request)
        }
        val parsed = parseSuccessBody<TeamExtraWorkout>(response)
        if (parsed.id.isBlank()) {
            throw ApiException(response.status.value, apiStrings().invalidServerResponse)
        }
        return parsed
    }

    suspend fun fetchBytes(url: String): ByteArray =
        client.get(url) {
            headers { append("User-Agent", "BiobeatRun/1.0 (Walk the Talk)") }
        }.readRawBytes()

    private suspend inline fun <reified T> parseSuccessBody(response: HttpResponse): T {
        val text = response.bodyAsText()
        if (!response.status.isSuccess()) {
            val error = runCatching { json.decodeFromString(ApiErrorBody.serializer(), text).error }.getOrNull()
            throw ApiException(
                response.status.value,
                error?.takeIf { msg -> msg.isNotBlank() } ?: fallbackError(response.status.value),
            )
        }
        return runCatching { json.decodeFromString(serializer<T>(), text) }.getOrElse {
            throw ApiException(response.status.value, apiStrings().invalidServerResponse)
        }
    }

    private fun fallbackError(status: Int): String {
        val strings = apiStrings()
        return when (status) {
            401 -> strings.loginAgain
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
