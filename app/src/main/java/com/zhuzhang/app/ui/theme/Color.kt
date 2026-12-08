package com.zhuzhang.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class ZhuZhangPalette(
    val isDark: Boolean,
    val canvas: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val heroStart: Color,
    val heroEnd: Color,
    val heroBorder: Color,
    val heroText: Color,
    val heroMuted: Color,
    val heroDivider: Color,
    val heroTrack: Color,
    val terracotta: Color,
    val terracottaSoft: Color,
    val paidGreen: Color,
    val paidGreenSoft: Color,
    val dueOrange: Color,
    val dueOrangeSoft: Color,
    val dueCardBg: Color,
    val plannedSlate: Color,
    val plannedSlateSoft: Color,
    val overrunRed: Color,
    val overrunRedSoft: Color,
    val chipBg: Color,
    val chipFg: Color,
    val iconBoxBg: Color,
    val iconBoxFg: Color,
    val trackMuted: Color,
    val navBg: Color
)

// Style D · 摩登陶土黑卡风 (Light)
val LightZhuZhangPalette = ZhuZhangPalette(
    isDark = false,
    canvas = Color(0xFFF2F0EC),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFFAF9F7),
    border = Color(0xFFE5E1D9),
    textPrimary = Color(0xFF1A1A1A),
    textSecondary = Color(0xFF54504A),
    textMuted = Color(0xFF7B7771),
    heroStart = Color(0xFF232429),
    heroEnd = Color(0xFF141518),
    heroBorder = Color(0xFF2F3138),
    heroText = Color(0xFFFAF8F5),
    heroMuted = Color(0xFFA8A49E),
    heroDivider = Color(0x26FFFFFF),
    heroTrack = Color(0x24FFFFFF),
    terracotta = Color(0xFFC85A32),
    terracottaSoft = Color(0xFFFBEBE5),
    paidGreen = Color(0xFF3DA37B),
    paidGreenSoft = Color(0xFFE7F5EF),
    dueOrange = Color(0xFFD9693B),
    dueOrangeSoft = Color(0xFFFDEEE8),
    dueCardBg = Color(0xFFFFF8F5),
    plannedSlate = Color(0xFF7C8B9E),
    plannedSlateSoft = Color(0xFFEDF1F5),
    overrunRed = Color(0xFFD9383A),
    overrunRedSoft = Color(0xFFFDECEC),
    chipBg = Color(0xFFEFECE6),
    chipFg = Color(0xFF54504A),
    iconBoxBg = Color(0xFF1D1E22),
    iconBoxFg = Color(0xFFFAF8F5),
    trackMuted = Color(0xFFECE8E0),
    navBg = Color(0xFFFAF9F7)
)

// Style D · 摩登陶土黑卡风 (Dark)
val DarkZhuZhangPalette = ZhuZhangPalette(
    isDark = true,
    canvas = Color(0xFF101113),
    surface = Color(0xFF1A1B1E),
    surfaceElevated = Color(0xFF222327),
    border = Color(0xFF2A2B30),
    textPrimary = Color(0xFFF5F2EC),
    textSecondary = Color(0xFFCBC7C0),
    textMuted = Color(0xFF96928B),
    heroStart = Color(0xFF2A2421),
    heroEnd = Color(0xFF1A1716),
    heroBorder = Color(0xFF3E342E),
    heroText = Color(0xFFFAF8F5),
    heroMuted = Color(0xFFB3ABA3),
    heroDivider = Color(0x26FFFFFF),
    heroTrack = Color(0x24FFFFFF),
    terracotta = Color(0xFFE8764B),
    terracottaSoft = Color(0x2EE8764B),
    paidGreen = Color(0xFF5AC49B),
    paidGreenSoft = Color(0x295AC49B),
    dueOrange = Color(0xFFEC8257),
    dueOrangeSoft = Color(0x2EEC8257),
    dueCardBg = Color(0x16EC8257),
    plannedSlate = Color(0xFFA8B3C6),
    plannedSlateSoft = Color(0x24A8B3C6),
    overrunRed = Color(0xFFF06062),
    overrunRedSoft = Color(0x29F06062),
    chipBg = Color(0xFF25262B),
    chipFg = Color(0xFFCBC7C0),
    iconBoxBg = Color(0xFF2D2623),
    iconBoxFg = Color(0xFFE8764B),
    trackMuted = Color(0xFF2B2D33),
    navBg = Color(0xFF151619)
)

val LocalZhuZhangPalette = staticCompositionLocalOf { LightZhuZhangPalette }

fun parseHexColor(hex: String, fallback: Color = Color(0xFFC85A32)): Color {
    return runCatching {
        val cleaned = hex.removePrefix("#")
        val value = cleaned.toLong(16)
        when (cleaned.length) {
            6 -> Color(0xFF000000 or value)
            8 -> Color(value)
            else -> fallback
        }
    }.getOrDefault(fallback)
}
