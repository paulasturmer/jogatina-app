package com.jogatina.app.data.smartthings

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.jogatina.app.container
import com.jogatina.app.data.SmartThingsConfig
import com.jogatina.app.data.SmartThingsMode
import com.jogatina.domain.InputSink
import com.jogatina.domain.InputSource
import com.jogatina.domain.TagMessageParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Fonte 3a (recomendada): Rotina do SmartThings → notificação "JOGATINA T1 CLIQUE" etc.
 * O [SmartThingsNotificationListener] entrega o texto aqui.
 */
class SmartThingsNotificationSource(
    private val config: () -> SmartThingsConfig,
    private val isGameActive: () -> Boolean,
    /** Chamado quando uma mensagem das tags chega mas é ignorada (para avisar no placar). */
    private val onIgnored: (String) -> Unit = {},
) : InputSource {
    override val id = "smartthings"
    private var sink: InputSink? = null
    private val seen = ArrayDeque<String>()

    /** Diagnóstico: últimas mensagens "JOGATINA" recebidas e o que foi feito com cada uma. */
    val recent = MutableStateFlow<List<NotificationLogEntry>>(emptyList())

    override fun start(sink: InputSink) { this.sink = sink }
    override fun stop() { sink = null }

    /** @return true se a notificação foi reconhecida e consumida. */
    fun onNotification(packageName: String, key: String, postTime: Long, texts: List<CharSequence?>): Boolean {
        // Só olha notificações com o marcador; o resto nem é registrado.
        val matched = texts.firstOrNull { it != null && it.contains("JOGATINA", ignoreCase = true) } ?: return false
        val event = texts.firstNotNullOfOrNull { TagMessageParser.parse(it) }
        val cfg = config()
        val result = when {
            event == null -> "ignorado: texto não reconhecido"
            cfg.mode != SmartThingsMode.NOTIFICATIONS -> "ignorado: integração SmartThings desligada no Jogatina"
            !cfg.acceptAnyApp && !isSmartThings(packageName) -> "ignorado: veio de outro app ($packageName)"
            !isGameActive() -> "ignorado: nenhuma partida em andamento"
            else -> null
        }
        if (result != null) {
            log(packageName, matched, result)
            if (event != null) onIgnored(result.removePrefix("ignorado: ").replaceFirstChar { it.uppercase() })
            return false
        }
        val dedupeKey = "$key@$postTime"
        synchronized(seen) {
            if (dedupeKey in seen) return true
            seen.addLast(dedupeKey)
            while (seen.size > 50) seen.removeFirst()
        }
        val ev = event ?: return false
        sink?.submit(ev.toCommand(), id)
        log(packageName, matched, "aplicado: ${ev.tag.name.replace("TAG", "Tag ")} ${if (ev.gesture.name == "CLICK") "clique" else "segurar"}")
        return true
    }

    private fun log(pkg: String, text: CharSequence, result: String) {
        val entry = NotificationLogEntry(System.currentTimeMillis(), pkg, text.toString().take(80), result)
        recent.value = (listOf(entry) + recent.value).take(10)
    }

    companion object {
        val SMARTTHINGS_PACKAGES = setOf("com.samsung.android.oneconnect")
        fun isSmartThings(pkg: String) =
            pkg in SMARTTHINGS_PACKAGES || pkg.contains("oneconnect") || pkg.contains("smartthings", ignoreCase = true)

        /** Estado do leitor de notificações (conectado pelo sistema ou não). */
        val listenerConnected = MutableStateFlow(false)
    }
}

data class NotificationLogEntry(val time: Long, val packageName: String, val text: String, val result: String)

/** Serviço do sistema que recebe as notificações (o usuário precisa conceder acesso). */
class SmartThingsNotificationListener : NotificationListenerService() {
    override fun onListenerConnected() {
        SmartThingsNotificationSource.listenerConnected.value = true
    }

    override fun onListenerDisconnected() {
        SmartThingsNotificationSource.listenerConnected.value = false
        // Pede ao sistema para reconectar (acontece, por exemplo, depois de atualizar o app).
        runCatching { requestRebind(android.content.ComponentName(this, SmartThingsNotificationListener::class.java)) }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName) return
        val n = sbn.notification ?: return
        // Resumos de grupo repetem o texto das filhas: ignorar evita ponto em dobro.
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        val extras = n.extras
        // Lê todos os campos de texto: cada app (e versão do SmartThings) usa um diferente.
        val texts = buildList<CharSequence?> {
            add(extras.getCharSequence(Notification.EXTRA_TEXT))
            add(extras.getCharSequence(Notification.EXTRA_BIG_TEXT))
            add(extras.getCharSequence(Notification.EXTRA_TITLE))
            add(extras.getCharSequence(Notification.EXTRA_TITLE_BIG))
            add(extras.getCharSequence(Notification.EXTRA_SUB_TEXT))
            add(extras.getCharSequence(Notification.EXTRA_INFO_TEXT))
            add(extras.getCharSequence(Notification.EXTRA_SUMMARY_TEXT))
            extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.let { addAll(it) }
            runCatching {
                @Suppress("DEPRECATION")
                extras.getParcelableArray(Notification.EXTRA_MESSAGES)?.forEach { m ->
                    (m as? android.os.Bundle)?.getCharSequence("text")?.let { add(it) }
                }
            }
            add(n.tickerText)
        }
        val consumed = runCatching {
            container.smartThingsNotifications.onNotification(sbn.packageName, sbn.key, sbn.postTime, texts)
        }.onFailure { Log.w("JogatinaST", "Falha ao processar notificação", it) }.getOrDefault(false)
        // Remove a notificação da rotina para não acumular na gaveta.
        if (consumed) runCatching { cancelNotification(sbn.key) }
    }
}

/**
 * Fonte 3b (alternativa): consulta periódica da API REST com token.
 * Funciona com interruptores virtuais (ponte) ou lendo `tag.tagButton` diretamente.
 */
class SmartThingsPollingSource(
    private val config: SmartThingsConfig,
    private val status: MutableStateFlow<String>,
) : InputSource {
    override val id = "smartthings-api"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null

    override fun start(sink: InputSink) {
        val slots = TriggerDetector.slotsFrom(
            config.deviceTag1Click, config.deviceTag1Hold, config.deviceTag2Click, config.deviceTag2Hold,
        )
        if (slots.isEmpty()) {
            status.value = "API: nenhum dispositivo configurado."
            return
        }
        val api = SmartThingsApi(config.token.trim())
        val detector = TriggerDetector(slots)
        job = scope.launch {
            status.value = "API: consultando ${detector.deviceIds.size} dispositivo(s)…"
            var errors = 0
            while (isActive) {
                try {
                    for (deviceId in detector.deviceIds) {
                        val detection = detector.process(deviceId, api.readDevice(deviceId))
                        if (detection.resetSwitch) runCatching { api.switchOff(deviceId) }
                        if (detection.events.isNotEmpty()) {
                            withContext(Dispatchers.Main) {
                                detection.events.forEach { sink.submit(it.toCommand(), id) }
                            }
                        }
                    }
                    if (errors > 0) status.value = "API: conectado."
                    errors = 0
                } catch (e: Exception) {
                    errors++
                    status.value = "API: ${e.message ?: e.javaClass.simpleName}"
                    if (e is SmartThingsHttpException && e.code == 401) {
                        delay(30_000)
                        continue
                    }
                }
                delay(if (errors == 0) config.pollIntervalMs.coerceAtLeast(500) else minOf(30_000L, 2000L * errors))
            }
        }
    }

    override fun stop() {
        job?.cancel()
        scope.cancel()
    }
}
