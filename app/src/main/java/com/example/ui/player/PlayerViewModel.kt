package com.example.ui.player

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.annotation.OptIn
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.example.data.AspectRatioMode
import com.example.data.DecoderMode
import com.example.data.EnhancerPreset
import com.example.data.EnhancerSettings
import com.example.data.EqualizerPreset
import com.example.data.EqualizerState
import com.example.data.FormatUtils
import com.example.data.OrientationOption
import com.example.data.PlayerPopup
import com.example.data.SleepTimerOption
import com.example.data.SubtitleStyle
import com.example.data.TrackOption
import com.example.data.VideoItem
import com.example.data.db.EasyPlayerDatabase
import com.example.data.db.EqualizerPresetEntity
import com.example.data.db.VideoHistoryEntity
import com.example.data.media.MediaRepository
import com.example.data.prefs.PreferencesRepository
import com.example.player.EasyPlayerEngine
import com.example.player.SubtitleSyncParser
import com.example.player.TimedSubtitleCue
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PlayerUiState(
    val currentVideo: VideoItem? = null,
    val queue: List<VideoItem> = emptyList(),
    val currentIndex: Int = 0,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val bufferedMs: Long = 0L,
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
    val isMuted: Boolean = false,
    val decoderMode: DecoderMode = DecoderMode.HW,
    val aspectRatioMode: AspectRatioMode = AspectRatioMode.DEFAULT,
    val playbackSpeed: Float = 1.0f,
    val speedBeforeHold: Float = 1.0f,
    val isHoldingSpeed: Boolean = false,
    val isSpeedLocked: Boolean = false,
    val showSpeedLockPill: Boolean = false,
    val lockedSpeedValue: Float = 1.0f,
    val speedLockArmProgress: Float = 0f, // 0f..1f as user drags down while holding
    val isControlsVisible: Boolean = true,
    val isScreenLocked: Boolean = false,
    val showUnlockScreenButton: Boolean = false,
    val activePopup: PlayerPopup = PlayerPopup.NONE,
    val audioTracks: List<TrackOption> = emptyList(),
    val subtitleTracks: List<TrackOption> = emptyList(),
    val subtitlesEnabled: Boolean = true,
    val externalSubtitleUri: String? = null,
    val externalSubtitleName: String? = null,
    val audioDelayMs: Long = 0L,
    val subtitleDelayMs: Long = 0L,
    val activeSubtitleText: String = "",
    val subtitleStyle: SubtitleStyle = SubtitleStyle(),
    val equalizerState: EqualizerState = EqualizerState(),
    val enhancerSettings: EnhancerSettings = EnhancerSettings(),
    val loopStartMs: Long? = null,
    val loopEndMs: Long? = null,
    val sleepTimerOption: SleepTimerOption = SleepTimerOption.OFF,
    val sleepRemainingSec: Long? = null,
    val orientationOption: OrientationOption = OrientationOption.AUTO,
    val isAutoRotateLocked: Boolean = false,
    val doubleTapSeekSec: Int = 10,
    val controlLayout: com.example.data.PlayerControlLayout = com.example.data.PlayerControlLayout.Default,
    val isCustomizingLayout: Boolean = false,
    val initialVideoIsLandscape: Boolean? = null,
    val isInPipMode: Boolean = false,
    val hudToast: String? = null,
    val errorMessage: String? = null,
    val lastScreenshotBitmap: Bitmap? = null,
    val showScreenshotBadge: Boolean = false
) {
    val hasPrev: Boolean get() = currentIndex > 0
    val hasNext: Boolean get() = currentIndex < queue.lastIndex
    val hasLoop: Boolean get() = loopStartMs != null && loopEndMs != null && loopEndMs > loopStartMs
}

@OptIn(UnstableApi::class)
class PlayerViewModel(application: Application) : AndroidViewModel(application) {

    private val engine = EasyPlayerEngine(application)
    private val historyDao = EasyPlayerDatabase.getInstance(application).videoHistoryDao()
    private val eqDao = EasyPlayerDatabase.getInstance(application).equalizerPresetDao()
    private val prefsRepo = PreferencesRepository(application)
    private val mediaRepo = MediaRepository(application)

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    private val _activePlayer = MutableStateFlow<ExoPlayer?>(null)
    val activePlayer: StateFlow<ExoPlayer?> = _activePlayer.asStateFlow()

    private var autoHideJob: Job? = null
    private var unlockHintHideJob: Job? = null
    private var speedLockPillHideJob: Job? = null
    private var hudToastJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var screenshotHideJob: Job? = null
    private var tickerJob: Job? = null
    private var lastSaveTimeMs: Long = 0L
    private var autoHideTimeoutMs: Long = 3500L
    private var autoSwFallbackTriedForCurrent: Boolean = false

    private var parsedExternalCues: List<TimedSubtitleCue> = emptyList()
    private val delayedEmbeddedCues = ArrayDeque<Pair<Long, String>>()
    private var lastRawEmbeddedCueText: String = ""

    private val playerListener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            val exo = engine.player
            val isBuf = playbackState == Player.STATE_BUFFERING
            val isEnded = playbackState == Player.STATE_ENDED

            _uiState.update {
                it.copy(
                    isBuffering = isBuf,
                    isPlaying = exo.isPlaying,
                    durationMs = exo.duration.coerceAtLeast(0L)
                )
            }

            if (playbackState == Player.STATE_READY) {
                refreshTracks()
                attachEqualizerSession()
            }

            if (isEnded) {
                val st = _uiState.value
                saveHistory(forceCompleted = true)
                if (st.sleepTimerOption == SleepTimerOption.END_OF_VIDEO) {
                    exo.playWhenReady = false
                    _uiState.update {
                        it.copy(
                            sleepTimerOption = SleepTimerOption.OFF,
                            sleepRemainingSec = null,
                            isControlsVisible = true
                        )
                    }
                    showToast("Sleep timer paused playback")
                } else if (st.hasNext) {
                    playNext()
                } else {
                    _uiState.update { it.copy(isControlsVisible = true) }
                }
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _uiState.update { it.copy(isPlaying = isPlaying) }
            if (isPlaying) {
                scheduleAutoHide()
            } else {
                autoHideJob?.cancel()
                saveHistory()
            }
        }

        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            attachEqualizerSession(audioSessionId)
        }

        override fun onTracksChanged(tracks: Tracks) {
            refreshTracks()
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            if (videoSize.width > 0 && videoSize.height > 0) {
                val isLandscapeVideo = videoSize.width >= videoSize.height
                _uiState.update {
                    it.copy(
                        videoWidth = videoSize.width,
                        videoHeight = videoSize.height,
                        initialVideoIsLandscape = it.initialVideoIsLandscape ?: isLandscapeVideo
                    )
                }
            }
        }

        override fun onCues(cueGroup: CueGroup) {
            // If we have parsed external cues for precise bidirectional sync, use them instead
            if (parsedExternalCues.isNotEmpty()) return

            val text = cueGroup.cues.mapNotNull { it.text?.toString()?.trim() }
                .filter { it.isNotEmpty() }
                .joinToString("\n")
            lastRawEmbeddedCueText = text

            val delayMs = _uiState.value.subtitleDelayMs
            if (delayMs > 0L) {
                val displayAt = engine.player.currentPosition + delayMs
                delayedEmbeddedCues.addLast(displayAt to text)
            } else {
                _uiState.update { it.copy(activeSubtitleText = if (it.subtitlesEnabled) text else "") }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            val st = _uiState.value
            val isDecoderIssue = error.errorCode == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED ||
                error.errorCode == PlaybackException.ERROR_CODE_DECODING_FAILED ||
                error.errorCode == PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED
            if (isDecoderIssue && st.decoderMode == DecoderMode.HW && !autoSwFallbackTriedForCurrent && st.currentVideo != null) {
                autoSwFallbackTriedForCurrent = true
                selectDecoderMode(DecoderMode.SW)
                showToast("Switched to SW decoder for compatibility")
                return
            }
            val message = engine.formatFriendlyError(error)
            _uiState.update {
                it.copy(
                    errorMessage = message,
                    isBuffering = false,
                    isPlaying = false,
                    isControlsVisible = true
                )
            }
        }
    }

    init {
        viewModelScope.launch {
            prefsRepo.preferencesFlow.collect { prefs ->
                autoHideTimeoutMs = prefs.autoHideTimeoutMs
                _uiState.update {
                    it.copy(
                        subtitleStyle = prefs.subtitleStyle,
                        doubleTapSeekSec = prefs.doubleTapSeekSec,
                        controlLayout = prefs.controlLayout
                    )
                }
            }
        }
        startTicker()
    }

    fun openVideo(
        video: VideoItem,
        queue: List<VideoItem>,
        startInCustomizeMode: Boolean = false
    ) {
        val safeQueue = if (queue.isEmpty()) listOf(video) else queue
        val idx = safeQueue.indexOfFirst { it.uriString == video.uriString }.coerceAtLeast(0)

        viewModelScope.launch {
            val prefs = prefsRepo.preferencesFlow.first()
            val history = historyDao.getByUri(video.uriString)
            val savedPos = if (history != null && !history.isCompleted && history.positionMs > 1_500L) {
                history.positionMs
            } else 0L
            val savedRatio = history?.lastAspectRatio?.let { name ->
                runCatching { AspectRatioMode.valueOf(name) }.getOrNull()
            } ?: AspectRatioMode.DEFAULT
            val savedAudioDelay = history?.audioDelayMs ?: 0L
            val savedSubDelay = history?.subtitleDelayMs ?: 0L
            val savedExtSub = history?.externalSubtitleUri

            parsedExternalCues = if (!savedExtSub.isNullOrBlank()) {
                SubtitleSyncParser.parseFromUri(getApplication(), Uri.parse(savedExtSub))
            } else emptyList()

            engine.setAudioDelayMs(savedAudioDelay)

            val exo = engine.player
            exo.removeListener(playerListener)
            exo.addListener(playerListener)
            _activePlayer.value = exo

            val savedExtSubName = savedExtSub?.let { mediaRepo.resolveDisplayName(Uri.parse(it)) }
            val savedExtSubLang = savedExtSubName?.let { EasyPlayerEngine.guessLanguageFromFilename(it) }

            val defaultMode = prefs.defaultDecoder
            autoSwFallbackTriedForCurrent = false
            val knownIsLandscape = if (video.width > 0 && video.height > 0) video.width >= video.height else null
            _uiState.update {
                it.copy(
                    currentVideo = video,
                    queue = safeQueue,
                    currentIndex = idx,
                    positionMs = savedPos,
                    durationMs = video.durationMs,
                    decoderMode = defaultMode,
                    aspectRatioMode = savedRatio,
                    audioDelayMs = savedAudioDelay,
                    subtitleDelayMs = savedSubDelay,
                    externalSubtitleUri = savedExtSub,
                    externalSubtitleName = savedExtSubName,
                    playbackSpeed = 1.0f,
                    isSpeedLocked = false,
                    isHoldingSpeed = false,
                    loopStartMs = null,
                    loopEndMs = null,
                    isControlsVisible = true,
                    isScreenLocked = false,
                    isCustomizingLayout = startInCustomizeMode,
                    initialVideoIsLandscape = knownIsLandscape,
                    activePopup = PlayerPopup.NONE,
                    errorMessage = null,
                    activeSubtitleText = ""
                )
            }

            if (engine.decoderMode != defaultMode) {
                val rebuilt = engine.switchDecoder(
                    newMode = defaultMode,
                    uriString = video.uriString,
                    title = video.title,
                    externalSubtitleUri = savedExtSub,
                    currentSpeed = 1.0f,
                    listener = playerListener
                )
                _activePlayer.value = rebuilt
            } else {
                engine.prepareMedia(
                    uriString = video.uriString,
                    title = video.title,
                    startPositionMs = savedPos,
                    externalSubtitleUri = savedExtSub,
                    externalSubtitleLabel = savedExtSubName,
                    externalSubtitleLanguage = savedExtSubLang,
                    autoPlay = true,
                    playbackSpeed = 1.0f
                )
            }

            if (savedPos > 1_500L && !startInCustomizeMode) {
                showToast("Resumed at ${FormatUtils.formatDuration(savedPos)}")
            }
            if (startInCustomizeMode) {
                autoHideJob?.cancel()
            } else {
                scheduleAutoHide()
            }
        }
    }

    fun playNext() {
        val st = _uiState.value
        if (st.hasNext) {
            saveHistory()
            openVideo(st.queue[st.currentIndex + 1], st.queue)
        }
    }

    fun playPrevious() {
        val st = _uiState.value
        if (st.positionMs > 4_000L) {
            seekTo(0L)
        } else if (st.hasPrev) {
            saveHistory()
            openVideo(st.queue[st.currentIndex - 1], st.queue)
        }
    }

    fun playQueueIndex(index: Int) {
        val st = _uiState.value
        val item = st.queue.getOrNull(index) ?: return
        saveHistory()
        openVideo(item, st.queue)
    }

    fun togglePlayPause() {
        val exo = engine.player
        if (exo.isPlaying) {
            exo.pause()
        } else {
            if (exo.playbackState == Player.STATE_ENDED) exo.seekTo(0L)
            exo.play()
        }
        onUserInteraction()
    }

    fun seekTo(positionMs: Long, wakeControls: Boolean = true) {
        val dur = _uiState.value.durationMs
        val target = if (dur > 0L) positionMs.coerceIn(0L, dur) else positionMs.coerceAtLeast(0L)
        engine.player.seekTo(target)
        delayedEmbeddedCues.clear()
        _uiState.update { it.copy(positionMs = target) }
        if (wakeControls) {
            onUserInteraction()
        }
    }

    fun seekBy(deltaMs: Long, wakeControls: Boolean = true) {
        val current = engine.player.currentPosition
        seekTo(current + deltaMs, wakeControls = wakeControls)
    }

    fun toggleMute() {
        val nextMute = !_uiState.value.isMuted
        engine.player.volume = if (nextMute) 0f else 1f
        _uiState.update { it.copy(isMuted = nextMute) }
        showToast(if (nextMute) "Audio muted" else "Audio unmuted")
        onUserInteraction()
    }

    // ---- HW / SW Decoder Switching ----
    fun selectDecoderMode(mode: DecoderMode) {
        val st = _uiState.value
        val video = st.currentVideo ?: return
        if (mode == st.decoderMode) {
            closePopup()
            return
        }
        val rebuilt = engine.switchDecoder(
            newMode = mode,
            uriString = video.uriString,
            title = video.title,
            externalSubtitleUri = st.externalSubtitleUri,
            currentSpeed = st.playbackSpeed,
            listener = playerListener
        )
        _activePlayer.value = rebuilt
        _uiState.update {
            it.copy(
                decoderMode = mode,
                activePopup = PlayerPopup.NONE,
                errorMessage = null
            )
        }
        showToast("Switched to ${mode.label}")
        onUserInteraction()
    }

    fun toggleDecoderMode() {
        openPopup(PlayerPopup.DECODER)
    }

    fun enterCustomizeMode() {
        autoHideJob?.cancel()
        val exo = _activePlayer.value
        if (exo?.isPlaying == true) {
            exo.pause()
        }
        _uiState.update {
            it.copy(
                activePopup = PlayerPopup.NONE,
                isCustomizingLayout = true,
                isControlsVisible = true
            )
        }
    }

    fun exitCustomizeMode() {
        _uiState.update {
            it.copy(
                isCustomizingLayout = false,
                isControlsVisible = true
            )
        }
        scheduleAutoHide()
    }

    fun addOrMoveControlToBar(
        action: com.example.data.PlayerControlAction,
        slot: com.example.data.ControlSlot,
        insertIndex: Int?
    ) {
        viewModelScope.launch {
            val updated = _uiState.value.controlLayout.addOrMoveToBar(action, slot, insertIndex)
            _uiState.update { it.copy(controlLayout = updated) }
            prefsRepo.setControlLayout(updated)
        }
    }

    fun removeControlFromBar(
        action: com.example.data.PlayerControlAction,
        slot: com.example.data.ControlSlot
    ) {
        viewModelScope.launch {
            val updated = _uiState.value.controlLayout.removeFromBar(action, slot)
            _uiState.update { it.copy(controlLayout = updated) }
            prefsRepo.setControlLayout(updated)
        }
    }

    fun reorderControlInBar(
        slot: com.example.data.ControlSlot,
        fromIndex: Int,
        toIndex: Int
    ) {
        viewModelScope.launch {
            val updated = _uiState.value.controlLayout.reorderBar(slot, fromIndex, toIndex)
            _uiState.update { it.copy(controlLayout = updated) }
            prefsRepo.setControlLayout(updated)
        }
    }

    fun resetControlLayout() {
        viewModelScope.launch {
            val def = com.example.data.PlayerControlLayout.Default
            _uiState.update { it.copy(controlLayout = def) }
            prefsRepo.setControlLayout(def)
            showToast("Controls reset to default")
        }
    }

    // ---- Hold-and-Slide Speed Control + Slide-Down Lock ----
    fun beginHoldSpeed() {
        val st = _uiState.value
        if (st.isScreenLocked) return
        val base = if (st.isSpeedLocked) st.lockedSpeedValue else st.playbackSpeed
        val startSpeed = if (st.isSpeedLocked) st.lockedSpeedValue else 2.0f
        engine.setSpeed(startSpeed)
        _uiState.update {
            it.copy(
                speedBeforeHold = base,
                playbackSpeed = startSpeed,
                isHoldingSpeed = true,
                speedLockArmProgress = 0f
            )
        }
    }

    fun updateHoldSpeed(speed: Float, lockArmProgress: Float) {
        if (!_uiState.value.isHoldingSpeed) return
        val clamped = speed.coerceIn(0.5f, 6.0f)
        val quantized = (Math.round(clamped * 20f) / 20f).coerceIn(0.5f, 6.0f)
        engine.setSpeed(quantized)
        _uiState.update {
            it.copy(
                playbackSpeed = quantized,
                speedLockArmProgress = lockArmProgress.coerceIn(0f, 1f)
            )
        }
    }

    fun endHoldSpeed(lockSpeed: Boolean) {
        val st = _uiState.value
        if (!st.isHoldingSpeed) return
        if (lockSpeed) {
            val locked = st.playbackSpeed.coerceIn(0.5f, 6.0f)
            engine.setSpeed(locked)
            speedLockPillHideJob?.cancel()
            _uiState.update {
                it.copy(
                    isHoldingSpeed = false,
                    isSpeedLocked = true,
                    showSpeedLockPill = true,
                    lockedSpeedValue = locked,
                    playbackSpeed = locked,
                    speedLockArmProgress = 0f
                )
            }
            speedLockPillHideJob = viewModelScope.launch {
                delay(2_200L)
                _uiState.update { it.copy(showSpeedLockPill = false) }
            }
            showToast("Speed locked at ${FormatUtils.formatSpeed(locked)}")
        } else if (st.isSpeedLocked) {
            // Keep previously locked speed
            engine.setSpeed(st.lockedSpeedValue)
            _uiState.update {
                it.copy(
                    isHoldingSpeed = false,
                    playbackSpeed = st.lockedSpeedValue,
                    speedLockArmProgress = 0f
                )
            }
        } else {
            val restore = st.speedBeforeHold.coerceIn(0.5f, 6.0f)
            engine.setSpeed(restore)
            _uiState.update {
                it.copy(
                    isHoldingSpeed = false,
                    playbackSpeed = restore,
                    speedLockArmProgress = 0f
                )
            }
        }
    }

    fun unlockSpeed() {
        speedLockPillHideJob?.cancel()
        engine.setSpeed(1.0f)
        _uiState.update {
            it.copy(
                isSpeedLocked = false,
                showSpeedLockPill = false,
                lockedSpeedValue = 1.0f,
                playbackSpeed = 1.0f,
                speedBeforeHold = 1.0f,
                speedLockArmProgress = 0f
            )
        }
        showToast("Speed reset to 1.0x")
    }

    // ---- Aspect Ratio ----
    fun cycleAspectRatio() {
        val next = _uiState.value.aspectRatioMode.next()
        _uiState.update { it.copy(aspectRatioMode = next) }
        showToast(next.label)
        saveHistory()
        onUserInteraction()
    }

    fun selectAspectRatio(mode: AspectRatioMode) {
        _uiState.update { it.copy(aspectRatioMode = mode, activePopup = PlayerPopup.NONE) }
        showToast(mode.label)
        saveHistory()
        onUserInteraction()
    }

    // ---- Tracks, External Subtitles & Sync ----
    fun selectAudioTrack(option: TrackOption) {
        engine.selectTrack(C.TRACK_TYPE_AUDIO, option)
        refreshTracks()
        showToast("Audio: ${option.label}")
    }

    fun selectSubtitleTrack(option: TrackOption?) {
        if (option == null) {
            engine.selectTrack(C.TRACK_TYPE_TEXT, null)
            _uiState.update { it.copy(subtitlesEnabled = false, activeSubtitleText = "") }
            showToast("Subtitles Off")
        } else {
            parsedExternalCues = emptyList()
            engine.selectTrack(C.TRACK_TYPE_TEXT, option)
            _uiState.update { it.copy(subtitlesEnabled = true) }
            showToast("Subtitle: ${option.label}")
        }
        refreshTracks()
    }

    fun loadExternalSubtitle(uri: Uri) {
        val video = _uiState.value.currentVideo ?: return
        viewModelScope.launch {
            val cues = SubtitleSyncParser.parseFromUri(getApplication(), uri)
            parsedExternalCues = cues
            val subName = mediaRepo.resolveDisplayName(uri) ?: "External Subtitle"
            val subLang = EasyPlayerEngine.guessLanguageFromFilename(subName)

            // Also attach via Media3 so non-SRT formats like ASS/SSA/TTML render natively
            val pos = engine.player.currentPosition
            val wasPlaying = engine.player.playWhenReady
            engine.prepareMedia(
                uriString = video.uriString,
                title = video.title,
                startPositionMs = pos,
                externalSubtitleUri = uri.toString(),
                externalSubtitleLabel = subName,
                externalSubtitleLanguage = subLang,
                autoPlay = wasPlaying,
                playbackSpeed = _uiState.value.playbackSpeed
            )
            _uiState.update {
                it.copy(
                    externalSubtitleUri = uri.toString(),
                    externalSubtitleName = subName,
                    subtitlesEnabled = true
                )
            }
            showToast(if (cues.isNotEmpty()) "Loaded $subName (${cues.size} cues)" else "Attached $subName")
            saveHistory()
        }
    }

    fun setAudioDelayMs(delayMs: Long) {
        val clamped = delayMs.coerceIn(-5000L, 5000L)
        engine.setAudioDelayMs(clamped)
        _uiState.update { it.copy(audioDelayMs = clamped) }
        saveHistory()
    }

    fun setSubtitleDelayMs(delayMs: Long) {
        val clamped = delayMs.coerceIn(-5000L, 5000L)
        delayedEmbeddedCues.clear()
        _uiState.update { it.copy(subtitleDelayMs = clamped) }
        saveHistory()
    }

    fun updateSubtitleStyle(style: SubtitleStyle) {
        _uiState.update { it.copy(subtitleStyle = style) }
        viewModelScope.launch { prefsRepo.setSubtitleStyle(style) }
    }

    // ---- Equalizer ----
    private fun attachEqualizerSession(sessionId: Int = engine.player.audioSessionId) {
        val state = engine.audioFxController.attachToSession(sessionId, _uiState.value.equalizerState.takeIf { it.isAvailable })
        _uiState.update { it.copy(equalizerState = state) }
    }

    fun toggleEqualizer(enabled: Boolean) {
        val st = engine.audioFxController.setEnabled(enabled)
        _uiState.update { it.copy(equalizerState = st) }
    }

    fun setEqBand(bandIndex: Int, levelMb: Int) {
        val st = engine.audioFxController.setBandLevel(bandIndex, levelMb)
        _uiState.update { it.copy(equalizerState = st) }
        persistCustomEq(st)
    }

    fun setBassBoost(strength: Int) {
        val st = engine.audioFxController.setBassBoost(strength)
        _uiState.update { it.copy(equalizerState = st) }
        persistCustomEq(st)
    }

    fun setVirtualizer(strength: Int) {
        val st = engine.audioFxController.setVirtualizer(strength)
        _uiState.update { it.copy(equalizerState = st) }
        persistCustomEq(st)
    }

    fun applyEqPreset(preset: EqualizerPreset) {
        val st = engine.audioFxController.applyPreset(preset)
        _uiState.update { it.copy(equalizerState = st) }
        persistCustomEq(st)
    }

    private fun persistCustomEq(state: EqualizerState) {
        viewModelScope.launch {
            eqDao.upsert(
                EqualizerPresetEntity(
                    name = state.presetName,
                    bandLevelsCsv = state.bands.joinToString(",") { it.levelMb.toString() },
                    bassBoost = state.bassBoostStrength,
                    virtualizer = state.virtualizerStrength
                )
            )
        }
    }

    // ---- Video Enhancer ----
    fun toggleEnhancer(enabled: Boolean) {
        _uiState.update { it.copy(enhancerSettings = it.enhancerSettings.copy(enabled = enabled)) }
    }

    fun updateEnhancer(settings: EnhancerSettings) {
        _uiState.update { it.copy(enhancerSettings = settings.copy(enabled = true, presetName = "Custom")) }
    }

    fun applyEnhancerPreset(preset: EnhancerPreset) {
        _uiState.update {
            it.copy(
                enhancerSettings = EnhancerSettings(
                    enabled = preset != EnhancerPreset.STANDARD,
                    presetName = preset.label,
                    brightness = preset.brightness,
                    contrast = preset.contrast,
                    saturation = preset.saturation,
                    clarity = preset.clarity
                )
            )
        }
    }

    // ---- A-B Repeat Loop ----
    fun setLoopPointA() {
        val pos = engine.player.currentPosition
        _uiState.update {
            val end = it.loopEndMs?.takeIf { e -> e > pos + 500L }
            it.copy(loopStartMs = pos, loopEndMs = end)
        }
        showToast("Loop A set at ${FormatUtils.formatDuration(pos)}")
    }

    fun setLoopPointB() {
        val pos = engine.player.currentPosition
        val a = _uiState.value.loopStartMs
        if (a == null || pos <= a + 500L) {
            showToast("Set point A earlier than point B")
            return
        }
        _uiState.update { it.copy(loopEndMs = pos) }
        showToast("Loop A–B active (${FormatUtils.formatDuration(a)} – ${FormatUtils.formatDuration(pos)})")
    }

    fun clearLoop() {
        _uiState.update { it.copy(loopStartMs = null, loopEndMs = null) }
        showToast("A–B loop cleared")
    }

    // ---- Sleep Timer ----
    fun setSleepTimer(option: SleepTimerOption) {
        sleepTimerJob?.cancel()
        if (option == SleepTimerOption.OFF) {
            _uiState.update { it.copy(sleepTimerOption = SleepTimerOption.OFF, sleepRemainingSec = null) }
            showToast("Sleep timer off")
            return
        }
        if (option == SleepTimerOption.END_OF_VIDEO) {
            _uiState.update { it.copy(sleepTimerOption = option, sleepRemainingSec = null) }
            showToast("Will pause at end of video")
            return
        }
        val totalSeconds = (option.minutes ?: 15) * 60L
        _uiState.update { it.copy(sleepTimerOption = option, sleepRemainingSec = totalSeconds) }
        showToast("Sleep timer: ${option.label}")
        sleepTimerJob = viewModelScope.launch {
            var remaining = totalSeconds
            while (remaining > 0L) {
                delay(1000L)
                remaining--
                _uiState.update { it.copy(sleepRemainingSec = remaining) }
            }
            engine.player.pause()
            _uiState.update {
                it.copy(
                    sleepTimerOption = SleepTimerOption.OFF,
                    sleepRemainingSec = null,
                    isControlsVisible = true
                )
            }
            showToast("Sleep timer paused playback")
        }
    }

    // ---- Orientation & PiP ----
    fun cycleOrientation() {
        val next = when (_uiState.value.orientationOption) {
            OrientationOption.AUTO -> OrientationOption.LANDSCAPE
            OrientationOption.LANDSCAPE -> OrientationOption.PORTRAIT
            OrientationOption.PORTRAIT -> OrientationOption.AUTO
        }
        _uiState.update { it.copy(orientationOption = next) }
        showToast("Orientation: ${next.label}")
        onUserInteraction()
    }

    fun toggleAutoRotateLock() {
        val nextLocked = !_uiState.value.isAutoRotateLocked
        _uiState.update {
            it.copy(
                isAutoRotateLocked = nextLocked,
                orientationOption = if (!nextLocked) OrientationOption.AUTO else it.orientationOption
            )
        }
        showToast(if (nextLocked) "Auto-rotate locked" else "Auto-rotate unlocked")
        onUserInteraction()
    }

    fun toggleHorizontalVertical(currentlyLandscape: Boolean) {
        val next = if (currentlyLandscape) OrientationOption.PORTRAIT else OrientationOption.LANDSCAPE
        _uiState.update { it.copy(orientationOption = next) }
        showToast(if (next == OrientationOption.LANDSCAPE) "Switched to Horizontal" else "Switched to Vertical")
        onUserInteraction()
    }

    fun setInPipMode(inPip: Boolean) {
        _uiState.update {
            it.copy(
                isInPipMode = inPip,
                isControlsVisible = if (inPip) false else it.isControlsVisible,
                activePopup = if (inPip) PlayerPopup.NONE else it.activePopup
            )
        }
    }

    // ---- Screenshot Save ----
    fun onScreenshotCaptured(bitmap: Bitmap) {
        val title = _uiState.value.currentVideo?.title ?: "EasyPlayer"
        viewModelScope.launch {
            val savedUri = mediaRepo.saveScreenshotToGallery(bitmap, title)
            if (savedUri != null) {
                screenshotHideJob?.cancel()
                _uiState.update { it.copy(lastScreenshotBitmap = bitmap, showScreenshotBadge = true) }
                showToast("Screenshot saved to Pictures/Easy player")
                screenshotHideJob = viewModelScope.launch {
                    delay(2800L)
                    _uiState.update { it.copy(showScreenshotBadge = false) }
                }
            } else {
                showToast("Could not save screenshot")
            }
        }
    }

    // ---- Controls, Auto-Hide & Screen Lock ----
    fun toggleControlsVisibility() {
        val st = _uiState.value
        if (st.isScreenLocked) {
            val show = !st.showUnlockScreenButton
            _uiState.update { it.copy(showUnlockScreenButton = show) }
            unlockHintHideJob?.cancel()
            if (show) {
                unlockHintHideJob = viewModelScope.launch {
                    delay(3000L)
                    _uiState.update { it.copy(showUnlockScreenButton = false) }
                }
            }
            return
        }
        if (st.activePopup != PlayerPopup.NONE) {
            closePopup()
            return
        }
        val next = !st.isControlsVisible
        _uiState.update { it.copy(isControlsVisible = next) }
        if (next) scheduleAutoHide() else autoHideJob?.cancel()
    }

    fun lockScreen() {
        autoHideJob?.cancel()
        _uiState.update {
            it.copy(
                isScreenLocked = true,
                isControlsVisible = false,
                showUnlockScreenButton = true,
                activePopup = PlayerPopup.NONE
            )
        }
        unlockHintHideJob?.cancel()
        unlockHintHideJob = viewModelScope.launch {
            delay(2500L)
            _uiState.update { it.copy(showUnlockScreenButton = false) }
        }
    }

    fun unlockScreen() {
        unlockHintHideJob?.cancel()
        _uiState.update {
            it.copy(
                isScreenLocked = false,
                showUnlockScreenButton = false,
                isControlsVisible = true
            )
        }
        scheduleAutoHide()
    }

    fun openPopup(popup: PlayerPopup) {
        autoHideJob?.cancel()
        if (popup == PlayerPopup.AUDIO_SUBTITLE) {
            refreshTracks()
        }
        _uiState.update {
            it.copy(
                activePopup = if (it.activePopup == popup) PlayerPopup.NONE else popup,
                isControlsVisible = true
            )
        }
    }

    fun closePopup() {
        _uiState.update { it.copy(activePopup = PlayerPopup.NONE) }
        scheduleAutoHide()
    }

    fun onUserInteraction() {
        if (_uiState.value.activePopup == PlayerPopup.NONE && !_uiState.value.isScreenLocked) {
            _uiState.update { it.copy(isControlsVisible = true) }
            scheduleAutoHide()
        }
    }

    private fun scheduleAutoHide() {
        autoHideJob?.cancel()
        val st = _uiState.value
        if (st.activePopup != PlayerPopup.NONE || !st.isPlaying || st.isScreenLocked) return
        autoHideJob = viewModelScope.launch {
            delay(autoHideTimeoutMs)
            _uiState.update {
                if (it.activePopup == PlayerPopup.NONE && it.isPlaying) {
                    it.copy(isControlsVisible = false)
                } else it
            }
        }
    }

    fun showToast(message: String) {
        hudToastJob?.cancel()
        _uiState.update { it.copy(hudToast = message) }
        hudToastJob = viewModelScope.launch {
            delay(1800L)
            _uiState.update { it.copy(hudToast = null) }
        }
    }

    private fun refreshTracks() {
        val audio = engine.getTracks(C.TRACK_TYPE_AUDIO)
        val subs = engine.getTracks(C.TRACK_TYPE_TEXT)
        _uiState.update { it.copy(audioTracks = audio, subtitleTracks = subs) }
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = viewModelScope.launch {
            while (true) {
                val exo = _activePlayer.value
                if (exo != null) {
                    val pos = exo.currentPosition.coerceAtLeast(0L)
                    val dur = exo.duration.coerceAtLeast(0L)
                    val buf = exo.bufferedPosition.coerceAtLeast(0L)
                    val st = _uiState.value

                    // Enforce A-B Repeat Loop
                    if (st.hasLoop && st.loopEndMs != null && st.loopStartMs != null && pos >= st.loopEndMs) {
                        exo.seekTo(st.loopStartMs)
                    }

                    // Subtitle sync overlay update
                    val activeSub = when {
                        !st.subtitlesEnabled -> ""
                        parsedExternalCues.isNotEmpty() -> SubtitleSyncParser.findActiveCue(
                            parsedExternalCues,
                            pos,
                            st.subtitleDelayMs
                        )
                        st.subtitleDelayMs > 0L -> {
                            var latest = st.activeSubtitleText
                            while (delayedEmbeddedCues.isNotEmpty() && delayedEmbeddedCues.first().first <= pos) {
                                latest = delayedEmbeddedCues.removeFirst().second
                            }
                            latest
                        }
                        else -> lastRawEmbeddedCueText
                    }

                    _uiState.update {
                        it.copy(
                            positionMs = pos,
                            durationMs = if (dur > 0L) dur else it.durationMs,
                            bufferedMs = buf,
                            activeSubtitleText = activeSub
                        )
                    }

                    // Auto-save resume position every 4 seconds during playback
                    val now = System.currentTimeMillis()
                    if (exo.isPlaying && now - lastSaveTimeMs > 4_000L) {
                        lastSaveTimeMs = now
                        saveHistory()
                    }
                }
                delay(150L)
            }
        }
    }

    fun pauseForBackground() {
        _activePlayer.value?.pause()
        saveHistory()
    }

    fun saveHistory(forceCompleted: Boolean = false) {
        val st = _uiState.value
        val video = st.currentVideo ?: return
        val dur = st.durationMs.coerceAtLeast(video.durationMs)
        val pos = st.positionMs.coerceAtLeast(0L)
        val completed = forceCompleted || (dur > 10_000L && pos >= dur - 3_000L)

        viewModelScope.launch {
            historyDao.upsert(
                VideoHistoryEntity(
                    uriString = video.uriString,
                    title = video.title,
                    folderName = video.folderName,
                    positionMs = if (completed) 0L else pos,
                    durationMs = dur,
                    isCompleted = completed,
                    audioDelayMs = st.audioDelayMs,
                    subtitleDelayMs = st.subtitleDelayMs,
                    externalSubtitleUri = st.externalSubtitleUri,
                    lastAspectRatio = st.aspectRatioMode.name,
                    lastPlayedAtMs = System.currentTimeMillis()
                )
            )
        }
    }

    override fun onCleared() {
        saveHistory()
        tickerJob?.cancel()
        sleepTimerJob?.cancel()
        autoHideJob?.cancel()
        speedLockPillHideJob?.cancel()
        engine.release()
        super.onCleared()
    }
}
