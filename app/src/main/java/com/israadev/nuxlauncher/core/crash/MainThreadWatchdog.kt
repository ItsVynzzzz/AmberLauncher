package com.israadev.nuxlauncher.core.crash

import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import java.io.File

/**
 * Pemantau thread utama, HANYA dinyalakan di build uji (nama versi memuat "-uji"). Bila layar launcher macet
 * sampai dialog "tidak menanggapi" muncul, log biasa tidak punya jejaknya karena Android baru menulis jejak ANR
 * setelah proses selesai dimatikan. Di sini thread latar kecil menitipkan satu tugas ke thread utama tiap detik;
 * kalau tugas itu tidak dijalankan dalam 3 detik, jejak tumpukan thread utama (sedang mengerjakan apa) dan keadaan
 * thread penting ditulis ke buku harian launcher ([LauncherLog]), lalu laporan itu ikut terbagikan.
 *
 * Murah: satu thread berprioritas terendah yang bangun sekali per detik, tidak menyentuh thread utama selain
 * satu pesan kosong, dan tidak pernah dipasang di build rilis.
 */
object MainThreadWatchdog {
    private const val TAG = "Hang"
    private const val CHECK_MS = 1000L

    /** Lama menunggu sebelum jejak diambil: cuplikan pertama, kedua, dan ketiga (ms). */
    private val SNAPSHOT_AT_MS = longArrayOf(3000L, 5000L, 8000L)

    @Volatile
    private var started = false

    /** Waktu (uptime) tugas titipan dikirim; 0 = tidak ada yang menunggu. */
    @Volatile
    private var postedAt = 0L

    private val main = Handler(Looper.getMainLooper())
    private val beat = Runnable { postedAt = 0L }

    fun start() {
        if (started) return
        started = true
        try {
            val thread = Thread({ watch() }, "amber-watchdog")
            thread.isDaemon = true
            thread.priority = Thread.MIN_PRIORITY
            thread.start()
        } catch (_: Throwable) {
        }
    }

    private fun watch() {
        var snapshots = 0
        var stalled = false
        var longest = 0L
        var lastLoop = SystemClock.uptimeMillis()
        try {
            while (true) {
                if (postedAt == 0L) {
                    postedAt = SystemClock.uptimeMillis()
                    main.post(beat)
                }
                try {
                    Thread.sleep(CHECK_MS)
                } catch (_: InterruptedException) {
                    return
                }
                val now = SystemClock.uptimeMillis()
                // Thread ini sendiri terlambat jauh: seluruh proses sempat dibekukan sistem, bukan thread utama yang macet.
                if (now - lastLoop > CHECK_MS * 3) {
                    postedAt = 0L
                    stalled = false
                    snapshots = 0
                    longest = 0L
                    lastLoop = now
                    continue
                }
                lastLoop = now

                val sent = postedAt
                val waited = if (sent == 0L) 0L else now - sent
                if (waited >= SNAPSHOT_AT_MS[0]) {
                    stalled = true
                    if (waited > longest) longest = waited
                    if (snapshots < SNAPSHOT_AT_MS.size && waited >= SNAPSHOT_AT_MS[snapshots]) {
                        snapshots++
                        report(waited, snapshots)
                    }
                } else if (stalled && sent == 0L) {
                    LauncherLog.w(TAG, "Thread utama pulih setelah macet sekitar ${longest / 1000f} detik")
                    stalled = false
                    snapshots = 0
                    longest = 0L
                }
            }
        } catch (_: Throwable) {
        }
    }

    private fun report(waited: Long, number: Int) {
        try {
            val stack = Looper.getMainLooper().thread.stackTrace
            val trace = Throwable("Jejak thread utama").also { it.stackTrace = stack }
            LauncherLog.w(
                TAG,
                "Thread utama tidak menanggapi ${waited / 1000f} detik (cuplikan $number dari ${SNAPSHOT_AT_MS.size}). " +
                    "Thread: ${describeThreads()}",
                trace
            )
        } catch (_: Throwable) {
        }
    }

    /**
     * Keadaan thread yang paling menentukan, dibaca dari /proc: thread utama dan RenderThread (R = bekerja,
     * S = menunggu, D = tertahan di driver), ditambah thread lain yang sedang tertahan di driver.
     */
    private fun describeThreads(): String {
        return try {
            val own = Process.myPid()
            val parts = ArrayList<String>()
            val tasks = File("/proc/self/task").listFiles() ?: return "tidak terbaca"
            for (task in tasks) {
                val tid = task.name.toIntOrNull() ?: continue
                val stat = File(task, "stat").readText()
                val open = stat.indexOf('(')
                val close = stat.lastIndexOf(')')
                if (open < 0 || close < open + 1 || close + 2 >= stat.length) continue
                val name = stat.substring(open + 1, close)
                val state = stat[close + 2]
                val label = when {
                    tid == own -> "utama"
                    name == "RenderThread" -> name
                    state == 'D' -> name
                    else -> continue
                }
                parts.add("$label[$tid]=$state")
            }
            if (parts.isEmpty()) "tidak ada" else parts.joinToString(", ")
        } catch (_: Throwable) {
            "tidak terbaca"
        }
    }
}
