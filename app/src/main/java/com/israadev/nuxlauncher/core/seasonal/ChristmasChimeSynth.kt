package com.israadev.nuxlauncher.core.seasonal

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sin

/*
 * Suara sambutan Natal dibuat sendiri (tanpa berkas audio, jadi tidak menambah ukuran aplikasi): nada lonceng dari
 * beberapa nada harmonik yang meredup, melodi pembuka "Jingle Bells" (lagu domain publik), gemerincing lonceng kereta
 * salju, lalu denting naik kecil saat gembok terbuka. Tanpa kelas Android supaya bisa diuji sebagai Kotlin biasa.
 *
 * Jadwal (detik sejak suara mulai) dipakai juga oleh animasi: akor akhir jatuh di ~2.5 dtk, denting buka gembok di ~3.9 dtk.
 */
object ChristmasChimeSynth {
    const val SAMPLE_RATE = 22_050

    /** Awal denting buka gembok (detik); animasi gembok dijadwalkan agar puncaknya jatuh sekitar 0,15 dtk sesudahnya. */
    const val UNLOCK_AT = 3.85f

    private const val MELODY_START = 0.25f
    private const val QUARTER = 0.2f
    private const val TAIL = 1.5f

    // Nada (Hz).
    private const val C5 = 523.25
    private const val D5 = 587.33
    private const val E5 = 659.25
    private const val G5 = 783.99
    private const val C6 = 1046.5
    private const val E6 = 1318.5
    private const val G6 = 1568.0
    private const val C7 = 2093.0

    private class Note(val atSec: Float, val freq: Double, val lengthSec: Float, val gain: Float)

    /** Awal nada dalam hitungan ketukan (seperempat): E E E- | E E E- | E G C. D | E-. */
    private val melody: List<Note> = run {
        val seq = arrayOf(
            doubleArrayOf(0.0, E5, 1.0), doubleArrayOf(1.0, E5, 1.0), doubleArrayOf(2.0, E5, 2.0),
            doubleArrayOf(4.0, E5, 1.0), doubleArrayOf(5.0, E5, 1.0), doubleArrayOf(6.0, E5, 2.0),
            doubleArrayOf(8.0, E5, 1.0), doubleArrayOf(9.0, G5, 1.0), doubleArrayOf(10.0, C5, 1.5), doubleArrayOf(11.5, D5, 0.5)
        )
        val list = ArrayList<Note>()
        for (n in seq) list.add(Note(MELODY_START + (n[0] * QUARTER).toFloat(), n[1], (n[2] * QUARTER).toFloat(), 0.8f))
        val endAt = MELODY_START + 12f * QUARTER
        // Akor penutup C-E-G yang dibiarkan berdering.
        list.add(Note(endAt, E5, 2.0f, 0.85f))
        list.add(Note(endAt, C5, 2.0f, 0.55f))
        list.add(Note(endAt, G5, 2.0f, 0.55f))
        list
    }

    private val unlockArpeggio: List<Note> = listOf(
        Note(UNLOCK_AT, C6, 0.3f, 0.45f),
        Note(UNLOCK_AT + 0.07f, E6, 0.3f, 0.45f),
        Note(UNLOCK_AT + 0.14f, G6, 0.3f, 0.45f),
        Note(UNLOCK_AT + 0.21f, C7, 0.6f, 0.5f)
    )

    /** Panjang total dalam detik. */
    val durationSec: Float = (UNLOCK_AT + 0.21f + 0.6f + TAIL)

    // Rasio harmonik dan bobotnya untuk timbre lonceng (bagian atas meredup lebih cepat).
    private val partialRatio = doubleArrayOf(1.0, 2.0, 2.76, 5.4)
    private val partialAmp = doubleArrayOf(1.0, 0.5, 0.33, 0.15)

    /** Membuat suara penuh: PCM 16-bit mono, puncaknya sekitar 70% skala penuh. */
    fun render(sampleRate: Int = SAMPLE_RATE): ShortArray {
        val total = (durationSec * sampleRate).toInt() + 1
        val mix = FloatArray(total)

        for (n in melody) addBell(mix, sampleRate, n)
        for (n in unlockArpeggio) addBell(mix, sampleRate, n)
        // Gemerincing lonceng kereta di awal, saat akor penutup, dan saat gembok terbuka.
        addJingleNoise(mix, sampleRate, MELODY_START, 0.10f)
        addJingleNoise(mix, sampleRate, MELODY_START + 12f * QUARTER, 0.12f)
        addJingleNoise(mix, sampleRate, UNLOCK_AT + 0.21f, 0.12f)

        var peak = 0f
        for (v in mix) peak = maxOf(peak, abs(v))
        val scale = if (peak > 0f) 0.7f * 32767f / peak else 0f
        // Pelan-pelan hilang di ujung supaya tidak berklik.
        val fade = (0.08f * sampleRate).toInt().coerceAtLeast(1)
        val out = ShortArray(total)
        for (i in 0 until total) {
            val tailGain = if (i > total - fade) (total - i).toFloat() / fade else 1f
            out[i] = (mix[i] * scale * tailGain).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    /** Satu nada lonceng: awal tajam (3 md), lalu meredup; masing-masing harmonik punya peredam sendiri. */
    private fun addBell(mix: FloatArray, sampleRate: Int, note: Note) {
        val start = (note.atSec * sampleRate).toInt()
        // Nada lebih panjang berdering lebih lama; yang pendek tetap dibiarkan berdering sebentar (dering lonceng).
        val ringSec = note.lengthSec + 0.9f
        val count = minOf((ringSec * sampleRate).toInt(), mix.size - start)
        if (count <= 0) return
        val attack = (0.003f * sampleRate).toInt().coerceAtLeast(1)
        // Peredam: amplitudenya turun ke ~0,1% dalam ringSec untuk dasar, lebih cepat untuk harmonik atas.
        val baseDecay = ln(1000.0) / ringSec
        for (p in partialRatio.indices) {
            val freq = note.freq * partialRatio[p]
            if (freq > sampleRate / 2.2) continue
            val step = 2.0 * PI * freq / sampleRate
            val cd = cos(step)
            val sd = sin(step)
            var c = 1.0
            var s = 0.0
            val decayPerSample = exp(-(baseDecay * (1.0 + 0.9 * p)) / sampleRate)
            var env = 1.0
            val amp = partialAmp[p] * note.gain
            for (i in 0 until count) {
                val a = if (i < attack) i.toFloat() / attack else 1f
                mix[start + i] += (s * env * amp * a).toFloat()
                // Putar fasor tanpa memanggil sin/cos tiap sampel.
                val nc = c * cd - s * sd
                s = s * cd + c * sd
                c = nc
                env *= decayPerSample
            }
        }
    }

    /** Semburan derau yang disaring ke frekuensi tinggi (selisih sampel) dan meredup cepat: bunyi gemerincing. */
    private fun addJingleNoise(mix: FloatArray, sampleRate: Int, atSec: Float, gain: Float) {
        val start = (atSec * sampleRate).toInt()
        val count = minOf((0.16f * sampleRate).toInt(), mix.size - start)
        if (count <= 1) return
        var seed = 12345L + start
        var prev = 0f
        val decay = exp(-ln(100.0) / count)
        var env = 1.0
        for (i in 0 until count) {
            seed = (seed * 1103515245L + 12345L) and 0x7fffffffL
            val noise = (seed / 1073741824.0f) - 1f // -1..1
            val hp = noise - prev
            prev = noise
            mix[start + i] += (hp * env * gain).toFloat()
            env *= decay
        }
    }
}
