package com.jogatina.domain

enum class TagId(val team: Team) { TAG1(Team.ONE), TAG2(Team.TWO) }

enum class TagGesture { CLICK, HOLD }

/** Um acionamento de tag (real ou simulado). */
data class TagEvent(val tag: TagId, val gesture: TagGesture) {
    /** Clique = +1 ponto do time da tag; segurar = desfaz o último ponto desse time. */
    fun toCommand(): GameCommand = when (gesture) {
        TagGesture.CLICK -> GameCommand.AddPoint(tag.team)
        TagGesture.HOLD -> GameCommand.UndoLastOf(tag.team)
    }
}

/** Onde as fontes de entrada entregam comandos. */
fun interface InputSink {
    fun submit(command: GameCommand, source: String)
}

/**
 * Fonte de entrada abstrata: botões na tela, simulação de tags, SmartThings...
 * [start] passa a entregar comandos no [InputSink]; [stop] encerra.
 */
interface InputSource {
    val id: String
    fun start(sink: InputSink)
    fun stop()
}

/**
 * Interpreta o texto de uma notificação enviada por uma Rotina do SmartThings.
 * Aceita, sem diferenciar maiúsculas/acentos: "JOGATINA T1 CLIQUE", "jogatina t2 segurar",
 * "JOGATINA TAG1 CLICK", "JOGATINA T2 HOLD".
 */
object TagMessageParser {
    private val regex = Regex(
        """JOGATINA\W*T(?:AG)?\s*([12])\W*(CLIQUE|CLICK|SEGURAR|SEGURA|HOLD|LONGO)""",
        RegexOption.IGNORE_CASE,
    )

    fun parse(text: CharSequence?): TagEvent? {
        if (text.isNullOrBlank()) return null
        val m = regex.find(text) ?: return null
        val tag = if (m.groupValues[1] == "1") TagId.TAG1 else TagId.TAG2
        val gesture = when (m.groupValues[2].uppercase()) {
            "CLIQUE", "CLICK" -> TagGesture.CLICK
            else -> TagGesture.HOLD
        }
        return TagEvent(tag, gesture)
    }
}
