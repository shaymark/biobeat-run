package com.biobeat.run

import com.biobeat.run.domain.CompletedWorkout
import com.biobeat.run.domain.IntervalPhase
import com.biobeat.run.domain.RoutePoint
import com.biobeat.run.domain.WorkoutKind
import com.biobeat.run.ui.RouteMapTileBounds
import com.biobeat.run.ui.routeMapProjection
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RouteMapTest {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val historyRoute = listOf(
        RoutePoint(32.0800, 34.7800, IntervalPhase.WARMUP, 1_000),
        RoutePoint(32.0820, 34.7830, IntervalPhase.RUN, 2_000),
        RoutePoint(32.0810, 34.7860, IntervalPhase.WALK, 3_000),
        RoutePoint(32.0845, 34.7840, IntervalPhase.COOLDOWN, 4_000),
    )

    @Test
    fun historyRoutePointsStayInsideTheSameViewportAsMapTiles() {
        val tiles = listOf(
            RouteMapTileBounds(north = 32.0860, south = 32.0780, west = 34.7780, east = 34.7880),
        )
        val width = 960f
        val height = 540f
        val projection = routeMapProjection(historyRoute, tiles)
        historyRoute.forEach { point ->
            val projected = projection.project(point.lat, point.lon, width, height)
            assertTrue(projected.x in projection.pad..(width - projection.pad), "x=${projected.x}")
            assertTrue(projected.y in projection.pad..(height - projection.pad), "y=${projected.y}")
        }
        tiles.forEach { tile ->
            val northWest = projection.project(tile.north, tile.west, width, height)
            val southEast = projection.project(tile.south, tile.east, width, height)
            assertTrue(northWest.x < southEast.x)
            assertTrue(northWest.y < southEast.y)
        }
        val start = projection.project(historyRoute.first().lat, historyRoute.first().lon, width, height)
        val end = projection.project(historyRoute.last().lat, historyRoute.last().lon, width, height)
        assertTrue(start != end)
    }

    @Test
    fun savedHistoryWorkoutKeepsRoutePointsThroughJsonStorage() {
        val workout = CompletedWorkout(
            id = "hist-1",
            definitionId = "w1d1",
            titleHe = "יום 1",
            kind = WorkoutKind.PLAN,
            startedAtMs = 1_000,
            endedAtMs = 5_000,
            durationSec = 4,
            totalDistanceMeters = 800.0,
            runDistanceMeters = 500.0,
            walkDistanceMeters = 300.0,
            runDurationSec = 2,
            walkDurationSec = 2,
            outdoor = true,
            route = historyRoute,
        )
        val restored = json.decodeFromString<CompletedWorkout>(json.encodeToString(workout))
        assertEquals(historyRoute, restored.route)
        assertEquals(4, restored.route.size)
        val projection = routeMapProjection(restored.route)
        val start = projection.project(restored.route.first().lat, restored.route.first().lon, 800f, 400f)
        val end = projection.project(restored.route.last().lat, restored.route.last().lon, 800f, 400f)
        assertTrue(start.x in 0f..800f)
        assertTrue(end.y in 0f..400f)
    }
}
