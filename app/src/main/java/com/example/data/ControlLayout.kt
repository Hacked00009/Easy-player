package com.example.data

import androidx.compose.runtime.Immutable

enum class ControlSlot(val label: String, val shortLabel: String) {
    TOP_BAR("Top Bar", "Top"),
    BOTTOM_BAR("Bottom Bar", "Bottom"),
    MENU("Three-Dot Menu", "Menu")
}

enum class PlayerControlAction(val label: String, val shortLabel: String) {
    ROTATE_LOCK("Auto-Rotate Lock", "Auto Rot"),
    ORIENTATION_FLIP("Horizontal / Vertical", "Flip"),
    EQUALIZER("Equalizer", "EQ"),
    ENHANCER("Video Enhancer", "Enhance"),
    SNAPSHOT("Screenshot", "Shot"),
    QUEUE("Playlist Queue", "Queue"),
    SCREEN_LOCK("Touch Lock", "Lock"),
    PIP("Picture-in-Picture", "PiP"),
    MUTE("Sound / Mute", "Sound"),
    DECODER("HW / SW Decoder", "Dec"),
    AUDIO_SUBTITLE("Audio & Subtitles", "Audio/Sub"),
    ASPECT_RATIO("Aspect Ratio", "Ratio")
}

@Immutable
data class PlayerControlLayout(
    val topBar: List<PlayerControlAction> = Default.topBar,
    val bottomBar: List<PlayerControlAction> = Default.bottomBar,
    val menu: List<PlayerControlAction> = Default.menu
) {
    fun listFor(slot: ControlSlot): List<PlayerControlAction> = when (slot) {
        ControlSlot.TOP_BAR -> topBar
        ControlSlot.BOTTOM_BAR -> bottomBar
        ControlSlot.MENU -> menu
    }

    fun slotOf(action: PlayerControlAction): ControlSlot = when {
        action in topBar -> ControlSlot.TOP_BAR
        action in bottomBar -> ControlSlot.BOTTOM_BAR
        else -> ControlSlot.MENU
    }

    fun moveAction(action: PlayerControlAction, targetSlot: ControlSlot): PlayerControlLayout {
        if (slotOf(action) == targetSlot) return this
        val newTop = topBar.filterNot { it == action }.toMutableList()
        val newBottom = bottomBar.filterNot { it == action }.toMutableList()
        val newMenu = menu.filterNot { it == action }.toMutableList()

        when (targetSlot) {
            ControlSlot.TOP_BAR -> newTop.add(action)
            ControlSlot.BOTTOM_BAR -> newBottom.add(action)
            ControlSlot.MENU -> newMenu.add(action)
        }
        return PlayerControlLayout(newTop, newBottom, newMenu)
    }

    fun shiftAction(action: PlayerControlAction, delta: Int): PlayerControlLayout {
        val slot = slotOf(action)
        val list = listFor(slot).toMutableList()
        val idx = list.indexOf(action)
        val targetIdx = idx + delta
        if (idx < 0 || targetIdx !in list.indices) return this
        val temp = list[targetIdx]
        list[targetIdx] = list[idx]
        list[idx] = temp
        return when (slot) {
            ControlSlot.TOP_BAR -> copy(topBar = list)
            ControlSlot.BOTTOM_BAR -> copy(bottomBar = list)
            ControlSlot.MENU -> copy(menu = list)
        }
    }

    fun serialize(): String {
        val t = topBar.joinToString(",") { it.name }
        val b = bottomBar.joinToString(",") { it.name }
        val m = menu.joinToString(",") { it.name }
        return "$t|$b|$m"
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
                PlayerControlAction.ORIENTATION_FLIP,
                PlayerControlAction.EQUALIZER
            ),
            menu = listOf(
                PlayerControlAction.ENHANCER,
                PlayerControlAction.SNAPSHOT,
                PlayerControlAction.QUEUE,
                PlayerControlAction.MUTE,
                PlayerControlAction.AUDIO_SUBTITLE,
                PlayerControlAction.ASPECT_RATIO
            )
        )

        fun deserialize(raw: String?): PlayerControlLayout {
            if (raw.isNullOrBlank()) return Default
            val parts = raw.split("|")
            if (parts.size != 3) return Default

            fun parseNames(segment: String): List<PlayerControlAction> {
                return segment.split(",")
                    .mapNotNull { token ->
                        val trimmed = token.trim()
                        if (trimmed.isEmpty()) null
                        else runCatching { PlayerControlAction.valueOf(trimmed) }.getOrNull()
                    }
            }

            val seen = mutableSetOf<PlayerControlAction>()
            fun dedup(list: List<PlayerControlAction>) = list.filter { seen.add(it) }

            val top = dedup(parseNames(parts[0]))
            val bottom = dedup(parseNames(parts[1]))
            val menu = dedup(parseNames(parts[2])).toMutableList()

            // Guarantee every action exists exactly once
            PlayerControlAction.entries.forEach { action ->
                if (seen.add(action)) {
                    menu.add(action)
                }
            }

            return PlayerControlLayout(
                topBar = top,
                bottomBar = bottom,
                menu = menu
            )
        }
    }
}
