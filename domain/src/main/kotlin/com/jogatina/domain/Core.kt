package com.jogatina.domain

/** Os dois lados de uma partida. Time 1 é sempre controlado pela Tag 1 e Time 2 pela Tag 2. */
enum class Team {
    ONE, TWO;

    val other: Team get() = if (this == ONE) TWO else ONE
    val number: Int get() = ordinal + 1
}

/** Par de valores, um por time. */
data class TeamPair<T>(val one: T, val two: T) {
    operator fun get(team: Team): T = if (team == Team.ONE) one else two
    fun with(team: Team, value: T): TeamPair<T> = if (team == Team.ONE) copy(one = value) else copy(two = value)

    companion object {
        fun <T> of(value: T) = TeamPair(value, value)
    }
}

fun TeamPair<Int>.increment(team: Team): TeamPair<Int> = with(team, this[team] + 1)

/** Resultado de um set já concluído. [tiebreak] preenchido quando o set foi decidido em tie-break. */
data class SetScore(val one: Int, val two: Int, val tiebreak: TeamPair<Int>? = null) {
    operator fun get(team: Team): Int = if (team == Team.ONE) one else two
    val winner: Team get() = if (one > two) Team.ONE else Team.TWO
}

enum class Sport(val displayName: String) {
    BEACH_TENNIS("Beach tennis"),
    PICKLEBALL("Pickleball"),
}

/** Regras configuráveis de uma partida. Cada esporte tem a sua implementação. */
sealed interface MatchRules {
    val sport: Sport
    /** Número máximo de sets (1, 3 ou 5). */
    val bestOf: Int
    val setsToWin: Int get() = bestOf / 2 + 1
}

/** Estado imutável do placar. Implementado por cada esporte. */
interface ScoreState {
    val setsWon: TeamPair<Int>
    val completedSets: List<SetScore>
    val winner: Team?
    val isFinished: Boolean get() = winner != null
    val currentSetNumber: Int get() = completedSets.size + 1

    /** Texto dos pontos do game/set atual (ex.: "15", "40", "AD", "21"). */
    fun pointLabel(team: Team): String

    /** Games no set atual, ou null para esportes sem games. */
    val games: TeamPair<Int>?

    /** Situação especial (ex.: "Tie-break", "Iguais", "Set decisivo"), ou null. */
    val statusLabel: String?

    /** Time que saca o próximo ponto, ou null se o saque inicial ainda não foi escolhido. */
    val server: Team?
}

/** Eventos produzidos ao marcar um ponto. Desfazer nunca produz eventos. */
sealed interface ScoreEvent {
    data class PointWon(val team: Team) : ScoreEvent
    data class GameWon(val team: Team, val games: TeamPair<Int>) : ScoreEvent
    data class TiebreakStarted(val setNumber: Int) : ScoreEvent
    data class SetWon(val team: Team, val score: SetScore, val setsWon: TeamPair<Int>, val setNumber: Int) : ScoreEvent
    data class MatchWon(val team: Team, val setsWon: TeamPair<Int>, val sets: List<SetScore>) : ScoreEvent
    data class SideSwitch(val setNumber: Int) : ScoreEvent
}

data class Transition(val state: ScoreState, val events: List<ScoreEvent>)

/**
 * Motor de pontuação de um esporte. Funções puras: recebem um estado e devolvem o próximo.
 * Para adicionar um esporte: crie suas [MatchRules], seu [ScoreState] e um [ScoringEngine],
 * e registre-o em [ScoringEngines.forRules].
 */
interface ScoringEngine {
    val rules: MatchRules
    /** Estado inicial. [firstServer] é quem saca primeiro (null = ainda não escolhido). */
    fun initialState(firstServer: Team? = null): ScoreState
    /** Marca um ponto para [team]. Se a partida já terminou, devolve o mesmo estado sem eventos. */
    fun addPoint(state: ScoreState, team: Team): Transition
}

object ScoringEngines {
    fun forRules(rules: MatchRules): ScoringEngine = when (rules) {
        is PickleballRules -> PickleballEngine(rules)
        is BeachTennisRules -> BeachTennisEngine(rules)
    }
}
