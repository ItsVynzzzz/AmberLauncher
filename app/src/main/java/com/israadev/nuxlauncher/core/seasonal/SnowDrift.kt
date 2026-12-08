package com.israadev.nuxlauncher.core.seasonal

import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Bentuk tumpukan salju di tepi atas sebuah permukaan UI (tombol, bar, jendela, taskbar), seperti salju yang menumpuk di
 * atas jendela. Hanya hitungan geometri, tanpa kelas Android, supaya bentuknya bisa diuji dan dipratinjau sebagai
 * Kotlin biasa. Semua ukuran dalam piksel; [unit] = piksel per dp (gelombang gundukan ditentukan dalam dp supaya
 * tampak sama di semua kepadatan layar).
 *
 * Sumbu y ke bawah. Titik (x, 0) adalah tepi atas permukaan; tumpukan duduk DI ATAS tepi itu (y negatif).
 */
object SnowDrift {
    /** Jarak antar titik contoh sepanjang tepi, dalam dp. */
    const val STEP_DP = 2.5f

    /** Seberapa dalam tumpukan menyusup ke dalam permukaan (dp), supaya terlihat menempel, bukan melayang. */
    const val OVERLAP_DP = 1.3f

    /** Jumlah titik contoh untuk lebar [width] (px). */
    fun sampleCount(width: Float, unit: Float): Int = max(2, (width / (STEP_DP * unit)).toInt() + 2)

    /**
     * Tinggi garis tepi atas permukaan di posisi [x]: 0 di bagian datar, melengkung turun di sudut bulat berjari-jari
     * [radius] (pil: radius = setengah tinggi).
     */
    fun contourY(x: Float, width: Float, radius: Float): Float {
        if (radius <= 0f) return 0f
        val dist = min(x, width - x).coerceAtLeast(0f)
        if (dist >= radius) return 0f
        val dx = radius - dist
        return radius - sqrt(max(radius * radius - dx * dx, 0f))
    }

    /** 0..1: tumpukan menipis ke nol menuju ujung supaya tidak menjuntai di sudut bulat. */
    fun taper(x: Float, width: Float, radius: Float, unit: Float): Float {
        val dist = min(x, width - x).coerceAtLeast(0f)
        val start = if (radius > 0f) 0.3f * radius else 0f
        val end = if (radius > 0f) 1.15f * radius else 9f * unit
        if (end <= start) return 1f
        val t = ((dist - start) / (end - start)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    /** Ketebalan tumpukan (px) di posisi [x]; [seed] membuat tiap permukaan punya gundukan yang berbeda. */
    fun thickness(x: Float, width: Float, radius: Float, depth: Float, unit: Float, seed: Int): Float {
        val u = x / unit
        val p1 = seed * 1.7f
        val p2 = seed * 2.9f + 1.3f
        var lump = 0.62f + 0.22f * sin(u * 0.14f + p1) + 0.16f * sin(u * 0.33f + p2) + 0.08f * sin(u * 0.71f + p1 * 2f)
        lump = lump.coerceIn(0.3f, 1f)
        return depth * lump * taper(x, width, radius, unit)
    }
}
