package com.jogatina.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TagInputTest {

    @Test
    fun `tag 1 controla time 1 e tag 2 controla time 2`() {
        assertEquals(GameCommand.AddPoint(ONE), TagEvent(TagId.TAG1, TagGesture.CLICK).toCommand())
        assertEquals(GameCommand.UndoLastOf(ONE), TagEvent(TagId.TAG1, TagGesture.HOLD).toCommand())
        assertEquals(GameCommand.AddPoint(TWO), TagEvent(TagId.TAG2, TagGesture.CLICK).toCommand())
        assertEquals(GameCommand.UndoLastOf(TWO), TagEvent(TagId.TAG2, TagGesture.HOLD).toCommand())
    }

    @Test
    fun `parser de mensagens do SmartThings`() {
        assertEquals(TagEvent(TagId.TAG1, TagGesture.CLICK), TagMessageParser.parse("JOGATINA T1 CLIQUE"))
        assertEquals(TagEvent(TagId.TAG1, TagGesture.HOLD), TagMessageParser.parse("jogatina t1 segurar"))
        assertEquals(TagEvent(TagId.TAG2, TagGesture.CLICK), TagMessageParser.parse("Rotina: Jogatina TAG2 click"))
        assertEquals(TagEvent(TagId.TAG2, TagGesture.HOLD), TagMessageParser.parse("JOGATINA-T2-HOLD"))
        assertNull(TagMessageParser.parse("Porta da frente aberta"))
        assertNull(TagMessageParser.parse("JOGATINA T3 CLIQUE"))
        assertNull(TagMessageParser.parse(null))
    }
}
