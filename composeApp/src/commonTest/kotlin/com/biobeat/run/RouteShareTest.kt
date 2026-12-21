package com.biobeat.run

import com.biobeat.run.domain.IntervalPhase
import com.biobeat.run.domain.RoutePoint
import com.biobeat.run.domain.RouteShareGeometry
import com.biobeat.run.domain.routeShareFileName
import com.biobeat.run.ui.ROUTE_MAP_OVERLAY_Z
import com.biobeat.run.ui.ROUTE_MAP_TILE_Z
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RouteShareTest {
    @Test
    fun emptyRouteProducesNoProjectedPoints() {
        val projection = RouteShareGeometry.project(
            route = emptyList(),
            width = 900f,
            height = 560f,
            padding = 36f,
        )
        assertTrue(projection.isEmpty)
        assertTrue(projection.points.isEmpty())
        assertNull(projection.start)
        assertNull(projection.end)
    }

    @Test
    fun singlePointIsCenteredInsidePaddedCanvas() {
        val point = RoutePoint(32.0853, 34.7818, IntervalPhase.RUN, 1_000)
        val width = 900f
        val height = 560f
        val padding = 36f
        val projection = RouteShareGeometry.project(listOf(point), width, height, padding)
        val projected = assertNotNull(projection.start)
        assertEquals(projected, projection.end)
        assertEquals(1, projection.points.size)
        assertTrue(abs(projected.x - width / 2f) < 1.5f, "x=${projected.x}")
        assertTrue(abs(projected.y - height / 2f) < 1.5f, "y=${projected.y}")
        assertTrue(projected.x in padding..(width - padding))
        assertTrue(projected.y in padding..(height - padding))
    }

    @Test
    fun normalRouteFitsInsidePaddingAndKeepsStartAndEnd() {
        val route = listOf(
            RoutePoint(32.0800, 34.7800, IntervalPhase.RUN, 1_000),
            RoutePoint(32.0820, 34.7830, IntervalPhase.RUN, 2_000),
            RoutePoint(32.0810, 34.7860, IntervalPhase.WALK, 3_000),
            RoutePoint(32.0845, 34.7840, IntervalPhase.RUN, 4_000),
        )
        val width = 960f
        val height = 540f
        val padding = 40f
        val projection = RouteShareGeometry.project(route, width, height, padding)
        assertEquals(route.size, projection.points.size)
        projection.points.forEach { point ->
            assertTrue(point.x >= padding - 0.01f, "x ${point.x} below padding")
            assertTrue(point.x <= width - padding + 0.01f, "x ${point.x} above padded width")
            assertTrue(point.y >= padding - 0.01f, "y ${point.y} below padding")
            assertTrue(point.y <= height - padding + 0.01f, "y ${point.y} above padded height")
        }
        val start = assertNotNull(projection.start)
        val end = assertNotNull(projection.end)
        assertEquals(projection.points.first(), start)
        assertEquals(projection.points.last(), end)
        assertTrue(start != end)
        val lats = route.map { it.lat }
        val north = route[lats.indexOf(lats.max())]
        val south = route[lats.indexOf(lats.min())]
        val northY = projection.points[route.indexOf(north)].y
        val southY = projection.points[route.indexOf(south)].y
        assertTrue(northY < southY, "north should render above south")
    }

    @Test
    fun routeShareFileNameSanitizesWorkoutId() {
        assertEquals("route_abc-12.png", routeShareFileName("abc-12"))
        assertEquals("route_workout.png", routeShareFileName("???"))
        assertEquals("route_w1d1.png", routeShareFileName("w1d1"))
    }

    @Test
    fun routeOverlayAlwaysDrawsAboveMapTiles() {
        assertTrue(ROUTE_MAP_OVERLAY_Z > ROUTE_MAP_TILE_Z)
        assertEquals(0f, ROUTE_MAP_TILE_Z)
        assertEquals(1f, ROUTE_MAP_OVERLAY_Z)
    }
}
