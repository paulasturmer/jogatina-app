package com.jogatina.domain

val ONE = Team.ONE
val TWO = Team.TWO
val NAMES = TeamPair("Time 1", "Time 2")

/** Marca [n] pontos seguidos para [team] e devolve todos os eventos. */
fun Match.repeat(team: Team, n: Int): List<ScoreEvent> = (1..n).flatMap { addPoint(team) }

/** Alterna pontos até chegar em a x b (o time com mais pontos completa no final). */
fun Match.reach(a: Int, b: Int): List<ScoreEvent> {
    val events = mutableListOf<ScoreEvent>()
    val common = minOf(a, b)
    repeat(common) { events += addPoint(ONE); events += addPoint(TWO) }
    events += repeat(ONE, a - common)
    events += repeat(TWO, b - common)
    return events
}

/** Beach tennis: vence um game de zero para [team]. */
fun Match.winGame(team: Team): List<ScoreEvent> = repeat(team, 4)
