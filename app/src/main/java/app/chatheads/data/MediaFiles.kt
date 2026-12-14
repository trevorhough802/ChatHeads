package app.chatheads.data

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.LruCache
import android.webkit.MimeTypeMap
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.DigestInputStream
import java.security.MessageDigest
import java.util.UUID

/**
 * Copies notification pictures/GIFs/videos into app storage so they outlive the notification.
 *
 * Files are content-addressed (named after a hash of their bytes), so the same avatar, sticker or
 * photo re-posted with every message of a conversation is stored once instead of once per post.
 * Deleting history is still safe: callers only delete a path when no record references it any more.
 */
class MediaFiles(private val context: Context) {
    val dir: File = File(context.filesDir, "media").apply { mkdirs() }

    // Messaging apps re-post the whole conversation on every message; skip re-reading the same URI.
    private val uriCache = LruCache<String, String>(256)

    fun saveBitmap(bitmap: Bitmap, png: Boolean): String? = runCatching {
        val bytes = ByteArrayOutputStream().use {
            bitmap.compress(if (png) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, 92, it)
            it.toByteArray()
        }
        val file = File(dir, "${hex(MessageDigest.getInstance("SHA-256").digest(bytes))}.${if (png) "png" else "jpg"}")
        if (!file.exists() || file.length() != bytes.size.toLong()) {
            val tmp = File(dir, "${UUID.randomUUID()}.tmp")
            tmp.writeBytes(bytes)
            if (!tmp.renameTo(file)) tmp.delete()
        }
        file.absolutePath.takeIf { file.exists() }
    }.getOrNull()

    fun copyUri(uri: Uri, mime: String?): String? {
        val cacheKey = uri.toString()
        uriCache.get(cacheKey)?.let { if (File(it).exists()) return it }
        val tmp = File(dir, "${UUID.randomUUID()}.tmp")
        return runCatching {
            val ext = mime?.let { MimeTypeMap.getSingleton().getExtensionFromMimeType(it) } ?: "bin"
            val digest = MessageDigest.getInstance("SHA-256")
            val input = context.contentResolver.openInputStream(uri) ?: return null
            DigestInputStream(input, digest).use { inp -> tmp.outputStream().use { inp.copyTo(it) } }
            val file = File(dir, "${hex(digest.digest())}.$ext")
            if (file.exists() && file.length() == tmp.length()) tmp.delete()
            else if (!tmp.renameTo(file)) return null
            file.absolutePath.also { uriCache.put(cacheKey, it) }
        }.getOrNull().also { tmp.delete() }
    }

    fun delete(paths: Collection<String>) {
        paths.forEach { p -> if (p.startsWith(dir.absolutePath)) File(p).delete() }
    }

    fun clearAll() {
        dir.listFiles()?.forEach { it.delete() }
        uriCache.evictAll()
    }

    fun sizeBytes(): Long = dir.listFiles()?.sumOf { it.length() } ?: 0L

    private fun hex(b: ByteArray): String =
        b.joinToString("", limit = 20, truncated = "") { "%02x".format(it) } // 160 bits is plenty
}
