package app.chatheads.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.LruCache
import app.chatheads.ChatHeadsApp
import app.chatheads.data.AppSettings
import app.chatheads.overlay.OverlayController
import app.chatheads.util.Permissions
import app.chatheads.util.TestNotifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class NotificationCaptureService : NotificationListenerService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val app get() = application as ChatHeadsApp
    private lateinit var parser: NotificationParser
    private var overlay: OverlayController? = null
    private val lastFingerprint = LruCache<String, Int>(500)

    override fun onCreate() {
        super.onCreate()
        parser = NotificationParser(this, app.media)
        val controller = OverlayController(this)
        overlay = controller
        scope.launch { app.settingsRepo.settings.collect { controller.applySettings(it) } }
    }

    override fun onDestroy() {
        overlay?.destroy()
        overlay = null
        scope.cancel()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        scope.launch { handlePosted(sbn) }
    }

    private suspend fun handlePosted(sbn: StatusBarNotification) {
        val s: AppSettings = app.settingsRepo.settings.first()
        val n = sbn.notification
        val isOwn = sbn.packageName == packageName
        val isTest = isOwn && n.channelId == TestNotifier.CHANNEL
        if (isOwn && !isTest) return
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        val ongoing = sbn.isOngoing || n.flags and Notification.FLAG_FOREGROUND_SERVICE != 0
        if (ongoing && s.ignoreOngoing) return

        val fp = parser.fingerprint(sbn)
        if (lastFingerprint.get(sbn.key) == fp) return
        lastFingerprint.put(sbn.key, fp)

        val bubble = s.serviceEnabled && (isTest || s.isAppEnabled(sbn.packageName)) && Permissions.hasOverlay(this)
        val record = s.recordHistory && (s.historyForAllApps || bubble)
        if (!bubble && !record) return

        var parsed = withContext(Dispatchers.IO) { parser.parse(sbn) }
        if (parsed.isEmpty()) return
        if (record) {
            val id = withContext(Dispatchers.IO) { app.db.dao().insert(parsed) }
            parsed = parsed.copy(id = id)
        }
        if (bubble) overlay?.onPosted(sbn, parsed)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        lastFingerprint.remove(sbn.key)
        overlay?.onRemoved(sbn.key)
    }

    fun dismissNotification(key: String) {
        runCatching { cancelNotification(key) }
    }
}
