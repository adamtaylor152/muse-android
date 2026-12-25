package com.muse360.app

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import com.muse360.app.model.AppOfflineSnapshot
import com.muse360.app.model.BackgroundTaskStatusDto
import com.muse360.app.model.CalendarEntryDto
import com.muse360.app.model.ConnectionRoute
import com.muse360.app.model.DroppingTodayReport
import com.muse360.app.model.LibraryEntry
import com.muse360.app.model.MediaIssueDto
import com.muse360.app.model.MediaRequestDto
import com.muse360.app.model.MediaServerDto
import com.muse360.app.model.MuseJson
import com.muse360.app.model.NotificationChannelDto
import com.muse360.app.model.NowPlayingSessionDto
import com.muse360.app.model.PairingUriParser
import com.muse360.app.model.QualityTargetDto
import com.muse360.app.model.QueueItemDto
import com.muse360.app.model.ReleaseRadarEntryDto
import com.muse360.app.model.ServerDiscoveryInfo
import com.muse360.app.model.SmartCollectionDto
import com.muse360.app.model.StoredServerSession
import com.muse360.app.model.SystemStatusResponse
import com.muse360.app.model.TmdbSearchResult
import com.muse360.app.model.WorkDetailResponse
import com.muse360.app.model.WorkReleaseDecisionDto
import com.muse360.app.network.Muse360ApiClient
import com.muse360.app.network.SessionStore
import com.muse360.app.widget.Muse360StatusWidget
import com.muse360.app.widget.Muse360SyncWorker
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
import java.io.File
import java.util.UUID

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
    val releaseRadar: List<ReleaseRadarEntryDto> = emptyList(),
    val issues: List<MediaIssueDto> = emptyList(),
    val smartCollections: List<SmartCollectionDto> = emptyList(),
    val qualityTargets: List<QualityTargetDto> = emptyList(),
    val mediaServers: List<MediaServerDto> = emptyList(),
    val nowPlaying: List<NowPlayingSessionDto> = emptyList(),
    val notificationChannels: List<NotificationChannelDto> = emptyList(),
    val systemStatus: SystemStatusResponse? = null,
    val selectedWorkDetail: WorkDetailResponse? = null,
    val interactiveReleases: List<WorkReleaseDecisionDto> = emptyList(),
    val loadingReleases: Boolean = false,
    val toastMessage: String? = null,
) {
    val isSignedIn: Boolean get() = session != null
}

internal class SharedPrefsSessionStore(context: Context) : SessionStore {
    private val prefs = context.getSharedPreferences("muse360_session", Context.MODE_PRIVATE)

    override fun load(): StoredServerSession? {
        val raw = prefs.getString("active_session", null) ?: return null
        return runCatching { MuseJson.decodeFromString<StoredServerSession>(raw) }.getOrNull()
    }

    override fun save(session: StoredServerSession) {
        prefs.edit().putString("active_session", MuseJson.encodeToString(session)).commit()
    }

    override fun clear() {
        prefs.edit().remove("active_session").commit()
    }

    @Synchronized
    override fun clientDeviceId(): String = prefs.getString("client_device_id", null)
        ?: UUID.randomUUID().toString().also { prefs.edit().putString("client_device_id", it).commit() }
}

class Muse360AppState(private val appContext: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val store: SessionStore = SharedPrefsSessionStore(appContext)
    private val snapshotFile = File(appContext.cacheDir, "muse360-snapshot.json")
    val apiClient = Muse360ApiClient(store)

    private val _uiState = MutableStateFlow(buildInitialState())
    val uiState: StateFlow<Muse360UiState> = _uiState.asStateFlow()

    init {
        appContext.getSystemService(ConnectivityManager::class.java)?.registerDefaultNetworkCallback(
            object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) = apiClient.connection.networkChanged()
                override fun onLost(network: Network) = apiClient.connection.networkChanged()
            },
        )
        scope.launch {
            // The server can end the sign-in too (the device was removed there).
            apiClient.connection.session.collect { if (it == null && _uiState.value.isSignedIn) forgetSession() }
        }
        if (_uiState.value.isSignedIn) {
            Muse360SyncWorker.schedule(appContext)
            refreshAll()
        }
    }

    private fun buildInitialState(): Muse360UiState {
        val session = store.load()
        val cached = runCatching {
            if (snapshotFile.exists()) MuseJson.decodeFromString<AppOfflineSnapshot>(snapshotFile.readText()) else null
        }.getOrNull()
        return if (cached != null) {
            Muse360UiState(
                session = session,
                totalMovies = cached.totalMovies,
                totalTvShows = cached.totalTvShows,
                movies = cached.movies,
                tvShows = cached.tvShows,
                queue = cached.queue,
                calendar = cached.calendar,
                releaseRadar = cached.releaseRadar,
                requests = cached.requests,
                issues = cached.issues,
                droppingToday = cached.droppingToday,
            )
        } else {
            Muse360UiState(session = session)
        }
    }

    fun posterUrl(path: String?, width: Int = 500): String? =
        Muse360ApiClient.resolvePosterUrl(path, width, _uiState.value.session?.imageCdn)

    fun handleIncomingUri(raw: String) {
        val parsed = PairingUriParser.parse(raw) ?: return
        _uiState.update { it.copy(pendingPairingServer = parsed.serverUrl, pendingPairingCode = parsed.code) }
        redeemPairing(parsed.serverUrl, parsed.code, parsed.pin)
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
                    Muse360SyncWorker.schedule(appContext)
                    refreshAll()
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isLoading = false) }
                    showToast(err.message ?: "Sign-in failed")
                }
        }
    }

    fun redeemPairing(serverUrl: String, code: String, pin: String? = null) {
        scope.launch {
            _uiState.update { it.copy(isLoading = true) }
            runCatching { apiClient.redeemPairingCode(serverUrl, code, pin) }
                .onSuccess { session ->
                    _uiState.update {
                        it.copy(
                            session = session,
                            isLoading = false,
                            pendingPairingServer = null,
                            pendingPairingCode = null,
                        )
                    }
                    Muse360SyncWorker.schedule(appContext)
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
        forgetSession()
    }

    private fun forgetSession() {
        runCatching { snapshotFile.delete() }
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
            val radar = runCatching { apiClient.fetchReleaseRadar() }.getOrNull()
            val requests = runCatching { apiClient.fetchRequests() }.getOrNull()
            val issues = runCatching { apiClient.fetchIssues() }.getOrNull()
            val dropping = runCatching { apiClient.fetchDroppingToday() }.getOrNull()
            val trending = runCatching { apiClient.fetchTrending() }.getOrNull()
            val collections = runCatching { apiClient.fetchSmartCollections() }.getOrNull()
            val targets = runCatching { apiClient.fetchQualityTargets() }.getOrNull()
            val servers = runCatching { apiClient.fetchMediaServers() }.getOrNull()
            val nowPlaying = runCatching { apiClient.fetchNowPlaying() }.getOrNull()
            val notifChannels = runCatching { apiClient.fetchNotifications() }.getOrNull()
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
                    releaseRadar = radar ?: cur.releaseRadar,
                    requests = requests ?: cur.requests,
                    issues = issues ?: cur.issues,
                    droppingToday = dropping ?: cur.droppingToday,
                    trending = trending ?: cur.trending,
                    smartCollections = collections ?: cur.smartCollections,
                    qualityTargets = targets ?: cur.qualityTargets,
                    mediaServers = servers ?: cur.mediaServers,
                    nowPlaying = nowPlaying ?: cur.nowPlaying,
                    notificationChannels = notifChannels ?: cur.notificationChannels,
                    systemStatus = status ?: cur.systemStatus,
                )
            }

            val latest = _uiState.value
            runCatching {
                val snap = AppOfflineSnapshot(
                    serverName = latest.session?.serverName ?: "Muse 360",
                    totalMovies = latest.totalMovies,
                    totalTvShows = latest.totalTvShows,
                    movies = latest.movies.take(40),
                    tvShows = latest.tvShows.take(40),
                    queue = latest.queue,
                    calendar = latest.calendar,
                    releaseRadar = latest.releaseRadar,
                    requests = latest.requests,
                    issues = latest.issues,
                    droppingToday = latest.droppingToday,
                )
                snapshotFile.writeText(MuseJson.encodeToString(snap))
            }
            Muse360StatusWidget.saveAndRefresh(
                context = appContext,
                serverName = latest.session?.serverName ?: "Muse 360",
                activeDownloads = latest.queue.size,
                topTitle = latest.queue.firstOrNull()?.title,
                topProgressPct = ((latest.queue.firstOrNull()?.progress ?: 0.0) * 100).toInt(),
                droppingToday = latest.droppingToday?.total ?: 0,
                pendingRequests = latest.requests.count { it.status == "pending" },
            )
        }
    }

    fun loadWorkDetail(workId: String) {
        scope.launch {
            _uiState.update { it.copy(selectedWorkDetail = null) }
            runCatching { apiClient.fetchWorkDetail(workId) }
                .onSuccess { detail -> _uiState.update { it.copy(selectedWorkDetail = detail) } }
        }
    }

    fun loadInteractiveReleases(workId: String, fresh: Boolean = false) {
        scope.launch {
            _uiState.update { it.copy(loadingReleases = true, interactiveReleases = emptyList()) }
            runCatching { apiClient.fetchWorkReleases(workId, fresh) }
                .onSuccess { list -> _uiState.update { it.copy(loadingReleases = false, interactiveReleases = list) } }
                .onFailure { err ->
                    _uiState.update { it.copy(loadingReleases = false) }
                    showToast(err.message ?: "Indexer search failed")
                }
        }
    }

    fun grabRelease(workId: String, decision: WorkReleaseDecisionDto) {
        scope.launch {
            runCatching { apiClient.grabRelease(workId, decision) }
                .onSuccess {
                    showToast("Grabbed release for download")
                    refreshAll()
                }
                .onFailure { showToast(it.message ?: "Grab failed") }
        }
    }

    fun blocklistRelease(workId: String, decision: WorkReleaseDecisionDto) {
        scope.launch {
            runCatching {
                apiClient.blocklistRelease(workId, decision.release.title, decision.release.guid, "Blocklisted from Muse 360 Android")
            }
                .onSuccess { showToast("Blocklisted release") }
                .onFailure { showToast(it.message ?: "Blocklist failed") }
        }
    }

    fun reportIssue(workId: String, kind: String, message: String) {
        scope.launch {
            runCatching { apiClient.createIssue(workId, kind, message) }
                .onSuccess {
                    showToast("Reported issue")
                    refreshAll()
                }
                .onFailure { showToast(it.message ?: "Report failed") }
        }
    }

    fun resolveIssue(issue: MediaIssueDto) {
        scope.launch {
            runCatching { apiClient.resolveIssue(issue.id) }
                .onSuccess {
                    showToast("Resolved issue for ${issue.title}")
                    refreshAll()
                }
                .onFailure { showToast(it.message ?: "Resolve failed") }
        }
    }

    fun replaceIssue(issue: MediaIssueDto) {
        scope.launch {
            runCatching { apiClient.replaceIssue(issue.id) }
                .onSuccess {
                    showToast("Blocklisted & searching replacement for ${issue.title}")
                    refreshAll()
                }
                .onFailure { showToast(it.message ?: "Replace failed") }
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

    fun syncSmartCollections() {
        scope.launch {
            runCatching { apiClient.syncSmartCollections() }
                .onSuccess {
                    showToast("Smart Collections sync queued")
                    refreshAll()
                }
                .onFailure { showToast(it.message ?: "Sync failed") }
        }
    }

    fun updateWorkTarget(workId: String, targetId: String?) {
        scope.launch {
            runCatching { apiClient.updateWorkTarget(workId, targetId) }
                .onSuccess {
                    showToast("Updated quality target")
                    refreshAll()
                }
                .onFailure { showToast(it.message ?: "Target update failed") }
        }
    }

    fun syncMediaServers() {
        scope.launch {
            runCatching { apiClient.syncMediaServers() }
                .onSuccess { showToast("Media server sync started") }
                .onFailure { showToast(it.message ?: "Sync failed") }
        }
    }

    fun refreshNowPlaying() {
        if (!_uiState.value.isSignedIn) return
        scope.launch {
            runCatching { apiClient.fetchNowPlaying() }
                .onSuccess { streams -> _uiState.update { it.copy(nowPlaying = streams) } }
        }
    }

    fun stopPlayback(session: NowPlayingSessionDto) {
        scope.launch {
            runCatching { apiClient.stopPlaybackSession(session.serverId, session.id, "Stopped from Muse 360 Android") }
                .onSuccess {
                    showToast("Stopped stream for ${session.name ?: session.displayTitle}")
                    refreshAll()
                }
                .onFailure { showToast(it.message ?: "Stop failed") }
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
