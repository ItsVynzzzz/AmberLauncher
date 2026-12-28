package com.israadev.nuxlauncher.core.panel

import kotlin.math.roundToInt

/*
 * Tata letak Home gaya Panel yang diatur pengguna. Murni hitungan (tanpa Android). Posisi disimpan sebagai bagian dari
 * layar (0..1), bukan piksel, supaya tetap masuk akal di layar yang ukurannya lain. Elemen yang tidak pernah disentuh
 * tidak disimpan sama sekali dan memakai tempat bawaannya.
 */

/** Penempatan satu elemen. [x]/[y] = pusat elemen sebagai bagian 0..1 dari layar; negatif = masih di tempat bawaan. */
data class PanelPlacement(
    val id: String = "",
    val x: Float = -1f,
    val y: Float = -1f,
    val scale: Float = 1f
)

/** Elemen yang bisa dipindah. [keepInside] = seluruh kotaknya harus di dalam layar (false: cukup titik tengahnya). */
enum class PanelItem(
    val id: String,
    val label: String,
    val minScale: Float,
    val maxScale: Float,
    val keepInside: Boolean = true
) {
    CHARACTER("character", "Karakter", 0.5f, 1.8f, keepInside = false),
    PLAY("play", "PLAY", 0.7f, 1.5f),
    ACCOUNTS("accounts", "Akun", 0.7f, 1.6f),
    MODS("mods", "Mod", 0.7f, 1.6f),
    SWITCH("switch", "Ganti instance", 0.7f, 1.6f),
    EDIT("edit", "Ubah", 0.7f, 1.6f)
}

/** Kotak di layar Home, satuan bebas (di aplikasi: dp). */
data class PanelRect(val left: Float, val top: Float, val width: Float, val height: Float) {
    val centerX get() = left + width / 2f
    val centerY get() = top + height / 2f
}

object PanelLayout {
    const val SCALE_STEP = 0.1f

    fun placement(layout: List<PanelPlacement>, item: PanelItem): PanelPlacement =
        layout.firstOrNull { it.id == item.id } ?: PanelPlacement(item.id)

    fun scaleOf(layout: List<PanelPlacement>, item: PanelItem): Float {
        val scale = placement(layout, item).scale
        return if (scale.isNaN()) 1f else scale.coerceIn(item.minScale, item.maxScale)
    }

    fun isCustom(layout: List<PanelPlacement>, item: PanelItem): Boolean {
        val p = placement(layout, item)
        return (p.x >= 0f && p.y >= 0f) || scaleOf(layout, item) != 1f
    }

    /** Kotak elemen di layar. Tanpa pengaturan pengguna persis sama dengan [default]. */
    fun resolve(
        layout: List<PanelPlacement>,
        item: PanelItem,
        default: PanelRect,
        screenWidth: Float,
        screenHeight: Float
    ): PanelRect {
        if (!isCustom(layout, item)) return default
        val p = placement(layout, item)
        val scale = scaleOf(layout, item)
        val width = default.width * scale
        val height = default.height * scale
        val moved = p.x >= 0f && p.y >= 0f
        val centerX = inside(if (moved) p.x * screenWidth else default.centerX, width, screenWidth, item.keepInside)
        val centerY = inside(if (moved) p.y * screenHeight else default.centerY, height, screenHeight, item.keepInside)
        return PanelRect(centerX - width / 2f, centerY - height / 2f, width, height)
    }

    private fun inside(center: Float, size: Float, screen: Float, whole: Boolean): Float = when {
        !whole -> center.coerceIn(0f, screen)
        size >= screen -> screen / 2f
        else -> center.coerceIn(size / 2f, screen - size / 2f)
    }

    /** Pindahkan pusat [item] ke ([centerX], [centerY]); [grid] > 0 = menempel ke garis berjarak sekian. */
    fun move(
        layout: List<PanelPlacement>,
        item: PanelItem,
        size: PanelRect,
        centerX: Float,
        centerY: Float,
        screenWidth: Float,
        screenHeight: Float,
        grid: Float = 0f
    ): List<PanelPlacement> {
        if (screenWidth <= 0f || screenHeight <= 0f) return layout
        fun snap(value: Float) = if (grid > 0f) (value / grid).roundToInt() * grid else value
        val x = inside(snap(centerX), size.width, screenWidth, item.keepInside)
        val y = inside(snap(centerY), size.height, screenHeight, item.keepInside)
        return replace(layout, placement(layout, item).copy(x = x / screenWidth, y = y / screenHeight))
    }

    /** Perbesar atau perkecil [item] satu langkah ([steps] boleh negatif). */
    fun resize(layout: List<PanelPlacement>, item: PanelItem, steps: Int): List<PanelPlacement> {
        val tenths = (scaleOf(layout, item) / SCALE_STEP).roundToInt() + steps
        val scale = (tenths / 10f).coerceIn(item.minScale, item.maxScale)
        return replace(layout, placement(layout, item).copy(scale = scale))
    }

    private fun replace(layout: List<PanelPlacement>, next: PanelPlacement): List<PanelPlacement> =
        layout.filter { it.id != next.id } + next
}
