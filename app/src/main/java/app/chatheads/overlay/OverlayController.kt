package app.chatheads.overlay

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Notification
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.PixelFormat
import android.os.Build
import android.os.Bundle
import android.service.notification.StatusBarNotification
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import app.chatheads.data.AppSettings
import app.chatheads.data.NotificationRecord
import app.chatheads.data.PopupStyle
import app.chatheads.service.NotificationCaptureService
import app.chatheads.ui.theme.ChatHeadsTheme
import app.chatheads.util.dp
import app.chatheads.util.sendFromOverlay
import app.chatheads.util.toSoftBitmap
import kotlin.math.hypot

/** A live notification shown inside a chat head's popup. PendingIntents can't be stored, so they live here. */
class PopupItem(
    val record: NotificationRecord,
    val sbnKey: String,
    val contentIntent: PendingIntent?,
    val actions: List<Notification.Action>,
    val replyAction: Notification.Action?,
    val autoCancel: Boolean,
) {
    val sentReplies = mutableStateListOf<String>()
}

class BubbleGroup(val key: String, val packageName: String, val appLabel: String) {
    val items = mutableStateListOf<PopupItem>()
    var avatar by mutableStateOf<Bitmap?>(null)
    /** File the current [avatar] was decoded from; media is content-addressed, so same path = same picture. */
    var avatarPath: String? = null
    var appIcon: Bitmap? = null
    var title by mutableStateOf<String?>(null)
    lateinit var view: BubbleView
    lateinit var params: WindowManager.LayoutParams
}

class OverlayController(private val service: NotificationCaptureService) {
    private val ctx: Context = service
    private val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val touchSlop = ViewConfiguration.get(ctx).scaledTouchSlop

    val groups = mutableStateListOf<BubbleGroup>()
    var selectedKey by mutableStateOf<String?>(null)
    var settings by mutableStateOf(AppSettings())
        private set
    var blurActive by mutableStateOf(false)
        private set

    private val pinnedUntil = HashMap<String, Long>()
    private var popupRoot: View? = null
    private var popupOwner: OverlayLifecycleOwner? = null
    private var trash: TrashView? = null

    private val overlayType = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY

    fun applySettings(s: AppSettings) {
        settings = s
        val size = ctx.dp(s.bubbleSizeDp).toInt()
        groups.forEach { g ->
            g.view.sizePx = size
            g.view.showBadge = s.showBadge
            g.view.accent = s.accent
        }
        if (!s.serviceEnabled) clearAll()
    }

    // ---------------------------------------------------------------- notifications

    fun onPosted(sbn: StatusBarNotification, record: NotificationRecord) {
        val n = sbn.notification
        val groupKey = if (settings.groupByConversation) sbn.key else sbn.packageName
        val group = groups.firstOrNull { it.key == groupKey } ?: createGroup(groupKey, record) ?: return

        val actions = n.actions?.toList().orEmpty()
        val reply = findReplyAction(n, actions)
        val item = PopupItem(
            record = record,
            sbnKey = sbn.key,
            contentIntent = n.contentIntent,
            actions = actions.filter { it !== reply && it.actionIntent != null },
            replyAction = reply,
            autoCancel = n.flags and Notification.FLAG_AUTO_CANCEL != 0,
        )
        group.items.removeAll { it.sbnKey == sbn.key }
        group.items.add(0, item)
        // Messaging apps re-post the same avatar with every message; only decode it when it changes.
        record.iconPath?.takeIf { it != group.avatarPath }?.let { path ->
            BitmapFactory.decodeFile(path)?.let { group.avatar = it; group.avatarPath = path }
        }
        group.title = record.headline()
        group.view.count = group.items.size

        if (popupRoot == null) {
            // Little "pop" so a new message is noticeable.
            group.view.animate().cancel()
            group.view.scaleX = 0.6f; group.view.scaleY = 0.6f
            group.view.animate().scaleX(1f).scaleY(1f).setInterpolator(android.view.animation.OvershootInterpolator(2.5f)).setDuration(260).start()
        }
    }

    /** Finds the quick-reply action: phone actions first, then the Wear OS actions some messengers only put there. */
    private fun findReplyAction(n: Notification, actions: List<Notification.Action>): Notification.Action? {
        fun pick(list: List<Notification.Action>) =
            list.firstOrNull { a -> a.actionIntent != null && a.remoteInputs?.any { it.allowFreeFormInput } == true }
                ?: list.firstOrNull { a -> a.actionIntent != null && !a.remoteInputs.isNullOrEmpty() }
        @Suppress("DEPRECATION")
        val wear = runCatching { Notification.WearableExtender(n).actions.toList() }.getOrDefault(emptyList())
        return pick(actions) ?: pick(wear)
    }

    fun onRemoved(sbnKey: String) {
        if (!settings.removeBubbleWhenCleared) return
        if ((pinnedUntil[sbnKey] ?: 0L) > System.currentTimeMillis()) return
        groups.toList().forEach { g ->
            if (g.items.removeAll { it.sbnKey == sbnKey }) {
                g.view.count = g.items.size
                if (g.items.isEmpty()) removeGroup(g)
            }
        }
    }

    // ---------------------------------------------------------------- bubbles

    private fun createGroup(key: String, record: NotificationRecord): BubbleGroup? {
        val group = BubbleGroup(key, record.packageName, record.appLabel)
        group.appIcon = runCatching { ctx.packageManager.getApplicationIcon(record.packageName).toSoftBitmap(192) }.getOrNull()
        val view = BubbleView(ctx).apply {
            sizePx = ctx.dp(settings.bubbleSizeDp).toInt()
            showBadge = settings.showBadge
            accent = settings.accent
            appIcon = group.appIcon
            contentDescription = record.appLabel
        }
        val (sw, sh) = screenSize()
        val viewSize = (ctx.dp(settings.bubbleSizeDp) + ctx.dp(20)).toInt()
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = sw - viewSize
            y = ((sh * 0.22f) + groups.size * viewSize * 0.95f).toInt().coerceAtMost(sh - viewSize * 2)
        }
        group.view = view
        group.params = params
        attachDrag(group)
        val added = runCatching { wm.addView(view, params) }.isSuccess
        if (!added) return null
        if (popupRoot != null) view.visibility = View.INVISIBLE
        groups.add(group)
        return group
    }

    fun removeGroup(group: BubbleGroup) {
        runCatching { wm.removeView(group.view) }
        groups.remove(group)
        if (selectedKey == group.key) selectedKey = groups.firstOrNull()?.key
        if (groups.isEmpty()) closePopup()
    }

    fun clearAll() {
        closePopup()
        groups.toList().forEach { removeGroup(it) }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachDrag(group: BubbleGroup) {
        group.view.setOnTouchListener(object : View.OnTouchListener {
            var downX = 0f; var downY = 0f; var startX = 0; var startY = 0
            var dragging = false
            var animator: ValueAnimator? = null

            override fun onTouch(v: View, e: MotionEvent): Boolean {
                val p = group.params
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        animator?.cancel()
                        downX = e.rawX; downY = e.rawY; startX = p.x; startY = p.y
                        dragging = false
                        v.animate().scaleX(0.92f).scaleY(0.92f).setDuration(80).start()
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = e.rawX - downX; val dy = e.rawY - downY
                        if (!dragging && hypot(dx, dy) > touchSlop) { dragging = true; showTrash() }
                        if (dragging) {
                            p.x = (startX + dx).toInt(); p.y = (startY + dy).toInt()
                            runCatching { wm.updateViewLayout(v, p) }
                            trash?.overTarget = isOverTrash(e.rawX, e.rawY)
                        }
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        v.animate().scaleX(1f).scaleY(1f).setDuration(120).start()
                        if (!dragging) {
                            if (e.actionMasked == MotionEvent.ACTION_UP) openPopup(group.key)
                        } else {
                            val drop = isOverTrash(e.rawX, e.rawY)
                            hideTrash()
                            if (drop) removeGroup(group) else animator = snapToEdge(group)
                        }
                    }
                }
                return true
            }
        })
    }

    private fun snapToEdge(group: BubbleGroup): ValueAnimator {
        val (sw, sh) = screenSize()
        val w = group.view.width
        val h = group.view.height
        val p = group.params
        val targetX = if (p.x + w / 2 < sw / 2) 0 else sw - w
        p.y = p.y.coerceIn(0, (sh - h).coerceAtLeast(0))
        return ValueAnimator.ofInt(p.x, targetX).apply {
            duration = 260
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                p.x = it.animatedValue as Int
                if (group.view.isAttachedToWindow) runCatching { wm.updateViewLayout(group.view, p) }
            }
            start()
        }
    }

    /**
     * Keeps chat heads on screen after a rotation, fold/unfold or resolution change: each one stays
     * on the edge it was docked to and keeps its relative height.
     */
    fun onScreenChanged(oldW: Int, oldH: Int) {
        val (sw, sh) = screenSize()
        if (oldW <= 0 || oldH <= 0 || (sw == oldW && sh == oldH)) return
        groups.forEach { g ->
            val p = g.params
            val w = g.view.width.takeIf { it > 0 } ?: (ctx.dp(settings.bubbleSizeDp) + ctx.dp(20)).toInt()
            val h = g.view.height.takeIf { it > 0 } ?: w
            val onLeft = p.x + w / 2 < oldW / 2
            p.x = if (onLeft) 0 else sw - w
            p.y = (p.y.toFloat() / oldH * sh).toInt().coerceIn(0, (sh - h).coerceAtLeast(0))
            if (g.view.isAttachedToWindow) runCatching { wm.updateViewLayout(g.view, p) }
        }
    }

    /** Current screen width and height in pixels. */
    fun currentScreenSize(): Pair<Int, Int> = screenSize()

    private fun showTrash() {
        if (trash != null) return
        val t = TrashView(ctx)
        val p = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = ctx.dp(48).toInt()
        }
        if (runCatching { wm.addView(t, p) }.isSuccess) {
            trash = t
            t.alpha = 0f; t.translationY = ctx.dp(40)
            t.animate().alpha(1f).translationY(0f).setDuration(160).start()
        }
    }

    private fun hideTrash() {
        val t = trash ?: return
        trash = null
        runCatching { wm.removeView(t) }
    }

    private fun isOverTrash(rawX: Float, rawY: Float): Boolean {
        val (sw, sh) = screenSize()
        val cx = sw / 2f
        val cy = sh - ctx.dp(48) - ctx.dp(48)
        return hypot(rawX - cx, rawY - cy) < ctx.dp(90)
    }

    private fun screenSize(): Pair<Int, Int> =
        if (Build.VERSION.SDK_INT >= 30) {
            wm.currentWindowMetrics.bounds.let { it.width() to it.height() }
        } else {
            val dm = DisplayMetrics()
            @Suppress("DEPRECATION") wm.defaultDisplay.getRealMetrics(dm)
            dm.widthPixels to dm.heightPixels
        }

    // ---------------------------------------------------------------- popup

    fun openPopup(key: String) {
        selectedKey = key
        groups.forEach { it.view.visibility = View.INVISIBLE }
        if (popupRoot != null) return

        val owner = OverlayLifecycleOwner()
        val compose = ComposeView(ctx).apply {
            setContent { ChatHeadsTheme(settings, forNotification = true, blurBehind = blurActive) { PopupScreen(this@OverlayController) } }
        }
        val root = object : FrameLayout(ctx) {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                if (event.keyCode == KeyEvent.KEYCODE_BACK) {
                    if (event.action == KeyEvent.ACTION_UP) closePopup()
                    return true
                }
                return super.dispatchKeyEvent(event)
            }
        }
        root.addView(compose, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        owner.attach(root)

        val p = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_DIM_BEHIND or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT,
        ).apply {
            dimAmount = 0.15f
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or
                WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN
        }
        val wantsBlur = settings.popupStyle == PopupStyle.LIQUID_GLASS || settings.popupStyle == PopupStyle.FROSTED
        blurActive = false
        if (Build.VERSION.SDK_INT >= 31 && wantsBlur && settings.blurRadius > 0 && wm.isCrossWindowBlurEnabled) {
            p.flags = p.flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
            p.blurBehindRadius = ctx.dp(settings.blurRadius).toInt()
            blurActive = true
        }
        if (runCatching { wm.addView(root, p) }.isFailure) {
            groups.forEach { it.view.visibility = View.VISIBLE }
            return
        }
        owner.start()
        popupRoot = root
        popupOwner = owner
    }

    fun closePopup() {
        val root = popupRoot ?: return
        app.speaker.stop()
        popupRoot = null
        popupOwner?.stop()
        popupOwner = null
        runCatching { wm.removeView(root) }
        selectedKey = null
        groups.toList().forEach { g ->
            g.view.count = g.items.size
            if (g.items.isEmpty()) removeGroup(g) else g.view.visibility = View.VISIBLE
        }
    }

    fun openItem(group: BubbleGroup, item: PopupItem) {
        closePopup()
        item.contentIntent?.sendFromOverlay(ctx)
        if (item.autoCancel) service.dismissNotification(item.sbnKey)
        group.items.remove(item)
        if (group.items.isEmpty()) removeGroup(group) else group.view.count = group.items.size
    }

    fun runAction(item: PopupItem, action: Notification.Action) {
        action.actionIntent?.sendFromOverlay(ctx)
    }

    fun sendReply(item: PopupItem, text: String, fromChoice: Boolean = false): Boolean {
        val action = item.replyAction ?: return false
        val inputs = action.remoteInputs ?: return false
        val intent = Intent()
        val results = Bundle()
        inputs.forEach { results.putCharSequence(it.resultKey, text) }
        RemoteInput.addResultsToIntent(inputs, intent, results)
        if (Build.VERSION.SDK_INT >= 28) {
            RemoteInput.setResultsSource(intent, if (fromChoice) RemoteInput.SOURCE_CHOICE else RemoteInput.SOURCE_FREE_FORM_INPUT)
        }
        // Keep the conversation on screen even if the app clears its notification after the reply.
        pinnedUntil[item.sbnKey] = System.currentTimeMillis() + 4000
        val ok = action.actionIntent?.sendFromOverlay(ctx, intent) ?: false
        if (ok) item.sentReplies.add(text)
        return ok
    }

    fun dismissItem(group: BubbleGroup, item: PopupItem) {
        service.dismissNotification(item.sbnKey)
        group.items.remove(item)
        group.view.count = group.items.size
        if (group.items.isEmpty()) removeGroup(group)
    }

    private val app get() = service.application as app.chatheads.ChatHeadsApp

    fun speak(record: NotificationRecord) = app.speaker.speak(record, settings)

    fun stopSpeaking() = app.speaker.stop()

    /** Loads one page of this chat head's saved history, older than [before]. */
    suspend fun loadOlder(group: BubbleGroup, before: Long, limit: Int): List<NotificationRecord> =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            app.db.dao().olderForApp(
                pkg = group.packageName,
                sbnKey = if (settings.groupByConversation) group.key else null,
                before = before,
                limit = limit,
            )
        }

    fun destroy() {
        clearAll()
        hideTrash()
    }
}
