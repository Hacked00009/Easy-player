package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.PlayerControlAction

fun iconForControlAction(action: PlayerControlAction): ImageVector = when (action) {
    PlayerControlAction.ROTATE_LOCK -> Icons.Outlined.ScreenRotation
    PlayerControlAction.ENHANCER -> Icons.Outlined.AutoAwesome
    PlayerControlAction.EQUALIZER -> Icons.Outlined.Equalizer
    PlayerControlAction.DECODER -> Icons.Outlined.Memory
    PlayerControlAction.SCREEN_LOCK -> Icons.Outlined.Lock
    PlayerControlAction.PIP -> Icons.Outlined.PictureInPictureAlt
    PlayerControlAction.SNAPSHOT -> Icons.Outlined.CameraAlt
    PlayerControlAction.QUEUE -> Icons.AutoMirrored.Rounded.QueueMusic
    PlayerControlAction.MUTE -> Icons.AutoMirrored.Outlined.VolumeUp
}

/**
 * VLC-style Auto-Rotate Lock icon drawn purely in monochrome white (never turns red).
 * - Unlocked: crisp tilted phone frame with curved dual rotation arrows.
 * - Locked: upright crisp phone frame with a small solid padlock inside the center.
 */
@Composable
fun VlcRotateLockIcon(
    locked: Boolean,
    tint: Color = Color.White,
    size: Dp = 20.dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val strokeWidth = (w * 0.085f).coerceAtLeast(1.5f)
        val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round)

        if (!locked) {
            // Tilted device outline (classic VLC auto-rotate symbol)
            rotate(degrees = -35f, pivot = Offset(w / 2f, h / 2f)) {
                val rectW = w * 0.42f
                val rectH = h * 0.68f
                val left = (w - rectW) / 2f
                val top = (h - rectH) / 2f
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(left, top),
                    size = Size(rectW, rectH),
                    cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
                    style = stroke
                )
            }
            // Top-right curved rotation arrow
            drawArc(
                color = tint,
                startAngle = -85f,
                sweepAngle = 72f,
                useCenter = false,
                topLeft = Offset(w * 0.1f, h * 0.1f),
                size = Size(w * 0.8f, h * 0.8f),
                style = stroke
            )
            // Bottom-left curved rotation arrow
            drawArc(
                color = tint,
                startAngle = 95f,
                sweepAngle = 72f,
                useCenter = false,
                topLeft = Offset(w * 0.1f, h * 0.1f),
                size = Size(w * 0.8f, h * 0.8f),
                style = stroke
            )
            // Small arrowhead tips
            val topTip = Path().apply {
                moveTo(w * 0.87f, h * 0.38f)
                lineTo(w * 0.91f, h * 0.25f)
                lineTo(w * 0.78f, h * 0.31f)
            }
            drawPath(topTip, color = tint, style = stroke)
            val botTip = Path().apply {
                moveTo(w * 0.13f, h * 0.62f)
                lineTo(w * 0.09f, h * 0.75f)
                lineTo(w * 0.22f, h * 0.69f)
            }
            drawPath(botTip, color = tint, style = stroke)
        } else {
            // Upright phone frame with centered padlock inside (classic VLC locked rotation icon)
            val rectW = w * 0.56f
            val rectH = h * 0.82f
            val left = (w - rectW) / 2f
            val top = (h - rectH) / 2f
            drawRoundRect(
                color = tint,
                topLeft = Offset(left, top),
                size = Size(rectW, rectH),
                cornerRadius = CornerRadius(w * 0.1f, w * 0.1f),
                style = stroke
            )
            // Padlock body centered inside phone frame
            val lockW = rectW * 0.62f
            val lockH = rectH * 0.26f
            val lockLeft = (w - lockW) / 2f
            val lockTop = h * 0.49f
            drawRoundRect(
                color = tint,
                topLeft = Offset(lockLeft, lockTop),
                size = Size(lockW, lockH),
                cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
            )
            // Padlock shackle arc
            val shackleW = lockW * 0.58f
            val shackleH = rectH * 0.22f
            drawArc(
                color = tint,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset((w - shackleW) / 2f, lockTop - shackleH * 0.56f),
                size = Size(shackleW, shackleH),
                style = stroke
            )
        }
    }
}
