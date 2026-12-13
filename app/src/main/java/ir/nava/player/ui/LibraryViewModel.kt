package ir.nava.player.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ir.nava.player.data.AudioTrack
import ir.nava.player.data.LibraryStore
import ir.nava.player.data.LinkEntry
import ir.nava.player.data.MediaStoreSource
import ir.nava.player.data.Playlist
import ir.nava.player.data.VideoItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class LibraryViewModel(app: Application) : AndroidViewModel(app) {

    private val context = app.applicationContext
    val store = LibraryStore(context)

    private val _tracks = MutableStateFlow<List<AudioTrack>>(emptyList())
    val tracks: StateFlow<List<AudioTrack>> = _tracks.asStateFlow()

    private val _videos = MutableStateFlow<List<VideoItem>>(emptyList())
    val videos: StateFlow<List<VideoItem>> = _videos.asStateFlow()

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private val _loaded = MutableStateFlow(false)
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()

    private val _favorites = MutableStateFlow<Set<Long>>(emptySet())
    val favorites: StateFlow<Set<Long>> = _favorites.asStateFlow()

    private val _playlists = MutableStateFlow<List<Playlist>>(emptyList())
    val playlists: StateFlow<List<Playlist>> = _playlists.asStateFlow()

    private val _history = MutableStateFlow<List<Long>>(emptyList())
    val history: StateFlow<List<Long>> = _history.asStateFlow()

    private val _themeMode = MutableStateFlow(store.themeMode)
    val themeMode: StateFlow<Int> = _themeMode.asStateFlow()

    private val _links = MutableStateFlow(store.recentLinks())
    val links: StateFlow<List<LinkEntry>> = _links.asStateFlow()

    init {
        reloadUserData()
    }

    fun refresh() {
        if (_loading.value) return
        viewModelScope.launch {
            _loading.value = true
            val audio = runCatching { MediaStoreSource.loadAudio(context) }.getOrDefault(emptyList())
            val video = runCatching { MediaStoreSource.loadVideo(context) }.getOrDefault(emptyList())
            _tracks.value = audio
            _videos.value = video
            _loading.value = false
            _loaded.value = true
            reloadUserData()
        }
    }

    fun reloadUserData() {
        _favorites.value = store.favorites()
        _playlists.value = store.playlists()
        _history.value = store.history()
        _links.value = store.recentLinks()
    }

    fun addLink(entry: LinkEntry) {
        store.addRecentLink(entry)
        _links.value = store.recentLinks()
    }

    fun removeLink(url: String) {
        store.removeRecentLink(url)
        _links.value = store.recentLinks()
    }

    fun clearLinks() {
        store.clearRecentLinks()
        _links.value = store.recentLinks()
    }

    fun toggleFavorite(id: Long) {
        store.toggleFavorite(id)
        _favorites.value = store.favorites()
    }

    fun createPlaylist(name: String): Boolean {
        val ok = store.createPlaylist(name)
        if (ok) _playlists.value = store.playlists()
        return ok
    }

    fun deletePlaylist(name: String) {
        store.deletePlaylist(name)
        _playlists.value = store.playlists()
    }

    fun addToPlaylist(name: String, trackId: Long): Boolean {
        val ok = store.addToPlaylist(name, trackId)
        if (ok) _playlists.value = store.playlists()
        return ok
    }

    fun removeFromPlaylist(name: String, trackId: Long) {
        store.removeFromPlaylist(name, trackId)
        _playlists.value = store.playlists()
    }

    fun clearHistory() {
        store.clearHistory()
        _history.value = store.history()
    }

    fun setTheme(mode: Int) {
        store.themeMode = mode
        _themeMode.value = mode
    }

    fun trackById(id: Long): AudioTrack? = _tracks.value.firstOrNull { it.id == id }

    fun favoriteTracks(): List<AudioTrack> {
        val favs = _favorites.value
        return _tracks.value.filter { favs.contains(it.id) }
    }

    fun historyTracks(): List<AudioTrack> {
        val map = _tracks.value.associateBy { it.id }
        return _history.value.mapNotNull { map[it] }
    }

    fun playlistTracks(playlist: Playlist): List<AudioTrack> {
        val map = _tracks.value.associateBy { it.id }
        return playlist.trackIds.mapNotNull { map[it] }
    }
}
