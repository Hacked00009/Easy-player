package com.example

import android.Manifest
import android.app.PictureInPictureParams
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.library.LibraryScreen
import com.example.ui.library.LibraryViewModel
import com.example.ui.player.PlayerScreen
import com.example.ui.player.PlayerViewModel
import com.example.ui.settings.SettingsScreen
import com.example.ui.theme.EasyPlayerTheme

class MainActivity : ComponentActivity() {

    private val libraryViewModel: LibraryViewModel by viewModels()
    private val playerViewModel: PlayerViewModel by viewModels()

    private var pendingExternalUri: Uri? by mutableStateOf(null)
    private var isInPlayerRoute: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        setContent {
            val libState by libraryViewModel.uiState.collectAsStateWithLifecycle()
            val prefs by libraryViewModel.preferencesFlow.collectAsStateWithLifecycle()
            val playerState by playerViewModel.uiState.collectAsStateWithLifecycle()
            val exoPlayer by playerViewModel.activePlayer.collectAsStateWithLifecycle()
            var showingPlayer by rememberSaveable { mutableStateOf(false) }
            var showingSettings by rememberSaveable { mutableStateOf(false) }

            isInPlayerRoute = showingPlayer

            val mediaPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Manifest.permission.READ_MEDIA_VIDEO
            } else {
                Manifest.permission.READ_EXTERNAL_STORAGE
            }

            val permissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission(),
                onResult = { granted ->
                    libraryViewModel.onPermissionResult(granted)
                }
            )

            val videoFilePicker = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument(),
                onResult = { uri ->
                    if (uri != null) {
                        runCatching {
                            contentResolver.takePersistableUriPermission(
                                uri,
                                Intent.FLAG_GRANT_READ_URI_PERMISSION
                            )
                        }
                        libraryViewModel.addPickedFile(uri) { item, queue ->
                            playerViewModel.openVideo(item, queue)
                            showingPlayer = true
                        }
                    }
                }
            )

            val folderPicker = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocumentTree(),
                onResult = { treeUri ->
                    if (treeUri != null) {
                        runCatching {
                            contentResolver.takePersistableUriPermission(
                                treeUri,
                                Intent.FLAG_GRANT_READ_URI_PERMISSION
                            )
                        }
                        libraryViewModel.addPickedFolder(treeUri)
                    }
                }
            )

            val externalSubtitlePicker = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument(),
                onResult = { subUri ->
                    if (subUri != null) {
                        runCatching {
                            contentResolver.takePersistableUriPermission(
                                subUri,
                                Intent.FLAG_GRANT_READ_URI_PERMISSION
                            )
                        }
                        playerViewModel.loadExternalSubtitle(subUri)
                    }
                }
            )

            // Auto-check permission on first launch
            LaunchedEffect(Unit) {
                val alreadyGranted = ContextCompat.checkSelfPermission(
                    this@MainActivity,
                    mediaPermission
                ) == PackageManager.PERMISSION_GRANTED
                if (alreadyGranted) {
                    libraryViewModel.onPermissionResult(true)
                }
            }

            // Open videos launched via system file manager VIEW intent
            LaunchedEffect(pendingExternalUri) {
                val uri = pendingExternalUri ?: return@LaunchedEffect
                pendingExternalUri = null
                libraryViewModel.addPickedFile(uri) { item, queue ->
                    playerViewModel.openVideo(item, queue)
                    showingPlayer = true
                }
            }

            EasyPlayerTheme(
                themeMode = libState.themeMode,
                accentOption = prefs.accentColor,
                forceDarkSystemBars = showingPlayer
            ) {
                if (showingPlayer) {
                    PlayerScreen(
                        uiState = playerState,
                        exoPlayer = exoPlayer,
                        onBack = {
                            playerViewModel.pauseForBackground()
                            showingPlayer = false
                        },
                        onTogglePlayPause = playerViewModel::togglePlayPause,
                        onPrev = playerViewModel::playPrevious,
                        onNext = playerViewModel::playNext,
                        onSeekTo = playerViewModel::seekTo,
                        onSeekBy = playerViewModel::seekBy,
                        onSingleTap = playerViewModel::toggleControlsVisibility,
                        onBeginHoldSpeed = playerViewModel::beginHoldSpeed,
                        onUpdateHoldSpeed = playerViewModel::updateHoldSpeed,
                        onEndHoldSpeed = playerViewModel::endHoldSpeed,
                        onUnlockSpeed = playerViewModel::unlockSpeed,
                        onLockScreen = playerViewModel::lockScreen,
                        onUnlockScreen = playerViewModel::unlockScreen,
                        onCycleAspectRatio = playerViewModel::cycleAspectRatio,
                        onSelectAspectRatio = playerViewModel::selectAspectRatio,
                        onToggleDecoder = playerViewModel::toggleDecoderMode,
                        onSelectDecoderMode = playerViewModel::selectDecoderMode,
                        onOpenPopup = playerViewModel::openPopup,
                        onClosePopup = playerViewModel::closePopup,
                        onSelectAudioTrack = playerViewModel::selectAudioTrack,
                        onSelectSubtitleTrack = playerViewModel::selectSubtitleTrack,
                        onLoadExternalSubtitle = {
                            externalSubtitlePicker.launch(
                                arrayOf(
                                    "application/x-subrip",
                                    "text/vtt",
                                    "application/ttml+xml",
                                    "text/plain",
                                    "*/*"
                                )
                            )
                        },
                        onAudioDelayChange = playerViewModel::setAudioDelayMs,
                        onSubtitleDelayChange = playerViewModel::setSubtitleDelayMs,
                        onSubtitleStyleChange = playerViewModel::updateSubtitleStyle,
                        onToggleEq = playerViewModel::toggleEqualizer,
                        onEqPreset = playerViewModel::applyEqPreset,
                        onEqBand = playerViewModel::setEqBand,
                        onEqBass = playerViewModel::setBassBoost,
                        onEqVirt = playerViewModel::setVirtualizer,
                        onToggleEnhancer = playerViewModel::toggleEnhancer,
                        onEnhancerPreset = playerViewModel::applyEnhancerPreset,
                        onEnhancerChange = playerViewModel::updateEnhancer,
                        onSetLoopA = playerViewModel::setLoopPointA,
                        onSetLoopB = playerViewModel::setLoopPointB,
                        onClearLoop = playerViewModel::clearLoop,
                        onSleepTimer = playerViewModel::setSleepTimer,
                        onScreenshotCaptured = playerViewModel::onScreenshotCaptured,
                        onScreenshotFailed = { playerViewModel.showToast("Could not capture frame") },
                        onCycleOrientation = playerViewModel::cycleOrientation,
                        onToggleAutoRotateLock = playerViewModel::toggleAutoRotateLock,
                        onToggleHorizontalVertical = playerViewModel::toggleHorizontalVertical,
                        onToggleMute = playerViewModel::toggleMute,
                        onSelectQueueIndex = playerViewModel::playQueueIndex,
                        onEnterPip = { enterEasyPip() },
                        onMoveControlAction = playerViewModel::moveControlAction,
                        onShiftControlAction = playerViewModel::shiftControlAction,
                        onResetControlLayout = playerViewModel::resetControlLayout
                    )
                } else if (showingSettings) {
                    SettingsScreen(
                        preferences = prefs,
                        onBack = { showingSettings = false },
                        onThemeChange = libraryViewModel::setThemeMode,
                        onAccentColorChange = libraryViewModel::setAccentColor,
                        onDefaultDecoderChange = libraryViewModel::setDefaultDecoder,
                        onAutoHideTimeoutChange = libraryViewModel::setAutoHideTimeoutMs,
                        onDoubleTapSeekChange = libraryViewModel::setDoubleTapSeekSec,
                        onShowHiddenChange = libraryViewModel::setShowHiddenMedia,
                        onSubtitleStyleChange = libraryViewModel::setSubtitleStyle,
                        onRescanVideos = {
                            val granted = ContextCompat.checkSelfPermission(
                                this@MainActivity,
                                mediaPermission
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                libraryViewModel.onPermissionResult(true)
                            } else {
                                permissionLauncher.launch(mediaPermission)
                            }
                        },
                        onBrowseFolder = {
                            folderPicker.launch(null)
                        },
                        onMoveControlAction = libraryViewModel::moveControlAction,
                        onShiftControlAction = libraryViewModel::shiftControlAction,
                        onResetControlLayout = libraryViewModel::resetControlLayout
                    )
                } else {
                    LibraryScreen(
                        uiState = libState,
                        onPlayVideo = { video, queue ->
                            playerViewModel.openVideo(video, queue)
                            showingPlayer = true
                        },
                        onRequestScanPermission = {
                            val granted = ContextCompat.checkSelfPermission(
                                this@MainActivity,
                                mediaPermission
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                libraryViewModel.onPermissionResult(true)
                            } else {
                                permissionLauncher.launch(mediaPermission)
                            }
                        },
                        onRefresh = libraryViewModel::refreshLibrary,
                        onOpenVideoPicker = {
                            videoFilePicker.launch(arrayOf("video/*"))
                        },
                        onOpenFolderPicker = {
                            folderPicker.launch(null)
                        },
                        onSelectTab = libraryViewModel::selectTab,
                        onOpenFolder = libraryViewModel::openFolder,
                        onBackFromFolder = libraryViewModel::clearFolderSelection,
                        onToggleSearch = libraryViewModel::toggleSearch,
                        onSearchQueryChange = libraryViewModel::updateSearchQuery,
                        onSortChange = libraryViewModel::setSortOption,
                        onCycleTheme = libraryViewModel::cycleThemeMode,
                        onOpenSettings = { showingSettings = true },
                        onDismissBanner = libraryViewModel::dismissBanner
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            pendingExternalUri = intent.data
        }
    }

    private fun enterEasyPip() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val st = playerViewModel.uiState.value
            val ratio = if (st.videoWidth > 0 && st.videoHeight > 0) {
                val r = st.videoWidth.toFloat() / st.videoHeight.toFloat()
                Rational(
                    (r.coerceIn(0.42f, 2.38f) * 100).toInt(),
                    100
                )
            } else {
                Rational(16, 9)
            }
            val params = PictureInPictureParams.Builder()
                .setAspectRatio(ratio)
                .build()
            runCatching { enterPictureInPictureMode(params) }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (isInPlayerRoute && playerViewModel.uiState.value.isPlaying) {
            enterEasyPip()
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        playerViewModel.setInPipMode(isInPictureInPictureMode)
    }

    override fun onStop() {
        super.onStop()
        if (!isInPictureInPictureMode) {
            playerViewModel.saveHistory()
        }
    }
}
