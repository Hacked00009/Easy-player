package com.example.player

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader

data class TimedSubtitleCue(
    val startMs: Long,
    val endMs: Long,
    val text: String
)

/**
 * Parses .srt and .vtt external subtitles for millisecond-accurate forward & backward sync offsets.
 */
object SubtitleSyncParser {

    private val timeRegex = Regex(
        """(\d{1,2}):(\d{2}):(\d{2})[,.](\d{3})\s*-->\s*(\d{1,2}):(\d{2}):(\d{2})[,.](\d{3})"""
    )
    private val shortVttRegex = Regex(
        """(\d{2}):(\d{2})[,.](\d{3})\s*-->\s*(\d{2}):(\d{2})[,.](\d{3})"""
    )
    private val tagRegex = Regex("""<[^>]*>|\{\\[^}]*\}""")

    suspend fun parseFromUri(context: Context, uri: Uri): List<TimedSubtitleCue> = withContext(Dispatchers.IO) {
        val cues = mutableListOf<TimedSubtitleCue>()
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val reader = BufferedReader(InputStreamReader(stream, Charsets.UTF_8))
                val lines = reader.readLines()
                var i = 0
                while (i < lines.size) {
                    val line = lines[i].trim()
                    val match = timeRegex.find(line)
                    val shortMatch = if (match == null) shortVttRegex.find(line) else null

                    if (match != null || shortMatch != null) {
                        val startMs: Long
                        val endMs: Long
                        if (match != null) {
                            val g = match.groupValues
                            startMs = toMs(g[1].toLong(), g[2].toLong(), g[3].toLong(), g[4].toLong())
                            endMs = toMs(g[5].toLong(), g[6].toLong(), g[7].toLong(), g[8].toLong())
                        } else {
                            val g = shortMatch!!.groupValues
                            startMs = toMs(0L, g[1].toLong(), g[2].toLong(), g[3].toLong())
                            endMs = toMs(0L, g[4].toLong(), g[5].toLong(), g[6].toLong())
                        }

                        val textBuilder = StringBuilder()
                        i++
                        while (i < lines.size && lines[i].isNotBlank()) {
                            if (textBuilder.isNotEmpty()) textBuilder.append('\n')
                            textBuilder.append(lines[i].replace(tagRegex, "").trim())
                            i++
                        }
                        val clean = textBuilder.toString().trim()
                        if (clean.isNotEmpty() && endMs >= startMs) {
                            cues.add(TimedSubtitleCue(startMs, endMs, clean))
                        }
                    }
                    i++
                }
            }
        }
        cues
    }

    fun findActiveCue(cues: List<TimedSubtitleCue>, positionMs: Long, offsetMs: Long): String {
        if (cues.isEmpty()) return ""
        // Positive offsetMs delays subtitles (shows later in playback), so query earlier timestamp
        val lookupMs = positionMs - offsetMs
        val active = cues.filter { lookupMs in it.startMs..it.endMs }
        return active.joinToString("\n") { it.text }
    }

    private fun toMs(h: Long, m: Long, s: Long, ms: Long): Long {
        return h * 3_600_000L + m * 60_000L + s * 1_000L + ms
    }
}
