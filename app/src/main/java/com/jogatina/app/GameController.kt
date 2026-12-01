package com.jogatina.app

import com.jogatina.app.data.AppSettings
import com.jogatina.app.data.GameRepository
import com.jogatina.app.data.SavedGame
import com.jogatina.app.data.SettingsRepository
import com.jogatina.domain.Feedback
import com.jogatina.domain.GameCommand
import com.jogatina.domain.GameSession
import com.jogatina.domain.InputSink
import com.jogatina.domain.Match
import com.jogatina.domain.MatchRules
import com.jogatina.domain.ScoreState
import com.jogatina.domain.TagEvent
import com.jogatina.domain.Team
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Destino do retorno sensorial (som, vibração, fala). */
interface FeedbackOutput {
    fun play(feedback: List<Feedback>, settings: AppSettings)
}

data class Banner(val text: String, val id: Long)

data class GameUiState(
    val settings: AppSettings,
    val rules: MatchRules? = null,
    val score: ScoreState? = null,
    val canUndo: Boolean = false,
    val canUndoTeam: Set<Team> = emptySet(),
    val banner: Banner? = null,
    /** Última fonte que enviou comando (ex.: "tela", "simulação", "smartthings"). */
    val lastSource: String? = null,
) {
    val isActive: Boolean get() = rules != null && score != null
}

/**
 * Ponto central do app: recebe comandos de qualquer [com.jogatina.domain.InputSource],
 * aplica no domínio, publica o estado, salva e dispara som/vibração/fala.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class GameController(
    private val scope: CoroutineScope,
    private val settingsRepository: SettingsRepository,
    private val gameRepository: GameRepository,
    initialSettings: AppSettings,
    savedGame: SavedGame?,
    var feedback: FeedbackOutput,
) : InputSink {

    private val lock = Any()
    private var session: GameSession? = savedGame?.let { GameSession(Match(it.rules, it.points, it.firstServer)) }
    private val persistDispatcher = Dispatchers.IO.limitedParallelism(1)
    private var bannerSeq = 0L

    private val _state = MutableStateFlow(snapshot(initialSettings, banner = null, source = null))
    val state: StateFlow<GameUiState> = _state.asStateFlow()

    val settings: AppSettings get() = _state.value.settings

    init {
        scope.launch {
            settingsRepository.settings.collect { s -> _state.update { it.copy(settings = s) } }
        }
    }

    private fun snapshot(settings: AppSettings, banner: Banner?, source: String?): GameUiState {
        val s = session
        return GameUiState(
            settings = settings,
            rules = s?.match?.rules,
            score = s?.state,
            canUndo = s?.match?.canUndo == true,
            canUndoTeam = Team.entries.filter { s?.match?.canUndo(it) == true }.toSet(),
            banner = banner,
            lastSource = source,
        )
    }

    fun startNewGame(rules: MatchRules) {
        synchronized(lock) {
            session = GameSession(Match(rules))
            publish(source = null)
        }
        persist()
        updateSettings { it.copy(lastSport = rules.sport) }
    }

    /** Encerra a partida atual (sai do placar e apaga o estado salvo). */
    fun endGame() {
        synchronized(lock) {
            session = null
            publish(source = null)
        }
        persist()
    }

    fun onTagEvent(event: TagEvent, source: String) = submit(event.toCommand(), source)

    /** Escolha (ou correção) de quem saca primeiro. Não entra na pilha de desfazer. */
    fun setFirstServer(team: Team) {
        val settingsNow = settings
        val fb = synchronized(lock) {
            val s = session ?: return
            s.setFirstServer(team, settingsNow.names).also { publish(source = null) }
        }
        persist()
        feedback.play(fb, settingsNow)
    }

    override fun submit(command: GameCommand, source: String) {
        val settingsNow = settings
        val result = synchronized(lock) {
            val s = session ?: return
            val r = s.handle(command, settingsNow.names)
            if (!r.changed) return
            val bannerText = r.feedback.filterIsInstance<Feedback.Banner>().lastOrNull()?.text
            val banner = bannerText?.let { Banner(it, ++bannerSeq) } ?: _state.value.banner
            publish(source, banner)
            r
        }
        persist()
        if (settingsNow.autoInvertOnSetEnd && result.feedback.any { it == Feedback.SetFinished } &&
            _state.value.score?.isFinished == false
        ) {
            toggleSides()
        }
        feedback.play(result.feedback, settingsNow)
    }

    fun dismissBanner() = _state.update { it.copy(banner = null) }

    fun showBanner(text: String) = _state.update { it.copy(banner = Banner(text, ++bannerSeq)) }

    private fun publish(source: String?, banner: Banner? = null) {
        _state.value = snapshot(_state.value.settings, banner, source ?: _state.value.lastSource)
    }

    private fun persist() {
        val saved = synchronized(lock) { session?.let { SavedGame(it.match.rules, it.match.points, it.match.firstServer) } }
        scope.launch(persistDispatcher) { gameRepository.save(saved) }
    }

    fun renameTeam(team: Team, name: String) = updateSettings { it.withName(team, name) }

    /** Inversão só visual: não altera pontuação, tags nem a pilha de desfazer. */
    fun toggleSides() = updateSettings { it.copy(sidesInverted = !it.sidesInverted) }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        // Atualiza a tela na hora e grava em seguida.
        _state.update { it.copy(settings = transform(it.settings)) }
        scope.launch(persistDispatcher) { settingsRepository.update(transform) }
    }
}
