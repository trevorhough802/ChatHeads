package app.chatheads.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.chatheads.data.AppSettings
import app.chatheads.data.InstalledApp
import app.chatheads.data.InstalledApps
import app.chatheads.ui.UpdateSettings
import app.chatheads.ui.components.AppIcon
import app.chatheads.ui.theme.GlassSurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun AppsScreen(settings: AppSettings, update: UpdateSettings) {
    val context = LocalContext.current
    val apps by produceState<List<InstalledApp>?>(null) {
        value = withContext(Dispatchers.IO) { InstalledApps.load(context) }
    }
    var query by rememberSaveable { mutableStateOf("") }
    var showSystem by rememberSaveable { mutableStateOf(true) }
    var onlyEnabled by rememberSaveable { mutableStateOf(false) }

    val list = apps
    val filtered = remember(list, query, showSystem, onlyEnabled, settings) {
        list.orEmpty().filter { a ->
            (showSystem || !a.isSystem) &&
                (!onlyEnabled || settings.isAppEnabled(a.packageName)) &&
                (query.isBlank() || a.label.contains(query, true) || a.packageName.contains(query, true))
        }
    }
    val enabledCount = list?.count { settings.isAppEnabled(it.packageName) } ?: 0

    Column(Modifier.fillMaxSize()) {
        ScreenTitle("Apps", "Choose which apps pop up as chat heads. System apps included.")
        GlassSurface(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("All apps", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            if (list == null) "Loading…" else "$enabledCount of ${list.size} enabled",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Button(onClick = { update { it.allOn() } }) { Text("All on") }
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(onClick = { update { it.allOff() } }) { Text("All off") }
                }
                Text(
                    if (settings.allAppsByDefault) "New apps you install will be ON automatically." else "New apps you install will be OFF until you turn them on.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                )
            }
        }
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            placeholder = { Text("Search apps") },
            singleLine = true,
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        )
        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = showSystem, onClick = { showSystem = !showSystem }, label = { Text("System apps") })
            FilterChip(selected = onlyEnabled, onClick = { onlyEnabled = !onlyEnabled }, label = { Text("Only enabled") })
        }
        if (list == null) {
            Row(Modifier.fillMaxWidth().padding(32.dp), horizontalArrangement = Arrangement.Center) { CircularProgressIndicator() }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(filtered, key = { it.packageName }) { app ->
                    val enabled = settings.isAppEnabled(app.packageName)
                    GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
                        Row(
                            Modifier.fillMaxWidth()
                                .clickable { update { it.toggleApp(app.packageName) } }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AppIcon(app.packageName, Modifier.size(40.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(app.label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    (if (app.isSystem) "System · " else "") + app.packageName,
                                    style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                                )
                            }
                            Switch(checked = enabled, onCheckedChange = { update { s -> s.toggleApp(app.packageName) } })
                        }
                    }
                }
            }
        }
    }
}
