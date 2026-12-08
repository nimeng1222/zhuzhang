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
    primary = Color(0xFFC85A32),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFBEBE5),
    onPrimaryContainer = Color(0xFF4A1B0A),
    secondary = Color(0xFF3DA37B),
    onSecondary = Color(0xFFFFFFFF),
    background = Color(0xFFF2F0EC),
    onBackground = Color(0xFF1A1A1A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1A1A1A),
    surfaceVariant = Color(0xFFEFECE6),
    onSurfaceVariant = Color(0xFF54504A),
    outline = Color(0xFFE5E1D9),
    error = Color(0xFFD9383A),
    onError = Color(0xFFFFFFFF)
)

private val DarkM3Colors = darkColorScheme(
    primary = Color(0xFFE8764B),
    onPrimary = Color(0xFF1A0B05),
    primaryContainer = Color(0xFF4A2112),
    onPrimaryContainer = Color(0xFFFBEBE5),
    secondary = Color(0xFF5AC49B),
    onSecondary = Color(0xFF0A241A),
    background = Color(0xFF101113),
    onBackground = Color(0xFFF5F2EC),
    surface = Color(0xFF1A1B1E),
    onSurface = Color(0xFFF5F2EC),
    surfaceVariant = Color(0xFF25262B),
    onSurfaceVariant = Color(0xFFCBC7C0),
    outline = Color(0xFF2A2B30),
    error = Color(0xFFF06062),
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
