package app.chatheads.util

import android.app.ActivityOptions
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import app.chatheads.service.NotificationCaptureService

fun Context.dp(value: Number): Float = value.toFloat() * resources.displayMetrics.density

/** Converts any drawable to a software ARGB bitmap (safe to draw on any canvas), capped at [maxSize] px. */
fun Drawable.toSoftBitmap(maxSize: Int = 256): Bitmap? = runCatching { drawableToBitmap(this, maxSize) }.getOrNull()

private fun drawableToBitmap(d: Drawable, maxSize: Int): Bitmap {
    if (d is BitmapDrawable && d.bitmap != null) {
        var b: Bitmap = d.bitmap
        if (Build.VERSION.SDK_INT >= 26 && b.config == Bitmap.Config.HARDWARE) b = b.copy(Bitmap.Config.ARGB_8888, false)
        val scale = minOf(1f, maxSize.toFloat() / maxOf(b.width, b.height))
        return if (scale < 1f) Bitmap.createScaledBitmap(b, (b.width * scale).toInt().coerceAtLeast(1), (b.height * scale).toInt().coerceAtLeast(1), true) else b
    }
    val intrinsicWidth = d.intrinsicWidth
    val intrinsicHeight = d.intrinsicHeight
    val w = (if (intrinsicWidth > 0) intrinsicWidth else maxSize).coerceAtMost(maxSize)
    val h = (if (intrinsicHeight > 0) intrinsicHeight else maxSize).coerceAtMost(maxSize)
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val old = d.copyBounds()
    d.setBounds(0, 0, w, h)
    d.draw(canvas)
    d.bounds = old
    return bmp
}

/** Fires a PendingIntent from the overlay, opting in to background activity launches on Android 14+. */
fun PendingIntent.sendFromOverlay(context: Context, fillIn: Intent? = null): Boolean = runCatching {
    val options = if (Build.VERSION.SDK_INT >= 34) {
        @Suppress("DEPRECATION")
        ActivityOptions.makeBasic()
            .setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
            .toBundle()
    } else null
    send(context, 0, fillIn, null, null, null, options)
    true
}.getOrDefault(false)

object Permissions {
    fun hasNotificationAccess(context: Context): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

    fun hasOverlay(context: Context): Boolean = Settings.canDrawOverlays(context)

    fun canPostNotifications(context: Context): Boolean = NotificationManagerCompat.from(context).areNotificationsEnabled()

    fun notificationAccessIntent(context: Context): Intent =
        if (Build.VERSION.SDK_INT >= 30) {
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(
                Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                ComponentName(context, NotificationCaptureService::class.java).flattenToString(),
            )
        } else Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)

    fun overlayIntent(context: Context): Intent =
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))

    fun ignoresBatteryOptimizations(context: Context): Boolean =
        context.getSystemService(android.os.PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)

    fun batteryIntent(): Intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)

    fun appDetailsIntent(context: Context): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
}
