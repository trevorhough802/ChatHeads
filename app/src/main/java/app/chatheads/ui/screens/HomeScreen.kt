package app.chatheads.ui.screens

import android.Manifest
import android.os.Build
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PriorityHigh
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.chatheads.ChatHeadsApp
import app.chatheads.data.AppSettings
import app.chatheads.data.InstalledApps
import app.chatheads.service.NotificationCaptureService
import app.chatheads.ui.TabBarClearance
import app.chatheads.ui.UpdateSettings
import app.chatheads.ui.components.GroupRow
import app.chatheads.ui.components.GroupedSection
import app.chatheads.ui.components.LargeTitle
import app.chatheads.ui.components.RowDivider
import app.chatheads.ui.components.Tint
import app.chatheads.ui.components.ToggleRow
import app.chatheads.ui.theme.GlassSurface
import app.chatheads.util.EventLog
import app.chatheads.util.Permissions
import app.chatheads.util.TestNotifier
import java.util.Date

@Composable
fun HomeScreen(app: ChatHeadsApp, settings: AppSettings, update: UpdateSettings) {
    val context = LocalContext.current
    var access by remember { mutableStateOf(Permissions.hasNotificationAccess(context)) }
    var overlay by remember { mutableStateOf(Permissions.hasOverlay(context)) }
    var canPost by remember { mutableStateOf(Permissions.canPostNotifications(context)) }
    var battery by remember { mutableStateOf(Permissions.ignoresBatteryOptimizations(context)) }
    var connected by remember { mutableStateOf(NotificationCaptureService.connected) }
    var showLog by remember { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        access = Permissions.hasNotificationAccess(context)
        overlay = Permissions.hasOverlay(context)
        canPost = Permissions.canPostNotifications(context)
        battery = Permissions.ignoresBatteryOptimizations(context)
        // If Android dropped the listener (app update, memory pressure), ask it to reconnect.
        if (access && !NotificationCaptureService.connected) NotificationCaptureService.rebind(context)
        connected = NotificationCaptureService.connected
    }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { canPost = it }
    val ready = access && overlay
    val remaining = listOf(access, overlay).count { !it }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        LargeTitle("ChatHeads")

        // Hero status card
        GlassSurface(Modifier.fillMaxWidth().padding(horizontal = 16.dp), shape = RoundedCornerShape(28.dp)) {
            Column(Modifier.padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val heroColor = if (ready && settings.serviceEnabled) Good else if (ready) Tint.Gray else Tint.Orange
                    Box(
                        Modifier.size(52.dp).clip(CircleShape)
                            .background(Brush.linearGradient(listOf(heroColor.copy(alpha = 0.85f), heroColor))),
                        contentAlignment = Alignment.Center,
                    ) {
                        AnimatedContent(ready, label = "hero") { ok ->
                            Icon(if (ok) Icons.Filled.Check else Icons.Filled.PriorityHigh, null, tint = Color.White, modifier = Modifier.size(28.dp))
                        }
                    }
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            when {
                                !ready -> "Finish setup"
                                settings.serviceEnabled -> "Chat heads are on"
                                else -> "Chat heads are paused"
                            },
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            when {
                                !ready -> "$remaining permission${if (remaining == 1) "" else "s"} left. It takes a few seconds."
                                settings.serviceEnabled -> "New notifications will float in as bubbles."
                                else -> "Notifications are still saved to History."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                        )
                    }
                }
            }
            }
        GroupedSection {
            ToggleRow("Chat heads", checked = settings.serviceEnabled, icon = Icons.Filled.ChatBubble, iconColor = Tint.Blue) { on ->
                update { it.copy(serviceEnabled = on) }
            }
        }

        GroupedSection(
            "Permissions",
            footer = if (!access && Build.VERSION.SDK_INT >= 33)
                "Notification access greyed out or \"Restricted\"? Open Settings → Apps → ChatHeads → ⋮ → Allow restricted settings, then try again."
            else null,
        ) {
            PermissionRow("Notification access", "Read incoming notifications", Icons.Filled.Notifications, Tint.Red, access) {
                context.startActivity(Permissions.notificationAccessIntent(context))
            }
            RowDivider()
            PermissionRow("Display over other apps", "Draw bubbles and the pop-up", Icons.Filled.Layers, Tint.Blue, overlay) {
                context.startActivity(Permissions.overlayIntent(context))
            }
            RowDivider()
            PermissionRow("No battery limits", "Keeps notifications from being missed", Icons.Filled.BatteryChargingFull, Tint.Green, battery) {
                runCatching { context.startActivity(Permissions.batteryIntent()) }
            }
            if (Build.VERSION.SDK_INT >= 33) {
                RowDivider()
                PermissionRow("Notifications", "Only for the test buttons", Icons.Filled.NotificationsActive, Tint.Orange, canPost) {
                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
            if (!access && Build.VERSION.SDK_INT >= 33) {
                RowDivider()
                GroupRow("Open App info", icon = Icons.Filled.Bolt, iconColor = Tint.Gray, onClick = {
                    context.startActivity(Permissions.appDetailsIntent(context))
                })
            }
        }

        GroupedSection("Try it", footer = if (!canPost) "Allow notifications above to use the test buttons." else "Sends a sample notification. Tap the bubble that appears.") {
            GroupRow("Chat with a photo", icon = Icons.Filled.ChatBubble, iconColor = Tint.Indigo, onClick = if (canPost) ({ TestNotifier.sendChat(context) }) else null)
            RowDivider()
            GroupRow("Big picture", icon = Icons.Filled.Image, iconColor = Tint.Pink, onClick = if (canPost) ({ TestNotifier.sendPicture(context) }) else null)
            RowDivider()
            GroupRow("Text with emoji", icon = Icons.Filled.EmojiEmotions, iconColor = Tint.Yellow, onClick = if (canPost) ({ TestNotifier.sendText(context) }) else null)
        }

        GroupedSection("Diagnostics", footer = "Missing a notification? The activity log shows whether it arrived and why it was skipped.") {
            GroupRow(
                "Listener", icon = Icons.Filled.Sensors, iconColor = Tint.Teal, showChevron = false,
                trailing = {
                    StatusLabel(
                        if (!access) "No access" else if (connected) "Connected" else "Disconnected",
                        if (access && connected) Good else Tint.Red,
                    )
                },
            )
            RowDivider()
            GroupRow("Activity log", icon = Icons.AutoMirrored.Filled.ListAlt, iconColor = Tint.Purple, onClick = { showLog = true })
            RowDivider()
            GroupRow("Reconnect listener", icon = Icons.Filled.Refresh, iconColor = Tint.Gray, onClick = {
                NotificationCaptureService.rebind(context)
                connected = NotificationCaptureService.connected
            })
        }
        Spacer(Modifier.height(TabBarClearance))
    }
    if (showLog) ActivityLogDialog { showLog = false }
}

@Composable
private fun PermissionRow(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
    granted: Boolean,
    onGrant: () -> Unit,
) {
    GroupRow(
        title, subtitle, icon, color, onClick = if (granted) null else onGrant, showChevron = false,
        trailing = { if (granted) StatusLabel("On", Good) else PillButton("Allow", onClick = onGrant) },
    )
}

@Composable
private fun ActivityLogDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var events by remember { mutableStateOf(EventLog.read(context)) }
    val timeFormat = remember { DateFormat.getTimeFormat(context) }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = { Text("Recent activity") },
        text = {
            if (events.isEmpty()) {
                Text("Nothing logged yet. New notifications will appear here.")
            } else {
                LazyColumn(Modifier.heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(events) { e ->
                        Column {
                            Text(
                                "${timeFormat.format(Date(e.time))} · ${InstalledApps.label(context, e.pkg)}",
                                style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold,
                            )
                            Text(e.message, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
        dismissButton = { TextButton(onClick = { EventLog.clear(context); events = emptyList() }) { Text("Clear") } },
    )
}
