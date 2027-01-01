package com.example.ui.library

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DefaultLibraryView
import com.example.data.FolderGroup
import com.example.data.SortOption
import com.example.data.ThemeMode
import com.example.data.VideoItem
import com.example.data.db.EasyPlayerDatabase
import com.example.data.db.VideoHistoryEntity
import com.example.data.media.MediaRepository
import com.example.data.prefs.PreferencesRepository
import com.example.data.prefs.UserPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class LibraryTab {
    VIDEOS,
    FOLDERS
}

data class LibraryUiState(
    val isScanning: Boolean = false,
    val hasMediaPermission: Boolean = false,
    val permissionRequested: Boolean = false,
    val activeTab: LibraryTab = LibraryTab.FOLDERS,
    val selectedFolder: String? = null,
    val searchQuery: String = "",
    val isSearchOpen: Boolean = false,
    val sortOption: SortOption = SortOption.DATE_NEWEST,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val videos: List<VideoItem> = emptyList(),
    val folders: List<FolderGroup> = emptyList(),
    val continueWatching: List<VideoItem> = emptyList(),
    val statusBanner: String? = null
)

class LibraryViewModel(application: Application) : AndroidViewModel(application) {

    private val mediaRepository = MediaRepository(application)
    private val bundledDemoVideo: VideoItem by lazy { mediaRepository.buildBundledDemoVideo() }
    private val historyDao = EasyPlayerDatabase.getInstance(application).videoHistoryDao()
    private val prefsRepo = PreferencesRepository(application)

    private val scannedVideos = MutableStateFlow<List<VideoItem>>(emptyList())
    private val pickedVideos = MutableStateFlow<List<VideoItem>>(emptyList())
    private val isScanning = MutableStateFlow(false)
    private val hasPermission = MutableStateFlow(false)
    private val permissionRequested = MutableStateFlow(false)
    private val activeTab = MutableStateFlow(LibraryTab.FOLDERS)
    private val selectedFolder = MutableStateFlow<String?>(null)
    private val searchQuery = MutableStateFlow("")
    private val isSearchOpen = MutableStateFlow(false)
    private val statusBanner = MutableStateFlow<String?>(null)

    init {
        viewModelScope.launch {
            val savedView = prefsRepo.preferencesFlow.first().defaultLibraryView
            if (selectedFolder.value == null) {
                activeTab.value = if (savedView == DefaultLibraryView.VIDEOS) LibraryTab.VIDEOS else LibraryTab.FOLDERS
            }
        }
    }

    val preferencesFlow: StateFlow<UserPreferences> = prefsRepo.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserPreferences())

    private data class CoreMediaState(
        val scanned: List<VideoItem>,
        val picked: List<VideoItem>,
        val history: List<VideoHistoryEntity>,
        val scanning: Boolean,
        val hasPerm: Boolean
    )

    private data class FilterState(
        val tab: LibraryTab,
        val folder: String?,
        val query: String,
        val searchOpen: Boolean,
        val prefs: UserPreferences,
        val permReq: Boolean,
        val banner: String?
    )

    private val coreMediaFlow = combine(
        scannedVideos,
        pickedVideos,
        historyDao.observeAllHistory(),
        isScanning,
        hasPermission
    ) { scanned, picked, history, scanning, perm ->
        CoreMediaState(scanned, picked, history, scanning, perm)
    }

    private val filterFlow = combine(
        activeTab,
        selectedFolder,
        searchQuery,
        isSearchOpen,
        prefsRepo.preferencesFlow
    ) { tab, folder, query, searchOpen, prefs ->
        FilterState(tab, folder, query, searchOpen, prefs, false, null)
    }.combine(combine(permissionRequested, statusBanner) { r, b -> r to b }) { f, (r, b) ->
        f.copy(permReq = r, banner = b)
    }

    val uiState: StateFlow<LibraryUiState> = combine(coreMediaFlow, filterFlow) { media, filter ->
        val historyMap = media.history.associateBy { it.uriString }

        // Merge MediaStore + user-picked SAF videos (deduplicated by URI).
        // When no device videos are available (such as in a preview phone), include the built-in multi-language demo clip.
        val mergedByUri = LinkedHashMap<String, VideoItem>()
        media.picked.forEach { mergedByUri[it.uriString] = it }
        media.scanned.forEach { mergedByUri[it.uriString] = it }
        if (mergedByUri.isEmpty()) {
            mergedByUri[bundledDemoVideo.uriString] = bundledDemoVideo
        }

        val enriched = mergedByUri.values.map { item ->
            val h = historyMap[item.uriString]
            if (h != null) {
                item.copy(
                    resumePositionMs = h.positionMs,
                    durationMs = if (item.durationMs > 0L) item.durationMs else h.durationMs,
                    isCompleted = h.isCompleted
                )
            } else {
                item
            }
        }

        val sorted = when (filter.prefs.sortOption) {
            SortOption.DATE_NEWEST -> enriched.sortedByDescending { it.dateAddedSec }
            SortOption.NAME_ASC -> enriched.sortedBy { it.title.lowercase() }
            SortOption.DURATION_DESC -> enriched.sortedByDescending { it.durationMs }
            SortOption.SIZE_DESC -> enriched.sortedByDescending { it.sizeBytes }
        }

        val queryLower = filter.query.trim().lowercase()
        val filteredVideos = sorted.filter { item ->
            val matchesHidden = filter.prefs.showHiddenMedia || !item.folderName.startsWith(".")
            val matchesFolder = filter.folder == null || item.folderName == filter.folder
            val matchesQuery = queryLower.isEmpty() ||
                item.title.lowercase().contains(queryLower) ||
                item.folderName.lowercase().contains(queryLower)
            matchesHidden && matchesFolder && matchesQuery
        }

        val folderGroups = sorted
            .filter { filter.prefs.showHiddenMedia || !it.folderName.startsWith(".") }
            .groupBy { it.folderName }
            .entries
            .map { (name, items) ->
                FolderGroup(
                    name = name,
                    path = items.firstOrNull()?.folderPath ?: name,
                    videos = items,
                    totalDurationMs = items.sumOf { it.durationMs },
                    totalSizeBytes = items.sumOf { it.sizeBytes },
                    coverUriString = items.firstOrNull()?.uriString.orEmpty()
                )
            }
            .filter { group ->
                queryLower.isEmpty() || group.name.lowercase().contains(queryLower)
            }
            .sortedBy { it.name.lowercase() }

        val continueList = media.history
            .filter { !it.isCompleted && it.positionMs > 1_500L }
            .sortedByDescending { it.lastPlayedAtMs }
            .take(8)
            .mapNotNull { h ->
                mergedByUri[h.uriString]?.copy(
                    resumePositionMs = h.positionMs,
                    durationMs = if (h.durationMs > 0L) h.durationMs else mergedByUri[h.uriString]?.durationMs ?: 0L,
                    isCompleted = h.isCompleted
                ) ?: VideoItem(
                    id = "hist_${h.uriString.hashCode()}",
                    uriString = h.uriString,
                    title = h.title,
                    folderName = h.folderName,
                    folderPath = h.folderName,
                    durationMs = h.durationMs,
                    sizeBytes = 0L,
                    width = 0,
                    height = 0,
                    dateAddedSec = h.lastPlayedAtMs / 1000L,
                    mimeType = "video/*",
                    resumePositionMs = h.positionMs,
                    isCompleted = h.isCompleted
                )
            }

        LibraryUiState(
            isScanning = media.scanning,
            hasMediaPermission = media.hasPerm,
            permissionRequested = filter.permReq,
            activeTab = filter.tab,
            selectedFolder = filter.folder,
            searchQuery = filter.query,
            isSearchOpen = filter.searchOpen,
            sortOption = filter.prefs.sortOption,
            themeMode = filter.prefs.themeMode,
            videos = filteredVideos,
            folders = folderGroups,
            continueWatching = continueList,
            statusBanner = filter.banner
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LibraryUiState())

    fun onPermissionResult(granted: Boolean) {
        hasPermission.value = granted
        permissionRequested.value = true
        if (granted) {
            refreshLibrary()
        } else {
            statusBanner.value = "Storage permission skipped — use Open Video or Browse Folder anytime."
        }
    }

    fun refreshLibrary() {
        viewModelScope.launch {
            isScanning.value = true
            val found = mediaRepository.scanDeviceVideos()
            scannedVideos.value = found
            isScanning.value = false
            statusBanner.value = if (found.isEmpty() && pickedVideos.value.isEmpty()) null else null
        }
    }

    fun addPickedFile(uri: Uri, onReady: (VideoItem, List<VideoItem>) -> Unit) {
        viewModelScope.launch {
            val item = mediaRepository.resolveSingleVideoUri(uri)
            val updated = (listOf(item) + pickedVideos.value).distinctBy { it.uriString }
            pickedVideos.value = updated
            val queue = (updated + scannedVideos.value).distinctBy { it.uriString }
            onReady(item, queue)
        }
    }

    fun addPickedFolder(treeUri: Uri) {
        viewModelScope.launch {
            isScanning.value = true
            val items = mediaRepository.scanFolderTreeUri(treeUri)
            if (items.isNotEmpty()) {
                pickedVideos.value = (items + pickedVideos.value).distinctBy { it.uriString }
                statusBanner.value = "Added ${items.size} video${if (items.size == 1) "" else "s"} from folder."
                selectedFolder.value = items.first().folderName
                activeTab.value = LibraryTab.VIDEOS
            } else {
                statusBanner.value = "No playable videos found inside that folder."
            }
            isScanning.value = false
        }
    }

    fun selectTab(tab: LibraryTab) {
        activeTab.value = tab
        if (tab == LibraryTab.FOLDERS) {
            selectedFolder.value = null
        }
    }

    fun openFolder(folderName: String) {
        selectedFolder.value = folderName
        activeTab.value = LibraryTab.VIDEOS
    }

    fun clearFolderSelection() {
        selectedFolder.value = null
        activeTab.value = LibraryTab.FOLDERS
    }

    fun toggleSearch() {
        val next = !isSearchOpen.value
        isSearchOpen.value = next
        if (!next) searchQuery.value = ""
    }

    fun updateSearchQuery(q: String) {
        searchQuery.value = q
    }

    fun setSortOption(option: SortOption) {
        viewModelScope.launch { prefsRepo.setSortOption(option) }
    }

    fun cycleThemeMode() {
        viewModelScope.launch {
            val current = preferencesFlow.value.themeMode
            prefsRepo.setThemeMode(current.next())
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefsRepo.setThemeMode(mode) }
    }

    fun setAccentColor(option: com.example.data.AccentColorOption) {
        viewModelScope.launch { prefsRepo.setAccentColor(option) }
    }

    fun setDefaultDecoder(mode: com.example.data.DecoderMode) {
        viewModelScope.launch { prefsRepo.setDefaultDecoder(mode) }
    }

    fun setAutoHideTimeoutMs(timeoutMs: Long) {
        viewModelScope.launch { prefsRepo.setAutoHideTimeoutMs(timeoutMs) }
    }

    fun setDoubleTapSeekSec(seconds: Int) {
        viewModelScope.launch { prefsRepo.setDoubleTapSeekSec(seconds) }
    }

    fun setShowHiddenMedia(show: Boolean) {
        viewModelScope.launch { prefsRepo.setShowHiddenMedia(show) }
    }

    fun setDefaultLibraryView(view: DefaultLibraryView) {
        viewModelScope.launch { prefsRepo.setDefaultLibraryView(view) }
        if (selectedFolder.value == null) {
            activeTab.value = if (view == DefaultLibraryView.VIDEOS) LibraryTab.VIDEOS else LibraryTab.FOLDERS
        }
    }

    fun setSubtitleStyle(style: com.example.data.SubtitleStyle) {
        viewModelScope.launch { prefsRepo.setSubtitleStyle(style) }
    }

    fun getDemoVideoForCustomize(): VideoItem {
        return uiState.value.videos.firstOrNull() ?: bundledDemoVideo
    }

    fun resetControlLayout() {
        viewModelScope.launch {
            prefsRepo.setControlLayout(com.example.data.PlayerControlLayout.Default)
        }
    }

    fun dismissBanner() {
        statusBanner.value = null
    }
}
