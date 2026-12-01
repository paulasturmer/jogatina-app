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
class SmartThingsNotificationSource(private val config: () -> SmartThingsConfig) : InputSource {
    override val id = "smartthings"
    private var sink: InputSink? = null
    private val seen = ArrayDeque<String>()

    override fun start(sink: InputSink) { this.sink = sink }
    override fun stop() { sink = null }

    /** @return true se a notificação foi reconhecida e consumida. */
    fun onNotification(packageName: String, key: String, postTime: Long, texts: List<CharSequence?>): Boolean {
        val cfg = config()
        if (cfg.mode != SmartThingsMode.NOTIFICATIONS) return false
        if (!cfg.acceptAnyApp && packageName !in SMARTTHINGS_PACKAGES) return false
        val event = texts.firstNotNullOfOrNull { TagMessageParser.parse(it) } ?: return false
        val dedupeKey = "$key@$postTime"
        synchronized(seen) {
            if (dedupeKey in seen) return true
            seen.addLast(dedupeKey)
            while (seen.size > 50) seen.removeFirst()
        }
        sink?.submit(event.toCommand(), id)
        return true
    }

    companion object {
        val SMARTTHINGS_PACKAGES = setOf("com.samsung.android.oneconnect")
    }
}

/** Serviço do sistema que recebe as notificações (o usuário precisa conceder acesso). */
class SmartThingsNotificationListener : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName) return
        val n = sbn.notification ?: return
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        val extras = n.extras
        val texts = listOf(
            extras.getCharSequence(Notification.EXTRA_TEXT),
            extras.getCharSequence(Notification.EXTRA_BIG_TEXT),
            extras.getCharSequence(Notification.EXTRA_TITLE),
            n.tickerText,
        )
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
