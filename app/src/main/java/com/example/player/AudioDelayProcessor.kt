package com.example.player

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.abs

/**
 * Lightweight PCM AudioProcessor that applies real-time Audio Sync offset.
 * - Positive offset (delayMs > 0): delays audio cleanly via a bounded circular silence/PCM buffer.
 * - Negative offset (delayMs < 0): trims initial frames on transition to pull audio ahead of video.
 */
@OptIn(UnstableApi::class)
class AudioDelayProcessor : BaseAudioProcessor() {

    @Volatile
    private var requestedDelayMs: Long = 0L

    private var activeDelayMs: Long = 0L
    private var bytesPerFrame: Int = 4
    private var delayBuffer: ByteArray = ByteArray(0)
    private var writePos: Int = 0
    private var readPos: Int = 0
    private var bufferedBytes: Int = 0
    private var pendingSkipBytes: Int = 0

    fun setDelayMs(delayMs: Long) {
        val clamped = delayMs.coerceIn(-5000L, 5000L)
        requestedDelayMs = clamped
    }

    fun getDelayMs(): Long = requestedDelayMs

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        bytesPerFrame = (inputAudioFormat.channelCount * 2).coerceAtLeast(2)
        resetRingBuffer()
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val target = requestedDelayMs
        if (target != activeDelayMs) {
            val delta = target - activeDelayMs
            activeDelayMs = target
            if (target > 0L) {
                ensureBufferCapacity(target)
                if (delta > 0L && bytesPerFrame > 0) {
                    val silenceFrames = (inputAudioFormat.sampleRate * delta / 1000L).toInt().coerceAtLeast(0)
                    val silenceBytes = (silenceFrames * bytesPerFrame).coerceAtMost(delayBuffer.size - bufferedBytes)
                    repeat(silenceBytes) {
                        if (delayBuffer.isNotEmpty()) {
                            delayBuffer[writePos] = 0
                            writePos = (writePos + 1) % delayBuffer.size
                            bufferedBytes++
                        }
                    }
                }
            } else {
                // Switching to negative or zero offset: drain buffer and optionally skip samples to advance audio
                if (delta < 0L) {
                    val skipFrames = (inputAudioFormat.sampleRate * abs(delta) / 1000L).toInt().coerceAtLeast(0)
                    pendingSkipBytes = (skipFrames * bytesPerFrame).coerceAtMost(inputAudioFormat.sampleRate * bytesPerFrame * 2)
                }
                resetRingBuffer()
            }
        }

        // Fast pass-through when zero delay and buffer is empty
        if (activeDelayMs <= 0L && bufferedBytes == 0 && pendingSkipBytes <= 0) {
            val output = replaceOutputBuffer(remaining)
            output.put(inputBuffer)
            output.flip()
            return
        }

        // Handle advance skip burst
        if (pendingSkipBytes > 0) {
            val toSkip = minOf(pendingSkipBytes, remaining)
            val alignedSkip = toSkip - (toSkip % bytesPerFrame)
            if (alignedSkip > 0) {
                inputBuffer.position(inputBuffer.position() + alignedSkip)
                pendingSkipBytes -= alignedSkip
            } else {
                pendingSkipBytes = 0
            }
            val left = inputBuffer.remaining()
            if (left == 0) return
            val output = replaceOutputBuffer(left)
            output.put(inputBuffer)
            output.flip()
            return
        }

        // Delay ring-buffer mode
        val inSize = inputBuffer.remaining()
        if (delayBuffer.isEmpty()) {
            ensureBufferCapacity(activeDelayMs.coerceAtLeast(50L))
        }
        val targetBytes = msToBytes(activeDelayMs).coerceAtMost(delayBuffer.size)

        // Write incoming PCM into ring buffer
        val outEstimate = (bufferedBytes + inSize - targetBytes).coerceAtLeast(0)
        val alignedOut = outEstimate - (outEstimate % bytesPerFrame)
        val output = if (alignedOut > 0) replaceOutputBuffer(alignedOut) else null

        for (i in 0 until inSize) {
            val b = inputBuffer.get()
            if (bufferedBytes < delayBuffer.size) {
                delayBuffer[writePos] = b
                writePos = (writePos + 1) % delayBuffer.size
                bufferedBytes++
            } else if (output != null && output.hasRemaining()) {
                output.put(delayBuffer[readPos])
                delayBuffer[writePos] = b
                readPos = (readPos + 1) % delayBuffer.size
                writePos = (writePos + 1) % delayBuffer.size
            }
        }

        if (output != null) {
            while (output.hasRemaining() && bufferedBytes > targetBytes) {
                output.put(delayBuffer[readPos])
                readPos = (readPos + 1) % delayBuffer.size
                bufferedBytes--
            }
            output.flip()
        }
    }

    override fun onFlush() {
        resetRingBuffer()
        pendingSkipBytes = 0
        activeDelayMs = 0L
    }

    override fun onReset() {
        resetRingBuffer()
        delayBuffer = ByteArray(0)
        pendingSkipBytes = 0
        activeDelayMs = 0L
    }

    private fun msToBytes(ms: Long): Int {
        val frames = (inputAudioFormat.sampleRate * ms.coerceAtLeast(0L) / 1000L).toInt()
        return frames * bytesPerFrame
    }

    private fun ensureBufferCapacity(ms: Long) {
        val needed = (msToBytes(ms) + inputAudioFormat.sampleRate * bytesPerFrame / 2)
            .coerceAtMost(inputAudioFormat.sampleRate * bytesPerFrame * 6)
        if (delayBuffer.size < needed) {
            val newBuf = ByteArray(needed.coerceAtLeast(bytesPerFrame * 256))
            var idx = 0
            while (idx < bufferedBytes && idx < newBuf.size) {
                newBuf[idx] = delayBuffer[readPos]
                readPos = (readPos + 1) % delayBuffer.size
                idx++
            }
            delayBuffer = newBuf
            readPos = 0
            writePos = idx % delayBuffer.size
            bufferedBytes = idx
        }
    }

    private fun resetRingBuffer() {
        readPos = 0
        writePos = 0
        bufferedBytes = 0
    }
}
