package com.jogatina.domain

/**
 * Uma partida em andamento. Guarda a sequência de vencedores de cada ponto; o estado
 * é sempre o resultado de reaplicar essa sequência no motor. Isso dá uma pilha de
 * desfazer ilimitada e torna a persistência trivial (regras + lista de pontos).
 */
class Match(val rules: MatchRules, initialPoints: List<Team> = emptyList(), firstServer: Team? = null) {
    private val engine: ScoringEngine = ScoringEngines.forRules(rules)
    private val history = mutableListOf<Team>()

    /** Quem sacou o primeiro ponto da partida (escolhido pelo usuário no início). */
    var firstServer: Team? = firstServer
        private set

    var state: ScoreState = engine.initialState(firstServer)
        private set

    init {
        initialPoints.forEach { addPoint(it) }
    }

    /** Vencedores dos pontos já marcados, em ordem. */
    val points: List<Team> get() = history.toList()

    val canUndo: Boolean get() = history.isNotEmpty()
    fun canUndo(team: Team): Boolean = team in history

    /** Marca um ponto. Devolve os eventos gerados (vazio se a partida já acabou). */
    fun addPoint(team: Team): List<ScoreEvent> {
        if (state.isFinished) return emptyList()
        val transition = engine.addPoint(state, team)
        history += team
        state = transition.state
        return transition.events
    }

    /** Desfaz o último ponto marcado (de qualquer time). */
    fun undoLast(): Boolean {
        if (history.isEmpty()) return false
        history.removeAt(history.lastIndex)
        replay()
        return true
    }

    /** Desfaz o último ponto marcado por [team] (usado pelo "segurar" das tags). */
    fun undoLastOf(team: Team): Boolean {
        val index = history.lastIndexOf(team)
        if (index < 0) return false
        history.removeAt(index)
        replay()
        return true
    }

    /** Define (ou corrige) quem sacou primeiro; o saque de todos os pontos é recalculado. */
    fun setFirstServer(team: Team) {
        firstServer = team
        replay()
    }

    /** Zera o placar. O saque inicial volta a ser perguntado. */
    fun reset() {
        history.clear()
        firstServer = null
        state = engine.initialState(null)
    }

    private fun replay() {
        var s = engine.initialState(firstServer)
        for (team in history) s = engine.addPoint(s, team).state
        state = s
    }
}
