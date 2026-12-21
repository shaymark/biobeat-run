package com.biobeat.run.data

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.headers
import io.ktor.client.statement.readRawBytes
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

const val API_BASE = "https://biobeat-run-api.vercel.app"

class BiobeatApi(
    private val client: HttpClient = defaultHttpClient(),
) {
    suspend fun join(request: JoinRequest): JoinResponse =
        client.post("$API_BASE/api/join") {
            contentType(ContentType.Application.Json)
            setBody(request)
        }.body()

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
}

fun defaultHttpClient(): HttpClient = HttpClient {
    expectSuccess = false
    install(ContentNegotiation) {
        json(
            Json {
                ignoreUnknownKeys = true
                isLenient = true
                encodeDefaults = true
            },
        )
    }
}
