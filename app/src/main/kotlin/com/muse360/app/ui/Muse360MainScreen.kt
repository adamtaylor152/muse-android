package com.muse360.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.muse360.app.Muse360AppState
import com.muse360.app.Muse360UiState
import com.muse360.app.model.ConnectionRoute
import com.muse360.app.model.LibraryEntry

object Muse360Colors {
    val BgBase = Color(0xFF050509)
    val Surface = Color(0xFF0C0C14)
    val Elevated = Color(0xFF13131F)
    val Stroke = Color(0x14FFFFFF)
    val MoviesCyan = Color(0xFF64D2FF)
    val TvIndigo = Color(0xFF7D7AFF)
    val MusicViolet = Color(0xFFBF5AF2)
    val Success = Color(0xFF34D399)
    val Warning = Color(0xFFFBBF24)
    val Danger = Color(0xFFF87171)
    val PrimaryText = Color.White
    val SecondaryText = Color(0xFFA6A6B8)
    val SpectrumBrush = Brush.linearGradient(listOf(MoviesCyan, TvIndigo, MusicViolet))
}

@Composable
fun Muse360RootScreen(appState: Muse360AppState) {
    val ui by appState.uiState.collectAsState()
    if (!ui.isSignedIn) {
        OnboardingScreen(appState, ui)
    } else {
        MainTabsScreen(appState, ui)
    }
}

@Composable
private fun OnboardingScreen(appState: Muse360AppState, ui: Muse360UiState) {
    var serverUrl by remember(ui.pendingPairingServer) { mutableStateOf(ui.pendingPairingServer ?: "") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var pairingCode by remember(ui.pendingPairingCode) { mutableStateOf(ui.pendingPairingCode ?: "") }
    var usePairing by remember(ui.pendingPairingCode) { mutableStateOf(!ui.pendingPairingCode.isNullOrBlank()) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Muse360Colors.BgBase)
            .statusBarsPadding(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier.size(68.dp).clip(CircleShape).background(Muse360Colors.SpectrumBrush),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Movie, contentDescription = null, tint = Color.White, modifier = Modifier.size(34.dp))
                }
                Text("muse 360", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Text("Movies, TV, Downloads, Calendar & Requests", color = Muse360Colors.SecondaryText, fontSize = 13.sp)
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Muse360Colors.Surface)
                    .border(1.dp, Muse360Colors.Stroke, RoundedCornerShape(18.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = serverUrl,
                    onValueChange = { serverUrl = it },
                    label = { Text("Server URL (LAN or HTTPS)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedButton(
                    onClick = { appState.probeServer(serverUrl) },
                    enabled = serverUrl.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Discover Server")
                }

                ui.discoveredServer?.let { info ->
                    Text(
                        "${info.serverName} · v${info.version}" + if (info.imageCdn?.enabled == true) " · R2 Edge 2.0" else "",
                        color = Muse360Colors.Success,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !usePairing, onClick = { usePairing = false }, label = { Text("Password") })
                    FilterChip(selected = usePairing, onClick = { usePairing = true }, label = { Text("Pairing Code") })
                }

                if (usePairing) {
                    OutlinedTextField(
                        value = pairingCode,
                        onValueChange = { pairingCode = it },
                        label = { Text("Pairing Code") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text("Username") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Button(
                    onClick = {
                        if (usePairing) appState.redeemPairing(serverUrl, pairingCode)
                        else appState.signIn(serverUrl, username, password)
                    },
                    enabled = serverUrl.isNotBlank() && !ui.isLoading,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    if (ui.isLoading) CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    else Text(if (usePairing) "Pair Device" else "Connect to Muse 360", fontWeight = FontWeight.Bold)
                }
            }
        }

        ui.toastMessage?.let { msg ->
            item { Text(msg, color = Muse360Colors.Danger, fontSize = 13.sp) }
        }
    }
}

@Composable
private fun MainTabsScreen(appState: Muse360AppState, ui: Muse360UiState) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedWork by remember { mutableStateOf<LibraryEntry?>(null) }
    val isTablet = LocalConfiguration.current.screenWidthDp >= 600

    if (selectedWork != null) {
        WorkDetailScreen(appState, ui, selectedWork!!) { selectedWork = null }
        return
    }

    Scaffold(
        containerColor = Muse360Colors.BgBase,
        bottomBar = {
            if (!isTablet) {
                NavigationBar(containerColor = Muse360Colors.Surface) {
                    NavigationBarItem(selected = selectedTab == 0, onClick = { selectedTab = 0 }, icon = { Icon(Icons.Rounded.Home, null) }, label = { Text("Home") })
                    NavigationBarItem(selected = selectedTab == 1, onClick = { selectedTab = 1 }, icon = { Icon(Icons.Rounded.Movie, null) }, label = { Text("Library") })
                    NavigationBarItem(selected = selectedTab == 2, onClick = { selectedTab = 2 }, icon = { Icon(Icons.Rounded.AutoAwesome, null) }, label = { Text("Discover") })
                    NavigationBarItem(selected = selectedTab == 3, onClick = { selectedTab = 3 }, icon = { Icon(Icons.Rounded.Download, null) }, label = { Text("Activity") })
                    NavigationBarItem(selected = selectedTab == 4, onClick = { selectedTab = 4 }, icon = { Icon(Icons.Rounded.Settings, null) }, label = { Text("System") })
                }
            }
        },
    ) { padding ->
        Row(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (isTablet) {
                NavigationRail(containerColor = Muse360Colors.Surface) {
                    NavigationRailItem(selected = selectedTab == 0, onClick = { selectedTab = 0 }, icon = { Icon(Icons.Rounded.Home, null) }, label = { Text("Home") })
                    NavigationRailItem(selected = selectedTab == 1, onClick = { selectedTab = 1 }, icon = { Icon(Icons.Rounded.Movie, null) }, label = { Text("Library") })
                    NavigationRailItem(selected = selectedTab == 2, onClick = { selectedTab = 2 }, icon = { Icon(Icons.Rounded.AutoAwesome, null) }, label = { Text("Discover") })
                    NavigationRailItem(selected = selectedTab == 3, onClick = { selectedTab = 3 }, icon = { Icon(Icons.Rounded.Download, null) }, label = { Text("Activity") })
                    NavigationRailItem(selected = selectedTab == 4, onClick = { selectedTab = 4 }, icon = { Icon(Icons.Rounded.Settings, null) }, label = { Text("System") })
                }
            }
            Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                when (selectedTab) {
                    0 -> HomeCinemaTab(appState, ui) { selectedWork = it }
                    1 -> LibraryTab(appState, ui) { selectedWork = it }
                    2 -> DiscoverRequestsTab(appState, ui)
                    3 -> ActivityCalendarTab(appState, ui)
                    else -> SystemTab(appState, ui)
                }
                ui.toastMessage?.let { msg ->
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 12.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Muse360Colors.Elevated)
                            .border(1.dp, Muse360Colors.MoviesCyan.copy(alpha = 0.6f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 16.dp, vertical = 9.dp),
                    ) {
                        Text(msg, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeCinemaTab(appState: Muse360AppState, ui: Muse360UiState, onSelect: (LibraryEntry) -> Unit) {
    LaunchedEffect(Unit) {
        while (true) {
            appState.refreshNowPlaying()
            kotlinx.coroutines.delay(15_000)
        }
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("muse 360", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "${ui.session?.serverName ?: "Server"} · ${ui.activeRoute.name}",
                        color = if (ui.activeRoute == ConnectionRoute.LAN) Muse360Colors.Success else Muse360Colors.MoviesCyan,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                IconButton(onClick = { appState.refreshAll() }) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = Color.White)
                }
            }
        }

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiCard("Movies", ui.totalMovies.toString(), Muse360Colors.MoviesCyan, Modifier.weight(1f))
                KpiCard("TV Shows", ui.totalTvShows.toString(), Muse360Colors.TvIndigo, Modifier.weight(1f))
                KpiCard("Queue", ui.queue.size.toString(), Muse360Colors.MusicViolet, Modifier.weight(1f))
            }
        }

        ui.droppingToday?.takeIf { it.total > 0 }?.let { drop ->
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Muse360Colors.Surface)
                        .border(1.dp, Muse360Colors.MoviesCyan.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text("Dropping Today · ${drop.date}", color = Muse360Colors.MoviesCyan, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    drop.movies.forEach { m ->
                        Text("${m.title} (${m.releaseType})", color = Color.White, fontSize = 13.sp)
                    }
                    drop.episodes.forEach { ep ->
                        Text(
                            "${ep.showTitle} · S${ep.season.toString().padStart(2, '0')}E${ep.episode.toString().padStart(2, '0')}",
                            color = Color.White,
                            fontSize = 13.sp,
                        )
                    }
                }
            }
        }

        if (ui.nowPlaying.isNotEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Muse360Colors.Surface)
                        .border(1.dp, Muse360Colors.TvIndigo.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("Now Playing (${ui.nowPlaying.size})", color = Muse360Colors.TvIndigo, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    ui.nowPlaying.forEach { stream ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(stream.displayTitle, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${stream.name ?: "User"} · ${stream.serverName}", color = Muse360Colors.SecondaryText, fontSize = 11.sp)
                                }
                                OutlinedButton(onClick = { appState.stopPlayback(stream) }) {
                                    Text("Stop", color = Muse360Colors.Danger, fontSize = 11.sp)
                                }
                            }
                            LinearProgressIndicator(progress = { stream.progress }, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            }
        }

        if (ui.movies.isNotEmpty()) {
            item {
                Text("Recently Added Movies", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(ui.movies.take(12), key = { it.id }) { movie ->
                        PosterCard(appState.posterUrl(movie.posterPath, 342), movie.title, movie.resolution ?: movie.year?.toString()) {
                            onSelect(movie)
                        }
                    }
                }
            }
        }

        if (ui.tvShows.isNotEmpty()) {
            item {
                Text("Recently Added TV", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(ui.tvShows.take(12), key = { it.id }) { show ->
                        val sub = show.episodes?.let { "${it.have}/${it.total} eps" } ?: show.year?.toString()
                        PosterCard(appState.posterUrl(show.posterPath, 342), show.title, sub) {
                            onSelect(show)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryTab(appState: Muse360AppState, ui: Muse360UiState, onSelect: (LibraryEntry) -> Unit) {
    var mediaType by remember { mutableStateOf("movie") }
    var statusFilter by remember { mutableStateOf("all") }
    var query by remember { mutableStateOf("") }

    val base = if (mediaType == "movie") ui.movies else ui.tvShows
    val filtered = base.filter { entry ->
        (statusFilter == "all" || entry.status == statusFilter) &&
            (query.isBlank() || entry.title.contains(query, ignoreCase = true))
    }

    Column(modifier = Modifier.fillMaxSize().statusBarsPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Library", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item { FilterChip(selected = mediaType == "movie", onClick = { mediaType = "movie" }, label = { Text("Movies (${ui.totalMovies})") }) }
            item { FilterChip(selected = mediaType == "tv", onClick = { mediaType = "tv" }, label = { Text("TV (${ui.totalTvShows})") }) }
            item { FilterChip(selected = mediaType == "collections", onClick = { mediaType = "collections" }, label = { Text("Collections (${ui.smartCollections.size})") }) }
        }
        if (mediaType == "collections") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Smart Collections", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Button(onClick = { appState.syncSmartCollections() }) { Text("Sync All", fontSize = 12.sp) }
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(ui.smartCollections, key = { it.id }) { col ->
                    Column(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Muse360Colors.Surface).padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(col.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("${col.matchCount} titles", color = Muse360Colors.MoviesCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        col.description?.takeIf { it.isNotBlank() }?.let {
                            Text(it, color = Muse360Colors.SecondaryText, fontSize = 12.sp)
                        }
                    }
                }
            }
        } else {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                placeholder = { Text("Filter library") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("all" to "All", "available" to "Available", "wanted" to "Wanted").forEach { (k, label) ->
                    FilterChip(selected = statusFilter == k, onClick = { statusFilter = k }, label = { Text(label) })
                }
            }
            LazyVerticalGrid(
                columns = GridCells.Adaptive(110.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                items(filtered, key = { it.id }) { item ->
                    PosterCard(
                        url = appState.posterUrl(item.posterPath, 342),
                        title = item.title,
                        subtitle = item.resolution ?: item.year?.toString(),
                        modifier = Modifier.fillMaxWidth(),
                    ) { onSelect(item) }
                }
            }
        }
    }
}

@Composable
private fun WorkDetailScreen(appState: Muse360AppState, ui: Muse360UiState, entry: LibraryEntry, onBack: () -> Unit) {
    var monitored by remember(entry.id) { mutableStateOf(entry.monitored) }
    var showReleases by remember(entry.id) { mutableStateOf(false) }
    var showReportIssue by remember(entry.id) { mutableStateOf(false) }
    var issueKind by remember(entry.id) { mutableStateOf("video") }
    var issueMessage by remember(entry.id) { mutableStateOf("") }
    var acceptedOnly by remember(entry.id) { mutableStateOf(false) }

    LaunchedEffect(entry.id) { appState.loadWorkDetail(entry.id) }
    val detail = ui.selectedWorkDetail

    if (showReleases) {
        LaunchedEffect(entry.id) { appState.loadInteractiveReleases(entry.id) }
        val list = if (acceptedOnly) ui.interactiveReleases.filter { it.accepted } else ui.interactiveReleases
        LazyColumn(
            modifier = Modifier.fillMaxSize().background(Muse360Colors.BgBase).statusBarsPadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { showReleases = false }) { Text("Back") }
                    Text("Interactive Search", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    OutlinedButton(onClick = { appState.loadInteractiveReleases(entry.id, fresh = true) }) { Text("Fresh") }
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Accepted only", color = Color.White, fontSize = 13.sp)
                    Switch(checked = acceptedOnly, onCheckedChange = { acceptedOnly = it })
                }
            }
            if (ui.loadingReleases) {
                item { CircularProgressIndicator() }
            }
            items(list, key = { "${it.rank}-${it.release.title}" }) { dec ->
                Column(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Muse360Colors.Surface).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text("#${dec.rank} ${dec.release.title}", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    Text(
                        dec.verdict,
                        color = if (dec.accepted) Muse360Colors.Success else Muse360Colors.Warning,
                        fontSize = 11.sp,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { appState.grabRelease(entry.id, dec) }) { Text("Grab", fontSize = 12.sp) }
                        OutlinedButton(onClick = { appState.blocklistRelease(entry.id, dec) }) {
                            Text("Blocklist", color = Muse360Colors.Danger, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Muse360Colors.BgBase).statusBarsPadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            OutlinedButton(onClick = onBack) { Text("Back") }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                AsyncImage(
                    model = appState.posterUrl(entry.posterPath, 500),
                    contentDescription = entry.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.width(116.dp).aspectRatio(2f / 3f).clip(RoundedCornerShape(14.dp)).background(Muse360Colors.Elevated),
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(entry.title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text(listOfNotNull(entry.year?.toString(), entry.resolution, entry.status.uppercase()).joinToString(" · "), color = Muse360Colors.MoviesCyan, fontSize = 12.sp)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Monitored", color = Color.White, fontSize = 13.sp)
                        Switch(checked = monitored, onCheckedChange = {
                            monitored = it
                            appState.toggleMonitor(entry.id, it)
                        })
                    }
                    if (ui.qualityTargets.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(ui.qualityTargets, key = { it.id }) { tgt ->
                                FilterChip(
                                    selected = entry.targetId == tgt.id,
                                    onClick = { appState.updateWorkTarget(entry.id, tgt.id) },
                                    label = { Text(tgt.name, fontSize = 11.sp) },
                                )
                            }
                        }
                    }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { appState.searchWorkIndexers(entry.id, entry.title) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Search Indexers Now", fontWeight = FontWeight.Bold)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { showReleases = true }, modifier = Modifier.weight(1f)) {
                        Text("Interactive Search", fontSize = 12.sp)
                    }
                    OutlinedButton(onClick = { showReportIssue = !showReportIssue }, modifier = Modifier.weight(1f)) {
                        Text("Report Issue", color = Muse360Colors.Warning, fontSize = 12.sp)
                    }
                }
            }
        }
        if (showReportIssue) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Muse360Colors.Surface).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("Report Media Issue", color = Muse360Colors.Warning, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("video", "audio", "subtitles", "wrong", "other")) { k ->
                            FilterChip(selected = issueKind == k, onClick = { issueKind = k }, label = { Text(k) })
                        }
                    }
                    OutlinedTextField(
                        value = issueMessage,
                        onValueChange = { issueMessage = it },
                        placeholder = { Text("Describe the issue") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = {
                            appState.reportIssue(entry.id, issueKind, issueMessage)
                            issueMessage = ""
                            showReportIssue = false
                        },
                        enabled = issueMessage.isNotBlank(),
                    ) { Text("Submit Issue") }
                }
            }
        }
        (detail?.overview ?: entry.overview)?.takeIf { it.isNotBlank() }?.let { ov ->
            item { Text(ov, color = Muse360Colors.SecondaryText, fontSize = 14.sp) }
        }
        detail?.units?.filter { it.kind == "episode" }?.takeIf { it.isNotEmpty() }?.let { eps ->
            item { Text("Episodes (${eps.size})", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
            items(eps.take(30), key = { it.id }) { ep ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val code = ep.numbering?.aired?.let { a ->
                        if (a.season != null && a.episode != null) "S${a.season.toString().padStart(2, '0')}E${a.episode.toString().padStart(2, '0')} " else ""
                    } ?: ""
                    Text("$code${ep.title ?: "Episode"}", color = Color.White, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    if (ep.hasFile == true) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = "On disk", tint = Muse360Colors.Success, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun DiscoverRequestsTab(appState: Muse360AppState, ui: Muse360UiState) {
    var section by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().statusBarsPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Discover & Requests", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = section == 0, onClick = { section = 0 }, label = { Text("Discover") })
            FilterChip(selected = section == 1, onClick = { section = 1 }, label = { Text("Requests (${ui.requests.size})") })
        }
        if (section == 0) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search movies & TV") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                Button(onClick = { appState.searchDiscover(query) }) { Text("Go") }
            }
            val list = if (query.isBlank()) ui.trending else ui.searchResults
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(list, key = { "${it.resolvedMediaType}-${it.id}" }) { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Muse360Colors.Surface).padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        AsyncImage(
                            model = appState.posterUrl(item.posterPath, 342),
                            contentDescription = item.displayTitle,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.width(64.dp).aspectRatio(2f / 3f).clip(RoundedCornerShape(10.dp)).background(Muse360Colors.Elevated),
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(item.displayTitle, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text(listOfNotNull(item.resolvedMediaType.uppercase(), item.displayYear).joinToString(" · "), color = Muse360Colors.TvIndigo, fontSize = 11.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { appState.addTitle(item.resolvedMediaType, item.id, item.displayTitle) }) { Text("Add", fontSize = 12.sp) }
                                OutlinedButton(onClick = { appState.requestTitle(item.resolvedMediaType, item.id, item.displayTitle) }) { Text("Request", fontSize = 12.sp) }
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(ui.requests, key = { it.id }) { req ->
                    Column(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Muse360Colors.Surface).padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(req.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text("${req.status.uppercase()} · by ${req.username ?: "member"}", color = Muse360Colors.SecondaryText, fontSize = 12.sp)
                        if (req.status == "pending") {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { appState.voteRequest(req) }) {
                                    Icon(Icons.Rounded.ThumbUp, null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("${req.voteCount ?: 0}", fontSize = 12.sp)
                                }
                                OutlinedButton(onClick = { appState.declineRequest(req) }) { Text("Decline", color = Muse360Colors.Danger, fontSize = 12.sp) }
                                Button(onClick = { appState.approveRequest(req) }) { Text("Approve", fontSize = 12.sp) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActivityCalendarTab(appState: Muse360AppState, ui: Muse360UiState) {
    var tab by remember { mutableIntStateOf(0) }
    Column(modifier = Modifier.fillMaxSize().statusBarsPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Activity & Calendar", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item { FilterChip(selected = tab == 0, onClick = { tab = 0 }, label = { Text("Queue (${ui.queue.size})") }) }
            item { FilterChip(selected = tab == 1, onClick = { tab = 1 }, label = { Text("Calendar (${ui.calendar.size})") }) }
            item { FilterChip(selected = tab == 2, onClick = { tab = 2 }, label = { Text("Radar (${ui.releaseRadar.size})") }) }
            item { FilterChip(selected = tab == 3, onClick = { tab = 3 }, label = { Text("Issues (${ui.issues.count { it.status == "open" }})") }) }
        }
        when (tab) {
            0 -> {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(ui.queue, key = { it.id }) { item ->
                        Column(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Muse360Colors.Surface).padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(item.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text("${(item.progress * 100).toInt()}%", color = Muse360Colors.MoviesCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                            LinearProgressIndicator(progress = { item.progress.toFloat().coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { appState.retryQueueItem(item) }) { Text("Retry", fontSize = 12.sp) }
                                OutlinedButton(onClick = { appState.removeQueueItem(item) }) { Text("Remove", color = Muse360Colors.Danger, fontSize = 12.sp) }
                            }
                        }
                    }
                }
            }
            1 -> {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(ui.calendar, key = { it.id }) { entry ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Muse360Colors.Surface).padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(entry.seriesTitle, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text(
                                    listOfNotNull(entry.episodeCode, entry.title, entry.airDate).joinToString(" · "),
                                    color = Muse360Colors.SecondaryText,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (entry.hasFile) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = "Available", tint = Muse360Colors.Success)
                            }
                        }
                    }
                }
            }
            2 -> {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(ui.releaseRadar, key = { it.tmdbId }) { entry ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Muse360Colors.Surface).padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(entry.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text("${entry.nextKind.uppercase()} · ${entry.nextDate}", color = Muse360Colors.MoviesCyan, fontSize = 12.sp)
                            }
                            Text(
                                if (entry.daysUntil <= 0) "Out" else "in ${entry.daysUntil}d",
                                color = if (entry.hasFile) Muse360Colors.Success else Muse360Colors.Warning,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                            )
                        }
                    }
                }
            }
            else -> {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(ui.issues, key = { it.id }) { issue ->
                        Column(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Muse360Colors.Surface).padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(issue.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text(issue.kind.uppercase(), color = Muse360Colors.Warning, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            }
                            Text(issue.message, color = Muse360Colors.SecondaryText, fontSize = 12.sp)
                            if (issue.status == "open") {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { appState.replaceIssue(issue) }) { Text("Replace", fontSize = 12.sp) }
                                    Button(onClick = { appState.resolveIssue(issue) }) { Text("Resolve", fontSize = 12.sp) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SystemTab(appState: Muse360AppState, ui: Muse360UiState) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { Text("System Health", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold) }
        if (ui.mediaServers.isNotEmpty()) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Muse360Colors.Surface).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Media Servers", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        OutlinedButton(onClick = { appState.syncMediaServers() }) { Text("Sync All", fontSize = 11.sp) }
                    }
                    ui.mediaServers.forEach { srv ->
                        val unmatched = (srv.unmatched?.movie ?: 0) + (srv.unmatched?.show ?: 0)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${srv.name} (${srv.kind})", color = Color.White, fontSize = 13.sp)
                            Text(
                                if (unmatched == 0) "Matched" else "$unmatched unmatched",
                                color = if (unmatched == 0) Muse360Colors.Success else Muse360Colors.Warning,
                                fontSize = 12.sp,
                            )
                        }
                    }
                }
            }
        }
        if (ui.notificationChannels.isNotEmpty()) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Muse360Colors.Surface).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text("Notification Channels", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    ui.notificationChannels.forEach { ch ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${ch.name} (${ch.kind})", color = Color.White, fontSize = 13.sp)
                            Text(
                                if (ch.enabled) "${ch.eventTypes.size} events" else "Paused",
                                color = if (ch.enabled) Muse360Colors.MoviesCyan else Muse360Colors.SecondaryText,
                                fontSize = 12.sp,
                            )
                        }
                    }
                }
            }
        }
        ui.systemStatus?.let { status ->
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Muse360Colors.Surface).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text("Muse 360 v${status.runtime.museVersion}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text("Node ${status.runtime.nodeVersion} (${status.runtime.platform})", color = Muse360Colors.SecondaryText, fontSize = 12.sp)
                }
            }
            items(status.disks, key = { it.id }) { disk ->
                Column(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Muse360Colors.Surface).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(disk.path, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text("${disk.usedPct ?: 0}%", color = if (disk.lowSpace == true) Muse360Colors.Danger else Muse360Colors.MoviesCyan, fontSize = 12.sp)
                    }
                    LinearProgressIndicator(progress = { ((disk.usedPct ?: 0) / 100f).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                }
            }
            items(status.tasks.take(6), key = { it.kind }) { task ->
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Muse360Colors.Surface).padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(task.label, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Text(task.lastStatus ?: "Idle", color = Muse360Colors.SecondaryText, fontSize = 11.sp)
                    }
                    OutlinedButton(onClick = { appState.triggerTask(task) }) { Text("Run", fontSize = 12.sp) }
                }
            }
        }
        item {
            Button(
                onClick = { appState.signOut() },
                colors = ButtonDefaults.buttonColors(containerColor = Muse360Colors.Danger),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Sign Out", fontWeight = FontWeight.Bold, color = Color.White)
            }
        }
    }
}

@Composable
private fun KpiCard(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Muse360Colors.Surface)
            .border(1.dp, Muse360Colors.Stroke, RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(label, color = Muse360Colors.SecondaryText, fontSize = 11.sp)
        Text(value, color = accent, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun PosterCard(url: String?, title: String, subtitle: String?, modifier: Modifier = Modifier.width(112.dp), onClick: () -> Unit) {
    Column(modifier = modifier.clickable(onClick = onClick), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        AsyncImage(
            model = url,
            contentDescription = title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(RoundedCornerShape(12.dp)).background(Muse360Colors.Elevated),
        )
        Text(title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (!subtitle.isNullOrBlank()) {
            Text(subtitle, color = Muse360Colors.SecondaryText, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
