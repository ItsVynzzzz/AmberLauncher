package com.israadev.nuxlauncher.core.desktop

/*
 * Ukuran taskbar Mode Desktop. Tanpa kelas Android supaya aturannya bisa diuji sebagai Kotlin biasa.
 * Semua angka dalam dp; yang memanggil mengubahnya ke piksel.
 */
object DesktopBar {
    const val MIN_HEIGHT = 40
    const val MAX_HEIGHT = 64
    const val DEFAULT_HEIGHT = 48
    const val STEP = 4

    /** Jarak taskbar melayang dari tepi bawah layar. */
    const val FLOAT_MARGIN = 8

    /** Lebar layar minimum agar tombol di tengah tidak menabrak baki kanan; di bawah ini tetap rata kiri. */
    const val CENTER_MIN_WIDTH = 640

    /** Tinggi taskbar yang sah: ditahan di MIN..MAX lalu dibulatkan ke kelipatan [STEP] dari MIN. */
    fun height(raw: Int): Int {
        val c = raw.coerceIn(MIN_HEIGHT, MAX_HEIGHT)
        return MIN_HEIGHT + ((c - MIN_HEIGHT + STEP / 2) / STEP) * STEP
    }

    /** Tinggi yang diambil taskbar dari layar (termasuk jarak bawah bila melayang). Area desktop dihitung dari sini. */
    fun reserved(height: Int, floating: Boolean): Int = height(height) + if (floating) FLOAT_MARGIN else 0

    /** Tombol benar-benar ditaruh di tengah hanya bila diminta dan layarnya cukup lebar. */
    fun canCenter(center: Boolean, widthDp: Float): Boolean = center && widthDp >= CENTER_MIN_WIDTH
}
