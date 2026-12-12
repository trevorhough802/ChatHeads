package app.chatheads.ui.theme

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.chatheads.data.AppSettings
import app.chatheads.data.PopupStyle
import app.chatheads.data.ThemeMode

val AccentPresets = listOf(
    0xFF7C5CFF, 0xFF4F8BFF, 0xFF00B8D9, 0xFF00C48C, 0xFF8BC34A,
    0xFFFFB020, 0xFFFF7A45, 0xFFFF4D6D, 0xFFE040FB, 0xFF9E9E9E,
).map { it.toInt() }

data class GlassSpec(
    val style: PopupStyle,
    val opacity: Float,
    val cornerRadius: Dp,
    val dark: Boolean,
    val accent: Color,
)

val LocalGlass = staticCompositionLocalOf {
    GlassSpec(PopupStyle.LIQUID_GLASS, 0.42f, 28.dp, false, Color(0xFF7C5CFF))
}

@Composable
fun isDark(settings: AppSettings): Boolean = when {
    settings.popupStyle == PopupStyle.AMOLED -> true
    settings.themeMode == ThemeMode.LIGHT -> false
    settings.themeMode == ThemeMode.DARK -> true
    else -> isSystemInDarkTheme()
}

@Composable
fun ChatHeadsTheme(
    settings: AppSettings,
    forNotification: Boolean = false,
    blurBehind: Boolean = true,
    content: @Composable () -> Unit,
) {
    val dark = isDark(settings)
    val context = LocalContext.current
    val accent = Color(settings.accent)
    val amoled = settings.popupStyle == PopupStyle.AMOLED
    val baseScheme = when {
        settings.dynamicColor && Build.VERSION.SDK_INT >= 31 ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> darkColorScheme(
            primary = accent,
            onPrimary = Color.White,
            primaryContainer = lerp(accent, Color.Black, 0.55f),
            onPrimaryContainer = Color.White,
            secondary = lerp(accent, Color.White, 0.25f),
            tertiary = lerp(accent, Color(0xFFFF4D6D), 0.5f),
            background = if (amoled) Color.Black else Color(0xFF0D0D12),
            surface = if (amoled) Color.Black else Color(0xFF16161D),
            surfaceVariant = Color(0xFF24242E),
        )
        else -> lightColorScheme(
            primary = accent,
            onPrimary = Color.White,
            primaryContainer = lerp(accent, Color.White, 0.8f),
            onPrimaryContainer = lerp(accent, Color.Black, 0.6f),
            secondary = lerp(accent, Color.Black, 0.2f),
            tertiary = lerp(accent, Color(0xFFFF4D6D), 0.5f),
            background = Color(0xFFF3F2F9),
            surface = Color.White,
            surfaceVariant = Color(0xFFE9E7F2),
        )
    }
    // Custom text colour applies to the chat head pop-ups (and their previews).
    val scheme = if (forNotification && settings.textColor != 0) {
        val t = Color(settings.textColor)
        baseScheme.copy(onSurface = t, onBackground = t, onSurfaceVariant = t.copy(alpha = 0.8f))
    } else baseScheme
    val glass = GlassSpec(
        style = settings.popupStyle,
        opacity = if (forNotification && settings.readablePopups) {
            // Without a real blur behind it, see-through glass over busy screens is unreadable.
            settings.glassOpacity.coerceAtLeast(if (blurBehind) 0.62f else 0.9f)
        } else settings.glassOpacity,
        cornerRadius = settings.cornerRadius.dp,
        dark = dark,
        accent = scheme.primary,
    )
    CompositionLocalProvider(LocalGlass provides glass) {
        MaterialTheme(colorScheme = scheme, typography = AppTypography, content = content)
    }
}

/**
 * The "liquid glass" panel: translucent fill tinted with the accent, a specular highlight in the
 * top-left corner and a gradient rim. Pair it with a real blur-behind window (overlay) or the
 * soft colour backdrop (in-app) to read as frosted glass.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape? = null,
    spec: GlassSpec = LocalGlass.current,
    content: @Composable BoxScope.() -> Unit,
) {
    val s = shape ?: RoundedCornerShape(spec.cornerRadius)
    val a = spec.opacity.coerceIn(0.05f, 1f)
    val base = if (spec.dark) Color(0xFF1B1B24) else Color.White
    val fill: Brush
    val rim: Brush
    var highlight = false
    when (spec.style) {
        PopupStyle.LIQUID_GLASS -> {
            fill = Brush.linearGradient(
                listOf(
                    base.copy(alpha = (a + 0.12f).coerceAtMost(1f)),
                    lerp(base, spec.accent, 0.16f).copy(alpha = a),
                    base.copy(alpha = (a - 0.06f).coerceAtLeast(0.04f)),
                )
            )
            rim = Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = if (spec.dark) 0.45f else 0.95f),
                    Color.White.copy(alpha = 0.06f),
                    spec.accent.copy(alpha = 0.45f),
                )
            )
            highlight = true
        }
        PopupStyle.FROSTED -> {
            fill = SolidColor(base.copy(alpha = (a + 0.3f).coerceAtMost(0.97f)))
            rim = SolidColor(Color.White.copy(alpha = if (spec.dark) 0.12f else 0.7f))
        }
        PopupStyle.SOLID -> {
            fill = SolidColor(if (spec.dark) Color(0xFF1E1E27) else Color.White)
            rim = SolidColor(if (spec.dark) Color(0x22FFFFFF) else Color(0x14000000))
        }
        PopupStyle.AMOLED -> {
            fill = SolidColor(Color.Black)
            rim = SolidColor(spec.accent.copy(alpha = 0.7f))
        }
    }
    Box(
        modifier
            .clip(s)
            .background(fill, s)
            .then(
                if (highlight) Modifier.drawBehind {
                    drawRect(
                        Brush.radialGradient(
                            listOf(Color.White.copy(alpha = if (spec.dark) 0.10f else 0.35f), Color.Transparent),
                            center = Offset(size.width * 0.12f, 0f),
                            radius = size.maxDimension * 0.7f,
                        )
                    )
                } else Modifier
            )
            .border(1.dp, rim, s),
        content = content,
    )
}

/** Soft, blurred colour blobs behind the in-app screens so the glass cards have something to refract. */
@Composable
fun AppBackdrop(modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val glass = LocalGlass.current
    val blobAlpha = if (glass.style == PopupStyle.AMOLED) 0.18f else if (glass.dark) 0.35f else 0.45f
    Box(
        modifier
            .background(scheme.background)
            .drawBehind {
                fun blob(c: Color, x: Float, y: Float, r: Float) = drawCircle(
                    Brush.radialGradient(listOf(c.copy(alpha = blobAlpha), Color.Transparent), center = Offset(x, y), radius = r),
                    radius = r, center = Offset(x, y),
                )
                blob(scheme.primary, size.width * 0.1f, size.height * 0.12f, size.width * 0.8f)
                blob(scheme.tertiary, size.width * 0.95f, size.height * 0.45f, size.width * 0.75f)
                blob(scheme.secondary, size.width * 0.25f, size.height * 0.9f, size.width * 0.8f)
            }
    )
}

/** Tighter, bolder type scale in the spirit of large-title mobile UIs. */
private val Base = Typography()
val AppTypography = Typography(
    displaySmall = Base.displaySmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.8).sp),
    headlineLarge = Base.headlineLarge.copy(fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.7).sp),
    headlineMedium = Base.headlineMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    headlineSmall = Base.headlineSmall.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp),
    titleLarge = Base.titleLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp),
    titleMedium = Base.titleMedium.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp),
    titleSmall = Base.titleSmall.copy(fontWeight = FontWeight.SemiBold),
    bodyLarge = Base.bodyLarge.copy(fontSize = 16.sp, lineHeight = 22.sp, letterSpacing = (-0.1).sp),
    bodyMedium = Base.bodyMedium.copy(fontSize = 14.5.sp, lineHeight = 20.sp, letterSpacing = 0.sp),
    bodySmall = Base.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp, letterSpacing = 0.sp),
    labelLarge = Base.labelLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
    labelMedium = Base.labelMedium.copy(fontWeight = FontWeight.Medium, letterSpacing = 0.2.sp),
    labelSmall = Base.labelSmall.copy(letterSpacing = 0.2.sp),
)
