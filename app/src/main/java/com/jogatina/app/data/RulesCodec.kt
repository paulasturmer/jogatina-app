package com.jogatina.app.data

import com.jogatina.domain.BeachTennisRules
import com.jogatina.domain.DeuceMode
import com.jogatina.domain.MatchRules
import com.jogatina.domain.PickleballRules
import com.jogatina.domain.Team

/** Serialização compacta das regras e da lista de pontos (sem dependências externas). */
object RulesCodec {
    fun encodeRules(rules: MatchRules): String = when (rules) {
        is PickleballRules -> "PICKLEBALL;${rules.pointsPerSet};${rules.bestOf};${if (rules.sideSwitchWarning) 1 else 0}"
        is BeachTennisRules -> "BEACH_TENNIS;${rules.deuceMode.name};${rules.bestOf};${rules.gamesPerSet};${rules.tiebreakPoints}"
    }

    fun decodeRules(text: String): MatchRules? = runCatching {
        val p = text.split(';')
        when (p[0]) {
            "PICKLEBALL" -> PickleballRules(p[1].toInt(), p[2].toInt(), p[3] == "1")
            "BEACH_TENNIS" -> BeachTennisRules(DeuceMode.valueOf(p[1]), p[2].toInt(), p[3].toInt(), p[4].toInt())
            else -> null
        }
    }.getOrNull()

    fun encodePoints(points: List<Team>): String = points.joinToString("") { it.number.toString() }

    fun decodePoints(text: String): List<Team> = text.mapNotNull {
        when (it) {
            '1' -> Team.ONE
            '2' -> Team.TWO
            else -> null
        }
    }
}
