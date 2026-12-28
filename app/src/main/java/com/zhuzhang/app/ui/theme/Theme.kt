package com.zhuzhang.app.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.zhuzhang.app.data.local.ThemeMode

private val LightM3Colors = lightColorScheme(
    primary = Color(0xFF007AFF),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0x1F007AFF),
    onPrimaryContainer = Color(0xFF004999),
    secondary = Color(0xFF34C759),
    onSecondary = Color(0xFFFFFFFF),
    background = Color(0xFFEBEBEF),
    onBackground = Color(0xFF111111),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF111111),
    surfaceVariant = Color(0xFFF2F2F7),
    onSurfaceVariant = Color(0xFF3C3C43),
    outline = Color(0x295C3C43),
    outlineVariant = Color(0x14000000),
    error = Color(0xFFFF3B30),
    onError = Color(0xFFFFFFFF)
)

private val DarkM3Colors = darkColorScheme(
    primary = Color(0xFF0A84FF),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0x330A84FF),
    onPrimaryContainer = Color(0xFFB5DBFF),
    secondary = Color(0xFF30D158),
    onSecondary = Color(0xFF00210B),
    background = Color(0xFF0B0C0F),
    onBackground = Color(0xFFF5F5F7),
    surface = Color(0xFF1C1D22),
    onSurface = Color(0xFFF5F5F7),
    surfaceVariant = Color(0xFF2A2B31),
    onSurfaceVariant = Color(0xFFC7C7CC),
    outline = Color(0x335C3C43),
    outlineVariant = Color(0x26FFFFFF),
    error = Color(0xFFFF453A),
    onError = Color(0xFF2A0909)
)

object ZhuZhangTheme {
    val palette: ZhuZhangPalette
        @Composable get() = LocalZhuZhangPalette.current
}

@Composable
fun ZhuZhangTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val palette = if (useDark) DarkZhuZhangPalette else LightZhuZhangPalette
    val colorScheme = if (useDark) DarkM3Colors else LightM3Colors

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !useDark
            insetsController.isAppearanceLightNavigationBars = !useDark
        }
    }

    CompositionLocalProvider(LocalZhuZhangPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ZhuZhangTypography,
            content = content
        )
    }
}
