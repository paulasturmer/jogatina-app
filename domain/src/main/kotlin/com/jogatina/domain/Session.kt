package com.jogatina.domain

/** Comandos que qualquer fonte de entrada pode enviar. */
sealed interface GameCommand {
    data class AddPoint(val team: Team) : GameCommand
    data class UndoLastOf(val team: Team) : GameCommand
    data object UndoLast : GameCommand
    data object Reset : GameCommand
}

/** Retorno sensorial pedido pelo domínio; a camada Android decide como (e se) tocar. */
sealed interface Feedback {
    data object SetEndSound : Feedback
    data object MatchEndSound : Feedback
    data object SideSwitchSound : Feedback
    /** Som discreto de ponto marcado (não toca quando o ponto fecha o set/partida). */
    data object PointSound : Feedback
    /** Inverter lados na tela, se a opção automática estiver ligada. */
    data object SetFinished : Feedback
    data class Speak(val text: String) : Feedback
    data class Banner(val text: String) : Feedback
}

data class CommandResult(val changed: Boolean, val events: List<ScoreEvent>, val feedback: List<Feedback>)

/**
 * Aplica comandos a uma [Match] e traduz eventos em [Feedback].
 * Regra importante: desfazer nunca gera som; refazer o ponto final de um set gera de novo.
 */
class GameSession(val match: Match) {

    val state: ScoreState get() = match.state

    /** Define quem saca primeiro (escolha do usuário no início da partida). */
    fun setFirstServer(team: Team, names: TeamPair<String>): List<Feedback> {
        match.setFirstServer(team)
        return listOf(Feedback.Speak("Saque: ${names[team]}."))
    }

    fun handle(command: GameCommand, names: TeamPair<String>): CommandResult = when (command) {
        is GameCommand.AddPoint -> {
            val events = match.addPoint(command.team)
            CommandResult(events.isNotEmpty(), events, feedbackFor(events, names))
        }
        is GameCommand.UndoLastOf -> undoResult(match.undoLastOf(command.team), names)
        GameCommand.UndoLast -> undoResult(match.undoLast(), names)
        GameCommand.Reset -> {
            match.reset()
            CommandResult(true, emptyList(), listOf(Feedback.Speak("Placar reiniciado.")))
        }
    }

    private fun undoResult(changed: Boolean, names: TeamPair<String>): CommandResult =
        if (!changed) CommandResult(false, emptyList(), emptyList())
        else CommandResult(true, emptyList(), listOf(Feedback.Speak(ScoreAnnouncer.afterUndo(match.state, names))))

    private fun feedbackFor(events: List<ScoreEvent>, names: TeamPair<String>): List<Feedback> {
        if (events.isEmpty()) return emptyList()
        val out = mutableListOf<Feedback>()
        val set = events.filterIsInstance<ScoreEvent.SetWon>().firstOrNull()
        val matchWon = events.filterIsInstance<ScoreEvent.MatchWon>().firstOrNull()
        when {
            matchWon != null -> {
                out += Feedback.MatchEndSound
                out += Feedback.Banner("Vitória de ${names[matchWon.team]}!")
            }
            set != null -> {
                out += Feedback.SetEndSound
                out += Feedback.SetFinished
                out += Feedback.Banner("Set para ${names[set.team]}: ${set.score[set.team]} a ${set.score[set.team.other]}")
            }
        }
        if (set == null && matchWon == null) out += Feedback.PointSound
        if (events.any { it is ScoreEvent.SideSwitch }) {
            out += Feedback.SideSwitchSound
            out += Feedback.Banner("Trocar de lado!")
        }
        out += Feedback.Speak(ScoreAnnouncer.afterPoint(match.state, events, names))
        return out
    }
}
