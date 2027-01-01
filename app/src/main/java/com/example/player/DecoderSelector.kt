package com.example.player

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import com.example.data.DecoderMode

/**
 * Custom MediaCodecSelector prioritizing either Hardware (HW - default) or Software (SW) decoders.
 * Always keeps all compatible decoders (including fallback non-secure/non-tunneled variants) so no
 * audio or video track silently drops.
 */
@OptIn(UnstableApi::class)
class EasyDecoderSelector(
    private val modeProvider: () -> DecoderMode
) : MediaCodecSelector {

    override fun getDecoderInfos(
        mimeType: String,
        requiresSecureDecoder: Boolean,
        requiresTunnelingDecoder: Boolean
    ): List<MediaCodecInfo> {
        var defaultList = MediaCodecSelector.DEFAULT.getDecoderInfos(
            mimeType,
            requiresSecureDecoder,
            requiresTunnelingDecoder
        )

        // Broad fallback if strict tunneling/secure filtering returned no decoder
        if (defaultList.isEmpty() && (requiresSecureDecoder || requiresTunnelingDecoder)) {
            defaultList = MediaCodecSelector.DEFAULT.getDecoderInfos(
                mimeType,
                false,
                false
            )
        }

        if (defaultList.size <= 1) return defaultList

        val preferredMode = modeProvider()
        val (hardware, software) = defaultList.partition { isHardwareCodec(it) }

        return when (preferredMode) {
            DecoderMode.HW -> hardware + software
            DecoderMode.SW -> software + hardware
        }
    }

    private fun isHardwareCodec(info: MediaCodecInfo): Boolean {
        if (info.softwareOnly) return false
        if (info.hardwareAccelerated) return true
        val lower = info.name.lowercase()
        val isKnownSoftware = lower.startsWith("omx.google.") ||
            lower.startsWith("c2.android.") ||
            lower.contains(".sw.") ||
            lower.contains("ffmpeg")
        return !isKnownSoftware
    }
}
