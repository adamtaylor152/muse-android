package com.muse360.app.ui

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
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
    val Highlight = Color(0xFF1B1B2B)
    val TileBg = Color(0xFF08080E)
    val Stroke = Color(0x1AFFFFFF)
    val StrokeStrong = Color(0x2EFFFFFF)
    val MoviesCyan = Color(0xFF64D2FF)
    val TvIndigo = Color(0xFF7D7AFF)
    val MusicViolet = Color(0xFFBF5AF2)
    val Success = Color(0xFF34D399)
    val Warning = Color(0xFFFBBF24)
    val Danger = Color(0xFFF87171)
    val PrimaryText = Color(0xFFF5F5F7)
    val SecondaryText = Color(0xFF9C9CA8)
    val SpectrumBrush = Brush.linearGradient(listOf(MoviesCyan, TvIndigo, MusicViolet))
    val CardGradient = Brush.verticalGradient(listOf(Color(0xFF11111C), Color(0xFF0B0B13)))
    val SpecularRim = Brush.verticalGradient(
        listOf(Color.White.copy(alpha = 0.20f), Color.White.copy(alpha = 0.06f), Color.White.copy(alpha = 0.03f)),
    )
}

@Composable
private fun MuseLogoMark(size: Dp = 44.dp, showTile: Boolean = true, modifier: Modifier = Modifier) {
    val tileShape = RoundedCornerShape(size * 0.24f)
    Box(
        modifier = modifier
            .size(size)
            .then(
                if (showTile) {
                    Modifier
                        .clip(tileShape)
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF12121E), Muse360Colors.TileBg),
                            ),
                        )
                        .border(1.dp, Muse360Colors.SpecularRim, tileShape)
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(if (showTile) size * 0.08f else 0.dp),
        ) {
            val side = minOf(this.size.width, this.size.height)
            val scale = side / 96f
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f

            // Inner lens ring
            drawCircle(
                color = Color.White.copy(alpha = 0.16f),
                radius = 22f * scale,
                center = Offset(cx, cy),
                style = Stroke(width = 2.4f * scale),
            )

            // Three Tri-Media Lens arcs (Movies Cyan, TV Indigo, Music Violet)
            val arcR = 33f * scale
            val topLeft = Offset(cx - arcR, cy - arcR)
            val arcSize = Size(arcR * 2f, arcR * 2f)
            val arcStroke = Stroke(width = 6.4f * scale, cap = StrokeCap.Round)

            drawArc(Muse360Colors.MoviesCyan, startAngle = -136f, sweepAngle = 92f, useCenter = false, topLeft = topLeft, size = arcSize, style = arcStroke)
            drawArc(Muse360Colors.TvIndigo, startAngle = -16f, sweepAngle = 92f, useCenter = false, topLeft = topLeft, size = arcSize, style = arcStroke)
            drawArc(Muse360Colors.MusicViolet, startAngle = 104f, sweepAngle = 92f, useCenter = false, topLeft = topLeft, size = arcSize, style = arcStroke)

            // Rounded Play core
            val ox = cx - 48f * scale
            val oy = cy - 48f * scale
            val tri = Path().apply {
                moveTo(ox + 41.5f * scale, oy + 36.8f * scale)
                cubicTo(
                    ox + 41.5f * scale, oy + 34.8f * scale,
                    ox + 43.7f * scale, oy + 33.6f * scale,
                    ox + 45.4f * scale, oy + 34.7f * scale,
                )
                lineTo(ox + 62.6f * scale, oy + 45.9f * scale)
                cubicTo(
                    ox + 64.1f * scale, oy + 46.9f * scale,
                    ox + 64.1f * scale, oy + 49.1f * scale,
                    ox + 62.6f * scale, oy + 50.1f * scale,
                )
                lineTo(ox + 45.4f * scale, oy + 61.3f * scale)
                cubicTo(
                    ox + 43.7f * scale, oy + 62.4f * scale,
                    ox + 41.5f * scale, oy + 61.2f * scale,
                    ox + 41.5f * scale, oy + 59.2f * scale,
                )
                close()
            }
            drawPath(tri, color = Muse360Colors.PrimaryText)
        }
    }
}

@Composable
private fun Muse360Lockup(markSize: Dp = 28.dp, fontSize: TextUnit = 21.sp, showMark: Boolean = true) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        if (showMark) {
            MuseLogoMark(size = markSize, showTile = true)
        }
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(color = Muse360Colors.PrimaryText, fontWeight = FontWeight.Bold)) {
                    append("muse ")
                }
                withStyle(SpanStyle(brush = Muse360Colors.SpectrumBrush, fontWeight = FontWeight.ExtraBold)) {
                    append("360")
                }
            },
            fontSize = fontSize,
            letterSpacing = (-0.4).sp,
        )
    }
}

@Composable
private fun MuseAmbientBackground(
    modifier: Modifier = Modifier,
    intensity: Float = 1f,
    content: @Composable () -> Unit,
) {
    Box(modifier = modifier.fillMaxSize().background(Muse360Colors.BgBase)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Muse360Colors.MoviesCyan.copy(alpha = 0.14f * intensity), Color.Transparent),
                    center = Offset(size.width * 0.10f, size.height * 0.04f),
                    radius = size.width * 0.85f,
                ),
            )
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Muse360Colors.TvIndigo.copy(alpha = 0.13f * intensity), Color.Transparent),
                    center = Offset(size.width * 0.92f, size.height * 0.08f),
                    radius = size.width * 0.85f,
                ),
            )
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Muse360Colors.MusicViolet.copy(alpha = 0.08f * intensity), Color.Transparent),
                    center = Offset(size.width * 0.88f, size.height * 0.92f),
                    radius = size.width * 0.80f,
                ),
            )
        }
        content()
    }
}

private fun Modifier.museCard(cornerRadius: Dp = 16.dp, accent: Color? = null): Modifier {
    val shape = RoundedCornerShape(cornerRadius)
    val borderBrush = if (accent != null) {
        Brush.verticalGradient(listOf(accent.copy(alpha = 0.45f), accent.copy(alpha = 0.16f)))
    } else {
        Muse360Colors.SpecularRim
    }
    return this
        .clip(shape)
        .background(Muse360Colors.CardGradient)
        .border(1.dp, borderBrush, shape)
}

@Composable
private fun museFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Muse360Colors.MoviesCyan,
    unfocusedBorderColor = Muse360Colors.Stroke,
    focusedContainerColor = Muse360Colors.Elevated,
    unfocusedContainerColor = Muse360Colors.Elevated,
    focusedTextColor = Muse360Colors.PrimaryText,
    unfocusedTextColor = Muse360Colors.PrimaryText,
    focusedLabelColor = Muse360Colors.MoviesCyan,
    unfocusedLabelColor = Muse360Colors.SecondaryText,
    focusedPlaceholderColor = Muse360Colors.SecondaryText,
    unfocusedPlaceholderColor = Muse360Colors.SecondaryText,
    cursorColor = Muse360Colors.MoviesCyan,
)

@Composable
private fun museChipColors() = FilterChipDefaults.filterChipColors(
    containerColor = Muse360Colors.Surface,
    labelColor = Muse360Colors.SecondaryText,
    selectedContainerColor = Muse360Colors.MoviesCyan.copy(alpha = 0.20f),
    selectedLabelColor = Muse360Colors.MoviesCyan,
    selectedLeadingIconColor = Muse360Colors.MoviesCyan,
)

@Composable
private fun museChipBorder(selected: Boolean) = FilterChipDefaults.filterChipBorder(
    enabled = true,
    selected = selected,
    borderColor = Muse360Colors.Stroke,
    selectedBorderColor = Muse360Colors.MoviesCyan.copy(alpha = 0.65f),
)

@Composable
private fun museSwitchColors() = SwitchDefaults.colors(
    checkedThumbColor = Color.White,
    checkedTrackColor = Muse360Colors.MoviesCyan,
    uncheckedThumbColor = Muse360Colors.SecondaryText,
    uncheckedTrackColor = Muse360Colors.Elevated,
    uncheckedBorderColor = Muse360Colors.StrokeStrong,
)

@Composable
private fun MusePrimaryButton(
    text: String,
    enabled: Boolean = true,
    loading: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(shape)
            .background(
                if (enabled) Muse360Colors.SpectrumBrush
                else Brush.linearGradient(listOf(Muse360Colors.Elevated, Muse360Colors.Highlight)),
            )
            .border(1.dp, Color.White.copy(alpha = if (enabled) 0.24f else 0.08f), shape)
            .clickable(enabled = enabled && !loading, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (loading) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = Color.White)
        } else {
            Text(
                text = text,
                color = if (enabled) Color.White else Muse360Colors.SecondaryText,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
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

    MuseAmbientBackground(intensity = 1.25f) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    MuseLogoMark(size = 84.dp, showTile = true)
                    Muse360Lockup(showMark = false, fontSize = 32.sp)
                    Text(
                        "Movies, TV, Downloads, Calendar & Requests",
                        color = Muse360Colors.SecondaryText,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            item {
                Column(
                    modifier = Modifier
                        .widthIn(max = 480.dp)
                        .fillMaxWidth()
                        .museCard(cornerRadius = 22.dp)
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        "SERVER CONNECTION",
                        color = Muse360Colors.SecondaryText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = serverUrl,
                            onValueChange = { serverUrl = it },
                            label = { Text("Server URL (LAN or HTTPS)") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = museFieldColors(),
                            modifier = Modifier.weight(1f),
                        )
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Muse360Colors.TvIndigo.copy(alpha = 0.22f))
                                .border(1.dp, Muse360Colors.TvIndigo.copy(alpha = 0.50f), RoundedCornerShape(12.dp))
                                .clickable(enabled = serverUrl.isNotBlank()) { appState.probeServer(serverUrl) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.Radar,
                                contentDescription = "Discover Server",
                                tint = if (serverUrl.isNotBlank()) Muse360Colors.MoviesCyan else Muse360Colors.SecondaryText,
                            )
                        }
                    }

                    ui.discoveredServer?.let { info ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Muse360Colors.Success.copy(alpha = 0.12f))
                                .border(1.dp, Muse360Colors.Success.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Rounded.Verified, contentDescription = null, tint = Muse360Colors.Success, modifier = Modifier.size(18.dp))
                            Text(
                                "${info.serverName} · v${info.version}" + if (info.imageCdn?.enabled == true) " · R2 Edge 2.0" else "",
                                color = Muse360Colors.PrimaryText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    // Segmented Password | Pairing Code pill switcher
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Muse360Colors.Elevated)
                            .border(1.dp, Muse360Colors.Stroke, RoundedCornerShape(12.dp))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        listOf(false to "Password", true to "Pairing Code").forEach { (isPairingMode, label) ->
                            val selected = usePairing == isPairingMode
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(if (selected) Muse360Colors.TvIndigo.copy(alpha = 0.28f) else Color.Transparent)
                                    .border(
                                        1.dp,
                                        if (selected) Muse360Colors.TvIndigo.copy(alpha = 0.55f) else Color.Transparent,
                                        RoundedCornerShape(9.dp),
                                    )
                                    .clickable { usePairing = isPairingMode }
                                    .padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    label,
                                    color = if (selected) Muse360Colors.PrimaryText else Muse360Colors.SecondaryText,
                                    fontSize = 13.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                )
                            }
                        }
                    }

                    if (usePairing) {
                        OutlinedTextField(
                            value = pairingCode,
                            onValueChange = { pairingCode = it },
                            label = { Text("8-character pairing code") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = museFieldColors(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        OutlinedTextField(
                            value = username,
                            onValueChange = { username = it },
                            label = { Text("Username") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = museFieldColors(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text("Password") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = museFieldColors(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    MusePrimaryButton(
                        text = if (usePairing) "Pair Device" else "Connect to Muse 360",
                        enabled = serverUrl.isNotBlank() && !ui.isLoading,
                        loading = ui.isLoading,
                        onClick = {
                            if (usePairing) appState.redeemPairing(serverUrl, pairingCode)
                            else appState.signIn(serverUrl, username, password)
                        },
                    )
                }
            }

            ui.toastMessage?.let { msg ->
                item {
                    Text(
                        msg,
                        color = Muse360Colors.Danger,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .widthIn(max = 480.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Muse360Colors.Danger.copy(alpha = 0.12f))
                            .border(1.dp, Muse360Colors.Danger.copy(alpha = 0.32f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
            }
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

    val navItemColors = NavigationBarItemDefaults.colors(
        selectedIconColor = Muse360Colors.MoviesCyan,
        selectedTextColor = Muse360Colors.MoviesCyan,
        indicatorColor = Muse360Colors.MoviesCyan.copy(alpha = 0.16f),
        unselectedIconColor = Muse360Colors.SecondaryText,
        unselectedTextColor = Muse360Colors.SecondaryText,
    )
    val railItemColors = NavigationRailItemDefaults.colors(
        selectedIconColor = Muse360Colors.MoviesCyan,
        selectedTextColor = Muse360Colors.MoviesCyan,
        indicatorColor = Muse360Colors.MoviesCyan.copy(alpha = 0.16f),
        unselectedIconColor = Muse360Colors.SecondaryText,
        unselectedTextColor = Muse360Colors.SecondaryText,
    )

    Scaffold(
        containerColor = Muse360Colors.BgBase,
        bottomBar = {
            if (!isTablet) {
                Column {
                    HorizontalDivider(color = Muse360Colors.Stroke, thickness = 1.dp)
                    NavigationBar(containerColor = Muse360Colors.Surface, tonalElevation = 0.dp) {
                        NavigationBarItem(selected = selectedTab == 0, onClick = { selectedTab = 0 }, colors = navItemColors, icon = { Icon(Icons.Rounded.Home, null) }, label = { Text("Home", fontSize = 11.sp) })
                        NavigationBarItem(selected = selectedTab == 1, onClick = { selectedTab = 1 }, colors = navItemColors, icon = { Icon(Icons.Rounded.Movie, null) }, label = { Text("Library", fontSize = 11.sp) })
                        NavigationBarItem(selected = selectedTab == 2, onClick = { selectedTab = 2 }, colors = navItemColors, icon = { Icon(Icons.Rounded.AutoAwesome, null) }, label = { Text("Discover", fontSize = 11.sp) })
                        NavigationBarItem(
                            selected = selectedTab == 3,
                            onClick = { selectedTab = 3 },
                            colors = navItemColors,
                            icon = {
                                BadgedBox(badge = {
                                    if (ui.queue.isNotEmpty()) {
                                        Badge(containerColor = Muse360Colors.MoviesCyan, contentColor = Muse360Colors.BgBase) {
                                            Text("${ui.queue.size}")
                                        }
                                    }
                                }) {
                                    Icon(Icons.Rounded.Download, null)
                                }
                            },
                            label = { Text("Activity", fontSize = 11.sp) },
                        )
                        NavigationBarItem(selected = selectedTab == 4, onClick = { selectedTab = 4 }, colors = navItemColors, icon = { Icon(Icons.Rounded.Settings, null) }, label = { Text("System", fontSize = 11.sp) })
                    }
                }
            }
        },
    ) { padding ->
        Row(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (isTablet) {
                NavigationRail(
                    containerColor = Muse360Colors.Surface,
                    header = {
                        Box(modifier = Modifier.padding(vertical = 12.dp)) {
                            MuseLogoMark(size = 38.dp, showTile = true)
                        }
                    },
                ) {
                    NavigationRailItem(selected = selectedTab == 0, onClick = { selectedTab = 0 }, colors = railItemColors, icon = { Icon(Icons.Rounded.Home, null) }, label = { Text("Home") })
                    NavigationRailItem(selected = selectedTab == 1, onClick = { selectedTab = 1 }, colors = railItemColors, icon = { Icon(Icons.Rounded.Movie, null) }, label = { Text("Library") })
                    NavigationRailItem(selected = selectedTab == 2, onClick = { selectedTab = 2 }, colors = railItemColors, icon = { Icon(Icons.Rounded.AutoAwesome, null) }, label = { Text("Discover") })
                    NavigationRailItem(
                        selected = selectedTab == 3,
                        onClick = { selectedTab = 3 },
                        colors = railItemColors,
                        icon = {
                            BadgedBox(badge = {
                                if (ui.queue.isNotEmpty()) {
                                    Badge(containerColor = Muse360Colors.MoviesCyan, contentColor = Muse360Colors.BgBase) {
                                        Text("${ui.queue.size}")
                                    }
                                }
                            }) {
                                Icon(Icons.Rounded.Download, null)
                            }
                        },
                        label = { Text("Activity") },
                    )
                    NavigationRailItem(selected = selectedTab == 4, onClick = { selectedTab = 4 }, colors = railItemColors, icon = { Icon(Icons.Rounded.Settings, null) }, label = { Text("System") })
                }
                VerticalDivider(modifier = Modifier.fillMaxHeight(), color = Muse360Colors.Stroke, thickness = 1.dp)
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
    val pendingReqs = ui.requests.count { it.status == "pending" }

    MuseAmbientBackground {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Muse360Lockup(markSize = 30.dp, fontSize = 22.sp)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(Muse360Colors.Elevated)
                                .border(1.dp, Muse360Colors.StrokeStrong, RoundedCornerShape(999.dp))
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (ui.activeRoute == ConnectionRoute.LAN) Muse360Colors.Success else Muse360Colors.MoviesCyan),
                            )
                            Text(
                                ui.activeRoute.name,
                                color = Muse360Colors.PrimaryText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Muse360Colors.Elevated)
                                .border(1.dp, Muse360Colors.Stroke, CircleShape)
                                .clickable { appState.refreshAll() },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = Muse360Colors.MoviesCyan, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth().museCard(16.dp).padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier.size(38.dp).clip(CircleShape).background(Muse360Colors.MoviesCyan.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Dns, contentDescription = null, tint = Muse360Colors.MoviesCyan, modifier = Modifier.size(20.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(ui.session?.serverName ?: "Muse 360", color = Muse360Colors.PrimaryText, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text("Signed in as ${ui.session?.user?.username ?: "user"}", color = Muse360Colors.SecondaryText, fontSize = 12.sp)
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        KpiCard("Movies", ui.totalMovies.toString(), Icons.Rounded.Movie, Muse360Colors.MoviesCyan, Modifier.weight(1f))
                        KpiCard("TV Shows", ui.totalTvShows.toString(), Icons.Rounded.Tv, Muse360Colors.TvIndigo, Modifier.weight(1f))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        KpiCard("Active Queue", ui.queue.size.toString(), Icons.Rounded.Download, Muse360Colors.MusicViolet, Modifier.weight(1f))
                        KpiCard("Pending Requests", pendingReqs.toString(), Icons.Rounded.AutoAwesome, Muse360Colors.Warning, Modifier.weight(1f))
                    }
                }
            }

            ui.droppingToday?.takeIf { it.total > 0 }?.let { drop ->
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth().museCard(16.dp, accent = Muse360Colors.MoviesCyan).padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = Muse360Colors.MoviesCyan, modifier = Modifier.size(18.dp))
                                Text("Dropping Today", color = Muse360Colors.MoviesCyan, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            }
                            Text(drop.date, color = Muse360Colors.SecondaryText, fontSize = 12.sp)
                        }
                        drop.movies.forEach { m ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(m.title, color = Muse360Colors.PrimaryText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                Text(
                                    m.releaseType.replaceFirstChar { it.uppercase() },
                                    color = Muse360Colors.MoviesCyan,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(Muse360Colors.MoviesCyan.copy(alpha = 0.16f))
                                        .padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }
                        drop.episodes.forEach { ep ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "${ep.showTitle} · S${ep.season.toString().padStart(2, '0')}E${ep.episode.toString().padStart(2, '0')}",
                                    color = Muse360Colors.PrimaryText,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f),
                                )
                                if (ep.isSeasonPremiere) {
                                    Text(
                                        "Premiere",
                                        color = Muse360Colors.TvIndigo,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(Muse360Colors.TvIndigo.copy(alpha = 0.22f))
                                            .padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (ui.nowPlaying.isNotEmpty()) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth().museCard(16.dp, accent = Muse360Colors.TvIndigo).padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Muse360Colors.TvIndigo, modifier = Modifier.size(18.dp))
                            Text("Now Playing (${ui.nowPlaying.size})", color = Muse360Colors.TvIndigo, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        }
                        ui.nowPlaying.forEach { stream ->
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(stream.displayTitle, color = Muse360Colors.PrimaryText, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${stream.name ?: "User"} · ${stream.serverName}", color = Muse360Colors.SecondaryText, fontSize = 11.sp)
                                    }
                                    OutlinedButton(onClick = { appState.stopPlayback(stream) }) {
                                        Text("Stop", color = Muse360Colors.Danger, fontSize = 11.sp)
                                    }
                                }
                                LinearProgressIndicator(
                                    progress = { stream.progress.coerceIn(0f, 1f) },
                                    color = Muse360Colors.TvIndigo,
                                    trackColor = Muse360Colors.Highlight,
                                    strokeCap = StrokeCap.Round,
                                    gapSize = 0.dp,
                                    drawStopIndicator = {},
                                    modifier = Modifier.fillMaxWidth().height(5.dp),
                                )
                            }
                        }
                    }
                }
            }

            if (ui.queue.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.Download, contentDescription = null, tint = Muse360Colors.MoviesCyan, modifier = Modifier.size(18.dp))
                            Text("Live Downloads", color = Muse360Colors.PrimaryText, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }
                        ui.queue.take(3).forEach { item ->
                            Column(
                                modifier = Modifier.fillMaxWidth().museCard(14.dp).padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(item.title, color = Muse360Colors.PrimaryText, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                    Spacer(Modifier.width(8.dp))
                                    Text("${(item.progress * 100).toInt()}%", color = Muse360Colors.MoviesCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                                LinearProgressIndicator(
                                    progress = { item.progress.toFloat().coerceIn(0f, 1f) },
                                    color = Muse360Colors.MoviesCyan,
                                    trackColor = Muse360Colors.Highlight,
                                    strokeCap = StrokeCap.Round,
                                    gapSize = 0.dp,
                                    drawStopIndicator = {},
                                    modifier = Modifier.fillMaxWidth().height(5.dp),
                                )
                            }
                        }
                    }
                }
            }

            if (ui.movies.isNotEmpty()) {
                item {
                    SectionRailHeader("Recently Added Movies", Icons.Rounded.Movie, Muse360Colors.MoviesCyan, ui.movies.take(12).size)
                    Spacer(Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(ui.movies.take(12), key = { it.id }) { movie ->
                            PosterCard(
                                url = appState.posterUrl(movie.posterPath, 342),
                                title = movie.title,
                                subtitle = movie.year?.toString(),
                                badge = movie.resolution,
                                badgeAccent = Muse360Colors.MoviesCyan,
                            ) { onSelect(movie) }
                        }
                    }
                }
            }

            if (ui.tvShows.isNotEmpty()) {
                item {
                    SectionRailHeader("Recently Added TV", Icons.Rounded.Tv, Muse360Colors.TvIndigo, ui.tvShows.take(12).size)
                    Spacer(Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(ui.tvShows.take(12), key = { it.id }) { show ->
                            val sub = show.episodes?.let { "${it.have}/${it.total} eps" } ?: show.year?.toString()
                            PosterCard(
                                url = appState.posterUrl(show.posterPath, 342),
                                title = show.title,
                                subtitle = sub,
                                badge = show.resolution,
                                badgeAccent = Muse360Colors.TvIndigo,
                            ) { onSelect(show) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionRailHeader(title: String, icon: ImageVector, accent: Color, count: Int) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
        Text(title, color = Muse360Colors.PrimaryText, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        Text(
            count.toString(),
            color = accent,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(accent.copy(alpha = 0.16f))
                .padding(horizontal = 8.dp, vertical = 3.dp),
        )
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

    MuseAmbientBackground(intensity = 0.8f) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Library", color = Muse360Colors.PrimaryText, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { FilterChip(selected = mediaType == "movie", onClick = { mediaType = "movie" }, colors = museChipColors(), border = museChipBorder(mediaType == "movie"), label = { Text("Movies (${ui.totalMovies})") }) }
                item { FilterChip(selected = mediaType == "tv", onClick = { mediaType = "tv" }, colors = museChipColors(), border = museChipBorder(mediaType == "tv"), label = { Text("TV (${ui.totalTvShows})") }) }
                item { FilterChip(selected = mediaType == "collections", onClick = { mediaType = "collections" }, colors = museChipColors(), border = museChipBorder(mediaType == "collections"), label = { Text("Collections (${ui.smartCollections.size})") }) }
            }
            if (mediaType == "collections") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Smart Collections", color = Muse360Colors.PrimaryText, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Button(
                        onClick = { appState.syncSmartCollections() },
                        colors = ButtonDefaults.buttonColors(containerColor = Muse360Colors.TvIndigo, contentColor = Color.White),
                    ) { Text("Sync All", fontSize = 12.sp) }
                }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(ui.smartCollections, key = { it.id }) { col ->
                        Column(
                            modifier = Modifier.fillMaxWidth().museCard(16.dp).padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(col.name, color = Muse360Colors.PrimaryText, fontWeight = FontWeight.Bold, fontSize = 14.sp)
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
                    leadingIcon = { Icon(Icons.Rounded.Search, null, tint = Muse360Colors.SecondaryText) },
                    placeholder = { Text("Filter library") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = museFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("all" to "All", "available" to "Available", "wanted" to "Wanted").forEach { (k, label) ->
                        FilterChip(selected = statusFilter == k, onClick = { statusFilter = k }, colors = museChipColors(), border = museChipBorder(statusFilter == k), label = { Text(label) })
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
                            subtitle = item.year?.toString(),
                            badge = item.resolution,
                            badgeAccent = if (mediaType == "movie") Muse360Colors.MoviesCyan else Muse360Colors.TvIndigo,
                            modifier = Modifier.fillMaxWidth(),
                        ) { onSelect(item) }
                    }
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
        MuseAmbientBackground(intensity = 0.85f) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            IconButton(onClick = { showReleases = false }) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Muse360Colors.PrimaryText)
                            }
                            Text("Interactive Search", color = Muse360Colors.PrimaryText, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        }
                        OutlinedButton(onClick = { appState.loadInteractiveReleases(entry.id, fresh = true) }) { Text("Fresh") }
                    }
                }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Accepted only", color = Muse360Colors.PrimaryText, fontSize = 13.sp)
                        Switch(checked = acceptedOnly, onCheckedChange = { acceptedOnly = it }, colors = museSwitchColors())
                    }
                }
                if (ui.loadingReleases) {
                    item { CircularProgressIndicator(color = Muse360Colors.MoviesCyan) }
                }
                items(list, key = { "${it.rank}-${it.release.title}" }) { dec ->
                    Column(
                        modifier = Modifier.fillMaxWidth().museCard(14.dp).padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text("#${dec.rank} ${dec.release.title}", color = Muse360Colors.PrimaryText, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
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
        }
        return
    }

    MuseAmbientBackground(intensity = 0.9f) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Muse360Colors.PrimaryText)
                    }
                    Text("Title Details", color = Muse360Colors.PrimaryText, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    AsyncImage(
                        model = appState.posterUrl(entry.posterPath, 500),
                        contentDescription = entry.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .width(116.dp)
                            .aspectRatio(2f / 3f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Muse360Colors.Elevated)
                            .border(1.dp, Muse360Colors.SpecularRim, RoundedCornerShape(14.dp)),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(entry.title, color = Muse360Colors.PrimaryText, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text(listOfNotNull(entry.year?.toString(), entry.resolution, entry.status.uppercase()).joinToString(" · "), color = Muse360Colors.MoviesCyan, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Monitored", color = Muse360Colors.PrimaryText, fontSize = 13.sp)
                            Switch(
                                checked = monitored,
                                onCheckedChange = {
                                    monitored = it
                                    appState.toggleMonitor(entry.id, it)
                                },
                                colors = museSwitchColors(),
                            )
                        }
                        if (ui.qualityTargets.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(ui.qualityTargets, key = { it.id }) { tgt ->
                                    val selected = entry.targetId == tgt.id
                                    FilterChip(
                                        selected = selected,
                                        onClick = { appState.updateWorkTarget(entry.id, tgt.id) },
                                        colors = museChipColors(),
                                        border = museChipBorder(selected),
                                        label = { Text(tgt.name, fontSize = 11.sp) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    MusePrimaryButton(
                        text = "Search Indexers Now",
                        onClick = { appState.searchWorkIndexers(entry.id, entry.title) },
                    )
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
                        modifier = Modifier.fillMaxWidth().museCard(16.dp).padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("Report Media Issue", color = Muse360Colors.Warning, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(listOf("video", "audio", "subtitles", "wrong", "other")) { k ->
                                FilterChip(selected = issueKind == k, onClick = { issueKind = k }, colors = museChipColors(), border = museChipBorder(issueKind == k), label = { Text(k) })
                            }
                        }
                        OutlinedTextField(
                            value = issueMessage,
                            onValueChange = { issueMessage = it },
                            placeholder = { Text("Describe the issue") },
                            shape = RoundedCornerShape(12.dp),
                            colors = museFieldColors(),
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
                item { Text(ov, color = Muse360Colors.SecondaryText, fontSize = 14.sp, lineHeight = 20.sp) }
            }
            detail?.units?.filter { it.kind == "episode" }?.takeIf { it.isNotEmpty() }?.let { eps ->
                item { Text("Episodes (${eps.size})", color = Muse360Colors.PrimaryText, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
                items(eps.take(30), key = { it.id }) { ep ->
                    Row(
                        modifier = Modifier.fillMaxWidth().museCard(12.dp).padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val code = ep.numbering?.aired?.let { a ->
                            if (a.season != null && a.episode != null) "S${a.season.toString().padStart(2, '0')}E${a.episode.toString().padStart(2, '0')} " else ""
                        } ?: ""
                        Text("$code${ep.title ?: "Episode"}", color = Muse360Colors.PrimaryText, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        if (ep.hasFile == true) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = "On disk", tint = Muse360Colors.Success, modifier = Modifier.size(18.dp))
                        }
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

    MuseAmbientBackground(intensity = 0.8f) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Discover & Requests", color = Muse360Colors.PrimaryText, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = section == 0, onClick = { section = 0 }, colors = museChipColors(), border = museChipBorder(section == 0), label = { Text("Discover") })
                FilterChip(selected = section == 1, onClick = { section = 1 }, colors = museChipColors(), border = museChipBorder(section == 1), label = { Text("Requests (${ui.requests.size})") })
            }
            if (section == 0) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        leadingIcon = { Icon(Icons.Rounded.Search, null, tint = Muse360Colors.SecondaryText) },
                        placeholder = { Text("Search movies & TV") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = museFieldColors(),
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = { appState.searchDiscover(query) },
                        colors = ButtonDefaults.buttonColors(containerColor = Muse360Colors.MoviesCyan, contentColor = Muse360Colors.BgBase),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(52.dp),
                    ) { Text("Go", fontWeight = FontWeight.Bold) }
                }
                val list = if (query.isBlank()) ui.trending else ui.searchResults
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(list, key = { "${it.resolvedMediaType}-${it.id}" }) { item ->
                        Row(
                            modifier = Modifier.fillMaxWidth().museCard(16.dp).padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            AsyncImage(
                                model = appState.posterUrl(item.posterPath, 342),
                                contentDescription = item.displayTitle,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .width(64.dp)
                                    .aspectRatio(2f / 3f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Muse360Colors.Elevated)
                                    .border(1.dp, Muse360Colors.Stroke, RoundedCornerShape(10.dp)),
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(item.displayTitle, color = Muse360Colors.PrimaryText, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text(listOfNotNull(item.resolvedMediaType.uppercase(), item.displayYear).joinToString(" · "), color = Muse360Colors.TvIndigo, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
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
                            modifier = Modifier.fillMaxWidth().museCard(16.dp).padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(req.title, color = Muse360Colors.PrimaryText, fontWeight = FontWeight.Bold, fontSize = 15.sp)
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
}

@Composable
private fun ActivityCalendarTab(appState: Muse360AppState, ui: Muse360UiState) {
    var tab by remember { mutableIntStateOf(0) }
    MuseAmbientBackground(intensity = 0.8f) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Activity & Calendar", color = Muse360Colors.PrimaryText, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { FilterChip(selected = tab == 0, onClick = { tab = 0 }, colors = museChipColors(), border = museChipBorder(tab == 0), label = { Text("Queue (${ui.queue.size})") }) }
                item { FilterChip(selected = tab == 1, onClick = { tab = 1 }, colors = museChipColors(), border = museChipBorder(tab == 1), label = { Text("Calendar (${ui.calendar.size})") }) }
                item { FilterChip(selected = tab == 2, onClick = { tab = 2 }, colors = museChipColors(), border = museChipBorder(tab == 2), label = { Text("Radar (${ui.releaseRadar.size})") }) }
                item { FilterChip(selected = tab == 3, onClick = { tab = 3 }, colors = museChipColors(), border = museChipBorder(tab == 3), label = { Text("Issues (${ui.issues.count { it.status == "open" }})") }) }
            }
            when (tab) {
                0 -> {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(ui.queue, key = { it.id }) { item ->
                            Column(
                                modifier = Modifier.fillMaxWidth().museCard(16.dp).padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(item.title, color = Muse360Colors.PrimaryText, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                                    Text("${(item.progress * 100).toInt()}%", color = Muse360Colors.MoviesCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                                LinearProgressIndicator(
                                    progress = { item.progress.toFloat().coerceIn(0f, 1f) },
                                    color = if (item.status == "failed") Muse360Colors.Danger else Muse360Colors.MoviesCyan,
                                    trackColor = Muse360Colors.Highlight,
                                    strokeCap = StrokeCap.Round,
                                    gapSize = 0.dp,
                                    drawStopIndicator = {},
                                    modifier = Modifier.fillMaxWidth().height(5.dp),
                                )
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
                                modifier = Modifier.fillMaxWidth().museCard(16.dp).padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(entry.seriesTitle, color = Muse360Colors.PrimaryText, fontWeight = FontWeight.Bold, fontSize = 14.sp)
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
                                modifier = Modifier.fillMaxWidth().museCard(16.dp).padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(entry.title, color = Muse360Colors.PrimaryText, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    Text("${entry.nextKind.uppercase()} · ${entry.nextDate}", color = Muse360Colors.MoviesCyan, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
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
                                modifier = Modifier.fillMaxWidth().museCard(16.dp).padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(issue.title, color = Muse360Colors.PrimaryText, fontWeight = FontWeight.Bold, fontSize = 14.sp)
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
}

@Composable
private fun SystemTab(appState: Muse360AppState, ui: Muse360UiState) {
    MuseAmbientBackground(intensity = 0.8f) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item { Text("System Health", color = Muse360Colors.PrimaryText, fontSize = 24.sp, fontWeight = FontWeight.Bold) }
            if (ui.mediaServers.isNotEmpty()) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth().museCard(16.dp).padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Media Servers", color = Muse360Colors.PrimaryText, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            OutlinedButton(onClick = { appState.syncMediaServers() }) { Text("Sync All", fontSize = 11.sp) }
                        }
                        ui.mediaServers.forEach { srv ->
                            val unmatched = (srv.unmatched?.movie ?: 0) + (srv.unmatched?.show ?: 0)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${srv.name} (${srv.kind})", color = Muse360Colors.PrimaryText, fontSize = 13.sp)
                                Text(
                                    if (unmatched == 0) "Matched" else "$unmatched unmatched",
                                    color = if (unmatched == 0) Muse360Colors.Success else Muse360Colors.Warning,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            }
            if (ui.notificationChannels.isNotEmpty()) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth().museCard(16.dp).padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text("Notification Channels", color = Muse360Colors.PrimaryText, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        ui.notificationChannels.forEach { ch ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${ch.name} (${ch.kind})", color = Muse360Colors.PrimaryText, fontSize = 13.sp)
                                Text(
                                    if (ch.enabled) "${ch.eventTypes.size} events" else "Paused",
                                    color = if (ch.enabled) Muse360Colors.MoviesCyan else Muse360Colors.SecondaryText,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            }
            ui.systemStatus?.let { status ->
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth().museCard(16.dp).padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text("Muse 360 v${status.runtime.museVersion}", color = Muse360Colors.PrimaryText, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text("Node ${status.runtime.nodeVersion} (${status.runtime.platform})", color = Muse360Colors.SecondaryText, fontSize = 12.sp)
                    }
                }
                items(status.disks, key = { it.id }) { disk ->
                    Column(
                        modifier = Modifier.fillMaxWidth().museCard(16.dp).padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(disk.path, color = Muse360Colors.PrimaryText, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text("${disk.usedPct ?: 0}%", color = if (disk.lowSpace == true) Muse360Colors.Danger else Muse360Colors.MoviesCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        LinearProgressIndicator(
                            progress = { ((disk.usedPct ?: 0) / 100f).coerceIn(0f, 1f) },
                            color = if (disk.lowSpace == true) Muse360Colors.Danger else Muse360Colors.MoviesCyan,
                            trackColor = Muse360Colors.Highlight,
                            strokeCap = StrokeCap.Round,
                            modifier = Modifier.fillMaxWidth().height(5.dp),
                        )
                    }
                }
                items(status.tasks.take(6), key = { it.kind }) { task ->
                    Row(
                        modifier = Modifier.fillMaxWidth().museCard(14.dp).padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(task.label, color = Muse360Colors.PrimaryText, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                            Text(task.lastStatus ?: "Idle", color = Muse360Colors.SecondaryText, fontSize = 11.sp)
                        }
                        OutlinedButton(onClick = { appState.triggerTask(task) }) { Text("Run", fontSize = 12.sp) }
                    }
                }
            }
            item {
                Button(
                    onClick = { appState.signOut() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Muse360Colors.Danger.copy(alpha = 0.18f),
                        contentColor = Muse360Colors.Danger,
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .border(1.dp, Muse360Colors.Danger.copy(alpha = 0.35f), RoundedCornerShape(14.dp)),
                ) {
                    Text("Sign Out", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun KpiCard(
    label: String,
    value: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.museCard(16.dp).padding(13.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.weight(1f)) {
            Text(label, color = Muse360Colors.SecondaryText, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(value, color = Muse360Colors.PrimaryText, fontSize = 21.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(6.dp))
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun PosterCard(
    url: String?,
    title: String,
    subtitle: String?,
    badge: String? = null,
    badgeAccent: Color = Muse360Colors.MoviesCyan,
    modifier: Modifier = Modifier.width(114.dp),
    onClick: () -> Unit,
) {
    val posterShape = RoundedCornerShape(12.dp)
    Column(modifier = modifier.clickable(onClick = onClick), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(posterShape)
                .background(Brush.linearGradient(listOf(Muse360Colors.Highlight, Muse360Colors.Surface)))
                .border(1.dp, Muse360Colors.SpecularRim, posterShape),
        ) {
            Column(
                modifier = Modifier.align(Alignment.Center).padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(Icons.Rounded.Movie, contentDescription = null, tint = badgeAccent.copy(alpha = 0.55f), modifier = Modifier.size(22.dp))
                Text(title, color = Muse360Colors.SecondaryText, fontSize = 10.sp, maxLines = 2, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis)
            }
            if (!url.isNullOrBlank()) {
                AsyncImage(
                    model = url,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            if (!badge.isNullOrBlank()) {
                Text(
                    badge,
                    color = Color.White,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.Black.copy(alpha = 0.76f))
                        .border(0.75.dp, badgeAccent.copy(alpha = 0.60f), RoundedCornerShape(999.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
        Text(title, color = Muse360Colors.PrimaryText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (!subtitle.isNullOrBlank()) {
            Text(subtitle, color = Muse360Colors.SecondaryText, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
