package com.biobeat.run.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.biobeat.run.domain.IntervalPhase
import com.biobeat.run.domain.IntervalSpec
import com.biobeat.run.domain.RoutePoint
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

const val LEADERBOARD_URL = "https://biobeat-run.vercel.app/#leaderboard"

@Composable
fun AthleticBackdrop(modifier: Modifier = Modifier, dark: Boolean = false) {
    val infinite = rememberInfiniteTransition()
    val pulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
    )
    Canvas(modifier.fillMaxSize()) {
        val brush = if (dark) {
            Brush.verticalGradient(listOf(NavyDeep, Navy, Color(0xFF0B1B3A)))
        } else {
            Brush.verticalGradient(listOf(NavyDeep, Navy, Ice, Color(0xFFE7F7FB)))
        }
        drawRect(brush)
        val laneColor = if (dark) Cyan.copy(alpha = 0.16f) else Cyan.copy(alpha = 0.18f)
        for (i in 0..4) {
            val inset = size.minDimension * (0.08f + i * 0.07f)
            drawArc(
                color = laneColor,
                startAngle = 200f,
                sweepAngle = 140f,
                useCenter = false,
                topLeft = Offset(size.width * 0.08f - inset / 4f, size.height * 0.02f + i * 10f),
                size = Size(size.width * 0.92f + inset / 3f, size.height * 0.42f + inset / 4f),
                style = Stroke(width = 3.2f),
            )
        }
        rotate(-18f, pivot = Offset(size.width * 0.7f, size.height * 0.25f)) {
            for (i in 0..10) {
                val x = size.width * 0.15f + i * 28f
                drawLine(
                    color = Color.White.copy(alpha = if (dark) 0.08f else 0.10f),
                    start = Offset(x, -40f),
                    end = Offset(x + 80f, size.height * 0.55f),
                    strokeWidth = 2.2f,
                )
            }
        }
        val path = Path()
        val midY = size.height * 0.18f
        val amp = 16f
        path.moveTo(0f, midY)
        var x = 0f
        while (x <= size.width) {
            val t = (x / size.width + pulse) * 6f * PI.toFloat()
            val y = midY + sin(t) * amp * if ((x / size.width * 12).toInt() % 5 == 2) 2.4f else 0.45f
            path.lineTo(x, y)
            x += 8f
        }
        drawPath(path, Cyan.copy(alpha = 0.55f), style = Stroke(width = 3.4f, cap = StrokeCap.Round))
    }
}

@Composable
fun AthleticScreen(dark: Boolean = false, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        AthleticBackdrop(dark = dark)
        content()
    }
}

@Composable
fun BiobeatLogo(modifier: Modifier = Modifier, size: Dp = 56.dp, pulse: Boolean = false) {
    val infinite = rememberInfiniteTransition()
    val beat by infinite.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(700, easing = LinearEasing), RepeatMode.Reverse),
    )
    val scale = if (pulse) beat else 1f
    Canvas(modifier.size(size * scale)) {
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
    accent: Color = Cyan,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, accent.copy(alpha = 0.18f), RoundedCornerShape(22.dp)),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = CardIce.copy(alpha = 0.96f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
    ) {
        Column {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .background(Brush.horizontalGradient(listOf(accent, Amber.copy(alpha = 0.85f), accent))),
            )
            Column(Modifier.padding(16.dp)) { content() }
        }
    }
}

@Composable
fun WorkoutCard(
    icon: String,
    title: String,
    subtitle: String,
    accent: Color = Cyan,
    done: Boolean = false,
    onClick: (() -> Unit)? = null,
    action: (@Composable () -> Unit)? = null,
) {
    IceCard(accent = if (done) Green else accent, modifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(46.dp)
                    .background(accent.copy(alpha = 0.16f), CircleShape)
                    .border(1.dp, accent.copy(alpha = 0.35f), CircleShape),
                contentAlignment = Alignment.Center,
            ) { Text(icon, fontSize = 22.sp) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text((if (done) "✅ " else "") + title, fontWeight = FontWeight.Bold, color = Navy)
                Text(subtitle, color = TextMuted, fontSize = 13.sp)
            }
        }
        if (action != null) {
            Spacer(Modifier.height(10.dp))
            action()
        }
    }
}

@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    AthleticButton(text, modifier, Brush.horizontalGradient(listOf(Color(0xFF00C2E8), Cyan, Color(0xFF0891B2))), onClick)
}

@Composable
fun AmberButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    AthleticButton(text, modifier, Brush.horizontalGradient(listOf(Color(0xFFFFC14D), Amber, Color(0xFFD97706))), onClick)
}

@Composable
fun PhaseButton(text: String, phase: IntervalPhase, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val color = phaseColor(phase)
    AthleticButton(text, modifier, Brush.horizontalGradient(listOf(color, color.copy(alpha = 0.78f), Navy)), onClick)
}

@Composable
private fun AthleticButton(text: String, modifier: Modifier, brush: Brush, onClick: () -> Unit) {
    Box(
        modifier
            .fillMaxWidth()
            .height(54.dp)
            .shadow(10.dp, RoundedCornerShape(28.dp), ambientColor = Cyan.copy(alpha = 0.35f), spotColor = Cyan)
            .clip(RoundedCornerShape(28.dp))
            .background(brush)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
}

@Composable
fun NavyHeader(title: String, subtitle: String? = null) {
    Box(
        Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(NavyDeep, Navy, Color(0xFF22145A))))
            .padding(horizontal = 20.dp, vertical = 18.dp),
    ) {
        Canvas(Modifier.matchParentSize()) {
            drawArc(
                color = Cyan.copy(alpha = 0.22f),
                startAngle = 200f,
                sweepAngle = 150f,
                useCenter = false,
                topLeft = Offset(size.width * 0.35f, -size.height * 0.4f),
                size = Size(size.width * 0.8f, size.height * 1.8f),
                style = Stroke(width = 8f),
            )
            val path = Path().apply {
                moveTo(0f, size.height * 0.72f)
                lineTo(size.width * 0.18f, size.height * 0.72f)
                lineTo(size.width * 0.24f, size.height * 0.42f)
                lineTo(size.width * 0.32f, size.height * 0.88f)
                lineTo(size.width * 0.40f, size.height * 0.58f)
                lineTo(size.width * 0.48f, size.height * 0.72f)
                lineTo(size.width, size.height * 0.72f)
            }
            drawPath(path, Cyan.copy(alpha = 0.45f), style = Stroke(width = 3f, cap = StrokeCap.Round))
        }
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BiobeatLogo(size = 42.dp, pulse = true)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("biobeat  ·  RUN", color = Cyan, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 22.sp)
                }
            }
            if (subtitle != null) {
                Spacer(Modifier.height(6.dp))
                Text(subtitle, color = Amber, fontSize = 14.sp)
            }
        }
    }
}

@Composable
fun MarathonHeroCard(days: Int, slogan: String) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(196.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(Brush.linearGradient(listOf(NavyDeep, Navy, Color(0xFF123056)))),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            for (i in 0..5) {
                drawArc(
                    color = Cyan.copy(alpha = 0.18f + i * 0.04f),
                    startAngle = 205f,
                    sweepAngle = 130f,
                    useCenter = false,
                    topLeft = Offset(size.width * 0.18f, size.height * 0.18f + i * 8f),
                    size = Size(size.width * 0.95f, size.height * 1.15f),
                    style = Stroke(width = 5f),
                )
            }
            val runner = Path().apply {
                moveTo(size.width * 0.72f, size.height * 0.38f)
                lineTo(size.width * 0.78f, size.height * 0.52f)
                lineTo(size.width * 0.70f, size.height * 0.70f)
                moveTo(size.width * 0.78f, size.height * 0.52f)
                lineTo(size.width * 0.86f, size.height * 0.66f)
                moveTo(size.width * 0.74f, size.height * 0.46f)
                lineTo(size.width * 0.66f, size.height * 0.58f)
            }
            drawCircle(Amber, radius = 10f, center = Offset(size.width * 0.73f, size.height * 0.32f))
            drawPath(runner, Color.White, style = Stroke(width = 5f, cap = StrokeCap.Round))
        }
        Column(Modifier.padding(18.dp)) {
            Text("🏁  מרתון תל אביב 2027", color = Amber, fontWeight = FontWeight.Bold)
            Text("5 ק\"מ · Walk the Talk", color = Color.White.copy(alpha = 0.86f), fontSize = 13.sp)
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(Brush.horizontalGradient(listOf(Cyan, Amber)))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Text("$days ימים לקו הסיום", color = Navy, fontWeight = FontWeight.Bold, fontSize = 22.sp)
            }
            Spacer(Modifier.height(8.dp))
            Text(slogan, color = Cyan, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun PulseTimer(remainingLabel: String, running: Boolean, phase: IntervalPhase) {
    val infinite = rememberInfiniteTransition()
    val ring by infinite.animateFloat(
        initialValue = 0.86f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse),
    )
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(220.dp)) {
        Canvas(Modifier.fillMaxSize()) {
            val color = phaseColor(phase)
            if (running) {
                drawCircle(color.copy(alpha = 0.18f), radius = size.minDimension / 2f * ring)
                drawCircle(color.copy(alpha = 0.32f), radius = size.minDimension / 2.4f * (2f - ring), style = Stroke(width = 8f))
            }
            drawCircle(Color.White.copy(alpha = 0.10f), radius = size.minDimension / 2.7f)
            drawCircle(color, radius = size.minDimension / 2.7f, style = Stroke(width = 10f))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (running) BiobeatLogo(size = 36.dp, pulse = true)
            Text(remainingLabel, color = Color.White, fontSize = 48.sp, fontWeight = FontWeight.Bold)
        }
    }
}

fun phaseColor(phase: IntervalPhase): Color = when (phase) {
    IntervalPhase.WARMUP -> SoftBlue
    IntervalPhase.RUN, IntervalPhase.FREE_RUN -> Cyan
    IntervalPhase.WALK -> Green
    IntervalPhase.COOLDOWN -> IndigoCalm
}

@Composable
fun IntervalTimeline(intervals: List<IntervalSpec>, current: Int, progress: Float) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().height(14.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            intervals.forEachIndexed { index, spec ->
                Box(
                    Modifier.weight(spec.durationSec.coerceAtMost(600).toFloat().coerceAtLeast(1f))
                        .height(14.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (index <= current) Color.White else Color.White.copy(alpha = 0.28f)),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color.White.copy(alpha = 0.22f)),
        ) {
            Box(
                Modifier
                    .fillMaxWidth(progress.coerceIn(0.04f, 1f))
                    .height(8.dp)
                    .background(Brush.horizontalGradient(listOf(Amber, Color.White, Cyan))),
            )
        }
    }
}

@Composable
fun RouteMap(
    route: List<RoutePoint>,
    modifier: Modifier = Modifier,
    tiles: List<OsmTile> = emptyList(),
) {
    Canvas(modifier.background(Color(0xFFDCEFF5), RoundedCornerShape(18.dp))) {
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
        drawCircle(Navy, radius = 12f, center = end)
        drawCircle(Color.White, radius = 5f, center = start)
        drawCircle(Amber, radius = 5f, center = end)
    }
}

@Composable
fun StatChip(label: String, value: String, color: Color = Cyan, icon: String = "") {
    Column(
        Modifier
            .background(color.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
            .border(1.dp, color.copy(alpha = 0.28f), RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (icon.isNotBlank()) Text(icon, fontSize = 14.sp)
        Text(value, color = Navy, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text(label, color = TextMuted, fontSize = 12.sp)
    }
}

@Composable
fun AvatarBubble(emoji: String, colorHex: String, size: Dp = 42.dp, glow: Boolean = false) {
    val color = runCatching { Color(parseHex(colorHex)) }.getOrDefault(Cyan)
    Box(
        Modifier
            .size(size)
            .then(if (glow) Modifier.shadow(12.dp, CircleShape, ambientColor = Amber, spotColor = Cyan) else Modifier)
            .background(Brush.radialGradient(listOf(color, color.copy(alpha = 0.75f))), CircleShape)
            .border(2.dp, Color.White.copy(alpha = 0.8f), CircleShape),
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
    Text(text, color = Navy, fontWeight = FontWeight.Bold, fontSize = 20.sp, modifier = Modifier.padding(vertical = 8.dp))
}

@Composable
fun KeyValueRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = TextMuted)
        Text(value, color = Navy, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun WeeklyKmMeter(km: Double, goal: Double, workouts: Int) {
    val progress = if (goal <= 0.0) 0f else (km / goal).toFloat().coerceIn(0f, 1f)
    IceCard(accent = Amber) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("🔥", fontSize = 22.sp)
            Spacer(Modifier.width(8.dp))
            Text("אתגר שבועי של צוות ביוביט", fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(6.dp))
        Text("${formatMeter(km)} / ${formatMeter(goal)} ק\"מ · $workouts אימונים השבוע", color = TextMuted)
        Spacer(Modifier.height(10.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(16.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFFE8EEF5)),
        ) {
            Box(
                Modifier
                    .fillMaxWidth(progress.coerceAtLeast(0.04f))
                    .height(16.dp)
                    .background(Brush.horizontalGradient(listOf(Cyan, Amber, Green))),
            )
        }
        Spacer(Modifier.height(6.dp))
        Text("${(progress * 100).toInt()}% מיעד הקילומטרים השבועי", color = Cyan, fontWeight = FontWeight.Bold, fontSize = 13.sp)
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
    val first = top.getOrNull(0)
    val second = top.getOrNull(1)
    val third = top.getOrNull(2)
    Row(
        Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        PodiumStep(second, "🥈", 92.dp, Color(0xFFC0C7D1), Modifier.weight(1f))
        PodiumStep(first, "🥇", 124.dp, Amber, Modifier.weight(1.1f))
        PodiumStep(third, "🥉", 78.dp, Color(0xFFCD7F32), Modifier.weight(1f))
    }
}

@Composable
private fun PodiumStep(member: PodiumMember?, medal: String, height: Dp, accent: Color, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        if (member != null) {
            Text(medal, fontSize = 26.sp)
            AvatarBubble(member.emoji, member.color, size = 52.dp, glow = true)
            Text(member.name, fontWeight = FontWeight.Bold, color = Navy, fontSize = 13.sp)
            Text(member.detail, color = TextMuted, fontSize = 11.sp)
        } else {
            Spacer(Modifier.height(48.dp))
        }
        Spacer(Modifier.height(8.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(height)
                .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                .background(Brush.verticalGradient(listOf(accent, accent.copy(alpha = 0.65f), Navy))),
            contentAlignment = Alignment.TopCenter,
        ) {
            Text(medal, modifier = Modifier.padding(top = 10.dp), fontSize = 20.sp)
        }
    }
}

@Composable
fun AthleticBottomBar(selected: Int, onSelect: (Int) -> Unit) {
    val items = listOf("🏠" to "בית", "📋" to "תוכנית", "🗺️" to "היסטוריה", "👥" to "צוות")
    Row(
        Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.White, Color(0xFFEAF8FC))))
            .padding(horizontal = 10.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        items.forEachIndexed { index, item ->
            val active = selected == index
            Column(
                Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (active) Cyan.copy(alpha = 0.18f) else Color.Transparent)
                    .border(if (active) 1.dp else 0.dp, if (active) Cyan else Color.Transparent, RoundedCornerShape(18.dp))
                    .clickable { onSelect(index) }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(item.first, fontSize = if (active) 20.sp else 18.sp)
                Text(item.second, color = if (active) Navy else TextMuted, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal, fontSize = 12.sp)
            }
        }
    }
}

@Composable
fun ShareWorkoutCard(
    title: String,
    distance: String,
    duration: String,
    runLine: String,
    walkLine: String,
) {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(NavyDeep, Navy, Color(0xFF0E3A4D)))),
    ) {
        Canvas(Modifier.matchParentSize()) {
            drawArc(
                Cyan.copy(alpha = 0.28f),
                200f,
                140f,
                false,
                Offset(size.width * 0.2f, size.height * 0.1f),
                Size(size.width, size.height),
                style = Stroke(6f),
            )
        }
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("BIOBEAT RUN  ·  WALK THE TALK", color = Cyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 22.sp)
            Text("מרחק $distance  ·  זמן $duration", color = Amber, fontWeight = FontWeight.Bold)
            Text(runLine, color = Color.White)
            Text(walkLine, color = Color.White)
            Spacer(Modifier.height(6.dp))
            Text("הצטרפו ללוח המובילים ולהורדת האפליקציה:", color = Color.White.copy(alpha = 0.9f), fontSize = 13.sp)
            Text(LEADERBOARD_URL, color = Amber, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
    }
}
