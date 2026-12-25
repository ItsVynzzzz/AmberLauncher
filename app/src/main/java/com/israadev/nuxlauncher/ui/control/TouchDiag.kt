package com.israadev.nuxlauncher.ui.control

import android.content.pm.PackageManager
import android.view.MotionEvent
import com.israadev.nuxlauncher.core.crash.LauncherLog

/**
 * Catatan singkat soal layar sentuh di laporan sesi, untuk keluhan "tidak bisa multi touch". Membedakan
 * masalah di launcher dari masalah di HP:
 *  - maksJari: jari terbanyak yang pernah diterima bersamaan sesi ini;
 *  - dibatalkan: berapa kali Android mencabut sentuhan di tengah jalan (mis. gestur tiga jari, gestur
 *    kembali dari tepi layar, penolak telapak tangan, atau Game Turbo);
 *  - layar: kemampuan multi sentuh yang dilaporkan HP.
 *
 * Hanya dipakai dari thread utama. Per event cuma satu perbandingan, tanpa alokasi.
 */
internal object TouchDiag {
    private var maxFingers = 0
    private var cancels = 0

    /** Dipanggil dari GameActivity.dispatchTouchEvent untuk sentuhan jari (bukan mouse). */
    fun onTouch(event: MotionEvent) {
        if (event.pointerCount > maxFingers) maxFingers = event.pointerCount
        val action = event.actionMasked
        if (action == MotionEvent.ACTION_CANCEL ||
            // Android 13+: satu jari saja yang dibatalkan (biasanya dianggap telapak tangan).
            (action == MotionEvent.ACTION_POINTER_UP && (event.flags and MotionEvent.FLAG_CANCELED) != 0)
        ) {
            cancels++
        }
    }

    fun report(pm: PackageManager, sink: ((String) -> Unit)?) {
        val screen = when {
            pm.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN_MULTITOUCH_JAZZHAND) -> "5 jari atau lebih"
            pm.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN_MULTITOUCH_DISTINCT) -> "2 jari"
            else -> "multi sentuh terbatas"
        }
        val body = "maksJari=$maxFingers dibatalkan=$cancels layar=$screen"
        LauncherLog.event("Sentuh", body)
        sink?.invoke("[Sentuh] $body")
    }
}
