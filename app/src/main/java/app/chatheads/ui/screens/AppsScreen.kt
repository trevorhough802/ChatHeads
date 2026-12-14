package app.chatheads.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.ToggleOn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.chatheads.data.AppSettings
import app.chatheads.data.InstalledApp
import app.chatheads.data.InstalledApps
import app.chatheads.ui.TabBarClearance
import app.chatheads.ui.UpdateSettings
import app.chatheads.ui.components.AppIcon
import app.chatheads.ui.components.GroupRow
import app.chatheads.ui.components.GroupedSection
import app.chatheads.ui.components.LargeTitle
import app.chatheads.ui.components.RowDivider
import app.chatheads.ui.components.SegmentedControl
import app.chatheads.ui.components.Tint
import app.chatheads.ui.components.ToggleRow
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
    var filter by rememberSaveable { mutableIntStateOf(0) } // 0 all, 1 on, 2 off

    val list = apps
    val filtered = remember(list, query, showSystem, filter, settings) {
        list.orEmpty().filter { a ->
            val on = settings.isAppEnabled(a.packageName)
            (showSystem || !a.isSystem) &&
                (filter == 0 || (filter == 1) == on) &&
                (query.isBlank() || a.label.contains(query, true) || a.packageName.contains(query, true))
        }
    }
    val enabledCount = list?.count { settings.isAppEnabled(it.packageName) } ?: 0
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = TabBarClearance)) {
        item {
            LargeTitle("Apps", if (list == null) "Loading apps…" else "$enabledCount of ${list.size} get chat heads")
            GroupedSection(footer = if (settings.allAppsByDefault) "Apps you install later will get chat heads automatically." else "Apps you install later stay off until you turn them on.") {
                GroupRow(
                    "All apps", icon = Icons.Filled.ToggleOn, iconColor = Tint.Green, showChevron = false,
                    trailing = {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PillButton("All on") { update { it.allOn() } }
                            PillButton("All off", color = Tint.Red) { update { it.allOff() } }
                        }
                    },
                )
                RowDivider()
                ToggleRow("Show system apps", checked = showSystem, icon = Icons.Filled.Android, iconColor = Tint.Gray) { showSystem = it }
            }
            Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                SearchField(query, "Search apps") { query = it }
                Spacer(Modifier.height(10.dp))
                SegmentedControl(listOf("All", "On", "Off"), filter) { filter = it }
            }
        }
        if (list == null) {
            item { Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
        } else if (filtered.isEmpty()) {
            item {
                Text(
                    "No apps match.", color = scheme.onSurface.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth().padding(32.dp), style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
        itemsIndexed(filtered, key = { _, a -> a.packageName }) { i, app ->
            val enabled = settings.isAppEnabled(app.packageName)
            Column(
                Modifier.padding(horizontal = 16.dp).fillMaxWidth()
                    .clip(groupedShape(i, filtered.size))
                    .background(scheme.surface.copy(alpha = 0.62f)),
            ) {
                Row(
                    Modifier.fillMaxWidth()
                        // One accessible switch per app row: TalkBack reads "WhatsApp, switch, on".
                        .toggleable(value = enabled, role = Role.Switch) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            update { s -> s.toggleApp(app.packageName) }
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppIcon(app.packageName, Modifier.size(36.dp))
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(app.label, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            if (app.isSystem) "System app" else app.packageName,
                            style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            color = scheme.onSurface.copy(alpha = 0.5f),
                        )
                    }
                    Switch(
                        checked = enabled,
                        onCheckedChange = null,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = Color(0xFF34C759), checkedThumbColor = Color.White, checkedBorderColor = Color.Transparent,
                            uncheckedThumbColor = Color.White, uncheckedTrackColor = scheme.onSurface.copy(alpha = 0.16f),
                            uncheckedBorderColor = Color.Transparent,
                        ),
                    )
                }
                if (i < filtered.size - 1) RowDivider(inset = 64.dp)
            }
        }
    }
}
