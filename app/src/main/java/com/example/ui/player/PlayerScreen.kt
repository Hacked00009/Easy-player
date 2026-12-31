package com.example.ui.player

import android.app.Activity
import android.content.pm.ActivityInfo
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.RenderEffect
import android.os.Build
import android.view.LayoutInflater
import android.view.TextureView
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.ScreenLockRotation
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.outlined.StayCurrentLandscape
import androidx.compose.material.icons.outlined.StayCurrentPortrait
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.data.AspectRatioMode
import com.example.data.ControlSlot
import com.example.data.FormatUtils
import com.example.data.OrientationOption
import com.example.data.PlayerControlAction
import com.example.data.PlayerPopup
import com.example.player.VideoEnhancerMatrix
import com.example.ui.components.CustomizeControlsDialog
import com.example.ui.components.iconForControlAction
import com.example.ui.theme.CinemaRed
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.PlayerScrimBottom
import com.example.ui.theme.PlayerScrimTop

@kotlin.OptIn(ExperimentalFoundationApi::class)
@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    uiState: PlayerUiState,
    exoPlayer: ExoPlayer?,
    onBack: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit,
    onSingleTap: () -> Unit,
    onBeginHoldSpeed: () -> Unit,
    onUpdateHoldSpeed: (Float, Float) -> Unit,
    onEndHoldSpeed: (Boolean) -> Unit,
    onUnlockSpeed: () -> Unit,
    onLockScreen: () -> Unit,
    onUnlockScreen: () -> Unit,
    onCycleAspectRatio: () -> Unit,
    onSelectAspectRatio: (AspectRatioMode) -> Unit,
    onToggleDecoder: () -> Unit,
    onSelectDecoderMode: (com.example.data.DecoderMode) -> Unit,
    onOpenPopup: (PlayerPopup) -> Unit,
    onClosePopup: () -> Unit,
    onSelectAudioTrack: (com.example.data.TrackOption) -> Unit,
    onSelectSubtitleTrack: (com.example.data.TrackOption?) -> Unit,
    onLoadExternalSubtitle: () -> Unit,
    onAudioDelayChange: (Long) -> Unit,
    onSubtitleDelayChange: (Long) -> Unit,
    onSubtitleStyleChange: (com.example.data.SubtitleStyle) -> Unit,
    onToggleEq: (Boolean) -> Unit,
    onEqPreset: (com.example.data.EqualizerPreset) -> Unit,
    onEqBand: (Int, Int) -> Unit,
    onEqBass: (Int) -> Unit,
    onEqVirt: (Int) -> Unit,
    onToggleEnhancer: (Boolean) -> Unit,
    onEnhancerPreset: (com.example.data.EnhancerPreset) -> Unit,
    onEnhancerChange: (com.example.data.EnhancerSettings) -> Unit,
    onSetLoopA: () -> Unit,
    onSetLoopB: () -> Unit,
    onClearLoop: () -> Unit,
    onSleepTimer: (com.example.data.SleepTimerOption) -> Unit,
    onScreenshotCaptured: (android.graphics.Bitmap) -> Unit,
    onScreenshotFailed: () -> Unit,
    onCycleOrientation: () -> Unit,
    onToggleAutoRotateLock: () -> Unit,
    onToggleHorizontalVertical: (Boolean) -> Unit,
    onToggleMute: () -> Unit,
    onSelectQueueIndex: (Int) -> Unit,
    onEnterPip: () -> Unit,
    onMoveControlAction: (PlayerControlAction, ControlSlot) -> Unit,
    onShiftControlAction: (PlayerControlAction, Int) -> Unit,
    onResetControlLayout: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val haptics = LocalHapticFeedback.current
    val accent = MaterialTheme.colorScheme.secondary
    var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }

    // Back gesture closes popup first, then exits player (ignored while screen is locked)
    BackHandler {
        when {
            uiState.activePopup != PlayerPopup.NONE -> onClosePopup()
            uiState.isScreenLocked -> onSingleTap()
            else -> onBack()
        }
    }

    // Immersive sticky fullscreen bars tied to auto-hide controls visibility
    DisposableEffect(view, uiState.isControlsVisible, uiState.isInPipMode) {
        val window = (view.context as? Activity)?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, view)
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (!uiState.isControlsVisible || uiState.isInPipMode) {
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            val windowRestore = (view.context as? Activity)?.window
            if (windowRestore != null) {
                WindowCompat.getInsetsController(windowRestore, view).show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    // Keep screen awake & apply user orientation + auto-rotate lock choice
    var isCurrentlyLandscape by remember { mutableStateOf(false) }

    DisposableEffect(view, uiState.orientationOption, uiState.isAutoRotateLocked) {
        val activity = view.context as? Activity
        view.keepScreenOn = true
        activity?.requestedOrientation = when (uiState.orientationOption) {
            OrientationOption.AUTO -> {
                if (uiState.isAutoRotateLocked) ActivityInfo.SCREEN_ORIENTATION_LOCKED
                else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
            OrientationOption.LANDSCAPE -> {
                if (uiState.isAutoRotateLocked) ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                else ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            }
            OrientationOption.PORTRAIT -> {
                if (uiState.isAutoRotateLocked) ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                else ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            }
        }
        onDispose {
            view.keepScreenOn = false
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    // Capture frame directly from TextureView (includes real-time color enhancer adjustments)
    val captureScreenshot: () -> Unit = {
        val pv = playerViewRef
        val tex = pv?.videoSurfaceView as? TextureView
        val bmp = runCatching { tex?.bitmap }.getOrNull()
        if (bmp != null) {
            onScreenshotCaptured(bmp)
        } else {
            onScreenshotFailed()
        }
    }

    val dispatchControlAction: (PlayerControlAction) -> Unit = { action ->
        when (action) {
            PlayerControlAction.ROTATE_LOCK -> onToggleAutoRotateLock()
            PlayerControlAction.ORIENTATION_FLIP -> onToggleHorizontalVertical(isCurrentlyLandscape)
            PlayerControlAction.EQUALIZER -> onOpenPopup(PlayerPopup.EQUALIZER)
            PlayerControlAction.ENHANCER -> onOpenPopup(PlayerPopup.ENHANCER)
            PlayerControlAction.SNAPSHOT -> {
                if (uiState.activePopup == PlayerPopup.MORE_TOOLS) onClosePopup()
                captureScreenshot()
            }
            PlayerControlAction.QUEUE -> onOpenPopup(PlayerPopup.QUEUE)
            PlayerControlAction.SCREEN_LOCK -> {
                if (uiState.activePopup == PlayerPopup.MORE_TOOLS) onClosePopup()
                onLockScreen()
            }
            PlayerControlAction.PIP -> {
                if (uiState.activePopup == PlayerPopup.MORE_TOOLS) onClosePopup()
                onEnterPip()
            }
            PlayerControlAction.MUTE -> onToggleMute()
            PlayerControlAction.DECODER -> onToggleDecoder()
            PlayerControlAction.AUDIO_SUBTITLE -> onOpenPopup(PlayerPopup.AUDIO_SUBTITLE)
            PlayerControlAction.ASPECT_RATIO -> onOpenPopup(PlayerPopup.ASPECT_RATIO)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // Video surface with dynamic aspect ratio framing & live ColorMatrix enhancer
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            val containerLandscape = maxWidth > maxHeight
            androidx.compose.runtime.SideEffect {
                isCurrentlyLandscape = containerLandscape
            }
            val customRatio = uiState.aspectRatioMode.ratioValue
            val resizeMode = when (uiState.aspectRatioMode) {
                AspectRatioMode.DEFAULT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                AspectRatioMode.BEST_FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                AspectRatioMode.STRETCH -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                AspectRatioMode.FIT_SCREEN -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                AspectRatioMode.FULL_SCREEN -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                else -> AspectRatioFrameLayout.RESIZE_MODE_FILL
            }

            val surfaceModifier = if (customRatio != null) {
                val containerRatio = if (maxHeight.value > 0f) maxWidth.value / maxHeight.value else 16f / 9f
                if (containerRatio > customRatio) {
                    Modifier
                        .height(maxHeight)
                        .aspectRatio(customRatio)
                } else {
                    Modifier
                        .width(maxWidth)
                        .aspectRatio(customRatio)
                }
            } else {
                Modifier.fillMaxSize()
            }

            AndroidView(
                factory = { ctx ->
                    (LayoutInflater.from(ctx).inflate(R.layout.view_easy_player, null, false) as PlayerView).apply {
                        subtitleView?.visibility = View.GONE
                        this.player = exoPlayer
                        this.resizeMode = resizeMode
                        playerViewRef = this
                    }
                },
                update = { pv ->
                    playerViewRef = pv
                    if (pv.player !== exoPlayer) {
                        pv.player = exoPlayer
                    }
                    if (pv.resizeMode != resizeMode) {
                        pv.resizeMode = resizeMode
                    }
                    // Apply real-time Video Enhancer ColorMatrix
                    val targetView = pv.videoSurfaceView ?: pv
                    if (uiState.enhancerSettings.isActive) {
                        val cm = VideoEnhancerMatrix.buildColorMatrix(uiState.enhancerSettings)
                        val filter = ColorMatrixColorFilter(cm)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            targetView.setRenderEffect(RenderEffect.createColorFilterEffect(filter))
                            targetView.setLayerType(View.LAYER_TYPE_NONE, null)
                        } else {
                            val paint = Paint().apply { colorFilter = filter }
                            targetView.setLayerType(View.LAYER_TYPE_HARDWARE, paint)
                        }
                    } else {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            targetView.setRenderEffect(null)
                        }
                        targetView.setLayerType(View.LAYER_TYPE_NONE, null)
                    }
                },
                modifier = surfaceModifier
            )
        }

        // Subtitle Overlay (styled & synced)
        if (uiState.subtitlesEnabled && uiState.activeSubtitleText.isNotBlank() && !uiState.isInPipMode) {
            val subColor = when (uiState.subtitleStyle.colorIndex) {
                1 -> Color(0xFFFFD54F)
                2 -> Color(0xFF80DEEA)
                3 -> Color(0xFFD0D0D0)
                else -> Color.White
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(
                        horizontal = 24.dp,
                        vertical = if (uiState.isControlsVisible) 168.dp else 44.dp
                    )
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.Black.copy(alpha = uiState.subtitleStyle.backgroundAlpha))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = uiState.activeSubtitleText,
                    color = subColor,
                    fontSize = uiState.subtitleStyle.fontSizeSp.sp,
                    lineHeight = (uiState.subtitleStyle.fontSizeSp * 1.28f).sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center
                )
            }
        }

        // Unified Gesture Arena (single-tap, double-tap, hold+slide speed, slide-down lock, brightness/volume swipes)
        if (!uiState.isInPipMode) {
            PlayerGestureLayer(
                uiState = uiState,
                onSingleTap = onSingleTap,
                onDoubleTapSeek = onSeekBy,
                onBeginHoldSpeed = onBeginHoldSpeed,
                onUpdateHoldSpeed = onUpdateHoldSpeed,
                onEndHoldSpeed = onEndHoldSpeed,
                onUnlockSpeed = onUnlockSpeed,
                onUnlockScreen = onUnlockScreen
            )
        }

        // Buffering spinner
        if (uiState.isBuffering && !uiState.isInPipMode) {
            CircularProgressIndicator(
                color = CinemaRed,
                strokeWidth = 3.dp,
                modifier = Modifier
                    .size(44.dp)
                    .align(Alignment.Center)
            )
        }

        // Error card
        uiState.errorMessage?.let { err ->
            GlassSurface(
                forceDark = true,
                strong = true,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp)
                    .widthIn(max = 360.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Playback Issue",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White
                    )
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.78f),
                        textAlign = TextAlign.Center
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Surface(
                            onClick = onToggleDecoder,
                            shape = RoundedCornerShape(12.dp),
                            color = CinemaRed,
                            modifier = Modifier.height(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 16.dp)) {
                                Text("Switch to ${uiState.decoderMode.toggle().badge}", style = MaterialTheme.typography.labelLarge, color = Color.White)
                            }
                        }
                        Surface(
                            onClick = onBack,
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White.copy(alpha = 0.14f),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 16.dp)) {
                                Text("Close", style = MaterialTheme.typography.labelLarge, color = Color.White)
                            }
                        }
                    }
                }
            }
        }

        // Auto-hiding Player Chrome (Header + Seek Bar + Action Icons + Screen Lock Icon)
        AnimatedVisibility(
            visible = uiState.isControlsVisible && !uiState.isScreenLocked && !uiState.isInPipMode,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(240)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Top Header (Red indicator shows current video folder/location!)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(Brush.verticalGradient(listOf(PlayerScrimTop, Color.Transparent)))
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("player_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.secondary)
                            )
                            Text(
                                text = (uiState.currentVideo?.folderName ?: "Easy player").uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = uiState.currentVideo?.title ?: "",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Dynamic user-customized Top Bar actions (horizontally scrollable if crowded)
                    Row(
                        modifier = Modifier
                            .widthIn(max = 260.dp)
                            .horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        uiState.controlLayout.topBar.forEach { action ->
                            when (action) {
                                PlayerControlAction.DECODER -> {
                                    Surface(
                                        onClick = { dispatchControlAction(action) },
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color.White.copy(alpha = 0.14f),
                                        border = BorderStroke(
                                            1.dp,
                                            if (uiState.decoderMode.badge == "SW") accent else Color.White.copy(alpha = 0.35f)
                                        ),
                                        modifier = Modifier
                                            .padding(horizontal = 2.dp)
                                            .height(48.dp)
                                            .testTag("decoder_toggle_button")
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 10.dp)
                                        ) {
                                            Text(
                                                text = uiState.decoderMode.badge,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = if (uiState.decoderMode.badge == "SW") accent else Color.White
                                            )
                                        }
                                    }
                                }
                                PlayerControlAction.ROTATE_LOCK -> {
                                    IconButton(
                                        onClick = { dispatchControlAction(action) },
                                        modifier = Modifier.testTag("top_action_rotate_lock")
                                    ) {
                                        Box(
                                            modifier = Modifier.size(24.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.ScreenRotation,
                                                contentDescription = if (uiState.isAutoRotateLocked) "Auto-rotate locked" else "Auto-rotate unlocked",
                                                tint = if (uiState.isAutoRotateLocked) accent else Color.White,
                                                modifier = Modifier.size(22.dp)
                                            )
                                            if (uiState.isAutoRotateLocked) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(13.dp)
                                                        .clip(CircleShape)
                                                        .background(Color.Black.copy(alpha = 0.88f)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Lock,
                                                        contentDescription = null,
                                                        tint = accent,
                                                        modifier = Modifier.size(9.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                else -> {
                                    val isActive = when (action) {
                                        PlayerControlAction.ORIENTATION_FLIP -> uiState.orientationOption != OrientationOption.AUTO
                                        PlayerControlAction.EQUALIZER -> uiState.equalizerState.isEnabled
                                        PlayerControlAction.ENHANCER -> uiState.enhancerSettings.isActive
                                        PlayerControlAction.MUTE -> uiState.isMuted
                                        PlayerControlAction.AUDIO_SUBTITLE -> uiState.audioDelayMs != 0L || uiState.subtitleDelayMs != 0L
                                        PlayerControlAction.ASPECT_RATIO -> uiState.aspectRatioMode != AspectRatioMode.DEFAULT
                                        else -> false
                                    }
                                    val icon = when (action) {
                                        PlayerControlAction.ORIENTATION_FLIP -> if (isCurrentlyLandscape) Icons.Outlined.StayCurrentPortrait else Icons.Outlined.StayCurrentLandscape
                                        PlayerControlAction.MUTE -> if (uiState.isMuted) Icons.AutoMirrored.Outlined.VolumeOff else Icons.AutoMirrored.Outlined.VolumeUp
                                        else -> iconForControlAction(action)
                                    }
                                    val tag = when (action) {
                                        PlayerControlAction.SCREEN_LOCK -> "lock_screen_button"
                                        PlayerControlAction.PIP -> "pip_button"
                                        else -> "top_action_${action.name.lowercase()}"
                                    }
                                    IconButton(
                                        onClick = { dispatchControlAction(action) },
                                        modifier = Modifier.testTag(tag)
                                    ) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = action.label,
                                            tint = if (isActive) accent else Color.White
                                        )
                                    }
                                }
                            }
                        }
                    }

                    IconButton(
                        onClick = { onOpenPopup(PlayerPopup.MORE_TOOLS) },
                        modifier = Modifier.testTag("more_tools_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = "More tools",
                            tint = Color.White
                        )
                    }
                }

                // Bottom Control Deck: Red Seek Bar + Transport + Dedicated Feature Logos
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, PlayerScrimBottom)))
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Timestamps + A-B / Sleep indicators
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = FormatUtils.formatDuration(uiState.positionMs),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (uiState.hasLoop) {
                                Text("A–B LOOP", style = MaterialTheme.typography.labelSmall, color = CinemaRed)
                            }
                            uiState.sleepRemainingSec?.let { sec ->
                                Text("SLEEP ${FormatUtils.formatDuration(sec * 1000L)}", style = MaterialTheme.typography.labelSmall, color = CinemaRed)
                            }
                            if (uiState.playbackSpeed != 1.0f && !uiState.isSpeedLocked) {
                                Text(FormatUtils.formatSpeed(uiState.playbackSpeed), style = MaterialTheme.typography.labelSmall, color = CinemaRed)
                            }
                        }
                        Text(
                            text = FormatUtils.formatDuration(uiState.durationMs),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.78f)
                        )
                    }

                    // Custom Red Seek Bar with buffered track and A-B loop marker flags
                    RedCinemaSeekBar(
                        positionMs = uiState.positionMs,
                        bufferedMs = uiState.bufferedMs,
                        durationMs = uiState.durationMs,
                        loopStartMs = uiState.loopStartMs,
                        loopEndMs = uiState.loopEndMs,
                        onSeek = onSeekTo,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(34.dp)
                            .testTag("player_seek_bar")
                    )

                    // Main Transport + Feature Logo Strip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Left: Audio & Subtitle logo
                        PlayerDockIcon(
                            icon = Icons.Outlined.Subtitles,
                            label = "Audio/Sub",
                            active = uiState.audioDelayMs != 0L || uiState.subtitleDelayMs != 0L || uiState.activePopup == PlayerPopup.AUDIO_SUBTITLE,
                            onClick = { onOpenPopup(PlayerPopup.AUDIO_SUBTITLE) },
                            tag = "audio_subtitle_button"
                        )

                        // Prev / Play-Pause / Next
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            IconButton(
                                onClick = onPrev,
                                enabled = uiState.hasPrev || uiState.positionMs > 4_000L,
                                modifier = Modifier.testTag("prev_video_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipPrevious,
                                    contentDescription = "Previous",
                                    tint = if (uiState.hasPrev || uiState.positionMs > 4_000L) Color.White else Color.White.copy(alpha = 0.35f),
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                            Surface(
                                onClick = onTogglePlayPause,
                                shape = CircleShape,
                                color = Color.White,
                                modifier = Modifier
                                    .size(54.dp)
                                    .testTag("play_pause_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (uiState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = if (uiState.isPlaying) "Pause" else "Play",
                                        tint = Color.Black,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                            }
                            IconButton(
                                onClick = onNext,
                                enabled = uiState.hasNext,
                                modifier = Modifier.testTag("next_video_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipNext,
                                    contentDescription = "Next",
                                    tint = if (uiState.hasNext) Color.White else Color.White.copy(alpha = 0.35f),
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }

                        // Right: Aspect Ratio logo (Tap = cycle next, Hold = glassy selector popup)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .height(48.dp)
                                .widthIn(min = 56.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .combinedClickable(
                                    onClick = onCycleAspectRatio,
                                    onLongClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onOpenPopup(PlayerPopup.ASPECT_RATIO)
                                    }
                                )
                                .padding(horizontal = 8.dp)
                                .testTag("aspect_ratio_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AspectRatio,
                                contentDescription = "Aspect ratio (tap to cycle, hold for menu)",
                                tint = if (uiState.aspectRatioMode != AspectRatioMode.DEFAULT) CinemaRed else Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = uiState.aspectRatioMode.shortLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (uiState.aspectRatioMode != AspectRatioMode.DEFAULT) CinemaRed else Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }

                    // Secondary customizable logo strip below video + fixed Menu button
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            uiState.controlLayout.bottomBar.forEach { action ->
                                when (action) {
                                    PlayerControlAction.ROTATE_LOCK -> {
                                        AutoRotateLockDockIcon(
                                            locked = uiState.isAutoRotateLocked,
                                            onClick = { dispatchControlAction(action) },
                                            tag = "auto_rotate_lock_button"
                                        )
                                    }
                                    else -> {
                                        val label = when (action) {
                                            PlayerControlAction.ORIENTATION_FLIP -> if (isCurrentlyLandscape) "Vertical" else "Horizontal"
                                            PlayerControlAction.MUTE -> if (uiState.isMuted) "Muted" else "Sound"
                                            PlayerControlAction.DECODER -> "${uiState.decoderMode.badge} Dec"
                                            PlayerControlAction.ASPECT_RATIO -> uiState.aspectRatioMode.shortLabel
                                            else -> action.shortLabel
                                        }
                                        val active = when (action) {
                                            PlayerControlAction.ORIENTATION_FLIP -> uiState.orientationOption != OrientationOption.AUTO
                                            PlayerControlAction.EQUALIZER -> uiState.equalizerState.isEnabled || uiState.activePopup == PlayerPopup.EQUALIZER
                                            PlayerControlAction.ENHANCER -> uiState.enhancerSettings.isActive || uiState.activePopup == PlayerPopup.ENHANCER
                                            PlayerControlAction.MUTE -> uiState.isMuted
                                            PlayerControlAction.DECODER -> uiState.decoderMode.badge == "SW"
                                            PlayerControlAction.AUDIO_SUBTITLE -> uiState.audioDelayMs != 0L || uiState.subtitleDelayMs != 0L
                                            PlayerControlAction.ASPECT_RATIO -> uiState.aspectRatioMode != AspectRatioMode.DEFAULT
                                            else -> false
                                        }
                                        val icon = when (action) {
                                            PlayerControlAction.ORIENTATION_FLIP -> if (isCurrentlyLandscape) Icons.Outlined.StayCurrentPortrait else Icons.Outlined.StayCurrentLandscape
                                            PlayerControlAction.MUTE -> if (uiState.isMuted) Icons.AutoMirrored.Outlined.VolumeOff else Icons.AutoMirrored.Outlined.VolumeUp
                                            else -> iconForControlAction(action)
                                        }
                                        val tag = when (action) {
                                            PlayerControlAction.ORIENTATION_FLIP -> "orientation_flip_button"
                                            PlayerControlAction.EQUALIZER -> "equalizer_button"
                                            else -> "bottom_action_${action.name.lowercase()}"
                                        }
                                        PlayerDockIcon(
                                            icon = icon,
                                            label = label,
                                            active = active,
                                            onClick = { dispatchControlAction(action) },
                                            tag = tag
                                        )
                                    }
                                }
                            }
                        }
                        PlayerDockIcon(
                            icon = Icons.Outlined.MoreHoriz,
                            label = "Menu",
                            active = uiState.enhancerSettings.isActive || uiState.activePopup == PlayerPopup.MORE_TOOLS || uiState.activePopup == PlayerPopup.CUSTOMIZE,
                            onClick = { onOpenPopup(PlayerPopup.MORE_TOOLS) },
                            tag = "bottom_menu_button"
                        )
                    }
                }
            }
        }

        // Glassy HUD Toast (e.g. Aspect Ratio name, HW/SW switch, Sleep timer, Loop set)
        AnimatedVisibility(
            visible = uiState.hudToast != null && !uiState.isHoldingSpeed && !uiState.isInPipMode,
            enter = fadeIn(tween(120)) + scaleIn(initialScale = 0.92f),
            exit = fadeOut(tween(180)) + scaleOut(targetScale = 0.92f),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 66.dp)
        ) {
            GlassSurface(
                forceDark = true,
                shape = RoundedCornerShape(50)
            ) {
                Text(
                    text = uiState.hudToast.orEmpty(),
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp)
                )
            }
        }

        // Screenshot thumbnail confirmation preview
        AnimatedVisibility(
            visible = uiState.showScreenshotBadge && uiState.lastScreenshotBitmap != null && !uiState.isInPipMode,
            enter = fadeIn(tween(150)) + scaleIn(initialScale = 0.85f),
            exit = fadeOut(tween(220)) + scaleOut(targetScale = 0.9f),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = if (uiState.isControlsVisible) 186.dp else 32.dp)
        ) {
            GlassSurface(
                forceDark = true,
                strong = true,
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    uiState.lastScreenshotBitmap?.let { bmp ->
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Saved screenshot preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .width(116.dp)
                                .height(68.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text("Saved", style = MaterialTheme.typography.labelSmall, color = CinemaRed)
                }
            }
        }

        // Glassy Modal Popups Layer
        if (uiState.activePopup != PlayerPopup.NONE && !uiState.isInPipMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.36f))
                    .pointerInput(Unit) {
                        detectTapGestures(onTap = { onClosePopup() })
                    },
                contentAlignment = Alignment.Center
            ) {
                // Stop clicks inside popups from dismissing backdrop
                Box(
                    modifier = Modifier.pointerInput(Unit) {
                        detectTapGestures(onTap = {})
                    }
                ) {
                    when (uiState.activePopup) {
                        PlayerPopup.ASPECT_RATIO -> AspectRatioPopup(
                            selectedMode = uiState.aspectRatioMode,
                            onSelect = onSelectAspectRatio,
                            onDismiss = onClosePopup
                        )
                        PlayerPopup.AUDIO_SUBTITLE -> AudioSubtitlePopup(
                            uiState = uiState,
                            onSelectAudio = onSelectAudioTrack,
                            onSelectSubtitle = onSelectSubtitleTrack,
                            onLoadExternalSubtitle = onLoadExternalSubtitle,
                            onAudioDelayChange = onAudioDelayChange,
                            onSubtitleDelayChange = onSubtitleDelayChange,
                            onSubtitleStyleChange = onSubtitleStyleChange,
                            onDismiss = onClosePopup
                        )
                        PlayerPopup.EQUALIZER -> EqualizerPopup(
                            state = uiState.equalizerState,
                            onToggleEnabled = onToggleEq,
                            onPresetSelected = onEqPreset,
                            onBandChanged = onEqBand,
                            onBassChanged = onEqBass,
                            onVirtualizerChanged = onEqVirt,
                            onDismiss = onClosePopup
                        )
                        PlayerPopup.ENHANCER -> VideoEnhancerPopup(
                            settings = uiState.enhancerSettings,
                            onToggleEnabled = onToggleEnhancer,
                            onPresetSelected = onEnhancerPreset,
                            onSettingsChange = onEnhancerChange,
                            onDismiss = onClosePopup
                        )
                        PlayerPopup.DECODER -> DecoderSelectorPopup(
                            selectedMode = uiState.decoderMode,
                            onSelect = onSelectDecoderMode,
                            onDismiss = onClosePopup
                        )
                        PlayerPopup.MORE_TOOLS -> MoreToolsPopup(
                            uiState = uiState,
                            isCurrentlyLandscape = isCurrentlyLandscape,
                            onSetLoopA = onSetLoopA,
                            onSetLoopB = onSetLoopB,
                            onClearLoop = onClearLoop,
                            onSelectSleepTimer = onSleepTimer,
                            onControlActionClick = dispatchControlAction,
                            onCustomizeControls = { onOpenPopup(PlayerPopup.CUSTOMIZE) },
                            onDismiss = onClosePopup
                        )
                        PlayerPopup.CUSTOMIZE -> CustomizeControlsDialog(
                            layout = uiState.controlLayout,
                            forceDark = true,
                            onMoveAction = onMoveControlAction,
                            onShiftAction = onShiftControlAction,
                            onResetDefault = onResetControlLayout,
                            onDismiss = onClosePopup
                        )
                        PlayerPopup.QUEUE -> QueuePopup(
                            queue = uiState.queue,
                            currentIndex = uiState.currentIndex,
                            onSelectIndex = {
                                onSelectQueueIndex(it)
                                onClosePopup()
                            },
                            onDismiss = onClosePopup
                        )
                        PlayerPopup.NONE -> Unit
                    }
                }
            }
        }
    }
}

@Composable
private fun AutoRotateLockDockIcon(
    locked: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    val accent = MaterialTheme.colorScheme.secondary
    Surface(
        onClick = onClick,
        color = Color.Transparent,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .height(48.dp)
            .widthIn(min = 56.dp)
            .testTag(tag)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 8.dp)
        ) {
            Box(
                modifier = Modifier.size(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.ScreenRotation,
                    contentDescription = if (locked) "Auto-rotate locked" else "Auto-rotate unlocked",
                    tint = if (locked) accent else Color.White,
                    modifier = Modifier.size(22.dp)
                )
                if (locked) {
                    Box(
                        modifier = Modifier
                            .size(13.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.88f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(9.dp)
                        )
                    }
                }
            }
            Text(
                text = if (locked) "Locked" else "Auto Rot",
                style = MaterialTheme.typography.labelSmall,
                color = if (locked) accent else Color.White.copy(alpha = 0.8f),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun PlayerDockIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    val accent = MaterialTheme.colorScheme.secondary
    Surface(
        onClick = onClick,
        color = Color.Transparent,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .height(48.dp)
            .widthIn(min = 54.dp)
            .testTag(tag)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) accent else Color.White,
                modifier = Modifier.size(21.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (active) accent else Color.White.copy(alpha = 0.8f),
                maxLines = 1
            )
        }
    }
}

/**
 * Custom crisp red seek bar with buffered track, draggable thumb, and red A-B repeat marker pins.
 */
@Composable
private fun RedCinemaSeekBar(
    positionMs: Long,
    bufferedMs: Long,
    durationMs: Long,
    loopStartMs: Long?,
    loopEndMs: Long?,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    val playedFraction = if (dragging) {
        dragFraction
    } else if (durationMs > 0L) {
        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val bufferedFraction = if (durationMs > 0L) {
        (bufferedMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val accentColor = MaterialTheme.colorScheme.secondary
    Box(
        modifier = modifier
            .pointerInput(durationMs) {
                detectTapGestures { offset ->
                    if (durationMs > 0L) {
                        val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        onSeek((frac * durationMs).toLong())
                    }
                }
            }
            .pointerInput(durationMs) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        dragging = true
                        dragFraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        dragFraction = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                    },
                    onDragEnd = {
                        if (durationMs > 0L) {
                            onSeek((dragFraction * durationMs).toLong())
                        }
                        dragging = false
                    },
                    onDragCancel = { dragging = false }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp)
        ) {
            val trackHeight = 4.dp.toPx()
            val centerY = size.height / 2f
            val trackTop = centerY - trackHeight / 2f
            val radius = CornerRadius(trackHeight / 2f, trackHeight / 2f)

            // Base inactive track
            drawRoundRect(
                color = Color.White.copy(alpha = 0.25f),
                topLeft = Offset(0f, trackTop),
                size = Size(size.width, trackHeight),
                cornerRadius = radius
            )

            // Buffered track
            if (bufferedFraction > 0f) {
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.45f),
                    topLeft = Offset(0f, trackTop),
                    size = Size(size.width * bufferedFraction, trackHeight),
                    cornerRadius = radius
                )
            }

            // A-B Repeat highlighted segment
            if (durationMs > 0L && loopStartMs != null && loopEndMs != null && loopEndMs > loopStartMs) {
                val aX = (loopStartMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) * size.width
                val bX = (loopEndMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) * size.width
                drawRect(
                    color = accentColor.copy(alpha = 0.55f),
                    topLeft = Offset(aX, trackTop - 2.dp.toPx()),
                    size = Size((bX - aX).coerceAtLeast(2f), trackHeight + 4.dp.toPx())
                )
            }

            // Active signature accent played track
            drawRoundRect(
                color = accentColor,
                topLeft = Offset(0f, trackTop),
                size = Size(size.width * playedFraction, trackHeight),
                cornerRadius = radius
            )

            // Red A / B marker flags
            if (durationMs > 0L) {
                loopStartMs?.let { a ->
                    val ax = (a.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) * size.width
                    drawLine(
                        color = Color.White,
                        start = Offset(ax, trackTop - 5.dp.toPx()),
                        end = Offset(ax, trackTop + trackHeight + 5.dp.toPx()),
                        strokeWidth = 2.dp.toPx()
                    )
                }
                loopEndMs?.let { b ->
                    val bx = (b.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) * size.width
                    drawLine(
                        color = Color.White,
                        start = Offset(bx, trackTop - 5.dp.toPx()),
                        end = Offset(bx, trackTop + trackHeight + 5.dp.toPx()),
                        strokeWidth = 2.dp.toPx()
                    )
                }
            }

            // Red seek thumb
            val thumbRadius = if (dragging) 9.dp.toPx() else 7.dp.toPx()
            val thumbX = (size.width * playedFraction).coerceIn(thumbRadius, (size.width - thumbRadius).coerceAtLeast(thumbRadius))
            drawCircle(
                color = Color.White.copy(alpha = 0.28f),
                radius = thumbRadius + 3.dp.toPx(),
                center = Offset(thumbX, centerY)
            )
            drawCircle(
                color = accentColor,
                radius = thumbRadius,
                center = Offset(thumbX, centerY)
            )
        }
    }
}
