package com.jogatina.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MatchAndSessionTest {

    @Test
    fun `pilha de desfazer ilimitada volta ao inicio`() {
        val m = Match(PickleballRules(11))
        m.reach(11, 9) // set 1
        m.reach(5, 7)
        val total = m.points.size
        repeat(total) { assertTrue(m.undoLast()) }
        assertFalse(m.undoLast())
        assertEquals(TeamPair(0, 0), m.state.setsWon)
        assertEquals("0", m.state.pointLabel(ONE))
    }

    @Test
    fun `desfazer ultimo ponto de um time especifico`() {
        val m = Match(PickleballRules())
        m.addPoint(ONE); m.addPoint(ONE); m.addPoint(TWO)
        assertTrue(m.undoLastOf(ONE))
        assertEquals("1", m.state.pointLabel(ONE))
        assertEquals("1", m.state.pointLabel(TWO))
        assertEquals(listOf(ONE, TWO), m.points)
        assertTrue(m.undoLastOf(ONE))
        assertFalse(m.undoLastOf(ONE))
    }

    @Test
    fun `desfazer apos fim de partida reabre a partida`() {
        val m = Match(PickleballRules(11, bestOf = 1))
        m.repeat(ONE, 11)
        assertEquals(ONE, m.state.winner)
        m.undoLast()
        assertNull(m.state.winner)
        assertEquals("10", m.state.pointLabel(ONE))
    }

    @Test
    fun `reconstroi estado a partir da lista de pontos salva`() {
        val m = Match(BeachTennisRules(DeuceMode.GOLDEN_POINT))
        m.reach(3, 3); m.addPoint(TWO); m.winGame(ONE); m.addPoint(TWO)
        val restored = Match(m.rules, m.points)
        assertEquals(m.state, restored.state)
    }

    private fun countSetSounds(results: List<CommandResult>) =
        results.sumOf { r -> r.feedback.count { it == Feedback.SetEndSound } }

    @Test
    fun `evento set concluido dispara exatamente uma vez por set concluido`() {
        val session = GameSession(Match(PickleballRules(11, bestOf = 5)))
        val point = { t: Team -> session.handle(GameCommand.AddPoint(t), NAMES) }

        // 10 pontos: nenhum set.
        val first = (1..10).map { point(ONE) }
        assertEquals(0, countSetSounds(first))
        assertEquals(0, first.sumOf { r -> r.events.count { it is ScoreEvent.SetWon } })

        // Ponto final do set: exatamente um.
        val fin = point(ONE)
        assertEquals(1, countSetSounds(listOf(fin)))
        assertEquals(1, fin.events.count { it is ScoreEvent.SetWon })

        // Desfazer não toca som.
        val undo = session.handle(GameCommand.UndoLast, NAMES)
        assertTrue(undo.changed)
        assertEquals(0, countSetSounds(listOf(undo)))
        assertTrue(undo.events.isEmpty())

        // Marcar de novo o ponto final: toca de novo, uma vez.
        val again = point(ONE)
        assertEquals(1, countSetSounds(listOf(again)))

        // Desfazer pelo "segurar" da tag também não toca, e refazer toca de novo.
        assertEquals(0, countSetSounds(listOf(session.handle(GameCommand.UndoLastOf(ONE), NAMES))))
        assertEquals(1, countSetSounds(listOf(point(ONE))))

        // Mais um set completo: um único evento novo.
        val set2 = (1..11).map { point(TWO) }
        assertEquals(1, countSetSounds(set2))
    }

    @Test
    fun `som discreto a cada ponto, nunca ao desfazer, e trocado pelo som do set no ponto final`() {
        val session = GameSession(Match(PickleballRules(11, bestOf = 3)))
        val points = (1..10).map { session.handle(GameCommand.AddPoint(ONE), NAMES) }
        points.forEach { assertEquals(1, it.feedback.count { f -> f == Feedback.PointSound }) }
        val undo = session.handle(GameCommand.UndoLast, NAMES)
        assertEquals(0, undo.feedback.count { it == Feedback.PointSound })
        session.handle(GameCommand.AddPoint(ONE), NAMES) // 10-0 de novo
        val setPoint = session.handle(GameCommand.AddPoint(ONE), NAMES)
        assertEquals(0, setPoint.feedback.count { it == Feedback.PointSound })
        assertEquals(1, setPoint.feedback.count { it == Feedback.SetEndSound })
    }

    @Test
    fun `fim de partida toca som de partida e nao de set`() {
        val session = GameSession(Match(PickleballRules(11, bestOf = 1)))
        val results = (1..11).map { session.handle(GameCommand.AddPoint(TWO), NAMES) }
        val all = results.flatMap { it.feedback }
        assertEquals(1, all.count { it == Feedback.MatchEndSound })
        assertEquals(0, all.count { it == Feedback.SetEndSound })
    }

    @Test
    fun `fala o resultado do set`() {
        val session = GameSession(Match(PickleballRules(21)))
        val m = session.match
        m.reach(20, 18)
        val result = session.handle(GameCommand.AddPoint(ONE), NAMES)
        val speak = result.feedback.filterIsInstance<Feedback.Speak>().single()
        assertEquals("Set para Time 1, 21 a 18. Sets: 1 a 0.", speak.text)
        // A fala vem depois do som.
        assertTrue(result.feedback.indexOf(Feedback.SetEndSound) < result.feedback.indexOf(speak))
    }

    @Test
    fun `fala usa nomes personalizados`() {
        val session = GameSession(Match(BeachTennisRules()))
        session.match.reach(3, 3)
        val r = session.handle(GameCommand.AddPoint(TWO), TeamPair("Ana e Bia", "Caio e Davi"))
        assertEquals("Vantagem Caio e Davi.", r.feedback.filterIsInstance<Feedback.Speak>().single().text)
    }

    @Test
    fun `comando de ponto apos fim de partida nao muda nada`() {
        val session = GameSession(Match(PickleballRules(11, bestOf = 1)))
        repeat(11) { session.handle(GameCommand.AddPoint(ONE), NAMES) }
        val r = session.handle(GameCommand.AddPoint(TWO), NAMES)
        assertFalse(r.changed)
        assertTrue(r.feedback.isEmpty())
    }
}
