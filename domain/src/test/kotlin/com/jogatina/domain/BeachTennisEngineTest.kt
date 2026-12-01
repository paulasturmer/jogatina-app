package com.jogatina.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BeachTennisEngineTest {

    private fun match(mode: DeuceMode = DeuceMode.ADVANTAGE, bestOf: Int = 3) =
        Match(BeachTennisRules(mode, bestOf))

    private fun labels(m: Match) = m.state.pointLabel(ONE) to m.state.pointLabel(TWO)
    private fun bt(m: Match) = m.state as BeachTennisState

    @Test
    fun `sequencia 0 15 30 40 game`() {
        val m = match()
        assertEquals("0" to "0", labels(m))
        m.addPoint(ONE); assertEquals("15" to "0", labels(m))
        m.addPoint(ONE); assertEquals("30" to "0", labels(m))
        m.addPoint(ONE); assertEquals("40" to "0", labels(m))
        val events = m.addPoint(ONE)
        assertEquals(TeamPair(1, 0), events.filterIsInstance<ScoreEvent.GameWon>().single().games)
        assertEquals("0" to "0", labels(m))
    }

    @Test
    fun `deuce com vantagem`() {
        val m = match()
        m.reach(3, 3)
        assertTrue(bt(m).isDeuce)
        assertEquals("Iguais", m.state.statusLabel)
        m.addPoint(ONE)
        assertEquals("AD" to "40", labels(m))
        assertEquals(ONE, bt(m).advantage)
        m.addPoint(TWO) // volta para iguais
        assertTrue(bt(m).isDeuce)
        assertEquals(TeamPair(0, 0), m.state.games)
        m.addPoint(TWO)
        assertEquals("40" to "AD", labels(m))
        val events = m.addPoint(TWO)
        assertTrue(events.any { it is ScoreEvent.GameWon })
        assertEquals(TeamPair(0, 1), m.state.games)
    }

    @Test
    fun `ponto de ouro decide em 40-40`() {
        val m = match(DeuceMode.GOLDEN_POINT)
        m.reach(3, 3)
        assertEquals("Ponto de ouro", m.state.statusLabel)
        val events = m.addPoint(TWO)
        assertTrue(events.any { it is ScoreEvent.GameWon })
        assertEquals(TeamPair(0, 1), m.state.games)
    }

    @Test
    fun `set 6-4 termina e 6-5 nao`() {
        val m = match()
        repeat(4) { m.winGame(ONE); m.winGame(TWO) } // 4-4
        m.winGame(ONE) // 5-4
        val events = m.winGame(ONE) // 6-4
        assertEquals(SetScore(6, 4), events.filterIsInstance<ScoreEvent.SetWon>().single().score)

        val m2 = match()
        repeat(5) { m2.winGame(ONE); m2.winGame(TWO) } // 5-5
        m2.winGame(ONE) // 6-5
        assertTrue(m2.state.completedSets.isEmpty())
        m2.winGame(ONE) // 7-5
        assertEquals(SetScore(7, 5), m2.state.completedSets.single())
    }

    @Test
    fun `tie-break em 6-6 ate 7 com diferenca de 2`() {
        val m = match()
        repeat(5) { m.winGame(ONE); m.winGame(TWO) }
        m.winGame(ONE)
        val events = m.winGame(TWO) // 6-6
        assertTrue(events.any { it is ScoreEvent.TiebreakStarted })
        assertTrue(bt(m).isTiebreak)
        assertEquals("Tie-break", m.state.statusLabel)

        m.reach(6, 6)
        assertEquals("6" to "6", labels(m))
        m.addPoint(ONE) // 7-6: ainda não
        assertTrue(m.state.completedSets.isEmpty())
        m.addPoint(TWO) // 7-7
        m.addPoint(TWO) // 7-8
        val end = m.addPoint(TWO) // 7-9
        val set = end.filterIsInstance<ScoreEvent.SetWon>().single()
        assertEquals(TWO, set.team)
        assertEquals(SetScore(6, 7, tiebreak = TeamPair(7, 9)), set.score)
        assertTrue(!bt(m).isTiebreak)
        assertEquals(TeamPair(0, 0), m.state.games)
    }

    @Test
    fun `tie-break 7-0 termina`() {
        val m = match()
        repeat(6) { m.winGame(ONE); m.winGame(TWO) }
        m.repeat(ONE, 6)
        assertTrue(m.state.completedSets.isEmpty())
        m.addPoint(ONE)
        assertEquals(SetScore(7, 6, TeamPair(7, 0)), m.state.completedSets.single())
    }

    @Test
    fun `fim de partida melhor de 3`() {
        val m = match()
        repeat(6) { m.winGame(ONE) }
        repeat(6) { m.winGame(TWO) }
        repeat(5) { m.winGame(TWO) }
        assertNull(m.state.winner)
        val events = m.winGame(TWO)
        val won = events.filterIsInstance<ScoreEvent.MatchWon>().single()
        assertEquals(TWO, won.team)
        assertEquals(TeamPair(1, 2), won.setsWon)
        assertTrue(m.addPoint(ONE).isEmpty())
    }

    @Test
    fun `melhor de 1`() {
        val m = match(bestOf = 1)
        repeat(6) { m.winGame(ONE) }
        assertEquals(ONE, m.state.winner)
    }

    @Test
    fun `desfazer sai do tie-break`() {
        val m = match()
        repeat(6) { m.winGame(ONE); m.winGame(TWO) }
        assertTrue(bt(m).isTiebreak)
        m.undoLast()
        assertTrue(!bt(m).isTiebreak)
        assertEquals(TeamPair(6, 5), m.state.games)
        assertEquals("0" to "40", labels(m))
    }
}
