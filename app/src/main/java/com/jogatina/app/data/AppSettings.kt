package com.jogatina.app.data

import com.jogatina.domain.BeachTennisRules
import com.jogatina.domain.DeuceMode
import com.jogatina.domain.MatchRules
import com.jogatina.domain.PickleballRules
import com.jogatina.domain.Sport
import com.jogatina.domain.Team
import com.jogatina.domain.TeamPair

enum class ThemeMode(val displayName: String) { SYSTEM("Sistema"), LIGHT("Claro"), DARK("Escuro") }

/** Paleta de cores dos times (ARGB). As duas primeiras são os padrões do Time 1 e do Time 2. */
object TeamPalette {
    val colors: List<Long> = listOf(
        0xFF3A5BD9, 0xFFE2574C, 0xFF1E9E8F, 0xFF2E9D57,
        0xFFF2A93B, 0xFF8E44AD, 0xFFD63F7C, 0xFF00A3D9,
        0xFF5B6B7F, 0xFF8D6E63, 0xFF1F2430, 0xFFB7C93A,
    )
    val DEFAULT_TEAM1 = colors[0]
    val DEFAULT_TEAM2 = colors[1]
}

enum class SmartThingsMode(val displayName: String) {
    OFF("Desligado"),
    NOTIFICATIONS("Notificações das Rotinas (recomendado)"),
    API("API REST com token (consulta periódica)"),
}

data class SmartThingsConfig(
    val mode: SmartThingsMode = SmartThingsMode.OFF,
    /** Aceitar notificações de qualquer app (útil para testes), não só do SmartThings. */
    val acceptAnyApp: Boolean = false,
    val token: String = "",
    val deviceTag1Click: String = "",
    val deviceTag1Hold: String = "",
    val deviceTag2Click: String = "",
    val deviceTag2Hold: String = "",
    val pollIntervalMs: Long = 1500,
)

data class AppSettings(
    val team1Name: String = DEFAULT_TEAM1,
    val team2Name: String = DEFAULT_TEAM2,
    val team1Color: Long = TeamPalette.DEFAULT_TEAM1,
    val team2Color: Long = TeamPalette.DEFAULT_TEAM2,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    /** Inversão apenas visual: Time 2 à esquerda, Time 1 à direita. */
    val sidesInverted: Boolean = false,
    val autoInvertOnSetEnd: Boolean = false,
    val speechEnabled: Boolean = true,
    /** Mudo rápido (botão no placar): silencia todos os sons e a fala. */
    val muted: Boolean = false,
    /** Som de fim de set / partida / troca de lado. */
    val soundEnabled: Boolean = true,
    /** Som discreto a cada ponto. */
    val pointSoundEnabled: Boolean = true,
    val soundVolume: Float = 0.8f,
    val vibrationEnabled: Boolean = true,
    val debugMode: Boolean = false,
    // Últimas regras usadas na tela inicial.
    val lastSport: Sport = Sport.BEACH_TENNIS,
    val pickleballPoints: Int = 21,
    val pickleballBestOf: Int = 3,
    val pickleballSideSwitch: Boolean = true,
    val beachDeuceMode: DeuceMode = DeuceMode.ADVANTAGE,
    /** Set único é o padrão no beach tennis. */
    val beachBestOf: Int = 1,
    val smartThings: SmartThingsConfig = SmartThingsConfig(),
) {
    val names: TeamPair<String> get() = TeamPair(team1Name, team2Name)
    fun name(team: Team) = names[team]
    fun color(team: Team): Long = if (team == Team.ONE) team1Color else team2Color
    fun withColor(team: Team, argb: Long) = if (team == Team.ONE) copy(team1Color = argb) else copy(team2Color = argb)

    /** Times na ordem em que aparecem na tela (esquerda, direita). */
    val displayOrder: List<Team> get() = if (sidesInverted) listOf(Team.TWO, Team.ONE) else listOf(Team.ONE, Team.TWO)

    fun rulesFor(sport: Sport): MatchRules = when (sport) {
        Sport.PICKLEBALL -> PickleballRules(pickleballPoints, pickleballBestOf, pickleballSideSwitch)
        Sport.BEACH_TENNIS -> BeachTennisRules(beachDeuceMode, beachBestOf)
    }

    fun withName(team: Team, name: String): AppSettings {
        val clean = name.trim().ifEmpty { if (team == Team.ONE) DEFAULT_TEAM1 else DEFAULT_TEAM2 }.take(30)
        return if (team == Team.ONE) copy(team1Name = clean) else copy(team2Name = clean)
    }

    companion object {
        const val DEFAULT_TEAM1 = "Time 1"
        const val DEFAULT_TEAM2 = "Time 2"
    }
}
