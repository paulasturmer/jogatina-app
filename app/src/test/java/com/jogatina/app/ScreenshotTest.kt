package com.jogatina.app

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.view.drawToBitmap
import androidx.test.core.app.ApplicationProvider
import com.jogatina.app.data.AppSettings
import com.jogatina.app.data.GameRepository
import com.jogatina.app.data.SavedGame
import com.jogatina.app.data.SettingsRepository
import com.jogatina.app.input.ScreenInputSource
import com.jogatina.app.input.SimulatedTagSource
import com.jogatina.app.ui.ScoreScreen
import com.jogatina.app.ui.SetupScreen
import com.jogatina.app.ui.SettingsScreen
import com.jogatina.app.data.ThemeMode
import com.jogatina.app.feedback.AndroidFeedbackPlayer
import com.jogatina.app.ui.theme.JogatinaTheme
import com.jogatina.domain.BeachTennisRules
import com.jogatina.domain.PickleballRules
import com.jogatina.domain.Team
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Renderiza as telas principais em PNG (app/build/screenshots) para revisão visual sem emulador,
 * e verifica que os botões de entrada chegam ao controlador.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35])
class ScreenshotTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun controller(saved: SavedGame?, settings: AppSettings = AppSettings()): GameController {
        val ctx = ApplicationProvider.getApplicationContext<Application>()
        kotlinx.coroutines.runBlocking { SettingsRepository(ctx).update { settings } }
        return GameController(
            CoroutineScope(Dispatchers.Unconfined),
            SettingsRepository(ctx), GameRepository(ctx), settings, saved,
            feedback = object : FeedbackOutput {
                override fun play(feedback: List<com.jogatina.domain.Feedback>, settings: AppSettings) = Unit
            },
        )
    }

    private fun save(name: String) {
        val dir = File("build/screenshots").apply { mkdirs() }
        compose.waitForIdle()
        val bmp = compose.activity.window.decorView.rootView.drawToBitmap()
        File(dir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun scoreScreen(c: GameController) {
        val screen = ScreenInputSource().also { it.start(c) }
        val sim = SimulatedTagSource().also { it.start(c) }
        compose.setContent {
            JogatinaTheme {
                Box(Modifier.fillMaxSize()) {
                    val state = c.state.collectAsState().value
                    ScoreScreen(state, c, screen, sim, onMenu = {}, onSettings = {})
                }
            }
        }
    }

    @Test
    @Config(qualifiers = "w891dp-h411dp-land-xxhdpi")
    fun beachTennisPaisagem() {
        val points = buildList {
            repeat(4) { add(Team.ONE) }; repeat(4) { add(Team.ONE) }; repeat(4) { add(Team.TWO) }
            repeat(3) { add(Team.ONE); add(Team.TWO) }; add(Team.ONE)
        }
        val c = controller(
            SavedGame(BeachTennisRules(), points, Team.ONE),
            AppSettings(team1Name = "Ana e Bia", team2Name = "Caio e Davi", debugMode = true),
        )
        scoreScreen(c)
        save("placar_beach_tennis_paisagem")
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-port-xxhdpi")
    fun pickleballRetratoInvertidoComHistorico() {
        val points = List(21) { Team.ONE } + List(21) { Team.TWO } + List(11) { Team.TWO } + List(9) { Team.ONE }
        val c = controller(SavedGame(PickleballRules(21), points, Team.ONE), AppSettings(sidesInverted = true, debugMode = true))
        scoreScreen(c)
        save("placar_pickleball_retrato_invertido")
        // Simulação da Tag 1 (clique) marca ponto para o Time 1 mesmo com lados invertidos.
        compose.onNodeWithText("Tag 1 clique").performClick()
        compose.waitForIdle()
        assertEquals("10", c.state.value.score!!.pointLabel(Team.ONE))
        compose.onNodeWithText("Tag 2 segurar").performClick()
        compose.waitForIdle()
        assertEquals("10", c.state.value.score!!.pointLabel(Team.TWO))
        // Inverter lados não mexe no placar nem na pilha de desfazer.
        compose.onNodeWithContentDescription("Inverter lados").performClick()
        compose.waitForIdle()
        assertEquals(false, c.state.value.settings.sidesInverted)
        assertEquals("10", c.state.value.score!!.pointLabel(Team.ONE))
        // Botão de mudo no placar.
        compose.onNodeWithContentDescription("Mudo").performClick()
        compose.waitForIdle()
        assertEquals(true, c.state.value.settings.muted)
        compose.onNodeWithContentDescription("Ativar som").assertExists()
    }

    @Test
    @Config(qualifiers = "w891dp-h411dp-land-xxhdpi")
    fun vitoria() {
        val c = controller(SavedGame(PickleballRules(11, bestOf = 1), List(11) { Team.TWO }, Team.ONE))
        scoreScreen(c)
        save("placar_vitoria")
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-port-xxhdpi")
    fun telaInicial() {
        val c = controller(null)
        compose.setContent {
            JogatinaTheme(ThemeMode.LIGHT) {
                Box(Modifier.fillMaxSize()) {
                    SetupScreen(c.state.collectAsState().value, c, {}, {}, {})
                }
            }
        }
        save("tela_inicial")
    }

    private fun settingsScreen(mode: ThemeMode, name: String) {
        val c = controller(null, AppSettings(themeMode = mode, team1Name = "Ana e Bia"))
        val ctx = ApplicationProvider.getApplicationContext<Application>()
        compose.setContent {
            JogatinaTheme(mode) {
                Box(Modifier.fillMaxSize()) {
                    SettingsScreen(c.state.collectAsState().value, c, AndroidFeedbackPlayer(ctx), {}, {})
                }
            }
        }
        save(name)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-port-xxhdpi")
    fun configuracoesClaro() = settingsScreen(ThemeMode.LIGHT, "configuracoes_claro")

    @Test
    @Config(qualifiers = "w411dp-h891dp-port-xxhdpi")
    fun configuracoesEscuro() = settingsScreen(ThemeMode.DARK, "configuracoes_escuro")

    @Test
    @Config(qualifiers = "w411dp-h891dp-port-xxhdpi")
    fun beachTennisRetratoComSaque() {
        // Mesmo cenário do print do Galaxy: retrato, Time 2 com 1 game.
        val points = List(4) { Team.TWO } + listOf(Team.ONE, Team.ONE, Team.TWO)
        val c = controller(SavedGame(BeachTennisRules(), points, Team.TWO))
        scoreScreen(c)
        save("placar_beach_tennis_retrato_saque")
        // Time 2 sacou o 1º game; agora saca o Time 1.
        assertEquals(Team.ONE, c.state.value.score!!.server)
        compose.onNodeWithContentDescription("Sacando. Toque para corrigir o saque inicial").assertExists()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-port-xxhdpi")
    fun escolhaDoSaqueNoInicio() {
        val c = controller(SavedGame(BeachTennisRules(), emptyList()))
        scoreScreen(c)
        save("escolha_do_saque")
        compose.onNodeWithText("Quem começa sacando?").assertExists()
        compose.onAllNodesWithText("Time 2").onLast().performClick()
        compose.waitForIdle()
        assertEquals(Team.TWO, c.state.value.score!!.server)
        compose.onNodeWithText("Quem começa sacando?").assertDoesNotExist()
    }
}
