// 自動產生，請勿手改。來源：shared/tokens/themes.json；產生：python tools/codegen/tokens.py
package com.ruru.dandori.ui.theme.generated

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.ruru.dandori.ui.theme.ThemeColors
import com.ruru.dandori.ui.theme.ThemeTokens

object GeneratedThemes {
    val temporary = ThemeTokens(
        id = "temporary",
        dark = false,
        colors = ThemeColors(
            background = Color(0xFFF7F3EE),
            surface = Color(0xFFFFFFFF),
            surfaceAlt = Color(0xFFEFE7DD),
            onSurface = Color(0xFF2B2118),
            muted = Color(0xFF6F6052),
            outline = Color(0xFFD8CBBC),
            primary = Color(0xFFA8481F),
            onPrimary = Color(0xFFFFFFFF),
            accent = Color(0xFF2F6F62),
            onAccent = Color(0xFFFFFFFF),
            danger = Color(0xFFB3261E),
            onDanger = Color(0xFFFFFFFF),
        ),
        radius = 12.dp,
    )

    val temporaryDark = ThemeTokens(
        id = "temporary_dark",
        dark = true,
        colors = ThemeColors(
            background = Color(0xFF1C1814),
            surface = Color(0xFF262019),
            surfaceAlt = Color(0xFF352C24),
            onSurface = Color(0xFFF2E9DF),
            muted = Color(0xFFB5A797),
            outline = Color(0xFF4D4136),
            primary = Color(0xFFE58A5C),
            onPrimary = Color(0xFF2B1206),
            accent = Color(0xFF6FBFAE),
            onAccent = Color(0xFF0D2621),
            danger = Color(0xFFF2847B),
            onDanger = Color(0xFF3B0906),
        ),
        radius = 12.dp,
    )

    val all = listOf(temporary, temporaryDark)
}
