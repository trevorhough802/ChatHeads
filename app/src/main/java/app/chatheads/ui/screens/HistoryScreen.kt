package app.chatheads.ui.screens

import android.text.format.DateFormat
import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.cachedIn
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import androidx.paging.insertSeparators
import androidx.paging.map
import app.chatheads.ChatHeadsApp
import app.chatheads.data.AppSettings
import app.chatheads.data.NotificationRecord
import app.chatheads.ui.TabBarClearance
import app.chatheads.ui.components.AppIcon
import app.chatheads.ui.components.LargeTitle
import app.chatheads.ui.components.RecordAvatar
import app.chatheads.ui.components.RichNotificationContent
import app.chatheads.ui.components.pressScale
import app.chatheads.ui.theme.GlassSurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Date

private sealed interface HistoryRowItem {
    data class Header(val label: String) : HistoryRowItem
    data class Entry(val record: NotificationRecord) : HistoryRowItem
}

@Composable
fun HistoryScreen(app: ChatHeadsApp, settings: AppSettings) {
    val dao = remember { app.db.dao() }
    val scope = rememberCoroutineScope()
    var query by rememberSaveable { mutableStateOf("") }
    var searched by remember { mutableStateOf("") }
    var pkg by rememberSaveable { mutableStateOf<String?>(null) }
    var selected by remember { mutableStateOf<NotificationRecord?>(null) }
    var toDelete by remember { mutableStateOf<NotificationRecord?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    val total by remember { dao.count() }.collectAsState(initial = 0)
    val apps by remember { dao.apps() }.collectAsState(initial = emptyList())

    // Debounce typing so the database isn't queried on every keystroke.
    LaunchedEffect(query) { delay(250); searched = query.trim() }

    // Paged: only what's on screen (plus a little) is ever loaded, however big the history gets.
    val rows = remember(searched, pkg) {
        Pager(PagingConfig(pageSize = 40, prefetchDistance = 20, enablePlaceholders = false)) { dao.paging(searched, pkg) }
            .flow
            .map { data ->
                data.map<NotificationRecord, HistoryRowItem> { HistoryRowItem.Entry(it) }
                    .insertSeparators { before, after ->
                        val a = (after as? HistoryRowItem.Entry)?.record ?: return@insertSeparators null
                        val b = (before as? HistoryRowItem.Entry)?.record
                        val label = dayLabel(a.postedAt)
                        if (b == null || dayLabel(b.postedAt) != label) HistoryRowItem.Header(label) else null
                    }
            }
            .cachedIn(scope)
    }.collectAsLazyPagingItems()

    fun deleteRecord(r: NotificationRecord) = scope.launch {
        withContext(Dispatchers.IO) {
            dao.delete(r.id)
            val orphaned = r.allMediaPaths().filter { dao.referencesTo(it) == 0 }
            app.media.delete(orphaned)
        }
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = TabBarClearance),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "top") {
            Column {
                LargeTitle("History", "$total saved · kept until you delete them") {
                    IconButton(onClick = { confirmClear = true }) { Icon(Icons.Filled.DeleteOutline, contentDescription = "Clear history") }
                }
                SearchField(query, "Search everything", Modifier.padding(horizontal = 16.dp)) { query = it }
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item { FilterPill("All", null, pkg == null) { pkg = null } }
                    items(apps, key = { it.packageName }) { a ->
                        FilterPill(a.appLabel, a.packageName, pkg == a.packageName) {
                            pkg = if (pkg == a.packageName) null else a.packageName
                        }
                    }
                }
            }
        }

        if (rows.itemCount == 0) {
            item(key = "empty") {
                Column(Modifier.fillMaxWidth().padding(top = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Filled.Inbox, null, tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f), modifier = Modifier.size(56.dp))
                    Spacer(Modifier.size(8.dp))
                    Text(
                        if (searched.isBlank()) "No notifications yet" else "No results",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        if (searched.isBlank()) "Everything you receive will be kept here." else "Try a different search.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                    )
                }
            }
        }

        items(
            count = rows.itemCount,
            key = rows.itemKey { if (it is HistoryRowItem.Header) "d-${it.label}" else (it as HistoryRowItem.Entry).record.id },
        ) { index ->
            when (val row = rows[index]) {
                is HistoryRowItem.Header -> SectionLabel(row.label)
                is HistoryRowItem.Entry -> {
                    val r = row.record
                    GlassSurface(
                        Modifier.padding(horizontal = 16.dp).fillMaxWidth()
                            .pressScale(onClick = { selected = r }, onLongClick = { toDelete = r }),
                        shape = RoundedCornerShape(22.dp),
                    ) {
                        HistoryRow(r)
                    }
                }
                null -> Spacer(Modifier.size(1.dp))
            }
        }
    }

    selected?.let { r ->
        Dialog(onDismissRequest = { selected = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            GlassSurface(
                Modifier.fillMaxWidth().padding(16.dp)
                    .heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.85f).dp),
                shape = RoundedCornerShape(30.dp),
            ) {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    val context = LocalContext.current
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RecordAvatar(r, Modifier.size(44.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(r.headline(), style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${r.appLabel} · ${DateFormat.getMediumDateFormat(context).format(Date(r.postedAt))}, " +
                                    DateFormat.getTimeFormat(context).format(Date(r.postedAt)),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                            )
                        }
                        IconButton(onClick = { app.speaker.speak(r, settings) }) {
                            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Read aloud")
                        }
                    }
                    RichNotificationContent(r, autoplay = settings.autoplayVideo, showTitle = r.conversationTitle != null && r.title != r.conversationTitle)
                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                        TextButton(onClick = { toDelete = r; selected = null }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                        TextButton(onClick = { selected = null }) { Text("Done") }
                    }
                }
            }
        }
    }

    toDelete?.let { r ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            shape = RoundedCornerShape(28.dp),
            title = { Text("Delete this notification?") },
            text = { Text(r.preview().take(120)) },
            confirmButton = { TextButton(onClick = { deleteRecord(r); toDelete = null }) { Text("Delete", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Cancel") } },
        )
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            shape = RoundedCornerShape(28.dp),
            title = { Text("Clear all history?") },
            text = { Text("This permanently deletes all $total saved notifications and their pictures and videos.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    scope.launch { withContext(Dispatchers.IO) { dao.clear(); app.media.clearAll() } }
                }) { Text("Clear all", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun FilterPill(label: String, pkg: String?, selected: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.pressScale(onClick).clip(CircleShape)
            .background(if (selected) scheme.primary else scheme.onSurface.copy(alpha = 0.07f))
            .padding(start = if (pkg != null) 6.dp else 14.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (pkg != null) {
            AppIcon(pkg, Modifier.size(20.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(
            label, style = MaterialTheme.typography.labelLarge, maxLines = 1,
            color = if (selected) scheme.onPrimary else scheme.onSurface,
        )
    }
}

@Composable
private fun HistoryRow(r: NotificationRecord) {
    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RecordAvatar(r, Modifier.size(38.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(r.headline(), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(r.appLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f))
            }
            Text(
                DateUtils.formatDateTime(LocalContext.current, r.postedAt, DateUtils.FORMAT_SHOW_TIME),
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
            )
        }
        RichNotificationContent(r, autoplay = false, compact = true, showTitle = false)
    }
}

private fun dayLabel(time: Long): String = when {
    DateUtils.isToday(time) -> "Today"
    DateUtils.isToday(time + DateUtils.DAY_IN_MILLIS) -> "Yesterday"
    else -> java.text.DateFormat.getDateInstance(java.text.DateFormat.FULL).format(Date(time))
}
