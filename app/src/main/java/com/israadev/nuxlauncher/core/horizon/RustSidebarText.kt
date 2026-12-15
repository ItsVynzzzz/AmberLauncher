package com.israadev.nuxlauncher.core.horizon

import com.israadev.nuxlauncher.core.crash.LauncherLog
import com.israadev.nuxlauncher.ui.i18n.Tr
import java.io.File

/**
 * Terjemahan sidebar Rust (yang digambar mesin di dalam game, patch amber7/0016).
 *
 * Mesin tidak punya kamus. Saat PLAY launcher menulis kata-kata sidebar dalam bahasa yang dipilih ke [FILE] (satu baris
 * `Indonesia<TAB>terjemahan`, hanya yang berbeda) dan menunjuknya lewat `AMBER_SIDEBAR_TEXT` di horizon-args.txt. Teks
 * Indonesia di [KEYS] persis yang tertulis di kode sidebar (`android_amber_sidebar.rs`) dan menjadi kunci di berkas
 * terjemahan Amber (`assets/lang/<bahasa>/rust-kontrol.tsv`), jadi bahasa baru cukup menambah berkas itu.
 *
 * Huruf yang tidak ada di font mesin (Thai, Mandarin, tanda baca Vietnam) digambar dari font sistem Android lewat
 * `AMBER_FONTS` ([fontSpec]).
 */
object RustSidebarText {

    private const val TAG = "RustSidebar"
    const val FILE = "amber-sidebar-text.tsv"
    private const val MAX_LINE = 190

    /** Semua teks sidebar (urutan bebas). Ubah bersama `android_amber_sidebar.rs`. */
    internal val KEYS = listOf(
        "Menu", "Keyboard", "Pointer", "Edit tombol", "Log",
        "Tampilan", "Resolusi 3D", "Animasi game",
        "Kontrol", "Mouse geser jari", "Sensitivitas kamera", "Ukuran tombol", "Balik sumbu Y", "Mode kidal", "Lompat otomatis", "Getar",
        "Pintasan", "F3", "F5", "Chat", "Buang", "Tukar", "Jeda",
        "Keluar dari game", "Ketuk lagi untuk keluar"
    )

    /** Isi berkas: pasangan yang terjemahannya berbeda dari kuncinya. Kosong untuk bahasa Indonesia. */
    internal fun lines(translate: (String) -> String): List<String> = KEYS.mapNotNull { key ->
        val text = clean(translate(key))
        if (text.isEmpty() || text == key) null else "$key\t$text"
    }

    private fun clean(text: String): String = text.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ').trim().take(MAX_LINE)

    /** Menulis [FILE] di [dir] untuk bahasa yang sedang dipakai. Mengembalikan berkasnya, atau null bila tidak ada yang diterjemahkan. */
    fun write(dir: File): File? {
        val file = File(dir, FILE)
        return try {
            val lines = lines { Tr.t(it) }
            if (lines.isEmpty()) {
                file.delete()
                null
            } else {
                val temp = File(dir, "$FILE.amber-tmp")
                temp.writeText(lines.joinToString("\n", postfix = "\n"))
                if (!temp.renameTo(file)) {
                    if (file.exists()) file.delete()
                    if (!temp.renameTo(file)) {
                        temp.delete()
                        return null
                    }
                }
                file
            }
        } catch (e: Exception) {
            LauncherLog.w(TAG, "Terjemahan sidebar Rust tidak ditulis: ${e.message}", e)
            null
        }
    }

    private val FONT_DIRS = listOf("/system/fonts", "/system/product/fonts", "/product/fonts", "/system_ext/fonts")

    /** Font sistem untuk huruf yang tidak dimiliki font mesin, dipisah `:` (`jalur#indeks` untuk berkas .ttc). Maksimum 8. */
    fun fontSpec(language: String = Tr.effective): String? {
        val found = ArrayList<String>()
        fun add(spec: String?) {
            if (spec != null && spec !in found) found.add(spec)
        }
        // Huruf Latin bertanda (Vietnam, Spanyol, Portugis) yang tidak ada di font mesin.
        add(first("Roboto-Regular.ttf", "RobotoStatic-Regular.ttf", "NotoSans-Regular.ttf", "Roboto[wdth,wght].ttf"))
        when (language) {
            Tr.TH -> {
                add(first("NotoSansThai-Regular.ttf", "NotoSansThaiUI-Regular.ttf"))
                add(scan { it.contains("Thai", ignoreCase = true) && it.contains("Regular") })
            }
            Tr.ZH -> {
                // NotoSansCJK-Regular.ttc berurutan JP, KR, SC, TC, HK: indeks 2 = Mandarin Sederhana.
                first("NotoSansCJK-Regular.ttc")?.let { add("$it#2") }
                add(first("NotoSansSC-Regular.otf", "NotoSansSC-Regular.ttf", "NotoSansCJKsc-Regular.otf", "NotoSansSC-VF.ttf"))
                add(first("DroidSansFallbackFull.ttf", "DroidSansFallback.ttf"))
            }
        }
        return found.take(8).joinToString(":").ifEmpty { null }
    }

    private fun first(vararg names: String): String? {
        for (dir in FONT_DIRS) for (name in names) {
            val file = File(dir, name)
            if (file.isFile && file.canRead()) return file.absolutePath
        }
        return null
    }

    private fun scan(match: (String) -> Boolean): String? {
        for (dir in FONT_DIRS) {
            val names = File(dir).list() ?: continue
            val hit = names.sorted().firstOrNull { match(it) && (it.endsWith(".ttf") || it.endsWith(".otf")) }
            if (hit != null) return File(dir, hit).absolutePath
        }
        return null
    }
}
