package com.example.data

import androidx.compose.runtime.Immutable

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    DARK("Dark"),
    LIGHT("Light");

    fun next(): ThemeMode = when (this) {
        SYSTEM -> DARK
        DARK -> LIGHT
        LIGHT -> SYSTEM
    }
}

enum class DecoderMode(val badge: String, val label: String) {
    HW("HW", "Hardware Decoder"),
    SW("SW", "Software Decoder");

    fun toggle(): DecoderMode = if (this == HW) SW else HW
}

enum class SortOption(val label: String) {
    DATE_NEWEST("Newest"),
    NAME_ASC("Name A–Z"),
    DURATION_DESC("Longest"),
    SIZE_DESC("Largest")
}

enum class AspectRatioMode(val label: String, val shortLabel: String, val ratioValue: Float?) {
    DEFAULT("Default", "Default", null),
    BEST_FIT("Best Fit", "Fit", null),
    STRETCH("Stretch", "Stretch", null),
    FIT_SCREEN("Fit Screen", "Screen", null),
    FULL_SCREEN("Full Screen", "Full", null),
    RATIO_16_9("16:9 Cinema", "16:9", 16f / 9f),
    RATIO_4_3("4:3 Classic", "4:3", 4f / 3f),
    RATIO_18_9("18:9 Wide", "18:9", 18f / 9f),
    RATIO_21_9("21:9 Ultra", "21:9", 21f / 9f);

    fun next(): AspectRatioMode {
        val values = entries
        return values[(ordinal + 1) % values.size]
    }
}

enum class EnhancerPreset(
    val label: String,
    val brightness: Float,
    val contrast: Float,
    val saturation: Float,
    val clarity: Float
) {
    STANDARD("Standard", 0f, 1f, 1f, 0f),
    CINEMA("Cinema", -0.04f, 1.18f, 1.08f, 0.25f),
    VIVID("Vivid", 0.05f, 1.14f, 1.38f, 0.35f),
    NIGHT("Night", 0.14f, 1.06f, 0.92f, 0.1f),
    MONO("Classic B&W", 0.02f, 1.24f, 0f, 0.3f)
}

@Immutable
data class EnhancerSettings(
    val enabled: Boolean = false,
    val presetName: String = EnhancerPreset.STANDARD.label,
    val brightness: Float = 0f,    // -0.4f .. +0.4f
    val contrast: Float = 1f,      // 0.6f .. 1.6f
    val saturation: Float = 1f,    // 0f .. 2.0f
    val clarity: Float = 0f        // 0f .. 1f (subtle highlight/contrast pop)
) {
    val isActive: Boolean
        get() = enabled && (brightness != 0f || contrast != 1f || saturation != 1f || clarity != 0f)
}

enum class EqualizerPreset(val label: String, val bandOffsetsRatio: List<Float>, val bass: Int, val virtualizer: Int) {
    NORMAL("Normal", listOf(0f, 0f, 0f, 0f, 0f), 0, 0),
    BASS("Bass", listOf(0.65f, 0.42f, 0f, -0.08f, 0.1f), 750, 200),
    CINEMA("Cinema", listOf(0.45f, 0.2f, 0.1f, 0.25f, 0.38f), 450, 620),
    VOCAL("Vocal", listOf(-0.2f, 0.15f, 0.62f, 0.48f, 0.12f), 100, 150),
    ROCK("Rock", listOf(0.55f, 0.22f, -0.15f, 0.35f, 0.58f), 400, 350),
    TREBLE("Treble", listOf(-0.15f, -0.05f, 0.18f, 0.52f, 0.72f), 0, 220)
}

@Immutable
data class EqualizerBand(
    val index: Int,
    val frequencyHz: Int,
    val levelMb: Int,
    val label: String
)

@Immutable
data class EqualizerState(
    val isAvailable: Boolean = false,
    val isEnabled: Boolean = false,
    val presetName: String = EqualizerPreset.NORMAL.label,
    val minLevelMb: Int = -1500,
    val maxLevelMb: Int = 1500,
    val bands: List<EqualizerBand> = emptyList(),
    val bassBoostStrength: Int = 0,     // 0..1000
    val virtualizerStrength: Int = 0,   // 0..1000
    val statusNote: String? = null
)

@Immutable
data class SubtitleStyle(
    val fontSizeSp: Float = 18f,
    val colorIndex: Int = 0,        // 0=White, 1=Warm Yellow, 2=Cyan, 3=Soft Gray
    val backgroundAlpha: Float = 0.55f
)

@Immutable
data class TrackOption(
    val id: String,
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String,
    val language: String,
    val languageCode: String = "",
    val codecInfo: String,
    val isSelected: Boolean,
    val isSupported: Boolean
)

@Immutable
data class VideoItem(
    val id: String,
    val uriString: String,
    val title: String,
    val folderName: String,
    val folderPath: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val dateAddedSec: Long,
    val mimeType: String,
    val resumePositionMs: Long = 0L,
    val isCompleted: Boolean = false
) {
    val progressFraction: Float
        get() = if (durationMs > 0L) (resumePositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
}

@Immutable
data class FolderGroup(
    val name: String,
    val path: String,
    val videos: List<VideoItem>,
    val totalDurationMs: Long,
    val totalSizeBytes: Long,
    val coverUriString: String
)

enum class SleepTimerOption(val label: String, val minutes: Int?) {
    OFF("Off", null),
    MIN_15("15 min", 15),
    MIN_30("30 min", 30),
    MIN_45("45 min", 45),
    MIN_60("60 min", 60),
    END_OF_VIDEO("End of video", -1)
}

enum class AccentColorOption(val label: String, val colorHex: Long) {
    RED("Red", 0xFFE50914),
    AMBER("Amber", 0xFFF59E0B),
    BLUE("Blue", 0xFF3B82F6),
    EMERALD("Emerald", 0xFF10B981),
    SILVER("Mono", 0xFFD4D4D4)
}

enum class OrientationOption(val label: String) {
    AUTO("Auto"),
    LANDSCAPE("Landscape"),
    PORTRAIT("Portrait")
}

enum class DefaultLibraryView(val label: String) {
    FOLDERS("Folders"),
    VIDEOS("Videos")
}

enum class PlayerPopup {
    NONE,
    ASPECT_RATIO,
    AUDIO_SUBTITLE,
    EQUALIZER,
    ENHANCER,
    DECODER,
    MORE_TOOLS,
    QUEUE,
    CUSTOMIZE
}
