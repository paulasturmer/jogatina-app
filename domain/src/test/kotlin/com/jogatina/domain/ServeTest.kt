package com.jogatina.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ServeTest {

    private fun bt(m: Match) = m.state as BeachTennisState

    @Test
    fun `sem escolha inicial o saque fica indefinido`() {
        val m = Match(BeachTennisRules())
        m.winGame(ONE)
        assertNull(m.state.server)
    }

    @Test
    fun `beach tennis alterna o saque a cada game`() {
        val m = Match(BeachTennisRules(), firstServer = TWO)
        assertEquals(TWO, m.state.server)
        m.reach(3, 2) // pontos dentro do game não mudam o saque
        assertEquals(TWO, m.state.server)
        m.addPoint(ONE) // game Time 1
        assertEquals(ONE, m.state.server)
        m.winGame(TWO)
        assertEquals(TWO, m.state.server)
    }

    @Test
    fun `tie-break saca 1 ponto e depois alterna a cada 2`() {
        val m = Match(BeachTennisRules(), firstServer = ONE)
        repeat(6) { m.winGame(ONE); m.winGame(TWO) } // 12 games: 6-6
        assertEquals(true, bt(m).isTiebreak)
        // Depois de 12 games alternados, volta a sacar quem começou.
        assertEquals(ONE, m.state.server)
        val expected = listOf(TWO, TWO, ONE, ONE, TWO, TWO, ONE) // servidores dos pontos 2..8
        expected.forEach { s ->
            m.addPoint(ONE.takeIf { m.state.pointLabel(ONE).toInt() < 5 } ?: TWO)
            assertEquals(s, m.state.server)
        }
    }

    @Test
    fun `depois do tie-break quem comecou sacando recebe o primeiro game`() {
        val m = Match(BeachTennisRules(), firstServer = ONE)
        repeat(6) { m.winGame(ONE); m.winGame(TWO) }
        m.repeat(TWO, 7) // tie-break 0-7
        assertEquals(1, m.state.completedSets.size)
        assertEquals(TWO, m.state.server)
    }

    @Test
    fun `set normal continua a alternancia`() {
        val m = Match(BeachTennisRules(), firstServer = ONE)
        repeat(6) { m.winGame(ONE) } // 6 games: ONE,TWO,ONE,TWO,ONE,TWO sacaram
        assertEquals(1, m.state.completedSets.size)
        assertEquals(ONE, m.state.server)
    }

    @Test
    fun `pickleball rally scoring saca quem venceu o rally`() {
        val m = Match(PickleballRules(11), firstServer = ONE)
        assertEquals(ONE, m.state.server)
        m.addPoint(TWO)
        assertEquals(TWO, m.state.server)
        m.addPoint(TWO)
        assertEquals(TWO, m.state.server)
        m.addPoint(ONE)
        assertEquals(ONE, m.state.server)
    }

    @Test
    fun `pickleball proximo set comeca com o outro time sacando`() {
        val m = Match(PickleballRules(11), firstServer = ONE)
        m.repeat(TWO, 11)
        assertEquals(TWO, m.state.server)
        m.repeat(ONE, 11)
        assertEquals(ONE, m.state.server)
    }

    @Test
    fun `corrigir o saque inicial recalcula e desfazer mantem coerencia`() {
        val m = Match(BeachTennisRules())
        m.winGame(ONE); m.addPoint(TWO)
        m.setFirstServer(TWO)
        assertEquals(ONE, m.state.server) // TWO sacou o 1º game, ONE saca o 2º
        m.undoLast(); m.undoLast(); m.undoLast(); m.undoLast(); m.undoLast()
        assertEquals(TWO, m.state.server)
        m.reset()
        assertNull(m.state.server)
    }

    @Test
    fun `restaurar com saque salvo reproduz o estado`() {
        val m = Match(BeachTennisRules(), firstServer = TWO)
        m.winGame(ONE); m.reach(2, 1)
        assertEquals(m.state, Match(m.rules, m.points, m.firstServer).state)
    }

    @Test
    fun `fala so os numeros comecando por quem saca`() {
        val m = Match(BeachTennisRules(), firstServer = TWO)
        m.addPoint(ONE) // Time 1 15, Time 2 0 — Time 2 saca
        assertEquals("zero, 15.", ScoreAnnouncer.score(m.state, NAMES))
        m.addPoint(TWO); m.addPoint(TWO)
        assertEquals("30, 15.", ScoreAnnouncer.score(m.state, NAMES))

        val p = Match(PickleballRules(), firstServer = ONE)
        p.addPoint(ONE); p.addPoint(ONE); p.addPoint(TWO) // 2-1, Time 2 venceu o último rally e saca
        assertEquals("1, 2.", ScoreAnnouncer.score(p.state, NAMES))
    }
}
