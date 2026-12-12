package app.chatheads.util

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.os.Bundle
import android.speech.tts.TextToSpeech
import app.chatheads.data.AppSettings
import app.chatheads.data.NotificationRecord
import java.util.UUID

/** Reads notifications aloud with the phone's text-to-speech voice. Created lazily, shared app-wide. */
class Speaker(private val context: Context) {
    private var ready = false
    private val pending = ArrayList<Pair<String, Float>>()
    private lateinit var tts: TextToSpeech

    init {
        tts = TextToSpeech(context.applicationContext) { status -> onInit(status) }
    }

    private fun onInit(status: Int) {
        ready = status == TextToSpeech.SUCCESS
        if (ready) {
            tts.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            pending.forEach { (text, rate) -> say(text, rate) }
        }
        pending.clear()
    }

    fun speak(text: String, rate: Float) {
        if (text.isBlank()) return
        if (ready) say(text, rate) else pending += text to rate
    }

    fun speak(record: NotificationRecord, settings: AppSettings) = speak(spokenText(record, settings.speakAppName), settings.speechRate)

    /** Auto-read only respects the "only when ringer is on" option; the speaker button always works. */
    fun shouldAutoSpeak(settings: AppSettings): Boolean {
        if (!settings.speakNotifications) return false
        if (!settings.speakOnlyWhenRinging) return true
        val am = context.getSystemService(AudioManager::class.java)
        return am.ringerMode == AudioManager.RINGER_MODE_NORMAL
    }

    fun stop() {
        if (ready) tts.stop()
        pending.clear()
    }

    private fun say(text: String, rate: Float) {
        tts.setSpeechRate(rate.coerceIn(0.5f, 2f))
        tts.speak(text, TextToSpeech.QUEUE_ADD, Bundle(), UUID.randomUUID().toString())
    }

    companion object {
        fun spokenText(r: NotificationRecord, includeApp: Boolean): String {
            val parts = mutableListOf<String>()
            if (includeApp) parts += r.appLabel
            val msgs = r.messages()
            if (msgs.isNotEmpty()) {
                r.conversationTitle?.let { parts += it }
                val last = msgs.last()
                val body = last.text ?: if (last.mediaPath != null) "sent a picture" else ""
                parts += listOfNotNull(last.sender?.takeIf { !last.isSelf }, body).joinToString(": ")
            } else {
                r.title?.let { parts += it }
                (r.bigText ?: r.text ?: r.lines)?.let { parts += it.take(600) }
                if (r.title == null && r.text == null && r.media().isNotEmpty()) parts += "picture"
            }
            return parts.filter { it.isNotBlank() }.joinToString(". ")
        }
    }
}
