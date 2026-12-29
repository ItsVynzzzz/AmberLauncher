package com.israadev.nuxlauncher.core.perf

import android.content.Context
import com.israadev.nuxlauncher.core.game.MCOptions
import java.io.File
import java.util.Locale

/**
 * Dua data yang menentukan beban per frame dan tidak terlihat di log lain, supaya penurunan FPS bisa dilacak ke
 * sebabnya dan tidak ditebak:
 *
 * - Opsi game yang benar-benar berlaku (options.txt setelah diedit launcher). Launcher hanya mengisi nilai hemat
 *   bila kuncinya belum ada, jadi instance lama bisa saja masih memakai jarak render besar dari awal dibuat.
 * - Ukuran cache shader. Cache shader GPU milik driver tersimpan di code_cache aplikasi, yang oleh Android
 *   DIHAPUS setiap kali aplikasi diperbarui; setelah itu semua shader dikompilasi ulang oleh driver di thread
 *   render, yang terasa sebagai FPS rendah dan patah-patah sampai cache terisi lagi. Cache terjemahan shader
 *   MobileGlues (glsl_cache.tmp) ada di files/ dan tidak ikut terhapus.
 */
object GameDiag {
    private val OPTION_KEYS = listOf(
        "renderDistance", "simulationDistance", "graphicsMode", "particles", "entityDistanceScaling",
        "biomeBlendRadius", "maxFps", "enableVsync", "ao", "mipmapLevels", "clouds", "entityShadows"
    )

    /** Satu baris berisi nilai opsi game yang berlaku; "-" bila kuncinya tidak ada di options.txt. */
    fun effectiveOptions(): String =
        OPTION_KEYS.joinToString(" ") { key -> "$key=${MCOptions.get(key) ?: "-"}" }

    private fun kb(bytes: Long): String = String.format(Locale.US, "%.1f MB", bytes / 1024.0 / 1024.0)

    private fun sizeOf(file: File): String =
        if (file.isFile) kb(file.length()) else "tidak ada"

    /**
     * Ukuran cache shader: cache shader GPU driver dan Skia (di code_cache, dihapus saat pembaruan aplikasi) serta
     * cache terjemahan MobileGlues. Dipanggil saat game dimulai dan saat berhenti; bila angka "driver GPU" saat mulai
     * kecil lalu membesar selama sesi, driver sedang mengompilasi ulang shader.
     */
    fun shaderCacheSummary(context: Context): String = try {
        val code = context.codeCacheDir
        val driver = File(code, "com.android.opengl.shaders_cache")
        val skia = File(code, "com.android.skia.shaders_cache")
        val mg = File(context.filesDir, "mobileglues/glsl_cache.tmp")
        "cache driver GPU ${sizeOf(driver)}, Skia ${sizeOf(skia)}, terjemahan MobileGlues ${sizeOf(mg)}"
    } catch (_: Throwable) {
        "cache shader tidak terbaca"
    }
}
