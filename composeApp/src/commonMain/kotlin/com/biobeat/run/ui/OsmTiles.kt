package com.biobeat.run.ui

import androidx.compose.ui.graphics.ImageBitmap
import com.biobeat.run.data.BiobeatApi
import com.biobeat.run.domain.RoutePoint
import org.jetbrains.compose.resources.decodeToImageBitmap
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.ln
import kotlin.math.sinh
import kotlin.math.tan

data class OsmTile(
    val bitmap: ImageBitmap,
    val north: Double,
    val south: Double,
    val west: Double,
    val east: Double,
)

suspend fun loadOsmTiles(route: List<RoutePoint>, api: BiobeatApi = BiobeatApi()): List<OsmTile> {
    if (route.size < 2) return emptyList()
    val zoom = 16
    val xs = route.map { lonToTileX(it.lon, zoom) }
    val ys = route.map { latToTileY(it.lat, zoom) }
    val minX = xs.min().coerceAtLeast(0)
    val maxX = xs.max()
    val minY = ys.min().coerceAtLeast(0)
    val maxY = ys.max()
    if ((maxX - minX + 1) * (maxY - minY + 1) > 9) return emptyList()
    val tiles = mutableListOf<OsmTile>()
    for (x in minX..maxX) {
        for (y in minY..maxY) {
            val bytes = runCatching {
                api.fetchBytes("https://tile.openstreetmap.org/$zoom/$x/$y.png")
            }.getOrNull() ?: continue
            val bitmap = runCatching { bytes.decodeToImageBitmap() }.getOrNull() ?: continue
            tiles += OsmTile(
                bitmap = bitmap,
                north = tileYToLat(y, zoom),
                south = tileYToLat(y + 1, zoom),
                west = tileXToLon(x, zoom),
                east = tileXToLon(x + 1, zoom),
            )
        }
    }
    return tiles
}

private fun lonToTileX(lon: Double, zoom: Int): Int =
    (((lon + 180.0) / 360.0) * (1 shl zoom)).toInt()

private fun latToTileY(lat: Double, zoom: Int): Int {
    val latRad = lat * PI / 180.0
    val n = 1 shl zoom
    return ((1.0 - ln(tan(latRad) + 1.0 / kotlin.math.cos(latRad)) / PI) / 2.0 * n).toInt()
}

private fun tileXToLon(x: Int, zoom: Int): Double = x / (1 shl zoom).toDouble() * 360.0 - 180.0

private fun tileYToLat(y: Int, zoom: Int): Double {
    val n = PI - 2.0 * PI * y / (1 shl zoom)
    return 180.0 / PI * atan(sinh(n))
}
