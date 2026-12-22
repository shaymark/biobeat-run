package com.biobeat.run.ui

import androidx.compose.ui.graphics.ImageBitmap
import com.biobeat.run.data.BiobeatApi
import com.biobeat.run.domain.RoutePoint
import org.jetbrains.compose.resources.decodeToImageBitmap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.sinh
import kotlin.math.tan

internal const val OSM_MAX_TILES = 12
private const val METERS_PER_DEGREE = 111_320.0
private const val TILE_EDGE_EPSILON = 1e-9

data class OsmTile(
    val bitmap: ImageBitmap,
    val north: Double,
    val south: Double,
    val west: Double,
    val east: Double,
)

internal data class OsmTileIndex(
    val zoom: Int,
    val x: Int,
    val y: Int,
) {
    val north: Double get() = tileYToLat(y, zoom)
    val south: Double get() = tileYToLat(y + 1, zoom)
    val west: Double get() = tileXToLon(x, zoom)
    val east: Double get() = tileXToLon(x + 1, zoom)
}

internal data class OsmTilePlan(
    val zoom: Int,
    val tiles: List<OsmTileIndex>,
)

internal fun routeSpanMeters(route: List<RoutePoint>): Double {
    if (route.isEmpty()) return 0.0
    val minLat = route.minOf { it.lat }
    val maxLat = route.maxOf { it.lat }
    val minLon = route.minOf { it.lon }
    val maxLon = route.maxOf { it.lon }
    val midLat = (minLat + maxLat) / 2.0
    val latMeters = (maxLat - minLat) * METERS_PER_DEGREE
    val lonMeters = (maxLon - minLon) * METERS_PER_DEGREE * cos(midLat * PI / 180.0)
    return max(latMeters, abs(lonMeters))
}

internal fun preferredOsmZoom(spanMeters: Double): Int = when {
    spanMeters < 400.0 -> 17
    spanMeters < 1_200.0 -> 16
    spanMeters < 2_500.0 -> 15
    spanMeters < 5_000.0 -> 14
    else -> 13
}

internal fun planOsmTiles(
    route: List<RoutePoint>,
    width: Float,
    height: Float,
): OsmTilePlan {
    if (route.isEmpty() || width <= 0f || height <= 0f) return OsmTilePlan(preferredOsmZoom(0.0), emptyList())
    val viewport = routeMapProjection(route, width, height)
    var zoom = preferredOsmZoom(routeSpanMeters(route))
    var tiles = tilesCovering(viewport, zoom)
    while (tiles.size > OSM_MAX_TILES && zoom > 0) {
        zoom -= 1
        tiles = tilesCovering(viewport, zoom)
    }
    return OsmTilePlan(zoom, tiles)
}

suspend fun loadOsmTiles(
    route: List<RoutePoint>,
    width: Float,
    height: Float,
    api: BiobeatApi = BiobeatApi(),
): List<OsmTile> {
    val plan = planOsmTiles(route, width, height)
    if (plan.tiles.isEmpty()) return emptyList()
    val tiles = mutableListOf<OsmTile>()
    for (index in plan.tiles) {
        val bytes = OsmTileByteCache.get(index) ?: runCatching {
            api.fetchBytes("https://tile.openstreetmap.org/${index.zoom}/${index.x}/${index.y}.png")
        }.getOrNull()?.also { if (isPngBytes(it)) OsmTileByteCache.put(index, it) } ?: continue
        val bitmap = runCatching { bytes.decodeToImageBitmap() }.getOrNull() ?: continue
        tiles += OsmTile(
            bitmap = bitmap,
            north = index.north,
            south = index.south,
            west = index.west,
            east = index.east,
        )
    }
    return tiles
}

private fun tilesCovering(viewport: RouteMapProjection, zoom: Int): List<OsmTileIndex> {
    val n = 1 shl zoom
    val minX = lonToTileX(viewport.minLon, zoom).coerceIn(0, n - 1)
    val maxX = lonToTileX(viewport.maxLon - TILE_EDGE_EPSILON, zoom).coerceIn(0, n - 1)
    val minY = latToTileY(viewport.maxLat, zoom).coerceIn(0, n - 1)
    val maxY = latToTileY(viewport.minLat + TILE_EDGE_EPSILON, zoom).coerceIn(0, n - 1)
    return buildList {
        for (x in minOf(minX, maxX)..maxOf(minX, maxX)) {
            for (y in minOf(minY, maxY)..maxOf(minY, maxY)) {
                add(OsmTileIndex(zoom, x, y))
            }
        }
    }
}

private fun lonToTileX(lon: Double, zoom: Int): Int =
    floor(((lon + 180.0) / 360.0) * (1 shl zoom)).toInt()

private fun latToTileY(lat: Double, zoom: Int): Int {
    val clamped = lat.coerceIn(-85.05112878, 85.05112878)
    val latRad = clamped * PI / 180.0
    val n = (1 shl zoom).toDouble()
    return floor((1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * n).toInt()
}

private fun tileXToLon(x: Int, zoom: Int): Double = x / (1 shl zoom).toDouble() * 360.0 - 180.0

private fun tileYToLat(y: Int, zoom: Int): Double {
    val n = PI - 2.0 * PI * y / (1 shl zoom)
    return 180.0 / PI * atan(sinh(n))
}
