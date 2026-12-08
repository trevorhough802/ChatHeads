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
import androidx.compose.material3.FilledTonalButton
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

        LazyColumn(
            Modifier.weight(1f, fill = false),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(group.items, key = { it.sbnKey + it.record.postedAt }) { item ->
                ItemCard(controller, group, item, autoplay)
            }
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

        if (item.replyAction != null) ReplyBar(controller, item)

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

@Composable
private fun ReplyBar(controller: OverlayController, item: PopupItem) {
    var text by remember(item.sbnKey) { mutableStateOf("") }
    val label = item.replyAction?.remoteInputs?.firstOrNull()?.label?.toString() ?: "Reply"
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            placeholder = { Text(label) },
            shape = RoundedCornerShape(24.dp),
            maxLines = 4,
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.35f),
                focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
            ),
            modifier = Modifier.weight(1f),
        )
        IconButton(
            onClick = { if (text.isNotBlank() && controller.sendReply(item, text.trim())) text = "" },
            enabled = text.isNotBlank(),
        ) {
            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = MaterialTheme.colorScheme.primary)
        }
    }
}
