package com.biobeat.run

import com.biobeat.run.domain.IntervalPhase
import com.biobeat.run.domain.RoutePoint
import com.biobeat.run.ui.OsmTileByteCache
import com.biobeat.run.ui.SHARE_MAP_HEIGHT
import com.biobeat.run.ui.SHARE_MAP_LEFT
import com.biobeat.run.ui.SHARE_MAP_TOP
import com.biobeat.run.ui.SHARE_MAP_WIDTH
import com.biobeat.run.ui.isPngBytes
import com.biobeat.run.ui.loadRouteShareMapTiles
import com.biobeat.run.ui.planOsmTiles
import com.biobeat.run.ui.planRouteShareMap
import com.biobeat.run.ui.routeMapProjection
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

class RouteShareMapTest {
    private val route = listOf(
        RoutePoint(32.0800, 34.7800, IntervalPhase.WARMUP, 1_000),
        RoutePoint(32.0820, 34.7830, IntervalPhase.RUN, 2_000),
        RoutePoint(32.0810, 34.7860, IntervalPhase.WALK, 3_000),
        RoutePoint(32.0845, 34.7840, IntervalPhase.COOLDOWN, 4_000),
    )
    private val longRoute = listOf(
        RoutePoint(32.0500, 34.7500, IntervalPhase.RUN, 1_000),
        RoutePoint(32.1100, 34.7900, IntervalPhase.RUN, 2_000),
        RoutePoint(32.1500, 34.8300, IntervalPhase.RUN, 3_000),
    )
    private val pngHeader = byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte(), 13, 10, 26, 10, 0, 0, 0, 13)

    @Test
    fun shareTilesUseSamePlanAndProjectionAsInAppRouteMap() {
        for (r in listOf(route, longRoute, listOf(route.first()))) {
            val (layout, indices) = planRouteShareMap(r)
            val inApp = planOsmTiles(r, SHARE_MAP_WIDTH, SHARE_MAP_HEIGHT)
            assertEquals(inApp.zoom, layout.zoom)
            assertEquals(inApp.tiles, indices)
            assertTrue(layout.slots.isNotEmpty())
            val projection = routeMapProjection(r, SHARE_MAP_WIDTH, SHARE_MAP_HEIGHT)
            layout.slots.zip(indices).forEach { (slot, index) ->
                val tl = projection.project(index.north, index.west, SHARE_MAP_WIDTH, SHARE_MAP_HEIGHT)
                val br = projection.project(index.south, index.east, SHARE_MAP_WIDTH, SHARE_MAP_HEIGHT)
                assertTrue(abs(slot.left - (SHARE_MAP_LEFT + tl.x)) <= 1f, "left ${slot.left} vs ${tl.x}")
                assertTrue(abs(slot.top - (SHARE_MAP_TOP + tl.y)) <= 1f, "top ${slot.top} vs ${tl.y}")
                assertTrue(abs(slot.right - (SHARE_MAP_LEFT + br.x)) <= 1f)
                assertTrue(abs(slot.bottom - (SHARE_MAP_TOP + br.y)) <= 1f)
                assertTrue(slot.right > slot.left && slot.bottom > slot.top)
            }
        }
    }

    @Test
    fun shareTilesCoverMapRectEdgeToEdgeAndRouteStaysInside() {
        for (r in listOf(route, longRoute)) {
            val (layout, _) = planRouteShareMap(r)
            assertTrue(layout.coversMapEdgeToEdge(), "tiles leave a border: ${layout.slots}")
            assertTrue(layout.zoom in 1..17)
            val projection = routeMapProjection(r, SHARE_MAP_WIDTH, SHARE_MAP_HEIGHT)
            r.forEach { p ->
                val o = projection.project(p.lat, p.lon, SHARE_MAP_WIDTH, SHARE_MAP_HEIGHT)
                val x = SHARE_MAP_LEFT + o.x
                val y = SHARE_MAP_TOP + o.y
                assertTrue(x in layout.mapLeft..layout.mapRight, "x=$x")
                assertTrue(y in layout.mapTop..layout.mapBottom, "y=$y")
                val containing = layout.slots.filter { x >= it.left - 1f && x <= it.right + 1f && y >= it.top - 1f && y <= it.bottom + 1f }
                assertTrue(containing.isNotEmpty(), "route point not covered by any tile")
            }
        }
    }

    @Test
    fun adjacentShareTilesAreSeamless() {
        val (layout, indices) = planRouteShareMap(route)
        layout.slots.zip(indices).forEach { (a, ia) ->
            layout.slots.zip(indices).forEach { (b, ib) ->
                if (ib.x == ia.x + 1 && ib.y == ia.y) assertTrue(abs(a.right - b.left) <= 1f, "horizontal seam")
                if (ib.y == ia.y + 1 && ib.x == ia.x) assertTrue(abs(a.bottom - b.top) <= 1f, "vertical seam")
            }
        }
    }

    @Test
    fun emptyRoutePlansNoTiles() {
        val (layout, indices) = planRouteShareMap(emptyList())
        assertTrue(indices.isEmpty())
        assertTrue(layout.slots.isEmpty())
        assertFalse(layout.coversMapEdgeToEdge())
    }

    @Test
    fun pngByteValidationRejectsEmptyAndGarbageTiles() {
        assertFalse(isPngBytes(null))
        assertFalse(isPngBytes(ByteArray(0)))
        assertFalse(isPngBytes("<html>blocked</html>".encodeToByteArray()))
        assertTrue(isPngBytes(pngHeader))
    }

    @Test
    fun cachedTilesAreReusedWithoutNetwork() = runBlocking {
        OsmTileByteCache.clear()
        val (_, indices) = planRouteShareMap(route)
        indices.forEach { OsmTileByteCache.put(it, pngHeader) }
        val tiles = loadRouteShareMapTiles(route, timeoutMs = 1L)
        assertEquals(indices.size, tiles.size)
        tiles.forEach { assertTrue(isPngBytes(it.bytes)) }
        OsmTileByteCache.clear()
        assertTrue(loadRouteShareMapTiles(emptyList()).isEmpty())
    }
}
