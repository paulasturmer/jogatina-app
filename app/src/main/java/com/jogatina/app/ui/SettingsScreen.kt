package com.jogatina.app.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.jogatina.app.GameController
import com.jogatina.app.GameUiState
import com.jogatina.app.feedback.AndroidFeedbackPlayer
import com.jogatina.app.feedback.ToneSynth
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    state: GameUiState,
    controller: GameController,
    feedbackPlayer: AndroidFeedbackPlayer,
    onBack: () -> Unit,
    onSmartThings: () -> Unit,
) {
    val s = state.settings
    val context = LocalContext.current
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.widthIn(max = 640.dp).fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack) { Text("‹ Voltar") }
                Text("Configurações", style = MaterialTheme.typography.headlineSmall)
            }

            SectionTitle("Placar")
            SwitchRow(
                "Inverter lados automaticamente ao fim de cada set",
                s.autoInvertOnSetEnd,
                "Só muda a posição na tela; pontos e tags continuam iguais",
            ) { v -> controller.updateSettings { it.copy(autoInvertOnSetEnd = v) } }
            SwitchRow("Lados invertidos agora", s.sidesInverted, "Time 2 à esquerda, Time 1 à direita") {
                controller.toggleSides()
            }

            SectionTitle("Voz")
            SwitchRow("Falar o placar após cada ponto", s.speechEnabled, "TextToSpeech em português do Brasil") { v ->
                controller.updateSettings { it.copy(speechEnabled = v) }
            }
            OutlinedButton(onClick = {
                feedbackPlayer.speak("Set para ${s.team1Name}, 21 a 18. Sets: 1 a 0.")
            }) { Text("Testar voz") }

            SectionTitle("Som e vibração")
            SwitchRow("Mudo", s.muted, "Silencia todos os sons e a fala (também pelo botão 🔇 no placar)") { v ->
                controller.updateSettings { it.copy(muted = v) }
            }
            SwitchRow("Som no fim do set e da partida", s.soundEnabled) { v -> controller.updateSettings { it.copy(soundEnabled = v) } }
            SwitchRow("Som discreto a cada ponto", s.pointSoundEnabled) { v -> controller.updateSettings { it.copy(pointSoundEnabled = v) } }
            Text("Volume: ${(s.soundVolume * 100).roundToInt()}%")
            Slider(
                value = s.soundVolume,
                onValueChange = { v -> controller.updateSettings { it.copy(soundVolume = v) } },
                enabled = !s.muted && (s.soundEnabled || s.pointSoundEnabled),
            )
            SwitchRow("Vibração", s.vibrationEnabled) { v -> controller.updateSettings { it.copy(vibrationEnabled = v) } }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { feedbackPlayer.playCue(ToneSynth.Cue.SET_END, s.soundVolume) }) { Text("Som do set") }
                OutlinedButton(onClick = { feedbackPlayer.playCue(ToneSynth.Cue.MATCH_END, s.soundVolume) }) { Text("Som da partida") }
                OutlinedButton(onClick = { feedbackPlayer.playCue(ToneSynth.Cue.POINT, s.soundVolume * 0.35f) }) { Text("Som do ponto") }
            }

            SectionTitle("SmartTag2 / SmartThings")
            Text(
                "Situação: ${s.smartThings.mode.displayName}",
                style = MaterialTheme.typography.bodyMedium,
            )
            Button(onClick = onSmartThings, modifier = Modifier.padding(top = 4.dp)) { Text("Configurar SmartThings") }
            SwitchRow(
                "Modo debug",
                s.debugMode,
                "Mostra no placar os botões “Tag 1 clique”, “Tag 1 segurar”, “Tag 2 clique” e “Tag 2 segurar”",
            ) { v -> controller.updateSettings { it.copy(debugMode = v) } }

            SectionTitle("Funcionar com a tela bloqueada")
            Text(
                "Durante a partida o app mantém um serviço com notificação do placar. Em celulares Samsung, " +
                    "deixe a bateria do Jogatina (e do SmartThings) como “Sem restrições”.",
                style = MaterialTheme.typography.bodySmall,
            )
            OutlinedButton(onClick = {
                runCatching { context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
            }) { Text("Abrir otimização de bateria") }
        }
    }
}
