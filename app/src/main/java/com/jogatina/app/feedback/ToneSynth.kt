package com.jogatina.app.feedback

import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/** Gera sons curtos em PCM 16 bits (sem arquivos de áudio no APK). */
object ToneSynth {
    const val SAMPLE_RATE = 44_100

    data class Note(val freq: Double, val ms: Int, val gapMs: Int = 30)

    enum class Cue(val notes: List<Note>) {
        /** Fim de set: dois toques ascendentes, curto (~0,4 s). */
        SET_END(listOf(Note(880.0, 160), Note(1318.5, 220))),
        /** Fim da partida: fanfarra mais longa (~1,6 s). */
        MATCH_END(
            listOf(
                Note(523.25, 180), Note(659.25, 180), Note(783.99, 180),
                Note(1046.5, 320), Note(783.99, 160), Note(1046.5, 600, 0),
            ),
        ),
        /** Ponto marcado: um toque curto e suave. */
        POINT(listOf(Note(1568.0, 55, 0))),
        /** Troca de lado: três bipes iguais. */
        SIDE_SWITCH(listOf(Note(660.0, 120, 90), Note(660.0, 120, 90), Note(660.0, 120))),
    }

    fun durationMs(cue: Cue): Long = cue.notes.sumOf { it.ms + it.gapMs }.toLong()

    fun render(cue: Cue): ShortArray {
        val total = cue.notes.sumOf { samples(it.ms) + samples(it.gapMs) }
        val out = ShortArray(total)
        var pos = 0
        for (note in cue.notes) {
            val n = samples(note.ms)
            val attack = min(n / 10, samples(8))
            for (i in 0 until n) {
                val t = i.toDouble() / SAMPLE_RATE
                // Envelope: ataque rápido e decaimento suave, evita estalos.
                val env = if (i < attack) i.toDouble() / attack else 1.0 - (i - attack).toDouble() / (n - attack) * 0.85
                val v = sin(2 * PI * note.freq * t) * 0.8 + sin(4 * PI * note.freq * t) * 0.15
                out[pos + i] = (v * env * Short.MAX_VALUE * 0.9).toInt().toShort()
            }
            pos += n + samples(note.gapMs)
        }
        return out
    }

    private fun samples(ms: Int) = SAMPLE_RATE * ms / 1000
}
