package com.israadev.nuxlauncher.starling

import android.app.Activity
import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import com.israadev.nuxlauncher.core.crash.LauncherLog
import com.israadev.nuxlauncher.ui.i18n.Tr
import java.util.function.IntSupplier

/**
 * Penahan sentuhan untuk mesin Rust (proses :rust).
 *
 * Mesin membaca sentuhan di thread game-nya sendiri. Selama thread itu terjebak dalam satu panggilan yang lama
 * (peralihan dari layar loading ke game memakan beberapa detik, pembangunan shader bisa menahan satu frame selama
 * itu), sentuhan yang masuk tidak dibaca siapa pun, dan setelah lima detik Android menampilkan "tidak ada
 * tanggapan" dengan pilihan menutup aplikasi. Itu yang terjadi bila pemain mengetuk layar saat game masih memuat.
 *
 * Mesin melaporkan sudah berapa lama thread game-nya berada di satu panggilan ([IntSupplier], amber_input::busy_ms,
 * patch amber7/0024). Selama laporan itu panjang, jendela bening di atas game menelan sentuhan: jendela game tidak
 * menerima apa pun, jadi tidak ada yang menunggu. Jendela itu hanya ada selama mesin sibuk (tidak ada lapisan
 * tambahan saat game berjalan normal) dan tidak mengambil fokus, jadi tombol dan papan ketik tetap ke mesin.
 * Setelah sekitar satu detik sebuah tulisan kecil memberi tahu pemain bahwa game masih memuat.
 *
 * Sentuhan yang sudah masuk sebelum penahan terpasang tetap menunggu di antrean jendela game. Karena itu pekerjaan
 * yang pasti lama (peralihan dari layar judul ke game) diumumkan mesin lebih dulu: laporannya langsung panjang
 * dan mesin menunggu sebentar sambil terus membaca sentuhan, baru memulai. Untuk macet yang tidak bisa
 * diumumkan, penahan terpasang setelah [ENGAGE_MS].
 *
 * Bila mesin tidak pernah selesai (macet sungguhan), penahan dilepas sendiri setelah [GIVE_UP_MS] supaya Android
 * tetap bisa menawarkan menutup aplikasi. Jalan di thread utama proses :rust, yang bebas dari thread game.
 */
object StarlingTouchGuard {
    /** Seberapa sering laporan mesin dibaca. */
    private const val POLL_MS = 50L

    /**
     * Mesin sibuk selama ini (ms) di satu panggilan: sentuhan mulai ditahan. Satu frame yang berat tidak sampai sini;
     * pekerjaan yang diumumkan mesin langsung dihitung panjang dan tidak menunggu batas ini.
     */
    private const val ENGAGE_MS = 500

    /** Di bawah ini (ms) mesin dianggap sudah bebas. */
    private const val FREE_MS = 200

    /** Berapa pembacaan berturut-turut yang bebas sebelum penahan dilepas (menghindari buka-tutup berulang). */
    private const val FREE_POLLS = 3

    /** Tulisan "masih memuat" baru muncul setelah penahan terpasang selama ini. */
    private const val HINT_AFTER_MS = 1000L

    /** Batas satu penahanan; lewat dari ini mesin dianggap macet dan sentuhan dilepas. Peralihan ke game di HP lemah bisa belasan detik. */
    private const val GIVE_UP_MS = 40_000L

    /** Paling banyak berapa pergantian yang dicatat per sesi, supaya log tidak penuh. */
    private const val MAX_LOGGED = 12

    private var handler: Handler? = null
    private var activity: Activity? = null
    private var busy: IntSupplier? = null
    private var dialog: Dialog? = null
    private var root: FrameLayout? = null
    private var engagedAt = 0L
    private var freePolls = 0
    private var hintShown = false
    private var gaveUp = false
    private var logged = 0

    private val poll = object : Runnable {
        override fun run() {
            val h = handler ?: return
            val act = activity ?: return
            try {
                step(act)
            } catch (error: Throwable) {
                // Laporan mesin tidak terbaca (fungsi native hilang?): penahan berhenti, mesin jalan seperti biasa.
                release()
                handler = null
                activity = null
                log("Penahan sentuhan berhenti: $error")
                return
            }
            h.postDelayed(this, POLL_MS)
        }
    }

    /** Dipasang dari GameActivity milik mesin (patch amber7/0024). [busy] dipanggil dari thread utama. */
    fun attach(activity: Activity, busy: IntSupplier) {
        if (handler != null) return
        this.activity = activity
        this.busy = busy
        val h = Handler(Looper.getMainLooper())
        handler = h
        h.postDelayed(poll, POLL_MS)
    }

    fun detach() {
        handler?.removeCallbacksAndMessages(null)
        handler = null
        release()
        activity = null
        busy = null
    }

    private fun step(activity: Activity) {
        val ms = busy?.asInt ?: return
        val now = SystemClock.uptimeMillis()
        if (dialog == null) {
            if (gaveUp) {
                if (ms < FREE_MS) gaveUp = false
            } else if (ms >= ENGAGE_MS) {
                engage(activity, now, ms)
            }
            return
        }
        if (ms < FREE_MS) freePolls++ else freePolls = 0
        if (freePolls >= FREE_POLLS) {
            val held = now - engagedAt
            release()
            note("Mesin bebas lagi setelah $held ms: sentuhan diteruskan ke game")
            return
        }
        val held = now - engagedAt
        if (held >= GIVE_UP_MS) {
            gaveUp = true
            release()
            note("Mesin masih sibuk setelah $held ms: sentuhan dilepas supaya Android bisa menawarkan menutup aplikasi")
            return
        }
        if (!hintShown && held >= HINT_AFTER_MS) showHint(activity)
    }

    /** Memasang jendela bening yang menelan sentuhan di atas game. */
    private fun engage(activity: Activity, now: Long, busyMs: Int) {
        if (activity.isFinishing || activity.isDestroyed) return
        val overlay = Dialog(activity, android.R.style.Theme_Translucent_NoTitleBar_Fullscreen)
        val window = overlay.window ?: return
        window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        // Tidak mengambil fokus: tombol dan papan ketik tetap ke jendela mesin. Menerima sentuhan: itulah gunanya.
        window.addFlags(
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        )
        window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            // Sampai ke tepi layar, termasuk di sisi poni; minSdk 26 tidak punya mode ini.
            val params = window.attributes
            params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            window.attributes = params
        }
        val content = FrameLayout(activity)
        content.setOnTouchListener { _, _ -> true }
        overlay.setCancelable(false)
        overlay.setCanceledOnTouchOutside(false)
        overlay.setContentView(content)
        try {
            overlay.show()
        } catch (error: Throwable) {
            log("Penahan sentuhan gagal ditampilkan: $error")
            return
        }
        dialog = overlay
        root = content
        engagedAt = now
        freePolls = 0
        hintShown = false
        note("Mesin sibuk ($busyMs ms di satu panggilan): sentuhan ditahan supaya Android tidak menandainya tidak merespons")
    }

    /** Tulisan kecil bergaya kaca di bawah layar: game masih memuat, sentuhan ditahan sebentar. */
    private fun showHint(activity: Activity) {
        hintShown = true
        val parent = root ?: return
        val density = activity.resources.displayMetrics.density
        fun dp(value: Int): Int = (value * density + 0.5f).toInt()
        val label = TextView(activity)
        label.text = Tr.t("Game masih dimuat. Sentuhan ditahan sampai siap.")
        label.setTextColor(0xFFF4F3EE.toInt())
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        label.setPadding(dp(16), dp(8), dp(16), dp(8))
        // Warna dan garis tepi yang sama dengan kaca Amber (Amber.Glass dan Amber.LineStrong).
        val glass = GradientDrawable()
        glass.setColor(0xD9111111.toInt())
        glass.cornerRadius = dp(18).toFloat()
        glass.setStroke(dp(1), 0x4DFFFFFF)
        label.background = glass
        val params = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        )
        params.bottomMargin = dp(28)
        parent.addView(label, params)
    }

    private fun release() {
        try {
            dialog?.dismiss()
        } catch (_: Throwable) {
        }
        dialog = null
        root = null
        freePolls = 0
        hintShown = false
    }

    /** Dicatat ke log launcher (bisa diekspor): proses :rust tidak terlihat pemain. Dibatasi supaya log tidak penuh. */
    private fun note(message: String) {
        if (logged >= MAX_LOGGED) return
        logged++
        log(message)
    }

    private fun log(message: String) {
        try {
            LauncherLog.event("PenahanSentuhan", message)
        } catch (_: Throwable) {
        }
        try {
            android.util.Log.i("AmberGuard", message)
        } catch (_: Throwable) {
        }
    }
}
