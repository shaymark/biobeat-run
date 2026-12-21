package com.biobeat.run.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.biobeat.run.domain.IntervalPhase
import com.biobeat.run.domain.RoutePoint
import kotlin.math.max
import kotlin.math.min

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
fun IceCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = CardIce),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(Modifier.padding(16.dp)) { content() }
    }
}

@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().height(52.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Cyan, contentColor = Color.White),
    ) {
        Text(text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
}

@Composable
fun NavyHeader(title: String, subtitle: String? = null) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Navy)
            .padding(horizontal = 20.dp, vertical = 18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BiobeatLogo(size = 42.dp)
            Spacer(Modifier.width(12.dp))
            Column {
                Text("biobeat", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 22.sp)
            }
        }
        if (subtitle != null) {
            Spacer(Modifier.height(6.dp))
            Text(subtitle, color = Amber, fontSize = 14.sp)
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
fun StatChip(label: String, value: String, color: Color = Cyan) {
    Column(
        Modifier
            .background(color.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, color = Navy, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text(label, color = TextMuted, fontSize = 12.sp)
    }
}

@Composable
fun AvatarBubble(emoji: String, colorHex: String, size: Dp = 42.dp) {
    val color = runCatching { Color(parseHex(colorHex)) }.getOrDefault(Cyan)
    Box(
        Modifier.size(size).background(color, CircleShape),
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
