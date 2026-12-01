package com.jogatina.domain

enum class DeuceMode(val displayName: String) {
    /** 40-40 exige vantagem (dois pontos seguidos). */
    ADVANTAGE("Vantagem"),
    /** Em 40-40, o próximo ponto decide o game. */
    GOLDEN_POINT("Ponto de ouro"),
}

/**
 * Beach tennis: pontos 0/15/30/40/game, set até [gamesPerSet] games com diferença de 2
 * e tie-break em [gamesPerSet]-[gamesPerSet] até [tiebreakPoints] (diferença de 2).
 */
data class BeachTennisRules(
    val deuceMode: DeuceMode = DeuceMode.ADVANTAGE,
    override val bestOf: Int = 3,
    val gamesPerSet: Int = 6,
    val tiebreakPoints: Int = 7,
) : MatchRules {
    init {
        require(bestOf >= 1 && bestOf % 2 == 1) { "bestOf deve ser ímpar" }
        require(gamesPerSet >= 1 && tiebreakPoints >= 2)
    }

    override val sport: Sport get() = Sport.BEACH_TENNIS

    companion object {
        val BEST_OF_OPTIONS = listOf(1, 3, 5)
    }
}

data class BeachTennisState(
    val rules: BeachTennisRules,
    /** Pontos brutos do game (0,1,2,3,4...) ou do tie-break. */
    val points: TeamPair<Int> = TeamPair.of(0),
    override val games: TeamPair<Int> = TeamPair.of(0),
    override val setsWon: TeamPair<Int> = TeamPair.of(0),
    override val completedSets: List<SetScore> = emptyList(),
    override val winner: Team? = null,
    val isTiebreak: Boolean = false,
    /** Saque alterna a cada game; no tie-break, 1 ponto e depois a cada 2. */
    override val server: Team? = null,
    /** Quem sacou o primeiro ponto do tie-break (recebe o primeiro game do set seguinte). */
    val tiebreakFirstServer: Team? = null,
) : ScoreState {

    val isDeuce: Boolean get() = !isTiebreak && points.one >= 3 && points.one == points.two
    val advantage: Team?
        get() = if (isTiebreak || points.one < 3 || points.two < 3 || points.one == points.two) null
        else if (points.one > points.two) Team.ONE else Team.TWO

    override fun pointLabel(team: Team): String {
        if (isTiebreak) return points[team].toString()
        val mine = points[team]
        val theirs = points[team.other]
        if (mine >= 3 && theirs >= 3) return if (mine > theirs) "AD" else "40"
        return LABELS[mine.coerceAtMost(3)]
    }

    override val statusLabel: String?
        get() = when {
            isFinished -> null
            isTiebreak -> "Tie-break"
            isDeuce -> if (rules.deuceMode == DeuceMode.GOLDEN_POINT) "Ponto de ouro" else "Iguais"
            advantage != null -> "Vantagem"
            else -> null
        }

    companion object {
        val LABELS = listOf("0", "15", "30", "40")
    }
}

class BeachTennisEngine(override val rules: BeachTennisRules) : ScoringEngine {
    override fun initialState(firstServer: Team?): ScoreState = BeachTennisState(rules, server = firstServer)

    override fun addPoint(state: ScoreState, team: Team): Transition {
        val s = state as BeachTennisState
        if (s.isFinished) return Transition(s, emptyList())
        val events = mutableListOf<ScoreEvent>(ScoreEvent.PointWon(team))
        val points = s.points.increment(team)
        val lead = points[team] - points[team.other]

        if (s.isTiebreak) {
            if (points[team] >= rules.tiebreakPoints && lead >= 2) {
                val games = s.games.increment(team)
                events += ScoreEvent.GameWon(team, games)
                // Quem começou sacando o tie-break recebe o primeiro game do próximo set.
                return finishSet(s, team, SetScore(games.one, games.two, tiebreak = points), events, s.tiebreakFirstServer?.other)
            }
            val next = s.tiebreakFirstServer?.let { tiebreakServer(it, points.one + points.two) }
            return Transition(s.copy(points = points, server = next), events)
        }

        val gameWon = points[team] >= 4 && (lead >= 2 || rules.deuceMode == DeuceMode.GOLDEN_POINT)
        if (!gameWon) return Transition(s.copy(points = points), events)

        val games = s.games.increment(team)
        events += ScoreEvent.GameWon(team, games)
        val nextServer = s.server?.other
        val gameLead = games[team] - games[team.other]
        if (games[team] >= rules.gamesPerSet && gameLead >= 2) {
            return finishSet(s, team, SetScore(games.one, games.two), events, nextServer)
        }
        val tiebreak = games.one == rules.gamesPerSet && games.two == rules.gamesPerSet
        if (tiebreak) events += ScoreEvent.TiebreakStarted(s.currentSetNumber)
        return Transition(
            s.copy(
                points = TeamPair.of(0), games = games, isTiebreak = tiebreak, server = nextServer,
                tiebreakFirstServer = if (tiebreak) nextServer else null,
            ),
            events,
        )
    }

    /** Saque no tie-break: o primeiro ponto é de [first]; depois alterna a cada 2 pontos. */
    private fun tiebreakServer(first: Team, pointsPlayed: Int): Team =
        if (((pointsPlayed + 1) / 2) % 2 == 0) first else first.other

    private fun finishSet(
        s: BeachTennisState,
        team: Team,
        setScore: SetScore,
        events: MutableList<ScoreEvent>,
        nextServer: Team?,
    ): Transition {
        val setsWon = s.setsWon.increment(team)
        val completed = s.completedSets + setScore
        events += ScoreEvent.SetWon(team, setScore, setsWon, completed.size)
        val winner = if (setsWon[team] >= rules.setsToWin) team else null
        if (winner != null) events += ScoreEvent.MatchWon(winner, setsWon, completed)
        return Transition(
            BeachTennisState(rules, TeamPair.of(0), TeamPair.of(0), setsWon, completed, winner, false, nextServer, null),
            events,
        )
    }
}
