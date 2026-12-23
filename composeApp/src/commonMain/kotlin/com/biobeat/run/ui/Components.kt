package com.biobeat.run.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.biobeat.run.domain.AppLanguage
import com.biobeat.run.domain.IntervalPhase
import com.biobeat.run.domain.IntervalSpec
import com.biobeat.run.domain.RoutePoint
import com.biobeat.run.domain.ThemeMode
import com.biobeat.run.domain.UserProfile
import com.biobeat.run.domain.appLanguageSelectorLabel
import com.biobeat.run.domain.themeModeLabel
import com.biobeat.run.generated.resources.Res
import com.biobeat.run.generated.resources.biobeat_app_icon
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import org.jetbrains.compose.resources.painterResource

const val LEADERBOARD_URL = "https://biobeat-run.vercel.app/#leaderboard"

@Composable
fun AthleticScreen(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().background(Ice).navigationBarsPadding()) {
        content()
    }
}

@Composable
fun BiobeatLogo(modifier: Modifier = Modifier, size: Dp = 56.dp) {
    Image(
        painter = painterResource(Res.drawable.biobeat_app_icon),
        contentDescription = null,
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.22f)),
        contentScale = ContentScale.Crop,
    )
}

@Composable
fun IceCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CardIce)
            .border(1.dp, BorderSubtle, RoundedCornerShape(16.dp))
            .padding(16.dp),
    ) { content() }
}

@Composable
fun WorkoutCard(
    icon: String,
    title: String,
    subtitle: String,
    done: Boolean = false,
    onClick: (() -> Unit)? = null,
    action: (@Composable () -> Unit)? = null,
) {
    val colors = biobeatColors()
    IceCard(modifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(42.dp)
                    .background(RunCyanSoft, CircleShape),
                contentAlignment = Alignment.Center,
            ) { Text(icon, fontSize = 20.sp) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text((if (done) "✓ " else "") + title, fontWeight = FontWeight.Bold, color = colors.onBackground, fontSize = 16.sp)
                Text(subtitle, color = TextMuted, fontSize = 13.sp)
            }
        }
        if (action != null) {
            Spacer(Modifier.height(12.dp))
            action()
        }
    }
}

@Composable
fun PrimaryButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = biobeatColors()
    SolidButton(text, modifier, colors.primary, colors.onPrimary, enabled && !loading, loading, onClick)
}

@Composable
fun SecondaryButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Box(
        modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(CardIce)
            .border(1.5.dp, Cyan, RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = if (enabled) Cyan else TextMuted, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
}

@Composable
fun SlateButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = biobeatColors()
    SolidButton(text, modifier, colors.slate, colors.onSlate, true, false, onClick)
}

@Composable
fun GreenButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = biobeatColors()
    SolidButton(text, modifier, colors.run, colors.onPrimary, true, false, onClick)
}

@Composable
fun StopButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = biobeatColors()
    SolidButton(text, modifier, colors.danger, Color.White, true, false, onClick)
}

@Composable
private fun SolidButton(
    text: String,
    modifier: Modifier,
    background: Color,
    content: Color,
    enabled: Boolean,
    loading: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (enabled) background else BorderSubtle)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (loading) {
            CircularProgressIndicator(color = content, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
        } else {
            Text(text, color = if (enabled) content else TextMuted, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
    }
}

@Composable
fun ThemeToggleButton() {
    val colors = biobeatColors()
    val theme = LocalThemeController.current
    Box(
        Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.headerChip)
            .clickable(onClick = theme.toggleLightDark),
        contentAlignment = Alignment.Center,
    ) {
        Text(if (theme.isDark) "☀️" else "🌙", fontSize = 18.sp)
    }
}

@Composable
fun ThemeModeSelector(
    selected: ThemeMode,
    onSelect: (ThemeMode) -> Unit,
) {
    val colors = biobeatColors()
    val strings = appStrings()
    val language = resolvedLanguage()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(strings.appearance, fontWeight = FontWeight.Bold, color = colors.onBackground)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            ThemeMode.entries.forEach { mode ->
                val active = selected == mode
                Box(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (active) colors.primary else colors.elevated)
                        .border(1.dp, if (active) colors.primary else colors.border, RoundedCornerShape(12.dp))
                        .clickable { onSelect(mode) }
                        .padding(horizontal = 8.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        themeModeLabel(mode, language),
                        color = if (active) colors.onPrimary else colors.onBackground,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
fun LanguageSelector(
    selected: AppLanguage,
    onSelect: (AppLanguage) -> Unit,
) {
    val colors = biobeatColors()
    val strings = appStrings()
    val language = resolvedLanguage()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(strings.language, fontWeight = FontWeight.Bold, color = colors.onBackground)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            AppLanguage.entries.forEach { mode ->
                val active = selected == mode
                Box(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (active) colors.primary else colors.elevated)
                        .border(1.dp, if (active) colors.primary else colors.border, RoundedCornerShape(12.dp))
                        .clickable { onSelect(mode) }
                        .padding(horizontal = 8.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        appLanguageSelectorLabel(mode, language),
                        color = if (active) colors.onPrimary else colors.onBackground,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
fun NavyHeader(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    profile: UserProfile? = null,
    onProfile: (() -> Unit)? = null,
    applyStatusBarInset: Boolean = true,
) {
    val colors = biobeatColors()
    Column(Modifier.fillMaxWidth().background(colors.header)) {
        Column(
            Modifier
                .fillMaxWidth()
                .then(if (applyStatusBarInset) Modifier.statusBarsPadding() else Modifier)
                .padding(horizontal = 20.dp, vertical = 16.dp),
        ) {
            if (onBack != null) {
                BackBarButton(onBack)
                Spacer(Modifier.height(10.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                BiobeatLogo(size = 36.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("biobeat  ·  RUN", color = colors.onHeader, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Text(title, color = colors.onHeader, fontWeight = FontWeight.Bold, fontSize = 22.sp)
                }
                ThemeToggleButton()
                if (profile != null && onProfile != null) {
                    Spacer(Modifier.width(8.dp))
                    ProfileChip(profile, onProfile)
                }
            }
            if (subtitle != null) {
                Spacer(Modifier.height(6.dp))
                Text(subtitle, color = colors.onHeaderMuted, fontSize = 14.sp)
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(colors.headerBorder),
        )
    }
}

@Composable
fun ProfileChip(profile: UserProfile, onClick: () -> Unit) {
    val colors = biobeatColors()
    Row(
        Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(colors.headerChip)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AvatarBubble(profile.avatarEmoji, profile.avatarColor, size = 32.dp)
        Spacer(Modifier.width(8.dp))
        Text(appStrings().profile, color = colors.onHeader, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}

@Composable
fun BackBarButton(onBack: () -> Unit) {
    val colors = biobeatColors()
    Row(
        Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(colors.headerChip)
            .clickable(onClick = onBack)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(appStrings().backChevron, color = colors.onHeader, fontWeight = FontWeight.Bold, fontSize = 22.sp)
        Spacer(Modifier.width(8.dp))
        Text(appStrings().back, color = colors.onHeader, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
}

@Composable
fun MarathonHeroCard(days: Int, slogan: String) {
    val colors = biobeatColors()
    IceCard {
        val strings = appStrings()
        Text(strings.marathonTitle, color = colors.onBackground, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Spacer(Modifier.height(4.dp))
        Text(strings.raceSubtitle, color = TextMuted, fontSize = 14.sp)
        Spacer(Modifier.height(10.dp))
        Text(strings.daysToFinish(days), color = Cyan, fontWeight = FontWeight.Bold, fontSize = 26.sp)
        Spacer(Modifier.height(4.dp))
        Text(slogan, color = colors.onBackground, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun LiveTimer(remainingLabel: String, phase: IntervalPhase) {
    val colors = biobeatColors()
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(phaseColor(phase))
                .padding(horizontal = 14.dp, vertical = 6.dp),
        ) {
            Text(appStrings().phaseLabel(phase), color = colors.onPrimary, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(12.dp))
        Text(
            remainingLabel,
            color = colors.onBackground,
            fontSize = 56.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            textAlign = TextAlign.Center,
            style = TextStyle(
                textDirection = TextDirection.Ltr,
                textAlign = TextAlign.Center,
                fontSize = 56.sp,
                fontWeight = FontWeight.Bold,
            ),
        )
    }
}

@Composable
fun phaseColor(phase: IntervalPhase): Color {
    val colors = biobeatColors()
    return when (phase) {
        IntervalPhase.WARMUP -> colors.primary
        IntervalPhase.RUN, IntervalPhase.FREE_RUN -> colors.primary
        IntervalPhase.WALK -> colors.run
        IntervalPhase.COOLDOWN -> IndigoCalm
    }
}

internal enum class IntervalSegmentVisual {
    Completed,
    Active,
    Upcoming,
}

internal fun intervalSegmentVisual(index: Int, current: Int): IntervalSegmentVisual = when {
    index < current -> IntervalSegmentVisual.Completed
    index == current -> IntervalSegmentVisual.Active
    else -> IntervalSegmentVisual.Upcoming
}

private val IntervalActiveAmber = Color(0xFFF59E0B)
private val IntervalCompletedCyanLight = Color(0xFF7EC8D8)
private val IntervalCompletedCyanDark = Color(0xFF2F7F93)

@Composable
fun IntervalTimeline(intervals: List<IntervalSpec>, current: Int, progress: Float) {
    val colors = biobeatColors()
    val completedColor = if (colors.isDark) IntervalCompletedCyanDark else IntervalCompletedCyanLight
    val clampedProgress = progress.coerceIn(0.04f, 1f)
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().height(12.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            intervals.forEachIndexed { index, spec ->
                val segmentModifier = Modifier
                    .weight(spec.durationSec.coerceAtMost(600).toFloat().coerceAtLeast(1f))
                    .height(12.dp)
                    .clip(RoundedCornerShape(6.dp))
                when (intervalSegmentVisual(index, current)) {
                    IntervalSegmentVisual.Completed -> {
                        Box(segmentModifier.background(completedColor))
                    }
                    IntervalSegmentVisual.Active -> {
                        Box(
                            segmentModifier
                                .border(1.5.dp, IntervalActiveAmber, RoundedCornerShape(6.dp))
                                .background(BorderSubtle),
                        ) {
                            Box(
                                Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(clampedProgress)
                                    .background(IntervalActiveAmber),
                            )
                        }
                    }
                    IntervalSegmentVisual.Upcoming -> {
                        Box(segmentModifier.background(BorderSubtle))
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(BorderSubtle),
        ) {
            Box(
                Modifier
                    .fillMaxWidth(clampedProgress)
                    .height(8.dp)
                    .background(IntervalActiveAmber),
            )
        }
    }
}

@Composable
fun MetricGrid(
    distance: String,
    currentSpeed: String,
    avgRun: String,
    avgWalk: String,
    freeRun: Boolean = false,
    avgSpeed: String = "0.0",
    avgPace: String = "--:--",
) {
    val strings = appStrings()
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricCard(strings.distanceKm, distance, Modifier.weight(1f))
            MetricCard(strings.currentSpeedKmh, currentSpeed, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (freeRun) {
                MetricCard(strings.avgSpeedKmh, avgSpeed, Modifier.weight(1f))
                MetricCard(strings.avgPaceMinKm, avgPace, Modifier.weight(1f))
            } else {
                MetricCard(strings.avgRunKmh, avgRun, Modifier.weight(1f))
                MetricCard(strings.avgWalkKmh, avgWalk, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun MetricCard(label: String, value: String, modifier: Modifier) {
    val colors = biobeatColors()
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(CardIce)
            .border(1.dp, BorderSubtle, RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, color = colors.onBackground, fontWeight = FontWeight.Bold, fontSize = 22.sp)
        Spacer(Modifier.height(4.dp))
        Text(label, color = TextMuted, fontSize = 12.sp)
    }
}

@Composable
fun GpsDebugLine(line: String) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Text(
            text = line,
            color = TextMuted,
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Start,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
        )
    }
}

internal const val ROUTE_VIEW_PADDING_FRACTION = 0.20
internal const val ROUTE_VIEW_MIN_SPAN_DEGREES = 0.00065

internal data class RouteMapTileBounds(
    val north: Double,
    val south: Double,
    val west: Double,
    val east: Double,
)

internal data class RouteMapProjection(
    val minLat: Double,
    val minLon: Double,
    val latSpan: Double,
    val lonSpan: Double,
    val width: Float,
    val height: Float,
) {
    val maxLat: Double get() = minLat + latSpan
    val maxLon: Double get() = minLon + lonSpan

    fun project(lat: Double, lon: Double, width: Float, height: Float): Offset {
        val xNorm = if (lonSpan == 0.0) 0.5 else (lon - minLon) / lonSpan
        val yNorm = if (latSpan == 0.0) 0.5 else (lat - minLat) / latSpan
        return Offset(
            (xNorm * width).toFloat(),
            ((1.0 - yNorm) * height).toFloat(),
        )
    }
}

@Suppress("UNUSED_PARAMETER")
internal fun routeMapProjection(
    route: List<RoutePoint>,
    width: Float,
    height: Float,
    tiles: List<RouteMapTileBounds> = emptyList(),
): RouteMapProjection {
    // Tile bounds are ignored on purpose. Fitting them zoomed a short route out
    // to the OSM tile edges as soon as the tiles finished loading.
    val canvasWidth = if (width > 0f) width else 1f
    val canvasHeight = if (height > 0f) height else 1f
    if (route.isEmpty()) {
        return RouteMapProjection(
            minLat = 0.0,
            minLon = 0.0,
            latSpan = ROUTE_VIEW_MIN_SPAN_DEGREES,
            lonSpan = ROUTE_VIEW_MIN_SPAN_DEGREES,
            width = canvasWidth,
            height = canvasHeight,
        )
    }
    val minRouteLat = route.minOf { it.lat }
    val maxRouteLat = route.maxOf { it.lat }
    val minRouteLon = route.minOf { it.lon }
    val maxRouteLon = route.maxOf { it.lon }
    val centerLat = (minRouteLat + maxRouteLat) / 2.0
    val centerLon = (minRouteLon + maxRouteLon) / 2.0
    val lonScale = cos(centerLat * PI / 180.0).let { scale ->
        if (scale.isNaN() || scale < 0.01) 0.01 else scale
    }
    val contentFraction = 1.0 - 2.0 * ROUTE_VIEW_PADDING_FRACTION
    val rawX = (maxRouteLon - minRouteLon) * lonScale
    val rawY = maxRouteLat - minRouteLat
    var viewX = max(rawX, ROUTE_VIEW_MIN_SPAN_DEGREES) / contentFraction
    var viewY = max(rawY, ROUTE_VIEW_MIN_SPAN_DEGREES) / contentFraction
    val canvasAspect = canvasWidth.toDouble() / canvasHeight.toDouble()
    if (viewX / viewY < canvasAspect) {
        viewX = viewY * canvasAspect
    } else {
        viewY = viewX / canvasAspect
    }
    val latSpan = viewY
    val lonSpan = viewX / lonScale
    return RouteMapProjection(
        minLat = centerLat - latSpan / 2.0,
        minLon = centerLon - lonSpan / 2.0,
        latSpan = latSpan,
        lonSpan = lonSpan,
        width = canvasWidth,
        height = canvasHeight,
    )
}

internal fun rasterizeRouteMap(
    width: Int,
    height: Int,
    route: List<RoutePoint>,
    tiles: List<OsmTile>,
    colors: BiobeatColors,
    density: Density,
    layoutDirection: LayoutDirection,
): ImageBitmap {
    val image = ImageBitmap(width.coerceAtLeast(1), height.coerceAtLeast(1))
    CanvasDrawScope().draw(
        density = density,
        layoutDirection = layoutDirection,
        canvas = Canvas(image),
        size = Size(image.width.toFloat(), image.height.toFloat()),
    ) {
        drawRouteMap(route, tiles, colors)
    }
    return image
}

private fun DrawScope.drawRouteMap(
    route: List<RoutePoint>,
    tiles: List<OsmTile>,
    colors: BiobeatColors,
) {
    drawRect(colors.mapPlaceholder)
    if (route.isEmpty()) {
        drawCircle(colors.primary.copy(alpha = 0.3f), radius = size.minDimension / 6f, center = center)
        return
    }
    val projection = routeMapProjection(route, size.width, size.height)
    clipRect {
        tiles.forEach { tile ->
            val topLeft = projection.project(tile.north, tile.west, size.width, size.height)
            val bottomRight = projection.project(tile.south, tile.east, size.width, size.height)
            val left = floor(topLeft.x).toInt()
            val top = floor(topLeft.y).toInt()
            val right = ceil(bottomRight.x).toInt()
            val bottom = ceil(bottomRight.y).toInt()
            drawImage(
                image = tile.bitmap,
                dstOffset = IntOffset(left, top),
                dstSize = IntSize(
                    (right - left).coerceAtLeast(1),
                    (bottom - top).coerceAtLeast(1),
                ),
                filterQuality = FilterQuality.Medium,
            )
        }
    }
    val halo = if (colors.isDark) Color.Black.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.92f)
    val haloWidth = 7.dp.toPx()
    val lineWidth = 4.5.dp.toPx()
    val markerHalo = 8.dp.toPx()
    val markerFill = 6.dp.toPx()
    val markerDot = 2.5.dp.toPx()
    for (i in 1 until route.size) {
        val a = projection.project(route[i - 1].lat, route[i - 1].lon, size.width, size.height)
        val b = projection.project(route[i].lat, route[i].lon, size.width, size.height)
        drawLine(halo, a, b, strokeWidth = haloWidth, cap = StrokeCap.Round)
    }
    for (i in 1 until route.size) {
        val a = projection.project(route[i - 1].lat, route[i - 1].lon, size.width, size.height)
        val b = projection.project(route[i].lat, route[i].lon, size.width, size.height)
        val color = when (route[i].phase) {
            IntervalPhase.RUN, IntervalPhase.FREE_RUN -> colors.walk
            else -> colors.run
        }
        drawLine(color, a, b, strokeWidth = lineWidth, cap = StrokeCap.Round)
    }
    val start = projection.project(route.first().lat, route.first().lon, size.width, size.height)
    val end = projection.project(route.last().lat, route.last().lon, size.width, size.height)
    drawCircle(halo, radius = markerHalo, center = start)
    drawCircle(halo, radius = markerHalo, center = end)
    drawCircle(colors.run, radius = markerFill, center = start)
    drawCircle(colors.onBackground, radius = markerFill, center = end)
    drawCircle(colors.logoMark, radius = markerDot, center = start)
    drawCircle(colors.walk, radius = markerDot, center = end)
}

@Composable
fun RouteMap(
    route: List<RoutePoint>,
    modifier: Modifier = Modifier,
    tiles: List<OsmTile> = emptyList(),
) {
    val colors = biobeatColors()
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    BoxWithConstraints(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(colors.mapPlaceholder),
    ) {
        val widthPx = constraints.maxWidth
        val heightPx = constraints.maxHeight
        if (widthPx <= 0 || heightPx <= 0) return@BoxWithConstraints
        var loadedTiles by remember(route, widthPx, heightPx) { mutableStateOf(tiles) }
        LaunchedEffect(route, widthPx, heightPx, tiles) {
            loadedTiles = if (tiles.isNotEmpty()) {
                tiles
            } else if (route.isEmpty()) {
                emptyList()
            } else {
                loadOsmTiles(route, widthPx.toFloat(), heightPx.toFloat())
            }
        }
        val bitmap = remember(route, loadedTiles, colors, widthPx, heightPx, density, layoutDirection) {
            rasterizeRouteMap(
                width = widthPx,
                height = heightPx,
                route = route,
                tiles = loadedTiles,
                colors = colors,
                density = density,
                layoutDirection = layoutDirection,
            )
        }
        Image(
            bitmap = bitmap,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.FillBounds,
        )
    }
}

@Composable
fun StatChip(label: String, value: String) {
    val colors = biobeatColors()
    Column(
        Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(CardIce)
            .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, color = colors.onBackground, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text(label, color = TextMuted, fontSize = 12.sp)
    }
}

@Composable
fun AvatarBubble(emoji: String, colorHex: String, size: Dp = 42.dp) {
    val colors = biobeatColors()
    val color = runCatching { Color(parseHex(colorHex)) }.getOrDefault(Cyan)
    Box(
        Modifier
            .size(size)
            .background(color, CircleShape)
            .border(2.dp, colors.avatarRing, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(emoji, fontSize = 20.sp)
    }
}

fun parseHex(hex: String): Long {
    val clean = hex.removePrefix("#")
    return ("FF$clean").toLong(16)
}

@Composable
fun SectionTitle(text: String) {
    Text(text, color = biobeatColors().onBackground, fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.padding(vertical = 4.dp))
}

@Composable
fun KeyValueRow(label: String, value: String) {
    val colors = biobeatColors()
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            color = TextMuted,
            modifier = Modifier.weight(1f),
        )
        Text(
            value,
            color = colors.onBackground,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
fun WeeklyKmMeter(km: Double, goal: Double, workouts: Int) {
    val colors = biobeatColors()
    val strings = appStrings()
    val progress = if (goal <= 0.0) 0f else (km / goal).toFloat().coerceIn(0f, 1f)
    IceCard {
        Text(strings.weeklyChallenge, fontWeight = FontWeight.Bold, color = colors.onBackground)
        Spacer(Modifier.height(6.dp))
        Text(strings.weeklyMeterLine(formatMeter(km), formatMeter(goal), workouts), color = TextMuted)
        Spacer(Modifier.height(10.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(BorderSubtle),
        ) {
            Box(
                Modifier
                    .fillMaxWidth(progress.coerceAtLeast(0.04f))
                    .height(10.dp)
                    .background(Cyan),
            )
        }
    }
}

private fun formatMeter(value: Double): String {
    val rounded = (value * 10).toInt() / 10.0
    return if (rounded % 1.0 == 0.0) rounded.toInt().toString() else rounded.toString()
}

data class PodiumMember(
    val name: String,
    val emoji: String,
    val color: String,
    val detail: String,
)

@Composable
fun AthleticPodium(top: List<PodiumMember>) {
    if (top.isEmpty()) return
    val colors = biobeatColors()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        top.take(3).forEachIndexed { index, member ->
            val medal = listOf("🥇", "🥈", "🥉")[index]
            IceCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(medal, fontSize = 24.sp)
                    Spacer(Modifier.width(10.dp))
                    AvatarBubble(member.emoji, member.color)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(member.name, fontWeight = FontWeight.Bold, color = colors.onBackground)
                        Text(member.detail, color = TextMuted, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun AthleticBottomBar(selected: Int, onSelect: (Int) -> Unit) {
    val strings = appStrings()
    val items = listOf(strings.tabHome, strings.tabPlan, strings.tabHistory, strings.tabTeam)
    Row(
        Modifier
            .fillMaxWidth()
            .background(CardIce)
            .border(1.dp, BorderSubtle)
            .navigationBarsPadding()
            .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        items.forEachIndexed { index, label ->
            val active = selected == index
            Text(
                label,
                color = if (active) Cyan else TextMuted,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (active) RunCyanSoft else Color.Transparent)
                    .clickable { onSelect(index) }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
fun ShareWorkoutCard(
    title: String,
    distance: String,
    duration: String,
    runLine: String,
    walkLine: String? = null,
) {
    val colors = biobeatColors()
    val strings = appStrings()
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.shareCard)
            .border(1.dp, colors.border, RoundedCornerShape(16.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(strings.shareBrandLine, color = colors.onShareCard, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        Text(title, color = colors.onShareCard, fontWeight = FontWeight.Bold, fontSize = 22.sp)
        Text(strings.shareDistanceDuration(distance, duration), color = colors.onShareCard, fontWeight = FontWeight.Bold)
        Text(runLine, color = colors.onShareCard)
        if (!walkLine.isNullOrBlank()) {
            Text(walkLine, color = colors.onShareCard)
        }
        Spacer(Modifier.height(6.dp))
        Text(strings.joinLeaderboard, color = colors.onShareCard, fontSize = 13.sp)
        Text(LEADERBOARD_URL, color = colors.onShareCard, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}
