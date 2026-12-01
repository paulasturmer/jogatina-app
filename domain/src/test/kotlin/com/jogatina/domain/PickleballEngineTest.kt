package com.jogatina.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PickleballEngineTest {

    private fun match(points: Int = 21, bestOf: Int = 3, sideSwitch: Boolean = true) =
        Match(PickleballRules(points, bestOf, sideSwitch))

    @Test
    fun `todo rally gera ponto para quem venceu`() {
        val m = match()
        m.addPoint(ONE); m.addPoint(TWO); m.addPoint(TWO)
        assertEquals("1", m.state.pointLabel(ONE))
        assertEquals("2", m.state.pointLabel(TWO))
        assertNull(m.state.games)
    }

    @Test
    fun `21-19 encerra o set`() {
        val m = match()
        val events = m.reach(21, 19)
        val set = events.filterIsInstance<ScoreEvent.SetWon>().single()
        assertEquals(ONE, set.team)
        assertEquals(SetScore(21, 19), set.score)
        assertEquals(TeamPair(1, 0), m.state.setsWon)
        assertEquals("0", m.state.pointLabel(ONE))
    }

    @Test
    fun `21-20 nao encerra o set`() {
        val m = match()
        val events = m.reach(21, 20)
        assertTrue(events.none { it is ScoreEvent.SetWon })
        assertEquals("21", m.state.pointLabel(ONE))
        assertEquals("20", m.state.pointLabel(TWO))
        assertEquals(TeamPair(0, 0), m.state.setsWon)
    }

    @Test
    fun `23-21 encerra o set sem limite maximo`() {
        val m = match()
        m.reach(22, 21)
        assertEquals(0, m.state.completedSets.size)
        val events = m.addPoint(ONE)
        assertEquals(SetScore(23, 21), events.filterIsInstance<ScoreEvent.SetWon>().single().score)
    }

    @Test
    fun `alvo configuravel de 11 pontos`() {
        val m = match(points = 11)
        m.reach(10, 10)
        m.addPoint(TWO)
        assertTrue(m.state.completedSets.isEmpty())
        m.addPoint(TWO)
        assertEquals(SetScore(10, 12), m.state.completedSets.single())
    }

    @Test
    fun `melhor de 3 termina com 2 sets`() {
        val m = match(points = 11)
        m.repeat(ONE, 11)
        m.repeat(TWO, 11)
        assertNull(m.state.winner)
        val events = m.repeat(ONE, 11)
        assertEquals(ONE, m.state.winner)
        val won = events.filterIsInstance<ScoreEvent.MatchWon>().single()
        assertEquals(TeamPair(2, 1), won.setsWon)
        // Pontos depois do fim são ignorados.
        assertTrue(m.addPoint(TWO).isEmpty())
        assertEquals(TeamPair(2, 1), m.state.setsWon)
    }

    @Test
    fun `melhor de 1 e melhor de 5`() {
        val m1 = match(points = 11, bestOf = 1)
        m1.repeat(TWO, 11)
        assertEquals(TWO, m1.state.winner)

        val m5 = match(points = 11, bestOf = 5)
        repeat(2) { m5.repeat(ONE, 11) }
        repeat(2) { m5.repeat(TWO, 11) }
        assertNull(m5.state.winner)
        m5.repeat(TWO, 11)
        assertEquals(TWO, m5.state.winner)
        assertEquals(5, m5.state.completedSets.size)
    }

    @Test
    fun `aviso de troca de lado so no set decisivo ao chegar na metade`() {
        val m = match(points = 21)
        // Set 1: ninguém recebe aviso.
        val set1 = m.repeat(ONE, 21)
        assertTrue(set1.none { it is ScoreEvent.SideSwitch })
        m.repeat(TWO, 21)
        // Set 3 é decisivo: aviso aos 11 pontos, uma vez só.
        val before = m.repeat(TWO, 10)
        assertTrue(before.none { it is ScoreEvent.SideSwitch })
        val at11 = m.addPoint(TWO)
        assertEquals(1, at11.count { it is ScoreEvent.SideSwitch })
        val after = m.reach(0, 0) + m.repeat(ONE, 11)
        assertTrue(after.none { it is ScoreEvent.SideSwitch })
    }

    @Test
    fun `aviso de troca de lado desligado`() {
        val m = match(points = 11, bestOf = 1, sideSwitch = false)
        assertTrue(m.repeat(ONE, 10).none { it is ScoreEvent.SideSwitch })
    }

    @Test
    fun `metade do alvo para 11 e 15`() {
        assertEquals(6, PickleballRules(11).sideSwitchAt)
        assertEquals(8, PickleballRules(15).sideSwitchAt)
        assertEquals(11, PickleballRules(21).sideSwitchAt)
        val m = match(points = 15, bestOf = 1)
        val events = m.repeat(ONE, 8)
        assertEquals(1, events.count { it is ScoreEvent.SideSwitch })
    }

    @Test
    fun `desfazer volta o fim de set`() {
        val m = match()
        m.reach(21, 19)
        assertTrue(m.undoLast())
        assertEquals("20", m.state.pointLabel(ONE))
        assertEquals("19", m.state.pointLabel(TWO))
        assertEquals(TeamPair(0, 0), m.state.setsWon)
        assertFalse(m.state.isFinished)
    }
}
