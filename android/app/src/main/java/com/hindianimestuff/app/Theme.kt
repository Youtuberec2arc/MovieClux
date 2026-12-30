package com.hindianimestuff.app

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.graphics.Color

// Same palette as the website's :root variables (dark) + a matching light palette.
// Every colour reads Store.dark, so flipping the theme recomposes the whole app instantly.
object C {
    private val dark: Boolean get() = Store.dark.value
    val Bg: Color get() = if (dark) Color(0xFF050505) else Color(0xFFF2F4F8)
    val Surface: Color get() = if (dark) Color(0xFF141414) else Color(0xFFFFFFFF)
    val Surface2: Color get() = if (dark) Color(0xFF1D1D1D) else Color(0xFFECEFF5)
    val Surface3: Color get() = if (dark) Color(0xFF24262C) else Color(0xFFDDE2EC)
    val Border: Color get() = if (dark) Color(0x1AFFFFFF) else Color(0x1A000000)
    val Text: Color get() = if (dark) Color(0xFFF5F6F8) else Color(0xFF11141B)
    val TextSecondary: Color get() = if (dark) Color(0xFFC3C7D0) else Color(0xFF384050)
    val Muted: Color get() = if (dark) Color(0xFF8A8F9C) else Color(0xFF66708A)
    // OTT blue (replaces the old orange). Accent2 = deeper blue for gradients.
    val Accent: Color = Color(0xFFE50914)
    val Accent2: Color = Color(0xFFB20710)
    val AccentSoft: Color get() = if (dark) Color(0x26E50914) else Color(0x1F2D9CFF)
    val Gold: Color get() = if (dark) Color(0xFFE8B84A) else Color(0xFFC98F0E)
    val Success: Color = Color(0xFF22C55E)
    val Telegram: Color = Color(0xFF229ED9)
}

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val scheme = if (Store.dark.value) {
        darkColorScheme(
            primary = C.Accent, onPrimary = Color.White, background = C.Bg, onBackground = C.Text,
            surface = C.Surface, onSurface = C.Text, surfaceVariant = C.Surface2,
            onSurfaceVariant = C.TextSecondary, outline = C.Border
        )
    } else {
        lightColorScheme(
            primary = C.Accent, onPrimary = Color.White, background = C.Bg, onBackground = C.Text,
            surface = C.Surface, onSurface = C.Text, surfaceVariant = C.Surface2,
            onSurfaceVariant = C.TextSecondary, outline = C.Border
        )
    }
    MaterialTheme(colorScheme = scheme, typography = AppFonts.typography()) {
        // plain Text(...) calls (no style) pick up DM Sans as well
        CompositionLocalProvider(LocalTextStyle provides LocalTextStyle.current.merge(TextStyle(fontFamily = AppFonts.body)), content = content)
    }
}
