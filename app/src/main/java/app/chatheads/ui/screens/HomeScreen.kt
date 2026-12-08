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

@Composable
fun HomeScreen(settings: AppSettings, update: UpdateSettings) {
    val context = LocalContext.current
    var access by remember { mutableStateOf(Permissions.hasNotificationAccess(context)) }
    var overlay by remember { mutableStateOf(Permissions.hasOverlay(context)) }
    var canPost by remember { mutableStateOf(Permissions.canPostNotifications(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        access = Permissions.hasNotificationAccess(context)
        overlay = Permissions.hasOverlay(context)
        canPost = Permissions.canPostNotifications(context)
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
