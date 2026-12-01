package com.israadev.nuxlauncher.core.terminal

/*
 * Model data untuk Terminal di Mode Desktop. Sengaja tanpa kelas Android sama sekali: mesin terminal (TerminalEngine)
 * hanya bicara lewat TerminalHost dan mengembalikan TermStep, jadi seluruh logikanya bisa diuji sebagai Kotlin biasa.
 * Terminal ini simulasi di dalam aplikasi: tidak membuka shell sungguhan, tidak membaca berkas HP, tidak memakai jaringan.
 */

/** Palet warna ala ANSI. [Accent] mengikuti warna aksen tema aplikasi; sisanya dipetakan oleh tampilan. */
enum class TermColor { Default, Dim, Red, Green, Yellow, Blue, Magenta, Cyan, White, Accent, Orange }

class TermSpan(val text: String, val color: TermColor = TermColor.Default, val bold: Boolean = false)

class TermLine(val spans: List<TermSpan>) {
    /** Teks polos tanpa warna (untuk pipa, pengalihan ke berkas, dan pengujian). */
    val plain: String get() = spans.joinToString("") { it.text }

    companion object {
        fun of(text: String, color: TermColor = TermColor.Default, bold: Boolean = false): TermLine =
            TermLine(if (text.isEmpty()) emptyList() else listOf(TermSpan(text, color, bold)))

        val Blank = TermLine(emptyList())
    }
}

/** Satu langkah keluaran. Mesin menghasilkan urutan langkah; tampilan memutarnya satu per satu (ada jeda untuk animasi). */
sealed interface TermStep {
    /** Cetak satu baris baru. */
    class Print(val line: TermLine) : TermStep

    /** Ganti baris terakhir (untuk bilah kemajuan dan hitung mundur). */
    class Replace(val line: TermLine) : TermStep

    /**
     * Satu bingkai animasi (matrix, sl). Bingkai yang berurutan saling menggantikan: bingkai baru menimpa baris-baris
     * bingkai sebelumnya, dan bingkai kosong menghapusnya.
     */
    class Frame(val lines: List<TermLine>) : TermStep

    class Pause(val ms: Long) : TermStep

    data object Clear : TermStep

    /** Minta tampilan membuka tautan di aplikasi luar (browser atau YouTube). */
    class OpenUrl(val url: String) : TermStep

    /** Minta tampilan menjalankan instance Minecraft. */
    class Launch(val instanceId: String) : TermStep

    /** Minta tampilan membuka jendela lain: settings, tasks, mods, accounts, about. */
    class OpenWindow(val target: String) : TermStep

    data object Exit : TermStep
}

class TermInstance(val id: String, val name: String, val mcVersion: String, val loader: String)

class TermSystem(
    val model: String,
    val androidRelease: String,
    val sdk: Int,
    val cores: Int,
    val totalRamMb: Int,
    val freeRamMb: Int,
    /** 0 - 100, atau -1 bila tidak terbaca. */
    val batteryPercent: Int,
    val storageFreeMb: Long,
    val storageTotalMb: Long,
    val uptimeMs: Long,
    val launcherVersion: String,
    val language: String
)

class TermProc(val pid: Int, val name: String, val cpuPercent: Float, val rssMb: Int)

/** Pintu data dari mesin ke aplikasi. Semuanya dibaca saat dipakai, jadi selalu terbaru. */
interface TerminalHost {
    fun instances(): List<TermInstance>
    fun system(): TermSystem
    fun processes(): List<TermProc>
    fun nowMillis(): Long
}

/** Hasil Tab: [line] adalah isi baris sesudah dilengkapi, [options] daftar kandidat bila lebih dari satu. */
class TermCompletion(val line: String, val options: List<String>)
