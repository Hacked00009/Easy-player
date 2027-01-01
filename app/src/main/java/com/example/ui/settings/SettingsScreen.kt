package com.example.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AccentColorOption
import com.example.data.DecoderMode
import com.example.data.DefaultLibraryView
import com.example.data.PlayerControlAction
import com.example.data.SubtitleStyle
import com.example.data.ThemeMode
import com.example.data.prefs.UserPreferences
import com.example.ui.theme.LocalGlassPalette

@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    onBack: () -> Unit,
    onThemeChange: (ThemeMode) -> Unit,
    onAccentColorChange: (AccentColorOption) -> Unit,
    onDefaultDecoderChange: (DecoderMode) -> Unit,
    onAutoHideTimeoutChange: (Long) -> Unit,
    onDoubleTapSeekChange: (Int) -> Unit,
    onShowHiddenChange: (Boolean) -> Unit,
    onDefaultLibraryViewChange: (DefaultLibraryView) -> Unit,
    onSubtitleStyleChange: (SubtitleStyle) -> Unit,
    onRescanVideos: () -> Unit,
    onBrowseFolder: () -> Unit,
    onCustomizeOnPlayerScreen: () -> Unit
) {
    val palette = LocalGlassPalette.current
    val accent = MaterialTheme.colorScheme.secondary

    BackHandler(onBack = onBack)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("settings_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Column {
                        Text(
                            text = "EASY PLAYER",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent
                        )
                        Text(
                            text = "Settings",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }

                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    // Appearance
                    item {
                        SettingsCard(title = "Appearance") {
                            Text(
                                text = "Theme",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ThemeMode.entries.forEach { mode ->
                                    SelectableChip(
                                        label = mode.label,
                                        selected = preferences.themeMode == mode,
                                        accent = accent,
                                        onClick = { onThemeChange(mode) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            Spacer(Modifier.height(16.dp))
                            Text(
                                text = "Secondary Accent Color",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Used only for key highlights like the seek bar, header indicator, and active markers.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.onGlassMuted
                            )
                            Spacer(Modifier.height(10.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(AccentColorOption.entries) { option ->
                                    val selected = preferences.accentColor == option
                                    val swatchColor = if (!palette.isDark && option == AccentColorOption.SILVER) {
                                        Color(0xFF0A0A0A)
                                    } else {
                                        Color(option.colorHex)
                                    }
                                    Surface(
                                        onClick = { onAccentColorChange(option) },
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (selected) swatchColor.copy(alpha = 0.14f) else MaterialTheme.colorScheme.background,
                                        border = BorderStroke(
                                            width = if (selected) 1.5.dp else 1.dp,
                                            color = if (selected) swatchColor else MaterialTheme.colorScheme.outlineVariant
                                        ),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("accent_option_${option.name.lowercase()}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(20.dp)
                                                    .clip(CircleShape)
                                                    .background(swatchColor)
                                                    .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (selected) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Check,
                                                        contentDescription = null,
                                                        tint = if (option == AccentColorOption.SILVER || option == AccentColorOption.AMBER) Color.Black else Color.White,
                                                        modifier = Modifier.size(13.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = option.label,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Library & Folders
                    item {
                        SettingsCard(title = "Library & Folders") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    onClick = onRescanVideos,
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.background,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("settings_rescan_button")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                        modifier = Modifier.padding(horizontal = 10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Refresh,
                                            contentDescription = null,
                                            tint = accent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "Scan Videos",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                                Surface(
                                    onClick = onBrowseFolder,
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.background,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("settings_add_folder_button")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                        modifier = Modifier.padding(horizontal = 10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.CreateNewFolder,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "Add Folder",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.height(14.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onShowHiddenChange(!preferences.showHiddenMedia) }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Show hidden folders",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Include folders starting with a dot when scanning.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.onGlassMuted
                                    )
                                }
                                Switch(
                                    checked = preferences.showHiddenMedia,
                                    onCheckedChange = onShowHiddenChange,
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.White,
                                        checkedTrackColor = accent
                                    )
                                )
                            }

                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = "Default Home View",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Choose which tab opens first when launching Easy player.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.onGlassMuted
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                DefaultLibraryView.entries.forEach { view ->
                                    SelectableChip(
                                        label = view.label,
                                        selected = preferences.defaultLibraryView == view,
                                        accent = accent,
                                        onClick = { onDefaultLibraryViewChange(view) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("default_view_${view.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }

                    // Playback & Decoder
                    item {
                        SettingsCard(title = "Playback & Decoder") {
                            Text(
                                text = "Default Decoder",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Hardware (HW) is recommended for smooth battery-friendly playback.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.onGlassMuted
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                DecoderMode.entries.forEach { mode ->
                                    SelectableChip(
                                        label = "${mode.badge} (${if (mode == DecoderMode.HW) "Default" else "Fallback"})",
                                        selected = preferences.defaultDecoder == mode,
                                        accent = accent,
                                        onClick = { onDefaultDecoderChange(mode) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            Spacer(Modifier.height(16.dp))
                            Text(
                                text = "Controls Auto-Hide Delay",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(2000L to "2s", 3500L to "3.5s", 5000L to "5s", 7000L to "7s").forEach { (ms, label) ->
                                    SelectableChip(
                                        label = label,
                                        selected = preferences.autoHideTimeoutMs == ms,
                                        accent = accent,
                                        onClick = { onAutoHideTimeoutChange(ms) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            Spacer(Modifier.height(16.dp))
                            Text(
                                text = "Double-Tap Seek Step",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Double-tap left or right to jump instantly, and keep tapping to skip further.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.onGlassMuted
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(5, 10, 15, 30).forEach { sec ->
                                    SelectableChip(
                                        label = "${sec}s",
                                        selected = preferences.doubleTapSeekSec == sec,
                                        accent = accent,
                                        onClick = { onDoubleTapSeekChange(sec) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    // Player Controls Layout Customization
                    item {
                        val layout = preferences.controlLayout
                        SettingsCard(title = "Player Controls Layout") {
                            Text(
                                text = "Drag and drop logos directly on the player screen to pin shortcuts on the Top or Bottom Bar. All logos remain compulsory in Menu, and Audio/Sub & Aspect Ratio stay fixed above the bottom strip.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.onGlassMuted
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(
                                    "Top Bar" to "${layout.topBar.size}",
                                    "Bottom Bar" to "${layout.bottomBar.size}",
                                    "Menu (All)" to "${PlayerControlAction.entries.size}"
                                ).forEach { (slotName, countText) ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.background,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp)
                                        ) {
                                            Text(
                                                text = countText,
                                                style = MaterialTheme.typography.titleLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = accent
                                            )
                                            Text(
                                                text = slotName,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.onGlassMuted
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            Surface(
                                onClick = onCustomizeOnPlayerScreen,
                                shape = RoundedCornerShape(12.dp),
                                color = accent.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, accent),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("settings_customize_controls_button")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 14.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Tune,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Customize on Player Screen",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    // Default Subtitle Style
                    item {
                        SettingsCard(title = "Subtitles") {
                            val sub = preferences.subtitleStyle
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Default Font Size", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                                Text("${sub.fontSizeSp.toInt()} sp", style = MaterialTheme.typography.labelMedium, color = accent)
                            }
                            Slider(
                                value = sub.fontSizeSp,
                                onValueChange = { onSubtitleStyleChange(sub.copy(fontSizeSp = it)) },
                                valueRange = 13f..30f,
                                colors = SliderDefaults.colors(
                                    thumbColor = accent,
                                    activeTrackColor = accent
                                )
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Background Opacity", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                                Text("${(sub.backgroundAlpha * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = accent)
                            }
                            Slider(
                                value = sub.backgroundAlpha,
                                onValueChange = { onSubtitleStyleChange(sub.copy(backgroundAlpha = it)) },
                                valueRange = 0f..0.9f,
                                colors = SliderDefaults.colors(
                                    thumbColor = accent,
                                    activeTrackColor = accent
                                )
                            )
                        }
                    }

                    // About
                    item {
                        SettingsCard(title = "About") {
                            Text(
                                text = "Easy player • Version 1.0",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Classic monochrome cinema player with hardware & software decoding, hold-and-slide speed lock, audio/subtitle sync, equalizer, and video enhancement.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.onGlassMuted
                            )
                        }
                        Spacer(Modifier.height(24.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    val accent = MaterialTheme.colorScheme.secondary
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(14.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(accent)
                )
                Text(
                    text = title.uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
            }
            content()
        }
    }
}

@Composable
private fun SelectableChip(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.background,
        border = BorderStroke(
            1.dp,
            if (selected) accent else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier.height(48.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 8.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}
