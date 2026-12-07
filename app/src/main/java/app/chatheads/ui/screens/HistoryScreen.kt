package app.chatheads.ui.screens

import android.text.format.DateFormat
import android.text.format.DateUtils
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.chatheads.ChatHeadsApp
import app.chatheads.data.AppSettings
import app.chatheads.data.NotificationRecord
import app.chatheads.ui.components.RecordAvatar
import app.chatheads.ui.components.RichNotificationContent
import app.chatheads.ui.theme.GlassSurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Date

private const val PAGE = 100

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HistoryScreen(app: ChatHeadsApp, settings: AppSettings) {
    val dao = remember { app.db.dao() }
    val scope = rememberCoroutineScope()
    var query by rememberSaveable { mutableStateOf("") }
    var pkg by rememberSaveable { mutableStateOf<String?>(null) }
    var limit by remember(query, pkg) { mutableIntStateOf(PAGE) }
    val records by remember(query, pkg, limit) { dao.observe(query.trim(), pkg, limit) }.collectAsState(initial = emptyList())
    val total by remember { dao.count() }.collectAsState(initial = 0)
    val apps by remember { dao.apps() }.collectAsState(initial = emptyList())
    var selected by remember { mutableStateOf<NotificationRecord?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    // Endless scrolling: load another page when we get near the bottom.
    LaunchedEffect(listState, records.size, limit) {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
            .collect { last -> if (records.size >= limit && last >= listState.layoutInfo.totalItemsCount - 15) limit += PAGE }
    }

    fun deleteRecord(r: NotificationRecord) = scope.launch {
        withContext(Dispatchers.IO) {
            dao.delete(r.id)
            val orphaned = r.allMediaPaths().filter { dao.referencesTo(it) == 0 }
            app.media.delete(orphaned)
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                ScreenTitle("History", "$total saved · kept forever until you clear it")
            }
            IconButton(onClick = { confirmClear = true }, modifier = Modifier.padding(end = 8.dp)) {
                Icon(Icons.Filled.DeleteForever, contentDescription = "Clear history")
            }
        }
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            placeholder = { Text("Search notifications") },
            singleLine = true,
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item { FilterChip(selected = pkg == null, onClick = { pkg = null }, label = { Text("All") }) }
            items(apps, key = { it.packageName }) { a ->
                FilterChip(selected = pkg == a.packageName, onClick = { pkg = if (pkg == a.packageName) null else a.packageName }, label = { Text(a.appLabel) })
            }
        }

        if (records.isEmpty()) {
            Text(
                if (query.isBlank()) "Nothing yet. Notifications you receive will show up here." else "No matches.",
                modifier = Modifier.padding(24.dp),
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
            )
        }

        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            var lastDay: String? = null
            records.forEach { r ->
                val day = dayLabel(r.postedAt)
                if (day != lastDay) {
                    lastDay = day
                    item(key = "day-$day-${r.id}") { SectionLabel(day) }
                }
                item(key = r.id) {
                    GlassSurface(
                        Modifier.fillMaxWidth().combinedClickable(
                            onClick = { selected = r },
                            onLongClick = { deleteRecord(r) },
                        ),
                        shape = RoundedCornerShape(22.dp),
                    ) {
                        HistoryRow(r, settings)
                    }
                }
            }
        }
    }

    selected?.let { r ->
        Dialog(onDismissRequest = { selected = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            GlassSurface(
                Modifier.fillMaxWidth().padding(16.dp)
                    .heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.85f).dp),
            ) {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RecordAvatar(r, Modifier.size(40.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(r.headline(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "${r.appLabel} · ${DateFormat.getMediumDateFormat(app).format(Date(r.postedAt))} ${DateFormat.getTimeFormat(app).format(Date(r.postedAt))}",
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                    RichNotificationContent(r, autoplay = settings.autoplayVideo, showTitle = r.conversationTitle != null && r.title != r.conversationTitle)
                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                        TextButton(onClick = { deleteRecord(r); selected = null }) { Text("Delete") }
                        TextButton(onClick = { selected = null }) { Text("Close") }
                    }
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear all history?") },
            text = { Text("This permanently deletes all $total saved notifications and their pictures and videos.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    scope.launch { withContext(Dispatchers.IO) { dao.clear(); app.media.clearAll() } }
                }) { Text("Clear") }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun HistoryRow(r: NotificationRecord, settings: AppSettings) {
    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RecordAvatar(r, Modifier.size(38.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(r.headline(), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(r.appLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
            }
            Text(
                DateUtils.formatDateTime(LocalContext.current, r.postedAt, DateUtils.FORMAT_SHOW_TIME),
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            )
        }
        RichNotificationContent(r, autoplay = false, compact = true, showTitle = false)
    }
}

private fun dayLabel(time: Long): String = when {
    DateUtils.isToday(time) -> "Today"
    DateUtils.isToday(time + DateUtils.DAY_IN_MILLIS) -> "Yesterday"
    else -> java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM).format(Date(time))
}
