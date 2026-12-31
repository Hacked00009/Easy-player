package com.example.ui.components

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.ScreenLockRotation
import androidx.compose.material.icons.outlined.StayCurrentLandscape
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ControlSlot
import com.example.data.PlayerControlAction
import com.example.data.PlayerControlLayout
import com.example.ui.theme.GlassSurface

fun iconForControlAction(action: PlayerControlAction): ImageVector = when (action) {
    PlayerControlAction.ROTATE_LOCK -> Icons.Outlined.ScreenLockRotation
    PlayerControlAction.ORIENTATION_FLIP -> Icons.Outlined.StayCurrentLandscape
    PlayerControlAction.EQUALIZER -> Icons.Outlined.Equalizer
    PlayerControlAction.ENHANCER -> Icons.Outlined.AutoAwesome
    PlayerControlAction.SNAPSHOT -> Icons.Outlined.CameraAlt
    PlayerControlAction.QUEUE -> Icons.AutoMirrored.Rounded.QueueMusic
    PlayerControlAction.SCREEN_LOCK -> Icons.Outlined.Lock
    PlayerControlAction.PIP -> Icons.Outlined.PictureInPictureAlt
    PlayerControlAction.MUTE -> Icons.AutoMirrored.Outlined.VolumeUp
    PlayerControlAction.DECODER -> Icons.Outlined.Memory
    PlayerControlAction.AUDIO_SUBTITLE -> Icons.Outlined.Subtitles
    PlayerControlAction.ASPECT_RATIO -> Icons.Outlined.AspectRatio
}

/**
 * Shared glassy Customize Controls dialog usable from both SettingsScreen and the player's 3-dot Menu.
 * Lets users move any logo between Top Bar, Bottom Bar, and Three-Dot Menu and reorder freely.
 */
@Composable
fun CustomizeControlsDialog(
    layout: PlayerControlLayout,
    forceDark: Boolean = true,
    onMoveAction: (PlayerControlAction, ControlSlot) -> Unit,
    onShiftAction: (PlayerControlAction, Int) -> Unit,
    onResetDefault: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = MaterialTheme.colorScheme.secondary
    val ink = if (forceDark) Color.White else MaterialTheme.colorScheme.onSurface
    val mutedInk = if (forceDark) Color.White.copy(alpha = 0.65f) else MaterialTheme.colorScheme.onSurfaceVariant
    val dividerColor = if (forceDark) Color.White.copy(alpha = 0.12f) else MaterialTheme.colorScheme.outlineVariant

    GlassSurface(
        forceDark = forceDark,
        strong = true,
        shape = RoundedCornerShape(24.dp),
        modifier = modifier
            .fillMaxWidth(0.94f)
            .widthIn(max = 500.dp)
            .heightIn(max = 540.dp)
            .testTag("customize_controls_dialog")
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            // Header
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
                    text = "Customize Controls",
                    style = MaterialTheme.typography.titleLarge,
                    color = ink,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = onResetDefault,
                    modifier = Modifier.testTag("customize_reset_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.RestartAlt,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Reset", style = MaterialTheme.typography.labelMedium, color = accent)
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("customize_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Close",
                        tint = mutedInk
                    )
                }
            }

            Text(
                text = "Tap Top, Bottom, or Menu to move any logo instantly. Use arrows to reorder within a bar.",
                style = MaterialTheme.typography.bodyMedium,
                color = mutedInk
            )
            Spacer(Modifier.height(10.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ControlSlot.entries.forEach { slot ->
                    val items = layout.listFor(slot)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = slot.label.uppercase(),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = accent
                            )
                            Text(
                                text = "(${items.size})",
                                style = MaterialTheme.typography.labelSmall,
                                color = mutedInk
                            )
                        }

                        if (items.isEmpty()) {
                            Text(
                                text = "No icons assigned here yet — tap \"${slot.shortLabel}\" on any item below.",
                                style = MaterialTheme.typography.labelSmall,
                                color = mutedInk,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                        } else {
                            items.forEachIndexed { idx, action ->
                                ControlActionEditorRow(
                                    action = action,
                                    currentSlot = slot,
                                    canMoveUp = idx > 0,
                                    canMoveDown = idx < items.lastIndex,
                                    forceDark = forceDark,
                                    accent = accent,
                                    ink = ink,
                                    mutedInk = mutedInk,
                                    onShiftUp = { onShiftAction(action, -1) },
                                    onShiftDown = { onShiftAction(action, 1) },
                                    onSelectSlot = { target -> onMoveAction(action, target) }
                                )
                            }
                        }
                        if (slot != ControlSlot.MENU) {
                            HorizontalDivider(
                                color = dividerColor,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ControlActionEditorRow(
    action: PlayerControlAction,
    currentSlot: ControlSlot,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    forceDark: Boolean,
    accent: Color,
    ink: Color,
    mutedInk: Color,
    onShiftUp: () -> Unit,
    onShiftDown: () -> Unit,
    onSelectSlot: (ControlSlot) -> Unit
) {
    val cardBg = if (forceDark) Color.White.copy(alpha = 0.07f) else MaterialTheme.colorScheme.background
    val cardBorder = if (forceDark) Color.White.copy(alpha = 0.14f) else MaterialTheme.colorScheme.outlineVariant

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = cardBg,
        border = BorderStroke(1.dp, cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("customize_row_${action.name.lowercase()}")
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = iconForControlAction(action),
                    contentDescription = action.label,
                    tint = ink,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = action.label,
                    style = MaterialTheme.typography.titleMedium,
                    color = ink,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onShiftUp,
                    enabled = canMoveUp
                ) {
                    Icon(
                        imageVector = Icons.Outlined.KeyboardArrowUp,
                        contentDescription = "Move earlier",
                        tint = if (canMoveUp) ink else mutedInk.copy(alpha = 0.3f),
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onShiftDown,
                    enabled = canMoveDown
                ) {
                    Icon(
                        imageVector = Icons.Outlined.KeyboardArrowDown,
                        contentDescription = "Move later",
                        tint = if (canMoveDown) ink else mutedInk.copy(alpha = 0.3f),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                ControlSlot.entries.forEach { slot ->
                    val selected = slot == currentSlot
                    Surface(
                        onClick = { onSelectSlot(slot) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) accent.copy(alpha = if (forceDark) 0.24f else 0.16f)
                        else if (forceDark) Color.White.copy(alpha = 0.06f) else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (selected) accent else cardBorder
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("move_${action.name.lowercase()}_to_${slot.name.lowercase()}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = slot.shortLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) ink else mutedInk
                            )
                        }
                    }
                }
            }
        }
    }
}
