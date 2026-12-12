package com.muse360.app

import android.content.Context
import com.muse360.app.model.BackgroundTaskStatusDto
import com.muse360.app.model.CalendarEntryDto
import com.muse360.app.model.ConnectionRoute
import com.muse360.app.model.DroppingTodayReport
import com.muse360.app.model.LibraryEntry
import com.muse360.app.model.MediaRequestDto
import com.muse360.app.model.MuseJson
import com.muse360.app.model.PairingUriParser
import com.muse360.app.model.QueueItemDto
import com.muse360.app.model.ServerDiscoveryInfo
import com.muse360.app.model.StoredServerSession
import com.muse360.app.model.SystemStatusResponse
import com.muse360.app.model.TmdbSearchResult
import com.muse360.app.model.WorkDetailResponse
import com.muse360.app.network.Muse360ApiClient
import com.muse360.app.network.SessionStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString

data class Muse360UiState(
    val session: StoredServerSession? = null,
    val activeRoute: ConnectionRoute = ConnectionRoute.DIRECT,
    val isLoading: Boolean = false,
    val discoveredServer: ServerDiscoveryInfo? = null,
    val pendingPairingServer: String? = null,
    val pendingPairingCode: String? = null,
    val movies: List<LibraryEntry> = emptyList(),
    val tvShows: List<LibraryEntry> = emptyList(),
    val totalMovies: Int = 0,
    val totalTvShows: Int = 0,
    val droppingToday: DroppingTodayReport? = null,
    val trending: List<TmdbSearchResult> = emptyList(),
    val searchResults: List<TmdbSearchResult> = emptyList(),
    val requests: List<MediaRequestDto> = emptyList(),
    val queue: List<QueueItemDto> = emptyList(),
    val calendar: List<CalendarEntryDto> = emptyList(),
    val systemStatus: SystemStatusResponse? = null,
    val selectedWorkDetail: WorkDetailResponse? = null,
    val toastMessage: String? = null,
) {
    val isSignedIn: Boolean get() = session != null
}

private class SharedPrefsSessionStore(context: Context) : SessionStore {
    private val prefs = context.getSharedPreferences("muse360_session", Context.MODE_PRIVATE)

    override fun load(): StoredServerSession? {
        val raw = prefs.getString("active_session", null) ?: return null
        return runCatching { MuseJson.decodeFromString<StoredServerSession>(raw) }.getOrNull()
    }

    override fun save(session: StoredServerSession) {
        prefs.edit().putString("active_session", MuseJson.encodeToString(session)).apply()
    }

    override fun clear() {
        prefs.edit().remove("active_session").apply()
    }
}

class Muse360AppState(context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val store: SessionStore = SharedPrefsSessionStore(context)
    val apiClient = Muse360ApiClient(store)

    private val _uiState = MutableStateFlow(Muse360UiState(session = store.load()))
    val uiState: StateFlow<Muse360UiState> = _uiState.asStateFlow()

    init {
        if (_uiState.value.isSignedIn) {
            refreshAll()
        }
    }

    fun posterUrl(path: String?, width: Int = 500): String? =
        Muse360ApiClient.resolvePosterUrl(path, width, _uiState.value.session?.imageCdn)

    fun handleIncomingUri(raw: String) {
        val parsed = PairingUriParser.parse(raw) ?: return
        _uiState.update { it.copy(pendingPairingServer = parsed.serverUrl, pendingPairingCode = parsed.code) }
        redeemPairing(parsed.serverUrl, parsed.code)
    }

    fun probeServer(serverUrl: String) {
        scope.launch {
            runCatching { apiClient.discoverServer(serverUrl) }
                .onSuccess { info -> _uiState.update { it.copy(discoveredServer = info) } }
                .onFailure { showToast(it.message ?: "Server unreachable") }
        }
    }

    fun signIn(serverUrl: String, username: String, password: String) {
        scope.launch {
            _uiState.update { it.copy(isLoading = true) }
            runCatching { apiClient.login(serverUrl, username, password) }
                .onSuccess { session ->
                    _uiState.update { it.copy(session = session, isLoading = false) }
                    refreshAll()
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isLoading = false) }
                    showToast(err.message ?: "Sign-in failed")
                }
        }
    }

    fun redeemPairing(serverUrl: String, code: String) {
        scope.launch {
            _uiState.update { it.copy(isLoading = true) }
            runCatching { apiClient.redeemPairingCode(serverUrl, code) }
                .onSuccess { session ->
                    _uiState.update {
                        it.copy(
                            session = session,
                            isLoading = false,
                            pendingPairingServer = null,
                            pendingPairingCode = null,
                        )
                    }
                    refreshAll()
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isLoading = false) }
                    showToast(err.message ?: "Pairing failed")
                }
        }
    }

    fun signOut() {
        apiClient.signOut()
        _uiState.value = Muse360UiState()
    }

    fun refreshAll() {
        if (!_uiState.value.isSignedIn) return
        scope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val moviePage = runCatching { apiClient.fetchLibraryPage("movie") }.getOrNull()
            val tvPage = runCatching { apiClient.fetchLibraryPage("tv") }.getOrNull()
            val queue = runCatching { apiClient.fetchQueue() }.getOrNull()
            val calendar = runCatching { apiClient.fetchCalendar() }.getOrNull()
            val requests = runCatching { apiClient.fetchRequests() }.getOrNull()
            val dropping = runCatching { apiClient.fetchDroppingToday() }.getOrNull()
            val trending = runCatching { apiClient.fetchTrending() }.getOrNull()
            val status = runCatching { apiClient.fetchSystemStatus() }.getOrNull()

            _uiState.update { cur ->
                cur.copy(
                    isLoading = false,
                    activeRoute = apiClient.activeRoute,
                    movies = moviePage?.items ?: cur.movies,
                    totalMovies = moviePage?.total ?: cur.totalMovies,
                    tvShows = tvPage?.items ?: cur.tvShows,
                    totalTvShows = tvPage?.total ?: cur.totalTvShows,
                    queue = queue ?: cur.queue,
                    calendar = calendar ?: cur.calendar,
                    requests = requests ?: cur.requests,
                    droppingToday = dropping ?: cur.droppingToday,
                    trending = trending ?: cur.trending,
                    systemStatus = status ?: cur.systemStatus,
                )
            }
        }
    }

    fun loadWorkDetail(workId: String) {
        scope.launch {
            _uiState.update { it.copy(selectedWorkDetail = null) }
            runCatching { apiClient.fetchWorkDetail(workId) }
                .onSuccess { detail -> _uiState.update { it.copy(selectedWorkDetail = detail) } }
        }
    }

    fun toggleMonitor(workId: String, monitored: Boolean) {
        scope.launch {
            runCatching { apiClient.toggleMonitor(workId, monitored) }
                .onSuccess {
                    showToast(if (monitored) "Monitoring enabled" else "Monitoring paused")
                    refreshAll()
                }
                .onFailure { showToast(it.message ?: "Update failed") }
        }
    }

    fun searchWorkIndexers(workId: String, title: String) {
        scope.launch {
            runCatching { apiClient.triggerWorkSearch(workId) }
                .onSuccess { showToast("Indexer search started for $title") }
                .onFailure { showToast(it.message ?: "Search failed") }
        }
    }

    fun searchDiscover(query: String) {
        if (query.isBlank()) {
            _uiState.update { it.copy(searchResults = emptyList()) }
            return
        }
        scope.launch {
            runCatching { apiClient.searchTmdb(query) }
                .onSuccess { res -> _uiState.update { it.copy(searchResults = res) } }
                .onFailure { showToast(it.message ?: "Search failed") }
        }
    }

    fun addTitle(type: String, tmdbId: Int, title: String) {
        scope.launch {
            runCatching { apiClient.addToLibrary(type, tmdbId) }
                .onSuccess {
                    showToast("Added $title")
                    refreshAll()
                }
                .onFailure { showToast(it.message ?: "Add failed") }
        }
    }

    fun requestTitle(type: String, tmdbId: Int, title: String) {
        scope.launch {
            runCatching { apiClient.createRequest(type, tmdbId) }
                .onSuccess {
                    showToast("Requested $title")
                    refreshAll()
                }
                .onFailure { showToast(it.message ?: "Request failed") }
        }
    }

    fun approveRequest(req: MediaRequestDto) {
        scope.launch {
            runCatching { apiClient.approveRequest(req.id) }
                .onSuccess {
                    showToast("Approved ${req.title}")
                    refreshAll()
                }
                .onFailure { showToast(it.message ?: "Approve failed") }
        }
    }

    fun declineRequest(req: MediaRequestDto) {
        scope.launch {
            runCatching { apiClient.declineRequest(req.id) }
                .onSuccess {
                    showToast("Declined ${req.title}")
                    refreshAll()
                }
                .onFailure { showToast(it.message ?: "Decline failed") }
        }
    }

    fun voteRequest(req: MediaRequestDto) {
        scope.launch {
            runCatching { apiClient.voteRequest(req.id) }
                .onSuccess { refreshAll() }
                .onFailure { showToast(it.message ?: "Vote failed") }
        }
    }

    fun retryQueueItem(item: QueueItemDto) {
        scope.launch {
            runCatching { apiClient.retryQueueItem(item.id) }
                .onSuccess {
                    showToast("Retrying ${item.title}")
                    refreshAll()
                }
                .onFailure { showToast(it.message ?: "Retry failed") }
        }
    }

    fun removeQueueItem(item: QueueItemDto) {
        scope.launch {
            runCatching { apiClient.deleteQueueItem(item.id) }
                .onSuccess {
                    showToast("Removed ${item.title}")
                    refreshAll()
                }
                .onFailure { showToast(it.message ?: "Remove failed") }
        }
    }

    fun triggerTask(task: BackgroundTaskStatusDto) {
        scope.launch {
            runCatching { apiClient.triggerBackgroundTask(task.kind) }
                .onSuccess { showToast("Queued ${task.label}") }
                .onFailure { showToast(it.message ?: "Task trigger failed") }
        }
    }

    fun showToast(message: String) {
        _uiState.update { it.copy(toastMessage = message) }
        scope.launch {
            delay(3500)
            _uiState.update { cur -> if (cur.toastMessage == message) cur.copy(toastMessage = null) else cur }
        }
    }
}
