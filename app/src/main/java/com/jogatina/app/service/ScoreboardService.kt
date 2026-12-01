package com.jogatina.app.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.jogatina.app.GameUiState
import com.jogatina.app.R
import com.jogatina.app.container
import com.jogatina.app.data.SmartThingsMode
import com.jogatina.app.data.smartthings.SmartThingsPollingSource
import com.jogatina.app.ui.MainActivity
import com.jogatina.domain.Team
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Serviço em primeiro plano ativo durante a partida. Mantém o processo vivo com a tela
 * bloqueada (para som, fala e entradas das tags), mostra o placar na notificação com
 * botões de +1/desfazer e executa a consulta à API do SmartThings, se configurada.
 */
class ScoreboardService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var wakeLock: PowerManager.WakeLock? = null
    private var poller: SmartThingsPollingSource? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
        val controller = container.controller
        startInForeground(buildNotification(controller.state.value))

        // Wake lock parcial: CPU ativa com a tela desligada (consulta à API e fala atrasada).
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Jogatina:placar").apply {
            setReferenceCounted(false)
            acquire(WAKE_LOCK_TIMEOUT_MS)
        }

        scope.launch {
            controller.state.collect { state ->
                if (!state.isActive) {
                    stopSelf()
                } else {
                    NotificationManagerCompat.from(this@ScoreboardService).let { nm ->
                        if (nm.areNotificationsEnabled()) {
                            runCatching { nm.notify(NOTIFICATION_ID, buildNotification(state)) }
                        }
                    }
                }
            }
        }
        scope.launch {
            controller.state.map { it.settings.smartThings }.distinctUntilChanged().collect { cfg ->
                poller?.stop()
                poller = null
                if (cfg.mode == SmartThingsMode.API && cfg.token.isNotBlank()) {
                    poller = SmartThingsPollingSource(cfg, container.smartThingsStatus).also { it.start(controller) }
                }
            }
        }
    }

    private fun startInForeground(notification: android.app.Notification) {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, type)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val input = container.screenInput
        when (intent?.action) {
            ACTION_POINT_1 -> input.addPoint(Team.ONE)
            ACTION_POINT_2 -> input.addPoint(Team.TWO)
            ACTION_UNDO -> input.undoLast()
            ACTION_STOP -> stopSelf()
        }
        if (!container.controller.state.value.isActive) stopSelf()
        return START_STICKY
    }

    override fun onDestroy() {
        poller?.stop()
        scope.cancel()
        wakeLock?.let { if (it.isHeld) it.release() }
        super.onDestroy()
    }

    private fun createChannel() {
        val channel = NotificationChannel(CHANNEL_ID, "Placar ao vivo", NotificationManager.IMPORTANCE_LOW).apply {
            description = "Mostra o placar da partida em andamento"
            setShowBadge(false)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun buildNotification(state: GameUiState): android.app.Notification {
        val s = state.settings
        val score = state.score
        val order = s.displayOrder
        val title = if (score == null) {
            "Jogatina"
        } else {
            val (l, r) = order
            // ● marca quem está sacando.
            fun tag(t: Team) = if (score.server == t) "● " else ""
            "${tag(l)}${s.name(l)}  ${score.pointLabel(l)} × ${score.pointLabel(r)}  ${s.name(r)}${if (score.server == r) " ●" else ""}"
        }
        val text = buildString {
            if (score != null) {
                score.games?.let { append("Games ${it[order[0]]}–${it[order[1]]} · ") }
                append("Sets ${score.setsWon[order[0]]}–${score.setsWon[order[1]]}")
                score.winner?.let { append(" · Vitória de ${s.name(it)}") }
                    ?: append(" · Set ${score.currentSetNumber}")
                score.statusLabel?.let { append(" · $it") }
            }
        }
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_score)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(0, "+1 ${s.team1Name}", action(ACTION_POINT_1, 1))
            .addAction(0, "+1 ${s.team2Name}", action(ACTION_POINT_2, 2))
            .addAction(0, "Desfazer", action(ACTION_UNDO, 3))
            .build()
    }

    private fun action(name: String, code: Int): PendingIntent = PendingIntent.getService(
        this, code, Intent(this, ScoreboardService::class.java).setAction(name),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    companion object {
        private const val CHANNEL_ID = "placar"
        private const val NOTIFICATION_ID = 21
        private const val WAKE_LOCK_TIMEOUT_MS = 4 * 60 * 60 * 1000L
        const val ACTION_POINT_1 = "com.jogatina.app.POINT_1"
        const val ACTION_POINT_2 = "com.jogatina.app.POINT_2"
        const val ACTION_UNDO = "com.jogatina.app.UNDO"
        const val ACTION_STOP = "com.jogatina.app.STOP"

        fun start(context: Context) {
            runCatching {
                ContextCompat.startForegroundService(context, Intent(context, ScoreboardService::class.java))
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, ScoreboardService::class.java))
        }
    }
}
