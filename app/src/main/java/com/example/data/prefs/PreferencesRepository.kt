package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.AccentColorOption
import com.example.data.DecoderMode
import com.example.data.DefaultLibraryView
import com.example.data.SortOption
import com.example.data.SubtitleStyle
import com.example.data.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.easyPlayerDataStore: DataStore<Preferences> by preferencesDataStore(name = "easy_player_prefs")

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accentColor: AccentColorOption = AccentColorOption.BLUE,
    val defaultDecoder: DecoderMode = DecoderMode.HW,
    val sortOption: SortOption = SortOption.DATE_NEWEST,
    val autoHideTimeoutMs: Long = 3500L,
    val doubleTapSeekSec: Int = 10,
    val subtitleStyle: SubtitleStyle = SubtitleStyle(),
    val showHiddenMedia: Boolean = false,
    val defaultLibraryView: DefaultLibraryView = DefaultLibraryView.FOLDERS,
    val controlLayout: com.example.data.PlayerControlLayout = com.example.data.PlayerControlLayout.Default
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_COLOR = stringPreferencesKey("accent_color")
        val DEFAULT_DECODER = stringPreferencesKey("default_decoder")
        val SORT_OPTION = stringPreferencesKey("sort_option")
        val AUTO_HIDE_MS = longPreferencesKey("auto_hide_ms")
        val DOUBLE_TAP_SEC = intPreferencesKey("double_tap_sec")
        val SUB_FONT_SIZE = floatPreferencesKey("sub_font_size")
        val SUB_COLOR_INDEX = intPreferencesKey("sub_color_index")
        val SUB_BG_ALPHA = floatPreferencesKey("sub_bg_alpha")
        val SHOW_HIDDEN = booleanPreferencesKey("show_hidden")
        val DEFAULT_LIBRARY_VIEW = stringPreferencesKey("default_library_view")
        val CONTROL_LAYOUT = stringPreferencesKey("control_layout")
    }

    val preferencesFlow: Flow<UserPreferences> = context.easyPlayerDataStore.data.map { prefs ->
        val theme = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM
        val accent = prefs[Keys.ACCENT_COLOR]?.let { runCatching { AccentColorOption.valueOf(it) }.getOrNull() } ?: AccentColorOption.BLUE
        val decoder = prefs[Keys.DEFAULT_DECODER]?.let { runCatching { DecoderMode.valueOf(it) }.getOrNull() } ?: DecoderMode.HW
        val sort = prefs[Keys.SORT_OPTION]?.let { runCatching { SortOption.valueOf(it) }.getOrNull() } ?: SortOption.DATE_NEWEST
        val defaultView = prefs[Keys.DEFAULT_LIBRARY_VIEW]?.let { runCatching { DefaultLibraryView.valueOf(it) }.getOrNull() } ?: DefaultLibraryView.FOLDERS
        UserPreferences(
            themeMode = theme,
            accentColor = accent,
            defaultDecoder = decoder,
            sortOption = sort,
            autoHideTimeoutMs = prefs[Keys.AUTO_HIDE_MS] ?: 3500L,
            doubleTapSeekSec = prefs[Keys.DOUBLE_TAP_SEC] ?: 10,
            subtitleStyle = SubtitleStyle(
                fontSizeSp = prefs[Keys.SUB_FONT_SIZE] ?: 18f,
                colorIndex = prefs[Keys.SUB_COLOR_INDEX] ?: 0,
                backgroundAlpha = prefs[Keys.SUB_BG_ALPHA] ?: 0.55f
            ),
            showHiddenMedia = prefs[Keys.SHOW_HIDDEN] ?: false,
            defaultLibraryView = defaultView,
            controlLayout = com.example.data.PlayerControlLayout.deserialize(prefs[Keys.CONTROL_LAYOUT])
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.easyPlayerDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAccentColor(option: AccentColorOption) {
        context.easyPlayerDataStore.edit { it[Keys.ACCENT_COLOR] = option.name }
    }

    suspend fun setDefaultDecoder(mode: DecoderMode) {
        context.easyPlayerDataStore.edit { it[Keys.DEFAULT_DECODER] = mode.name }
    }

    suspend fun setSortOption(option: SortOption) {
        context.easyPlayerDataStore.edit { it[Keys.SORT_OPTION] = option.name }
    }

    suspend fun setAutoHideTimeoutMs(timeoutMs: Long) {
        context.easyPlayerDataStore.edit { it[Keys.AUTO_HIDE_MS] = timeoutMs }
    }

    suspend fun setDoubleTapSeekSec(seconds: Int) {
        context.easyPlayerDataStore.edit { it[Keys.DOUBLE_TAP_SEC] = seconds }
    }

    suspend fun setShowHiddenMedia(show: Boolean) {
        context.easyPlayerDataStore.edit { it[Keys.SHOW_HIDDEN] = show }
    }

    suspend fun setDefaultLibraryView(view: DefaultLibraryView) {
        context.easyPlayerDataStore.edit { it[Keys.DEFAULT_LIBRARY_VIEW] = view.name }
    }

    suspend fun setSubtitleStyle(style: SubtitleStyle) {
        context.easyPlayerDataStore.edit {
            it[Keys.SUB_FONT_SIZE] = style.fontSizeSp
            it[Keys.SUB_COLOR_INDEX] = style.colorIndex
            it[Keys.SUB_BG_ALPHA] = style.backgroundAlpha
        }
    }

    suspend fun setControlLayout(layout: com.example.data.PlayerControlLayout) {
        context.easyPlayerDataStore.edit {
            it[Keys.CONTROL_LAYOUT] = layout.serialize()
        }
    }
}
