package com.israadev.nuxlauncher.core.perf

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.os.StatFs
import android.os.SystemClock
import android.system.Os
import android.system.OsConstants
import java.io.File

/**
 * Satu proses milik aplikasi ini (proses utama, game, mesin Rust, installer Forge, dst.).
 *
 * @property name nama proses lengkap dari Android, mis. "com.itsvynzzzz.amberlauncher:game".
 * @property suffix bagian setelah ":" (kosong untuk proses utama).
 * @property rssMb memori yang sedang dipakai proses (MB); -1 bila tidak terbaca.
 * @property cpuPercent pemakaian CPU sebagai persen dari seluruh kapasitas CPU HP; -1 bila belum ada pembanding.
 * @property threads jumlah thread; -1 bila tidak terbaca.
 */
class TaskProcess(
    val pid: Int,
    val name: String,
    val suffix: String,
    val rssMb: Int,
    val cpuPercent: Float,
    val threads: Int
)

/**
 * Satu pembacaan lengkap untuk Pengelola Tugas di Mode Desktop.
 *
 * @property appCpuPercent jumlah CPU semua proses aplikasi ini (persen dari seluruh kapasitas CPU); -1 bila belum ada.
 * @property batteryTempC suhu baterai (derajat Celsius); -1 bila tidak terbaca.
 * @property thermalLevel status panas menurut Android: 0 normal, 1 hangat, 2 panas, 3 sangat panas; -1 bila tidak
 *   tersedia (Android di bawah 10).
 */
class TaskSnapshot(
    val timeMs: Long,
    val totalRamMb: Int,
    val availRamMb: Int,
    val processes: List<TaskProcess>,
    val appCpuPercent: Float,
    val coreCount: Int,
    val batteryTempC: Float,
    val thermalLevel: Int,
    val storageFreeMb: Long,
    val storageTotalMb: Long
) {
    /** Persen RAM HP yang terpakai (0 - 100). */
    val ramUsedPercent: Float
        get() = if (totalRamMb <= 0) 0f else ((totalRamMb - availRamMb) * 100f / totalRamMb).coerceIn(0f, 100f)
}

/**
 * Pembaca data untuk Pengelola Tugas. Hanya memakai yang boleh dibaca aplikasi biasa tanpa izin tambahan:
 * ActivityManager (hanya mengembalikan proses milik aplikasi ini sendiri), berkas /proc milik proses sendiri,
 * siaran baterai, PowerManager, dan StatFs folder data sendiri. Tidak membaca aplikasi lain, tidak membaca daftar
 * aplikasi terpasang, tidak memakai akses penggunaan, dan tidak mengirim apa pun ke luar HP.
 *
 * CPU dihitung dari selisih waktu CPU antara dua pembacaan, jadi pembacaan pertama belum punya angka CPU. Panggil
 * [sample] dari thread latar; satu pembacaan hanya beberapa berkas kecil.
 */
class TaskMonitor(context: Context) {

    private val app: Context = context.applicationContext
    private val ticksPerSecond: Long = readTicksPerSecond()
    private val cores: Int = maxOf(1, Runtime.getRuntime().availableProcessors())
    private var prevTicks: Map<Int, Long> = emptyMap()
    private var prevTimeMs: Long = 0L

    fun sample(): TaskSnapshot {
        val now = SystemClock.elapsedRealtime()

        var totalMb = 0
        var availMb = 0
        val am = app.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        try {
            val info = ActivityManager.MemoryInfo()
            am?.getMemoryInfo(info)
            totalMb = (info.totalMem / MB).toInt()
            availMb = (info.availMem / MB).toInt()
        } catch (_: Throwable) {
        }

        val pkg = app.packageName
        val running = try {
            am?.runningAppProcesses.orEmpty()
        } catch (_: Throwable) {
            emptyList()
        }

        val wallMs = if (prevTimeMs == 0L) 0L else now - prevTimeMs
        val nextTicks = HashMap<Int, Long>()
        val list = ArrayList<TaskProcess>()
        var cpuSum = 0f
        var cpuKnown = false
        for (p in running) {
            val name: String = p.processName ?: continue
            if (name != pkg && !name.startsWith("$pkg:")) continue
            val pid = p.pid
            val ticks = readCpuTicks(File("/proc/$pid/stat"))
            val status = readStatus(pid)
            // Proses yang sudah tidak punya berkas /proc (baru saja mati) tidak ditampilkan.
            if (ticks < 0L && status[0] < 0L) continue
            var pct = -1f
            if (ticks >= 0L) {
                nextTicks[pid] = ticks
                val before = prevTicks[pid]
                if (before != null && wallMs > 0L) {
                    pct = ((ticks - before) * 100_000f / (ticksPerSecond * wallMs * cores)).coerceIn(0f, 100f)
                    cpuSum += pct
                    cpuKnown = true
                }
            }
            list.add(
                TaskProcess(
                    pid = pid,
                    name = name,
                    suffix = if (name == pkg) "" else name.substring(pkg.length + 1),
                    rssMb = if (status[0] >= 0L) (status[0] / 1024L).toInt() else -1,
                    cpuPercent = pct,
                    threads = status[1].toInt()
                )
            )
        }
        prevTicks = nextTicks
        prevTimeMs = now

        // Proses utama dulu, lalu game Java, mesin Rust, dan sisanya urut nama.
        list.sortWith(compareBy<TaskProcess> { order(it.suffix) }.thenBy { it.suffix })

        val storage = readStorage()
        return TaskSnapshot(
            timeMs = now,
            totalRamMb = totalMb,
            availRamMb = availMb,
            processes = list,
            appCpuPercent = if (cpuKnown) cpuSum.coerceIn(0f, 100f) else -1f,
            coreCount = cores,
            batteryTempC = readBatteryTemp(),
            thermalLevel = readThermalLevel(),
            storageFreeMb = storage[0],
            storageTotalMb = storage[1]
        )
    }

    private fun order(suffix: String): Int = when (suffix) {
        "" -> 0
        "game" -> 1
        "rust" -> 2
        else -> 3
    }

    private fun readStorage(): LongArray = try {
        val fs = StatFs(app.filesDir.absolutePath)
        longArrayOf(fs.availableBytes / MB, fs.totalBytes / MB)
    } catch (_: Throwable) {
        longArrayOf(-1L, -1L)
    }

    /** Suhu baterai dari siaran sistem biasa (tanpa izin). */
    private fun readBatteryTemp(): Float = try {
        val intent = app.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val tenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE) ?: Int.MIN_VALUE
        if (tenths == Int.MIN_VALUE) -1f else tenths / 10f
    } catch (_: Throwable) {
        -1f
    }

    private fun readThermalLevel(): Int {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return -1
        return try {
            val power = app.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return -1
            val status = power.currentThermalStatus
            when {
                status < 0 -> -1
                status >= 3 -> 3
                else -> status
            }
        } catch (_: Throwable) {
            -1
        }
    }

    private companion object {
        const val MB = 1024L * 1024L
    }
}

/** Jumlah tick CPU per detik (hampir selalu 100). */
private fun readTicksPerSecond(): Long = try {
    val v = Os.sysconf(OsConstants._SC_CLK_TCK)
    if (v > 0L) v else 100L
} catch (_: Throwable) {
    100L
}

/**
 * utime + stime (tick) dari berkas stat satu proses, atau -1 bila gagal dibaca. Nama proses di baris itu boleh
 * berisi spasi dan kurung, jadi pembacaan dimulai setelah tanda ")" terakhir.
 */
private fun readCpuTicks(statFile: File): Long = try {
    val line = statFile.bufferedReader().use { it.readLine() }
    val close = line?.lastIndexOf(')') ?: -1
    if (line == null || close < 0) {
        -1L
    } else {
        val fields = line.substring(close + 2).split(' ')
        // fields[0] = status (kolom 3); utime = kolom 14, stime = kolom 15.
        if (fields.size < 13) -1L else fields[11].toLong() + fields[12].toLong()
    }
} catch (_: Throwable) {
    -1L
}

/** [VmRSS (kB), jumlah thread] dari /proc/<pid>/status; -1 untuk yang tidak terbaca. */
private fun readStatus(pid: Int): LongArray {
    var rss = -1L
    var threads = -1L
    try {
        File("/proc/$pid/status").bufferedReader().use { reader ->
            while (rss < 0L || threads < 0L) {
                val line = reader.readLine() ?: break
                if (line.startsWith("VmRSS:")) {
                    rss = digitsOf(line)
                } else if (line.startsWith("Threads:")) {
                    threads = digitsOf(line)
                }
            }
        }
    } catch (_: Throwable) {
    }
    return longArrayOf(rss, threads)
}

private fun digitsOf(line: String): Long {
    val digits = line.filter { it.isDigit() }
    return if (digits.isEmpty()) -1L else digits.toLong()
}
