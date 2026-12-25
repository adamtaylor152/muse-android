package com.muse360.tv

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.muse360.app.ui.Muse360Colors
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as MuseTvApp
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                app.connection.session.map { it != null }.distinctUntilChanged().collectLatest { if (it) app.followChanges() }
            }
        }
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = Muse360Colors.BgBase, surface = Muse360Colors.Surface)) {
                Box(Modifier.fillMaxSize().background(Muse360Colors.BgBase)) { MuseTv(app) }
            }
        }
    }
}

/** The pages that open on top of the tabs. */
sealed interface Screen {
    data object Tabs : Screen
    data class TitlePage(val id: String) : Screen
    data class EpisodePage(val id: String) : Screen
    data class Watch(val titleId: String, val episodeId: String? = null, val fromStart: Boolean = false) : Screen
}

@Composable
private fun MuseTv(app: MuseTvApp) {
    val session by app.connection.session.collectAsState()
    var entered by remember { mutableStateOf(false) }
    when {
        session == null -> {
            entered = false
            SignIn(app)
        }
        !entered -> Profiles(app, onEntered = { entered = true })
        else -> Pages(app, chooseProfile = { entered = false })
    }
}

@Composable
private fun Pages(app: MuseTvApp, chooseProfile: () -> Unit) {
    val stack = remember { mutableStateListOf<Screen>(Screen.Tabs) }
    val kept = rememberSaveableStateHolder()
    val depth = stack.lastIndex
    fun back() {
        kept.removeState("$depth ${stack.last()}")
        stack.removeAt(stack.lastIndex)
    }
    BackHandler(enabled = depth > 0, onBack = ::back)
    val name = "$depth ${stack.last()}"
    key(name) {
        kept.SaveableStateProvider(name) {
            when (val screen = stack.last()) {
                Screen.Tabs -> Tabs(app, open = { stack.add(it) }, chooseProfile)
                is Screen.TitlePage -> TitlePage(app, screen.id, open = { stack.add(it) })
                is Screen.EpisodePage -> EpisodePage(app, screen.id, open = { stack.add(it) }, replace = { stack[stack.lastIndex] = it })
                is Screen.Watch -> Watch(app, screen, onClose = { if (stack.last() == screen) back() })
            }
        }
    }
}
