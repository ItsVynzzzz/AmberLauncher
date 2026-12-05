package com.israadev.nuxlauncher.core.controls

import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Aturan tampilan tombol kontrol yang dipakai bersama: gambar di game dan editor ([com.israadev.nuxlauncher.ui.control.ControlSkin]),
 * terjemahan ke mesin Rust, dan pemilih warna di dialog. Murni logika (tanpa Android dan Compose) supaya mudah diuji.
 */
object ControlLook {
    /**
     * Kejelasan di bawah angka ini membuat seluruh tombol (isian, garis, ikon) memudar lurus sampai hilang di 0%.
     * Angka ini sama dengan batas bawah lama (15%), jadi dari 15% ke atas tampilan persis seperti sebelum ada pilihan
     * 0%, termasuk saat dikali "Opasitas tombol" di menu dalam game.
     */
    const val FADE_BELOW = 0.15f

    /** Nilai [com.israadev.nuxlauncher.core.controls.models.CustomControlButton.color] untuk "warna bawaan". */
    const val NO_COLOR = 0

    /**
     * Seberapa terlihat tombol, 0 (hilang, tapi tetap bisa disentuh) sampai 1 (tampilan penuh). Tombol sistem
     * (menu, FPS, keyboard) tidak pernah memudar supaya menunya selalu terlihat.
     */
    fun fade(opacity: Float, isSystem: Boolean = false): Float =
        if (isSystem || opacity.isNaN()) 1f else (opacity / FADE_BELOW).coerceIn(0f, 1f)

    /** Warna yang tersimpan dibuat baku: 0 = bawaan, selain itu alfanya selalu penuh. */
    fun normalizeColor(argb: Int): Int = if (argb == NO_COLOR) NO_COLOR else argb or (0xFF shl 24)

    /** Warna terang (mis. kuning, putih): isi ikon di atasnya harus gelap supaya terbaca. */
    fun isLight(argb: Int): Boolean {
        val r = (argb shr 16) and 0xFF
        val g = (argb shr 8) and 0xFF
        val b = argb and 0xFF
        return (0.299f * r + 0.587f * g + 0.114f * b) / 255f > 0.6f
    }

    /** Campuran [argb] dengan putih: [amount] 0 = tetap, 1 = putih. */
    fun lighten(argb: Int, amount: Float): Int {
        val t = amount.coerceIn(0f, 1f)
        fun mix(c: Int): Int = (c + (255 - c) * t).roundToInt().coerceIn(0, 255)
        val r = mix((argb shr 16) and 0xFF)
        val g = mix((argb shr 8) and 0xFF)
        val b = mix(argb and 0xFF)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    /** Tulisan warna untuk ditampilkan, mis. "#EF5350". */
    fun hex(argb: Int): String = "#" + (argb and 0xFFFFFF).toString(16).uppercase().padStart(6, '0')

    /** Nuansa (0..360), kepekatan (0..1), dan terang (0..1) dari sebuah warna. */
    fun toHsv(argb: Int): FloatArray {
        val r = ((argb shr 16) and 0xFF) / 255f
        val g = ((argb shr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        val hi = max(r, max(g, b))
        val lo = min(r, min(g, b))
        val delta = hi - lo
        val hue = when {
            delta <= 0f -> 0f
            hi == r -> 60f * (((g - b) / delta) % 6f)
            hi == g -> 60f * ((b - r) / delta + 2f)
            else -> 60f * ((r - g) / delta + 4f)
        }
        return floatArrayOf((hue + 360f) % 360f, if (hi <= 0f) 0f else delta / hi, hi)
    }

    /** Kebalikan [toHsv]; hasilnya selalu beralfa penuh. */
    fun fromHsv(hue: Float, saturation: Float, value: Float): Int {
        val h = (((hue % 360f) + 360f) % 360f) / 60f
        val s = saturation.coerceIn(0f, 1f)
        val v = value.coerceIn(0f, 1f)
        val i = floor(h).toInt()
        val f = h - i
        val p = v * (1f - s)
        val q = v * (1f - s * f)
        val t = v * (1f - s * (1f - f))
        val (r, g, b) = when (i % 6) {
            0 -> Triple(v, t, p)
            1 -> Triple(q, v, p)
            2 -> Triple(p, v, t)
            3 -> Triple(p, q, v)
            4 -> Triple(t, p, v)
            else -> Triple(v, p, q)
        }
        fun byte(x: Float): Int = (x * 255f).roundToInt().coerceIn(0, 255)
        return (0xFF shl 24) or (byte(r) shl 16) or (byte(g) shl 8) or byte(b)
    }

    /** Pilihan warna cepat di dialog (setelah "bawaan"). */
    val PALETTE: List<Int> = listOf(
        0xFFEF5350, // merah
        0xFFFF9800, // oranye
        0xFFFFD60A, // kuning
        0xFF66BB6A, // hijau
        0xFF26C6DA, // tosca
        0xFF42A5F5, // biru
        0xFF7E57C2, // ungu
        0xFFEC407A, // pink
        0xFFFFFFFF, // putih
        0xFF9E9E9E  // abu-abu
    ).map { it.toInt() }

    /** Semua nama ikon yang digambar oleh drawControlIcon. Nama lain (mis. dari layout orang lain) tampil sebagai teks. */
    val ICONS_ALL: Set<String> = setOf(
        "jump", "sneak", "attack", "use", "inventory", "chat", "pause", "keyboard", "eye", "close", "gear",
        "sliders", "terminal", "power", "coffee", "external", "trash", "warning", "download", "copy", "share",
        "record", "stop", "chev_up", "chev_down", "chev_left", "chev_right", "plus", "minus", "star", "heart",
        "home", "bolt", "target"
    )

    /** Ikon yang ditawarkan di pemilih ikon dialog, berurutan seperti yang tampil (ikon khas launcher tidak ikut). */
    val ICONS_PICKABLE: List<String> = listOf(
        "jump", "sneak", "attack", "use", "inventory", "chat",
        "pause", "keyboard", "eye", "gear", "sliders", "terminal",
        "power", "record", "stop", "warning", "share", "close",
        "chev_up", "chev_down", "chev_left", "chev_right", "plus", "minus",
        "star", "heart", "home", "bolt", "target"
    )
}
