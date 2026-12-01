package com.jogatina.app.ui

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jogatina.app.GameController
import com.jogatina.app.GameUiState
import com.jogatina.app.data.AppSettings
import com.jogatina.app.input.ScreenInputSource
import com.jogatina.app.input.SimulatedTagSource
import com.jogatina.app.ui.theme.contentOn
import com.jogatina.app.ui.theme.teamColor
import com.jogatina.domain.ScoreState
import com.jogatina.domain.SetScore
import com.jogatina.domain.TagId
import com.jogatina.domain.Team
import kotlinx.coroutines.delay

private val Seam = Color.White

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
    var fixServe by remember { mutableStateOf(false) }
    val landscape = LocalConfiguration.current.screenWidthDp > LocalConfiguration.current.screenHeightDp
    val setNumber = score.currentSetNumber.coerceAtMost(state.rules?.bestOf ?: 1)

    Column(Modifier.fillMaxSize().background(Seam)) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            // Metades de cor sólida, de ponta a ponta, separadas por um filete.
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                order.forEachIndexed { index, team ->
                    TeamHalf(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        team = team,
                        settings = s,
                        score = score,
                        landscape = landscape,
                        isLeft = index == 0,
                        serving = score.server == team,
                        onServeChip = { fixServe = true },
                        canUndo = team in state.canUndoTeam,
                        onAdd = { screenInput.addPoint(team) },
                        onUndo = { screenInput.undoTeam(team) },
                        onRename = { renaming = team },
                    )
                }
            }

            // Barra superior flutuante
            Row(
                Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 4.dp),
                verticalAlignment = Alignment.Top,
            ) {
                RoundIcon(onClick = onMenu, description = "Menu", tint = contentOn(teamColor(s.color(order[0])))) {
                    Icon(Icons.Filled.Home, null)
                }
                Spacer(Modifier.weight(1f))
                StatusPill(
                    title = "${state.rules?.sport?.displayName} · Set $setNumber" + (score.statusLabel?.let { " · $it" } ?: ""),
                    sets = score.completedSets,
                    order = order,
                    settings = s,
                )
                Spacer(Modifier.weight(1f))
                RoundIcon(onClick = onSettings, description = "Configurações", tint = contentOn(teamColor(s.color(order[1])))) {
                    Icon(Icons.Filled.Settings, null)
                }
            }

            // Pílula de ações sobre a divisa
            ActionHub(
                modifier = Modifier.align(Alignment.Center),
                canUndo = state.canUndo,
                muted = s.muted,
                onUndo = { screenInput.undoLast() },
                onSwap = controller::toggleSides,
                onMute = { controller.updateSettings { it.copy(muted = !it.muted) } },
                onReset = { confirmReset = true },
            )

            // Aviso temporário (fim de set, troca de lado)
            val banner = state.banner
            LaunchedEffect(banner?.id) {
                if (banner != null) {
                    delay(5000)
                    controller.dismissBanner()
                }
            }
            androidx.compose.animation.AnimatedVisibility(
                visible = banner != null && score.winner == null,
                enter = fadeIn(), exit = fadeOut(),
                modifier = Modifier.align(Alignment.TopCenter).windowInsetsPadding(WindowInsets.safeDrawing).padding(top = 72.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color(0xFF14171C).copy(alpha = 0.88f),
                    modifier = Modifier.clickable { controller.dismissBanner() },
                ) {
                    Text(
                        banner?.text.orEmpty(),
                        color = Color.White,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 26.dp, vertical = 14.dp),
                    )
                }
            }

            if (score.server == null && score.winner == null) {
                ServePicker(order = order, settings = s, onPick = controller::setFirstServer)
            }

            score.winner?.let { winner ->
                WinnerOverlay(
                    name = s.name(winner),
                    color = teamColor(s.color(winner)),
                    score = score,
                    order = order,
                    onUndo = { screenInput.undoLast() },
                    onNewGame = { state.rules?.let(controller::startNewGame) },
                    onEnd = { confirmEnd = true },
                )
            }
        }

        if (s.debugMode) DebugTagStrip(simulatedTags, state.lastSource, twoRows = !landscape)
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
            confirmButton = { TextButton(onClick = { confirmReset = false; screenInput.reset() }) { Text("Reiniciar") } },
            dismissButton = {
                Row {
                    TextButton(onClick = { confirmReset = false; confirmEnd = true }) { Text("Encerrar partida") }
                    TextButton(onClick = { confirmReset = false }) { Text("Cancelar") }
                }
            },
        )
    }
    if (fixServe) {
        AlertDialog(
            onDismissRequest = { fixServe = false },
            title = { Text("Quem começou sacando?") },
            text = { Text("O saque de todos os pontos é recalculado a partir desta escolha.") },
            confirmButton = {
                Row {
                    Team.entries.forEach { t ->
                        TextButton(onClick = { fixServe = false; controller.setFirstServer(t) }) { Text(s.name(t)) }
                    }
                }
            },
            dismissButton = { TextButton(onClick = { fixServe = false }) { Text("Cancelar") } },
        )
    }
    if (confirmEnd) {
        AlertDialog(
            onDismissRequest = { confirmEnd = false },
            title = { Text("Encerrar a partida?") },
            text = { Text("O placar será apagado e o serviço em segundo plano será parado.") },
            confirmButton = { TextButton(onClick = { confirmEnd = false; controller.endGame(); onMenu() }) { Text("Encerrar") } },
            dismissButton = { TextButton(onClick = { confirmEnd = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun RoundIcon(onClick: () -> Unit, description: String, tint: Color, content: @Composable () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.semantics { contentDescription = description }) {
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.material3.LocalContentColor provides tint,
            content = content,
        )
    }
}

@Composable
private fun StatusPill(title: String, sets: List<SetScore>, order: List<Team>, settings: AppSettings) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF14171C).copy(alpha = 0.55f),
        modifier = Modifier.padding(top = 6.dp).widthIn(max = 420.dp),
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (sets.isNotEmpty()) {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()).padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    sets.forEachIndexed { i, set ->
                        val tb = set.tiebreak?.let { " (${it[order[0]]}–${it[order[1]]})" } ?: ""
                        val winnerColor = teamColor(settings.color(set.winner))
                        Text(
                            "S${i + 1}  ${set[order[0]]}–${set[order[1]]}$tb",
                            color = contentOn(winnerColor),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.clip(RoundedCornerShape(50)).background(winnerColor).padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
            }
        }
    }
}

/** Ações gerais numa pílula vertical branca sobre a divisa dos times. */
@Composable
private fun ActionHub(
    modifier: Modifier,
    canUndo: Boolean,
    muted: Boolean,
    onUndo: () -> Unit,
    onSwap: () -> Unit,
    onMute: () -> Unit,
    onReset: () -> Unit,
) {
    Surface(
        modifier = modifier.shadow(10.dp, RoundedCornerShape(28.dp)),
        shape = RoundedCornerShape(28.dp),
        color = Color.White,
        contentColor = Color(0xFF14171C),
    ) {
        Column(Modifier.padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            HubButton(JogatinaIcons.Undo, "Desfazer último ponto", enabled = canUndo, onClick = onUndo)
            HubButton(JogatinaIcons.SwapHoriz, "Inverter lados", onClick = onSwap)
            HubButton(if (muted) JogatinaIcons.VolumeOff else JogatinaIcons.VolumeUp, if (muted) "Ativar som" else "Mudo", onClick = onMute)
            HubButton(Icons.Filled.Refresh, "Reiniciar", onClick = onReset)
        }
    }
}

@Composable
private fun HubButton(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, enabled: Boolean = true, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(52.dp).semantics { contentDescription = description },
    ) {
        Icon(icon, contentDescription = null, tint = if (enabled) Color(0xFF14171C) else Color(0xFFB8BDC7), modifier = Modifier.size(26.dp))
    }
}

@Composable
private fun TeamHalf(
    modifier: Modifier,
    team: Team,
    settings: AppSettings,
    score: ScoreState,
    landscape: Boolean,
    isLeft: Boolean,
    serving: Boolean,
    onServeChip: () -> Unit,
    canUndo: Boolean,
    onAdd: () -> Unit,
    onUndo: () -> Unit,
    onRename: () -> Unit,
) {
    val color = teamColor(settings.color(team))
    val fg = contentOn(color)
    val name = settings.name(team)
    // Deixa espaço para a pílula central no lado interno de cada metade.
    val innerPad = if (isLeft) Modifier.padding(end = 28.dp) else Modifier.padding(start = 28.dp)
    Column(
        modifier
            .background(color)
            .clickable(onClick = onAdd)
            .semantics { contentDescription = "Marcar ponto para $name" }
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(top = if (landscape) 56.dp else 84.dp, bottom = 14.dp)
            .then(innerPad)
            .padding(horizontal = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onRename).padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                name,
                color = fg,
                fontSize = if (landscape) 28.sp else 24.sp,
                fontWeight = FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Spacer(Modifier.width(6.dp))
            Icon(Icons.Filled.Edit, contentDescription = "Renomear", tint = fg.copy(alpha = 0.6f), modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.height(6.dp))
        ServeChip(visible = serving, fg = fg, onClick = onServeChip)

        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            val label = score.pointLabel(team)
            val chars = label.length.coerceAtLeast(2)
            val sizeDp = minOf(maxHeight.value * 0.82f, maxWidth.value * 1.45f / chars)
            val fontSize = with(LocalDensity.current) { sizeDp.dp.toSp() }
            Text(label, color = fg, fontSize = fontSize, lineHeight = fontSize, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 1)
        }

        BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            // Metade estreita (retrato): chips empilhados.
            if (maxWidth < 240.dp) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    score.games?.let { StatChip("Games", it[team].toString(), fg) }
                    StatChip("Sets", score.setsWon[team].toString(), fg)
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatChip("Sets", score.setsWon[team].toString(), fg)
                    score.games?.let { StatChip("Games", it[team].toString(), fg) }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().widthIn(max = 420.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(fg.copy(alpha = if (canUndo) 0.16f else 0.06f))
                    .clickable(enabled = canUndo, onClick = onUndo)
                    .semantics { contentDescription = "Desfazer ponto de $name" },
                contentAlignment = Alignment.Center,
            ) { Text("−1", color = fg.copy(alpha = if (canUndo) 1f else 0.4f), fontSize = 20.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false) }
            Button(
                onClick = onAdd,
                modifier = Modifier.weight(1f).height(52.dp),
                shape = RoundedCornerShape(26.dp),
                colors = ButtonDefaults.buttonColors(containerColor = fg.copy(alpha = 0.22f), contentColor = fg),
                elevation = null,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
            ) { Text("+1", fontSize = 26.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false) }
        }
    }
}

@Composable
private fun StatChip(label: String, value: String, fg: Color) {
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.16f)).padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label.uppercase(), color = fg.copy(alpha = 0.8f), fontSize = 12.sp, letterSpacing = 1.2.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
        Spacer(Modifier.width(8.dp))
        Text(value, color = fg, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun DebugTagStrip(sim: SimulatedTagSource, lastSource: String?, twoRows: Boolean) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Color(0xFF14171C))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Text(
            "MODO DEBUG · SIMULAÇÃO DAS TAGS" + (lastSource?.let { " · última entrada: $it" } ?: ""),
            color = Color(0xFF9AA2B1),
            fontSize = 11.sp,
            letterSpacing = 1.sp,
        )
        val buttons: List<Pair<String, () -> Unit>> = listOf(
            "Tag 1 clique" to { sim.click(TagId.TAG1) },
            "Tag 1 segurar" to { sim.hold(TagId.TAG1) },
            "Tag 2 clique" to { sim.click(TagId.TAG2) },
            "Tag 2 segurar" to { sim.hold(TagId.TAG2) },
        )
        buttons.chunked(if (twoRows) 2 else 4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                row.forEach { (label, action) ->
                    OutlinedButton(
                        onClick = action,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        contentPadding = ButtonDefaults.TextButtonContentPadding,
                    ) { Text(label, fontSize = 12.sp, maxLines = 1) }
                }
            }
        }
    }
}

@Composable
private fun WinnerOverlay(
    name: String,
    color: Color,
    score: ScoreState,
    order: List<Team>,
    onUndo: () -> Unit,
    onNewGame: () -> Unit,
    onEnd: () -> Unit,
) {
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)).clickable(onClick = {}),
        contentAlignment = Alignment.Center,
    ) {
        Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.padding(24.dp).widthIn(max = 520.dp)) {
            Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(64.dp).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
                    Text("🏆", fontSize = 32.sp)
                }
                Spacer(Modifier.height(12.dp))
                Text("Vitória de $name!", fontSize = 28.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Text(
                    "Sets ${score.setsWon[order[0]]}–${score.setsWon[order[1]]}  ·  " +
                        score.completedSets.joinToString("   ") { "${it[order[0]]}–${it[order[1]]}" },
                    fontSize = 17.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(20.dp))
                Button(onClick = onNewGame, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(18.dp)) {
                    Text("Nova partida", fontSize = 17.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                    TextButton(onClick = onUndo) { Text("Desfazer último ponto") }
                    TextButton(onClick = onEnd) { Text("Encerrar") }
                }
            }
        }
    }
}

/** Indicador de saque (bolinha + "SAQUE"). Ocupa o mesmo espaço quando invisível, para não pular o layout. */
@Composable
private fun ServeChip(visible: Boolean, fg: Color, onClick: () -> Unit) {
    Row(
        Modifier
            .alpha(if (visible) 1f else 0f)
            .clip(RoundedCornerShape(50))
            .background(Color.Black.copy(alpha = 0.18f))
            .clickable(enabled = visible, onClick = onClick)
            .semantics { if (visible) contentDescription = "Sacando. Toque para corrigir o saque inicial" }
            .padding(horizontal = 12.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(12.dp).clip(CircleShape).background(Color(0xFFD9E84A)))
        Spacer(Modifier.width(8.dp))
        Text("SAQUE", color = fg, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp, maxLines = 1, softWrap = false)
    }
}

/** Início da partida: escolher quem começa sacando. */
@Composable
private fun ServePicker(order: List<Team>, settings: AppSettings, onPick: (Team) -> Unit) {
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)).clickable(onClick = {}),
        contentAlignment = Alignment.Center,
    ) {
        Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.padding(24.dp).widthIn(max = 520.dp)) {
            Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(28.dp).clip(CircleShape).background(Color(0xFFD9E84A)))
                Spacer(Modifier.height(12.dp))
                Text("Quem começa sacando?", fontSize = 24.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Text(
                    "Depois o saque troca sozinho.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(20.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    order.forEach { team ->
                        val c = teamColor(settings.color(team))
                        Button(
                            onClick = { onPick(team) },
                            modifier = Modifier.weight(1f).height(64.dp),
                            shape = RoundedCornerShape(20.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = c, contentColor = contentOn(c)),
                        ) { Text(settings.name(team), fontSize = 18.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    }
                }
            }
        }
    }
}
