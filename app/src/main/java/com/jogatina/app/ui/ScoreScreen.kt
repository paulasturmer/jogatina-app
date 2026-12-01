package com.jogatina.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jogatina.app.GameController
import com.jogatina.app.GameUiState
import com.jogatina.app.input.ScreenInputSource
import com.jogatina.app.input.SimulatedTagSource
import com.jogatina.app.ui.theme.teamColor
import com.jogatina.domain.ScoreState
import com.jogatina.domain.SetScore
import com.jogatina.domain.TagId
import com.jogatina.domain.Team
import kotlinx.coroutines.delay

@Composable
fun ScoreScreen(
    state: GameUiState,
    controller: GameController,
    screenInput: ScreenInputSource,
    simulatedTags: SimulatedTagSource,
    onMenu: () -> Unit,
    onSettings: () -> Unit,
) {
    val score = state.score ?: return
    val s = state.settings
    val order = s.displayOrder
    var renaming by remember { mutableStateOf<Team?>(null) }
    var confirmReset by remember { mutableStateOf(false) }
    var confirmEnd by remember { mutableStateOf(false) }
    val landscape = LocalConfiguration.current.screenWidthDp > LocalConfiguration.current.screenHeightDp

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(horizontal = 6.dp)) {
            // Barra superior
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onMenu) { Icon(Icons.Filled.Home, contentDescription = "Menu") }
                Column(Modifier.weight(1f)) {
                    Text(
                        "${state.rules?.sport?.displayName} · Set ${score.currentSetNumber.coerceAtMost(state.rules?.bestOf ?: 1)}" +
                            (score.statusLabel?.let { " · $it" } ?: ""),
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    SetHistory(score.completedSets, order)
                }
                TextButton(onClick = { controller.updateSettings { it.copy(muted = !it.muted) } }) {
                    Text(if (s.muted) "🔇" else "🔊", fontSize = 22.sp)
                }
                IconButton(onClick = { confirmReset = true }) { Icon(Icons.Filled.Refresh, contentDescription = "Reiniciar") }
                IconButton(onClick = onSettings) { Icon(Icons.Filled.Settings, contentDescription = "Configurações") }
            }

            // Painéis dos times (ordem visual conforme "Inverter lados")
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                order.forEach { team ->
                    TeamPanel(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        team = team,
                        name = s.name(team),
                        score = score,
                        landscape = landscape,
                        canUndo = team in state.canUndoTeam,
                        onAdd = { screenInput.addPoint(team) },
                        onUndo = { screenInput.undoTeam(team) },
                        onRename = { renaming = team },
                    )
                }
            }

            // Barra inferior
            Row(
                Modifier.fillMaxWidth().padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(onClick = controller::toggleSides, modifier = Modifier.weight(1f).height(52.dp)) {
                    Text("⇄  Inverter lados", fontSize = 16.sp)
                }
                OutlinedButton(
                    onClick = { screenInput.undoLast() },
                    enabled = state.canUndo,
                    modifier = Modifier.weight(1f).height(52.dp),
                ) { Text("↶  Desfazer último", fontSize = 16.sp) }
            }

            if (s.debugMode) DebugTagRow(simulatedTags, state.lastSource, twoRows = !landscape)
        }

        // Aviso temporário (fim de set, troca de lado, vitória)
        val banner = state.banner
        LaunchedEffect(banner?.id) {
            if (banner != null) {
                delay(5000)
                controller.dismissBanner()
            }
        }
        AnimatedVisibility(
            visible = banner != null && score.winner == null,
            enter = fadeIn(), exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 64.dp),
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFFFFD54F)),
                modifier = Modifier.clickable { controller.dismissBanner() },
            ) {
                Text(
                    banner?.text.orEmpty(),
                    color = Color.Black,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                )
            }
        }

        score.winner?.let { winner ->
            WinnerOverlay(
                name = s.name(winner),
                score = score,
                order = order,
                onUndo = { screenInput.undoLast() },
                onNewGame = { state.rules?.let(controller::startNewGame) },
                onEnd = { confirmEnd = true },
            )
        }
    }

    renaming?.let { team ->
        RenameDialog("Renomear Time ${team.number}", s.name(team), onDismiss = { renaming = null }) {
            controller.renameTeam(team, it)
            renaming = null
        }
    }
    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Reiniciar o placar?") },
            text = { Text("Todos os pontos e sets desta partida serão zerados. As regras e os nomes continuam.") },
            confirmButton = {
                TextButton(onClick = { confirmReset = false; screenInput.reset() }) { Text("Reiniciar") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { confirmReset = false; confirmEnd = true }) { Text("Encerrar partida") }
                    TextButton(onClick = { confirmReset = false }) { Text("Cancelar") }
                }
            },
        )
    }
    if (confirmEnd) {
        AlertDialog(
            onDismissRequest = { confirmEnd = false },
            title = { Text("Encerrar a partida?") },
            text = { Text("O placar será apagado e o serviço em segundo plano será parado.") },
            confirmButton = {
                TextButton(onClick = { confirmEnd = false; controller.endGame(); onMenu() }) { Text("Encerrar") }
            },
            dismissButton = { TextButton(onClick = { confirmEnd = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun SetHistory(sets: List<SetScore>, order: List<Team>) {
    if (sets.isEmpty()) return
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        sets.forEachIndexed { i, set ->
            val tb = set.tiebreak?.let { " (${it[order[0]]}–${it[order[1]]})" } ?: ""
            Text(
                "S${i + 1}: ${set[order[0]]}–${set[order[1]]}$tb",
                color = Color.White,
                fontSize = 14.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(teamColor(set.winner))
                    .padding(horizontal = 6.dp, vertical = 1.dp),
            )
        }
    }
}

@Composable
private fun TeamPanel(
    modifier: Modifier,
    team: Team,
    name: String,
    score: ScoreState,
    landscape: Boolean,
    canUndo: Boolean,
    onAdd: () -> Unit,
    onUndo: () -> Unit,
    onRename: () -> Unit,
) {
    val color = teamColor(team)
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).background(color).padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(onClick = onRename).padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Text(
                name,
                color = Color.White,
                fontSize = if (landscape) 30.sp else 22.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Spacer(Modifier.width(6.dp))
            Icon(Icons.Filled.Edit, contentDescription = "Renomear", tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(18.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            StatBox("SETS", score.setsWon[team].toString())
            score.games?.let { StatBox("GAMES", it[team].toString()) }
        }

        // Pontos grandes: tocar no número também marca +1.
        BoxWithConstraints(
            Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onAdd),
            contentAlignment = Alignment.Center,
        ) {
            val label = score.pointLabel(team)
            val chars = label.length.coerceAtLeast(2)
            val sizeDp = minOf(maxHeight.value * 0.85f, maxWidth.value * 1.5f / chars)
            val fontSize = with(LocalDensity.current) { sizeDp.dp.toSp() }
            Text(
                label,
                color = Color.White,
                fontSize = fontSize,
                lineHeight = fontSize,
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = onUndo,
                enabled = canUndo,
                modifier = Modifier.height(64.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
            ) { Text("−1", fontSize = 22.sp) }
            Button(
                onClick = onAdd,
                modifier = Modifier.weight(1f).height(64.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = color),
            ) { Text("+1", fontSize = 30.sp, fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun StatBox(label: String, value: String) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text("$label ", color = Color.White.copy(alpha = 0.75f), fontSize = 16.sp)
        Text(value, color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun DebugTagRow(sim: SimulatedTagSource, lastSource: String?, twoRows: Boolean) {
    Column(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
        Text(
            "Modo debug – simulação das SmartTags" + (lastSource?.let { " · última entrada: $it" } ?: ""),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val buttons: List<Pair<String, () -> Unit>> = listOf(
            "Tag 1 clique" to { sim.click(TagId.TAG1) },
            "Tag 1 segurar" to { sim.hold(TagId.TAG1) },
            "Tag 2 clique" to { sim.click(TagId.TAG2) },
            "Tag 2 segurar" to { sim.hold(TagId.TAG2) },
        )
        buttons.chunked(if (twoRows) 2 else 4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { (label, action) -> DebugButton(label, Modifier.weight(1f), action) }
            }
        }
    }
}

@Composable
private fun DebugButton(text: String, modifier: Modifier, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, modifier = modifier, contentPadding = ButtonDefaults.TextButtonContentPadding) {
        Text(text, fontSize = 12.sp, maxLines = 2, textAlign = TextAlign.Center)
    }
}

@Composable
private fun WinnerOverlay(
    name: String,
    score: ScoreState,
    order: List<Team>,
    onUndo: () -> Unit,
    onNewGame: () -> Unit,
    onEnd: () -> Unit,
) {
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.75f)).clickable(enabled = true, onClick = {}),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
            Text("🏆", fontSize = 56.sp)
            Text("Vitória de $name!", color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text(
                "Sets ${score.setsWon[order[0]]} – ${score.setsWon[order[1]]}  ·  " +
                    score.completedSets.joinToString("  ") { "${it[order[0]]}–${it[order[1]]}" },
                color = Color.White,
                fontSize = 20.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = onUndo) { Text("Desfazer último ponto") }
                Button(onClick = onNewGame) { Text("Nova partida") }
                TextButton(onClick = onEnd) { Text("Encerrar") }
            }
        }
    }
}
