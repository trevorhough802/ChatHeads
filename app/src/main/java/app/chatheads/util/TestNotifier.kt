package app.chatheads.util

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.content.FileProvider
import app.chatheads.R
import java.io.File
import kotlin.random.Random

/** Posts sample notifications so the chat heads can be tried without waiting for a real message. */
object TestNotifier {
    const val CHANNEL = "chatheads_test"

    private fun ensureChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "Test notifications", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
    }

    private fun sampleBitmap(seed: Int): Bitmap {
        val w = 960; val h = 600
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val r = Random(seed)
        val colors = intArrayOf(
            Color.rgb(r.nextInt(80, 255), r.nextInt(60, 200), 255),
            Color.rgb(255, r.nextInt(80, 200), r.nextInt(100, 255)),
        )
        c.drawPaint(Paint().apply { shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), colors[0], colors[1], Shader.TileMode.CLAMP) })
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        repeat(7) {
            p.color = Color.argb(70, 255, 255, 255)
            c.drawCircle(r.nextInt(w).toFloat(), r.nextInt(h).toFloat(), r.nextInt(40, 180).toFloat(), p)
        }
        p.textSize = 160f
        p.textAlign = Paint.Align.CENTER
        c.drawText("🌄", w / 2f, h / 2f + 55f, p)
        return bmp
    }

    private fun notify(context: Context, builder: NotificationCompat.Builder) {
        ensureChannel(context)
        runCatching { NotificationManagerCompat.from(context).notify(Random.nextInt(1, 1_000_000), builder.build()) }
    }

    private fun base(context: Context) = NotificationCompat.Builder(context, CHANNEL)
        .setSmallIcon(R.drawable.ic_stat_bubble)
        .setAutoCancel(true)

    fun sendText(context: Context) = notify(
        context,
        base(context)
            .setContentTitle("Hey there 👋")
            .setContentText("This is a plain text notification with emoji 🎉✨🔥")
            .setStyle(NotificationCompat.BigTextStyle().bigText("This is a plain text notification with emoji 🎉✨🔥\n\nLonger text is shown in full inside the chat head popup, not just a single line."))
    )

    fun sendPicture(context: Context) {
        val bmp = sampleBitmap(Random.nextInt())
        notify(
            context,
            base(context)
                .setContentTitle("Photo shared 📸")
                .setContentText("Tap the chat head to see the full picture")
                .setLargeIcon(bmp)
                .setStyle(NotificationCompat.BigPictureStyle().bigPicture(bmp))
        )
    }

    fun sendChat(context: Context) {
        val file = File(context.cacheDir, "sample_${System.currentTimeMillis()}.jpg")
        file.outputStream().use { sampleBitmap(Random.nextInt()).compress(Bitmap.CompressFormat.JPEG, 90, it) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val me = Person.Builder().setName("You").build()
        val alex = Person.Builder().setName("Alex 🦊").build()
        val sam = Person.Builder().setName("Sam").build()
        val now = System.currentTimeMillis()
        val style = NotificationCompat.MessagingStyle(me)
            .setConversationTitle("Weekend plans 🏕️")
            .setGroupConversation(true)
            .addMessage("Are we still on for Saturday? 😄", now - 120_000, alex)
            .addMessage("Yes!! I'll bring snacks 🍿", now - 60_000, sam)
            .addMessage(
                NotificationCompat.MessagingStyle.Message("Check out this view 😍", now, alex).setData("image/jpeg", uri)
            )
        notify(
            context,
            base(context)
                .setContentTitle("Weekend plans 🏕️")
                .setContentText("Alex 🦊: Check out this view 😍")
                .setStyle(style)
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
        )
    }
}
