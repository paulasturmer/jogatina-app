package com.jogatina.app.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jogatina.app.container
import com.jogatina.app.service.ScoreboardService
import com.jogatina.app.ui.theme.isDark
import android.graphics.Color as AndroidColor
import androidx.activity.SystemBarStyle
import com.jogatina.app.ui.theme.JogatinaTheme

enum class Screen { SETUP, SCORE, SETTINGS, SMARTTHINGS }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { AppRoot(this) }
    }

    /** Tela sempre acesa e visível sobre a tela de bloqueio enquanto o placar está aberto. */
    fun setScoreboardMode(enabled: Boolean) {
        if (enabled) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) setShowWhenLocked(enabled)
    }
}

@Composable
private fun AppRoot(activity: MainActivity) {
    val app = activity.container
    val controller = app.controller
    val state by controller.state.collectAsStateWithLifecycle()
    var screen by rememberSaveable { mutableStateOf(if (controller.state.value.isActive) Screen.SCORE else Screen.SETUP) }
    var returnTo by rememberSaveable { mutableStateOf(Screen.SETUP) }
    val context = LocalContext.current

    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    // Serviço em primeiro plano ativo enquanto houver partida.
    LaunchedEffect(state.isActive) {
        if (state.isActive) {
            if (Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            ScoreboardService.start(context)
        } else {
            ScoreboardService.stop(context)
            if (screen == Screen.SCORE) screen = Screen.SETUP
        }
    }

    val onScore = screen == Screen.SCORE
    DisposableEffect(onScore) {
        activity.setScoreboardMode(onScore)
        onDispose { }
    }

    fun openSettings(from: Screen) {
        returnTo = from
        screen = Screen.SETTINGS
    }

    // Ícones da barra de status: claros sobre o placar colorido e no tema escuro.
    val dark = isDark(state.settings.themeMode)
    val lightIcons = dark || onScore
    LaunchedEffect(lightIcons) {
        val style = if (lightIcons) SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        else SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
        activity.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }

    JogatinaTheme(state.settings.themeMode) {
    // O placar ocupa a tela toda; as demais telas respeitam as barras do sistema.
    Box(Modifier.fillMaxSize().then(if (onScore) Modifier else Modifier.safeDrawingPadding())) {
        when (screen) {
            Screen.SETUP -> SetupScreen(
                state = state,
                controller = controller,
                onStart = { screen = Screen.SCORE },
                onContinue = { screen = Screen.SCORE },
                onSettings = { openSettings(Screen.SETUP) },
            )
            Screen.SCORE -> {
                BackHandler { screen = Screen.SETUP }
                ScoreScreen(
                    state = state,
                    controller = controller,
                    screenInput = app.screenInput,
                    simulatedTags = app.simulatedTags,
                    onMenu = { screen = Screen.SETUP },
                    onSettings = { openSettings(Screen.SCORE) },
                )
            }
            Screen.SETTINGS -> {
                BackHandler { screen = returnTo }
                SettingsScreen(
                    state = state,
                    controller = controller,
                    feedbackPlayer = app.feedbackPlayer,
                    onBack = { screen = returnTo },
                    onSmartThings = { screen = Screen.SMARTTHINGS },
                )
            }
            Screen.SMARTTHINGS -> {
                BackHandler { screen = Screen.SETTINGS }
                SmartThingsScreen(state = state, controller = controller, onBack = { screen = Screen.SETTINGS })
            }
        }
    }
    }
}
