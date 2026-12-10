package com.appsc.prep.data

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * The app's sound effects, made in code (no sound files): short bell-like notes for a right answer, a soft low buzz
 * for a wrong one, a rising arpeggio for a level, a sparkle for a badge... [pcm] gives 16-bit mono samples at [RATE]
 * for the platform to play. The reader can mute them all (ProgressStore.soundOn).
 */
enum class Sfx { TAP, RIGHT, WRONG, COMBO, LEVEL, BADGE, QUEST, LUCKY, FLIP }

object SfxSynth {
    const val RATE = 22_050

    private class Note(val hz: Double, val at: Double, val len: Double, val vol: Double = 0.5, val bell: Boolean = true, val decay: Double = 6.0)

    private fun notes(s: Sfx): List<Note> = when (s) {
        Sfx.TAP -> listOf(Note(1800.0, 0.0, 0.03, 0.18, bell = false, decay = 60.0))
        Sfx.FLIP -> listOf(Note(900.0, 0.0, 0.05, 0.15, bell = false, decay = 40.0), Note(1350.0, 0.03, 0.05, 0.12, bell = false, decay = 40.0))
        Sfx.RIGHT -> listOf(Note(1046.5, 0.0, 0.16, 0.45), Note(1568.0, 0.08, 0.30, 0.45))
        Sfx.WRONG -> listOf(Note(196.0, 0.0, 0.22, 0.35, bell = false, decay = 9.0), Note(155.6, 0.09, 0.22, 0.3, bell = false, decay = 9.0))
        Sfx.COMBO -> listOf(Note(1046.5, 0.0, 0.12, 0.4), Note(1318.5, 0.06, 0.12, 0.4), Note(1568.0, 0.12, 0.12, 0.4), Note(2093.0, 0.18, 0.35, 0.4))
        Sfx.LEVEL -> listOf(523.3, 659.3, 784.0, 1046.5, 1318.5, 1568.0).mapIndexed { i, f -> Note(f, i * 0.09, if (i == 5) 0.9 else 0.25, 0.4, decay = 3.5) } +
            Note(1046.5, 0.54, 0.9, 0.3, decay = 3.0)
        Sfx.BADGE -> listOf(2093.0, 2637.0, 3136.0, 2637.0, 3520.0).mapIndexed { i, f -> Note(f, i * 0.06, 0.4, 0.25, decay = 7.0) } +
            Note(1046.5, 0.0, 0.7, 0.3, decay = 4.0)
        Sfx.QUEST -> listOf(Note(784.0, 0.0, 0.14, 0.4), Note(784.0, 0.12, 0.10, 0.35), Note(1046.5, 0.22, 0.55, 0.45, decay = 4.0), Note(1318.5, 0.22, 0.55, 0.25, decay = 4.0))
        Sfx.LUCKY -> (0 until 8).map { i -> Note(1046.5 * Math.pow(2.0, i / 7.0), i * 0.035, 0.18, 0.28, decay = 10.0) }
    }

    /** The sound as samples. */
    fun pcm(s: Sfx): ShortArray {
        val ns = notes(s)
        val end = ns.maxOf { it.at + it.len } + 0.02
        val out = DoubleArray((end * RATE).toInt())
        for (n in ns) {
            val start = (n.at * RATE).toInt()
            val len = (n.len * RATE).toInt()
            for (i in 0 until len) {
                val t = i.toDouble() / RATE
                val env = minOf(1.0, t / 0.004) * exp(-n.decay * t) // quick attack, natural fade
                val w = 2 * PI * n.hz * t
                val v = if (n.bell) sin(w) + 0.35 * sin(2 * w) + 0.12 * sin(3.01 * w) // a bell: a few overtones
                else sin(w) + 0.3 * sin(3 * w) // softer, hollow (the wrong buzz, the clicks)
                val k = start + i
                if (k < out.size) out[k] += n.vol * env * v
            }
        }
        // each sound at its own loudness: the clicks soft, the rewards fuller
        val peak = out.maxOf { kotlin.math.abs(it) }.coerceAtLeast(1e-6)
        val loud = when (s) { Sfx.TAP, Sfx.FLIP -> 0.4; Sfx.WRONG -> 0.55; else -> 0.7 }
        return ShortArray(out.size) { (out[it] / peak * loud * Short.MAX_VALUE).toInt().toShort() }
    }
}
