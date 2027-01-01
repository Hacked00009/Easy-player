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
import androidx.media3.extractor.text.DefaultSubtitleParserFactory
import androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory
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
                .setAllowAudioMixedMimeTypeAdaptiveness(true)
                .setAllowAudioMixedSampleRateAdaptiveness(true)
                .setAllowAudioMixedChannelCountAdaptiveness(true)
                .setAllowAudioNonSeamlessAdaptiveness(true)
                .setAllowVideoMixedMimeTypeAdaptiveness(true)
                .setAllowVideoNonSeamlessAdaptiveness(true)
                .setSelectUndeterminedTextLanguage(true)
                .setIgnoredTextSelectionFlags(0)
                .build()
        }
        trackSelector = tSelector

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(15_000, 50_000, 1_500, 3_000)
            .build()

        val subtitleParserFactory = DefaultSubtitleParserFactory()
        val extractorsFactory = DefaultExtractorsFactory()
            .setConstantBitrateSeekingEnabled(true)
            .setTsExtractorFlags(
                DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES or
                    DefaultTsPayloadReaderFactory.FLAG_DETECT_ACCESS_UNITS
            )
            .setSubtitleParserFactory(subtitleParserFactory)
            .experimentalSetTextTrackTranscodingEnabled(true)

        val mediaSourceFactory = androidx.media3.exoplayer.source.DefaultMediaSourceFactory(context, extractorsFactory)
            .setSubtitleParserFactory(subtitleParserFactory)
            .experimentalParseSubtitlesDuringExtraction(true)

        return ExoPlayer.Builder(context, renderersFactory)
            .setTrackSelector(tSelector)
            .setLoadControl(loadControl)
            .setMediaSourceFactory(mediaSourceFactory)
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
        externalSubtitleLabel: String? = null,
        externalSubtitleLanguage: String? = null,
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
            val cleanLabel = externalSubtitleLabel?.takeIf { it.isNotBlank() } ?: "External Subtitle"
            val resolvedLang = externalSubtitleLanguage?.takeIf { it.isNotBlank() }
                ?: guessLanguageFromFilename(cleanLabel)
                ?: "und"
            val subConfig = MediaItem.SubtitleConfiguration.Builder(subUri)
                .setMimeType(mime)
                .setLanguage(resolvedLang)
                .setLabel(cleanLabel)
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
                    val trackNumber = list.size + 1
                    val rawLabel = fmt.label?.trim()?.takeIf { it.isNotBlank() }
                    val (langName, shortCode) = resolveLanguageInfo(fmt.language, rawLabel)

                    val displayTitle = when {
                        langName != null && rawLabel != null -> {
                            val labelContainsLang = rawLabel.contains(langName, ignoreCase = true)
                            if (labelContainsLang) rawLabel else "$langName • $rawLabel"
                        }
                        langName != null -> langName
                        rawLabel != null -> rawLabel
                        else -> if (type == C.TRACK_TYPE_AUDIO) "Audio Track $trackNumber" else "Subtitle Track $trackNumber"
                    }

                    val codec = buildString {
                        fmt.sampleMimeType?.substringAfter('/')?.let { rawMime ->
                            val cleanMime = when (rawMime.lowercase(Locale.US)) {
                                "mp4a-latm" -> "AAC"
                                "x-subrip" -> "SRT"
                                "x-ssa" -> "ASS/SSA"
                                "ttml+xml" -> "TTML"
                                "tx3g", "x-mp4-tx3g" -> "MP4 Sub"
                                else -> rawMime.uppercase(Locale.US)
                            }
                            append(cleanMime)
                        }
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

                    val badgeCode = shortCode
                        ?: if (type == C.TRACK_TYPE_AUDIO) "A$trackNumber" else "S$trackNumber"

                    list.add(
                        TrackOption(
                            id = "${type}_${groupIdx}_$i",
                            groupIndex = groupIdx,
                            trackIndex = i,
                            label = displayTitle,
                            language = langName ?: "Unknown language",
                            languageCode = badgeCode,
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

    companion object {
        private val ISO_BIBLIOGRAPHIC_MAP = mapOf(
            "fre" to "fra",
            "ger" to "deu",
            "chi" to "zho",
            "dut" to "nld",
            "cze" to "ces",
            "gre" to "ell",
            "per" to "fas",
            "rum" to "ron",
            "slo" to "slk",
            "may" to "msa",
            "wel" to "cym",
            "baq" to "eus",
            "bur" to "mya",
            "ice" to "isl",
            "mac" to "mkd",
            "tib" to "bod",
            "alb" to "sqi",
            "arm" to "hye",
            "geo" to "kat",
            "mao" to "mri"
        )

        private val EXPLICIT_LANG_NAMES = mapOf(
            "en" to ("English" to "EN"),
            "eng" to ("English" to "EN"),
            "hi" to ("Hindi" to "HI"),
            "hin" to ("Hindi" to "HI"),
            "es" to ("Spanish" to "ES"),
            "spa" to ("Spanish" to "ES"),
            "fr" to ("French" to "FR"),
            "fra" to ("French" to "FR"),
            "de" to ("German" to "DE"),
            "deu" to ("German" to "DE"),
            "ja" to ("Japanese" to "JA"),
            "jpn" to ("Japanese" to "JA"),
            "ko" to ("Korean" to "KO"),
            "kor" to ("Korean" to "KO"),
            "zh" to ("Chinese" to "ZH"),
            "zho" to ("Chinese" to "ZH"),
            "ar" to ("Arabic" to "AR"),
            "ara" to ("Arabic" to "AR"),
            "pt" to ("Portuguese" to "PT"),
            "por" to ("Portuguese" to "PT"),
            "ru" to ("Russian" to "RU"),
            "rus" to ("Russian" to "RU"),
            "it" to ("Italian" to "IT"),
            "ita" to ("Italian" to "IT"),
            "ta" to ("Tamil" to "TA"),
            "tam" to ("Tamil" to "TA"),
            "te" to ("Telugu" to "TE"),
            "tel" to ("Telugu" to "TE"),
            "bn" to ("Bengali" to "BN"),
            "ben" to ("Bengali" to "BN"),
            "mr" to ("Marathi" to "MR"),
            "mar" to ("Marathi" to "MR"),
            "gu" to ("Gujarati" to "GU"),
            "guj" to ("Gujarati" to "GU"),
            "pa" to ("Punjabi" to "PA"),
            "pan" to ("Punjabi" to "PA"),
            "ur" to ("Urdu" to "UR"),
            "urd" to ("Urdu" to "UR"),
            "kn" to ("Kannada" to "KN"),
            "kan" to ("Kannada" to "KN"),
            "ml" to ("Malayalam" to "ML"),
            "mal" to ("Malayalam" to "ML"),
            "tr" to ("Turkish" to "TR"),
            "tur" to ("Turkish" to "TR"),
            "id" to ("Indonesian" to "ID"),
            "ind" to ("Indonesian" to "ID"),
            "th" to ("Thai" to "TH"),
            "tha" to ("Thai" to "TH"),
            "vi" to ("Vietnamese" to "VI"),
            "vie" to ("Vietnamese" to "VI")
        )

        private val UNKNOWN_CODES = setOf("und", "unk", "null", "none", "zxx")

        fun resolveLanguageInfo(rawCode: String?, rawLabel: String? = null): Pair<String?, String?> {
            val cleaned = rawCode
                ?.trim()
                ?.replace('_', '-')
                ?.lowercase(Locale.US)
                ?.takeIf { it.isNotEmpty() && it !in UNKNOWN_CODES }

            if (cleaned != null) {
                val baseRaw = cleaned.substringBefore('-')
                val normalizedBase = ISO_BIBLIOGRAPHIC_MAP[baseRaw] ?: baseRaw

                EXPLICIT_LANG_NAMES[normalizedBase]?.let { (name, badge) ->
                    return name to badge
                }

                val localeTag = if (cleaned.contains('-')) {
                    "$normalizedBase-${cleaned.substringAfter('-')}"
                } else {
                    normalizedBase
                }
                val locale = Locale.forLanguageTag(localeTag)
                val display = locale.getDisplayLanguage(Locale.ENGLISH)
                    .takeIf { it.isNotBlank() && !it.equals(localeTag, ignoreCase = true) && !it.equals(normalizedBase, ignoreCase = true) }
                    ?.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ENGLISH) else it.toString() }

                if (display != null) {
                    val code = normalizedBase.take(2).uppercase(Locale.US)
                    return display to code
                }

                val fallbackDisplay = Locale.forLanguageTag(normalizedBase).getDisplayLanguage(Locale.ENGLISH)
                    .takeIf { it.isNotBlank() && !it.equals("und", ignoreCase = true) }
                    ?.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ENGLISH) else it.toString() }
                if (fallbackDisplay != null) {
                    return fallbackDisplay to normalizedBase.take(2).uppercase(Locale.US)
                }

                return normalizedBase.uppercase(Locale.US) to normalizedBase.take(2).uppercase(Locale.US)
            }

            // Fallback: try matching a known language name inside the track label
            if (!rawLabel.isNullOrBlank()) {
                val lowerLabel = rawLabel.lowercase(Locale.US)
                EXPLICIT_LANG_NAMES.values.distinctBy { it.first }.forEach { (name, badge) ->
                    if (Regex("\\b${Regex.escape(name.lowercase(Locale.US))}\\b").containsMatchIn(lowerLabel)) {
                        return name to badge
                    }
                }
            }

            return null to null
        }

        fun guessLanguageFromFilename(fileName: String): String? {
            val base = fileName.substringBeforeLast('.').lowercase(Locale.US)
            val tokens = base.split('.', '_', '-', ' ', '[', ']', '(', ')').filter { it.isNotBlank() }
            val lastTokens = tokens.takeLast(2).reversed()
            for (token in lastTokens) {
                val normalized = ISO_BIBLIOGRAPHIC_MAP[token] ?: token
                if (EXPLICIT_LANG_NAMES.containsKey(normalized)) {
                    return normalized
                }
                val matchByName = EXPLICIT_LANG_NAMES.entries.firstOrNull {
                    it.value.first.equals(token, ignoreCase = true)
                }
                if (matchByName != null) return matchByName.key
            }
            return null
        }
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
            s.endsWith(".vtt") || s.endsWith(".sbv") -> MimeTypes.TEXT_VTT
            s.endsWith(".ass") || s.endsWith(".ssa") -> MimeTypes.TEXT_SSA
            s.endsWith(".ttml") || s.endsWith(".xml") || s.endsWith(".dfxp") -> MimeTypes.APPLICATION_TTML
            s.endsWith(".sup") -> MimeTypes.APPLICATION_PGS
            s.endsWith(".sub") -> MimeTypes.APPLICATION_SUBRIP
            else -> MimeTypes.APPLICATION_SUBRIP
        }
    }
}
