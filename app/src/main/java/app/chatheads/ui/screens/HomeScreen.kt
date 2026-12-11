package app.chatheads.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.chatheads.data.AppSettings
import app.chatheads.ui.UpdateSettings
import app.chatheads.ui.theme.GlassSurface
import app.chatheads.util.Permissions
import app.chatheads.util.TestNotifier
import app.chatheads.util.EventLog
import app.chatheads.service.NotificationCaptureService
import androidx.compose.material3.AlertDialog
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.heightIn
import android.text.format.DateFormat
import java.util.Date

@Composable
fun HomeScreen(settings: AppSettings, update: UpdateSettings) {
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
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        canPost = granted
    }
    val ready = access && overlay

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
    ) {
        ScreenTitle("ChatHeads", if (ready) "You're all set. Notifications will pop up as chat heads." else "Two permissions and you're ready.")
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            GlassSurface(Modifier.fillMaxWidth()) {
                SwitchRow(
                    title = "Chat heads",
                    subtitle = if (settings.serviceEnabled) "On — bubbles appear for the apps you picked" else "Off — notifications are only saved to history",
                    checked = settings.serviceEnabled,
                    onChange = { on -> update { it.copy(serviceEnabled = on) } },
                )
            }

            SectionLabel("Setup")
            PermissionCard(
                title = "Notification access",
                body = "Lets ChatHeads read incoming notifications so it can show them as bubbles and keep your history.",
                granted = access,
                onGrant = { context.startActivity(Permissions.notificationAccessIntent(context)) },
                restrictedHint = !access && Build.VERSION.SDK_INT >= 33,
            )
            PermissionCard(
                title = "Display over other apps",
                body = "Needed to draw the floating chat heads and the pop-up on top of whatever you're doing.",
                granted = overlay,
                onGrant = { context.startActivity(Permissions.overlayIntent(context)) },
            )
            if (Build.VERSION.SDK_INT >= 33) {
                PermissionCard(
                    title = "Notifications (optional)",
                    body = "Only used for the test buttons below.",
                    granted = canPost,
                    onGrant = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                )
            }

            SectionLabel("Reliability")
            PermissionCard(
                title = "Run without battery limits",
                body = "Stops Android from putting ChatHeads to sleep, which is the most common reason notifications get missed. " +
                    "In the list, pick \"All apps\", find ChatHeads and choose \"Don't optimise\" / \"Unrestricted\".",
                granted = battery,
                onGrant = { runCatching { context.startActivity(Permissions.batteryIntent()) } },
            )
            GlassSurface(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Diagnostics", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (!access) "Notification access is off." else if (connected) "Listener is connected and receiving notifications."
                        else "Listener isn't connected right now. Tap Reconnect, or turn notification access off and on again.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (access && connected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error,
                    )
                    Text(
                        "Missing a notification? Open the activity log to see whether it arrived and why it was skipped.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = { showLog = true }) { Text("Activity log") }
                        OutlinedButton(onClick = {
                            NotificationCaptureService.rebind(context)
                            connected = NotificationCaptureService.connected
                        }) { Text("Reconnect") }
                    }
                }
            }

            SectionLabel("Try it")
            GlassSurface(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Send yourself a sample notification. A chat head will pop up; tap it to see the rich preview.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { TestNotifier.sendChat(context) }, enabled = canPost) { Text("Chat + photo") }
                        FilledTonalButton(onClick = { TestNotifier.sendPicture(context) }, enabled = canPost) { Text("Picture") }
                    }
                    OutlinedButton(onClick = { TestNotifier.sendText(context) }, enabled = canPost) { Text("Text with emoji") }
                    if (!ready) {
                        Text(
                            "Grant both permissions above first.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
    }
    if (showLog) ActivityLogDialog { showLog = false }
}

@Composable
private fun PermissionCard(
    title: String,
    body: String,
    granted: Boolean,
    onGrant: () -> Unit,
    restrictedHint: Boolean = false,
) {
    GlassSurface(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (granted) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline,
                    contentDescription = null,
                    tint = if (granted) Color(0xFF22C55E) else MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                if (!granted) Button(onClick = onGrant) { Text("Grant") } else Text("Granted", color = Color(0xFF22C55E))
            }
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f))
            if (restrictedHint) {
                val context = LocalContext.current
                Text(
                    "Greyed out or says \"Restricted setting\"? Android blocks this for apps installed from a file. " +
                        "Open App info, tap the ⋮ menu in the top corner, choose \"Allow restricted settings\", then come back and tap Grant again.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f),
                )
                TextButton(onClick = { context.startActivity(Permissions.appDetailsIntent(context)) }) { Text("Open App info") }
            }
        }
    }
}

@Composable
private fun ActivityLogDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var events by remember { mutableStateOf(EventLog.read(context)) }
    val timeFormat = remember { DateFormat.getTimeFormat(context) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Recent activity") },
        text = {
            if (events.isEmpty()) {
                Text("Nothing logged yet. New notifications will appear here.")
            } else {
                LazyColumn(Modifier.heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(events) { e ->
                        Column {
                            Text(
                                "${timeFormat.format(Date(e.time))} · ${app.chatheads.data.InstalledApps.label(context, e.pkg)}",
                                style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold,
                            )
                            Text(e.message, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
        dismissButton = { TextButton(onClick = { EventLog.clear(context); events = emptyList() }) { Text("Clear") } },
    )
}
