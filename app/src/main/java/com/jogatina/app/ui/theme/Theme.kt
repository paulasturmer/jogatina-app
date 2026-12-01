package com.jogatina.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.jogatina.app.data.ThemeMode

/** Cor do texto/ícones sobre a cor de um time (claro ou escuro conforme o contraste). */
fun contentOn(color: Color): Color = if (color.luminance() > 0.55f) Color(0xFF14171C) else Color.White

fun teamColor(argb: Long) = Color(argb)

private val Light = lightColorScheme(
    primary = Color(0xFF3A5BD9),
    onPrimary = Color.White,
    secondary = Color(0xFFE2574C),
    secondaryContainer = Color(0xFFDDE3FB),
    onSecondaryContainer = Color(0xFF1B2B6B),
    background = Color(0xFFF3F4F7),
    onBackground = Color(0xFF14171C),
    surface = Color.White,
    onSurface = Color(0xFF14171C),
    surfaceVariant = Color(0xFFE9EBF0),
    onSurfaceVariant = Color(0xFF5E6573),
    outlineVariant = Color(0xFFE3E5EA),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF8FA6FF),
    onPrimary = Color(0xFF0E1A4D),
    secondary = Color(0xFFFF8A7E),
    secondaryContainer = Color(0xFF2B3566),
    onSecondaryContainer = Color(0xFFDDE3FB),
    background = Color(0xFF0F1216),
    onBackground = Color(0xFFE8EAEE),
    surface = Color(0xFF1A1F26),
    onSurface = Color(0xFFE8EAEE),
    surfaceVariant = Color(0xFF232933),
    onSurfaceVariant = Color(0xFF9AA2B1),
    outlineVariant = Color(0xFF2A313C),
)

private val Type = Typography().let { t ->
    t.copy(
        headlineMedium = t.headlineMedium.copy(fontWeight = FontWeight.Bold),
        labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.4.sp),
    )
}

@Composable
fun isDark(mode: ThemeMode): Boolean = when (mode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
fun JogatinaTheme(mode: ThemeMode = ThemeMode.SYSTEM, content: @Composable () -> Unit) {
    val scheme = if (isDark(mode)) Dark else Light
    MaterialTheme(colorScheme = scheme, typography = Type) {
        Surface(color = scheme.background, contentColor = scheme.onBackground, content = content)
    }
}
