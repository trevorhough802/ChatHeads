package app.chatheads.service

import android.app.Notification
import android.content.ComponentName
import android.content.res.Configuration
import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import android.util.LruCache
import app.chatheads.ChatHeadsApp
import app.chatheads.data.AppSettings
import app.chatheads.data.NotificationRecord
import app.chatheads.overlay.OverlayController
import app.chatheads.util.EventLog
import app.chatheads.util.Permissions
import app.chatheads.util.TestNotifier
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class NotificationCaptureService : NotificationListenerService() {
    private val errors = CoroutineExceptionHandler { _, e ->
        Log.e(TAG, "notification handling failed", e)
        runCatching { EventLog.add(this, "error", e.toString().take(200)) }
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate + errors)
    private val app get() = application as ChatHeadsApp
    private lateinit var parser: NotificationParser
    private var overlay: OverlayController? = null
    private val lastFingerprint = LruCache<String, Int>(500)
    private var screenSize = 0 to 0

    override fun onCreate() {
        super.onCreate()
        parser = NotificationParser(this, app.media)
        val controller = OverlayController(this)
        overlay = controller
        screenSize = controller.currentScreenSize()
        scope.launch { app.settingsRepo.settings.collect { controller.applySettings(it) } }
    }

    override fun onDestroy() {
        connected = false
        overlay?.destroy()
        overlay = null
        scope.cancel()
        super.onDestroy()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val controller = overlay ?: return
        val (oldW, oldH) = screenSize
        screenSize = controller.currentScreenSize()
        controller.onScreenChanged(oldW, oldH)
    }

    override fun onListenerConnected() {
        connected = true
        EventLog.add(this, "system", "Listener connected")
    }

    override fun onListenerDisconnected() {
        connected = false
        EventLog.add(this, "system", "Listener disconnected, asking Android to reconnect")
        rebind(this)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        scope.launch { handlePosted(sbn) }
    }

    private fun skip(sbn: StatusBarNotification, reason: String) {
        EventLog.add(this, sbn.packageName, "Skipped: $reason")
    }

    private suspend fun handlePosted(sbn: StatusBarNotification) {
        val s: AppSettings = app.settingsRepo.settings.first()
        val n = sbn.notification
        val isOwn = sbn.packageName == packageName
        val isTest = isOwn && n.channelId == TestNotifier.CHANNEL
        if (isOwn && !isTest) return

        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) {
            // Skip a group summary only when its individual notifications are showing too;
            // some apps post nothing but the summary.
            val hasChildren = runCatching {
                activeNotifications.any { it.key != sbn.key && it.groupKey == sbn.groupKey }
            }.getOrDefault(true)
            if (hasChildren) return skip(sbn, "group summary (its messages are shown individually)")
        }
        val ongoing = sbn.isOngoing || n.flags and Notification.FLAG_FOREGROUND_SERVICE != 0
        if (ongoing && s.ignoreOngoing) return skip(sbn, "ongoing notification (setting: Ignore ongoing)")

        val fp = parser.fingerprint(sbn)
        if (lastFingerprint.get(sbn.key) == fp) return // unchanged re-post; not worth logging
        lastFingerprint.put(sbn.key, fp)

        val overlayOk = Permissions.hasOverlay(this)
        val appOn = isTest || s.isAppEnabled(sbn.packageName)
        val bubble = s.serviceEnabled && appOn && overlayOk
        val record = s.recordHistory && (s.historyForAllApps || bubble)
        if (!bubble && !record) {
            return skip(sbn, if (!appOn) "app is switched off" else if (!overlayOk) "no overlay permission" else "chat heads are off")
        }

        var parsed: NotificationRecord = withContext(Dispatchers.IO) { parser.parse(sbn) }
        if (parsed.isEmpty()) return skip(sbn, "no text or media")
        if (record) {
            val id = withContext(Dispatchers.IO) { app.db.dao().insert(parsed) }
            parsed = parsed.copy(id = id)
        }
        if (bubble) {
            overlay?.onPosted(sbn, parsed)
            if (app.speaker.shouldAutoSpeak(s)) app.speaker.speak(parsed, s)
        }
        EventLog.add(
            this, sbn.packageName,
            when {
                bubble -> "Chat head shown"
                !appOn -> "Saved to history (app switched off)"
                !overlayOk -> "Saved to history (no overlay permission)"
                else -> "Saved to history (chat heads off)"
            },
        )
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        lastFingerprint.remove(sbn.key)
        overlay?.onRemoved(sbn.key)
    }

    fun dismissNotification(key: String) {
        runCatching { cancelNotification(key) }
    }

    companion object {
        private const val TAG = "ChatHeads"

        @Volatile
        var connected = false
            private set

        /** Asks Android to (re)bind the listener, e.g. after the app was killed or updated. */
        fun rebind(context: Context) {
            runCatching { requestRebind(ComponentName(context, NotificationCaptureService::class.java)) }
        }
    }
}
