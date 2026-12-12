package app.chatheads.overlay

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshotFlow
import app.chatheads.data.NotificationRecord
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.chatheads.ui.components.AppIcon
import app.chatheads.ui.components.RichNotificationContent
import app.chatheads.ui.components.relativeTime
import app.chatheads.ui.theme.GlassSurface
import app.chatheads.ui.theme.LocalGlass

@Composable
fun PopupScreen(controller: OverlayController) {
    val settings = controller.settings
    val glass = LocalGlass.current
    val scrim = if (controller.blurActive) Color.Black.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.40f)
    val noRipple = remember { MutableInteractionSource() }
    val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.72f).dp
    val visible = remember { MutableTransitionState(false).apply { targetState = true } }

    Box(
        Modifier
            .fillMaxSize()
            .background(scrim)
            .clickable(interactionSource = noRipple, indication = null) { controller.closePopup() }
            .imePadding(),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(top = 44.dp, start = 12.dp, end = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Row of all chat heads; tap to switch conversation.
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(horizontal = 4.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(controller.groups, key = { it.key }) { g ->
                    val selected = g.key == controller.selectedKey
                    Box(
                        Modifier
                            .size(if (selected) 54.dp else 46.dp)
                            .clip(CircleShape)
                            .border(if (selected) 2.5.dp else 1.dp, if (selected) glass.accent else Color.White.copy(alpha = 0.6f), CircleShape)
                            .clickable { controller.selectedKey = g.key },
                    ) {
                        val avatar = g.avatar
                        if (avatar != null) {
                            Image(avatar.asImageBitmap(), contentDescription = g.appLabel, modifier = Modifier.fillMaxSize().clip(CircleShape))
                        } else {
                            AppIcon(g.packageName, Modifier.fillMaxSize().background(Color.White, CircleShape).padding(6.dp))
                        }
                    }
                }
            }

            val group = controller.groups.firstOrNull { it.key == controller.selectedKey } ?: controller.groups.firstOrNull()
            AnimatedVisibility(
                visibleState = visible,
                enter = fadeIn() + scaleIn(initialScale = 0.85f, animationSpec = spring(dampingRatio = 0.7f)),
            ) {
                if (group != null) {
                    GlassSurface(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(max = maxHeight)
                            .clickable(interactionSource = noRipple, indication = null) { /* swallow taps */ },
                    ) {
                        GroupPanel(controller, group, settings.autoplayVideo)
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupPanel(controller: OverlayController, group: BubbleGroup, autoplay: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIcon(group.packageName, Modifier.size(28.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    group.title ?: group.appLabel, style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    group.appLabel + if (group.items.size > 1) " · ${group.items.size} notifications" else "",
                    style = MaterialTheme.typography.labelMedium, color = scheme.onSurface.copy(alpha = 0.65f),
                )
            }
            if (group.items.size > 1) {
                IconButton(onClick = { group.items.toList().forEach { controller.dismissItem(group, it) } }) {
                    Icon(Icons.Filled.DeleteSweep, contentDescription = "Dismiss all")
                }
            }
            IconButton(onClick = { controller.removeGroup(group) }) {
                Icon(Icons.Filled.Close, contentDescription = "Close chat head")
            }
        }
        HorizontalDivider(color = scheme.onSurface.copy(alpha = 0.08f))

        // Saved history for this chat head, loaded a page at a time as you scroll (unlimited, stays fast).
        val showHistory = controller.settings.showHistoryInPopup
        val history = remember(group.key) { mutableStateListOf<NotificationRecord>() }
        var exhausted by remember(group.key) { mutableStateOf(false) }
        var loading by remember(group.key) { mutableStateOf(false) }
        val listState = rememberLazyListState()
        LaunchedEffect(group.key, showHistory) {
            if (!showHistory) return@LaunchedEffect
            snapshotFlow {
                val info = listState.layoutInfo
                (info.visibleItemsInfo.lastOrNull()?.index ?: 0) >= info.totalItemsCount - 4
            }.distinctUntilChanged().filter { it }.collect {
                while (!exhausted && !loading) {
                    loading = true
                    val before = history.lastOrNull()?.postedAt ?: Long.MAX_VALUE
                    val page = runCatching { controller.loadOlder(group, before, HISTORY_PAGE) }.getOrDefault(emptyList())
                    val shownIds = group.items.map { it.record.id }.toSet()
                    history.addAll(page.filter { it.id !in shownIds })
                    if (page.size < HISTORY_PAGE) exhausted = true
                    loading = false
                    // Keep going only while the list still doesn't fill the screen.
                    val info = listState.layoutInfo
                    if ((info.visibleItemsInfo.lastOrNull()?.index ?: 0) < info.totalItemsCount - 4) break
                }
            }
        }

        LazyColumn(
            Modifier.weight(1f, fill = false),
            state = listState,
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(group.items, key = { it.sbnKey + it.record.postedAt }) { item ->
                ItemCard(controller, group, item, autoplay)
            }
            if (showHistory && history.isNotEmpty()) {
                item(key = "history-header") {
                    Text(
                        "EARLIER", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold,
                        color = scheme.primary, modifier = Modifier.padding(start = 4.dp, top = 4.dp),
                    )
                }
                items(history, key = { "h" + it.id }) { r -> HistoryItem(controller, r) }
            }
            if (showHistory && loading) {
                item(key = "history-loading") {
                    Box(Modifier.fillMaxWidth().padding(8.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                    }
                }
            }
        }

        // Sticky reply box for the newest notification that supports quick reply.
        HorizontalDivider(color = scheme.onSurface.copy(alpha = 0.08f))
        val replyTarget = group.items.firstOrNull { it.replyAction != null }
        if (replyTarget != null) {
            ReplyBar(controller, replyTarget, showTarget = group.items.count { it.replyAction != null } > 1)
        } else if (group.items.isNotEmpty()) {
            Text(
                "${group.appLabel} doesn't offer quick reply for this notification. Tap Open to answer in the app.",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurface.copy(alpha = 0.6f),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            )
        }
    }
}

@Composable
private fun ItemCard(controller: OverlayController, group: BubbleGroup, item: PopupItem, autoplay: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(scheme.onSurface.copy(alpha = 0.04f))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                relativeTime(item.record.postedAt), style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurface.copy(alpha = 0.55f), modifier = Modifier.weight(1f),
            )
            SpeakButton { controller.speak(item.record) }
        }
        RichNotificationContent(item.record, autoplay = autoplay, showTitle = item.record.messagesJson == null)

        item.sentReplies.forEach { reply ->
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                Text(
                    reply, color = scheme.onPrimary,
                    modifier = Modifier.clip(RoundedCornerShape(18.dp)).background(scheme.primary).padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }


        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (item.contentIntent != null) {
                FilledTonalButton(onClick = { controller.openItem(group, item) }) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Open")
                }
            }
            LazyRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                items(item.actions) { action ->
                    TextButton(onClick = { controller.runAction(item, action) }) {
                        Text(action.title?.toString() ?: "Action", maxLines = 1)
                    }
                }
            }
            TextButton(onClick = { controller.dismissItem(group, item) }) { Text("Dismiss") }
        }
    }
}

private const val HISTORY_PAGE = 25

@Composable
private fun SpeakButton(onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(32.dp)) {
        Icon(
            Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Read aloud",
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f), modifier = Modifier.size(18.dp),
        )
    }
}

/** A past notification: compact until tapped, then shows everything. */
@Composable
private fun HistoryItem(controller: OverlayController, record: NotificationRecord) {
    val scheme = MaterialTheme.colorScheme
    var expanded by remember(record.id) { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(scheme.onSurface.copy(alpha = 0.03f))
            .clickable { expanded = !expanded }
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                relativeTime(record.postedAt), style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurface.copy(alpha = 0.55f), modifier = Modifier.weight(1f),
            )
            SpeakButton { controller.speak(record) }
        }
        RichNotificationContent(
            record, autoplay = false, compact = !expanded,
            showTitle = record.messagesJson == null,
        )
    }
}

@Composable
private fun ReplyBar(controller: OverlayController, item: PopupItem, showTarget: Boolean) {
    var text by remember(item.sbnKey) { mutableStateOf("") }
    var failed by remember(item.sbnKey) { mutableStateOf(false) }
    val inputs = item.replyAction?.remoteInputs.orEmpty()
    val label = inputs.firstOrNull()?.label?.toString()?.takeIf { it.isNotBlank() } ?: "Reply"
    val choices = inputs.flatMap { it.choices?.map { c -> c.toString() }.orEmpty() }
    val send: (String, Boolean) -> Unit = { msg, choice ->
        failed = !controller.sendReply(item, msg, choice)
        if (!failed) text = ""
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (showTarget) {
            Text(
                "Replying to ${item.record.headline()}", style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f), maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        if (choices.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(choices) { c ->
                    SuggestionChip(onClick = { send(c, true) }, label = { Text(c, maxLines = 1) })
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it; failed = false },
                placeholder = { Text(label) },
                shape = RoundedCornerShape(24.dp),
                maxLines = 4,
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.35f),
                    focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
                ),
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(6.dp))
            FilledIconButton(
                onClick = { if (text.isNotBlank()) send(text.trim(), false) },
                enabled = text.isNotBlank(),
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send")
            }
        }
        if (failed) {
            Text("Couldn't send. Try opening the app instead.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
    }
}
