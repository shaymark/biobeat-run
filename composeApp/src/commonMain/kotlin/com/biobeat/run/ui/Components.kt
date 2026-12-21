package com.biobeat.run.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.biobeat.run.domain.IntervalPhase
import com.biobeat.run.domain.IntervalSpec
import com.biobeat.run.domain.RoutePoint
import com.biobeat.run.domain.UserProfile
import kotlin.math.max
import kotlin.math.min

const val LEADERBOARD_URL = "https://biobeat-run.vercel.app/#leaderboard"

@Composable
fun AthleticScreen(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().background(Ice)) {
        content()
    }
}

@Composable
fun BiobeatLogo(modifier: Modifier = Modifier, size: Dp = 56.dp) {
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        drawCircle(Cyan, radius = min(w, h) / 2f)
        val path = Path().apply {
            moveTo(w * 0.16f, h * 0.52f)
            lineTo(w * 0.32f, h * 0.52f)
            lineTo(w * 0.40f, h * 0.30f)
            lineTo(w * 0.52f, h * 0.74f)
            lineTo(w * 0.60f, h * 0.44f)
            lineTo(w * 0.68f, h * 0.52f)
            lineTo(w * 0.84f, h * 0.52f)
        }
        drawPath(path, Color.White, style = Stroke(width = w * 0.07f, cap = StrokeCap.Round))
    }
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
                Text((if (done) "✓ " else "") + title, fontWeight = FontWeight.Bold, color = NavyDeep, fontSize = 16.sp)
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
    SolidButton(text, modifier, Cyan, Color.White, enabled && !loading, loading, onClick)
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
    SolidButton(text, modifier, Navy, Color.White, true, false, onClick)
}

@Composable
fun GreenButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    SolidButton(text, modifier, Green, Color.White, true, false, onClick)
}

@Composable
fun StopButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    SolidButton(text, modifier, StopRed, Color.White, true, false, onClick)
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
            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
        } else {
            Text(text, color = if (enabled) content else TextMuted, fontWeight = FontWeight.Bold, fontSize = 16.sp)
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
    Column(
        Modifier
            .fillMaxWidth()
            .background(NavyDeep)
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
                Text("biobeat  ·  RUN", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 22.sp)
            }
            if (profile != null && onProfile != null) {
                ProfileChip(profile, onProfile)
            }
        }
        if (subtitle != null) {
            Spacer(Modifier.height(6.dp))
            Text(subtitle, color = Color.White, fontSize = 14.sp)
        }
    }
}

@Composable
fun ProfileChip(profile: UserProfile, onClick: () -> Unit) {
    Row(
        Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White.copy(alpha = 0.12f))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AvatarBubble(profile.avatarEmoji, profile.avatarColor, size = 32.dp)
        Spacer(Modifier.width(8.dp))
        Text("פרופיל", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}

@Composable
fun BackBarButton(onBack: () -> Unit) {
    Row(
        Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.12f))
            .clickable(onClick = onBack)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("‹", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 22.sp)
        Spacer(Modifier.width(8.dp))
        Text("חזור", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
}

@Composable
fun MarathonHeroCard(days: Int, slogan: String) {
    IceCard {
        Text("מרתון תל אביב 2027", color = NavyDeep, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Spacer(Modifier.height(4.dp))
        Text("5 ק\"מ · Walk the Talk", color = TextMuted, fontSize = 14.sp)
        Spacer(Modifier.height(10.dp))
        Text("$days ימים לקו הסיום", color = Cyan, fontWeight = FontWeight.Bold, fontSize = 26.sp)
        Spacer(Modifier.height(4.dp))
        Text(slogan, color = NavyDeep, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun LiveTimer(remainingLabel: String, phase: IntervalPhase) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(phaseColor(phase))
                .padding(horizontal = 14.dp, vertical = 6.dp),
        ) {
            Text(phaseLabel(phase), color = Color.White, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(12.dp))
        Text(
            remainingLabel,
            color = NavyDeep,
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

private fun phaseLabel(phase: IntervalPhase): String = when (phase) {
    IntervalPhase.WARMUP -> "חימום"
    IntervalPhase.RUN -> "ריצה קלה"
    IntervalPhase.WALK -> "הליכה"
    IntervalPhase.COOLDOWN -> "שחרור"
    IntervalPhase.FREE_RUN -> "ריצה חופשית"
}

fun phaseColor(phase: IntervalPhase): Color = when (phase) {
    IntervalPhase.WARMUP -> Color(0xFF0284C7)
    IntervalPhase.RUN, IntervalPhase.FREE_RUN -> Cyan
    IntervalPhase.WALK -> Green
    IntervalPhase.COOLDOWN -> IndigoCalm
}

@Composable
fun IntervalTimeline(intervals: List<IntervalSpec>, current: Int, progress: Float) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().height(10.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            intervals.forEachIndexed { index, spec ->
                Box(
                    Modifier.weight(spec.durationSec.coerceAtMost(600).toFloat().coerceAtLeast(1f))
                        .height(10.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (index <= current) Cyan else BorderSubtle),
                )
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
                    .fillMaxWidth(progress.coerceIn(0.04f, 1f))
                    .height(8.dp)
                    .background(Cyan),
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
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricCard("מרחק (ק\"מ)", distance, Modifier.weight(1f))
            MetricCard("מהירות נוכחית (קמ\"ש)", currentSpeed, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (freeRun) {
                MetricCard("מהירות ממוצעת (קמ\"ש)", avgSpeed, Modifier.weight(1f))
                MetricCard("קצב ממוצע (דק'/ק\"מ)", avgPace, Modifier.weight(1f))
            } else {
                MetricCard("ממוצע ריצה (קמ\"ש)", avgRun, Modifier.weight(1f))
                MetricCard("ממוצע הליכה (קמ\"ש)", avgWalk, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun MetricCard(label: String, value: String, modifier: Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(CardIce)
            .border(1.dp, BorderSubtle, RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, color = NavyDeep, fontWeight = FontWeight.Bold, fontSize = 22.sp)
        Spacer(Modifier.height(4.dp))
        Text(label, color = TextMuted, fontSize = 12.sp)
    }
}

@Composable
fun RouteMap(
    route: List<RoutePoint>,
    modifier: Modifier = Modifier,
    tiles: List<OsmTile> = emptyList(),
) {
    Canvas(modifier.background(Color(0xFFE2E8F0), RoundedCornerShape(16.dp))) {
        if (route.isEmpty()) {
            drawCircle(Cyan.copy(alpha = 0.3f), radius = size.minDimension / 6f, center = center)
            return@Canvas
        }
        val lats = route.map { it.lat } + tiles.flatMap { listOf(it.north, it.south) }
        val lons = route.map { it.lon } + tiles.flatMap { listOf(it.west, it.east) }
        val minLat = lats.min()
        val maxLat = lats.max()
        val minLon = lons.min()
        val maxLon = lons.max()
        val pad = 28f
        val latSpan = max(0.0003, maxLat - minLat)
        val lonSpan = max(0.0003, maxLon - minLon)
        fun project(lat: Double, lon: Double): Offset {
            val x = pad + ((lon - minLon) / lonSpan).toFloat() * (size.width - pad * 2)
            val y = pad + (1f - ((lat - minLat) / latSpan).toFloat()) * (size.height - pad * 2)
            return Offset(x, y)
        }
        tiles.forEach { tile ->
            val topLeft = project(tile.north, tile.west)
            val bottomRight = project(tile.south, tile.east)
            drawImage(
                image = tile.bitmap,
                dstOffset = IntOffset(topLeft.x.toInt(), topLeft.y.toInt()),
                dstSize = IntSize(
                    (bottomRight.x - topLeft.x).toInt().coerceAtLeast(1),
                    (bottomRight.y - topLeft.y).toInt().coerceAtLeast(1),
                ),
            )
        }
        for (i in 1 until route.size) {
            val a = project(route[i - 1].lat, route[i - 1].lon)
            val b = project(route[i].lat, route[i].lon)
            val color = when (route[i].phase) {
                IntervalPhase.RUN, IntervalPhase.FREE_RUN -> Amber
                else -> Green
            }
            drawLine(color, a, b, strokeWidth = 8f, cap = StrokeCap.Round)
        }
        val start = project(route.first().lat, route.first().lon)
        val end = project(route.last().lat, route.last().lon)
        drawCircle(Green, radius = 12f, center = start)
        drawCircle(NavyDeep, radius = 12f, center = end)
        drawCircle(Color.White, radius = 5f, center = start)
        drawCircle(Amber, radius = 5f, center = end)
    }
}

@Composable
fun StatChip(label: String, value: String) {
    Column(
        Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(CardIce)
            .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, color = NavyDeep, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text(label, color = TextMuted, fontSize = 12.sp)
    }
}

@Composable
fun AvatarBubble(emoji: String, colorHex: String, size: Dp = 42.dp) {
    val color = runCatching { Color(parseHex(colorHex)) }.getOrDefault(Cyan)
    Box(
        Modifier
            .size(size)
            .background(color, CircleShape)
            .border(2.dp, Color.White, CircleShape),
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
    Text(text, color = NavyDeep, fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.padding(vertical = 4.dp))
}

@Composable
fun KeyValueRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = TextMuted)
        Text(value, color = NavyDeep, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun WeeklyKmMeter(km: Double, goal: Double, workouts: Int) {
    val progress = if (goal <= 0.0) 0f else (km / goal).toFloat().coerceIn(0f, 1f)
    IceCard {
        Text("אתגר שבועי של צוות ביוביט", fontWeight = FontWeight.Bold, color = NavyDeep)
        Spacer(Modifier.height(6.dp))
        Text("${formatMeter(km)} / ${formatMeter(goal)} ק\"מ · $workouts אימונים השבוע", color = TextMuted)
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
                        Text(member.name, fontWeight = FontWeight.Bold, color = NavyDeep)
                        Text(member.detail, color = TextMuted, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun AthleticBottomBar(selected: Int, onSelect: (Int) -> Unit) {
    val items = listOf("בית", "תוכנית", "היסטוריה", "צוות")
    Row(
        Modifier
            .fillMaxWidth()
            .background(CardIce)
            .border(1.dp, BorderSubtle)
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
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(NavyDeep)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text("BIOBEAT RUN  ·  WALK THE TALK", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 22.sp)
        Text("מרחק $distance  ·  זמן $duration", color = Color.White, fontWeight = FontWeight.Bold)
        Text(runLine, color = Color.White)
        if (!walkLine.isNullOrBlank()) {
            Text(walkLine, color = Color.White)
        }
        Spacer(Modifier.height(6.dp))
        Text("הצטרפו ללוח המובילים ולהורדת האפליקציה:", color = Color.White, fontSize = 13.sp)
        Text(LEADERBOARD_URL, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}
