package com.israadev.nuxlauncher.core.desktop

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/*
 * Tata letak desktop (Mode Desktop): di sel mana tiap ikon dan widget berada. Sengaja tanpa kelas Android sama sekali
 * supaya seluruh aturannya bisa diuji sebagai Kotlin biasa.
 *
 * Posisi disimpan sebagai nomor kolom dan baris (bukan piksel), jadi tetap masuk akal di layar yang ukurannya lain
 * (HP, tablet, layar luar): posisi yang keluar dari layar ditarik masuk, dan yang bentrok digeser ke sel kosong
 * terdekat. Ikon yang belum pernah dipindah mengalir seperti biasa (kolom demi kolom dari kiri atas), jadi pengguna
 * yang tidak mengatur apa pun melihat desktop yang sama persis dengan sebelumnya.
 */

/** Posisi tersimpan satu ikon instance. */
data class DesktopIconPos(val id: String = "", val col: Int = 0, val row: Int = 0)

/** Satu widget di desktop. [style] = nomor gaya latar (lihat DesktopWidgets). */
data class DesktopWidgetItem(
    val id: String = "",
    val type: String = WidgetKind.DATE,
    val col: Int = 0,
    val row: Int = 0,
    val style: Int = 0
)

data class Cell(val col: Int, val row: Int)

/** Ukuran dalam sel. */
data class Span(val cols: Int, val rows: Int)

object WidgetKind {
    const val DATE = "date"
    const val CLOCK = "clock"
    const val MUSIC = "music"
    const val SYSTEM = "system"

    val all: List<String> = listOf(DATE, CLOCK, MUSIC, SYSTEM)

    fun isKnown(type: String): Boolean = type in all

    /** Ukuran widget, dipangkas bila layar lebih kecil dari ukuran idealnya. */
    fun span(type: String, cols: Int, rows: Int): Span {
        val ideal = when (type) {
            DATE -> Span(3, 1)
            CLOCK -> Span(3, 1)
            MUSIC -> Span(3, 2)
            SYSTEM -> Span(2, 1)
            else -> Span(2, 1)
        }
        return Span(min(ideal.cols, max(1, cols)), min(ideal.rows, max(1, rows)))
    }
}

/** Hasil penempatan: sel kiri atas tiap ikon dan widget, serta ukuran widget. */
class DesktopResolved(
    val icons: Map<String, Cell>,
    val widgets: Map<String, Cell>,
    val spans: Map<String, Span>
) {
    /** Sel yang tertutup widget. */
    fun widgetCells(except: String? = null): Set<Long> {
        val out = HashSet<Long>()
        for ((id, at) in widgets) {
            if (id == except) continue
            val s = spans[id] ?: continue
            DesktopGrid.cover(out, at, s)
        }
        return out
    }
}

object DesktopGrid {
    private fun key(col: Int, row: Int): Long = (col.toLong() shl 32) or (row.toLong() and 0xffffffffL)

    private fun key(cell: Cell): Long = key(cell.col, cell.row)

    internal fun cover(into: MutableSet<Long>, at: Cell, span: Span) {
        for (c in at.col until at.col + span.cols) for (r in at.row until at.row + span.rows) into += key(c, r)
    }

    private fun overlaps(at: Cell, span: Span, blocked: Set<Long>): Boolean {
        for (c in at.col until at.col + span.cols) for (r in at.row until at.row + span.rows) {
            if (key(c, r) in blocked) return true
        }
        return false
    }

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

    /** Sel kiri atas blok [span] yang tidak menimpa [blocked], paling dekat ke [target]. */
    private fun nearestFreeBlock(cols: Int, rows: Int, span: Span, target: Cell, blocked: Set<Long>): Cell? {
        var best: Cell? = null
        var bestCost = Long.MAX_VALUE
        for (c in 0..(cols - span.cols)) for (r in 0..(rows - span.rows)) {
            val at = Cell(c, r)
            if (overlaps(at, span, blocked)) continue
            val dc = (c - target.col).toLong()
            val dr = (r - target.row).toLong()
            val cost = dc * dc + dr * dr
            if (cost < bestCost) {
                bestCost = cost
                best = at
            }
        }
        return best
    }

    /**
     * Menentukan sel semua ikon dan widget.
     * Urutannya: widget lebih dulu (posisi tersimpan, ditarik masuk ke layar, digeser bila bentrok dengan widget lain),
     * lalu ikon yang punya posisi tersimpan (digeser ke sel kosong terdekat bila terisi), lalu ikon lain mengalir
     * kolom demi kolom mengisi sel yang masih kosong.
     */
    fun resolve(
        cols: Int,
        rows: Int,
        iconIds: List<String>,
        savedIcons: List<DesktopIconPos>,
        widgets: List<DesktopWidgetItem>
    ): DesktopResolved {
        val c = max(1, cols)
        val r = max(1, rows)

        val widgetAt = LinkedHashMap<String, Cell>()
        val widgetSpan = HashMap<String, Span>()
        val blocked = HashSet<Long>()
        for (w in widgets) {
            if (!WidgetKind.isKnown(w.type) || widgetAt.containsKey(w.id)) continue
            val span = WidgetKind.span(w.type, c, r)
            val want = Cell(w.col.coerceIn(0, c - span.cols), w.row.coerceIn(0, r - span.rows))
            val at = if (!overlaps(want, span, blocked)) want else nearestFreeBlock(c, r, span, want, blocked) ?: want
            widgetAt[w.id] = at
            widgetSpan[w.id] = span
            cover(blocked, at, span)
        }

        val occupied = HashSet<Long>(blocked)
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
        return DesktopResolved(icons, widgetAt, widgetSpan)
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

    /** Sel tempat ikon akan mendarat bila dijatuhkan di [target]: ditarik ke dalam layar dan menghindari widget. */
    fun iconTarget(cols: Int, rows: Int, resolved: DesktopResolved, target: Cell, fallback: Cell = target): Cell {
        val c = max(1, cols)
        val r = max(1, rows)
        val covered = resolved.widgetCells()
        val to = Cell(target.col.coerceIn(0, c - 1), target.row.coerceIn(0, r - 1))
        return if (key(to) in covered) nearestFreeCell(c, r, to, covered) ?: fallback else to
    }

    /** Sel kiri atas tempat widget [id] (jenis [type]) akan mendarat bila dijatuhkan di [target]. */
    fun widgetTarget(cols: Int, rows: Int, resolved: DesktopResolved, id: String, type: String, target: Cell): Cell {
        val c = max(1, cols)
        val r = max(1, rows)
        val span = WidgetKind.span(type, c, r)
        val others = resolved.widgetCells(except = id)
        val want = Cell(target.col.coerceIn(0, c - span.cols), target.row.coerceIn(0, r - span.rows))
        return if (!overlaps(want, span, others)) want
        else nearestFreeBlock(c, r, span, want, others) ?: resolved.widgets[id] ?: want
    }

    /** Posisi semua ikon yang tampil apa adanya sekarang, ditambah posisi lama ikon dengan id di [keep] (yang disembunyikan). */
    fun materialize(resolved: DesktopResolved, previous: List<DesktopIconPos>, keep: Set<String>): List<DesktopIconPos> =
        resolved.icons.map { DesktopIconPos(it.key, it.value.col, it.value.row) } +
            previous.filter { it.id in keep && it.id !in resolved.icons }

    /**
     * Ikon [id] dijatuhkan di [target]. Bila sel itu sudah dipakai ikon lain, keduanya bertukar tempat; bila tertutup
     * widget, dipilih sel terdekat yang tidak tertutup. Hasilnya posisi SEMUA ikon yang tampil (supaya tetap stabil
     * walau ada instance baru), ditambah posisi lama ikon dengan id di [keep] (ikon yang sedang disembunyikan).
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
        val to = iconTarget(cols, rows, resolved, target, old)
        val positions = LinkedHashMap(resolved.icons)
        val other = positions.entries.firstOrNull { it.key != id && it.value == to }?.key
        positions[id] = to
        if (other != null) positions[other] = old
        return positions.map { DesktopIconPos(it.key, it.value.col, it.value.row) } +
            previous.filter { it.id in keep && it.id !in positions }
    }

    /**
     * Menaruh widget [item] (baru, atau yang dipindah) sedekat mungkin dengan [target] tanpa menimpa widget lain.
     * Hasilnya daftar widget dengan posisi yang sudah pasti; widget ini ditaruh paling depan supaya pilihan terakhir
     * pengguna yang menang bila layar nanti berubah ukuran. Ikon tidak disentuh: ikon yang tertutup minggir sendiri
     * dan kembali ke tempatnya bila widget dihapus.
     */
    fun placeWidget(
        cols: Int,
        rows: Int,
        resolved: DesktopResolved,
        widgets: List<DesktopWidgetItem>,
        item: DesktopWidgetItem,
        target: Cell
    ): List<DesktopWidgetItem> {
        val at = widgetTarget(cols, rows, resolved, item.id, item.type, target)
        val rest = widgets.filter { it.id != item.id }.map { w ->
            val p = resolved.widgets[w.id]
            if (p != null) w.copy(col = p.col, row = p.row) else w
        }
        return listOf(item.copy(col = at.col, row = at.row)) + rest
    }

    /** Masih ada tempat kosong di desktop untuk widget jenis [type]? */
    fun canPlace(cols: Int, rows: Int, resolved: DesktopResolved, type: String): Boolean {
        val c = max(1, cols)
        val r = max(1, rows)
        val span = WidgetKind.span(type, c, r)
        return nearestFreeBlock(c, r, span, Cell(0, 0), resolved.widgetCells()) != null
    }
}
