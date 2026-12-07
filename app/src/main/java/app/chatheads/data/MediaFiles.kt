package app.chatheads.data

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.LruCache
import android.webkit.MimeTypeMap
import java.io.File
import java.util.UUID

/** Copies notification pictures/GIFs/videos into app storage so they outlive the notification. */
class MediaFiles(private val context: Context) {
    val dir: File = File(context.filesDir, "media").apply { mkdirs() }

    // Messaging apps re-post the whole conversation on every message; don't copy the same file twice.
    private val uriCache = LruCache<String, String>(256)

    fun saveBitmap(bitmap: Bitmap, png: Boolean): String? = runCatching {
        val file = File(dir, "${UUID.randomUUID()}.${if (png) "png" else "jpg"}")
        file.outputStream().use {
            bitmap.compress(if (png) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, 92, it)
        }
        file.absolutePath
    }.getOrNull()

    fun copyUri(uri: Uri, mime: String?): String? {
        val cacheKey = uri.toString()
        uriCache.get(cacheKey)?.let { if (File(it).exists()) return it }
        return runCatching {
            val ext = mime?.let { MimeTypeMap.getSingleton().getExtensionFromMimeType(it) } ?: "bin"
            val file = File(dir, "${UUID.randomUUID()}.$ext")
            val input = context.contentResolver.openInputStream(uri) ?: return null
            input.use { inp -> file.outputStream().use { inp.copyTo(it) } }
            file.absolutePath.also { uriCache.put(cacheKey, it) }
        }.getOrNull()
    }

    fun delete(paths: Collection<String>) {
        paths.forEach { p -> if (p.startsWith(dir.absolutePath)) File(p).delete() }
    }

    fun clearAll() {
        dir.listFiles()?.forEach { it.delete() }
        uriCache.evictAll()
    }

    fun sizeBytes(): Long = dir.listFiles()?.sumOf { it.length() } ?: 0L
}
