package com.lumiqo.app.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.lumiqo.app.data.LumiqoRepository

private val LumiqoDarkColors = darkColorScheme(
    primary = LumiqoPurple,
    onPrimary = Color.White,
    secondary = LumiqoPurpleLight,
    onSecondary = Color.White,
    background = Color(0xFF0A0A0C),
    onBackground = Color(0xFFF5F5F7),
    surface = Color(0xFF18181C),
    onSurface = Color(0xFFF5F5F7),
    surfaceVariant = Color(0xFF222227),
    onSurfaceVariant = Color(0xFF9A9AA2),
    outline = Color(0xFF2A2A30),
    outlineVariant = Color(0xFF3F3F46),
    error = LumiqoRed
)

private val LumiqoLightColors = lightColorScheme(
    primary = LumiqoPurple,
    onPrimary = Color.White,
    secondary = LumiqoPurpleDark,
    onSecondary = Color.White,
    background = Color(0xFFF8F9FB),
    onBackground = Color(0xFF1A1A1E),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1A1A1E),
    surfaceVariant = Color(0xFFE9ECEF),
    onSurfaceVariant = Color(0xFF6C757D),
    outline = Color(0xFFDEE2E6),
    outlineVariant = Color(0xFFCED4DA),
    error = LumiqoRed
)

@Composable
fun LumiqoTheme(content: @Composable () -> Unit) {
    val themeOption by LumiqoRepository.themeOption.collectAsState()
    val darkTheme = when (themeOption) {
        "Light" -> false
        "Dark" -> true
        else -> isSystemInDarkTheme()
    }

    val colorScheme = if (darkTheme) LumiqoDarkColors else LumiqoLightColors
    val view = LocalView.current
    
    if (!view.isInEditMode) {
        val window = (view.context as? Activity)?.window
        window?.let {
            val controller = WindowCompat.getInsetsController(it, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = LumiqoTypography,
        content = content
    )
}

val ColorScheme.isDarkTheme: Boolean get() = background == LumiqoDarkColors.background
val ColorScheme.lumiqoCard: Color get() = if (isDarkTheme) Color(0xFF1C1C21) else Color(0xFFFFFFFF)
