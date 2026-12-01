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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jogatina.app.GameController
import com.jogatina.app.GameUiState
import com.jogatina.app.container
import com.jogatina.app.data.SmartThingsConfig
import com.jogatina.app.data.SmartThingsMode
import com.jogatina.app.data.smartthings.SmartThingsApi
import com.jogatina.app.data.smartthings.StDevice
import com.jogatina.app.data.smartthings.SmartThingsNotificationSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SmartThingsScreen(state: GameUiState, controller: GameController, onBack: () -> Unit) {
    val cfg = state.settings.smartThings
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    fun update(t: (SmartThingsConfig) -> SmartThingsConfig) = controller.updateSettings { it.copy(smartThings = t(it.smartThings)) }

    var listenerEnabled by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        listenerEnabled = context.packageName in NotificationManagerCompat.getEnabledListenerPackages(context)
        // Acabou de conceder o acesso com a integração desligada: liga o modo Notificações.
        if (listenerEnabled && controller.settings.smartThings.mode == SmartThingsMode.OFF) {
            update { it.copy(mode = SmartThingsMode.NOTIFICATIONS) }
        }
        onPauseOrDispose { }
    }
    val connected by SmartThingsNotificationSource.listenerConnected.collectAsStateWithLifecycle()
    val recent by context.container.smartThingsNotifications.recent.collectAsStateWithLifecycle()
    val apiStatus by context.container.smartThingsStatus.collectAsStateWithLifecycle()
    var devices by remember { mutableStateOf<List<StDevice>>(emptyList()) }
    var listMessage by remember { mutableStateOf<String?>(null) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.widthIn(max = 680.dp).fillMaxWidth()) {
            ScreenHeader("SmartThings / SmartTag2", onBack)
            Text(
                "A SmartTag2 não envia o botão por Bluetooth para outros apps. O clique e o “segurar” " +
                    "só chegam via automação no app SmartThings. Veja o passo a passo no README.",
                style = MaterialTheme.typography.bodySmall,
            )

            SectionTitle("Forma de integração")
            SmartThingsMode.entries.forEach { mode ->
                Row(
                    Modifier.fillMaxWidth().selectable(selected = cfg.mode == mode, onClick = { update { it.copy(mode = mode) } }),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = cfg.mode == mode, onClick = { update { it.copy(mode = mode) } })
                    Text(mode.displayName)
                }
            }

            when (cfg.mode) {
                SmartThingsMode.OFF -> Unit
                SmartThingsMode.NOTIFICATIONS -> {
                    SectionTitle("1. Acesso às notificações")
                    Text(
                        when {
                            !listenerEnabled -> "⚠️ Acesso não concedido"
                            connected -> "✅ Acesso concedido · leitor conectado"
                            else -> "⚠️ Acesso concedido, mas o leitor está desconectado. Desligue e ligue o acesso do Jogatina."
                        },
                    )
                    OutlinedButton(onClick = {
                        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                    }) { Text("Abrir configurações de acesso a notificações") }

                    SectionTitle("2. Mensagens das Rotinas")
                    Text("Em cada Rotina do SmartThings, use “Notificar membros” com exatamente uma destas mensagens:")
                    Card(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                        Column(Modifier.padding(12.dp)) {
                            listOf(
                                "JOGATINA T1 CLIQUE" to "+1 ponto para ${state.settings.team1Name}",
                                "JOGATINA T1 SEGURAR" to "desfaz o último ponto de ${state.settings.team1Name}",
                                "JOGATINA T2 CLIQUE" to "+1 ponto para ${state.settings.team2Name}",
                                "JOGATINA T2 SEGURAR" to "desfaz o último ponto de ${state.settings.team2Name}",
                            ).forEach { (msg, desc) ->
                                Text(msg, style = MaterialTheme.typography.titleMedium)
                                Text(desc, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 6.dp))
                            }
                        }
                    }
                    SectionTitle("Diagnóstico")
                    if (recent.isEmpty()) {
                        Text(
                            "Nenhuma mensagem JOGATINA recebida desde que o app abriu. Clique numa tag para testar.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    recent.forEach { e ->
                        val time = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale("pt", "BR")).format(java.util.Date(e.time))
                        Text("$time · ${e.text}", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "${e.result} · ${e.packageName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (e.result.startsWith("aplicado")) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(bottom = 6.dp),
                        )
                    }
                    SwitchRow(
                        "Aceitar mensagens de qualquer app",
                        cfg.acceptAnyApp,
                        "Desligado = só notificações do app SmartThings. Ligue para testar com outro app.",
                    ) { v -> update { it.copy(acceptAnyApp = v) } }
                }
                SmartThingsMode.API -> {
                    SectionTitle("Token")
                    Text(
                        "Tokens pessoais (PAT) criados em account.smartthings.com/tokens valem só 24 horas. " +
                            "Escopos: Dispositivos → listar, ver e executar comandos.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    var token by remember(cfg.token) { mutableStateOf(cfg.token) }
                    OutlinedTextField(
                        value = token,
                        onValueChange = { token = it },
                        label = { Text("Token de acesso") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { update { it.copy(token = token.trim()) } }) { Text("Salvar token") }
                        OutlinedButton(onClick = {
                            listMessage = "Carregando…"
                            scope.launch {
                                val result = withContext(Dispatchers.IO) {
                                    runCatching { SmartThingsApi(token.trim()).listDevices() }
                                }
                                result.onSuccess {
                                    devices = it.sortedByDescending { d -> d.relevant() }
                                    listMessage = "${it.size} dispositivo(s) encontrados."
                                }.onFailure { listMessage = "Erro: ${it.message}" }
                            }
                        }) { Text("Listar dispositivos") }
                    }
                    listMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    Text(apiStatus, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)

                    SectionTitle("Dispositivos")
                    Text(
                        "Use interruptores virtuais (um por ação) ou o próprio dispositivo da tag, se ele mostrar " +
                            "a capacidade tag.tagButton. A consulta só roda durante uma partida.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    DeviceField("Tag 1 – clique", cfg.deviceTag1Click) { v -> update { it.copy(deviceTag1Click = v) } }
                    DeviceField("Tag 1 – segurar", cfg.deviceTag1Hold) { v -> update { it.copy(deviceTag1Hold = v) } }
                    DeviceField("Tag 2 – clique", cfg.deviceTag2Click) { v -> update { it.copy(deviceTag2Click = v) } }
                    DeviceField("Tag 2 – segurar", cfg.deviceTag2Hold) { v -> update { it.copy(deviceTag2Hold = v) } }

                    var interval by remember(cfg.pollIntervalMs) { mutableStateOf(cfg.pollIntervalMs.toString()) }
                    OutlinedTextField(
                        value = interval,
                        onValueChange = { v ->
                            interval = v.filter(Char::isDigit)
                            interval.toLongOrNull()?.takeIf { it >= 500 }?.let { ms -> update { it.copy(pollIntervalMs = ms) } }
                        },
                        label = { Text("Intervalo de consulta (ms, mínimo 500)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                    )

                    devices.forEach { d ->
                        Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                            Column(Modifier.padding(10.dp)) {
                                Text(d.label, style = MaterialTheme.typography.titleSmall)
                                Text(d.id, style = MaterialTheme.typography.bodySmall)
                                Text(
                                    d.capabilities.filter { it in RELEVANT_CAPS }.joinToString().ifEmpty { "sem switch/botão" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                )
                                Row {
                                    TextButton(onClick = { update { it.copy(deviceTag1Click = d.id) } }) { Text("T1 clique") }
                                    TextButton(onClick = { update { it.copy(deviceTag1Hold = d.id) } }) { Text("T1 segurar") }
                                    TextButton(onClick = { update { it.copy(deviceTag2Click = d.id) } }) { Text("T2 clique") }
                                    TextButton(onClick = { update { it.copy(deviceTag2Hold = d.id) } }) { Text("T2 segurar") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private val RELEVANT_CAPS = setOf("switch", "tag.tagButton", "button")
private fun StDevice.relevant() = capabilities.any { it in RELEVANT_CAPS }

@Composable
private fun DeviceField(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.trim()) },
        label = { Text("$label (ID do dispositivo)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
    )
}
