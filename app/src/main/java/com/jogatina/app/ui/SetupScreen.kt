package com.jogatina.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jogatina.app.GameController
import com.jogatina.app.GameUiState
import com.jogatina.app.ui.theme.teamColor
import com.jogatina.domain.BeachTennisRules
import com.jogatina.domain.DeuceMode
import com.jogatina.domain.PickleballRules
import com.jogatina.domain.Sport
import com.jogatina.domain.Team

@Composable
fun SetupScreen(
    state: GameUiState,
    controller: GameController,
    onStart: () -> Unit,
    onContinue: () -> Unit,
    onSettings: () -> Unit,
) {
    val s = state.settings
    var renaming by remember { mutableStateOf<Team?>(null) }
    var confirmReplace by remember { mutableStateOf(false) }

    fun start() {
        controller.startNewGame(s.rulesFor(s.lastSport))
        onStart()
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.widthIn(max = 640.dp).fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Jogatina Placar", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                IconButton(onClick = onSettings) { Icon(Icons.Filled.Settings, contentDescription = "Configurações") }
            }

            SectionTitle("Esporte")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Sport.entries.forEach { sport ->
                    FilterChip(
                        selected = s.lastSport == sport,
                        onClick = { controller.updateSettings { it.copy(lastSport = sport) } },
                        label = { Text(sport.displayName, fontSize = 18.sp, modifier = Modifier.padding(8.dp)) },
                    )
                }
            }

            SectionTitle("Regras")
            when (s.lastSport) {
                Sport.PICKLEBALL -> {
                    Text("Pontos por set (diferença mínima de 2)")
                    ChipRow(PickleballRules.POINT_OPTIONS, s.pickleballPoints, { "$it" }) { v ->
                        controller.updateSettings { it.copy(pickleballPoints = v) }
                    }
                    Text("Partida")
                    ChipRow(PickleballRules.BEST_OF_OPTIONS, s.pickleballBestOf, ::bestOfLabel) { v ->
                        controller.updateSettings { it.copy(pickleballBestOf = v) }
                    }
                    SwitchRow(
                        "Avisar troca de lado no set decisivo",
                        s.pickleballSideSwitch,
                        "Aos ${PickleballRules(s.pickleballPoints).sideSwitchAt} pontos, com som e aviso na tela",
                    ) { v -> controller.updateSettings { it.copy(pickleballSideSwitch = v) } }
                }
                Sport.BEACH_TENNIS -> {
                    Text("Em 40-40")
                    ChipRow(DeuceMode.entries, s.beachDeuceMode, { it.displayName }) { v ->
                        controller.updateSettings { it.copy(beachDeuceMode = v) }
                    }
                    Text("Partida")
                    ChipRow(BeachTennisRules.BEST_OF_OPTIONS, s.beachBestOf, ::bestOfLabel) { v ->
                        controller.updateSettings { it.copy(beachBestOf = v) }
                    }
                    Text(
                        "Sets de 6 games com diferença de 2; tie-break em 6-6 até 7 pontos.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            SectionTitle("Times (toque no nome para renomear)")
            Team.entries.forEach { team ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(teamColor(team))
                        .clickable { renaming = team }
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Tag ${team.number}",
                        color = Color.White.copy(alpha = 0.75f),
                        modifier = Modifier.padding(end = 12.dp),
                    )
                    Text(
                        s.name(team),
                        color = Color.White,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(Icons.Filled.Edit, contentDescription = "Renomear", tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }

            Spacer(Modifier.height(24.dp))
            Button(
                onClick = { if (state.isActive) confirmReplace = true else start() },
                modifier = Modifier.fillMaxWidth().height(64.dp),
            ) { Text("Iniciar partida", fontSize = 20.sp) }

            if (state.isActive) {
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onContinue, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                    Text("Continuar partida em andamento (${state.rules?.sport?.displayName})", fontSize = 16.sp)
                }
            }
        }
    }

    renaming?.let { team ->
        RenameDialog("Renomear Time ${team.number}", s.name(team), onDismiss = { renaming = null }) {
            controller.renameTeam(team, it)
            renaming = null
        }
    }

    if (confirmReplace) {
        AlertDialog(
            onDismissRequest = { confirmReplace = false },
            title = { Text("Nova partida?") },
            text = { Text("A partida em andamento será substituída.") },
            confirmButton = { TextButton(onClick = { confirmReplace = false; start() }) { Text("Iniciar nova") } },
            dismissButton = { TextButton(onClick = { confirmReplace = false }) { Text("Cancelar") } },
        )
    }
}

private fun bestOfLabel(n: Int) = if (n == 1) "Set único" else "Melhor de $n"

@Composable
private fun <T> ChipRow(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
        options.forEach { option ->
            FilterChip(selected = option == selected, onClick = { onSelect(option) }, label = { Text(label(option)) })
        }
    }
}
