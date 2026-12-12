package app.chatheads.ui.screens

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.chatheads.data.AppSettings
import app.chatheads.ChatHeadsApp
import app.chatheads.ui.TabBarClearance
import app.chatheads.ui.components.GroupRow
import app.chatheads.ui.components.GroupedSection
import app.chatheads.ui.components.LargeTitle
import app.chatheads.ui.components.RowDivider
import app.chatheads.ui.components.SegmentedControl
import app.chatheads.ui.components.Tint
import app.chatheads.ui.components.ToggleRow
import app.chatheads.ui.components.pressScale
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AllInbox
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material.icons.filled.ClearAll
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Wallpaper
import app.chatheads.data.PopupStyle
import app.chatheads.data.ThemeMode
import app.chatheads.ui.UpdateSettings
import app.chatheads.ui.theme.AccentPresets
import app.chatheads.ui.theme.GlassSurface
import app.chatheads.ui.theme.ChatHeadsTheme
import app.chatheads.data.ThemePresets
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils

private val StyleShortLabels = mapOf(
    PopupStyle.LIQUID_GLASS to "Glass",
    PopupStyle.FROSTED to "Frosted",
    PopupStyle.SOLID to "Solid",
    PopupStyle.AMOLED to "AMOLED",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomizeScreen(app: ChatHeadsApp, settings: AppSettings, update: UpdateSettings) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        LargeTitle("Style", "Make chat heads and pop-ups your own.")
        Box(Modifier.padding(horizontal = 16.dp)) {
            ChatHeadsTheme(settings, forNotification = true) { PreviewCard() }
        }

        SectionLabel("Themes")
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(ThemePresets) { preset ->
                ChatHeadsTheme(settings.withPreset(preset), forNotification = true) {
                    PresetCard(preset.name, selected = settings.matches(preset)) { update { it.withPreset(preset) } }
                }
            }
        }

        GroupedSection("Appearance", footer = settings.popupStyle.description) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Theme", style = MaterialTheme.typography.bodyLarge)
                SegmentedControl(ThemeMode.entries.map { it.label }, settings.themeMode.ordinal) { i ->
                    update { it.copy(themeMode = ThemeMode.entries[i]) }
                }
                Text("Pop-up style", style = MaterialTheme.typography.bodyLarge)
                SegmentedControl(PopupStyle.entries.map { StyleShortLabels.getValue(it) }, settings.popupStyle.ordinal) { i ->
                    update { it.copy(popupStyle = PopupStyle.entries[i]) }
                }
            }
        }

        GroupedSection("Colour") {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Accent", style = MaterialTheme.typography.bodyLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AccentPresets.forEach { c ->
                        val selected = settings.accent == c && !settings.dynamicColor
                        Box(
                            Modifier.size(34.dp).pressScale({ update { it.copy(accent = c, dynamicColor = false) } })
                                .clip(CircleShape).background(Color(c))
                                .border(if (selected) 3.dp else 0.dp, if (selected) scheme.onSurface.copy(alpha = 0.85f) else Color.Transparent, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                }
                Text("Pop-up text", style = MaterialTheme.typography.bodyLarge)
                TextColorPicker(settings.textColor) { c -> update { it.copy(textColor = c) } }
            }
            if (Build.VERSION.SDK_INT >= 31) {
                RowDivider(inset = 14.dp)
                ToggleRow("Match wallpaper colours", "Material You colours instead of the accent", settings.dynamicColor,
                    icon = Icons.Filled.Wallpaper, iconColor = Tint.Teal) { on -> update { it.copy(dynamicColor = on) } }
            }
        }

        GroupedSection(
            "Glass",
            footer = if (Build.VERSION.SDK_INT >= 31) "Real blur needs Android 12+ and may switch off in battery saver."
            else "This Android version can't blur behind windows, so a tinted backdrop is used.",
        ) {
            Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp)) {
                LabeledSlider("Transparency", "${((1 - settings.glassOpacity) * 100).toInt()}%",
                    value = 1 - settings.glassOpacity, range = 0.05f..0.95f) { v -> update { it.copy(glassOpacity = 1 - v) } }
                LabeledSlider("Background blur", if (settings.blurRadius == 0) "Off" else "${settings.blurRadius}",
                    value = settings.blurRadius.toFloat(), range = 0f..80f) { v -> update { it.copy(blurRadius = v.toInt()) } }
                LabeledSlider("Corner roundness", "${settings.cornerRadius}",
                    value = settings.cornerRadius.toFloat(), range = 0f..44f) { v -> update { it.copy(cornerRadius = v.toInt()) } }
            }
            RowDivider(inset = 14.dp)
            ToggleRow("Keep pop-ups readable", "Adds backing behind text on busy screens", settings.readablePopups,
                icon = Icons.Filled.Visibility, iconColor = Tint.Blue) { on -> update { it.copy(readablePopups = on) } }
        }

        GroupedSection("Chat heads") {
            Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp)) {
                LabeledSlider("Bubble size", "${settings.bubbleSizeDp}",
                    value = settings.bubbleSizeDp.toFloat(), range = 40f..90f) { v -> update { it.copy(bubbleSizeDp = v.toInt()) } }
            }
            RowDivider(inset = 14.dp)
            ToggleRow("Unread badge", checked = settings.showBadge, icon = Icons.Filled.Circle, iconColor = Tint.Red) { on -> update { it.copy(showBadge = on) } }
            RowDivider()
            ToggleRow("One bubble per conversation", "Off groups by app", settings.groupByConversation,
                icon = Icons.Filled.Forum, iconColor = Tint.Indigo) { on -> update { it.copy(groupByConversation = on) } }
            RowDivider()
            ToggleRow("Hide when cleared", "Remove the bubble when its notification is dismissed", settings.removeBubbleWhenCleared,
                icon = Icons.Filled.ClearAll, iconColor = Tint.Gray) { on -> update { it.copy(removeBubbleWhenCleared = on) } }
            RowDivider()
            ToggleRow("Ignore ongoing", "Music, downloads, navigation…", settings.ignoreOngoing,
                icon = Icons.Filled.MusicNote, iconColor = Tint.Orange) { on -> update { it.copy(ignoreOngoing = on) } }
        }

        GroupedSection("Pop-up") {
            ToggleRow("Show history", "Scroll down in a pop-up to see everything that app sent before", settings.showHistoryInPopup,
                icon = Icons.Filled.History, iconColor = Tint.Purple) { on -> update { it.copy(showHistoryInPopup = on) } }
            RowDivider()
            ToggleRow("Autoplay videos", "Muted", settings.autoplayVideo,
                icon = Icons.Filled.PlayCircle, iconColor = Tint.Pink) { on -> update { it.copy(autoplayVideo = on) } }
        }

        GroupedSection("Read aloud", footer = "Every pop-up also has a speaker button to read a notification on demand.") {
            ToggleRow("Read new notifications aloud", null, settings.speakNotifications,
                icon = Icons.AutoMirrored.Filled.VolumeUp, iconColor = Tint.Pink) { on -> update { it.copy(speakNotifications = on) } }
            RowDivider()
            ToggleRow("Say the app name", null, settings.speakAppName,
                icon = Icons.Filled.Apps, iconColor = Tint.Blue) { on -> update { it.copy(speakAppName = on) } }
            RowDivider()
            ToggleRow("Only when ringer is on", "Stays quiet on silent and vibrate", settings.speakOnlyWhenRinging,
                icon = Icons.Filled.NotificationsOff, iconColor = Tint.Gray) { on -> update { it.copy(speakOnlyWhenRinging = on) } }
            RowDivider(inset = 14.dp)
            Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp)) {
                LabeledSlider("Speaking speed", "${"%.1f".format(settings.speechRate)}×",
                    value = settings.speechRate, range = 0.5f..2f) { v -> update { it.copy(speechRate = (v * 10).toInt() / 10f) } }
            }
            RowDivider(inset = 14.dp)
            GroupRow("Test voice", icon = Icons.Filled.RecordVoiceOver, iconColor = Tint.Green, onClick = {
                app.speaker.speak(if (settings.speakAppName) "ChatHeads. Alex: Check out this view!" else "Alex: Check out this view!", settings.speechRate)
            })
        }

        GroupedSection("History") {
            ToggleRow("Save notification history", "Unlimited, nothing is deleted unless you do it", settings.recordHistory,
                icon = Icons.Filled.Archive, iconColor = Tint.Indigo) { on -> update { it.copy(recordHistory = on) } }
            RowDivider()
            ToggleRow("Include apps without chat heads", null, settings.historyForAllApps,
                icon = Icons.Filled.AllInbox, iconColor = Tint.Teal) { on -> update { it.copy(historyForAllApps = on) } }
        }
        Spacer(Modifier.height(TabBarClearance))
    }
}

@Composable
private fun LabeledSlider(
    title: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(valueLabel, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
        Slider(value = value.coerceIn(range.start, range.endInclusive), onValueChange = onChange, valueRange = range)
    }
}

/** A live preview of the pop-up over a colourful "screen" so glass settings are visible immediately. */
@Composable
private fun PreviewCard() {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier.fillMaxWidth().height(210.dp).clip(MaterialTheme.shapes.extraLarge)
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFFFF8A65), Color(0xFF7C4DFF), Color(0xFF00BCD4)),
                    start = Offset.Zero, end = Offset(900f, 700f),
                )
            ),
    ) {
        // fake app content behind the glass
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            repeat(4) { i ->
                Box(Modifier.fillMaxWidth(if (i % 2 == 0) 0.8f else 0.55f).height(14.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.55f)))
            }
        }
        GlassSurface(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(14.dp)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(28.dp).clip(CircleShape).background(scheme.primary))
                    Spacer(Modifier.width(10.dp))
                    Text("Alex 🦊", fontWeight = FontWeight.Bold)
                }
                Box(
                    Modifier.clip(MaterialTheme.shapes.large).background(scheme.onSurface.copy(alpha = 0.08f))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) { Text("Check out this view 😍🏔️") }
            }
        }
    }
}

private val TextColorPresets = listOf(
    0xFFFFFFFF, 0xFF000000, 0xFFE3ECFF, 0xFFFFE8B0, 0xFF5CFFF0, 0xFFFFC1D9,
    0xFFB9F6CA, 0xFFD1C4FF, 0xFF06344A, 0xFF4A1020, 0xFF0B3D2E,
).map { it.toInt() }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TextColorPicker(current: Int, onPick: (Int) -> Unit) {
    val onSurface = MaterialTheme.colorScheme.onSurface
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Automatic: follows light / dark mode
        val autoSelected = current == 0
        Box(
            Modifier.size(36.dp).clip(CircleShape)
                .background(Brush.linearGradient(listOf(Color.White, Color.Black)))
                .border(if (autoSelected) 3.dp else 1.dp, if (autoSelected) MaterialTheme.colorScheme.primary else onSurface.copy(alpha = 0.3f), CircleShape)
                .clickable { onPick(0) },
            contentAlignment = Alignment.Center,
        ) { Text("A", color = Color(0xFF7F7F7F), fontWeight = FontWeight.Bold) }
        TextColorPresets.forEach { c ->
            val selected = current == c
            Box(
                Modifier.size(36.dp).clip(CircleShape).background(Color(c))
                    .border(if (selected) 3.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else onSurface.copy(alpha = 0.3f), CircleShape)
                    .clickable { onPick(c) },
                contentAlignment = Alignment.Center,
            ) {
                if (selected) Icon(
                    Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp),
                    tint = if (ColorUtils.calculateLuminance(c) > 0.5) Color.Black else Color.White,
                )
            }
        }
    }
    val hsv = FloatArray(3).also { android.graphics.Color.colorToHSV(if (current == 0) 0xFFFF8080.toInt() else current, it) }
    Text(
        if (current == 0) "Automatic: dark text in light mode, light text in dark mode." else "Custom hue",
        style = MaterialTheme.typography.bodySmall, color = onSurface.copy(alpha = 0.65f),
    )
    Slider(
        value = hsv[0], valueRange = 0f..359f,
        onValueChange = { h -> onPick(Color.hsv(h, 0.45f, 1f).toArgb()) },
    )
}

@Composable
private fun PresetCard(name: String, selected: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier.size(width = 124.dp, height = 150.dp).clip(MaterialTheme.shapes.large)
            .background(Brush.linearGradient(listOf(Color(0xFFFF8A65), Color(0xFF7C4DFF), Color(0xFF00BCD4))))
            .border(if (selected) 3.dp else 0.dp, if (selected) scheme.primary else Color.Transparent, MaterialTheme.shapes.large)
            .clickable(onClick = onClick),
    ) {
        GlassSurface(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(8.dp)) {
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(18.dp).clip(CircleShape).background(scheme.primary))
                    Spacer(Modifier.width(6.dp))
                    Text("Aa 😄", fontWeight = FontWeight.Bold, color = scheme.onSurface, style = MaterialTheme.typography.labelLarge)
                }
                Text(name, color = scheme.onSurface, style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }
        }
        if (selected) {
            Icon(
                Icons.Filled.Check, contentDescription = "Selected", tint = Color.White,
                modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(22.dp)
                    .background(scheme.primary, CircleShape).padding(3.dp),
            )
        }
    }
}
