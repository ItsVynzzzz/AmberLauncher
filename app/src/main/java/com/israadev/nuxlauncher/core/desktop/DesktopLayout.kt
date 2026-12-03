package com.israadev.nuxlauncher.core.desktop

import kotlin.math.max
import kotlin.math.roundToInt

/*
 * Tata letak desktop (Mode Desktop). Sengaja tanpa kelas Android sama sekali supaya seluruh aturannya bisa diuji sebagai
 * Kotlin biasa.
 *
 * Ikon menempel ke grid: posisinya disimpan sebagai nomor kolom dan baris (bukan piksel), jadi tetap masuk akal di layar
 * yang ukurannya lain (HP, tablet, layar luar): posisi yang keluar dari layar ditarik masuk, dan yang bentrok digeser ke
 * sel kosong terdekat. Ikon yang belum pernah dipindah mengalir seperti biasa (kolom demi kolom dari kiri atas), jadi
 * pengguna yang tidak mengatur apa pun melihat desktop yang sama persis dengan sebelumnya.
 *
 * Widget bebas dari grid: posisinya disimpan sebagai pecahan 0..1 dari ruang geraknya (lihat WidgetPos), jadi bisa
 * diletakkan di mana saja sampai menempel tepi, dan ukurannya mengikuti isinya.
 */

/** Posisi tersimpan satu ikon instance. */
data class DesktopIconPos(val id: String = "", val col: Int = 0, val row: Int = 0)

/**
 * Satu widget di desktop. [style] = gaya latar (lihat DesktopWidgets).
 *
 * Posisi: bila [free] true, [fx] dan [fy] adalah letaknya sebagai pecahan 0..1 dari ruang gerak widget di area desktop
 * (0 = menempel kiri atau atas, 1 = menempel kanan atau bawah). Bila [free] false, widget masih memakai tata letak lama
 * (kolom [col] dan baris [row] pada grid) sampai pertama kali digeser.
 */
data class DesktopWidgetItem(
    val id: String = "",
    val type: String = WidgetKind.DATE,
    val col: Int = 0,
    val row: Int = 0,
    val style: Int = 0,
    val free: Boolean = false,
    val fx: Float = 0f,
    val fy: Float = 0f
)

data class Cell(val col: Int, val row: Int)

object WidgetKind {
    const val DATE = "date"
    const val CLOCK = "clock"
    const val MUSIC = "music"
    const val SYSTEM = "system"

    val all: List<String> = listOf(DATE, CLOCK, MUSIC, SYSTEM)

    fun isKnown(type: String): Boolean = type in all
}

/** Posisi widget bebas: perhitungan antara pecahan tersimpan dan piksel di layar, satu sumbu per panggilan. */
object WidgetPos {
    /** Sisi kiri (atau atas) widget dalam piksel. [travel] = lebar (atau tinggi) area dikurangi ukuran widget. */
    fun place(start: Float, travel: Float, fraction: Float): Float {
        val f = if (fraction.isNaN()) 0f else fraction.coerceIn(0f, 1f)
        return start + max(0f, travel) * f
    }

    /** Kebalikan [place]. Bila widget sebesar area (tanpa ruang gerak) hasilnya 0. */
    fun fraction(start: Float, travel: Float, pos: Float): Float {
        if (travel <= 0f || pos.isNaN()) return 0f
        return ((pos - start) / travel).coerceIn(0f, 1f)
    }

    /** Tahan [pos] di dalam area supaya widget tidak keluar dari layar. */
    fun clamp(start: Float, travel: Float, pos: Float): Float {
        if (pos.isNaN()) return start
        return pos.coerceIn(start, start + max(0f, travel))
    }
}

/** Hasil penempatan: sel tiap ikon. */
class DesktopResolved(val icons: Map<String, Cell>)

object DesktopGrid {
    private fun key(col: Int, row: Int): Long = (col.toLong() shl 32) or (row.toLong() and 0xffffffffL)

    private fun key(cell: Cell): Long = key(cell.col, cell.row)

    /** Sel di dalam layar yang tidak ada di [blocked], paling dekat ke [target]. Null bila semuanya terisi. */
    private fun nearestFreeCell(cols: Int, rows: Int, target: Cell, blocked: Set<Long>): Cell? {
        var best: Cell? = null
        var bestCost = Long.MAX_VALUE
        for (c in 0 until cols) for (r in 0 until rows) {
            if (key(c, r) in blocked) continue
            val dc = (c - target.col).toLong()
            val dr = (r - target.row).toLong()
            val cost = dc * dc + dr * dr
            if (cost < bestCost) {
                bestCost = cost
                best = Cell(c, r)
            }
        }
        return best
    }

    /**
     * Menentukan sel semua ikon: ikon yang punya posisi tersimpan lebih dulu (ditarik masuk ke layar, digeser ke sel
     * kosong terdekat bila terisi ikon lain), lalu ikon lain mengalir kolom demi kolom mengisi sel yang masih kosong.
     */
    fun resolve(
        cols: Int,
        rows: Int,
        iconIds: List<String>,
        savedIcons: List<DesktopIconPos>
    ): DesktopResolved {
        val c = max(1, cols)
        val r = max(1, rows)

        val occupied = HashSet<Long>()
        val icons = LinkedHashMap<String, Cell>()
        val wanted = iconIds.toHashSet()
        val seen = HashSet<String>()
        for (p in savedIcons) {
            if (p.id !in wanted || !seen.add(p.id)) continue
            val want = Cell(p.col.coerceIn(0, c - 1), p.row.coerceIn(0, r - 1))
            val at = if (key(want) !in occupied) want else nearestFreeCell(c, r, want, occupied)
            if (at != null) {
                icons[p.id] = at
                occupied += key(at)
            }
        }

        var i = 0
        for (id in iconIds) {
            if (id in icons) continue
            var cell: Cell
            do {
                cell = Cell(i / r, i % r)
                i++
            } while (key(cell) in occupied)
            icons[id] = cell
            occupied += key(cell)
        }
        return DesktopResolved(icons)
    }

    /**
     * Sel tujuan dari posisi piksel sudut kiri atas sesuatu yang diseret. [originX]/[originY] = sudut kiri atas sel
     * (0,0). Dibulatkan ke sel terdekat, jadi yang menentukan adalah letak sebagian besar ikon.
     */
    fun snap(xPx: Float, yPx: Float, originX: Float, originY: Float, cellW: Float, cellH: Float, cols: Int, rows: Int): Cell {
        val c = ((xPx - originX) / cellW).roundToInt().coerceIn(0, max(1, cols) - 1)
        val r = ((yPx - originY) / cellH).roundToInt().coerceIn(0, max(1, rows) - 1)
        return Cell(c, r)
    }

    /** Posisi semua ikon yang tampil apa adanya sekarang, ditambah posisi lama ikon dengan id di [keep] (yang disembunyikan). */
    fun materialize(resolved: DesktopResolved, previous: List<DesktopIconPos>, keep: Set<String>): List<DesktopIconPos> =
        resolved.icons.map { DesktopIconPos(it.key, it.value.col, it.value.row) } +
            previous.filter { it.id in keep && it.id !in resolved.icons }

    /**
     * Ikon [id] dijatuhkan di [target] (ditarik masuk ke layar bila di luar). Bila sel itu sudah dipakai ikon lain,
     * keduanya bertukar tempat. Hasilnya posisi SEMUA ikon yang tampil (supaya tetap stabil walau ada instance baru),
     * ditambah posisi lama ikon dengan id di [keep] (ikon yang sedang disembunyikan).
     */
    fun dropIcon(
        cols: Int,
        rows: Int,
        resolved: DesktopResolved,
        id: String,
        target: Cell,
        previous: List<DesktopIconPos>,
        keep: Set<String>
    ): List<DesktopIconPos> {
        val old = resolved.icons[id] ?: return previous
        val to = Cell(target.col.coerceIn(0, max(1, cols) - 1), target.row.coerceIn(0, max(1, rows) - 1))
        val positions = LinkedHashMap(resolved.icons)
        val other = positions.entries.firstOrNull { it.key != id && it.value == to }?.key
        positions[id] = to
        if (other != null) positions[other] = old
        return positions.map { DesktopIconPos(it.key, it.value.col, it.value.row) } +
            previous.filter { it.id in keep && it.id !in positions }
    }
}
