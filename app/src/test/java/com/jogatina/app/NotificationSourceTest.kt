package com.jogatina.app

import com.jogatina.app.data.SmartThingsConfig
import com.jogatina.app.data.SmartThingsMode
import com.jogatina.app.data.smartthings.SmartThingsNotificationSource
import com.jogatina.domain.GameCommand
import com.jogatina.domain.Team
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationSourceTest {
    private val pkg = "com.samsung.android.oneconnect"
    // Exatamente o que apareceu no Galaxy: título da tag + mensagem da rotina.
    private val texts = listOf<CharSequence?>("JOGATINA T1 CLIQUE", null, "Chaves carro, Pressed - Home")

    private fun source(mode: SmartThingsMode, active: Boolean = true, ignored: MutableList<String> = mutableListOf()) =
        SmartThingsNotificationSource({ SmartThingsConfig(mode = mode) }, { active }, { ignored += it })

    @Test
    fun `notificacao do SmartThings marca ponto para o time 1`() {
        val received = mutableListOf<GameCommand>()
        val s = source(SmartThingsMode.NOTIFICATIONS)
        s.start { cmd, _ -> received += cmd }
        assertTrue(s.onNotification(pkg, "k1", 1L, texts))
        assertEquals(listOf(GameCommand.AddPoint(Team.ONE)), received)
        assertTrue(s.recent.value.first().result.startsWith("aplicado"))
        // A mesma notificação repetida (atualização) não conta duas vezes.
        assertTrue(s.onNotification(pkg, "k1", 1L, texts))
        assertEquals(1, received.size)
    }

    @Test
    fun `integracao desligada avisa em vez de ignorar em silencio`() {
        val ignored = mutableListOf<String>()
        val received = mutableListOf<GameCommand>()
        val s = source(SmartThingsMode.OFF, ignored = ignored)
        s.start { cmd, _ -> received += cmd }
        assertFalse(s.onNotification(pkg, "k1", 1L, texts))
        assertTrue(received.isEmpty())
        assertEquals(1, ignored.size)
        assertTrue(s.recent.value.first().result.contains("desligada"))
    }

    @Test
    fun `sem partida em andamento registra o motivo`() {
        val s = source(SmartThingsMode.NOTIFICATIONS, active = false)
        s.start { _, _ -> }
        assertFalse(s.onNotification(pkg, "k1", 1L, texts))
        assertTrue(s.recent.value.first().result.contains("nenhuma partida"))
    }

    @Test
    fun `outras notificacoes nem sao registradas`() {
        val s = source(SmartThingsMode.NOTIFICATIONS)
        assertFalse(s.onNotification("com.whatsapp", "k", 1L, listOf("Oi, tudo bem?")))
        assertTrue(s.recent.value.isEmpty())
    }
}
