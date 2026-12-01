package com.jogatina.app.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.jogatina.app.GameController
import com.jogatina.app.GameUiState
import com.jogatina.app.data.ThemeMode
import com.jogatina.app.feedback.AndroidFeedbackPlayer
import com.jogatina.app.feedback.ToneSynth
import com.jogatina.domain.Team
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
    var renaming by remember { mutableStateOf<Team?>(null) }
    var picking by remember { mutableStateOf<Team?>(null) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.widthIn(max = 640.dp).fillMaxWidth()) {
            ScreenHeader("Configurações", onBack)

            SectionTitle("Geral")
            SettingsGroup {
                Column(Modifier.padding(vertical = 10.dp)) {
                    Text("Tema", style = MaterialTheme.typography.bodyLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = s.themeMode == mode,
                                onClick = { controller.updateSettings { it.copy(themeMode = mode) } },
                                label = { Text(mode.displayName) },
                            )
                        }
                    }
                }
            }

            SectionTitle("Times")
            SettingsGroup {
                Team.entries.forEachIndexed { i, team ->
                    if (i > 0) GroupDivider()
                    TeamRow("Tag ${team.number}", s.name(team), s.color(team), onRename = { renaming = team }, onPickColor = { picking = team })
                }
            }

            SectionTitle("Placar")
            SettingsGroup {
                SwitchRow("Lados invertidos", s.sidesInverted, "Time 2 à esquerda, Time 1 à direita") { controller.toggleSides() }
                GroupDivider()
                SwitchRow(
                    "Inverter lados ao fim de cada set",
                    s.autoInvertOnSetEnd,
                    "Só muda a posição na tela; pontos e tags continuam iguais",
                ) { v -> controller.updateSettings { it.copy(autoInvertOnSetEnd = v) } }
            }

            SectionTitle("Som e voz")
            SettingsGroup {
                SwitchRow("Mudo", s.muted, "Silencia todos os sons e a fala") { v -> controller.updateSettings { it.copy(muted = v) } }
                GroupDivider()
                SwitchRow("Falar o placar após cada ponto", s.speechEnabled, "Voz em português do Brasil") { v ->
                    controller.updateSettings { it.copy(speechEnabled = v) }
                }
                GroupDivider()
                SwitchRow("Som discreto a cada ponto", s.pointSoundEnabled) { v -> controller.updateSettings { it.copy(pointSoundEnabled = v) } }
                GroupDivider()
                SwitchRow("Som no fim do set e da partida", s.soundEnabled) { v -> controller.updateSettings { it.copy(soundEnabled = v) } }
                GroupDivider()
                Column(Modifier.padding(vertical = 10.dp)) {
                    Text("Volume  ${(s.soundVolume * 100).roundToInt()}%", style = MaterialTheme.typography.bodyLarge)
                    Slider(
                        value = s.soundVolume,
                        onValueChange = { v -> controller.updateSettings { it.copy(soundVolume = v) } },
                        enabled = !s.muted && (s.soundEnabled || s.pointSoundEnabled),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = { feedbackPlayer.playCue(ToneSynth.Cue.POINT, s.soundVolume * 0.35f) }) { Text("Ponto") }
                        TextButton(onClick = { feedbackPlayer.playCue(ToneSynth.Cue.SET_END, s.soundVolume) }) { Text("Set") }
                        TextButton(onClick = { feedbackPlayer.playCue(ToneSynth.Cue.MATCH_END, s.soundVolume) }) { Text("Partida") }
                        TextButton(onClick = { feedbackPlayer.speak("Set para ${s.team1Name}, 21 a 18. Sets: 1 a 0.") }) { Text("Voz") }
                    }
                }
                GroupDivider()
                SwitchRow("Vibração", s.vibrationEnabled, "No fim do set, da partida e na troca de lado") { v ->
                    controller.updateSettings { it.copy(vibrationEnabled = v) }
                }
            }

            SectionTitle("SmartTag2")
            SettingsGroup {
                SettingRow("SmartThings", s.smartThings.mode.displayName, onClick = onSmartThings) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                }
                GroupDivider()
                SwitchRow("Modo debug", s.debugMode, "Botões de simulação das tags no placar") { v ->
                    controller.updateSettings { it.copy(debugMode = v) }
                }
            }

            SectionTitle("Tela bloqueada")
            SettingsGroup {
                SettingRow(
                    "Otimização de bateria",
                    "Deixe o Jogatina e o SmartThings como “Sem restrições” para funcionar no bolso",
                    onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) } },
                ) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    renaming?.let { team ->
        RenameDialog("Renomear Time ${team.number}", s.name(team), onDismiss = { renaming = null }) {
            controller.renameTeam(team, it)
            renaming = null
        }
    }
    picking?.let { team ->
        ColorPickerDialog("Cor de ${s.name(team)}", s.color(team), onDismiss = { picking = null }) { argb ->
            controller.updateSettings { it.withColor(team, argb) }
            picking = null
        }
    }
}
