package com.jogatina.app.input

import com.jogatina.domain.GameCommand
import com.jogatina.domain.InputSink
import com.jogatina.domain.InputSource
import com.jogatina.domain.TagEvent
import com.jogatina.domain.TagGesture
import com.jogatina.domain.TagId
import com.jogatina.domain.Team

/** Fonte 1: botões na tela (e nas ações da notificação). Sempre ativa. */
class ScreenInputSource : InputSource {
    override val id = "tela"
    private var sink: InputSink? = null

    override fun start(sink: InputSink) { this.sink = sink }
    override fun stop() { sink = null }

    fun addPoint(team: Team) = sink?.submit(GameCommand.AddPoint(team), id)
    fun undoTeam(team: Team) = sink?.submit(GameCommand.UndoLastOf(team), id)
    fun undoLast() = sink?.submit(GameCommand.UndoLast, id)
    fun reset() = sink?.submit(GameCommand.Reset, id)
}

/** Fonte 2: simulação das SmartTags (modo debug). Usa exatamente o mesmo mapeamento das tags reais. */
class SimulatedTagSource : InputSource {
    override val id = "simulação"
    private var sink: InputSink? = null

    override fun start(sink: InputSink) { this.sink = sink }
    override fun stop() { sink = null }

    fun click(tag: TagId) = fire(TagEvent(tag, TagGesture.CLICK))
    fun hold(tag: TagId) = fire(TagEvent(tag, TagGesture.HOLD))

    private fun fire(event: TagEvent) = sink?.submit(event.toCommand(), id)
}
