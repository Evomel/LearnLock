package com.learnlock.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

val LocalDarkTheme = staticCompositionLocalOf { false }

/**
 * Палитра tween UI (10–14 лет): холодный ink, мятный акцент, коралловый punch.
 * Без типичных «AI» фиолетовых/кремовых клише.
 */
object LlColors {
    val Ink = Color(0xFF121A24)
    val InkSoft = Color(0xFF1C2736)
    val Mist = Color(0xFFEAF2F6)
    val MistDeep = Color(0xFFD5E4EC)
    val Surface: Color
        @Composable get() = if (LocalDarkTheme.current) Color(0xFF1C2736) else Color(0xFFF7FBFD)
    val SurfaceElevated: Color
        @Composable get() = if (LocalDarkTheme.current) Color(0xFF253243) else Color(0xFFFFFFFF)

    val Mint = Color(0xFF14B8A6)
    val MintBright = Color(0xFF2DD4BF)
    val MintDeep: Color
        @Composable get() = if (LocalDarkTheme.current) Color(0xFF5EEAD4) else Color(0xFF0F766E)

    val Coral = Color(0xFFFF6B6B)
    val CoralSoft = Color(0xFFFF8E8E)

    val Sky = Color(0xFF38BDF8)
    val TextPrimary: Color
        @Composable get() = if (LocalDarkTheme.current) Color(0xFFF1F5F9) else Color(0xFF101828)
    val TextSecondary: Color
        @Composable get() = if (LocalDarkTheme.current) Color(0xFFCBD5E1) else Color(0xFF475467)
    val TextOnAccent: Color
        @Composable get() = if (LocalDarkTheme.current) Ink else Color(0xFFFFFFFF)

    val Success = Color(0xFF12B76A)
    val Warning = Color(0xFFFDB022)
}
