package com.example.ui.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AspectRatioMode
import com.example.data.FormatUtils
import com.example.data.SubtitleStyle
import com.example.data.TrackOption
import com.example.data.VideoItem
import com.example.ui.theme.GlassSurface

/**
 * Frosted glass Aspect Ratio selector popup (opened by long-pressing the Aspect Ratio icon).
 */
@Composable
fun AspectRatioPopup(
    selectedMode: AspectRatioMode,
    onSelect: (AspectRatioMode) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = MaterialTheme.colorScheme.secondary
    GlassSurface(
        forceDark = true,
        strong = true,
        shape = RoundedCornerShape(24.dp),
        modifier = modifier
            .widthIn(min = 280.dp, max = 380.dp)
            .testTag("aspect_ratio_popup")
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            PopupHeader(title = "Aspect Ratio", onDismiss = onDismiss)
            Spacer(Modifier.height(10.dp))
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.heightIn(max = 260.dp)
            ) {
                items(AspectRatioMode.entries) { mode ->
                    val isSelected = mode == selectedMode
                    Surface(
                        onClick = { onSelect(mode) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f),
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) accent else Color.White.copy(alpha = 0.16f)
                        ),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("ratio_option_${mode.name}")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        ) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) Color.White else Color.White.copy(alpha = 0.85f),
                                maxLines = 2
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Glassy Audio & Subtitle track selector, external subtitle loader, subtitle style, and ±5000ms sync sheet.
 */
@Composable
fun AudioSubtitlePopup(
    uiState: PlayerUiState,
    onSelectAudio: (TrackOption) -> Unit,
    onSelectSubtitle: (TrackOption?) -> Unit,
    onLoadExternalSubtitle: () -> Unit,
    onAudioDelayChange: (Long) -> Unit,
    onSubtitleDelayChange: (Long) -> Unit,
    onSubtitleStyleChange: (SubtitleStyle) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = MaterialTheme.colorScheme.secondary
    var tabIndex by remember { mutableIntStateOf(0) }
    val tabs = listOf(
        if (uiState.audioTracks.isNotEmpty()) "Audio (${uiState.audioTracks.size})" else "Audio",
        if (uiState.subtitleTracks.isNotEmpty()) "Sub (${uiState.subtitleTracks.size})" else "Subs",
        "Sync",
        "Style"
    )

    GlassSurface(
        forceDark = true,
        strong = true,
        shape = RoundedCornerShape(24.dp),
        modifier = modifier
            .fillMaxWidth(0.92f)
            .widthIn(max = 460.dp)
            .heightIn(max = 440.dp)
            .testTag("audio_subtitle_popup")
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            PopupHeader(title = "Audio & Subtitles", onDismiss = onDismiss)
            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                tabs.forEachIndexed { idx, title ->
                    val selected = tabIndex == idx
                    Surface(
                        onClick = { tabIndex = idx },
                        shape = RoundedCornerShape(50),
                        color = if (selected) Color.White else Color.White.copy(alpha = 0.08f),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("tracks_tab_${idx}")
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) Color.Black else Color.White.copy(alpha = 0.85f),
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
            Spacer(Modifier.height(10.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when (tabIndex) {
                    0 -> {
                        if (uiState.audioTracks.isEmpty()) {
                            Text(
                                text = "No selectable audio tracks detected yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.65f),
                                modifier = Modifier.padding(vertical = 12.dp)
                            )
                        } else {
                            uiState.audioTracks.forEach { track ->
                                TrackRowItem(
                                    badge = track.languageCode,
                                    title = track.label,
                                    subtitle = buildString {
                                        if (!track.label.contains(track.language, ignoreCase = true)) {
                                            append(track.language)
                                            append(" • ")
                                        }
                                        append(track.codecInfo)
                                        if (!track.isSupported) append(" • Fallback")
                                    },
                                    selected = track.isSelected,
                                    onClick = { onSelectAudio(track) }
                                )
                            }
                        }
                    }

                    1 -> {
                        TrackRowItem(
                            badge = "OFF",
                            title = "Subtitles Off",
                            subtitle = "Hide all captions",
                            selected = !uiState.subtitlesEnabled,
                            onClick = { onSelectSubtitle(null) }
                        )
                        uiState.subtitleTracks.forEach { track ->
                            TrackRowItem(
                                badge = track.languageCode,
                                title = track.label,
                                subtitle = buildString {
                                    if (!track.label.contains(track.language, ignoreCase = true)) {
                                        append(track.language)
                                        append(" • ")
                                    }
                                    append(track.codecInfo)
                                },
                                selected = uiState.subtitlesEnabled && track.isSelected,
                                onClick = { onSelectSubtitle(track) }
                            )
                        }
                        if (!uiState.externalSubtitleName.isNullOrBlank()) {
                            Text(
                                text = "External: ${uiState.externalSubtitleName}",
                                style = MaterialTheme.typography.labelMedium,
                                color = accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Surface(
                            onClick = onLoadExternalSubtitle,
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White.copy(alpha = 0.1f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("load_external_subtitle_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Subtitles,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Load External Subtitle (.srt / .vtt / .ass)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White
                                )
                            }
                        }
                    }

                    2 -> {
                        SyncOffsetControl(
                            title = "Audio Sync",
                            offsetMs = uiState.audioDelayMs,
                            onChange = onAudioDelayChange,
                            hint = "Shift audio forward (+) or earlier (−) to match lips."
                        )
                        Spacer(Modifier.height(6.dp))
                        HorizontalDivider(color = Color.White.copy(alpha = 0.1f))
                        Spacer(Modifier.height(6.dp))
                        SyncOffsetControl(
                            title = "Subtitle Sync",
                            offsetMs = uiState.subtitleDelayMs,
                            onChange = onSubtitleDelayChange,
                            hint = "Delay (+) or advance (−) subtitles. Full bidirectional accuracy on .srt/.vtt files."
                        )
                    }

                    3 -> {
                        val style = uiState.subtitleStyle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Font Size", style = MaterialTheme.typography.labelLarge, color = Color.White)
                            Text("${style.fontSizeSp.toInt()} sp", style = MaterialTheme.typography.labelMedium, color = accent)
                        }
                        Slider(
                            value = style.fontSizeSp,
                            onValueChange = { onSubtitleStyleChange(style.copy(fontSizeSp = it)) },
                            valueRange = 13f..30f,
                            colors = SliderDefaults.colors(
                                thumbColor = accent,
                                activeTrackColor = accent,
                                inactiveTrackColor = Color.White.copy(alpha = 0.22f)
                            )
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Background Opacity", style = MaterialTheme.typography.labelLarge, color = Color.White)
                            Text("${(style.backgroundAlpha * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = accent)
                        }
                        Slider(
                            value = style.backgroundAlpha,
                            onValueChange = { onSubtitleStyleChange(style.copy(backgroundAlpha = it)) },
                            valueRange = 0f..0.9f,
                            colors = SliderDefaults.colors(
                                thumbColor = accent,
                                activeTrackColor = accent,
                                inactiveTrackColor = Color.White.copy(alpha = 0.22f)
                            )
                        )
                        Text("Text Color", style = MaterialTheme.typography.labelLarge, color = Color.White)
                        Spacer(Modifier.height(4.dp))
                        val colors = listOf(
                            Color.White to "White",
                            Color(0xFFFFD54F) to "Amber",
                            Color(0xFF80DEEA) to "Cyan",
                            Color(0xFFD0D0D0) to "Silver"
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            colors.forEachIndexed { idx, (swatch, name) ->
                                val selected = style.colorIndex == idx
                                Surface(
                                    onClick = { onSubtitleStyleChange(style.copy(colorIndex = idx)) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f),
                                    border = BorderStroke(1.dp, if (selected) accent else Color.White.copy(alpha = 0.16f)),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(12.dp)
                                                .clip(CircleShape)
                                                .background(swatch)
                                        )
                                        Text(name, style = MaterialTheme.typography.labelSmall, color = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun QueuePopup(
    queue: List<VideoItem>,
    currentIndex: Int,
    onSelectIndex: (Int) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = MaterialTheme.colorScheme.secondary
    GlassSurface(
        forceDark = true,
        strong = true,
        shape = RoundedCornerShape(24.dp),
        modifier = modifier
            .fillMaxWidth(0.9f)
            .widthIn(max = 420.dp)
            .heightIn(max = 380.dp)
            .testTag("queue_popup")
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            PopupHeader(title = "Playlist Queue (${queue.size})", onDismiss = onDismiss)
            Spacer(Modifier.height(8.dp))
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                itemsIndexed(queue) { index, item ->
                    val active = index == currentIndex
                    Surface(
                        onClick = { onSelectIndex(index) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (active) accent.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.06f),
                        border = BorderStroke(1.dp, if (active) accent else Color.Transparent),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (active) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Now playing",
                                    tint = accent,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Text(
                                    text = "${index + 1}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White.copy(alpha = 0.55f),
                                    modifier = Modifier.width(18.dp)
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = item.folderName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.6f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (item.durationMs > 0L) {
                                Text(
                                    text = FormatUtils.formatDuration(item.durationMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.65f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun PopupHeader(
    title: String,
    onDismiss: () -> Unit,
    trailing: (@Composable () -> Unit)? = null
) {
    val accent = MaterialTheme.colorScheme.secondary
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(16.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(accent)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = Color.White,
            modifier = Modifier.weight(1f)
        )
        if (trailing != null) {
            trailing()
            Spacer(Modifier.width(4.dp))
        }
        IconButton(
            onClick = onDismiss,
            modifier = Modifier.testTag("popup_close_button")
        ) {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = "Close",
                tint = Color.White.copy(alpha = 0.8f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun TrackRowItem(
    badge: String,
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.secondary
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) accent.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.06f),
        border = BorderStroke(1.dp, if (selected) accent else Color.White.copy(alpha = 0.12f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .widthIn(min = 38.dp)
                    .height(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (selected) accent else Color.White.copy(alpha = 0.12f))
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.68f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Selected",
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun SyncOffsetControl(
    title: String,
    offsetMs: Long,
    onChange: (Long) -> Unit,
    hint: String
) {
    val accent = MaterialTheme.colorScheme.secondary
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = Color.White, modifier = Modifier.weight(1f))
            Text(
                text = FormatUtils.formatSyncOffset(offsetMs),
                style = MaterialTheme.typography.labelLarge,
                color = if (offsetMs != 0L) accent else Color.White.copy(alpha = 0.75f)
            )
            if (offsetMs != 0L) {
                TextButton(onClick = { onChange(0L) }) {
                    Text("Reset", style = MaterialTheme.typography.labelMedium, color = Color.White)
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { onChange(offsetMs - 50L) },
                modifier = Modifier.testTag("${title.lowercase().replace(" ", "_")}_minus")
            ) {
                Icon(Icons.Outlined.Remove, contentDescription = "Decrease 50ms", tint = Color.White)
            }
            Slider(
                value = offsetMs.toFloat(),
                onValueChange = { onChange((Math.round(it / 50f) * 50L)) },
                valueRange = -5000f..5000f,
                colors = SliderDefaults.colors(
                    thumbColor = accent,
                    activeTrackColor = accent,
                    inactiveTrackColor = Color.White.copy(alpha = 0.22f)
                ),
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = { onChange(offsetMs + 50L) },
                modifier = Modifier.testTag("${title.lowercase().replace(" ", "_")}_plus")
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "Increase 50ms", tint = Color.White)
            }
        }
        Text(
            text = hint,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.55f)
        )
    }
}
