package app.chatheads.data

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class ThemeMode(val label: String) { SYSTEM("System"), LIGHT("Light"), DARK("Dark") }

enum class PopupStyle(val label: String, val description: String) {
    LIQUID_GLASS("Liquid glass", "See-through with a blurred backdrop and glossy edges"),
    FROSTED("Frosted", "Softer, more opaque frosted panel"),
    SOLID("Solid", "Classic opaque card"),
    AMOLED("AMOLED", "Pure black with an accent outline"),
}

data class AppSettings(
    val serviceEnabled: Boolean = true,
    /** When true every app gets chat heads except the ones in [appExceptions]; when false only the exceptions do. */
    val allAppsByDefault: Boolean = true,
    val appExceptions: Set<String> = emptySet(),
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    val accent: Int = 0xFF7C5CFF.toInt(),
    val popupStyle: PopupStyle = PopupStyle.LIQUID_GLASS,
    val glassOpacity: Float = 0.42f,
    val blurRadius: Int = 36,
    val cornerRadius: Int = 28,
    val bubbleSizeDp: Int = 60,
    val showBadge: Boolean = true,
    val autoplayVideo: Boolean = true,
    val ignoreOngoing: Boolean = true,
    val removeBubbleWhenCleared: Boolean = true,
    val groupByConversation: Boolean = false,
    val recordHistory: Boolean = true,
    val historyForAllApps: Boolean = true,
    /** Text colour inside chat head pop-ups; 0 = automatic (follows light/dark). */
    val textColor: Int = 0,
    /** Keeps enough backing behind pop-up text to stay readable, whatever the transparency slider says. */
    val readablePopups: Boolean = true,
    val speakNotifications: Boolean = false,
    val speakAppName: Boolean = true,
    val speakOnlyWhenRinging: Boolean = true,
    val speechRate: Float = 1f,
    val showHistoryInPopup: Boolean = true,
) {
    fun isAppEnabled(pkg: String): Boolean = allAppsByDefault != (pkg in appExceptions)

    fun toggleApp(pkg: String): AppSettings =
        copy(appExceptions = if (pkg in appExceptions) appExceptions - pkg else appExceptions + pkg)

    fun allOn() = copy(allAppsByDefault = true, appExceptions = emptySet())
    fun allOff() = copy(allAppsByDefault = false, appExceptions = emptySet())

    fun withPreset(p: ThemePreset) = copy(
        themeMode = p.themeMode, popupStyle = p.style, accent = p.accent, dynamicColor = false,
        glassOpacity = p.opacity, blurRadius = p.blur, cornerRadius = p.corner, textColor = p.textColor,
    )

    fun matches(p: ThemePreset) = !dynamicColor && themeMode == p.themeMode && popupStyle == p.style &&
        accent == p.accent && glassOpacity == p.opacity && blurRadius == p.blur &&
        cornerRadius == p.corner && textColor == p.textColor
}

data class ThemePreset(
    val name: String,
    val themeMode: ThemeMode,
    val style: PopupStyle,
    val accent: Int,
    val opacity: Float,
    val blur: Int,
    val corner: Int,
    val textColor: Int = 0,
)

val ThemePresets = listOf(
    ThemePreset("Liquid Glass", ThemeMode.SYSTEM, PopupStyle.LIQUID_GLASS, 0xFF7C5CFF.toInt(), 0.42f, 36, 28),
    ThemePreset("Crystal Clear", ThemeMode.SYSTEM, PopupStyle.LIQUID_GLASS, 0xFF9E9E9E.toInt(), 0.12f, 60, 28),
    ThemePreset("Midnight", ThemeMode.DARK, PopupStyle.LIQUID_GLASS, 0xFF4F8BFF.toInt(), 0.30f, 48, 30, 0xFFE3ECFF.toInt()),
    ThemePreset("Neon", ThemeMode.DARK, PopupStyle.AMOLED, 0xFFE040FB.toInt(), 1f, 0, 22, 0xFF5CFFF0.toInt()),
    ThemePreset("Sunset", ThemeMode.SYSTEM, PopupStyle.LIQUID_GLASS, 0xFFFF7A45.toInt(), 0.38f, 36, 32),
    ThemePreset("Ocean", ThemeMode.LIGHT, PopupStyle.FROSTED, 0xFF00B8D9.toInt(), 0.5f, 40, 26, 0xFF06344A.toInt()),
    ThemePreset("Mint", ThemeMode.LIGHT, PopupStyle.FROSTED, 0xFF00C48C.toInt(), 0.55f, 30, 24, 0xFF0B3D2E.toInt()),
    ThemePreset("Rose", ThemeMode.LIGHT, PopupStyle.LIQUID_GLASS, 0xFFFF4D6D.toInt(), 0.45f, 36, 34, 0xFF4A1020.toInt()),
    ThemePreset("Gold", ThemeMode.DARK, PopupStyle.FROSTED, 0xFFFFB020.toInt(), 0.35f, 40, 26, 0xFFFFE8B0.toInt()),
    ThemePreset("Paper", ThemeMode.LIGHT, PopupStyle.SOLID, 0xFF9E9E9E.toInt(), 1f, 0, 14, 0xFF222222.toInt()),
)

private val Context.dataStore by preferencesDataStore(name = "settings")

class SettingsRepository(private val context: Context) {
    private object K {
        val serviceEnabled = booleanPreferencesKey("service_enabled")
        val allAppsByDefault = booleanPreferencesKey("all_apps_default")
        val appExceptions = stringSetPreferencesKey("app_exceptions")
        val themeMode = stringPreferencesKey("theme_mode")
        val dynamicColor = booleanPreferencesKey("dynamic_color")
        val accent = intPreferencesKey("accent")
        val popupStyle = stringPreferencesKey("popup_style")
        val glassOpacity = floatPreferencesKey("glass_opacity")
        val blurRadius = intPreferencesKey("blur_radius")
        val cornerRadius = intPreferencesKey("corner_radius")
        val bubbleSize = intPreferencesKey("bubble_size")
        val showBadge = booleanPreferencesKey("show_badge")
        val autoplayVideo = booleanPreferencesKey("autoplay_video")
        val ignoreOngoing = booleanPreferencesKey("ignore_ongoing")
        val removeWhenCleared = booleanPreferencesKey("remove_when_cleared")
        val groupByConversation = booleanPreferencesKey("group_by_conversation")
        val recordHistory = booleanPreferencesKey("record_history")
        val historyForAllApps = booleanPreferencesKey("history_all_apps")
        val textColor = intPreferencesKey("text_color")
        val readablePopups = booleanPreferencesKey("readable_popups")
        val speak = booleanPreferencesKey("speak")
        val speakAppName = booleanPreferencesKey("speak_app_name")
        val speakOnlyWhenRinging = booleanPreferencesKey("speak_only_ringing")
        val speechRate = floatPreferencesKey("speech_rate")
        val showHistoryInPopup = booleanPreferencesKey("popup_history")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { read(it) }

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.dataStore.edit { prefs -> write(prefs, transform(read(prefs))) }
    }

    private fun read(p: Preferences): AppSettings {
        val d = AppSettings()
        return AppSettings(
            serviceEnabled = p[K.serviceEnabled] ?: d.serviceEnabled,
            allAppsByDefault = p[K.allAppsByDefault] ?: d.allAppsByDefault,
            appExceptions = p[K.appExceptions] ?: d.appExceptions,
            themeMode = p[K.themeMode]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: d.themeMode,
            dynamicColor = p[K.dynamicColor] ?: d.dynamicColor,
            accent = p[K.accent] ?: d.accent,
            popupStyle = p[K.popupStyle]?.let { runCatching { PopupStyle.valueOf(it) }.getOrNull() } ?: d.popupStyle,
            glassOpacity = p[K.glassOpacity] ?: d.glassOpacity,
            blurRadius = p[K.blurRadius] ?: d.blurRadius,
            cornerRadius = p[K.cornerRadius] ?: d.cornerRadius,
            bubbleSizeDp = p[K.bubbleSize] ?: d.bubbleSizeDp,
            showBadge = p[K.showBadge] ?: d.showBadge,
            autoplayVideo = p[K.autoplayVideo] ?: d.autoplayVideo,
            ignoreOngoing = p[K.ignoreOngoing] ?: d.ignoreOngoing,
            removeBubbleWhenCleared = p[K.removeWhenCleared] ?: d.removeBubbleWhenCleared,
            groupByConversation = p[K.groupByConversation] ?: d.groupByConversation,
            recordHistory = p[K.recordHistory] ?: d.recordHistory,
            historyForAllApps = p[K.historyForAllApps] ?: d.historyForAllApps,
            textColor = p[K.textColor] ?: d.textColor,
            readablePopups = p[K.readablePopups] ?: d.readablePopups,
            speakNotifications = p[K.speak] ?: d.speakNotifications,
            speakAppName = p[K.speakAppName] ?: d.speakAppName,
            speakOnlyWhenRinging = p[K.speakOnlyWhenRinging] ?: d.speakOnlyWhenRinging,
            speechRate = p[K.speechRate] ?: d.speechRate,
            showHistoryInPopup = p[K.showHistoryInPopup] ?: d.showHistoryInPopup,
        )
    }

    private fun write(p: MutablePreferences, s: AppSettings) {
        p[K.serviceEnabled] = s.serviceEnabled
        p[K.allAppsByDefault] = s.allAppsByDefault
        p[K.appExceptions] = s.appExceptions
        p[K.themeMode] = s.themeMode.name
        p[K.dynamicColor] = s.dynamicColor
        p[K.accent] = s.accent
        p[K.popupStyle] = s.popupStyle.name
        p[K.glassOpacity] = s.glassOpacity
        p[K.blurRadius] = s.blurRadius
        p[K.cornerRadius] = s.cornerRadius
        p[K.bubbleSize] = s.bubbleSizeDp
        p[K.showBadge] = s.showBadge
        p[K.autoplayVideo] = s.autoplayVideo
        p[K.ignoreOngoing] = s.ignoreOngoing
        p[K.removeWhenCleared] = s.removeBubbleWhenCleared
        p[K.groupByConversation] = s.groupByConversation
        p[K.recordHistory] = s.recordHistory
        p[K.historyForAllApps] = s.historyForAllApps
        p[K.textColor] = s.textColor
        p[K.readablePopups] = s.readablePopups
        p[K.speak] = s.speakNotifications
        p[K.speakAppName] = s.speakAppName
        p[K.speakOnlyWhenRinging] = s.speakOnlyWhenRinging
        p[K.speechRate] = s.speechRate
        p[K.showHistoryInPopup] = s.showHistoryInPopup
    }
}
