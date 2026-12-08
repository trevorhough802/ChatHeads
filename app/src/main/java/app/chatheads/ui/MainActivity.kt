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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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

private data class Tab(val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("Home", Icons.Filled.Home),
    Tab("Apps", Icons.Filled.Apps),
    Tab("History", Icons.Filled.History),
    Tab("Style", Icons.Filled.Palette),
)

@Composable
private fun MainScreen(app: ChatHeadsApp, settings: AppSettings) {
    val scope = rememberCoroutineScope()
    val update: UpdateSettings = { f -> scope.launch { app.settingsRepo.update(f) } }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Box(Modifier.fillMaxSize()) {
        AppBackdrop(Modifier.fillMaxSize())
        Scaffold(
            containerColor = Color.Transparent,
            bottomBar = {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)) {
                    tabs.forEachIndexed { i, t ->
                        NavigationBarItem(
                            selected = tab == i,
                            onClick = { tab = i },
                            icon = { Icon(t.icon, contentDescription = null) },
                            label = { Text(t.label) },
                        )
                    }
                }
            },
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                when (tab) {
                    0 -> HomeScreen(settings, update)
                    1 -> AppsScreen(settings, update)
                    2 -> HistoryScreen(app, settings)
                    else -> CustomizeScreen(settings, update)
                }
            }
        }
    }
}
