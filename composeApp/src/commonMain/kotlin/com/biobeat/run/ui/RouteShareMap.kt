package com.biobeat.run.ui

import com.biobeat.run.data.BiobeatApi
import com.biobeat.run.domain.RoutePoint
import com.biobeat.run.domain.RouteShareImageSpec
import com.biobeat.run.domain.RouteShareMapLayout
import com.biobeat.run.domain.RouteShareMapTile
import com.biobeat.run.domain.RouteShareTileSlot
import kotlin.math.ceil
import kotlin.math.floor
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

/** Share card geometry, in the fixed 1080x1080 card pixels (see RouteShareRenderer on each platform). */
internal const val SHARE_MAP_LEFT = 72f
internal const val SHARE_MAP_TOP = 258f
internal const val SHARE_MAP_WIDTH = 936f
internal const val SHARE_MAP_HEIGHT = 502f
internal const val SHARE_TILE_TIMEOUT_MS = 4_000L
private const val SHARE_TILE_CACHE_LIMIT = 96

/** Small in-memory cache of raw OSM tile PNG bytes, shared by the in-app RouteMap and the share image. */
internal object OsmTileByteCache {
    private val mutex = Mutex()
    private val entries = LinkedHashMap<String, ByteArray>()

    private fun key(tile: OsmTileIndex) = "${tile.zoom}/${tile.x}/${tile.y}"

    suspend fun get(tile: OsmTileIndex): ByteArray? = mutex.withLock { entries[key(tile)] }

    suspend fun put(tile: OsmTileIndex, bytes: ByteArray) = mutex.withLock {
        val k = key(tile)
        entries.remove(k)
        entries[k] = bytes
        while (entries.size > SHARE_TILE_CACHE_LIMIT) {
            val oldest = entries.keys.firstOrNull() ?: break
            entries.remove(oldest)
        }
    }

    suspend fun clear() = mutex.withLock { entries.clear() }
}

/**
 * Plans the OSM tile grid for the share card's map rectangle using exactly the same
 * [routeMapProjection] / [planOsmTiles] logic as the in-app [RouteMap], and computes each
 * tile's destination rect in card pixels (edge-to-edge, floor/ceil like RouteMap to avoid seams).
 */
internal fun planRouteShareMap(
    route: List<RoutePoint>,
    mapWidth: Float = SHARE_MAP_WIDTH,
    mapHeight: Float = SHARE_MAP_HEIGHT,
    mapLeft: Float = SHARE_MAP_LEFT,
    mapTop: Float = SHARE_MAP_TOP,
): Pair<RouteShareMapLayout, List<OsmTileIndex>> {
    if (route.isEmpty() || mapWidth <= 0f || mapHeight <= 0f) {
        return RouteShareMapLayout(mapLeft, mapTop, mapWidth, mapHeight, 0, emptyList()) to emptyList()
    }
    val plan = planOsmTiles(route, mapWidth, mapHeight)
    val projection = routeMapProjection(route, mapWidth, mapHeight)
    val slots = plan.tiles.map { tile ->
        val topLeft = projection.project(tile.north, tile.west, mapWidth, mapHeight)
        val bottomRight = projection.project(tile.south, tile.east, mapWidth, mapHeight)
        RouteShareTileSlot(
            zoom = tile.zoom,
            x = tile.x,
            y = tile.y,
            left = mapLeft + floor(topLeft.x),
            top = mapTop + floor(topLeft.y),
            right = mapLeft + ceil(bottomRight.x),
            bottom = mapTop + ceil(bottomRight.y),
        )
    }
    return RouteShareMapLayout(mapLeft, mapTop, mapWidth, mapHeight, plan.zoom, slots) to plan.tiles
}

internal fun isPngBytes(bytes: ByteArray?): Boolean =
    bytes != null && bytes.size > 8 &&
        bytes[0] == 0x89.toByte() && bytes[1] == 'P'.code.toByte() &&
        bytes[2] == 'N'.code.toByte() && bytes[3] == 'G'.code.toByte()

/**
 * Loads the OSM tiles for the share image. Cached bytes (from the in-app map or a previous share)
 * are reused instantly; missing tiles are fetched in parallel with an overall [timeoutMs] budget so
 * sharing never hangs offline. Tiles that fail are simply skipped (styled background fallback).
 */
suspend fun loadRouteShareMapTiles(
    route: List<RoutePoint>,
    api: BiobeatApi = BiobeatApi(),
    timeoutMs: Long = SHARE_TILE_TIMEOUT_MS,
    mapWidth: Float = SHARE_MAP_WIDTH,
    mapHeight: Float = SHARE_MAP_HEIGHT,
): List<RouteShareMapTile> {
    val (layout, indices) = planRouteShareMap(route, mapWidth, mapHeight)
    if (indices.isEmpty()) return emptyList()
    val bytesByIndex = HashMap<Int, ByteArray>()
    val missing = mutableListOf<Int>()
    indices.forEachIndexed { i, index ->
        val cached = OsmTileByteCache.get(index)
        if (isPngBytes(cached)) bytesByIndex[i] = cached!! else missing += i
    }
    if (missing.isNotEmpty()) {
        val fetched = withTimeoutOrNull(timeoutMs) {
            coroutineScope {
                missing.map { i ->
                    async {
                        val index = indices[i]
                        val bytes = runCatching {
                            api.fetchBytes("https://tile.openstreetmap.org/${index.zoom}/${index.x}/${index.y}.png")
                        }.getOrNull()
                        if (isPngBytes(bytes)) {
                            OsmTileByteCache.put(index, bytes!!)
                            i to bytes
                        } else {
                            null
                        }
                    }
                }.awaitAll()
            }
        }
        fetched?.filterNotNull()?.forEach { (i, bytes) -> bytesByIndex[i] = bytes }
    }
    return layout.slots.mapIndexedNotNull { i, slot ->
        bytesByIndex[i]?.let { RouteShareMapTile(slot, it) }
    }
}

/** Returns a copy of [spec] carrying the OSM map tiles for its route (empty when offline / no route). */
suspend fun RouteShareImageSpec.withRouteShareMapTiles(): RouteShareImageSpec =
    if (route.isEmpty()) this else copy(mapTiles = runCatching { loadRouteShareMapTiles(route) }.getOrDefault(emptyList()))
