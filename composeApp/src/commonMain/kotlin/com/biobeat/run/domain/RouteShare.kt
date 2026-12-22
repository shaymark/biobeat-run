package com.biobeat.run.domain

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.time.ExperimentalTime
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

data class ProjectedPoint(
    val x: Float,
    val y: Float,
)

data class RouteProjection(
    val points: List<ProjectedPoint>,
    val start: ProjectedPoint?,
    val end: ProjectedPoint?,
) {
    val isEmpty: Boolean get() = points.isEmpty()
}

data class RouteSharePalette(
    val background: Long,
    val card: Long,
    val map: Long,
    val grid: Long,
    val border: Long,
    val text: Long,
    val muted: Long,
    val route: Long,
    val start: Long,
    val end: Long,
)

data class RouteShareImageSpec(
    val workoutId: String,
    val title: String,
    val dateLabel: String,
    val distanceLabel: String,
    val durationLabel: String,
    val paceLabel: String,
    val speedLabel: String,
    val route: List<RoutePoint>,
    val dark: Boolean,
    val width: Int = 1080,
    val height: Int = 1080,
    val hebrew: Boolean = true,
    val distanceCaption: String = "מרחק",
    val durationCaption: String = "זמן",
    val paceCaption: String = "קצב",
    val speedCaption: String = "מהירות",
    val startCaption: String = "התחלה",
    val endCaption: String = "סיום",
    /** OSM street-map tiles to draw under the route (empty = styled background fallback). */
    val mapTiles: List<RouteShareMapTile> = emptyList(),
) {
    val palette: RouteSharePalette
        get() = if (dark) DarkRouteSharePalette else LightRouteSharePalette

    val fileName: String
        get() = routeShareFileName(workoutId)
}

val LightRouteSharePalette = RouteSharePalette(
    background = 0xFFF8FAFC,
    card = 0xFFFFFFFF,
    map = 0xFFE2E8F0,
    grid = 0xFFCBD5E1,
    border = 0xFFE2E8F0,
    text = 0xFF0F172A,
    muted = 0xFF334155,
    route = 0xFF0099BC,
    start = 0xFF16A34A,
    end = 0xFFD97706,
)

val DarkRouteSharePalette = RouteSharePalette(
    background = 0xFF0B1220,
    card = 0xFF131C2E,
    map = 0xFF1E293B,
    grid = 0xFF334155,
    border = 0xFF263348,
    text = 0xFFF8FAFC,
    muted = 0xFF94A3B8,
    route = 0xFF00B4D8,
    start = 0xFF22C55E,
    end = 0xFFF59E0B,
)

object RouteShareGeometry {
    /** ~72m. Short and stationary routes stay readable without hyper-zooming the map. */
    const val DEFAULT_MIN_SPAN = 0.00065

    fun project(
        route: List<RoutePoint>,
        width: Float,
        height: Float,
        padding: Float,
        minSpan: Double = DEFAULT_MIN_SPAN,
    ): RouteProjection {
        if (route.isEmpty() || width <= 0f || height <= 0f) {
            return RouteProjection(emptyList(), null, null)
        }
        val pad = padding.coerceAtLeast(0f)
        val innerWidth = (width - pad * 2f).coerceAtLeast(1f)
        val innerHeight = (height - pad * 2f).coerceAtLeast(1f)
        val minLat = route.minOf { it.lat }
        val maxLat = route.maxOf { it.lat }
        val minLon = route.minOf { it.lon }
        val maxLon = route.maxOf { it.lon }
        val midLatRad = ((minLat + maxLat) / 2.0) * PI / 180.0
        val lonScale = cos(midLatRad).let { if (it.isNaN() || it == 0.0) 1.0 else it }
        val rawXSpan = (maxLon - minLon) * lonScale
        val rawYSpan = maxLat - minLat
        val xSpan = max(minSpan, rawXSpan)
        val ySpan = max(minSpan, rawYSpan)
        val xPad = (xSpan - rawXSpan) / 2.0
        val yPad = (ySpan - rawYSpan) / 2.0
        val scale = min(innerWidth / xSpan.toFloat(), innerHeight / ySpan.toFloat())
        val drawnWidth = xSpan.toFloat() * scale
        val drawnHeight = ySpan.toFloat() * scale
        val originX = pad + (innerWidth - drawnWidth) / 2f
        val originY = pad + (innerHeight - drawnHeight) / 2f

        fun projectPoint(lat: Double, lon: Double): ProjectedPoint {
            val xNorm = ((((lon - minLon) * lonScale) + xPad) / xSpan).toFloat()
            val yNorm = (((lat - minLat) + yPad) / ySpan).toFloat()
            return ProjectedPoint(
                x = originX + xNorm * drawnWidth,
                y = originY + (1f - yNorm) * drawnHeight,
            )
        }

        val points = route.map { projectPoint(it.lat, it.lon) }
        return RouteProjection(
            points = points,
            start = points.first(),
            end = points.last(),
        )
    }
}

fun routeShareFileName(workoutId: String): String {
    val safe = workoutId.filter { it.isLetterOrDigit() || it == '-' || it == '_' }.ifBlank { "workout" }
    return "route_$safe.png"
}

@OptIn(ExperimentalTime::class)
fun formatWorkoutShareDate(startedAtMs: Long): String {
    val local = Instant.fromEpochMilliseconds(startedAtMs.coerceAtLeast(0L))
        .toLocalDateTime(TimeZone.currentSystemDefault())
    val day = local.day.toString().padStart(2, '0')
    val month = (local.month.ordinal + 1).toString().padStart(2, '0')
    return "$day.$month.${local.year}"
}

fun CompletedWorkout.toRouteShareImageSpec(dark: Boolean, hebrew: Boolean = true): RouteShareImageSpec {
    val run = SpeedStats(runDistanceMeters, runDurationSec)
    val freeRun = kind == WorkoutKind.FREE_RUN
    val overallAvg = overallAverageKmh(totalDistanceMeters, durationSec)
    val overallPace = formatFreeRunPace(totalDistanceMeters, durationSec)
    val paceUnit = if (hebrew) "דק'/ק\"מ" else "min/km"
    return RouteShareImageSpec(
        workoutId = id,
        title = localizeStoredWorkoutTitle(titleHe, definitionId, hebrew, week),
        dateLabel = formatWorkoutShareDate(startedAtMs),
        distanceLabel = formatDistanceKm(totalDistanceMeters, hebrew),
        durationLabel = formatDuration(durationSec),
        paceLabel = if (freeRun) {
            if (overallPace == "--:--") "--:--" else "$overallPace $paceUnit"
        } else {
            formatPace(run.paceMinPerKm, hebrew)
        },
        speedLabel = if (freeRun) formatKmh(overallAvg, hebrew) else formatKmh(run.kmh, hebrew),
        route = route,
        dark = dark,
        hebrew = hebrew,
        distanceCaption = if (hebrew) "מרחק" else "Distance",
        durationCaption = if (hebrew) "זמן" else "Time",
        paceCaption = if (hebrew) "קצב" else "Pace",
        speedCaption = if (hebrew) "מהירות" else "Speed",
        startCaption = if (hebrew) "התחלה" else "Start",
        endCaption = if (hebrew) "סיום" else "Finish",
    )
}

/** Destination rect (card pixels) of one OSM tile inside the share card map area. */
data class RouteShareTileSlot(
    val zoom: Int,
    val x: Int,
    val y: Int,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
)

class RouteShareMapTile(
    val slot: RouteShareTileSlot,
    val bytes: ByteArray,
)

data class RouteShareMapLayout(
    val mapLeft: Float,
    val mapTop: Float,
    val mapWidth: Float,
    val mapHeight: Float,
    val zoom: Int,
    val slots: List<RouteShareTileSlot>,
) {
    val mapRight: Float get() = mapLeft + mapWidth
    val mapBottom: Float get() = mapTop + mapHeight

    /** True when the planned tiles cover the whole map rectangle edge-to-edge (no gray border). */
    fun coversMapEdgeToEdge(tolerance: Float = 1.5f): Boolean {
        if (slots.isEmpty()) return false
        return slots.minOf { it.left } <= mapLeft + tolerance &&
            slots.minOf { it.top } <= mapTop + tolerance &&
            slots.maxOf { it.right } >= mapRight - tolerance &&
            slots.maxOf { it.bottom } >= mapBottom - tolerance
    }
}

const val ROUTE_SHARE_OSM_ATTRIBUTION = "© OpenStreetMap"
