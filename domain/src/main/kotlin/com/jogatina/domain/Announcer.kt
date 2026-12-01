package com.jogatina.domain

/** Gera os textos falados (pt-BR) do placar. */
object ScoreAnnouncer {

    /**
     * Placar falado só com os números, na ordem de quem saca e depois de quem recebe
     * (ex.: "15, 30."). Sem saque definido, usa Time 1 e depois Time 2.
     */
    fun score(state: ScoreState, names: TeamPair<String>): String {
        val first = state.server ?: Team.ONE
        val second = first.other
        return when (state) {
            is BeachTennisState -> beachTennisScore(state, names, first, second)
            else -> "${state.pointLabel(first)}, ${state.pointLabel(second)}."
        }
    }

    private fun beachTennisScore(s: BeachTennisState, names: TeamPair<String>, first: Team, second: Team): String {
        if (s.isTiebreak) return "Tie-break. ${s.points[first]}, ${s.points[second]}."
        val adv = s.advantage
        return when {
            s.isDeuce -> if (s.rules.deuceMode == DeuceMode.GOLDEN_POINT) "Quarenta iguais. Ponto de ouro." else "Iguais."
            adv != null -> "Vantagem ${names[adv]}."
            s.points.one == s.points.two -> "${spoken(s.pointLabel(Team.ONE))} iguais."
            else -> "${spoken(s.pointLabel(first))}, ${spoken(s.pointLabel(second))}."
        }
    }

    private fun spoken(label: String) = if (label == "0") "zero" else label

    fun setResult(event: ScoreEvent.SetWon, names: TeamPair<String>): String {
        val w = event.team
        val tb = event.score.tiebreak?.let { " no tie-break" } ?: ""
        return "Set para ${names[w]}, ${event.score[w]} a ${event.score[w.other]}$tb. " +
            "Sets: ${event.setsWon.one} a ${event.setsWon.two}."
    }

    fun matchResult(event: ScoreEvent.MatchWon, names: TeamPair<String>): String {
        val w = event.team
        return "Fim de jogo. Vitória de ${names[w]}, ${event.setsWon[w]} sets a ${event.setsWon[w.other]}."
    }

    /** Texto a falar depois de um ponto, a partir dos eventos gerados. */
    fun afterPoint(state: ScoreState, events: List<ScoreEvent>, names: TeamPair<String>): String {
        val match = events.filterIsInstance<ScoreEvent.MatchWon>().firstOrNull()
        val set = events.filterIsInstance<ScoreEvent.SetWon>().firstOrNull()
        if (set != null) {
            return if (match != null) setResult(set, names) + " " + matchResult(match, names)
            else setResult(set, names)
        }
        val parts = mutableListOf<String>()
        val game = events.filterIsInstance<ScoreEvent.GameWon>().firstOrNull()
        if (game != null) {
            parts += "Game ${names[game.team]}. Games: ${game.games.one} a ${game.games.two}."
            if (events.any { it is ScoreEvent.TiebreakStarted }) parts += "Tie-break."
        } else {
            parts += score(state, names)
        }
        if (events.any { it is ScoreEvent.SideSwitch }) parts += "Trocar de lado."
        return parts.joinToString(" ")
    }

    fun afterUndo(state: ScoreState, names: TeamPair<String>): String = "Ponto desfeito. " + score(state, names)
}
