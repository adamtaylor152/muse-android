package com.muse360.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import com.muse360.app.ui.Muse360Colors
import com.muse360.app.ui.Muse360RootScreen

class MainActivity : ComponentActivity() {
    private lateinit var appState: Muse360AppState

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        appState = Muse360AppState(applicationContext)
        intent?.dataString?.let { appState.handleIncomingUri(it) }

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Muse360Colors.MoviesCyan,
                    onPrimary = Muse360Colors.BgBase,
                    primaryContainer = Muse360Colors.Elevated,
                    onPrimaryContainer = Muse360Colors.MoviesCyan,
                    secondary = Muse360Colors.TvIndigo,
                    onSecondary = Color.White,
                    secondaryContainer = Muse360Colors.TvIndigo.copy(alpha = 0.22f),
                    onSecondaryContainer = Muse360Colors.PrimaryText,
                    tertiary = Muse360Colors.MusicViolet,
                    onTertiary = Color.White,
                    background = Muse360Colors.BgBase,
                    onBackground = Muse360Colors.PrimaryText,
                    surface = Muse360Colors.Surface,
                    onSurface = Muse360Colors.PrimaryText,
                    surfaceVariant = Muse360Colors.Elevated,
                    onSurfaceVariant = Muse360Colors.SecondaryText,
                    outline = Muse360Colors.StrokeStrong,
                    outlineVariant = Muse360Colors.Stroke,
                ),
            ) {
                Muse360RootScreen(appState)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.dataString?.let { appState.handleIncomingUri(it) }
    }
}
