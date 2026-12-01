package com.jogatina.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.jogatina.domain.Team

val Team1Color = Color(0xFF1565C0)
val Team2Color = Color(0xFFE65100)
val Background = Color(0xFF101418)

fun teamColor(team: Team) = if (team == Team.ONE) Team1Color else Team2Color

private val scheme = darkColorScheme(
    primary = Color(0xFF64B5F6),
    secondary = Color(0xFFFFB74D),
    background = Background,
    surface = Color(0xFF1A2027),
    surfaceVariant = Color(0xFF242C35),
)

@Composable
fun JogatinaTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme) {
        // Surface define a cor de conteúdo (texto/ícones claros sobre o fundo escuro).
        Surface(color = Background, contentColor = scheme.onBackground, content = content)
    }
}
