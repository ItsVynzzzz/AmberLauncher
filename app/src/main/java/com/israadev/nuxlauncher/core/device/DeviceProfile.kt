package com.israadev.nuxlauncher.core.device

import android.content.Context
import android.os.Build
import android.view.Display
import android.view.WindowManager
import com.israadev.nuxlauncher.core.models.LauncherSettings
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Setelan performa yang diturunkan dari kemampuan HP (RAM dan layar), BUKAN dari nama model.
 *
 * Tidak ada lagi profil khusus per model HP: semua HP lewat jalur yang sama, jadi perilaku bawaan
 * launcher terlihat apa adanya di HP mana pun, termasuk HP pengembang. Optimasi JVM (mode Auto dan
 * Performa) berlaku di semua HP, tidak dibatasi oleh besar RAM.
 */
object DeviceProfiles {
    /**
     * Mode "Performa" di layar Pengaturan. Id "serial" tetap dipakai di settings.json supaya pilihan
     * pengguna yang sudah tersimpan tidak hilang; hanya nama tampilannya yang diganti.
     */
    const val GC_SERIAL = "serial"

    /** Mode "Default" di layar Pengaturan: tanpa flag GC dari launcher. */
    const val GC_DEFAULT = "default"

    /** Mode "Auto" di layar Pengaturan (bawaan): G1 dengan generasi muda dibatasi, di semua HP. */
    const val GC_AUTO = "auto"

    /** Layar 90/120 Hz dikunci ke frekuensi ini bila pengguna menyalakan "Kunci layar 60 Hz". */
    const val GENERAL_LOCK_HZ = 60f

    /** Layar dianggap "tinggi" (layak punya saklar kunci 60 Hz) bila mendukung frekuensi sebesar ini. */
    private const val HIGH_REFRESH_MIN_HZ = 85f

    /**
     * Flag JIT dan metaspace untuk Java 21, dipasang di mode Auto dan Performa. Terbukti dari log sesi:
     * di JDK 21 tiap kali kode hasil JIT baru mencapai SweeperThreshold (bawaan 15% dari code cache) JVM memicu GC
     * ("CodeCache GC Threshold"), dan tiap kali metaspace melewati MetaspaceSize (bawaan 21 MB) memicu GC
     * ("Metadata GC Threshold"). Di GC Serial dan Parallel keduanya menjadi GC PENUH yang membekukan game 1 sampai 3 detik; game
     * ber-mod memuat banyak kelas dan kode, jadi ini berulang puluhan kali di awal sesi. Di log Oppo A3X dengan code
     * cache 48 MB (dikecilkan ke sana oleh mode Performa lama), 10 GC penuh dalam 30 detik memakan 8,7 detik.
     *
     * - MetaspaceSize 256 MB: GC pertama baru dipicu setelah 256 MB; memori tidak dicadangkan di muka.
     * - SweeperThreshold 50: GC karena kode baru baru dipicu bila lebih dari 50% code cache terisi; pengaman JVM
     *   sendiri (StartAggressiveSweepingAt, 10% sisa) tetap ada, jadi code cache tidak penuh dan JIT tidak mati.
     *
     * Java 17 ke bawah tidak mengenal SweeperThreshold (diabaikan oleh IgnoreUnrecognizedVMOptions yang sudah
     * ada di daftar flag GC).
     */
    private val JIT_STABILITY_FLAGS = listOf(
        "-XX:MetaspaceSize=256m",
        "-XX:SweeperThreshold=50"
    )

    /** Heap awal lama (MB) yang tersimpan di settings.json; nilai sekecil ini dianggap "otomatis". */
    private const val LEGACY_INITIAL_HEAP_MB = 256

    /** Batas generasi muda G1 (persen heap): GC lebih jarang tanpa RAM yang membengkak. */
    private const val G1_MAX_YOUNG_PERCENT = 30

    /** Satu baris identitas HP untuk log, membantu membaca laporan dari HP yang berbeda. */
    fun describeDevice(): String {
        return try {
            "${Build.MANUFACTURER} ${Build.MODEL} (product=${Build.PRODUCT}, board=${Build.BOARD})"
        } catch (_: Throwable) {
            "tidak diketahui"
        }
    }

    fun normalizeGeneralGcMode(mode: String?): String {
        return when (mode) {
            GC_SERIAL -> GC_SERIAL
            GC_DEFAULT -> GC_DEFAULT
            else -> GC_AUTO
        }
    }

    /**
     * Heap awal otomatis. Heap awal kecil membuat G1 memulai dengan generasi muda mungil dan
     * mengumpulkan sampah berkali-kali sampai heap membesar pelan-pelan. Bila nilai tersimpan
     * masih bawaan lama (256 MB), heap awal disamakan dengan heap maksimum.
     */
    fun autoInitialHeapMb(requestedInitMb: Int, maxMb: Int): Int {
        return if (requestedInitMb <= LEGACY_INITIAL_HEAP_MB) maxMb else minOf(requestedInitMb, maxMb)
    }

    /**
     * Heap awal yang dipakai game. Java 8 memakai GC Parallel secara bawaan dan tidak
     * dibatasi generasi mudanya di sini, jadi nilainya dibiarkan seperti pengaturan.
     */
    fun generalInitialHeapMb(requestedInitMb: Int, maxMb: Int, isJava8: Boolean): Int {
        if (isJava8) return minOf(requestedInitMb, maxMb)
        return autoInitialHeapMb(requestedInitMb, maxMb)
    }

    /**
     * Flag GC JVM, sama di semua HP (RAM kecil maupun besar). Mode "auto" (tampil sebagai Auto): batas
     * generasi muda G1 (kosong di Java 8). Mode "serial" (tampil sebagai Performa): GC Parallel, boleh juga di
     * Java 8. Mode "default" (tampil sebagai Default): tanpa flag GC dari launcher. Selalu kosong bila
     * pengguna sudah memilih GC sendiri lewat argumen JVM kustom (dua GC sekaligus membuat JVM gagal start).
     */
    fun generalJvmFlags(isJava8: Boolean, userArgs: String, gcMode: String = GC_AUTO): List<String> {
        if (userSelectsCollector(userArgs)) return emptyList()
        return when (normalizeGeneralGcMode(gcMode)) {
            GC_DEFAULT -> emptyList()
            GC_SERIAL -> performanceFlags()
            else -> {
                if (isJava8) return emptyList()
                listOf(
                    "-XX:+IgnoreUnrecognizedVMOptions",
                    "-XX:+UnlockExperimentalVMOptions",
                    "-XX:G1MaxNewSizePercent=$G1_MAX_YOUNG_PERCENT"
                )
            }
        }
    }

    private fun performanceFlags(): List<String> = listOf(
        // Jaring pengaman: flag yang tidak dikenal runtime Java ini diabaikan, tidak membuat game gagal start.
        "-XX:+IgnoreUnrecognizedVMOptions",
        // Sama seperti Serial (tanpa thread GC latar dan tanpa barrier G1, paling hemat CPU saat bermain), tetapi
        // saat membersihkan memori dipakai semua inti. Serial memakai satu inti: di log HP uji jedanya 267-913 ms.
        "-XX:+UseParallelGC",
        // Generasi muda 25% dari heap: jeda GC pendek dan memori terbatas.
        "-XX:NewRatio=3"
    )

    /**
     * Sidik konfigurasi performa (8 digit heksa) dari nilai yang benar-benar dipakai game: flag JVM, heap,
     * renderer, skala resolusi, dan mode optimasi. Tidak memuat versi launcher, jadi sama di semua versi bila
     * pengaturannya sama. Di log, dua sesi dengan sidik sama berarti beda FPS di antaranya bukan karena
     * pengaturan ini (melainkan HP, suhu, mod, server, atau dunia yang dimainkan).
     */
    fun configFingerprint(
        flags: List<String>, heapMaxMb: Int, heapInitMb: Int, renderer: String, resolutionRatio: Int, gcMode: String
    ): String {
        val text = listOf(flags.joinToString(" "), heapMaxMb, heapInitMb, renderer, resolutionRatio, gcMode)
            .joinToString("|")
        val crc = java.util.zip.CRC32()
        crc.update(text.toByteArray(Charsets.UTF_8))
        return String.format("%08x", crc.value)
    }

    /**
     * Flag JIT dan metaspace yang mencegah GC penuh berulang (lihat [JIT_STABILITY_FLAGS]). Kosong bila launcher
     * tidak memasang flag GC apa pun (mode Default, atau pengguna memilih GC sendiri), supaya "Default" tetap
     * berarti tanpa penyetelan. Flag yang sudah diatur sendiri oleh pengguna di argumen JVM kustom tidak ditimpa.
     * Code cache tidak lagi dikecilkan: itu membuat GC penuh terpicu tiap beberapa MB kode baru.
     */
    fun jitStabilityFlags(gcFlags: List<String>, userArgs: String): List<String> {
        if (gcFlags.isEmpty()) return emptyList()
        return JIT_STABILITY_FLAGS.filter { flag ->
            val name = flag.substringAfter("-XX:").substringBefore('=')
            !userArgs.contains(name)
        }
    }

    private fun userSelectsCollector(userArgs: String): Boolean {
        if (userArgs.isBlank()) return false
        return userArgs.split(" ").any { raw ->
            val token = raw.trim()
            token.startsWith("-XX:+Use") && token.endsWith("GC")
        }
    }

    @Suppress("DEPRECATION")
    private fun displayOf(context: Context): Display? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                context.display
            } else {
                (context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)?.defaultDisplay
            }
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * ID mode layar dengan resolusi sekarang dan frekuensi paling dekat [targetHz]
     * (selisih kurang dari 1 Hz), atau 0 bila tidak ada.
     */
    fun findDisplayModeId(context: Context, targetHz: Float): Int {
        val display = displayOf(context) ?: return 0
        return try {
            val current = display.mode
            var bestId = 0
            var bestDiff = Float.MAX_VALUE
            for (mode in display.supportedModes) {
                if (mode.physicalWidth != current.physicalWidth || mode.physicalHeight != current.physicalHeight) continue
                val diff = abs(mode.refreshRate - targetHz)
                if (diff < 1.0f && diff < bestDiff) {
                    bestId = mode.modeId
                    bestDiff = diff
                }
            }
            bestId
        } catch (_: Throwable) {
            0
        }
    }

    /** True bila layar HP ini mendukung 85 Hz ke atas (90/120 Hz), jadi kunci 60 Hz ada gunanya. */
    fun supportsHighRefresh(context: Context): Boolean {
        val display = displayOf(context) ?: return false
        return try {
            display.supportedModes.any { it.refreshRate >= HIGH_REFRESH_MIN_HZ }
        } catch (_: Throwable) {
            false
        }
    }

    /**
     * Frekuensi layar yang diminta selama game, atau 0 bila layar tidak dikunci.
     * Hanya mengikuti saklar [LauncherSettings.lockRefresh60].
     */
    fun refreshLockTarget(settings: LauncherSettings): Float {
        return if (settings.lockRefresh60) GENERAL_LOCK_HZ else 0f
    }

    /** Frekuensi layar yang sedang aktif, mis. "60Hz"; kosong bila layar tidak dikunci launcher. */
    fun refreshRateLabel(context: Context, generalLock: Boolean = false): String {
        if (!generalLock) return ""
        val display = displayOf(context) ?: return ""
        return try {
            "${display.refreshRate.roundToInt()}Hz"
        } catch (_: Throwable) {
            ""
        }
    }
}
