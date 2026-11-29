package com.israadev.nuxlauncher.core.controls

import kotlin.math.abs
import kotlin.math.roundToInt

/** Mode grid di editor tata letak: tombol yang digeser menempel ke garis. */
object EditorGrid {
    /** Jarak antar garis grid. */
    const val CELL_DP = 16

    /** Garis grid pertama. Grid berpatokan pada garis tengah layar supaya tata letak kiri-kanan bisa simetris. */
    fun firstLine(screen: Float, cell: Float): Float = (screen / 2f) % cell

    /**
     * Posisi tepi kiri (atau atas) tombol setelah ditempelkan, pada satu sumbu. Dipilih yang paling dekat dari:
     * salah satu tepi tombol tepat di garis grid, tombol mepet ke tepi layar, atau tombol di tengah layar.
     * Tombol yang tidak muat di layar dipusatkan.
     */
    fun snap(start: Float, size: Float, screen: Float, cell: Float): Float {
        val max = screen - size
        if (max <= 0f) return max / 2f
        val inside = start.coerceIn(0f, max)
        if (cell <= 0f) return inside

        val first = firstLine(screen, cell)
        fun nearestLine(p: Float): Float = first + ((p - first) / cell).roundToInt() * cell

        var best = 0f
        for (candidate in floatArrayOf(max, max / 2f, nearestLine(inside), nearestLine(inside + size) - size)) {
            if (candidate in 0f..max && abs(candidate - inside) < abs(best - inside)) best = candidate
        }
        return best
    }
}
