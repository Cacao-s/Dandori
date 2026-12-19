package com.ruru.dandori.ui.theme

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import com.ruru.dandori.ui.theme.generated.GeneratedThemes

data class ThemeColors(
    val background: Color,
    val surface: Color,
    val surfaceAlt: Color,
    val onSurface: Color,
    val muted: Color,
    val outline: Color,
    val primary: Color,
    val onPrimary: Color,
    val accent: Color,
    val onAccent: Color,
    val danger: Color,
    val onDanger: Color,
)

data class ThemeTokens(val id: String, val dark: Boolean, val colors: ThemeColors, val radius: Dp)

val LocalTokens = staticCompositionLocalOf { GeneratedThemes.temporary }

/** design token（shared/tokens）→ Material 3 主題（D-15）；暗色主題用 darkColorScheme 當底，沒指定的顏色才不會是亮色的 */
@Composable
fun DandoriTheme(tokens: ThemeTokens = GeneratedThemes.temporary, content: @Composable () -> Unit) {
    val c = tokens.colors
    val base = if (tokens.dark) darkColorScheme() else lightColorScheme()
    val scheme = base.copy(
        primary = c.primary,
        onPrimary = c.onPrimary,
        secondary = c.accent,
        onSecondary = c.onAccent,
        tertiary = c.accent,
        onTertiary = c.onAccent,
        background = c.background,
        onBackground = c.onSurface,
        surface = c.surface,
        onSurface = c.onSurface,
        surfaceVariant = c.surfaceAlt,
        onSurfaceVariant = c.muted,
        surfaceContainer = c.surfaceAlt,
        surfaceContainerHigh = c.surface,
        surfaceContainerHighest = c.surfaceAlt,
        surfaceContainerLow = c.surface,
        outline = c.outline,
        outlineVariant = c.outline,
        error = c.danger,
        onError = c.onDanger,
        primaryContainer = c.surfaceAlt,
        onPrimaryContainer = c.onSurface,
        secondaryContainer = c.surfaceAlt,
        onSecondaryContainer = c.onSurface,
        inverseSurface = c.onSurface,
        inverseOnSurface = c.surface,
    )
    val shape = RoundedCornerShape(tokens.radius)
    CompositionLocalProvider(LocalTokens provides tokens) {
        // 沒指定顏色的文字用主題的文字色（不然暗色主題下會是黑字）
        MaterialTheme(colorScheme = scheme, shapes = Shapes(small = shape, medium = shape, large = shape)) {
            CompositionLocalProvider(LocalContentColor provides c.onSurface, content = content)
        }
    }
}
