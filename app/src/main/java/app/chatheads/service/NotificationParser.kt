package app.chatheads.service

import android.app.Notification
import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import android.os.Bundle
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import app.chatheads.data.InstalledApps
import app.chatheads.data.MediaFiles
import app.chatheads.data.MediaItem
import app.chatheads.data.MessageItem
import app.chatheads.data.NotificationRecord
import app.chatheads.data.encodeMedia
import app.chatheads.data.encodeMessages
import app.chatheads.util.toSoftBitmap

class NotificationParser(private val context: Context, private val media: MediaFiles) {

    /** Cheap fingerprint used to ignore re-posts that didn't change anything (progress bars, silent updates). */
    fun fingerprint(sbn: StatusBarNotification): Int {
        val e = sbn.notification.extras
        val parts = listOf(
            Notification.EXTRA_TITLE, Notification.EXTRA_TEXT, Notification.EXTRA_BIG_TEXT,
            Notification.EXTRA_SUB_TEXT, Notification.EXTRA_CONVERSATION_TITLE,
        ).joinToString("|") { e.getCharSequence(it)?.toString().orEmpty() }
        @Suppress("DEPRECATION")
        val msgs = runCatching { e.getParcelableArray(Notification.EXTRA_MESSAGES) }.getOrNull()
        // Last message's text + time, so apps that cap the message list still count as changed.
        val last = (msgs?.lastOrNull() as? Bundle)?.let { "${it.getCharSequence("text")}@${it.getLong("time")}" }.orEmpty()
        val lines = runCatching { e.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.joinToString("\n") }.getOrNull().orEmpty()
        return (parts + lines + last).hashCode() * 31 + (msgs?.size ?: 0)
    }

    fun parse(sbn: StatusBarNotification): NotificationRecord {
        val n = sbn.notification
        val e = n.extras
        fun cs(key: String) = runCatching { e.getCharSequence(key)?.toString() }.getOrNull()?.takeIf { it.isNotBlank() }

        val mediaItems = mutableListOf<MediaItem>()

        // Big picture (BigPictureStyle). Bitmap on older Android, Icon on 12+.
        runCatching { extractPicture(e) }.getOrNull()?.let { bmp -> media.saveBitmap(bmp, png = false)?.let { mediaItems += MediaItem(it, "image/jpeg") } }

        // Messaging style: per-message text and attached images / GIFs / videos.
        val style: NotificationCompat.MessagingStyle? = runCatching { NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(n) }.getOrNull()
        val userName = style?.user?.name?.toString()
        val messages = runCatching { style?.messages?.takeLast(30)?.map { m ->
            val path = m.dataUri?.let { media.copyUri(it, m.dataMimeType) }
            val sender = m.person?.name?.toString()
            MessageItem(
                sender = sender,
                text = m.text?.toString(),
                time = m.timestamp,
                mediaPath = path,
                mime = if (path != null) m.dataMimeType else null,
                isSelf = m.person == null || (sender != null && sender == userName),
            )
        } }.getOrNull().orEmpty()

        val iconPath = runCatching {
            val icon: Icon? = n.getLargeIcon()
            val bmp = icon?.loadDrawable(context)?.toSoftBitmap(192)
                ?: (bundleGet(e, Notification.EXTRA_LARGE_ICON) as? Bitmap)
            bmp?.let { media.saveBitmap(it, png = true) }
        }.getOrNull()

        val lines = runCatching {
            e.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.joinToString("\n") { it.toString() }
        }.getOrNull()?.takeIf { it.isNotBlank() }

        return NotificationRecord(
            sbnKey = sbn.key,
            packageName = sbn.packageName,
            appLabel = InstalledApps.label(context, sbn.packageName),
            title = cs(Notification.EXTRA_TITLE),
            text = cs(Notification.EXTRA_TEXT) ?: n.tickerText?.toString()?.takeIf { it.isNotBlank() },
            bigText = cs(Notification.EXTRA_BIG_TEXT),
            subText = cs(Notification.EXTRA_SUB_TEXT),
            conversationTitle = cs(Notification.EXTRA_CONVERSATION_TITLE) ?: style?.conversationTitle?.toString(),
            lines = lines,
            postedAt = sbn.postTime,
            iconPath = iconPath,
            mediaJson = encodeMedia(mediaItems),
            messagesJson = encodeMessages(messages),
            category = n.category,
        )
    }

    private fun extractPicture(e: Bundle): Bitmap? {
        for (key in listOf("android.pictureIcon", Notification.EXTRA_PICTURE)) {
            when (val v = bundleGet(e, key)) {
                is Bitmap -> return v
                is Icon -> v.loadDrawable(context)?.toSoftBitmap(1600)?.let { return it }
            }
        }
        return null
    }

    @Suppress("DEPRECATION")
    private fun bundleGet(b: Bundle, key: String): Any? = runCatching { b.get(key) }.getOrNull()
}

fun NotificationRecord.isEmpty(): Boolean =
    title == null && text == null && bigText == null && lines == null && mediaJson == null && messagesJson == null
