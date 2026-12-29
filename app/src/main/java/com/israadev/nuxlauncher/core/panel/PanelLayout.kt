package com.israadev.nuxlauncher.core.panel

import kotlin.math.roundToInt

/*
 * Tata letak Home gaya Panel yang diatur pengguna. Murni hitungan (tanpa Android). Posisi disimpan sebagai bagian dari
 * layar (0..1), bukan piksel, supaya tetap masuk akal di layar yang ukurannya lain. Elemen yang tidak pernah disentuh
 * tidak disimpan sama sekali dan memakai tempat serta tampilan bawaannya.
 */

/**
 * Pengaturan satu elemen. [x]/[y] = pusat elemen sebagai bagian 0..1 dari layar; negatif = masih di tempat bawaan.
 * [style], [shape], [content], [color], dan [label] kosong = bawaan. Tombol tambahan (id berawalan "x.") ada di Home
 * selama entrinya ada di daftar.
 */
data class PanelPlacement(
    val id: String = "",
    val x: Float = -1f,
    val y: Float = -1f,
    val scale: Float = 1f,
    val wide: Float = 1f,
    val tall: Float = 1f,
    val alpha: Float = 1f,
    val hidden: Boolean = false,
    val style: String = "",
    val shape: String = "",
    val content: String = "",
    val color: String = "",
    val label: String = ""
) {
    val moved get() = x >= 0f && y >= 0f

    /** Tampilan tombolnya diubah, jadi digambar sebagai tombol kustom. */
    val styled get() = style.isNotEmpty() || shape.isNotEmpty() || content.isNotEmpty() ||
        color.isNotEmpty() || label.isNotEmpty()
}

/**
 * Elemen yang bisa diatur. [keepInside] = seluruh kotaknya harus di dalam layar (false: cukup titik tengahnya).
 * [canStretch] lebar dan tinggi terpisah, [canHide] boleh disembunyikan, [canStyle] gaya/bentuk/isi/nama,
 * [canColor] warna latar.
 */
data class PanelItem(
    val id: String,
    val label: String,
    val minScale: Float = 0.6f,
    val maxScale: Float = 2f,
    val keepInside: Boolean = true,
    val canStretch: Boolean = true,
    val canHide: Boolean = true,
    val canStyle: Boolean = true,
    val canColor: Boolean = true
) {
    val isAdded get() = id.startsWith(ADDED_PREFIX)

    companion object {
        const val ADDED_PREFIX = "x."

        /** Tombol "main instance tertentu": awalan ini diikuti id instance. */
        const val PLAY_PREFIX = "x.play."

        val CHARACTER = PanelItem(
            "character", "Karakter", 0.5f, 1.8f, keepInside = false,
            canStretch = false, canStyle = false, canColor = false
        )
        val PLAY = PanelItem("play", "PLAY", canHide = false, canStyle = false)
        val ACCOUNTS = PanelItem("accounts", "Akun")
        val MODS = PanelItem("mods", "Mod")
        val SWITCH = PanelItem("switch", "Ganti instance")
        val EDIT = PanelItem("edit", "Ubah")

        // Pengaturan tidak bisa disembunyikan: jalan masuk untuk mengatur ulang tata letak
        val SETTINGS = PanelItem("settings", "Pengaturan", canHide = false)
        val ABOUT = PanelItem("about", "Tentang")
        val STATUS = PanelItem("status", "Status", canStretch = false, canStyle = false, canColor = false)
        val ACCOUNT = PanelItem("account", "Akun aktif", canStretch = false, canStyle = false, canColor = false)

        val BUILT_IN = listOf(CHARACTER, PLAY, ACCOUNTS, MODS, SWITCH, EDIT, ABOUT, STATUS, ACCOUNT, SETTINGS)
    }
}

/** Kotak di layar Home, satuan bebas (di aplikasi: dp). */
data class PanelRect(val left: Float, val top: Float, val width: Float, val height: Float) {
    val centerX get() = left + width / 2f
    val centerY get() = top + height / 2f

    fun overlaps(other: PanelRect): Boolean = left < other.left + other.width && other.left < left + width &&
        top < other.top + other.height && other.top < top + height
}

/** Satu tata letak yang disimpan pengguna: semua ubahan elemen dan miring/lurusnya kartu. */
data class PanelPreset(
    val name: String = "",
    val layout: List<PanelPlacement> = emptyList(),
    val tilt: Boolean = true
)

/** Daftar tata letak tersimpan. Nama jadi pengenalnya (huruf besar/kecil dianggap sama). */
object PanelPresets {
    const val MAX = 8
    const val NAME_MAX = 24

    private fun clean(name: String) = name.trim().take(NAME_MAX).trim()

    fun find(presets: List<PanelPreset>, name: String): PanelPreset? =
        presets.firstOrNull { it.name.equals(clean(name), ignoreCase = true) }

    /** Nama bawaan untuk simpanan baru: "[base] n" dengan n terkecil yang belum dipakai. */
    fun nextName(presets: List<PanelPreset>, base: String): String {
        var n = 1
        while (find(presets, "$base $n") != null) n++
        return clean("$base $n")
    }

    /** Masih bisa disimpan dengan nama ini: menimpa yang namanya sama, atau masih ada slot. */
    fun canSave(presets: List<PanelPreset>, name: String): Boolean = find(presets, name) != null || presets.size < MAX

    /** Simpan. Nama yang sudah ada ditimpa di tempatnya; bila slot penuh atau nama kosong, daftar tidak berubah. */
    fun save(
        presets: List<PanelPreset>,
        name: String,
        layout: List<PanelPlacement>,
        tilt: Boolean
    ): List<PanelPreset> {
        val title = clean(name)
        if (title.isEmpty() || !canSave(presets, title)) return presets
        val old = find(presets, title) ?: return presets + PanelPreset(title, layout, tilt)
        return presets.map { if (it === old) PanelPreset(old.name, layout, tilt) else it }
    }

    fun remove(presets: List<PanelPreset>, name: String): List<PanelPreset> {
        val old = find(presets, name) ?: return presets
        return presets.filter { it !== old }
    }

    fun matches(preset: PanelPreset, layout: List<PanelPlacement>, tilt: Boolean): Boolean =
        preset.tilt == tilt && preset.layout == layout

    /** Susunan sekarang akan hilang bila diganti: bukan bawaan dan belum tersimpan di mana pun. */
    fun unsaved(presets: List<PanelPreset>, layout: List<PanelPlacement>, tilt: Boolean): Boolean =
        layout.isNotEmpty() && presets.none { matches(it, layout, tilt) }
}

object PanelLayout {
    const val MIN_STRETCH = 0.6f
    const val MAX_STRETCH = 2.5f
    const val MIN_ALPHA = 0.3f
    const val ADDED_WIDTH = 132f
    const val ADDED_HEIGHT = 52f

    fun placement(layout: List<PanelPlacement>, id: String): PanelPlacement =
        layout.firstOrNull { it.id == id } ?: PanelPlacement(id)

    private fun safe(value: Float, min: Float, max: Float) = if (value.isNaN()) 1f else value.coerceIn(min, max)

    fun scaleOf(layout: List<PanelPlacement>, item: PanelItem) =
        safe(placement(layout, item.id).scale, item.minScale, item.maxScale)

    fun wideOf(layout: List<PanelPlacement>, item: PanelItem) =
        if (item.canStretch) safe(placement(layout, item.id).wide, MIN_STRETCH, MAX_STRETCH) else 1f

    fun tallOf(layout: List<PanelPlacement>, item: PanelItem) =
        if (item.canStretch) safe(placement(layout, item.id).tall, MIN_STRETCH, MAX_STRETCH) else 1f

    fun alphaOf(layout: List<PanelPlacement>, item: PanelItem) =
        safe(placement(layout, item.id).alpha, MIN_ALPHA, 1f)

    /** Satu langkah 10% dari [value], dibulatkan supaya kembali tepat ke 100%. */
    fun step(value: Float, steps: Int, min: Float, max: Float): Float =
        (((value * 10f).roundToInt() + steps) / 10f).coerceIn(min, max)

    /** Kotak elemen di layar. Tanpa pengaturan pengguna persis sama dengan [default]. */
    fun resolve(
        layout: List<PanelPlacement>,
        item: PanelItem,
        default: PanelRect,
        screenWidth: Float,
        screenHeight: Float
    ): PanelRect {
        val p = placement(layout, item.id)
        val width = default.width * scaleOf(layout, item) * wideOf(layout, item)
        val height = default.height * scaleOf(layout, item) * tallOf(layout, item)
        if (!p.moved && width == default.width && height == default.height) return default
        val centerX = inside(if (p.moved) p.x * screenWidth else default.centerX, width, screenWidth, item.keepInside)
        val centerY = inside(if (p.moved) p.y * screenHeight else default.centerY, height, screenHeight, item.keepInside)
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
        return update(layout, item.id) { it.copy(x = x / screenWidth, y = y / screenHeight) }
    }

    /** Ubah entri [id] (dibuat bila belum ada). Urutan daftar dipertahankan. */
    fun update(
        layout: List<PanelPlacement>,
        id: String,
        change: (PanelPlacement) -> PanelPlacement
    ): List<PanelPlacement> =
        if (layout.any { it.id == id }) layout.map { if (it.id == id) change(it) else it }
        else layout + change(PanelPlacement(id))

    fun remove(layout: List<PanelPlacement>, id: String): List<PanelPlacement> = layout.filter { it.id != id }

    /** Kembalikan satu elemen ke bawaan; tombol tambahan tetap ada di tempatnya, hanya tampilannya yang kembali. */
    fun reset(layout: List<PanelPlacement>, item: PanelItem): List<PanelPlacement> =
        if (item.isAdded) update(layout, item.id) { PanelPlacement(item.id, it.x, it.y) }
        else remove(layout, item.id)

    fun added(layout: List<PanelPlacement>): List<PanelPlacement> =
        layout.filter { it.id.startsWith(PanelItem.ADDED_PREFIX) }

    /** Tambahkan tombol [id] di tempat kosong pertama (menghindari [occupied]); tidak ada tempat = tengah layar. */
    fun add(
        layout: List<PanelPlacement>,
        id: String,
        occupied: List<PanelRect>,
        screenWidth: Float,
        screenHeight: Float
    ): List<PanelPlacement> {
        if (screenWidth <= 0f || screenHeight <= 0f || layout.any { it.id == id }) return layout
        var spot = PanelRect(
            (screenWidth - ADDED_WIDTH) / 2f, (screenHeight - ADDED_HEIGHT) / 2f, ADDED_WIDTH, ADDED_HEIGHT
        )
        var top = 56f
        search@ while (top + ADDED_HEIGHT <= screenHeight - 8f) {
            var left = 16f
            while (left + ADDED_WIDTH <= screenWidth - 16f) {
                val candidate = PanelRect(left, top, ADDED_WIDTH, ADDED_HEIGHT)
                if (occupied.none { it.overlaps(candidate) }) {
                    spot = candidate
                    break@search
                }
                left += 16f
            }
            top += 12f
        }
        return layout + PanelPlacement(id, spot.centerX / screenWidth, spot.centerY / screenHeight)
    }
}
