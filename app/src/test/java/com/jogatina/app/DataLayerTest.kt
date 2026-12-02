package com.jogatina.app

import com.jogatina.app.data.AppSettings
import com.jogatina.app.data.RulesCodec
import com.jogatina.app.data.smartthings.DeviceReading
import com.jogatina.app.data.smartthings.TriggerDetector
import com.jogatina.domain.BeachTennisRules
import com.jogatina.domain.DeuceMode
import com.jogatina.domain.Match
import com.jogatina.domain.PickleballRules
import com.jogatina.domain.TagEvent
import com.jogatina.domain.TagGesture
import com.jogatina.domain.TagId
import com.jogatina.domain.Team
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DataLayerTest {

    @Test
    fun `codec de regras e pontos faz ida e volta`() {
        val rules = listOf(
            PickleballRules(15, 5, false),
            BeachTennisRules(DeuceMode.GOLDEN_POINT, 1),
        )
        rules.forEach { assertEquals(it, RulesCodec.decodeRules(RulesCodec.encodeRules(it))) }
        val points = listOf(Team.ONE, Team.TWO, Team.TWO, Team.ONE)
        assertEquals("1221", RulesCodec.encodePoints(points))
        assertEquals(points, RulesCodec.decodePoints("1221"))
        assertEquals(null, RulesCodec.decodeRules("lixo"))
    }

    @Test
    fun `estado restaurado do armazenamento e identico`() {
        val m = Match(PickleballRules(11))
        repeat(13) { m.addPoint(if (it % 3 == 0) Team.TWO else Team.ONE) }
        val restored = Match(
            RulesCodec.decodeRules(RulesCodec.encodeRules(m.rules))!!,
            RulesCodec.decodePoints(RulesCodec.encodePoints(m.points)),
        )
        assertEquals(m.state, restored.state)
    }

    @Test
    fun `inverter lados muda so a ordem visual`() {
        val s = AppSettings()
        assertEquals(listOf(Team.ONE, Team.TWO), s.displayOrder)
        val inv = s.copy(sidesInverted = true)
        assertEquals(listOf(Team.TWO, Team.ONE), inv.displayOrder)
        assertEquals("Time 1", inv.name(Team.ONE))
    }

    @Test
    fun `nome vazio volta ao padrao`() {
        val s = AppSettings().withName(Team.TWO, "  Ana e Bia ").withName(Team.ONE, "   ")
        assertEquals("Ana e Bia", s.team2Name)
        assertEquals("Time 1", s.team1Name)
    }

    @Test
    fun `interruptor virtual dispara na transicao para ligado`() {
        val slots = TriggerDetector.slotsFrom("sw1", "sw1h", "sw2", "")
        val d = TriggerDetector(slots)
        // Primeira leitura é referência, mesmo ligada (só desliga).
        val first = d.process("sw1", DeviceReading(switchOn = true))
        assertTrue(first.events.isEmpty())
        assertTrue(first.resetSwitch)
        assertTrue(d.process("sw1", DeviceReading(switchOn = false)).events.isEmpty())
        val on = d.process("sw1", DeviceReading(switchOn = true))
        assertEquals(listOf(TagEvent(TagId.TAG1, TagGesture.CLICK)), on.events)
        // Continua ligado (desligar falhou): não dispara de novo.
        assertTrue(d.process("sw1", DeviceReading(switchOn = true)).events.isEmpty())

        d.process("sw1h", DeviceReading(switchOn = false))
        assertEquals(
            listOf(TagEvent(TagId.TAG1, TagGesture.HOLD)),
            d.process("sw1h", DeviceReading(switchOn = true)).events,
        )
        assertEquals(listOf("sw1", "sw1h", "sw2"), d.deviceIds)
    }

    @Test
    fun `botao da tag dispara a cada novo timestamp`() {
        val d = TriggerDetector(TriggerDetector.slotsFrom("tag2", "tag2", "", ""))
        assertTrue(d.process("tag2", DeviceReading(buttonValue = "pushed", buttonTimestamp = "t0")).events.isEmpty())
        assertTrue(d.process("tag2", DeviceReading(buttonValue = "pushed", buttonTimestamp = "t0")).events.isEmpty())
        assertEquals(
            listOf(TagEvent(TagId.TAG1, TagGesture.CLICK)),
            d.process("tag2", DeviceReading(buttonValue = "pushed", buttonTimestamp = "t1")).events,
        )
        assertEquals(
            listOf(TagEvent(TagId.TAG1, TagGesture.HOLD)),
            d.process("tag2", DeviceReading(buttonValue = "held", buttonTimestamp = "t2")).events,
        )
        // Clique duplo é reservado pelo sistema: ignorado.
        assertTrue(d.process("tag2", DeviceReading(buttonValue = "double", buttonTimestamp = "t3")).events.isEmpty())
        assertFalse(d.process("tag2", DeviceReading(buttonValue = "held", buttonTimestamp = "t3")).resetSwitch)
    }

    @Test
    fun `beach tennis e set unico por padrao`() {
        val s = AppSettings()
        assertEquals(com.jogatina.domain.Sport.BEACH_TENNIS, s.lastSport)
        assertEquals(BeachTennisRules(DeuceMode.ADVANTAGE, bestOf = 1), s.rulesFor(com.jogatina.domain.Sport.BEACH_TENNIS))
    }
}
