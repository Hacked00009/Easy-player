package com.example.player

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer
import com.example.data.EqualizerBand
import com.example.data.EqualizerPreset
import com.example.data.EqualizerState
import com.example.data.FormatUtils

/**
 * Manages real Android AudioFX (5-band Equalizer, BassBoost, Virtualizer)
 * bound safely to ExoPlayer's active audio session.
 */
class AudioFxController {

    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var currentSessionId: Int = 0

    private var cachedState: EqualizerState = defaultUnavailableState()

    fun attachToSession(audioSessionId: Int, preserveState: EqualizerState? = null): EqualizerState {
        if (audioSessionId == 0) {
            return cachedState.copy(
                isAvailable = false,
                statusNote = "Waiting for active audio track…"
            )
        }
        if (audioSessionId == currentSessionId && equalizer != null) {
            return cachedState
        }
        release()
        currentSessionId = audioSessionId

        return runCatching {
            val eq = Equalizer(0, audioSessionId)
            val range = eq.bandLevelRange
            val minMb = range.getOrNull(0)?.toInt() ?: -1500
            val maxMb = range.getOrNull(1)?.toInt() ?: 1500
            val numBands = eq.numberOfBands.toInt().coerceAtMost(5)
            val bands = (0 until numBands).map { i ->
                val hz = (eq.getCenterFreq(i.toShort()) / 1000).coerceAtLeast(32)
                EqualizerBand(
                    index = i,
                    frequencyHz = hz,
                    levelMb = eq.getBandLevel(i.toShort()).toInt(),
                    label = FormatUtils.formatFrequency(hz)
                )
            }
            val bb = runCatching { BassBoost(0, audioSessionId) }.getOrNull()
            val virt = runCatching { Virtualizer(0, audioSessionId) }.getOrNull()

            equalizer = eq
            bassBoost = bb
            virtualizer = virt

            val restored = preserveState?.takeIf { it.bands.isNotEmpty() }
            if (restored != null) {
                eq.enabled = restored.isEnabled
                restored.bands.forEach { b ->
                    if (b.index in 0 until numBands) {
                        val clamped = b.levelMb.coerceIn(minMb, maxMb)
                        eq.setBandLevel(b.index.toShort(), clamped.toShort())
                    }
                }
                bb?.apply {
                    enabled = restored.isEnabled
                    setStrength(restored.bassBoostStrength.coerceIn(0, 1000).toShort())
                }
                virt?.apply {
                    enabled = restored.isEnabled
                    setStrength(restored.virtualizerStrength.coerceIn(0, 1000).toShort())
                }
                cachedState = restored.copy(
                    isAvailable = true,
                    minLevelMb = minMb,
                    maxLevelMb = maxMb,
                    bands = bands.mapIndexed { idx, band ->
                        band.copy(levelMb = restored.bands.getOrNull(idx)?.levelMb?.coerceIn(minMb, maxMb) ?: band.levelMb)
                    },
                    statusNote = null
                )
            } else {
                eq.enabled = false
                bb?.enabled = false
                virt?.enabled = false
                cachedState = EqualizerState(
                    isAvailable = true,
                    isEnabled = false,
                    presetName = EqualizerPreset.NORMAL.label,
                    minLevelMb = minMb,
                    maxLevelMb = maxMb,
                    bands = bands,
                    bassBoostStrength = 0,
                    virtualizerStrength = 0,
                    statusNote = null
                )
            }
            cachedState
        }.getOrElse {
            cachedState = defaultUnavailableState(
                note = "System audio equalizer is unavailable on this device output."
            )
            cachedState
        }
    }

    fun setEnabled(enabled: Boolean): EqualizerState {
        cachedState = cachedState.copy(isEnabled = enabled)
        runCatching { equalizer?.enabled = enabled }
        runCatching { bassBoost?.enabled = enabled }
        runCatching { virtualizer?.enabled = enabled }
        return cachedState
    }

    fun setBandLevel(bandIndex: Int, levelMb: Int): EqualizerState {
        val clamped = levelMb.coerceIn(cachedState.minLevelMb, cachedState.maxLevelMb)
        runCatching { equalizer?.setBandLevel(bandIndex.toShort(), clamped.toShort()) }
        val updatedBands = cachedState.bands.map { band ->
            if (band.index == bandIndex) band.copy(levelMb = clamped) else band
        }
        cachedState = cachedState.copy(
            isEnabled = true,
            presetName = "Custom",
            bands = updatedBands
        )
        runCatching { equalizer?.enabled = true }
        return cachedState
    }

    fun setBassBoost(strength: Int): EqualizerState {
        val clamped = strength.coerceIn(0, 1000)
        runCatching {
            bassBoost?.enabled = true
            bassBoost?.setStrength(clamped.toShort())
        }
        cachedState = cachedState.copy(
            isEnabled = true,
            bassBoostStrength = clamped,
            presetName = "Custom"
        )
        return cachedState
    }

    fun setVirtualizer(strength: Int): EqualizerState {
        val clamped = strength.coerceIn(0, 1000)
        runCatching {
            virtualizer?.enabled = true
            virtualizer?.setStrength(clamped.toShort())
        }
        cachedState = cachedState.copy(
            isEnabled = true,
            virtualizerStrength = clamped,
            presetName = "Custom"
        )
        return cachedState
    }

    fun applyPreset(preset: EqualizerPreset): EqualizerState {
        val span = (cachedState.maxLevelMb - cachedState.minLevelMb) / 2f
        val updatedBands = cachedState.bands.mapIndexed { idx, band ->
            val ratio = preset.bandOffsetsRatio.getOrElse(idx) { 0f }
            val level = (ratio * span).toInt().coerceIn(cachedState.minLevelMb, cachedState.maxLevelMb)
            runCatching { equalizer?.setBandLevel(band.index.toShort(), level.toShort()) }
            band.copy(levelMb = level)
        }
        val shouldEnable = preset != EqualizerPreset.NORMAL
        runCatching { equalizer?.enabled = shouldEnable }
        runCatching {
            bassBoost?.enabled = shouldEnable && preset.bass > 0
            bassBoost?.setStrength(preset.bass.toShort())
        }
        runCatching {
            virtualizer?.enabled = shouldEnable && preset.virtualizer > 0
            virtualizer?.setStrength(preset.virtualizer.toShort())
        }
        cachedState = cachedState.copy(
            isEnabled = shouldEnable,
            presetName = preset.label,
            bands = updatedBands,
            bassBoostStrength = preset.bass,
            virtualizerStrength = preset.virtualizer
        )
        return cachedState
    }

    fun release() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        equalizer = null
        bassBoost = null
        virtualizer = null
        currentSessionId = 0
    }

    private fun defaultUnavailableState(note: String? = null): EqualizerState {
        val defaultFreqs = listOf(60, 230, 910, 3600, 14000)
        return EqualizerState(
            isAvailable = false,
            isEnabled = false,
            presetName = EqualizerPreset.NORMAL.label,
            bands = defaultFreqs.mapIndexed { idx, hz ->
                EqualizerBand(
                    index = idx,
                    frequencyHz = hz,
                    levelMb = 0,
                    label = FormatUtils.formatFrequency(hz)
                )
            },
            statusNote = note
        )
    }
}
