package com.example.data

import androidx.compose.runtime.Immutable

enum class ControlSlot(val label: String, val shortLabel: String) {
    TOP_BAR("Top Bar", "Top"),
    BOTTOM_BAR("Bottom Bar", "Bottom")
}

/**
 * Optional shortcut logos that users can drag onto the Top Bar or Bottom Bar.
 * ALL actions ALWAYS remain compulsory inside the Three-Dot Menu so nothing is ever lost.
 * Audio/Subtitle and Aspect Ratio are permanently anchored just above the bottom strip.
 */
enum class PlayerControlAction(val label: String, val shortLabel: String) {
    ROTATE_LOCK("Rotate Lock", "Rotate"),
    ENHANCER("Video Enhancer", "Enhance"),
    EQUALIZER("Equalizer", "EQ"),
    DECODER("HW / SW Decoder", "HW/SW"),
    SCREEN_LOCK("Touch Lock", "Lock"),
    PIP("Picture-in-Picture", "PiP"),
    SNAPSHOT("Screenshot", "Shot"),
    QUEUE("Playlist Queue", "Queue"),
    MUTE("Sound / Mute", "Sound")
}

@Immutable
data class PlayerControlLayout(
    val topBar: List<PlayerControlAction> = Default.topBar,
    val bottomBar: List<PlayerControlAction> = Default.bottomBar
) {
    /** Menu always contains every action compulsorily. */
    val menuActions: List<PlayerControlAction>
        get() = PlayerControlAction.entries

    fun listFor(slot: ControlSlot): List<PlayerControlAction> = when (slot) {
        ControlSlot.TOP_BAR -> topBar
        ControlSlot.BOTTOM_BAR -> bottomBar
    }

    fun slotOf(action: PlayerControlAction): ControlSlot? = when {
        action in topBar -> ControlSlot.TOP_BAR
        action in bottomBar -> ControlSlot.BOTTOM_BAR
        else -> null
    }

    fun addOrMoveToBar(
        action: PlayerControlAction,
        targetSlot: ControlSlot,
        insertIndex: Int? = null
    ): PlayerControlLayout {
        val newTop = topBar.filterNot { it == action }.toMutableList()
        val newBottom = bottomBar.filterNot { it == action }.toMutableList()
        val targetList = if (targetSlot == ControlSlot.TOP_BAR) newTop else newBottom
        val safeIdx = (insertIndex ?: targetList.size).coerceIn(0, targetList.size)
        targetList.add(safeIdx, action)
        return PlayerControlLayout(topBar = newTop, bottomBar = newBottom)
    }

    fun removeFromBar(action: PlayerControlAction, slot: ControlSlot): PlayerControlLayout {
        return when (slot) {
            ControlSlot.TOP_BAR -> copy(topBar = topBar.filterNot { it == action })
            ControlSlot.BOTTOM_BAR -> copy(bottomBar = bottomBar.filterNot { it == action })
        }
    }

    fun reorderBar(slot: ControlSlot, fromIndex: Int, toIndex: Int): PlayerControlLayout {
        val list = listFor(slot).toMutableList()
        if (fromIndex !in list.indices || toIndex !in list.indices || fromIndex == toIndex) return this
        val item = list.removeAt(fromIndex)
        list.add(toIndex, item)
        return when (slot) {
            ControlSlot.TOP_BAR -> copy(topBar = list)
            ControlSlot.BOTTOM_BAR -> copy(bottomBar = list)
        }
    }

    fun serialize(): String {
        val t = topBar.joinToString(",") { it.name }
        val b = bottomBar.joinToString(",") { it.name }
        return "$t|$b"
    }

    companion object {
        val Default = PlayerControlLayout(
            topBar = listOf(
                PlayerControlAction.DECODER,
                PlayerControlAction.SCREEN_LOCK,
                PlayerControlAction.PIP
            ),
            bottomBar = listOf(
                PlayerControlAction.ROTATE_LOCK,
                PlayerControlAction.ENHANCER,
                PlayerControlAction.EQUALIZER
            )
        )

        fun deserialize(raw: String?): PlayerControlLayout {
            if (raw.isNullOrBlank()) return Default
            val parts = raw.split("|")
            if (parts.size < 2) return Default

            fun parseNames(segment: String): List<PlayerControlAction> {
                return segment.split(",")
                    .mapNotNull { token ->
                        val trimmed = token.trim()
                        if (trimmed.isEmpty()) null
                        else runCatching { PlayerControlAction.valueOf(trimmed) }.getOrNull()
                    }
            }

            val seen = mutableSetOf<PlayerControlAction>()
            val top = parseNames(parts[0]).filter { seen.add(it) }
            val bottom = parseNames(parts[1]).filter { seen.add(it) }

            return PlayerControlLayout(topBar = top, bottomBar = bottom)
        }
    }
}
