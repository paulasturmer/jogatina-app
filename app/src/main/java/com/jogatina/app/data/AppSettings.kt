package com.jogatina.app.data

import com.jogatina.domain.BeachTennisRules
import com.jogatina.domain.DeuceMode
import com.jogatina.domain.MatchRules
import com.jogatina.domain.PickleballRules
import com.jogatina.domain.Sport
import com.jogatina.domain.Team
import com.jogatina.domain.TeamPair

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
    val lastSport: Sport = Sport.PICKLEBALL,
    val pickleballPoints: Int = 21,
    val pickleballBestOf: Int = 3,
    val pickleballSideSwitch: Boolean = true,
    val beachDeuceMode: DeuceMode = DeuceMode.ADVANTAGE,
    val beachBestOf: Int = 3,
    val smartThings: SmartThingsConfig = SmartThingsConfig(),
) {
    val names: TeamPair<String> get() = TeamPair(team1Name, team2Name)
    fun name(team: Team) = names[team]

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
