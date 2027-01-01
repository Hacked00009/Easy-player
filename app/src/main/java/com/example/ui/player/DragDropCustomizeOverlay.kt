package com.example.ui.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.data.ControlSlot
import com.example.data.PlayerControlAction
import com.example.data.PlayerControlLayout
import com.example.ui.components.VlcRotateLockIcon
import com.example.ui.components.iconForControlAction
import com.example.ui.theme.GlassSurface
import kotlin.math.roundToInt

/**
 * Interactive drag-and-drop customization directly over the live player screen.
 * - Drag any logo from the center tray onto the Top Bar or Bottom Bar drop zones.
 * - Drag any logo between Top Bar and Bottom Bar, or drag back to the center tray / tap × to remove.
 * - Audio/Sub and Aspect Ratio remain permanently fixed above the bottom strip.
 * - Every logo always stays compulsorily inside the Three-Dot Menu.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DragDropCustomizeOverlay(
    layout: PlayerControlLayout,
    onAddOrMoveToBar: (PlayerControlAction, ControlSlot, Int?) -> Unit,
    onRemoveFromBar: (PlayerControlAction, ControlSlot) -> Unit,
    onReorderBar: (ControlSlot, Int, Int) -> Unit,
    onResetDefault: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    var topZoneBounds by remember { mutableStateOf(Rect.Zero) }
    var bottomZoneBounds by remember { mutableStateOf(Rect.Zero) }
    val barItemBounds = remember { mutableStateMapOf<Pair<ControlSlot, PlayerControlAction>, Rect>() }

    var draggingAction by remember { mutableStateOf<PlayerControlAction?>(null) }
    var draggingFromSlot by remember { mutableStateOf<ControlSlot?>(null) }
    var dragFingerPos by remember { mutableStateOf(Offset.Zero) }

    val hoveredSlot: ControlSlot? = when {
        draggingAction == null -> null
        topZoneBounds.contains(dragFingerPos) -> ControlSlot.TOP_BAR
        bottomZoneBounds.contains(dragFingerPos) -> ControlSlot.BOTTOM_BAR
        else -> null
    }

    fun finishDrag() {
        val action = draggingAction
        val originSlot = draggingFromSlot
        val pos = dragFingerPos
        draggingAction = null
        draggingFromSlot = null
        if (action == null) return

        val targetSlot = when {
            topZoneBounds.contains(pos) -> ControlSlot.TOP_BAR
            bottomZoneBounds.contains(pos) -> ControlSlot.BOTTOM_BAR
            else -> null
        }

        if (targetSlot == null) {
            // Dropped outside Top/Bottom bars → remove shortcut from bar (still kept in Menu!)
            if (originSlot != null) {
                onRemoveFromBar(action, originSlot)
            }
            return
        }

        // Compute insertion index based on horizontal drop coordinate relative to existing items in targetSlot
        val targetItems = layout.listFor(targetSlot)
        val insertIdx = if (targetItems.isEmpty()) {
            0
        } else {
            var idx = targetItems.size
            for (i in targetItems.indices) {
                val rect = barItemBounds[targetSlot to targetItems[i]] ?: continue
                if (pos.x < rect.center.x) {
                    idx = i
                    break
                }
            }
            idx
        }

        if (originSlot == targetSlot) {
            val fromIdx = targetItems.indexOf(action)
            val adjustedTo = if (fromIdx < insertIdx) (insertIdx - 1).coerceAtLeast(0) else insertIdx
            if (fromIdx >= 0 && fromIdx != adjustedTo) {
                onReorderBar(targetSlot, fromIdx, adjustedTo)
            }
        } else {
            onAddOrMoveToBar(action, targetSlot, insertIdx)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.34f))
            .testTag("drag_customize_overlay")
    ) {
        // LIVE TOP BAR DROP ZONE
        val topActive = hoveredSlot == ControlSlot.TOP_BAR
        Surface(
            color = if (topActive) Color.White.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.68f),
            border = BorderStroke(
                width = if (topActive) 2.dp else 1.dp,
                color = if (topActive) Color.White else Color.White.copy(alpha = 0.35f)
            ),
            shape = RoundedCornerShape(bottomStart = 18.dp, bottomEnd = 18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .onGloballyPositioned { topZoneBounds = it.boundsInRoot() }
                .testTag("drop_zone_top_bar")
        ) {
            Column(
                modifier = Modifier
                    .displayCutoutPadding()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.45f),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (topActive) "DROP IN TOP BAR" else "TOP BAR",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (topActive) Color.White else Color.White.copy(alpha = 0.72f),
                        modifier = Modifier.padding(end = 8.dp)
                    )
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (layout.topBar.isEmpty()) {
                            Text(
                                text = "Drag logos here",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.55f),
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp)
                            )
                        } else {
                            layout.topBar.forEach { action ->
                                var itemCenter by remember { mutableStateOf(Offset.Zero) }
                                BarDraggableChip(
                                    action = action,
                                    isDraggingThis = draggingAction == action && draggingFromSlot == ControlSlot.TOP_BAR,
                                    onRemove = { onRemoveFromBar(action, ControlSlot.TOP_BAR) },
                                    modifier = Modifier
                                        .onGloballyPositioned { coords ->
                                            val bounds = coords.boundsInRoot()
                                            barItemBounds[ControlSlot.TOP_BAR to action] = bounds
                                            itemCenter = bounds.center
                                        }
                                        .pointerInput(action, layout.topBar) {
                                            detectDragGestures(
                                                onDragStart = { startOffset ->
                                                    draggingAction = action
                                                    draggingFromSlot = ControlSlot.TOP_BAR
                                                    dragFingerPos = barItemBounds[ControlSlot.TOP_BAR to action]?.topLeft?.plus(startOffset) ?: itemCenter
                                                },
                                                onDrag = { change, dragAmount ->
                                                    change.consume()
                                                    dragFingerPos += dragAmount
                                                },
                                                onDragEnd = { finishDrag() },
                                                onDragCancel = {
                                                    draggingAction = null
                                                    draggingFromSlot = null
                                                }
                                            )
                                        }
                                )
                            }
                        }
                    }
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Outlined.MoreVert,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.45f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // CENTER FLOATING TRAY: ALL COMPULSORY MENU TOOLS (DRAG UP OR DOWN!)
        GlassSurface(
            forceDark = true,
            strong = true,
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth(0.92f)
                .widthIn(max = 460.dp)
                .testTag("customize_tray")
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DragIndicator,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Drag Logos to Bars",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "All logos stay compulsory in Menu • Drag onto Top or Bottom",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.68f)
                        )
                    }
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PlayerControlAction.entries.forEach { action ->
                        val assignedSlot = layout.slotOf(action)
                        var chipBounds by remember { mutableStateOf(Rect.Zero) }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (assignedSlot != null) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.08f),
                            border = BorderStroke(
                                1.dp,
                                if (assignedSlot != null) Color.White.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.2f)
                            ),
                            modifier = Modifier
                                .alpha(if (draggingAction == action && draggingFromSlot == null) 0.45f else 1f)
                                .onGloballyPositioned { chipBounds = it.boundsInRoot() }
                                .pointerInput(action) {
                                    detectDragGestures(
                                        onDragStart = { startOffset ->
                                            draggingAction = action
                                            draggingFromSlot = null
                                            dragFingerPos = chipBounds.topLeft + startOffset
                                        },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            dragFingerPos += dragAmount
                                        },
                                        onDragEnd = { finishDrag() },
                                        onDragCancel = {
                                            draggingAction = null
                                            draggingFromSlot = null
                                        }
                                    )
                                }
                                .testTag("tray_drag_${action.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (action == PlayerControlAction.ROTATE_LOCK) {
                                    VlcRotateLockIcon(locked = false, tint = Color.White, size = 16.dp)
                                } else {
                                    Icon(
                                        imageVector = iconForControlAction(action),
                                        contentDescription = action.label,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Text(
                                    text = action.shortLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White
                                )
                                if (assignedSlot != null) {
                                    Text(
                                        text = if (assignedSlot == ControlSlot.TOP_BAR) "TOP" else "BTM",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.72f),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(Color.White.copy(alpha = 0.14f))
                                            .padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onResetDefault,
                        modifier = Modifier.testTag("customize_reset_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.RestartAlt,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Reset", style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.85f))
                    }
                    Surface(
                        onClick = onDone,
                        shape = RoundedCornerShape(50),
                        color = Color.White,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("customize_done_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = Color.Black,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Done",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.Black
                            )
                        }
                    }
                }
            }
        }

        // FIXED TRANSPORT NOTE + LIVE BOTTOM BAR DROP ZONE
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .displayCutoutPadding()
        ) {
            // Visual reference showing Audio/Sub and Aspect Ratio stay fixed above bottom bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.alpha(0.65f)
                ) {
                    Icon(Icons.Outlined.Subtitles, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                    Text("Audio/Sub (Fixed)", style = MaterialTheme.typography.labelSmall, color = Color.White)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.alpha(0.65f)
                ) {
                    Icon(Icons.Outlined.AspectRatio, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                    Text("Ratio (Fixed)", style = MaterialTheme.typography.labelSmall, color = Color.White)
                }
            }

            val bottomActive = hoveredSlot == ControlSlot.BOTTOM_BAR
            Surface(
                color = if (bottomActive) Color.White.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.72f),
                border = BorderStroke(
                    width = if (bottomActive) 2.dp else 1.dp,
                    color = if (bottomActive) Color.White else Color.White.copy(alpha = 0.35f)
                ),
                shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { bottomZoneBounds = it.boundsInRoot() }
                    .testTag("drop_zone_bottom_bar")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (bottomActive) "DROP IN BOTTOM BAR" else "BOTTOM BAR (drag here or tap × to remove)",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (bottomActive) Color.White else Color.White.copy(alpha = 0.72f)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (layout.bottomBar.isEmpty()) {
                            Text(
                                text = "Drag logos here",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.55f),
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        } else {
                            layout.bottomBar.forEach { action ->
                                var itemCenter by remember { mutableStateOf(Offset.Zero) }
                                BarDraggableChip(
                                    action = action,
                                    isDraggingThis = draggingAction == action && draggingFromSlot == ControlSlot.BOTTOM_BAR,
                                    onRemove = { onRemoveFromBar(action, ControlSlot.BOTTOM_BAR) },
                                    modifier = Modifier
                                        .onGloballyPositioned { coords ->
                                            val bounds = coords.boundsInRoot()
                                            barItemBounds[ControlSlot.BOTTOM_BAR to action] = bounds
                                            itemCenter = bounds.center
                                        }
                                        .pointerInput(action, layout.bottomBar) {
                                            detectDragGestures(
                                                onDragStart = { startOffset ->
                                                    draggingAction = action
                                                    draggingFromSlot = ControlSlot.BOTTOM_BAR
                                                    dragFingerPos = barItemBounds[ControlSlot.BOTTOM_BAR to action]?.topLeft?.plus(startOffset) ?: itemCenter
                                                },
                                                onDrag = { change, dragAmount ->
                                                    change.consume()
                                                    dragFingerPos += dragAmount
                                                },
                                                onDragEnd = { finishDrag() },
                                                onDragCancel = {
                                                    draggingAction = null
                                                    draggingFromSlot = null
                                                }
                                            )
                                        }
                                )
                            }
                        }
                    }
                }
            }
        }

        // FLOATING DRAG GHOST PILL FOLLOWING USER'S FINGER
        draggingAction?.let { activeDrag ->
            Surface(
                shape = RoundedCornerShape(50),
                color = Color.White,
                shadowElevation = 10.dp,
                modifier = Modifier.offset {
                    IntOffset(
                        x = (dragFingerPos.x - 110f).roundToInt(),
                        y = (dragFingerPos.y - 68f).roundToInt()
                    )
                }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (activeDrag == PlayerControlAction.ROTATE_LOCK) {
                        VlcRotateLockIcon(locked = false, tint = Color.Black, size = 16.dp)
                    } else {
                        Icon(
                            imageVector = iconForControlAction(activeDrag),
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = activeDrag.shortLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black
                    )
                }
            }
        }
    }
}

@Composable
private fun BarDraggableChip(
    action: PlayerControlAction,
    isDraggingThis: Boolean,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.55f)),
        modifier = modifier
            .alpha(if (isDraggingThis) 0.35f else 1f)
            .testTag("bar_drag_${action.name.lowercase()}")
    ) {
        Row(
            modifier = Modifier.padding(start = 8.dp, end = 4.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (action == PlayerControlAction.ROTATE_LOCK) {
                VlcRotateLockIcon(locked = false, tint = Color.White, size = 15.dp)
            } else {
                Icon(
                    imageVector = iconForControlAction(action),
                    contentDescription = action.label,
                    tint = Color.White,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = action.shortLabel,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White
            )
            Surface(
                onClick = onRemove,
                shape = CircleShape,
                color = Color.White.copy(alpha = 0.2f),
                modifier = Modifier.size(22.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Remove ${action.label} from bar",
                        tint = Color.White,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
    }
}
