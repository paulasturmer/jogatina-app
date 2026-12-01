package com.jogatina.domain

/**
 * Pickleball com rally scoring: todo rally vale ponto, sem controle de saque.
 * Set até [pointsPerSet] com diferença mínima de 2 e sem teto.
 */
data class PickleballRules(
    val pointsPerSet: Int = 21,
    override val bestOf: Int = 3,
    /** Avisar troca de lado no set decisivo ao chegar à metade do alvo. */
    val sideSwitchWarning: Boolean = true,
) : MatchRules {
    init {
        require(pointsPerSet >= 2) { "pointsPerSet inválido" }
        require(bestOf >= 1 && bestOf % 2 == 1) { "bestOf deve ser ímpar" }
    }

    override val sport: Sport get() = Sport.PICKLEBALL

    /** Pontuação que dispara o aviso de troca de lado (11 para 21, 8 para 15, 6 para 11). */
    val sideSwitchAt: Int get() = (pointsPerSet + 1) / 2

    companion object {
        val POINT_OPTIONS = listOf(11, 15, 21)
        val BEST_OF_OPTIONS = listOf(1, 3, 5)
    }
}

data class PickleballState(
    val rules: PickleballRules,
    val points: TeamPair<Int> = TeamPair.of(0),
    override val setsWon: TeamPair<Int> = TeamPair.of(0),
    override val completedSets: List<SetScore> = emptyList(),
    override val winner: Team? = null,
    val sideSwitchAnnounced: Boolean = false,
) : ScoreState {
    val isDecidingSet: Boolean
        get() = setsWon.one == rules.setsToWin - 1 && setsWon.two == rules.setsToWin - 1

    override fun pointLabel(team: Team): String = points[team].toString()
    override val games: TeamPair<Int>? get() = null
    override val statusLabel: String?
        get() = when {
            isFinished -> null
            isDecidingSet && rules.bestOf > 1 -> "Set decisivo"
            else -> null
        }
}

class PickleballEngine(override val rules: PickleballRules) : ScoringEngine {
    override fun initialState(): ScoreState = PickleballState(rules)

    override fun addPoint(state: ScoreState, team: Team): Transition {
        val s = state as PickleballState
        if (s.isFinished) return Transition(s, emptyList())

        val events = mutableListOf<ScoreEvent>(ScoreEvent.PointWon(team))
        val points = s.points.increment(team)
        val lead = points[team] - points[team.other]

        if (points[team] >= rules.pointsPerSet && lead >= 2) {
            val setScore = SetScore(points.one, points.two)
            val setsWon = s.setsWon.increment(team)
            val completed = s.completedSets + setScore
            events += ScoreEvent.SetWon(team, setScore, setsWon, completed.size)
            val winner = if (setsWon[team] >= rules.setsToWin) team else null
            if (winner != null) events += ScoreEvent.MatchWon(winner, setsWon, completed)
            return Transition(
                PickleballState(rules, TeamPair.of(0), setsWon, completed, winner, sideSwitchAnnounced = false),
                events,
            )
        }

        var announced = s.sideSwitchAnnounced
        if (rules.sideSwitchWarning && s.isDecidingSet && !announced && points[team] == rules.sideSwitchAt) {
            announced = true
            events += ScoreEvent.SideSwitch(s.currentSetNumber)
        }
        return Transition(s.copy(points = points, sideSwitchAnnounced = announced), events)
    }
}
