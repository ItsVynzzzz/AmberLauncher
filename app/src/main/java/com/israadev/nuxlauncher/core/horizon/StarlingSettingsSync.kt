package com.israadev.nuxlauncher.core.horizon

import android.content.Context
import com.israadev.nuxlauncher.core.crash.LauncherLog
import java.io.File
import org.json.JSONObject

/**
 * Menyatukan pengaturan Rust di Amber (Pengaturan > Rust) dengan mesin Starling.
 *
 * Tab itu semula hanya menulis `android-launcher.json` milik Horizon. Starling tidak membaca berkas itu: pengaturan
 * grafisnya ada di `horizon-graphics.txt` (satu baris `kunci:nilai`, sebelah options.txt; `graphics.rs` di sumbernya).
 * Saat PLAY, pilihan Amber yang punya padanan di Starling ditulis ke berkas itu ([desired]):
 *
 * | Amber | horizon-graphics.txt |
 * |---|---|
 * | Renderer | `graphicsApi` (kompatibel = auto, Vulkan cepat = vulkan, OpenGL ES = opengl) |
 * | Skala resolusi | `resolutionScale` |
 * | Batas pekerja chunk | `workers` |
 * | Hemat baterai | `batteryMode` |
 * | Matikan animasi game | `animatedTextures` (di Starling hanya tekstur beranimasi) |
 * | Pemangkasan daun | `leafCulling` (`solid` / `off`) |
 *
 * Pilihan lain di tab itu (arah layar, laju layar, immersive, poni, server, dan seterusnya) diatur oleh kelas Java
 * Horizon dan belum diteruskan ke Starling.
 *
 * Aturan menimpa: pemain juga bisa mengubah nilai yang sama dari menu di dalam game, jadi Amber tidak menimpa tiap PLAY.
 * Nilai terakhir yang Amber tulis dicatat di `amber-applied.json`; sebuah kunci hanya ditulis ulang bila pilihannya di
 * Amber berubah sejak itu. Pada PLAY pertama (belum ada catatan), hanya pilihan yang berbeda dari bawaan Amber yang
 * ditulis, jadi pemain yang tidak pernah menyentuh tab itu tidak kehilangan apa pun di Starling. Kunci lain di berkas
 * (preset, HDR, shader, dan seterusnya) tidak disentuh.
 *
 * Arah sebaliknya ([adoptEngineChanges]): saat tab Rust dibuka, nilai yang pemain ubah di dalam game diambil ke pilihan
 * Amber, jadi launcher dan game menampilkan nilai yang sama. Sebuah kunci diambil hanya bila nilai di game berbeda dari
 * catatan di atas dan Amber sendiri belum mengubahnya sejak itu; perubahan Amber yang belum terkirim tetap menang.
 */
object StarlingSettingsSync {

    private const val TAG = "RustSettings"
    const val GRAPHICS_FILE = "horizon-graphics.txt"
    private const val APPLIED_FILE = "amber-applied.json"
    private const val TEMP_SUFFIX = ".amber-tmp"

    /** Nilai horizon-graphics.txt yang diwakili pilihan Amber [s]. Urutan dan kuncinya tetap. */
    internal fun desired(s: RustSettings): Map<String, String> = linkedMapOf(
        "graphicsApi" to when (s.renderer) {
            "vulkan" -> "vulkan"
            "open-gl" -> "opengl"
            else -> "auto"
        },
        "resolutionScale" to s.renderScale.coerceIn(25, 100).toString(),
        "workers" to s.workerLimit.coerceIn(0, 64).toString(),
        "batteryMode" to (s.perfMode == RustSettingsStore.PERF_BATTERY).toString(),
        "animatedTextures" to (!s.gameAnimationsOff).toString(),
        "leafCulling" to (if (s.leafCulling) "solid" else "off")
    )

    /**
     * Kunci yang perlu ditulis: nilai di [wanted] yang berbeda dari yang terakhir ditulis Amber ([applied]), atau dari
     * bawaan Amber ([defaults]) bila belum pernah menulis ([applied] null atau tidak memuat kuncinya).
     */
    internal fun changes(
        wanted: Map<String, String>,
        defaults: Map<String, String>,
        applied: Map<String, String>?
    ): Map<String, String> {
        val result = LinkedHashMap<String, String>()
        for ((key, value) in wanted) {
            val before = applied?.get(key) ?: defaults[key]
            if (value != before) result[key] = value
        }
        return result
    }

    /**
     * Teks horizon-graphics.txt dengan [changes] diterapkan: baris kunci yang sudah ada diganti nilainya (baris ganda
     * untuk kunci yang sama dibuang, mesin memakai yang terakhir), kunci yang belum ada ditambahkan di akhir. Baris
     * lain dibiarkan apa adanya. Mesin membaca barisnya dengan `kunci:nilai` (tanpa spasi di sekitar titik dua yang
     * dituliskan mesin sendiri).
     */
    internal fun merge(text: String, changes: Map<String, String>): String {
        if (changes.isEmpty()) return text
        val done = HashSet<String>()
        val out = ArrayList<String>()
        for (line in text.split("\n")) {
            val key = line.substringBefore(':', "").trim()
            val value = changes[key]
            if (line.contains(':') && value != null) {
                if (done.add(key)) out.add("$key:$value")
            } else {
                out.add(line)
            }
        }
        // Teks yang berakhir dengan baris baru menyisakan satu elemen kosong di ujung: tambahan masuk sebelum itu.
        var end = out.size
        if (end > 0 && out[end - 1].isEmpty()) end--
        val extra = changes.entries.filter { it.key !in done }.map { "${it.key}:${it.value}" }
        out.addAll(end, extra)
        val joined = out.joinToString("\n")
        return if (joined.endsWith("\n")) joined else "$joined\n"
    }

    /**
     * Baris horizon-args.txt untuk pengaturan layar di Pengaturan > Rust yang dikerjakan activity mesin
     * (GameActivity, patch amber7/0022): arah layar, laju layar, dan menghindari poni. Nilai bawaan tidak ditulis,
     * jadi pemain yang tidak menyentuhnya mendapat perilaku mesin seperti sebelumnya.
     */
    internal fun displayArgs(s: RustSettings): List<String> {
        val lines = ArrayList<String>()
        if (s.orientation != "landscape" && s.orientation in RustSettingsStore.ORIENTATIONS) {
            lines.add("AMBER_ORIENTATION=${s.orientation}")
        }
        if (s.displayHz in RustSettingsStore.DISPLAY_RATES && s.displayHz > 0) lines.add("AMBER_DISPLAY_HZ=${s.displayHz}")
        if (s.avoidCutout) lines.add("AMBER_AVOID_CUTOUT=1")
        return lines
    }

    /** Isi horizon-graphics.txt sebagai peta `kunci -> nilai` (baris `kunci:nilai`; untuk kunci ganda yang terakhir berlaku, seperti di mesin). */
    internal fun parseGraphics(text: String): Map<String, String> {
        val map = HashMap<String, String>()
        for (line in text.split("\n")) {
            val colon = line.indexOf(':')
            if (colon > 0) map[line.substring(0, colon).trim()] = line.substring(colon + 1).trim()
        }
        return map
    }

    /**
     * Arah sebaliknya dari [desired]: pilihan Amber [current] setelah nilai yang pemain ubah di dalam game ([engine], isi
     * horizon-graphics.txt) diambil. Sebuah kunci diambil hanya bila nilai di game berbeda dari catatan terakhir
     * ([applied], atau bawaan Amber bila belum ada catatan) DAN Amber sendiri belum mengubahnya sejak catatan itu.
     * Nilai yang tidak dikenal diabaikan.
     */
    internal fun adopt(current: RustSettings, engine: Map<String, String>, applied: Map<String, String>?): RustSettings {
        val defaults = desired(RustSettings())
        val wanted = desired(current)
        fun changed(key: String): String? {
            val value = engine[key] ?: return null
            val before = applied?.get(key) ?: defaults[key]
            return if (value != before && wanted[key] == before) value else null
        }
        var next = current
        when (changed("graphicsApi")) {
            "vulkan" -> next = next.copy(renderer = "vulkan")
            "opengl" -> next = next.copy(renderer = "open-gl")
            "auto" -> next = next.copy(renderer = RustSettingsStore.RENDERER_COMPAT)
        }
        changed("resolutionScale")?.toIntOrNull()?.let { next = next.copy(renderScale = it.coerceIn(25, 100)) }
        changed("workers")?.toIntOrNull()?.let { next = next.copy(workerLimit = it.coerceIn(0, 64)) }
        // Hemat baterai di game menggantikan mode performa lain; dimatikan di game hanya melepas mode baterai.
        when (changed("batteryMode")) {
            "true" -> next = next.copy(perfMode = RustSettingsStore.PERF_BATTERY)
            "false" -> if (next.perfMode == RustSettingsStore.PERF_BATTERY) {
                next = next.copy(perfMode = RustSettingsStore.PERF_NORMAL)
            }
        }
        when (changed("animatedTextures")) {
            "true" -> next = next.copy(gameAnimationsOff = false)
            "false" -> next = next.copy(gameAnimationsOff = true)
        }
        when (changed("leafCulling")) {
            "solid" -> next = next.copy(leafCulling = true)
            "off" -> next = next.copy(leafCulling = false)
        }
        return next
    }

    /**
     * Pilihan Amber [current] setelah perubahan yang pemain buat di dalam game diambil ([adopt]); dipanggil saat tab Rust
     * dibuka. Hanya membaca: pemanggil menyimpan hasilnya lalu memanggil [noteAdopted], supaya catatan tidak pernah
     * mendahului pilihan Amber yang tersimpan. Berjalan di thread pemanggil (latar). Tidak pernah melempar: gagal
     * berarti [current] dikembalikan apa adanya.
     */
    fun adoptEngineChanges(context: Context, current: RustSettings): RustSettings {
        try {
            val dir = HorizonContent.gameHome(StarlingEngine.engineHome(context.applicationContext))
            val graphics = File(dir, GRAPHICS_FILE)
            if (!graphics.isFile) return current
            return adopt(current, parseGraphics(graphics.readText()), readApplied(File(dir, APPLIED_FILE)))
        } catch (e: Exception) {
            LauncherLog.w(TAG, "Perubahan di dalam game tidak diambil ke pengaturan Amber: ${e.message}", e)
            return current
        }
    }

    /**
     * Mencatat nilai yang baru diambil ([adoptEngineChanges], dari [before] menjadi [after]) sebagai sudah diterapkan,
     * jadi PLAY berikutnya tidak menimpanya dengan nilai Amber yang lama. Dipanggil setelah [after] tersimpan.
     */
    fun noteAdopted(context: Context, before: RustSettings, after: RustSettings) {
        try {
            if (before == after) return
            val dir = HorizonContent.gameHome(StarlingEngine.engineHome(context.applicationContext))
            if (!dir.isDirectory) return
            val appliedFile = File(dir, APPLIED_FILE)
            val was = desired(before)
            val record = LinkedHashMap<String, String>(readApplied(appliedFile) ?: desired(RustSettings()))
            for ((key, value) in desired(after)) {
                if (value != was[key]) record[key] = value
            }
            val json = JSONObject()
            for ((key, value) in record) json.put(key, value)
            replace(dir, appliedFile, json.toString(2))
        } catch (e: Exception) {
            LauncherLog.w(TAG, "Nilai dari dalam game tidak dicatat: ${e.message}", e)
        }
    }

    /**
     * Menulis pilihan Amber ke folder game Starling sebelum mesin dibuka. Berjalan di thread pemanggil (mesin membaca
     * berkasnya begitu mulai). Tidak pernah melempar: gagal berarti Starling memakai pengaturannya sendiri.
     */
    fun sync(context: Context) {
        try {
            val app = context.applicationContext
            val dir = HorizonContent.gameHome(StarlingEngine.engineHome(app))
            if (!dir.isDirectory && !dir.mkdirs()) return
            val wanted = desired(RustSettingsStore.readNow(app))
            val appliedFile = File(dir, APPLIED_FILE)
            val toWrite = changes(wanted, desired(RustSettings()), readApplied(appliedFile))
            if (toWrite.isNotEmpty()) {
                val graphics = File(dir, GRAPHICS_FILE)
                val before = if (graphics.isFile) graphics.readText() else ""
                if (!replace(dir, graphics, merge(before, toWrite))) return
            }
            val record = JSONObject()
            for ((key, value) in wanted) record.put(key, value)
            replace(dir, appliedFile, record.toString(2))
        } catch (e: Exception) {
            LauncherLog.w(TAG, "Pengaturan Amber tidak diteruskan ke Rust: ${e.message}", e)
        }
    }

    private fun readApplied(file: File): Map<String, String>? {
        if (!file.isFile) return null
        return try {
            val json = JSONObject(file.readText())
            val map = HashMap<String, String>()
            for (key in json.keys()) map[key] = json.optString(key)
            map
        } catch (e: Exception) {
            // Catatan rusak: dianggap belum pernah menulis, jadi hanya yang bukan bawaan yang ditulis.
            LauncherLog.w(TAG, "$APPLIED_FILE rusak, dianggap kosong: ${e.message}")
            null
        }
    }

    /** Tulis ke berkas sementara lalu pindahkan, supaya mesin tidak pernah membaca separuh isi. */
    private fun replace(dir: File, target: File, text: String): Boolean {
        val temp = File(dir, target.name + TEMP_SUFFIX)
        return try {
            temp.writeText(text)
            if (temp.renameTo(target)) {
                true
            } else {
                if (target.exists()) target.delete()
                val moved = temp.renameTo(target)
                if (!moved) temp.delete()
                moved
            }
        } catch (e: Exception) {
            temp.delete()
            LauncherLog.w(TAG, "${target.name} gagal ditulis: ${e.message}", e)
            false
        }
    }
}
