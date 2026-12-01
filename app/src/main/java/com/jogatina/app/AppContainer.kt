package com.jogatina.app

import android.app.Application
import com.jogatina.app.data.GameRepository
import com.jogatina.app.data.SettingsRepository
import com.jogatina.app.feedback.AndroidFeedbackPlayer
import com.jogatina.app.input.ScreenInputSource
import com.jogatina.app.input.SimulatedTagSource
import com.jogatina.app.data.smartthings.SmartThingsNotificationSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking

/** Injeção de dependências manual: um objeto por processo. */
class AppContainer(app: Application) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val settingsRepository = SettingsRepository(app)
    val gameRepository = GameRepository(app)
    val feedbackPlayer = AndroidFeedbackPlayer(app)

    val controller: GameController = runBlocking(Dispatchers.IO) {
        // Leitura única e pequena na inicialização: garante que o placar salvo
        // já esteja disponível quando a Activity ou o serviço abrirem.
        val settings = settingsRepository.current()
        val saved = runCatching { gameRepository.load() }.getOrNull()
        GameController(scope, settingsRepository, gameRepository, settings, saved, feedbackPlayer)
    }

    val screenInput = ScreenInputSource().also { it.start(controller) }
    val simulatedTags = SimulatedTagSource().also { it.start(controller) }
    /** Situação da integração por API (mostrada na tela do SmartThings). */
    val smartThingsStatus = MutableStateFlow("API: parada.")
    val smartThingsNotifications = SmartThingsNotificationSource { controller.settings.smartThings }
        .also { it.start(controller) }
}

class JogatinaApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

val android.content.Context.container: AppContainer
    get() = (applicationContext as JogatinaApp).container
