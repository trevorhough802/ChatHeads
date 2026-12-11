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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomizeScreen(settings: AppSettings, update: UpdateSettings) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        ScreenTitle("Style", "Make the chat heads and pop-ups your own.")
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ChatHeadsTheme(settings, forNotification = true) { PreviewCard() }

            SectionLabel("Preset themes")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(ThemePresets) { preset ->
                    ChatHeadsTheme(settings.withPreset(preset), forNotification = true) {
                        PresetCard(preset.name, selected = settings.matches(preset)) { update { it.withPreset(preset) } }
                    }
                }
            }

            SectionLabel("Appearance")
            GlassSurface(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Theme", fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { m ->
                            FilterChip(selected = settings.themeMode == m, onClick = { update { it.copy(themeMode = m) } }, label = { Text(m.label) })
                        }
                    }
                    Text("Pop-up style", fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PopupStyle.entries.forEach { st ->
                            FilterChip(selected = settings.popupStyle == st, onClick = { update { it.copy(popupStyle = st) } }, label = { Text(st.label) })
                        }
                    }
                    Text(
                        settings.popupStyle.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                    )
                    Text("Accent colour", fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        AccentPresets.forEach { c ->
                            val selected = settings.accent == c && !settings.dynamicColor
                            Box(
                                Modifier.size(36.dp).clip(CircleShape).background(Color(c))
                                    .border(if (selected) 3.dp else 1.dp, if (selected) MaterialTheme.colorScheme.onSurface else Color.White.copy(alpha = 0.5f), CircleShape)
                                    .clickable { update { it.copy(accent = c, dynamicColor = false) } },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (selected) Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    Text("Pop-up text colour", fontWeight = FontWeight.SemiBold)
                    TextColorPicker(settings.textColor) { c -> update { it.copy(textColor = c) } }
                }
            }
            if (Build.VERSION.SDK_INT >= 31) {
                GlassSurface(Modifier.fillMaxWidth()) {
                    SwitchRow(
                        "Match wallpaper colours", "Use Material You colours from your wallpaper instead of the accent",
                        settings.dynamicColor,
                    ) { on -> update { it.copy(dynamicColor = on) } }
                }
            }

            SectionLabel("Glass")
            GlassSurface(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    LabeledSlider("Transparency", "${((1 - settings.glassOpacity) * 100).toInt()}%",
                        value = 1 - settings.glassOpacity, range = 0.05f..0.95f) { v -> update { it.copy(glassOpacity = 1 - v) } }
                    LabeledSlider("Background blur", if (settings.blurRadius == 0) "Off" else "${settings.blurRadius}",
                        value = settings.blurRadius.toFloat(), range = 0f..80f) { v -> update { it.copy(blurRadius = v.toInt()) } }
                    Text(
                        if (Build.VERSION.SDK_INT >= 31) "Real blur behind the pop-up needs Android 12+ and may be off in battery saver."
                        else "Your Android version can't blur behind windows, so a tinted backdrop is used instead.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                    )
                    Spacer(Modifier.height(4.dp))
                    SwitchRow(
                        "Keep pop-ups readable",
                        "Adds just enough backing behind the text, so it stays readable on any screen. Turn off for maximum see-through.",
                        settings.readablePopups,
                    ) { on -> update { it.copy(readablePopups = on) } }
                    Spacer(Modifier.height(8.dp))
                    LabeledSlider("Corner roundness", "${settings.cornerRadius}dp",
                        value = settings.cornerRadius.toFloat(), range = 0f..44f) { v -> update { it.copy(cornerRadius = v.toInt()) } }
                }
            }

            SectionLabel("Chat heads")
            GlassSurface(Modifier.fillMaxWidth()) {
                Column {
                    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)) {
                        LabeledSlider("Bubble size", "${settings.bubbleSizeDp}dp",
                            value = settings.bubbleSizeDp.toFloat(), range = 40f..90f) { v -> update { it.copy(bubbleSizeDp = v.toInt()) } }
                    }
                    SwitchRow("Unread badge", "Show the count on each chat head", settings.showBadge) { on -> update { it.copy(showBadge = on) } }
                    Divider()
                    SwitchRow("One bubble per conversation", "Off = one bubble per app", settings.groupByConversation) { on -> update { it.copy(groupByConversation = on) } }
                    Divider()
                    SwitchRow("Remove bubble when notification is cleared", null, settings.removeBubbleWhenCleared) { on -> update { it.copy(removeBubbleWhenCleared = on) } }
                    Divider()
                    SwitchRow("Ignore ongoing notifications", "Music players, downloads, navigation…", settings.ignoreOngoing) { on -> update { it.copy(ignoreOngoing = on) } }
                    Divider()
                    SwitchRow("Autoplay videos", "Muted, in the pop-up", settings.autoplayVideo) { on -> update { it.copy(autoplayVideo = on) } }
                }
            }

            SectionLabel("History")
            GlassSurface(Modifier.fillMaxWidth()) {
                Column {
                    SwitchRow("Save notification history", "Unlimited — nothing is deleted unless you do it", settings.recordHistory) { on -> update { it.copy(recordHistory = on) } }
                    Divider()
                    SwitchRow("Include apps without chat heads", "Save everything, even apps you switched off", settings.historyForAllApps) { on -> update { it.copy(historyForAllApps = on) } }
                }
            }
        }
    }
}

@Composable
private fun Divider() = HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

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
