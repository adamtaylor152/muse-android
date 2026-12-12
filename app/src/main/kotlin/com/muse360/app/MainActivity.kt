package com.muse360.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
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
        enableEdgeToEdge()
        appState = Muse360AppState(applicationContext)
        intent?.dataString?.let { appState.handleIncomingUri(it) }

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Muse360Colors.MoviesCyan,
                    secondary = Muse360Colors.TvIndigo,
                    tertiary = Muse360Colors.MusicViolet,
                    background = Muse360Colors.BgBase,
                    surface = Muse360Colors.Surface,
                    onBackground = Color.White,
                    onSurface = Color.White,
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
