package com.biobeat.run

import com.biobeat.run.data.LeaderboardResponse
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LiveLeaderboardDecodeTest {
    // Same config as BiobeatApi.json
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
        explicitNulls = false
    }

    @Test
    fun decodesExactLiveLeaderboardResponseWithoutToken() {
        val live = """{"teamStats":{"totalRunners":0,"totalWorkouts":0,"totalDistanceKm":0,"weeklyDistanceKm":0,"weeklyWorkouts":0,"weeklyGoalKm":100,"weeklyKm":0,"weeklyGoalWorkouts":30,"memberCount":0},"members":[],"feed":[],"generatedAt":"2026-12-22T09:58:11.486Z","tokenValid":null}"""
        val parsed = json.decodeFromString(LeaderboardResponse.serializer(), live)
        assertNull(parsed.tokenValid)
        assertEquals(0, parsed.members.size)
    }

    @Test
    fun decodesExactLiveLeaderboardResponseWithStaleToken() {
        val live = """{"teamStats":{"totalRunners":0,"totalWorkouts":0,"totalDistanceKm":0,"weeklyDistanceKm":0,"weeklyWorkouts":0,"weeklyGoalKm":100,"weeklyKm":0,"weeklyGoalWorkouts":30,"memberCount":0},"members":[],"feed":[],"generatedAt":"2026-12-22T09:58:12.940Z","tokenValid":false}"""
        val parsed = json.decodeFromString(LeaderboardResponse.serializer(), live)
        assertEquals(false, parsed.tokenValid)
    }
}
