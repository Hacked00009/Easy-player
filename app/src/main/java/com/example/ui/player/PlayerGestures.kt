package com.example.ui.player

import android.app.Activity
import android.content.Context
import android.media.AudioManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.FormatUtils
import com.example.ui.theme.CinemaRed
import com.example.ui.theme.GlassSurface
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Unified touch gesture arena supporting:
 * - Single tap: toggle controls (or show Unlock Screen button when locked)
 * - Double tap left/right: ±10s seek with cumulative counter
 * - Hold 500ms: jump to 2.0x speed; slide left/right adjusts 0.5x..6.0x; slide down locks speed
 * - Vertical drag (left half = brightness, right half = media volume)
 */
@Composable
fun PlayerGestureLayer(
    uiState: PlayerUiState,
    onSingleTap: () -> Unit,
    onDoubleTapSeek: (Long) -> Unit,
    onBeginHoldSpeed: () -> Unit,
    onUpdateHoldSpeed: (Float, Float) -> Unit,
    onEndHoldSpeed: (Boolean) -> Unit,
    onUnlockSpeed: () -> Unit,
    onUnlockScreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    val currentState by androidx.compose.runtime.rememberUpdatedState(uiState)
    val maxVolume = remember(audioManager) {
        audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    }

    var brightnessIndicator by remember { mutableStateOf<Float?>(null) }
    var volumeIndicator by remember { mutableStateOf<Float?>(null) }
    var seekBadgeSeconds by remember { mutableIntStateOf(0) }
    var seekBadgeIsForward by remember { mutableStateOf(true) }
    var lastTapTimeMs by remember { mutableLongStateOf(0L) }
    var lastTapRight by remember { mutableStateOf(true) }
    var lastStepBucket by remember { mutableFloatStateOf(2.0f) }

    var singleTapJob by remember { mutableStateOf<Job?>(null) }
    var seekBadgeJob by remember { mutableStateOf<Job?>(null) }
    var levelHideJob by remember { mutableStateOf<Job?>(null) }

    val lockThresholdPx = with(density) { 82.dp.toPx() }
    val touchSlopPx = with(density) { 10.dp.toPx() }
    val speedDragRangePx = with(density) { 210.dp.toPx() }
    val levelDragRangePx = with(density) { 220.dp.toPx() }

    Box(modifier = modifier.fillMaxSize()) {
        // Touch interception layer
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(uiState.isScreenLocked) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val startX = down.position.x
                        val startY = down.position.y
                        val widthPx = size.width.toFloat().coerceAtLeast(1f)
                        val isLeftSide = startX < widthPx * 0.5f

                        var movedBeyondSlop = false
                        var enteredHoldSpeed = false
                        var enteredVerticalLevel = false
                        var speedAtHoldStart = 2.0f
                        var lockArmed = false

                        val startWindowBrightness = ((context as? Activity)?.window?.attributes?.screenBrightness ?: 0.5f)
                            .let { if (it < 0f) 0.5f else it }
                        val startStreamVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()

                        // Trigger hold-to-speed after 500ms if finger hasn't dragged into vertical swipe
                        val holdTimerJob = if (!uiState.isScreenLocked) {
                            scope.launch {
                                delay(500L)
                                if (!enteredVerticalLevel) {
                                    enteredHoldSpeed = true
                                    onBeginHoldSpeed()
                                    speedAtHoldStart = currentState.lockedSpeedValue.takeIf { currentState.isSpeedLocked } ?: 2.0f
                                    lastStepBucket = speedAtHoldStart
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                }
                            }
                        } else null

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                holdTimerJob?.cancel()
                                if (enteredHoldSpeed) {
                                    change.consume()
                                    if (lockArmed) {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }
                                    onEndHoldSpeed(lockArmed)
                                } else if (enteredVerticalLevel) {
                                    change.consume()
                                    levelHideJob?.cancel()
                                    levelHideJob = scope.launch {
                                        delay(700L)
                                        brightnessIndicator = null
                                        volumeIndicator = null
                                    }
                                } else if (!movedBeyondSlop) {
                                    // Tap detection (single vs double-tap)
                                    val now = System.currentTimeMillis()
                                    val tapOnRight = startX >= widthPx * 0.5f
                                    if (!uiState.isScreenLocked && now - lastTapTimeMs < 280L && lastTapRight == tapOnRight) {
                                        singleTapJob?.cancel()
                                        lastTapTimeMs = 0L
                                        val stepSec = currentState.doubleTapSeekSec.coerceAtLeast(5)
                                        val delta = if (tapOnRight) stepSec else -stepSec
                                        onDoubleTapSeek(delta * 1000L)
                                        seekBadgeIsForward = tapOnRight
                                        seekBadgeSeconds = if (seekBadgeJob?.isActive == true && seekBadgeIsForward == tapOnRight) {
                                            seekBadgeSeconds + stepSec
                                        } else {
                                            stepSec
                                        }
                                        seekBadgeJob?.cancel()
                                        seekBadgeJob = scope.launch {
                                            delay(750L)
                                            seekBadgeSeconds = 0
                                        }
                                    } else {
                                        lastTapTimeMs = now
                                        lastTapRight = tapOnRight
                                        singleTapJob?.cancel()
                                        singleTapJob = scope.launch {
                                            if (!uiState.isScreenLocked) delay(240L)
                                            onSingleTap()
                                        }
                                    }
                                }
                                break
                            }

                            val dx = change.position.x - startX
                            val dy = change.position.y - startY

                            if (!movedBeyondSlop && (abs(dx) > touchSlopPx || abs(dy) > touchSlopPx)) {
                                movedBeyondSlop = true
                            }

                            if (enteredHoldSpeed) {
                                change.consume()
                                // Horizontal slide adjusts speed across 0.5x..6.0x
                                val speedDelta = (dx / speedDragRangePx) * 4.0f
                                val nextSpeed = (speedAtHoldStart + speedDelta).coerceIn(0.5f, 6.0f)
                                val bucket = Math.round(nextSpeed * 2f) / 2f
                                if (bucket != lastStepBucket) {
                                    lastStepBucket = bucket
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                // Vertical downward slide locks speed at threshold
                                val armProgress = (dy / lockThresholdPx).coerceIn(0f, 1f)
                                lockArmed = dy >= lockThresholdPx
                                onUpdateHoldSpeed(nextSpeed, armProgress)
                            } else if (!uiState.isScreenLocked && movedBeyondSlop && abs(dy) > abs(dx) * 1.25f) {
                                // Enter vertical brightness/volume swipe
                                holdTimerJob?.cancel()
                                enteredVerticalLevel = true
                                change.consume()
                                val deltaFraction = -dy / levelDragRangePx
                                if (isLeftSide) {
                                    val newBrightness = (startWindowBrightness + deltaFraction).coerceIn(0.02f, 1.0f)
                                    val window = (context as? Activity)?.window
                                    window?.attributes = window?.attributes?.apply {
                                        screenBrightness = newBrightness
                                    }
                                    brightnessIndicator = newBrightness
                                    volumeIndicator = null
                                } else {
                                    val newVolFloat = (startStreamVolume + deltaFraction * maxVolume).coerceIn(0f, maxVolume.toFloat())
                                    val newVolInt = Math.round(newVolFloat)
                                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, newVolInt, 0)
                                    volumeIndicator = newVolInt.toFloat() / maxVolume.toFloat()
                                    brightnessIndicator = null
                                }
                            } else if (movedBeyondSlop && abs(dx) > touchSlopPx && !enteredVerticalLevel) {
                                // Cancel hold timer only if user drags horizontally before 500ms without holding
                                if (abs(dx) > lockThresholdPx * 0.45f) {
                                    holdTimerJob?.cancel()
                                }
                            }
                        }
                    }
                }
        )

        // Double-tap seek feedback ripple pill
        AnimatedVisibility(
            visible = seekBadgeSeconds > 0,
            enter = fadeIn(tween(120)) + scaleIn(initialScale = 0.85f),
            exit = fadeOut(tween(200)) + scaleOut(targetScale = 0.9f),
            modifier = Modifier
                .align(if (seekBadgeIsForward) Alignment.CenterEnd else Alignment.CenterStart)
                .padding(horizontal = 42.dp)
        ) {
            GlassSurface(
                forceDark = true,
                shape = RoundedCornerShape(24.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (seekBadgeIsForward) Icons.Rounded.FastForward else Icons.Rounded.FastRewind,
                        contentDescription = null,
                        tint = CinemaRed,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = if (seekBadgeIsForward) "+${seekBadgeSeconds}s" else "-${seekBadgeSeconds}s",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                }
            }
        }

        // Glassy vertical Brightness indicator (left side)
        AnimatedVisibility(
            visible = brightnessIndicator != null,
            enter = fadeIn(tween(100)),
            exit = fadeOut(tween(180)),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 28.dp)
        ) {
            VerticalGlassMeter(
                fraction = brightnessIndicator ?: 0.5f,
                icon = Icons.Rounded.BrightnessMedium,
                label = "${((brightnessIndicator ?: 0.5f) * 100).toInt()}%"
            )
        }

        // Glassy vertical Volume indicator (right side)
        AnimatedVisibility(
            visible = volumeIndicator != null,
            enter = fadeIn(tween(100)),
            exit = fadeOut(tween(180)),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 28.dp)
        ) {
            VerticalGlassMeter(
                fraction = volumeIndicator ?: 0.5f,
                icon = Icons.Rounded.VolumeUp,
                label = "${((volumeIndicator ?: 0.5f) * 100).toInt()}%"
            )
        }

        // Compact glassy Hold-to-Speed pill (appears after 0.5s hold without covering video)
        AnimatedVisibility(
            visible = uiState.isHoldingSpeed,
            enter = fadeIn(tween(120)) + scaleIn(initialScale = 0.92f),
            exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.92f),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 48.dp)
        ) {
            val isLockReady = uiState.speedLockArmProgress >= 0.99f
            val accent = MaterialTheme.colorScheme.secondary
            GlassSurface(
                forceDark = true,
                strong = true,
                shape = RoundedCornerShape(50),
                modifier = Modifier.testTag("speed_hold_popup")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FastForward,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = FormatUtils.formatSpeed(uiState.playbackSpeed),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    val speedFrac = ((uiState.playbackSpeed - 0.5f) / 5.5f).coerceIn(0f, 1f)
                    Box(
                        modifier = Modifier
                            .width(58.dp)
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color.White.copy(alpha = 0.24f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(speedFrac)
                                .fillMaxHeight()
                                .background(accent)
                        )
                    }
                    Icon(
                        imageVector = if (isLockReady) Icons.Rounded.Lock else Icons.Rounded.ArrowDownward,
                        contentDescription = if (isLockReady) "Release to lock" else "Slide down to lock",
                        tint = if (isLockReady) accent else Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }

        // Persistent glassy Unlock Speed button when speed is locked (shows Lock icon + "Unlock")
        AnimatedVisibility(
            visible = uiState.isSpeedLocked && !uiState.isHoldingSpeed && !uiState.isInPipMode,
            enter = fadeIn(tween(150)) + scaleIn(initialScale = 0.9f),
            exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.9f),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 72.dp, end = 20.dp)
        ) {
            GlassSurface(
                forceDark = true,
                strong = true,
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .clickable(onClick = onUnlockSpeed)
                    .testTag("unlock_speed_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "Speed locked",
                        tint = CinemaRed,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = FormatUtils.formatSpeed(uiState.lockedSpeedValue),
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(14.dp)
                            .background(Color.White.copy(alpha = 0.28f))
                    )
                    Text(
                        text = "Unlock",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }

        // Auto-hiding Unlock Screen button when screen touch lock is enabled
        AnimatedVisibility(
            visible = uiState.isScreenLocked && uiState.showUnlockScreenButton && !uiState.isInPipMode,
            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.9f),
            exit = fadeOut(tween(220)) + scaleOut(targetScale = 0.9f),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 24.dp)
        ) {
            GlassSurface(
                forceDark = true,
                strong = true,
                shape = CircleShape,
                modifier = Modifier
                    .clickable(onClick = onUnlockScreen)
                    .testTag("unlock_screen_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LockOpen,
                        contentDescription = "Unlock screen",
                        tint = CinemaRed,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Unlock",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun VerticalGlassMeter(
    fraction: Float,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String
) {
    GlassSurface(
        forceDark = true,
        shape = RoundedCornerShape(22.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .height(112.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Color.White.copy(alpha = 0.22f)),
                contentAlignment = Alignment.BottomCenter
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(fraction.coerceIn(0.02f, 1f))
                        .clip(RoundedCornerShape(3.dp))
                        .background(CinemaRed)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White
            )
        }
    }
}
