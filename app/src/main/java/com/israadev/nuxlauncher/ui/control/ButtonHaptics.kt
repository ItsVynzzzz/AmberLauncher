package com.israadev.nuxlauncher.ui.control

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.israadev.nuxlauncher.core.settings.SettingsManager

/**
 * Getar singkat tiap tombol layar ditekan (Pengaturan > Kontrol > Sentuh > "Getar saat tombol ditekan").
 *
 * Bawaan MATI. Saat mati, [tick] hanya membaca satu nilai Boolean lalu kembali: tidak ada getaran, tidak ada
 * alokasi, tidak ada pekerjaan lain di jalur sentuhan game. Saat nyala, satu panggilan getar per jari yang
 * menyentuh tombol (bukan saat jari bergeser atau melepas), dengan efek getar yang dibuat sekali dan dipakai ulang.
 */
object ButtonHaptics {
    const val MIN_MS = 5
    const val MAX_MS = 60
    const val DEFAULT_MS = 20

    // Dua sentuhan hampir bersamaan (dua jari) cukup satu getaran; juga menjaga panggilan ke sistem tetap jarang.
    private const val MIN_GAP_MS = 25L

    private var vibrator: Vibrator? = null
    private var effect: VibrationEffect? = null
    private var effectMs = 0
    private var lastTickAt = 0L

    /** Menyimpan layanan getar sistem (sekali). Aman dipanggil berulang dan dari thread mana pun. */
    fun bind(context: Context) {
        if (vibrator != null) return
        try {
            val app = context.applicationContext
            vibrator = if (Build.VERSION.SDK_INT >= 31) {
                app.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                app.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        } catch (_: Throwable) {
            vibrator = null
        }
    }

    /** Dipanggil saat sebuah tombol layar baru disentuh. Tidak melakukan apa pun bila fitur dimatikan. */
    fun tick() {
        val s = SettingsManager.settings.value
        if (!s.buttonHaptics) return
        val now = SystemClock.uptimeMillis()
        if (now - lastTickAt < MIN_GAP_MS) return
        lastTickAt = now
        vibrate(s.buttonHapticMs)
    }

    /** Getar contoh untuk layar Pengaturan (saat sakelar dinyalakan atau lama getar diubah). */
    fun preview(context: Context, ms: Int) {
        bind(context)
        vibrate(ms)
    }

    private fun vibrate(rawMs: Int) {
        val v = vibrator ?: return
        val ms = rawMs.coerceIn(MIN_MS, MAX_MS)
        try {
            var e = effect
            if (e == null || effectMs != ms) {
                e = VibrationEffect.createOneShot(ms.toLong(), VibrationEffect.DEFAULT_AMPLITUDE)
                effect = e
                effectMs = ms
            }
            v.vibrate(e)
        } catch (_: Throwable) {
            // Perangkat tanpa motor getar atau layanan sedang tidak tersedia: tombol tetap bekerja tanpa getar.
        }
    }
}
