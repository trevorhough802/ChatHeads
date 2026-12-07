package app.chatheads.ui.components

import android.net.Uri
import android.text.format.DateUtils
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem as ExoMediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import android.util.LruCache
import app.chatheads.data.MessageItem
import app.chatheads.data.NotificationRecord
import app.chatheads.util.toSoftBitmap
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private object IconCache {
    val cache = LruCache<String, ImageBitmap>(400)
}

/** Loads (and caches) an installed app's launcher icon. */
@Composable
fun rememberAppIcon(pkg: String): ImageBitmap? {
    val context = LocalContext.current
    val icon by produceState<ImageBitmap?>(IconCache.cache.get(pkg), pkg) {
        if (value == null) {
            value = withContext(Dispatchers.IO) {
                runCatching {
                    context.packageManager.getApplicationIcon(pkg).toSoftBitmap(144)?.asImageBitmap()
                }.getOrNull()?.also { IconCache.cache.put(pkg, it) }
            }
        }
    }
    return icon
}

@Composable
fun AppIcon(pkg: String, modifier: Modifier = Modifier) {
    val icon = rememberAppIcon(pkg)
    if (icon != null) {
        Image(icon, contentDescription = null, modifier = modifier.clip(CircleShape))
    } else {
        Box(modifier.clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)))
    }
}

/** Avatar for a record: the sender's picture if the notification had one, otherwise the app icon. */
@Composable
fun RecordAvatar(record: NotificationRecord, modifier: Modifier = Modifier) {
    val path = record.iconPath
    if (path != null && File(path).exists()) {
        Box(modifier) {
            AsyncImage(
                model = File(path), contentDescription = null, contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize().clip(CircleShape),
            )
            AppIcon(
                record.packageName,
                Modifier.align(Alignment.BottomEnd).size(16.dp)
                    .background(MaterialTheme.colorScheme.surface, CircleShape).padding(1.dp),
            )
        }
    } else {
        AppIcon(record.packageName, modifier)
    }
}

fun relativeTime(time: Long): String =
    DateUtils.getRelativeTimeSpanString(time, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString()

/** Full rich body of a notification: chat messages, long text, inbox lines, pictures, GIFs and videos. */
@Composable
fun RichNotificationContent(
    record: NotificationRecord,
    autoplay: Boolean,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    showTitle: Boolean = true,
) {
    val messages = remember(record.id, record.messagesJson) { record.messages() }
    val media = remember(record.id, record.mediaJson) { record.media() }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (messages.isNotEmpty()) {
            val shown = if (compact) messages.takeLast(3) else messages
            shown.forEach { MessageBubble(it, autoplay, compact) }
        } else {
            if (showTitle) record.title?.let {
                Text(it, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            val body = record.bigText ?: record.lines ?: record.text
            body?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = if (compact) 4 else Int.MAX_VALUE,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            record.subText?.let {
                Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
            }
        }
        media.forEach { MediaView(it.path, it.mime, autoplay, compact) }
    }
}

@Composable
fun MessageBubble(m: MessageItem, autoplay: Boolean, compact: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = if (m.isSelf) Alignment.End else Alignment.Start,
    ) {
        if (!m.isSelf && m.sender != null) {
            Text(
                m.sender, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold,
                color = scheme.primary, modifier = Modifier.padding(start = 10.dp, bottom = 2.dp),
            )
        }
        Column(
            Modifier
                .widthIn(max = 320.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(if (m.isSelf) scheme.primary.copy(alpha = 0.85f) else scheme.onSurface.copy(alpha = 0.08f))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (m.mediaPath != null) MediaView(m.mediaPath, m.mime ?: "image/*", autoplay, compact)
            m.text?.let {
                Text(
                    it, style = MaterialTheme.typography.bodyLarge,
                    color = if (m.isSelf) scheme.onPrimary else scheme.onSurface,
                    maxLines = if (compact) 3 else Int.MAX_VALUE, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun MediaView(path: String, mime: String, autoplay: Boolean, compact: Boolean) {
    val file = File(path)
    if (!file.exists()) return
    val shape = RoundedCornerShape(16.dp)
    if (mime.startsWith("video")) {
        var playing by remember(path) { mutableStateOf(autoplay && !compact) }
        if (playing) {
            VideoPlayer(file, Modifier.fillMaxWidth().height(if (compact) 160.dp else 240.dp).clip(shape))
        } else {
            Box(Modifier.fillMaxWidth().clip(shape).clickable { playing = true }) {
                AsyncImage(
                    model = file, contentDescription = "Video", contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().height(if (compact) 140.dp else 220.dp),
                )
                Icon(
                    Icons.Filled.PlayArrow, contentDescription = "Play", tint = Color.White,
                    modifier = Modifier.align(Alignment.Center).size(52.dp)
                        .background(Color.Black.copy(alpha = 0.45f), CircleShape).padding(8.dp),
                )
            }
        }
    } else {
        // Coil decodes GIFs and animated WebP stickers and plays them automatically.
        AsyncImage(
            model = file,
            contentDescription = null,
            contentScale = if (compact) ContentScale.Crop else ContentScale.FillWidth,
            modifier = Modifier.fillMaxWidth()
                .then(if (compact) Modifier.height(140.dp) else Modifier.heightIn(max = 420.dp))
                .clip(shape),
        )
    }
}

@Composable
fun VideoPlayer(file: File, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val player = remember(file) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(ExoMediaItem.fromUri(Uri.fromFile(file)))
            repeatMode = Player.REPEAT_MODE_ONE
            volume = 0f
            playWhenReady = true
            prepare()
        }
    }
    DisposableEffect(player) { onDispose { player.release() } }
    LaunchedEffect(player) { player.play() }
    AndroidView(
        factory = { ctx -> PlayerView(ctx).apply { this.player = player; useController = true } },
        modifier = modifier,
    )
}
