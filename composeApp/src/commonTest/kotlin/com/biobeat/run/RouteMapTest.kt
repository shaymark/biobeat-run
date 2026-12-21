package com.biobeat.run

import com.biobeat.run.domain.CompletedWorkout
import com.biobeat.run.domain.IntervalPhase
import com.biobeat.run.domain.RoutePoint
import com.biobeat.run.domain.WorkoutKind
import com.biobeat.run.ui.OSM_MAX_TILES
import com.biobeat.run.ui.OsmTilePlan
import com.biobeat.run.ui.RouteMapTileBounds
import com.biobeat.run.ui.planOsmTiles
import com.biobeat.run.ui.preferredOsmZoom
import com.biobeat.run.ui.routeMapProjection
import com.biobeat.run.ui.routeSpanMeters
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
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
    fun arrivingTilesDoNotMoveOrShrinkTheRoute() {
        val width = 1080f
        val height = 660f
        val oversizedTiles = listOf(
            RouteMapTileBounds(north = 32.20, south = 31.90, west = 34.50, east = 35.05),
        )
        val before = routeMapProjection(historyRoute, width, height)
        val after = routeMapProjection(historyRoute, width, height, oversizedTiles)
        assertEquals(before.latSpan, after.latSpan, 0.0)
        assertEquals(before.lonSpan, after.lonSpan, 0.0)
        historyRoute.forEach { point ->
            val bare = before.project(point.lat, point.lon, width, height)
            val withTiles = after.project(point.lat, point.lon, width, height)
            assertEquals(bare.x, withTiles.x, 0.001f, "x moved when tiles arrived")
            assertEquals(bare.y, withTiles.y, 0.001f, "y moved when tiles arrived")
            assertTrue(bare.x in width * 0.17f..width * 0.83f, "x=${bare.x}")
            assertTrue(bare.y in height * 0.17f..height * 0.83f, "y=${bare.y}")
        }
        val xs = historyRoute.map { before.project(it.lat, it.lon, width, height).x }
        val ys = historyRoute.map { before.project(it.lat, it.lon, width, height).y }
        val routeSpan = max(xs.max() - xs.min(), ys.max() - ys.min())
        assertTrue(routeSpan > min(width, height) * 0.45f, "route collapsed to $routeSpan px")
        val north = historyRoute.maxBy { it.lat }
        val south = historyRoute.minBy { it.lat }
        val northY = before.project(north.lat, north.lon, width, height).y
        val southY = before.project(south.lat, south.lon, width, height).y
        assertTrue(northY < southY, "north should render above south")
    }

    @Test
    fun viewportFillsTheCardEdgeToEdgeAndTilesCoverIt() {
        val width = 960f
        val height = 540f
        val projection = routeMapProjection(historyRoute, width, height)
        val northWest = projection.project(projection.maxLat, projection.minLon, width, height)
        val southEast = projection.project(projection.minLat, projection.maxLon, width, height)
        assertEquals(0f, northWest.x, 0.05f)
        assertEquals(0f, northWest.y, 0.05f)
        assertEquals(width, southEast.x, 0.05f)
        assertEquals(height, southEast.y, 0.05f)

        val plan = planOsmTiles(historyRoute, width, height)
        assertTilesCoverViewport(historyRoute, width, height, plan)
        val coveredNorth = plan.tiles.maxOf { it.north }
        val coveredSouth = plan.tiles.minOf { it.south }
        val coveredWest = plan.tiles.minOf { it.west }
        val coveredEast = plan.tiles.maxOf { it.east }
        val tileNorthWest = projection.project(coveredNorth, coveredWest, width, height)
        val tileSouthEast = projection.project(coveredSouth, coveredEast, width, height)
        assertTrue(tileNorthWest.x <= 0.5f && tileNorthWest.y <= 0.5f, "tiles leave a gap at the top-left")
        assertTrue(tileSouthEast.x >= width - 0.5f && tileSouthEast.y >= height - 0.5f, "tiles leave a gap at the bottom-right")

        val withTiles = routeMapProjection(
            historyRoute,
            width,
            height,
            plan.tiles.map { RouteMapTileBounds(it.north, it.south, it.west, it.east) },
        )
        val start = projection.project(historyRoute.first().lat, historyRoute.first().lon, width, height)
        val startWithTiles = withTiles.project(historyRoute.first().lat, historyRoute.first().lon, width, height)
        assertEquals(start.x, startWithTiles.x, 0.001f)
        assertEquals(start.y, startWithTiles.y, 0.001f)
    }

    @Test
    fun geographicAspectMatchesTheCard() {
        val width = 800f
        val height = 500f
        val projection = routeMapProjection(historyRoute, width, height)
        val midLat = (projection.minLat + projection.maxLat) / 2.0
        val lonScale = cos(midLat * PI / 180.0)
        val geoAspect = (projection.lonSpan * lonScale) / projection.latSpan
        assertEquals(width / height.toDouble(), geoAspect, 0.001)

        val lat = 32.08
        val meters = 200.0
        val dLat = meters / 111_320.0
        val dLon = meters / (111_320.0 * cos(lat * PI / 180.0))
        val square = routeMapProjection(
            listOf(
                RoutePoint(lat, 34.78, IntervalPhase.RUN, 1_000),
                RoutePoint(lat + dLat, 34.78, IntervalPhase.RUN, 2_000),
                RoutePoint(lat, 34.78 + dLon, IntervalPhase.RUN, 3_000),
            ),
            900f,
            900f,
        )
        val origin = square.project(lat, 34.78, 900f, 900f)
        val north = square.project(lat + dLat, 34.78, 900f, 900f)
        val east = square.project(lat, 34.78 + dLon, 900f, 900f)
        assertEquals(abs(origin.y - north.y), abs(east.x - origin.x), 1.5f)
    }

    @Test
    fun dynamicZoomUsesStreetDetailForShortRunsAndStepsDownForLongRuns() {
        val width = 1080f
        val height = 660f
        val short = eastbound(30.0)
        val long = eastbound(5_000.0)
        assertTrue(abs(routeSpanMeters(short) - 30.0) < 0.5, "span=${routeSpanMeters(short)}")
        assertTrue(abs(routeSpanMeters(long) - 5_000.0) < 1.0, "span=${routeSpanMeters(long)}")
        assertEquals(17, preferredOsmZoom(routeSpanMeters(short)))
        assertEquals(16, preferredOsmZoom(800.0))
        assertEquals(15, preferredOsmZoom(2_000.0))
        assertEquals(14, preferredOsmZoom(3_000.0))
        assertEquals(13, preferredOsmZoom(routeSpanMeters(long)))

        val shortPlan = planOsmTiles(short, width, height)
        val longPlan = planOsmTiles(long, width, height)
        assertEquals(17, shortPlan.zoom)
        assertEquals(13, longPlan.zoom)
        assertTilesCoverViewport(short, width, height, shortPlan)
        assertTilesCoverViewport(long, width, height, longPlan)

        val shortProjection = routeMapProjection(short, width, height)
        val ends = short.map { shortProjection.project(it.lat, it.lon, width, height) }
        val dx = abs(ends[0].x - ends[1].x)
        assertTrue(dx > width * 0.08f, "30m route is a dot, dx=$dx")
        assertTrue(dx < width * 0.45f, "30m route is hyper-zoomed, dx=$dx")
        val mercatorWidth = shortProjection.lonSpan * cos(32.08 * PI / 180.0)
        assertTrue(mercatorWidth >= 0.0005, "viewport too tight: $mercatorWidth")
        assertTrue(shortProjection.latSpan >= 0.0005, "viewport too tight: ${shortProjection.latSpan}")

        val longProjection = routeMapProjection(long, width, height)
        val longEnds = long.map { longProjection.project(it.lat, it.lon, width, height) }
        val longDx = abs(longEnds[0].x - longEnds[1].x)
        assertEquals(0.60f, longDx / width, 0.03f)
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
        val projection = routeMapProjection(restored.route, 800f, 400f)
        val start = projection.project(restored.route.first().lat, restored.route.first().lon, 800f, 400f)
        val end = projection.project(restored.route.last().lat, restored.route.last().lon, 800f, 400f)
        assertTrue(start.x in 0f..800f)
        assertTrue(end.y in 0f..400f)
        assertTrue(start != end)
    }

    private fun assertTilesCoverViewport(
        route: List<RoutePoint>,
        width: Float,
        height: Float,
        plan: OsmTilePlan,
    ) {
        assertTrue(plan.tiles.isNotEmpty())
        assertTrue(plan.tiles.size <= OSM_MAX_TILES, "fetched ${plan.tiles.size} tiles at zoom ${plan.zoom}")
        val projection = routeMapProjection(route, width, height)
        assertTrue(plan.tiles.maxOf { it.north } >= projection.maxLat - 1e-6)
        assertTrue(plan.tiles.minOf { it.south } <= projection.minLat + 1e-6)
        assertTrue(plan.tiles.minOf { it.west } <= projection.minLon + 1e-6)
        assertTrue(plan.tiles.maxOf { it.east } >= projection.maxLon - 1e-6)
    }

    private fun eastbound(meters: Double, lat: Double = 32.08, lon: Double = 34.78): List<RoutePoint> {
        val dLon = meters / (111_320.0 * cos(lat * PI / 180.0))
        return listOf(
            RoutePoint(lat, lon, IntervalPhase.RUN, 1_000),
            RoutePoint(lat, lon + dLon, IntervalPhase.RUN, 2_000),
        )
    }
}
