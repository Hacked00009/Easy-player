package com.example.ui.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.ScreenLockRotation
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.outlined.StayCurrentPortrait
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AspectRatioMode
import com.example.data.EnhancerPreset
import com.example.data.EnhancerSettings
import com.example.data.EqualizerPreset
import com.example.data.EqualizerState
import com.example.data.FormatUtils
import com.example.data.PlayerControlAction
import com.example.data.SleepTimerOption
import com.example.ui.components.VlcRotateLockIcon
import com.example.ui.components.iconForControlAction
import com.example.ui.theme.GlassSurface

/**
 * Glassy 5-band Audio Equalizer + Bass Boost + Virtualizer popup accessible directly from the player.
 */
@Composable
fun EqualizerPopup(
    state: EqualizerState,
    onToggleEnabled: (Boolean) -> Unit,
    onPresetSelected: (EqualizerPreset) -> Unit,
    onBandChanged: (Int, Int) -> Unit,
    onBassChanged: (Int) -> Unit,
    onVirtualizerChanged: (Int) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = MaterialTheme.colorScheme.secondary
    GlassSurface(
        forceDark = true,
        strong = true,
        shape = RoundedCornerShape(24.dp),
        modifier = modifier
            .fillMaxWidth(0.92f)
            .widthIn(max = 460.dp)
            .heightIn(max = 440.dp)
            .testTag("equalizer_popup")
    ) {
        Column(
            modifier = Modifier
                .padding(18.dp)
                .verticalScroll(rememberScrollState())
        ) {
            PopupHeader(
                title = "Equalizer",
                onDismiss = onDismiss,
                trailing = {
                    Switch(
                        checked = state.isEnabled,
                        onCheckedChange = onToggleEnabled,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = accent,
                            uncheckedThumbColor = Color.White.copy(alpha = 0.7f),
                            uncheckedTrackColor = Color.White.copy(alpha = 0.2f)
                        ),
                        modifier = Modifier.testTag("eq_enable_switch")
                    )
                }
            )

            if (!state.statusNote.isNullOrBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = state.statusNote,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.65f)
                )
            }

            Spacer(Modifier.height(10.dp))

            // Presets row
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(EqualizerPreset.entries) { preset ->
                    val selected = state.presetName == preset.label
                    Surface(
                        onClick = { onPresetSelected(preset) },
                        shape = RoundedCornerShape(50),
                        color = if (selected) accent.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, if (selected) accent else Color.White.copy(alpha = 0.16f)),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // 5-band sliders (horizontal compact rows for crisp precision & touch target safety)
            state.bands.forEach { band ->
                val dbValue = band.levelMb / 100f
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = band.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.width(50.dp)
                    )
                    Slider(
                        value = band.levelMb.toFloat(),
                        onValueChange = { onBandChanged(band.index, it.toInt()) },
                        valueRange = state.minLevelMb.toFloat()..state.maxLevelMb.toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = if (state.isEnabled) accent else Color.White,
                            activeTrackColor = if (state.isEnabled) accent else Color.White.copy(alpha = 0.5f),
                            inactiveTrackColor = Color.White.copy(alpha = 0.18f)
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = String.format(java.util.Locale.US, "%+.0fdB", dbValue),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (band.levelMb != 0 && state.isEnabled) accent else Color.White.copy(alpha = 0.6f),
                        modifier = Modifier.width(42.dp)
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
            Spacer(Modifier.height(8.dp))

            EffectSliderRow(
                label = "Bass Boost",
                valueText = "${state.bassBoostStrength / 10}%",
                value = state.bassBoostStrength.toFloat(),
                range = 0f..1000f,
                onChange = { onBassChanged(it.toInt()) }
            )
            EffectSliderRow(
                label = "Virtualizer",
                valueText = "${state.virtualizerStrength / 10}%",
                value = state.virtualizerStrength.toFloat(),
                range = 0f..1000f,
                onChange = { onVirtualizerChanged(it.toInt()) }
            )
        }
    }
}

/**
 * Glassy Video Color Enhancer popup controlling real-time Brightness, Contrast, Saturation, and Clarity.
 */
@Composable
fun VideoEnhancerPopup(
    settings: EnhancerSettings,
    onToggleEnabled: (Boolean) -> Unit,
    onPresetSelected: (EnhancerPreset) -> Unit,
    onSettingsChange: (EnhancerSettings) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = MaterialTheme.colorScheme.secondary
    GlassSurface(
        forceDark = true,
        strong = true,
        shape = RoundedCornerShape(24.dp),
        modifier = modifier
            .fillMaxWidth(0.92f)
            .widthIn(max = 440.dp)
            .testTag("video_enhancer_popup")
    ) {
        Column(
            modifier = Modifier
                .padding(18.dp)
                .verticalScroll(rememberScrollState())
        ) {
            PopupHeader(
                title = "Video Enhancer",
                onDismiss = onDismiss,
                trailing = {
                    Switch(
                        checked = settings.enabled,
                        onCheckedChange = onToggleEnabled,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = accent,
                            uncheckedThumbColor = Color.White.copy(alpha = 0.7f),
                            uncheckedTrackColor = Color.White.copy(alpha = 0.2f)
                        ),
                        modifier = Modifier.testTag("enhancer_enable_switch")
                    )
                }
            )
            Spacer(Modifier.height(10.dp))

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(EnhancerPreset.entries) { preset ->
                    val selected = settings.presetName == preset.label && (preset == EnhancerPreset.STANDARD || settings.enabled)
                    Surface(
                        onClick = { onPresetSelected(preset) },
                        shape = RoundedCornerShape(50),
                        color = if (selected) accent.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, if (selected) accent else Color.White.copy(alpha = 0.16f)),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            EffectSliderRow(
                label = "Brightness",
                valueText = "${(settings.brightness * 100).toInt()}%",
                value = settings.brightness,
                range = -0.35f..0.35f,
                onChange = { onSettingsChange(settings.copy(brightness = it)) }
            )
            EffectSliderRow(
                label = "Contrast",
                valueText = "${(settings.contrast * 100).toInt()}%",
                value = settings.contrast,
                range = 0.6f..1.6f,
                onChange = { onSettingsChange(settings.copy(contrast = it)) }
            )
            EffectSliderRow(
                label = "Saturation",
                valueText = "${(settings.saturation * 100).toInt()}%",
                value = settings.saturation,
                range = 0f..2.0f,
                onChange = { onSettingsChange(settings.copy(saturation = it)) }
            )
            EffectSliderRow(
                label = "Clarity",
                valueText = "${(settings.clarity * 100).toInt()}%",
                value = settings.clarity,
                range = 0f..1.0f,
                onChange = { onSettingsChange(settings.copy(clarity = it)) }
            )
        }
    }
}

/**
 * Compact, refined floating monochrome menu anchored below the top-right 3-dot button.
 */
@Composable
fun MoreToolsPopup(
    uiState: PlayerUiState,
    isCurrentlyLandscape: Boolean,
    onSetLoopA: () -> Unit,
    onSetLoopB: () -> Unit,
    onClearLoop: () -> Unit,
    onSelectSleepTimer: (SleepTimerOption) -> Unit,
    onControlActionClick: (PlayerControlAction) -> Unit,
    onCustomizeControls: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = MaterialTheme.colorScheme.secondary
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xEC111113),
        border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.14f)),
        shadowElevation = 18.dp,
        modifier = modifier
            .width(272.dp)
            .heightIn(max = 420.dp)
            .testTag("more_tools_popup")
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Compact refined header with inline Customize pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Menu",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    letterSpacing = 0.2.sp,
                    modifier = Modifier.padding(start = 4.dp)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Surface(
                        onClick = onCustomizeControls,
                        shape = RoundedCornerShape(50),
                        color = Color.White.copy(alpha = 0.1f),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(30.dp)
                            .testTag("menu_customize_controls_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Tune,
                                contentDescription = "Customize logos",
                                tint = Color.White,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Edit",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("menu_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Close menu",
                            tint = Color.White.copy(alpha = 0.7f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Sleek borderless 3×3 grid of ALL compulsory tools
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                PlayerControlAction.entries.chunked(3).forEach { rowActions ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        rowActions.forEach { action ->
                            val tileLabel = when (action) {
                                PlayerControlAction.ROTATE_LOCK -> if (uiState.isAutoRotateLocked) "Locked" else "Rotate"
                                PlayerControlAction.MUTE -> if (uiState.isMuted) "Muted" else "Audio"
                                PlayerControlAction.DECODER -> uiState.decoderMode.badge
                                else -> action.shortLabel
                            }
                            val tileActive = when (action) {
                                PlayerControlAction.ROTATE_LOCK -> uiState.isAutoRotateLocked
                                PlayerControlAction.EQUALIZER -> uiState.equalizerState.isEnabled
                                PlayerControlAction.ENHANCER -> uiState.enhancerSettings.isActive
                                PlayerControlAction.SCREEN_LOCK -> uiState.isScreenLocked
                                PlayerControlAction.MUTE -> uiState.isMuted
                                PlayerControlAction.DECODER -> uiState.decoderMode.badge == "SW"
                                else -> false
                            }
                            val tileIcon = when (action) {
                                PlayerControlAction.MUTE -> if (uiState.isMuted) Icons.AutoMirrored.Outlined.VolumeOff else Icons.AutoMirrored.Outlined.VolumeUp
                                else -> iconForControlAction(action)
                            }
                            ToolTile(
                                icon = tileIcon,
                                label = tileLabel,
                                active = tileActive,
                                isVlcRotateIcon = action == PlayerControlAction.ROTATE_LOCK,
                                rotateLocked = uiState.isAutoRotateLocked,
                                onClick = { onControlActionClick(action) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("menu_action_${action.name.lowercase()}")
                            )
                        }
                        repeat(3 - rowActions.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = Color.White.copy(alpha = 0.1f))

            // Compact inline A–B Repeat row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Repeat,
                    contentDescription = null,
                    tint = if (uiState.hasLoop) accent else Color.White.copy(alpha = 0.7f),
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "Loop",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.weight(1f)
                )
                CompactMenuPill(
                    text = uiState.loopStartMs?.let { "A ${FormatUtils.formatDuration(it)}" } ?: "A",
                    active = uiState.loopStartMs != null,
                    activeColor = accent,
                    onClick = onSetLoopA,
                    tag = "loop_set_a_button"
                )
                CompactMenuPill(
                    text = uiState.loopEndMs?.let { "B ${FormatUtils.formatDuration(it)}" } ?: "B",
                    active = uiState.loopEndMs != null,
                    activeColor = accent,
                    onClick = onSetLoopB,
                    tag = "loop_set_b_button"
                )
                if (uiState.loopStartMs != null || uiState.loopEndMs != null) {
                    Surface(
                        onClick = onClearLoop,
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.08f),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(28.dp)
                            .testTag("loop_clear_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Clear loop",
                                tint = Color.White.copy(alpha = 0.8f),
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = Color.White.copy(alpha = 0.1f))

            // Compact Sleep Timer strip
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Bedtime,
                        contentDescription = null,
                        tint = if (uiState.sleepTimerOption != SleepTimerOption.OFF) accent else Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Sleep Timer",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.weight(1f)
                    )
                    uiState.sleepRemainingSec?.let { sec ->
                        Text(
                            text = FormatUtils.formatDuration(sec * 1000L),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = accent
                        )
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    items(SleepTimerOption.entries) { option ->
                        val selected = uiState.sleepTimerOption == option
                        CompactMenuPill(
                            text = option.label,
                            active = selected,
                            activeColor = accent,
                            onClick = { onSelectSleepTimer(option) },
                            tag = "sleep_${option.name.lowercase()}"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactMenuPill(
    text: String,
    active: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    tag: String
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = if (active) activeColor.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.06f),
        border = if (active) BorderStroke(0.75.dp, activeColor.copy(alpha = 0.8f)) else null,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(30.dp)
            .testTag(tag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 10.dp)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                color = if (active) Color.White else Color.White.copy(alpha = 0.78f),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun EffectSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    val accent = MaterialTheme.colorScheme.secondary
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.9f))
            Text(valueText, style = MaterialTheme.typography.labelMedium, color = accent)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = Color.White.copy(alpha = 0.2f)
            )
        )
    }
}

/**
 * Glassy popup dialog box for selecting between Hardware (HW) and Software (SW) decoders.
 */
@Composable
fun DecoderSelectorPopup(
    selectedMode: com.example.data.DecoderMode,
    onSelect: (com.example.data.DecoderMode) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = MaterialTheme.colorScheme.secondary
    GlassSurface(
        forceDark = true,
        strong = true,
        shape = RoundedCornerShape(24.dp),
        modifier = modifier
            .widthIn(min = 280.dp, max = 360.dp)
            .testTag("decoder_selector_popup")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PopupHeader(title = "Select Decoder", onDismiss = onDismiss)
            Text(
                text = "Choose how video and audio tracks are decoded during playback.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.72f)
            )
            com.example.data.DecoderMode.entries.forEach { mode ->
                val selected = mode == selectedMode
                val description = if (mode == com.example.data.DecoderMode.HW) {
                    "Uses dedicated chip acceleration. Recommended default for smooth playback & battery life."
                } else {
                    "Uses software decoding fallback. Helpful when a codec or audio track fails under HW."
                }
                Surface(
                    onClick = { onSelect(mode) },
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f),
                    border = BorderStroke(
                        1.dp,
                        if (selected) accent else Color.White.copy(alpha = 0.16f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("decoder_option_${mode.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) accent else Color.White.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = mode.badge,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White
                            )
                            Text(
                                text = description,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.68f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolTile(
    icon: ImageVector,
    label: String,
    active: Boolean,
    isVlcRotateIcon: Boolean = false,
    rotateLocked: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (active) Color.White.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.05f),
        border = if (active) BorderStroke(0.75.dp, Color.White.copy(alpha = 0.42f)) else null,
        modifier = modifier.height(50.dp)
    ) {
        Box(modifier = Modifier.padding(horizontal = 2.dp, vertical = 4.dp)) {
            if (active) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 2.dp, end = 4.dp)
                        .size(4.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                )
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.align(Alignment.Center)
            ) {
                if (isVlcRotateIcon) {
                    VlcRotateLockIcon(
                        locked = rotateLocked,
                        tint = Color.White,
                        size = 17.dp
                    )
                } else {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = if (active) Color.White else Color.White.copy(alpha = 0.86f),
                        modifier = Modifier.size(17.dp)
                    )
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = label,
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (active) Color.White else Color.White.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
