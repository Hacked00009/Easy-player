package com.example.player

import android.content.Context
import android.graphics.ColorMatrix
import android.net.Uri
import android.os.Handler
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.audio.AudioRendererEventListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.extractor.DefaultExtractorsFactory
import com.example.data.DecoderMode
import com.example.data.EnhancerSettings
import com.example.data.TrackOption
import java.util.Locale

/**
 * Helper computing a real-time ColorMatrix for the Video Enhancer popup.
 */
object VideoEnhancerMatrix {
    fun buildColorMatrix(settings: EnhancerSettings): ColorMatrix {
        if (!settings.isActive) return ColorMatrix()

        val saturationMatrix = ColorMatrix().apply {
            setSaturation(settings.saturation.coerceIn(0f, 2.2f))
        }

        // Combine contrast, clarity micro-pop, and brightness offset
        val contrast = (settings.contrast + settings.clarity * 0.16f).coerceIn(0.5f, 2.0f)
        val brightnessShift = (settings.brightness * 255f) - (settings.clarity * 8f)
        val translate = (-0.5f * contrast + 0.5f) * 255f + brightnessShift

        val contrastBrightnessMatrix = ColorMatrix(
            floatArrayOf(
                contrast, 0f, 0f, 0f, translate,
                0f, contrast, 0f, 0f, translate,
                0f, 0f, contrast, 0f, translate,
                0f, 0f, 0f, 1f, 0f
            )
        )

        return ColorMatrix().apply {
            postConcat(saturationMatrix)
            postConcat(contrastBrightnessMatrix)
        }
    }
}

/**
 * Encapsulates Media3 ExoPlayer with HW/SW decoder switching, audio sync processor,
 * broad audio/subtitle track enumeration, and external subtitle loading.
 */
@OptIn(UnstableApi::class)
class EasyPlayerEngine(private val context: Context) {

    var decoderMode: DecoderMode = DecoderMode.HW
        private set

    val audioDelayProcessor = AudioDelayProcessor()
    val audioFxController = AudioFxController()

    private var trackSelector: DefaultTrackSelector? = null
    private var currentPlayer: ExoPlayer? = null

    val player: ExoPlayer
        get() = currentPlayer ?: buildPlayer(decoderMode).also { currentPlayer = it }

    private fun buildPlayer(mode: DecoderMode): ExoPlayer {
        decoderMode = mode
        val selector = EasyDecoderSelector { decoderMode }

        val renderersFactory = object : DefaultRenderersFactory(context) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setAudioProcessors(arrayOf(audioDelayProcessor))
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .build()
            }

            override fun buildAudioRenderers(
                context: Context,
                extensionRendererMode: Int,
                mediaCodecSelector: MediaCodecSelector,
                enableDecoderFallback: Boolean,
                audioSink: AudioSink,
                eventHandler: Handler,
                eventListener: AudioRendererEventListener,
                out: ArrayList<Renderer>
            ) {
                super.buildAudioRenderers(
                    context,
                    extensionRendererMode,
                    selector,
                    true,
                    audioSink,
                    eventHandler,
                    eventListener,
                    out
                )
            }
        }
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)
            .setEnableDecoderFallback(true)
            .setMediaCodecSelector(selector)

        val tSelector = DefaultTrackSelector(context).apply {
            parameters = buildUponParameters()
                .setExceedAudioConstraintsIfNecessary(true)
                .setExceedRendererCapabilitiesIfNecessary(true)
                .setExceedVideoConstraintsIfNecessary(true)
                .build()
        }
        trackSelector = tSelector

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(15_000, 50_000, 1_500, 3_000)
            .build()

        val extractorsFactory = DefaultExtractorsFactory()
            .setConstantBitrateSeekingEnabled(true)

        return ExoPlayer.Builder(context, renderersFactory)
            .setTrackSelector(tSelector)
            .setLoadControl(loadControl)
            .setMediaSourceFactory(
                androidx.media3.exoplayer.source.DefaultMediaSourceFactory(context, extractorsFactory)
            )
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                true
            )
            .setHandleAudioBecomingNoisy(true)
            .build()
    }

    fun prepareMedia(
        uriString: String,
        title: String,
        startPositionMs: Long,
        externalSubtitleUri: String? = null,
        autoPlay: Boolean = true,
        playbackSpeed: Float = 1.0f
    ) {
        val exo = player
        val itemBuilder = MediaItem.Builder()
            .setUri(Uri.parse(uriString))
            .setMediaMetadata(MediaMetadata.Builder().setTitle(title).build())

        if (!externalSubtitleUri.isNullOrBlank()) {
            val subUri = Uri.parse(externalSubtitleUri)
            val mime = guessSubtitleMime(subUri)
            val subConfig = MediaItem.SubtitleConfiguration.Builder(subUri)
                .setMimeType(mime)
                .setLanguage("und")
                .setLabel("External Subtitle")
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
            itemBuilder.setSubtitleConfigurations(listOf(subConfig))
        }

        exo.setMediaItem(itemBuilder.build(), startPositionMs.coerceAtLeast(0L))
        exo.playbackParameters = PlaybackParameters(playbackSpeed.coerceIn(0.5f, 6.0f))
        exo.prepare()
        exo.playWhenReady = autoPlay
    }

    /**
     * Switches HW <-> SW decoder cleanly while preserving exact timestamp, speed, and subtitle URI.
     */
    fun switchDecoder(
        newMode: DecoderMode,
        uriString: String,
        title: String,
        externalSubtitleUri: String?,
        currentSpeed: Float,
        listener: Player.Listener
    ): ExoPlayer {
        val old = currentPlayer
        val savedPos = old?.currentPosition ?: 0L
        val wasPlaying = old?.playWhenReady ?: true
        val savedMute = old?.volume == 0f
        if (old != null) {
            old.removeListener(listener)
            old.release()
        }
        val rebuilt = buildPlayer(newMode)
        currentPlayer = rebuilt
        rebuilt.addListener(listener)
        rebuilt.volume = if (savedMute) 0f else 1f
        prepareMedia(
            uriString = uriString,
            title = title,
            startPositionMs = savedPos,
            externalSubtitleUri = externalSubtitleUri,
            autoPlay = wasPlaying,
            playbackSpeed = currentSpeed
        )
        return rebuilt
    }

    fun setSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 6.0f)
        player.playbackParameters = PlaybackParameters(clamped)
    }

    fun getTracks(type: @C.TrackType Int): List<TrackOption> {
        val tracks = player.currentTracks
        val list = mutableListOf<TrackOption>()
        tracks.groups.forEachIndexed { groupIdx, group ->
            if (group.type == type) {
                for (i in 0 until group.length) {
                    val fmt = group.getTrackFormat(i)
                    val lang = fmt.language?.let { code ->
                        if (code == "und" || code.isBlank()) "Unknown"
                        else Locale.forLanguageTag(code).displayLanguage.ifBlank { code.uppercase(Locale.US) }
                    } ?: "Track ${list.size + 1}"
                    val codec = buildString {
                        fmt.sampleMimeType?.substringAfter('/')?.uppercase(Locale.US)?.let { append(it) }
                        if (type == C.TRACK_TYPE_AUDIO && fmt.channelCount > 0) {
                            if (isNotEmpty()) append(" • ")
                            append(
                                when (fmt.channelCount) {
                                    1 -> "Mono"
                                    2 -> "Stereo"
                                    6 -> "5.1"
                                    8 -> "7.1"
                                    else -> "${fmt.channelCount}ch"
                                }
                            )
                        }
                        if (fmt.bitrate > 0 && type == C.TRACK_TYPE_AUDIO) {
                            if (isNotEmpty()) append(" • ")
                            append("${fmt.bitrate / 1000} kbps")
                        }
                    }.ifBlank { "Standard" }

                    val title = fmt.label?.takeIf { it.isNotBlank() } ?: "$lang"
                    list.add(
                        TrackOption(
                            id = "${type}_${groupIdx}_$i",
                            groupIndex = groupIdx,
                            trackIndex = i,
                            label = title,
                            language = lang,
                            codecInfo = codec,
                            isSelected = group.isTrackSelected(i),
                            isSupported = group.isTrackSupported(i)
                        )
                    )
                }
            }
        }
        return list
    }

    fun selectTrack(type: @C.TrackType Int, option: TrackOption?) {
        val selector = trackSelector ?: return
        val builder = selector.buildUponParameters()
        if (option == null) {
            // Disable track type (e.g., Subtitles Off)
            builder.setTrackTypeDisabled(type, true)
            builder.clearOverridesOfType(type)
        } else {
            val group = player.currentTracks.groups.getOrNull(option.groupIndex) ?: return
            builder.setTrackTypeDisabled(type, false)
            builder.clearOverridesOfType(type)
            builder.addOverride(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
        }
        selector.parameters = builder.build()
    }

    fun setAudioDelayMs(delayMs: Long) {
        audioDelayProcessor.setDelayMs(delayMs)
    }

    fun formatFriendlyError(error: PlaybackException): String {
        return when (error.errorCode) {
            PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
            PlaybackException.ERROR_CODE_DECODING_FAILED,
            PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED -> {
                val hint = if (decoderMode == DecoderMode.HW) "Try switching to SW decoder." else "This codec format isn't supported by the device."
                "Decoder issue. $hint"
            }
            PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND -> "Video file could not be found."
            PlaybackException.ERROR_CODE_IO_NO_PERMISSION -> "Storage permission is required to read this file."
            else -> error.localizedMessage ?: "Unable to play this video."
        }
    }

    fun release() {
        audioFxController.release()
        currentPlayer?.release()
        currentPlayer = null
        trackSelector = null
    }

    private fun guessSubtitleMime(uri: Uri): String {
        val s = uri.toString().lowercase(Locale.US)
        return when {
            s.endsWith(".vtt") -> MimeTypes.TEXT_VTT
            s.endsWith(".ass") || s.endsWith(".ssa") -> MimeTypes.TEXT_SSA
            s.endsWith(".ttml") || s.endsWith(".xml") -> MimeTypes.APPLICATION_TTML
            else -> MimeTypes.APPLICATION_SUBRIP
        }
    }
}
