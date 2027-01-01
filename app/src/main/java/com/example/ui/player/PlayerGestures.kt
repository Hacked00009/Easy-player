package com.example.ui.player

import android.app.Activity
import android.content.Context
import android.media.AudioManager
import android.os.SystemClock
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
import androidx.compose.foundation.layout.displayCutoutPadding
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
import com.example.data.PlayerPopup
import com.example.ui.theme.GlassSurface
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Unified touch gesture arena supporting:
 * - Single tap: toggle controls (or show Unlock Screen button when screen is locked)
 * - Fast cumulative double-tap seek: double-tap left/right jumps instantly by doubleTapSeekSec (default 10s),
 *   and every extra rapid tap on the same side adds another step immediately with zero lag
 * - Hold 500ms: jump to 2.0x speed; slide left/right adjusts 0.5x..6.0x; slide down locks speed
 * - Vertical drag (left half = brightness, right half = media volume)
 */
@Composable
fun PlayerGestureLayer(
    uiState: PlayerUiState,
    onSingleTap: () -> Unit,
    onDoubleTapSeekTo: (Long) -> Unit,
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
    var lastStepBucket by remember { mutableFloatStateOf(2.0f) }

    // Instant cumulative double-tap seek state
    var doubleTapSide by remember { mutableIntStateOf(0) } // -1 left, +1 right, 0 hidden
    var cumulativeSeekSec by remember { mutableIntStateOf(0) }
    var seekBaseTargetMs by remember { mutableLongStateOf(0L) }
    var lastTapTimeMs by remember { mutableLongStateOf(0L) }
    var lastTapSide by remember { mutableIntStateOf(0) }

    var levelHideJob by remember { mutableStateOf<Job?>(null) }
    var singleTapJob by remember { mutableStateOf<Job?>(null) }
    var doubleTapClearJob by remember { mutableStateOf<Job?>(null) }

    val lockThresholdPx = with(density) { 82.dp.toPx() }
    val touchSlopPx = with(density) { 10.dp.toPx() }
    val speedDragRangePx = with(density) { 210.dp.toPx() }
    val levelDragRangePx = with(density) { 220.dp.toPx() }

    val doubleTapWindowMs = 290L
    val singleTapDelayMs = 250L
    val chainWindowMs = 850L

    fun triggerInstantSeek(side: Int) {
        val stepSec = currentState.doubleTapSeekSec.coerceAtLeast(5)
        val stepMs = stepSec * 1000L
        val durationMs = currentState.durationMs
        val isContinuingChain = doubleTapSide == side

        val nextTarget = if (isContinuingChain) {
            seekBaseTargetMs + (side * stepMs)
        } else {
            currentState.positionMs + (side * stepMs)
        }
        val clamped = if (durationMs > 0L) {
            nextTarget.coerceIn(0L, durationMs)
        } else {
            nextTarget.coerceAtLeast(0L)
        }

        seekBaseTargetMs = clamped
        doubleTapSide = side
        cumulativeSeekSec = if (isContinuingChain) cumulativeSeekSec + stepSec else stepSec

        onDoubleTapSeekTo(clamped)
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)

        doubleTapClearJob?.cancel()
        doubleTapClearJob = scope.launch {
            delay(chainWindowMs)
            doubleTapSide = 0
            cumulativeSeekSec = 0
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Touch interception layer
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(uiState.isScreenLocked, uiState.isCustomizingLayout) {
                    if (uiState.isCustomizingLayout) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val startX = down.position.x
                        val startY = down.position.y
                        val widthPx = size.width.toFloat().coerceAtLeast(1f)
                        val tapSide = if (startX < widthPx * 0.5f) -1 else 1
                        val isLeftSide = tapSide == -1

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
                                    singleTapJob?.cancel()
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
                                    if (uiState.isScreenLocked || currentState.activePopup != PlayerPopup.NONE) {
                                        singleTapJob?.cancel()
                                        onSingleTap()
                                    } else {
                                        val now = SystemClock.uptimeMillis()
                                        val isContinuingBurst = doubleTapSide == tapSide && cumulativeSeekSec > 0
                                        val isDoubleTap = lastTapSide == tapSide && (now - lastTapTimeMs) <= doubleTapWindowMs
                                        if (isContinuingBurst || isDoubleTap) {
                                            // Fire instant seek immediately — zero waiting!
                                            singleTapJob?.cancel()
                                            lastTapTimeMs = now
                                            lastTapSide = tapSide
                                            triggerInstantSeek(tapSide)
                                        } else {
                                            lastTapTimeMs = now
                                            lastTapSide = tapSide
                                            singleTapJob?.cancel()
                                            singleTapJob = scope.launch {
                                                delay(singleTapDelayMs)
                                                onSingleTap()
                                            }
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
                                val speedDelta = (dx / speedDragRangePx) * 4.0f
                                val nextSpeed = (speedAtHoldStart + speedDelta).coerceIn(0.5f, 6.0f)
                                val bucket = Math.round(nextSpeed * 2f) / 2f
                                if (bucket != lastStepBucket) {
                                    lastStepBucket = bucket
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                val armProgress = (dy / lockThresholdPx).coerceIn(0f, 1f)
                                lockArmed = dy >= lockThresholdPx
                                onUpdateHoldSpeed(nextSpeed, armProgress)
                            } else if (!uiState.isScreenLocked && movedBeyondSlop && abs(dy) > abs(dx) * 1.25f) {
                                holdTimerJob?.cancel()
                                singleTapJob?.cancel()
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
                            } else if (movedBeyondSlop && abs(dx) > lockThresholdPx * 0.45f && !enteredVerticalLevel) {
                                holdTimerJob?.cancel()
                            }
                        }
                    }
                }
        )

        // Fast double-tap rewind indicator (left)
        AnimatedVisibility(
            visible = doubleTapSide == -1 && cumulativeSeekSec > 0,
            enter = fadeIn(tween(80)) + scaleIn(initialScale = 0.86f, animationSpec = tween(100)),
            exit = fadeOut(tween(180)) + scaleOut(targetScale = 0.92f, animationSpec = tween(180)),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 40.dp)
        ) {
            DoubleTapSeekBadge(
                isForward = false,
                seconds = cumulativeSeekSec,
                modifier = Modifier.testTag("double_tap_rewind_badge")
            )
        }

        // Fast double-tap forward indicator (right)
        AnimatedVisibility(
            visible = doubleTapSide == 1 && cumulativeSeekSec > 0,
            enter = fadeIn(tween(80)) + scaleIn(initialScale = 0.86f, animationSpec = tween(100)),
            exit = fadeOut(tween(180)) + scaleOut(targetScale = 0.92f, animationSpec = tween(180)),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 40.dp)
        ) {
            DoubleTapSeekBadge(
                isForward = true,
                seconds = cumulativeSeekSec,
                modifier = Modifier.testTag("double_tap_forward_badge")
            )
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
                .displayCutoutPadding()
                .padding(top = 44.dp)
        ) {
            val isLockReady = uiState.speedLockArmProgress >= 0.99f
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
                        tint = Color.White,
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
                                .background(MaterialTheme.colorScheme.secondary)
                        )
                    }
                    Icon(
                        imageVector = if (isLockReady) Icons.Rounded.Lock else Icons.Rounded.ArrowDownward,
                        contentDescription = if (isLockReady) "Release to lock" else "Slide down to lock",
                        tint = if (isLockReady) Color.White else Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }

        // Auto-fading Unlock Speed pill: shown briefly after locking and whenever user touches screen (controls visible)
        AnimatedVisibility(
            visible = uiState.isSpeedLocked &&
                !uiState.isHoldingSpeed &&
                !uiState.isInPipMode &&
                !uiState.isCustomizingLayout &&
                (uiState.isControlsVisible || uiState.showSpeedLockPill),
            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.92f),
            exit = fadeOut(tween(260)) + scaleOut(targetScale = 0.92f),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .displayCutoutPadding()
                .padding(top = 56.dp, end = 14.dp)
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
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "Speed locked",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = FormatUtils.formatSpeed(uiState.lockedSpeedValue),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(12.dp)
                            .background(Color.White.copy(alpha = 0.28f))
                    )
                    Text(
                        text = "Unlock",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White.copy(alpha = 0.9f)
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
                        tint = Color.White,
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
private fun DoubleTapSeekBadge(
    isForward: Boolean,
    seconds: Int,
    modifier: Modifier = Modifier
) {
    GlassSurface(
        forceDark = true,
        shape = CircleShape,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .size(78.dp)
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = if (isForward) Icons.Rounded.FastForward else Icons.Rounded.FastRewind,
                contentDescription = if (isForward) "Forward $seconds seconds" else "Rewind $seconds seconds",
                tint = Color.White,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = if (isForward) "+${seconds}s" else "−${seconds}s",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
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
                        .background(Color.White)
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
