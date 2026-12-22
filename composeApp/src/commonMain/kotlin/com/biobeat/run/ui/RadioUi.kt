package com.biobeat.run.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.biobeat.run.radio.RadioCategory
import com.biobeat.run.radio.RadioController
import com.biobeat.run.radio.RadioStation
import com.biobeat.run.radio.RadioStations

/**
 * Compact, thumb-friendly radio & music control bar used on the live workout screen
 * (and optionally on the home/start screen) so the runner can toggle or switch stations
 * without interrupting the workout.
 */
@Composable
fun RadioMiniBar(
    radio: RadioController,
    onOpenPicker: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by radio.state.collectAsState()
    val colors = biobeatColors()
    val displayStation = state.currentStation ?: RadioStations.byId(state.lastStationId)
    val titleText = displayStation?.nameHe ?: "מוזיקה ורדיו ברקע"
    val subtitleText = when {
        state.errorMessage != null -> state.errorMessage!!
        state.isBuffering -> "מתחבר לתחנה..."
        state.isPlaying && state.isDucked -> "מנגן · מוחלש בזמן הכרזה"
        state.isPlaying -> "מנגן בשידור חי"
        displayStation != null -> "לחץ להפעלה או החלפת תחנה"
        else -> "רדיו ישראלי ומוזיקת ריצה"
    }
    val subtitleColor = when {
        state.errorMessage != null -> colors.danger
        state.isPlaying -> colors.primary
        else -> colors.muted
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (state.isPlaying) colors.primary.copy(alpha = 0.55f) else colors.border,
        ),
        shadowElevation = 2.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenPicker)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(if (state.isPlaying) colors.softPrimary else colors.elevated),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (state.isPlaying) "🎵" else "📻",
                    fontSize = 18.sp,
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = titleText,
                    color = colors.onBackground,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitleText,
                    color = subtitleColor,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Quick Play / Pause button
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (state.isPlaying || state.isBuffering) colors.primary else colors.elevated)
                    .clickable { radio.togglePlayPause() },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (state.isPlaying || state.isBuffering) "⏸" else "▶",
                    color = if (state.isPlaying || state.isBuffering) colors.onPrimary else colors.onBackground,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                )
            }

            // Station picker pill
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.softPrimary)
                    .clickable(onClick = onOpenPicker)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "תחנות",
                    color = colors.primary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                )
            }
        }
    }
}

/**
 * Modal bottom sheet for selecting Israeli radio or running/workout music stations
 * without pausing or leaving the active workout.
 */
@Composable
fun RadioPickerSheet(
    radio: RadioController,
    onDismiss: () -> Unit,
) {
    val state by radio.state.collectAsState()
    val colors = biobeatColors()
    val initialCategory = state.currentStation?.category
        ?: RadioStations.byId(state.lastStationId)?.category
        ?: RadioCategory.ISRAELI
    var selectedCategory by remember(initialCategory) { mutableStateOf(initialCategory) }
    val stations = remember(selectedCategory) { RadioStations.byCategory(selectedCategory) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onDismiss,
            ),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = {},
                ),
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            color = colors.surface,
            shadowElevation = 12.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                // Drag handle
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(40.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(colors.border),
                )
                Spacer(Modifier.height(12.dp))

                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "מוזיקה ורדיו לריצה",
                            color = colors.onBackground,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                        )
                        Text(
                            text = "המוזיקה מוחלשת אוטומטית בזמן הכרזות קוליות",
                            color = colors.muted,
                            fontSize = 12.sp,
                        )
                    }
                    TextButton(onClick = onDismiss) {
                        Text("סגור", color = colors.primary, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Category Tabs
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CategoryTabButton(
                        label = "🇮🇱 רדיו ישראלי",
                        selected = selectedCategory == RadioCategory.ISRAELI,
                        onClick = { selectedCategory = RadioCategory.ISRAELI },
                        modifier = Modifier.weight(1f),
                    )
                    CategoryTabButton(
                        label = "🏃 מוזיקת ריצה",
                        selected = selectedCategory == RadioCategory.RUNNING,
                        onClick = { selectedCategory = RadioCategory.RUNNING },
                        modifier = Modifier.weight(1f),
                    )
                }

                if (state.errorMessage != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = state.errorMessage!!,
                        color = colors.danger,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }

                Spacer(Modifier.height(10.dp))

                // Stations List
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    stations.forEach { station ->
                        val isSelected = state.currentStation?.id == station.id
                        val isActive = isSelected && (state.isPlaying || state.isBuffering)
                        StationRow(
                            station = station,
                            selected = isSelected,
                            isPlaying = isSelected && state.isPlaying,
                            isBuffering = isSelected && state.isBuffering,
                            onClick = {
                                if (isActive) {
                                    radio.stop()
                                } else {
                                    radio.play(station)
                                }
                            },
                        )
                    }
                }

                if (state.isPlaying || state.isBuffering || state.currentStation != null) {
                    Spacer(Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.danger.copy(alpha = 0.12f))
                            .border(1.dp, colors.danger.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                            .clickable {
                                radio.turnOff()
                                onDismiss()
                            }
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "כבה מוזיקה",
                            color = colors.danger,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryTabButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = biobeatColors()
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) colors.primary else colors.elevated)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (selected) colors.onPrimary else colors.onBackground,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun StationRow(
    station: RadioStation,
    selected: Boolean,
    isPlaying: Boolean,
    isBuffering: Boolean,
    onClick: () -> Unit,
) {
    val colors = biobeatColors()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) colors.softPrimary else colors.elevated)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) colors.primary else colors.border,
                shape = RoundedCornerShape(14.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = station.nameHe,
                color = colors.onBackground,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = station.subtitleHe,
                color = colors.muted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        val badgeText = when {
            isBuffering -> "טוען..."
            isPlaying -> "מנגן ⏸"
            else -> "נגן ▶"
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(if (isPlaying || isBuffering) colors.primary else colors.surface)
                .padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            Text(
                text = badgeText,
                color = if (isPlaying || isBuffering) colors.onPrimary else colors.primary,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
            )
        }
    }
}
