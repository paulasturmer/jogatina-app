package com.jogatina.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jogatina.app.GameController
import com.jogatina.app.GameUiState
import com.jogatina.app.R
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
    var picking by remember { mutableStateOf<Team?>(null) }
    var confirmReplace by remember { mutableStateOf(false) }

    fun start() {
        controller.startNewGame(s.rulesFor(s.lastSport))
        onStart()
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.widthIn(max = 640.dp).fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppLogo(44)
                Spacer(Modifier.width(12.dp))
                Text("Jogatina", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                IconButton(onClick = onSettings) { Icon(Icons.Filled.Settings, contentDescription = "Configurações") }
            }

            SectionTitle("Esporte")
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Sport.entries.forEach { sport ->
                    SportTile(
                        sport = sport,
                        selected = s.lastSport == sport,
                        modifier = Modifier.weight(1f),
                    ) { controller.updateSettings { it.copy(lastSport = sport) } }
                }
            }

            SectionTitle("Regras")
            SettingsGroup {
                when (s.lastSport) {
                    Sport.PICKLEBALL -> {
                        ChoiceRow("Pontos por set", "Diferença mínima de 2, sem limite", PickleballRules.POINT_OPTIONS, s.pickleballPoints, { "$it" }) { v ->
                            controller.updateSettings { it.copy(pickleballPoints = v) }
                        }
                        GroupDivider()
                        ChoiceRow("Partida", null, PickleballRules.BEST_OF_OPTIONS, s.pickleballBestOf, ::bestOfLabel) { v ->
                            controller.updateSettings { it.copy(pickleballBestOf = v) }
                        }
                        GroupDivider()
                        SwitchRow(
                            "Aviso de troca de lado",
                            s.pickleballSideSwitch,
                            "No set decisivo, aos ${PickleballRules(s.pickleballPoints).sideSwitchAt} pontos",
                        ) { v -> controller.updateSettings { it.copy(pickleballSideSwitch = v) } }
                    }
                    Sport.BEACH_TENNIS -> {
                        ChoiceRow("Em 40-40", null, DeuceMode.entries, s.beachDeuceMode, { it.displayName }) { v ->
                            controller.updateSettings { it.copy(beachDeuceMode = v) }
                        }
                        GroupDivider()
                        ChoiceRow("Partida", "Sets de 6 games · tie-break em 6-6 até 7", BeachTennisRules.BEST_OF_OPTIONS, s.beachBestOf, ::bestOfLabel) { v ->
                            controller.updateSettings { it.copy(beachBestOf = v) }
                        }
                    }
                }
            }

            SectionTitle("Times")
            SettingsGroup {
                Team.entries.forEachIndexed { i, team ->
                    if (i > 0) GroupDivider()
                    TeamRow(
                        tagLabel = "Tag ${team.number}",
                        name = s.name(team),
                        color = s.color(team),
                        onRename = { renaming = team },
                        onPickColor = { picking = team },
                    )
                }
            }

            Spacer(Modifier.height(24.dp))
            Button(
                onClick = { if (state.isActive) confirmReplace = true else start() },
                modifier = Modifier.fillMaxWidth().height(60.dp),
                shape = RoundedCornerShape(18.dp),
            ) { Text("Iniciar partida", fontSize = 19.sp, fontWeight = FontWeight.SemiBold) }

            if (state.isActive) {
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onContinue,
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    shape = RoundedCornerShape(18.dp),
                ) { Text("Continuar partida (${state.rules?.sport?.displayName})", fontSize = 16.sp) }
            }
            Spacer(Modifier.height(16.dp))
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

@Composable
fun AppLogo(size: Int) {
    Box(Modifier.size(size.dp).clip(RoundedCornerShape((size * 0.24f).dp))) {
        Image(painterResource(R.drawable.ic_launcher_background), contentDescription = null, modifier = Modifier.fillMaxSize())
        Image(painterResource(R.drawable.ic_launcher_foreground), contentDescription = "Logo Jogatina", modifier = Modifier.fillMaxSize())
    }
}

@Composable
fun TeamRow(tagLabel: String, name: String, color: Long, onRename: () -> Unit, onPickColor: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        ColorDot(color, size = 36, onClick = onPickColor)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f).clickable(onClick = onRename)) {
            Text(tagLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(name, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        IconButton(onClick = onRename) { Icon(Icons.Filled.Edit, contentDescription = "Renomear $name") }
    }
}

private fun sportEmoji(sport: Sport) = when (sport) {
    Sport.PICKLEBALL -> "🏓"
    Sport.BEACH_TENNIS -> "🎾"
}

@Composable
private fun SportTile(sport: Sport, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) cs.primary else cs.surface)
            .border(2.dp, if (selected) cs.primary else Color.Transparent, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(sportEmoji(sport), fontSize = 32.sp)
        Spacer(Modifier.height(6.dp))
        Text(
            sport.displayName,
            color = if (selected) cs.onPrimary else cs.onSurface,
            fontWeight = FontWeight.SemiBold,
            fontSize = 17.sp,
        )
    }
}

private fun bestOfLabel(n: Int) = if (n == 1) "1 set" else "Melhor de $n"

@Composable
private fun <T> ChoiceRow(
    title: String,
    subtitle: String?,
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        if (subtitle != null) {
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
            options.forEach { option ->
                FilterChip(selected = option == selected, onClick = { onSelect(option) }, label = { Text(label(option)) })
            }
        }
    }
}
