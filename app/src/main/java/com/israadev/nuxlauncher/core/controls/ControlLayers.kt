package com.israadev.nuxlauncher.core.controls

import com.israadev.nuxlauncher.core.controls.models.CustomControlButton

/**
 * Layer (lapisan tombol) seperti di Zalith 2: sekelompok tombol yang bisa dibuka atau ditutup sekaligus lewat tombol
 * lain (mis. tombol "GUI" yang menyembunyikan semua tombol, atau tombol tab yang membuka daftar tombol tambahan).
 *
 * Tiap tombol menyimpan nama layernya ([CustomControlButton.layer]) dan daftar kejadian layer yang dijalankan saat
 * disentuh ([CustomControlButton.layerEvents]): "SWITCH:nama" membuka atau menutup, "SHOW:nama" memunculkan,
 * "HIDE:nama" menyembunyikan. Yang berubah hanya himpunan nama layer yang sedang tersembunyi, dipegang lapisan
 * tombol di layar selama game jalan (tidak disimpan), dan dimulai dari [initiallyHidden].
 *
 * Murni logika (tanpa Android) supaya mudah diuji. Berkas orang lain tidak dipercaya: nama dan jumlah dibatasi, dan
 * [fixUnreachable] memastikan tidak ada layer yang tersembunyi selamanya karena tidak ada tombol yang bisa membukanya.
 */
object ControlLayers {
    const val MAX_LAYERS = 16
    const val MAX_NAME = 32
    const val MAX_EVENTS = 8

    const val SWITCH = "SWITCH:"
    const val SHOW = "SHOW:"
    const val HIDE = "HIDE:"

    private val KINDS = listOf(SWITCH, SHOW, HIDE)

    /** Nama layer yang rapi (tanpa spasi pinggir, dipotong), atau "" bila kosong. */
    fun cleanName(raw: String): String = raw.trim().take(MAX_NAME)

    /** Kejadian layer yang sah dalam bentuk rapi, atau null bila bentuknya salah atau nama layernya kosong. */
    fun cleanEvent(raw: String): String? {
        val kind = KINDS.firstOrNull { raw.startsWith(it) } ?: return null
        val name = cleanName(raw.substring(kind.length))
        return if (name.isEmpty()) null else kind + name
    }

    /** Daftar kejadian yang sudah dirapikan: yang tidak sah dibuang, tidak ada duplikat, paling banyak [MAX_EVENTS]. */
    fun cleanEvents(raw: List<String>): List<String> {
        val out = ArrayList<String>()
        for (r in raw) {
            val e = cleanEvent(r) ?: continue
            if (e !in out) out.add(e)
            if (out.size >= MAX_EVENTS) break
        }
        return out
    }

    /** Layer yang tersembunyi saat game mulai: layer yang ditandai tersembunyi oleh salah satu tombolnya. */
    fun initiallyHidden(buttons: List<CustomControlButton>): Set<String> {
        val out = LinkedHashSet<String>()
        for (b in buttons) if (b.layer.isNotEmpty() && b.layerHidden) out.add(b.layer)
        return out
    }

    /** Himpunan layer tersembunyi setelah [events] dijalankan berurutan. */
    fun apply(hidden: Set<String>, events: List<String>): Set<String> {
        if (events.isEmpty()) return hidden
        val out = LinkedHashSet(hidden)
        for (e in events) {
            when {
                e.startsWith(SWITCH) -> {
                    val n = e.substring(SWITCH.length)
                    if (!out.remove(n)) out.add(n)
                }
                e.startsWith(SHOW) -> out.remove(e.substring(SHOW.length))
                e.startsWith(HIDE) -> out.add(e.substring(HIDE.length))
            }
        }
        return out
    }

    /** Tombol ini tampil menurut layernya (mode tampil dan lainnya dicek terpisah). Tombol tanpa layer selalu lolos. */
    fun shown(b: CustomControlButton, hidden: Set<String>): Boolean = b.layer.isEmpty() || b.layer !in hidden

    /**
     * Layer yang tersembunyi di awal tetapi tidak bisa dibuka tombol mana pun (tidak ada tombol yang tampil, langsung
     * atau lewat layer lain yang bisa dibuka, yang punya "SWITCH" atau "SHOW" untuknya) dibuat tampil. Tanpa ini
     * tombolnya hilang selamanya, mis. karena tombol pembukanya tidak ikut terimpor. Mengembalikan daftar yang sama
     * bila tidak ada yang perlu diubah.
     */
    fun fixUnreachable(buttons: List<CustomControlButton>): List<CustomControlButton> {
        val hidden = initiallyHidden(buttons)
        if (hidden.isEmpty()) return buttons
        val open = HashSet<String>()
        for (b in buttons) if (b.layer.isNotEmpty() && b.layer !in hidden) open.add(b.layer)
        var changed = true
        while (changed) {
            changed = false
            for (b in buttons) {
                if (b.layer.isNotEmpty() && b.layer !in open) continue
                for (e in b.layerEvents) {
                    val target = when {
                        e.startsWith(SWITCH) -> e.substring(SWITCH.length)
                        e.startsWith(SHOW) -> e.substring(SHOW.length)
                        else -> continue
                    }
                    if (target in hidden && open.add(target)) changed = true
                }
            }
        }
        val stuck = hidden.filter { it !in open }.toSet()
        if (stuck.isEmpty()) return buttons
        return buttons.map { if (it.layer in stuck && it.layerHidden) it.copy(layerHidden = false) else it }
    }
}
