package com.jogatina.app.feedback

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import android.util.Log
import com.jogatina.app.FeedbackOutput
import com.jogatina.app.data.AppSettings
import com.jogatina.domain.Feedback
import java.util.Locale

/**
 * Toca som, vibra e fala. Funciona com a tela bloqueada enquanto o processo estiver vivo,
 * o que é garantido pelo serviço em primeiro plano durante a partida.
 */
class AndroidFeedbackPlayer(context: Context) : FeedbackOutput {
    private val appContext = context.applicationContext
    private val thread = HandlerThread("jogatina-audio").apply { start() }
    private val handler = Handler(thread.looper)
    private val audioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private val pendingSpeech = mutableListOf<String>()

    private val vibrator: Vibrator? by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    init {
        handler.post { initTts() }
    }

    private fun initTts() {
        tts = TextToSpeech(appContext) { status ->
            handler.post {
                if (status == TextToSpeech.SUCCESS) {
                    val engine = tts ?: return@post
                    val result = engine.setLanguage(Locale.forLanguageTag("pt-BR"))
                    if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                        Log.w(TAG, "Voz pt-BR indisponível; usando o idioma padrão do TTS")
                    }
                    engine.setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build(),
                    )
                    ttsReady = true
                    pendingSpeech.forEach { speakNow(it) }
                    pendingSpeech.clear()
                } else {
                    Log.w(TAG, "TextToSpeech não inicializou: $status")
                }
            }
        }
    }

    override fun play(feedback: List<Feedback>, settings: AppSettings) {
        var speechDelay = 0L
        for (f in feedback) {
            val cue = when (f) {
                Feedback.SetEndSound -> ToneSynth.Cue.SET_END
                Feedback.MatchEndSound -> ToneSynth.Cue.MATCH_END
                Feedback.SideSwitchSound -> ToneSynth.Cue.SIDE_SWITCH
                Feedback.PointSound -> ToneSynth.Cue.POINT
                else -> null
            }
            if (cue != null) {
                val isPoint = cue == ToneSynth.Cue.POINT
                val enabled = !settings.muted && settings.soundVolume > 0f &&
                    (if (isPoint) settings.pointSoundEnabled else settings.soundEnabled)
                if (enabled) {
                    // O som do ponto é mais discreto: 35% do volume configurado.
                    playCue(cue, if (isPoint) settings.soundVolume * 0.35f else settings.soundVolume)
                    speechDelay = maxOf(speechDelay, ToneSynth.durationMs(cue) + if (isPoint) 60 else 150)
                }
                if (settings.vibrationEnabled && !isPoint) vibrate(cue)
            }
            if (f is Feedback.Speak && settings.speechEnabled && !settings.muted) {
                // A fala vem depois do som, para não sobrepor.
                handler.postDelayed({ speak(f.text) }, speechDelay)
            }
        }
    }

    fun playCue(cue: ToneSynth.Cue, volume: Float) {
        handler.post {
            runCatching {
                val pcm = ToneSynth.render(cue)
                val track = AudioTrack.Builder()
                    .setAudioAttributes(audioAttributes)
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(ToneSynth.SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build(),
                    )
                    .setBufferSizeInBytes(pcm.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(pcm, 0, pcm.size)
                track.setVolume(volume.coerceIn(0f, 1f))
                track.play()
                handler.postDelayed({ runCatching { track.stop() }; track.release() }, ToneSynth.durationMs(cue) + 300)
            }.onFailure { Log.w(TAG, "Falha ao tocar som", it) }
        }
    }

    private fun vibrate(cue: ToneSynth.Cue) {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        val pattern = when (cue) {
            ToneSynth.Cue.SET_END -> longArrayOf(0, 250, 120, 250)
            ToneSynth.Cue.MATCH_END -> longArrayOf(0, 400, 150, 400, 150, 900)
            ToneSynth.Cue.SIDE_SWITCH -> longArrayOf(0, 150, 100, 150, 100, 150)
            ToneSynth.Cue.POINT -> return
        }
        runCatching { v.vibrate(VibrationEffect.createWaveform(pattern, -1)) }
    }

    fun speak(text: String) = handler.post {
        if (ttsReady) speakNow(text) else pendingSpeech += text
    }

    private fun speakNow(text: String) {
        // QUEUE_FLUSH: se vários pontos chegam rápido, fala só o placar mais recente.
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "jogatina-${System.nanoTime()}")
    }

    private companion object {
        const val TAG = "JogatinaFeedback"
    }
}
