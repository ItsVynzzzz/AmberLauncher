package com.israadev.nuxlauncher.core.controls

import android.content.res.Resources
import kotlin.math.sqrt

/**
 * Penyetelan gerak kamera dari sentuhan supaya terasa sama di layar yang berbeda.
 *
 * Dulu geseran jari dikirim ke game dalam piksel layar mentah. Layar FHD+ yang rapat (mis. 420 dpi) memberi
 * hampir 1,5 kali lebih banyak piksel dibanding layar HD+ (mis. 320 dpi) untuk gesekan yang sama panjangnya,
 * jadi kamera terasa terlalu ringan di layar yang rapat. Sama seperti game FPS seluler pada umumnya, geseran
 * kini diukur menurut ukuran fisik layar (dp), bukan piksel.
 */
internal object LookTuning {
    /** Layar acuan 320 dpi (density 2,0), kepadatan umum HP HD+. Di layar acuan, rasanya tidak berubah. */
    private const val REFERENCE_DENSITY = 2f

    /** Pengali geseran piksel: 1 di layar acuan, lebih kecil di layar yang lebih rapat. 1 bila dimatikan. */
    fun densityFactor(density: Float, enabled: Boolean): Float =
        if (enabled && density > 0.5f) (REFERENCE_DENSITY / density).coerceIn(0.5f, 1.6f) else 1f

    /** Sama seperti [densityFactor], memakai kepadatan layar HP ini; murah dipanggil tiap gerakan. */
    fun factor(enabled: Boolean): Float =
        densityFactor(Resources.getSystem().displayMetrics.density, enabled)
}

/**
 * Menyaring gerak kamera dari satu jari. Dua gangguan yang khas di layar yang sangat responsif:
 *  - jari diam tetapi melaporkan getaran kecil (satu-dua piksel) ratusan kali per detik, sehingga kamera
 *    bergetar. Gerak kecil dikumpulkan dulu dan baru dikirim bila sudah melewati batas ([bandPx]); gerak yang
 *    nyata (geseran) langsung lewat, dan getaran yang bolak-balik saling menghapus sendiri.
 *  - saat jari lain turun atau naik (mis. menekan tombol pukul), bidang sentuh jari kamera ikut bergeser dan
 *    kamera meloncat. Selama sekejap setelah jumlah jari berubah, loncatan dibuang kalau jari kamera tadinya
 *    diam; kalau jari sedang menggeser kamera dengan sengaja, geraknya tidak diganggu.
 *
 * Hanya dipakai dari satu thread (thread sentuh), tanpa alokasi per kejadian.
 */
internal class LookJitterFilter {
    var outX = 0f
        private set
    var outY = 0f
        private set

    private var accX = 0f
    private var accY = 0f
    private var pointers = 0
    private var holdUntilMs = 0L
    private var lastMs = 0L

    /** Kecepatan geser terhaluskan, piksel per milidetik. */
    private var speed = 0f

    fun reset() {
        accX = 0f
        accY = 0f
        speed = 0f
    }

    /** Dipanggil tiap kejadian sentuh dengan jumlah jari yang menempel (sesudah kejadian itu). */
    fun onPointers(count: Int, nowMs: Long) {
        if (count != pointers) {
            if (pointers > 0 && count > 0) holdUntilMs = nowMs + HOLD_MS
            pointers = count
        }
    }

    /**
     * Memproses satu gerakan. Bila mengembalikan true, kirim ([outX], [outY]) ke kamera; bila false, abaikan.
     * [filterOn] false = teruskan apa adanya.
     */
    fun accept(dx: Float, dy: Float, nowMs: Long, bandPx: Float, filterOn: Boolean): Boolean {
        val gap = nowMs - lastMs
        lastMs = nowMs
        if (!filterOn) {
            outX = dx
            outY = dy
            return true
        }
        // Lama tidak ada gerakan: jari dianggap diam, kecepatan lama sudah tidak berlaku.
        if (gap > STALE_MS) speed = 0f
        if (nowMs < holdUntilMs && speed < STILL_PX_PER_MS) {
            // Jari kamera tadinya diam lalu jari lain menekan: ini loncatan akibat bidang sentuh, bukan bidikan.
            accX = 0f
            accY = 0f
            return false
        }
        val dist = sqrt(dx * dx + dy * dy)
        val dt = gap.coerceIn(1L, 50L).toFloat()
        speed = speed * 0.6f + (dist / dt) * 0.4f
        accX += dx
        accY += dy
        if (sqrt(accX * accX + accY * accY) < bandPx) return false
        outX = accX
        outY = accY
        accX = 0f
        accY = 0f
        return true
    }

    private companion object {
        /** Lama gerak kecil dibuang setelah jumlah jari berubah. */
        const val HOLD_MS = 70L

        /** Di bawah ini (sekitar 40 piksel per detik) jari dianggap diam. */
        const val STILL_PX_PER_MS = 0.04f

        /** Tanpa gerakan selama ini, kecepatan terakhir dilupakan. */
        const val STALE_MS = 120L
    }
}
