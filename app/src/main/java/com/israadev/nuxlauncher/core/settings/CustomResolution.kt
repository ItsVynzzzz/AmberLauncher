package com.israadev.nuxlauncher.core.settings

import android.content.Context
import com.israadev.nuxlauncher.core.models.LauncherSettings
import kotlin.math.roundToInt

/**
 * Mode resolusi "Kustom": pemain mengetik lebar x tinggi gambar game dalam piksel (seperti "Aturan Resolusi:
 * Kustom" di Zalith 2), alih-alih skala persen dari layar. Bila rasionya beda dari layar, gambar melar mengikuti
 * layar; posisi sentuhan dan kursor tetap tepat karena dipetakan per sumbu terhadap ukuran game.
 *
 * Tidak ada pekerjaan tambahan di dalam game: ukuran ini hanya dipakai satu kali saat permukaan game dibuat dan saat
 * diubah dari menu.
 */
object CustomResolution {
    const val MIN_WIDTH = 320
    const val MAX_WIDTH = 4096
    const val MIN_HEIGHT = 240
    const val MAX_HEIGHT = 4096
    const val DEFAULT_WIDTH = 1280
    const val DEFAULT_HEIGHT = 720

    /** Nilai 0 (berkas lama / belum diisi) menjadi ukuran bawaan; selain itu dijepit ke rentang yang diizinkan. */
    fun clampWidth(v: Int): Int = if (v <= 0) DEFAULT_WIDTH else v.coerceIn(MIN_WIDTH, MAX_WIDTH)
    fun clampHeight(v: Int): Int = if (v <= 0) DEFAULT_HEIGHT else v.coerceIn(MIN_HEIGHT, MAX_HEIGHT)

    /**
     * Ukuran buffer game (lebar, tinggi) untuk mode kustom. Game selalu landscape, jadi sisi terpanjang dipakai
     * sebagai lebar. Saat Mode Hemat menyala, ukuran dikecilkan (rasio tetap) sampai tidak melewati batas
     * [PowerSaver.MAX_RESOLUTION] persen dari layar [screenW] x [screenH], sama seperti skala persen.
     */
    fun gameSize(s: LauncherSettings, screenW: Int, screenH: Int): Pair<Int, Int> {
        var w = clampWidth(s.customResWidth)
        var h = clampHeight(s.customResHeight)
        if (h > w) {
            val t = w
            w = h
            h = t
        }
        if (s.powerSaverMode && screenW > 0 && screenH > 0) {
            val cap = PowerSaver.MAX_RESOLUTION / 100f
            val f = minOf(1f, cap * screenW / w, cap * screenH / h)
            if (f < 1f) {
                w = (w * f).roundToInt().coerceAtLeast(64)
                h = (h * f).roundToInt().coerceAtLeast(64)
            }
        }
        return Pair(w, h)
    }

    /**
     * Ukuran awal saat pemain pertama kali memilih mode kustom: sama dengan hasil skala persen saat ini
     * (layar x [ratioPercent]), jadi gambar tidak berubah dulu dan tinggal disetel dari situ.
     */
    fun startingSize(context: Context, ratioPercent: Int): Pair<Int, Int> {
        val dm = context.resources.displayMetrics
        val r = ratioPercent.coerceIn(40, 125) / 100f
        val w = (maxOf(dm.widthPixels, dm.heightPixels) * r).roundToInt()
        val h = (minOf(dm.widthPixels, dm.heightPixels) * r).roundToInt()
        return Pair(w.coerceIn(MIN_WIDTH, MAX_WIDTH), h.coerceIn(MIN_HEIGHT, MAX_HEIGHT))
    }
}
