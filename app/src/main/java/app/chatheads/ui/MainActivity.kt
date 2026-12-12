package app.chatheads.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Palette
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import app.chatheads.ui.components.FloatingTabBar
import app.chatheads.ui.components.TabItem
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.chatheads.ChatHeadsApp
import app.chatheads.data.AppSettings
import app.chatheads.ui.screens.AppsScreen
import app.chatheads.ui.screens.CustomizeScreen
import app.chatheads.ui.screens.HistoryScreen
import app.chatheads.ui.screens.HomeScreen
import app.chatheads.ui.theme.AppBackdrop
import app.chatheads.ui.theme.ChatHeadsTheme
import kotlinx.coroutines.launch

typealias UpdateSettings = ((AppSettings) -> AppSettings) -> Unit

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as ChatHeadsApp
        setContent {
            val settings by app.settingsRepo.settings.collectAsStateWithLifecycle(initialValue = null)
            val s = settings
            if (s != null) {
                ChatHeadsTheme(s) { MainScreen(app, s) }
            }
        }
    }
}

private val tabs = listOf(
    TabItem("Home", Icons.Filled.Home),
    TabItem("Apps", Icons.Filled.Apps),
    TabItem("History", Icons.Filled.History),
    TabItem("Style", Icons.Filled.Palette),
)

/** Space screens leave at the bottom so content can scroll out from under the floating tab bar. */
val TabBarClearance = 112.dp

@Composable
private fun MainScreen(app: ChatHeadsApp, settings: AppSettings) {
    val scope = rememberCoroutineScope()
    val update: UpdateSettings = { f -> scope.launch { app.settingsRepo.update(f) } }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Box(Modifier.fillMaxSize()) {
        AppBackdrop(Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().statusBarsPadding()) {
            AnimatedContent(
                targetState = tab,
                transitionSpec = {
                    (fadeIn(tween(220)) + slideInVertically(tween(260)) { it / 40 }) togetherWith fadeOut(tween(120))
                },
                label = "tabs",
            ) { t ->
                when (t) {
                    0 -> HomeScreen(app, settings, update)
                    1 -> AppsScreen(settings, update)
                    2 -> HistoryScreen(app, settings)
                    else -> CustomizeScreen(app, settings, update)
                }
            }
        }
        FloatingTabBar(
            tabs, tab,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 12.dp).fillMaxWidth(),
        ) { tab = it }
    }
}
