package com.israadev.nuxlauncher.core.desktop

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Lagu yang sedang diputar, untuk widget musik di Mode Desktop.
 *
 * Sengaja TANPA izin khusus apa pun (tidak memakai akses notifikasi, usage stats, atau layanan aksesibilitas yang
 * memancing peringatan Google Play Protect). Sumbernya hanya dua hal biasa:
 *  1. Siaran pemutar musik (metachanged, playstatechanged, dst.) yang dikirim banyak aplikasi musik. Penerimanya didaftarkan
 *     lewat kode hanya selama ada widget musik di desktop, lalu dilepas lagi.
 *  2. AudioManager.isMusicActive (milik aplikasi sendiri) untuk tahu apakah ada suara musik yang benar-benar terdengar.
 *
 * Konsekuensinya: hanya pemutar yang mengirim siaran yang terbaca judulnya (Musik bawaan, banyak pemutar lokal, Spotify
 * bila "Device broadcast status" dinyalakan, dll.). Pemutar yang tidak mengirim siaran tetap terdeteksi "ada audio
 * diputar", tapi tanpa judul. Isinya hanya disimpan di memori, tidak pernah ditulis ke berkas atau dikirim ke mana pun.
 */
data class NowPlayingState(
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    /** Kata terakhir dari pemutar lewat siaran (main/jeda). */
    val flagPlaying: Boolean = false,
    /** Ada suara musik yang terdengar di HP saat ini (dibaca dari AudioManager). */
    val audioActive: Boolean = false
) {
    val hasTrack: Boolean get() = title.isNotBlank()

    /** Judul diketahui dan benar-benar sedang berbunyi. */
    val playing: Boolean get() = flagPlaying && audioActive
}

object NowPlaying {
    private val _state = MutableStateFlow(NowPlayingState())
    val state: StateFlow<NowPlayingState> = _state.asStateFlow()

    private var users = 0
    private var receiver: BroadcastReceiver? = null
    private var appContext: Context? = null
    private val handler = Handler(Looper.getMainLooper())
    private val pollRunnable = Runnable { poll() }

    /** Siaran lama yang dikirim banyak pemutar, dan yang dikirim beberapa pemutar populer. Aksi yang tidak dikenal tak berbahaya. */
    private val ACTIONS = arrayOf(
        "com.android.music.metachanged",
        "com.android.music.playstatechanged",
        "com.android.music.playbackcomplete",
        "com.android.music.queuechanged",
        "com.spotify.music.metadatachanged",
        "com.spotify.music.playbackstatechanged",
        "com.miui.player.metachanged",
        "com.miui.player.playstatechanged",
        "com.htc.music.metachanged",
        "com.htc.music.playstatechanged",
        "com.sec.android.app.music.metachanged",
        "com.sec.android.app.music.playstatechanged",
        "com.samsung.sec.android.MusicPlayer.metachanged",
        "com.samsung.sec.android.MusicPlayer.playstatechanged",
        "com.andrew.apollo.metachanged",
        "com.andrew.apollo.playstatechanged",
        "com.amazon.mp3.metachanged",
        "com.amazon.mp3.playstatechanged",
        "com.rdio.android.metachanged",
        "com.rdio.android.playstatechanged",
        "fm.last.android.metachanged",
        "fm.last.android.playbackstatechanged"
    )

    /** Dipanggil dari tampilan yang memuat widget musik; tiap acquire harus dibalas satu release. Hanya di thread utama. */
    fun acquire(context: Context) {
        users++
        if (users == 1) {
            val app = context.applicationContext
            appContext = app
            register(app)
        }
        poll()
    }

    fun release() {
        if (users > 0) users--
        if (users == 0) {
            handler.removeCallbacks(pollRunnable)
            unregister()
            appContext = null
            _state.value = NowPlayingState()
        }
    }

    /** Baca apakah ada musik yang terdengar. Murah; dipanggil berkala hanya selama launcher di depan. */
    fun poll() {
        val app = appContext ?: return
        val active = try {
            (app.getSystemService(Context.AUDIO_SERVICE) as? AudioManager)?.isMusicActive == true
        } catch (_: Throwable) {
            false
        }
        _state.update { if (it.audioActive == active) it else it.copy(audioActive = active) }
    }

    /** Baca ulang sebentar lagi: suara baru berbunyi sesaat setelah siaran atau tombol media dikirim. */
    fun pollSoon() {
        handler.removeCallbacks(pollRunnable)
        handler.postDelayed(pollRunnable, 700L)
    }

    /** Tombol media sistem: KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE / NEXT / PREVIOUS. Dikirim ke pemutar yang paling baru aktif. */
    fun sendKey(context: Context, keyCode: Int) {
        try {
            val audio = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            val now = SystemClock.uptimeMillis()
            audio.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
            audio.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
        } catch (_: Throwable) {
        }
    }

    private fun register(app: Context) {
        if (receiver != null) return
        val filter = IntentFilter()
        for (a in ACTIONS) filter.addAction(a)
        val r = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent != null) onBroadcast(intent)
            }
        }
        try {
            ContextCompat.registerReceiver(app, r, filter, ContextCompat.RECEIVER_EXPORTED)
            receiver = r
        } catch (_: Throwable) {
            receiver = null
        }
    }

    private fun unregister() {
        val r = receiver ?: return
        receiver = null
        try {
            appContext?.unregisterReceiver(r)
        } catch (_: Throwable) {
        }
    }

    private fun onBroadcast(intent: Intent) {
        val action = intent.action ?: return
        val title = clean(intent.getStringExtra("track") ?: intent.getStringExtra("title"))
        val artist = clean(intent.getStringExtra("artist"))
        val album = clean(intent.getStringExtra("album"))
        val explicit: Boolean? = if (intent.hasExtra("playing")) intent.getBooleanExtra("playing", false) else null
        val finished = action.endsWith("playbackcomplete")
        _state.update { old ->
            var s = old
            if (title.isNotEmpty()) s = s.copy(title = title, artist = artist, album = album)
            s = when {
                finished -> s.copy(flagPlaying = false)
                explicit != null -> s.copy(flagPlaying = explicit)
                title.isNotEmpty() -> s.copy(flagPlaying = true)
                else -> s
            }
            s
        }
        poll()
        pollSoon()
    }

    /** Teks dari aplikasi lain tidak dipercaya: buang karakter kontrol dan batasi panjangnya. */
    private fun clean(raw: String?): String {
        if (raw == null) return ""
        val sb = StringBuilder()
        for (ch in raw) {
            if (sb.length >= 120) break
            sb.append(if (ch.isISOControl()) ' ' else ch)
        }
        return sb.toString().trim()
    }
}
