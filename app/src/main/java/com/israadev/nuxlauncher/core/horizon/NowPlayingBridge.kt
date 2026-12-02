package com.israadev.nuxlauncher.core.horizon

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import com.israadev.nuxlauncher.core.crash.LauncherLog
import org.json.JSONObject
import java.io.File

/**
 * Jembatan "lagu yang sedang diputar" untuk mod Amber Lyrics di mesin Rust (docs/amber-lyrics.md).
 *
 * Selama game Rust berjalan, proses mesin (:rust) mendengarkan siaran (broadcast) dari pemutar musik ([NowPlayingBroadcast]),
 * lalu menulis judul, artis, album, panjang, dan posisi lagu ke `config/amber_lyrics/now_playing.json` di folder game.
 * Mod di dalam mesin membaca berkas itu dan mencari lirik.
 *
 * Sengaja tanpa "Akses notifikasi": layanan pembaca notifikasi di app yang dipasang dari luar Play Store bisa diblokir
 * Play Protect, dan Android 13+ mengunci izinnya untuk app seperti itu. Pendengar siaran tidak butuh izin apa pun,
 * tidak membaca notifikasi, dan tidak punya pekerjaan terjadwal: ia hanya bergerak saat pemutar mengirim siaran.
 */
object NowPlayingBridge {
    const val FOLDER = "amber_lyrics"
    const val FILE = "now_playing.json"

    /** Berkas yang dibaca mod. Folder game sama dengan yang dipakai mesin (profil terpilih ikut dihormati). */
    fun file(context: Context): File =
        File(HorizonContent.gameHome(StarlingEngine.engineHome(context)), "config/$FOLDER/$FILE")

    // Keadaan terakhir dan pendengarnya. Satu proses (:rust) memegang keduanya.
    private var track: NowPlayingTrack? = null
    private var receiver: BroadcastReceiver? = null

    // Isi yang terakhir ditulis: lagu yang sama dengan posisi yang sama tidak perlu menulis ulang.
    private var lastWritten: String? = null

    /** Dipanggil sekali di proses mesin Rust. Lagu dari sesi sebelumnya sudah tidak berlaku, jadi berkasnya dihapus. */
    @Synchronized
    fun start(context: Context) {
        if (receiver != null) return
        val app = context.applicationContext
        clear(app)
        val created = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                handle(context, intent)
            }
        }
        val filter = IntentFilter()
        for (action in NowPlayingBroadcast.ACTIONS) filter.addAction(action)
        try {
            // Siaran datang dari app lain, jadi pendengarnya harus "exported". Isinya hanya dibaca dari kunci yang dikenal.
            ContextCompat.registerReceiver(app, created, filter, ContextCompat.RECEIVER_EXPORTED)
            receiver = created
        } catch (e: Exception) {
            LauncherLog.w("NowPlaying", "Pendengar siaran lagu tidak bisa dipasang: ${e.message}", e)
        }
    }

    @Synchronized
    private fun handle(context: Context, intent: Intent) {
        try {
            val action = intent.action ?: return
            val extras = HashMap<String, Any?>()
            val bundle = intent.extras
            if (bundle != null) {
                for (key in NowPlayingBroadcast.EXTRA_KEYS) {
                    if (bundle.containsKey(key)) {
                        @Suppress("DEPRECATION")
                        extras[key] = bundle.get(key)
                    }
                }
            }
            val next = NowPlayingBroadcast.reduce(track, action, extras, System.currentTimeMillis())
            track = next
            if (next == null) clear(context) else write(context, next)
        } catch (_: Exception) {
            // Siaran yang aneh tidak boleh mengganggu game.
        }
    }

    /** Menulis [state] ke berkas (sementara dulu, lalu dipindah, supaya mod tidak pernah membaca separuh isi). */
    private fun write(context: Context, state: NowPlayingTrack) {
        try {
            // Rust belum pernah dipakai: tidak membuat folder datanya hanya demi berkas ini.
            if (!StarlingEngine.engineHome(context).isDirectory) return
            val target = file(context)
            val text = JSONObject()
                .put("title", state.title)
                .put("artist", state.artist)
                .put("album", state.album)
                .put("duration_ms", state.durationMs.coerceAtLeast(0L))
                .put("position_ms", state.positionMs.coerceAtLeast(0L))
                .put("playing", state.playing)
                .put("updated_at_ms", state.updatedAtMs)
                .toString()
            // Sama kecuali cap waktunya: tidak perlu menulis ulang.
            val comparable = text.replace(Regex("\"updated_at_ms\":\\d+"), "")
            if (comparable == lastWritten && target.isFile) return
            val dir = target.parentFile ?: return
            dir.mkdirs()
            val temp = File(dir, "$FILE.tmp")
            temp.writeText(text)
            if (!temp.renameTo(target)) {
                target.delete()
                temp.renameTo(target)
            }
            lastWritten = comparable
        } catch (_: Exception) {
            // Penyimpanan penuh atau folder tak bisa ditulis: lirik saja yang tidak muncul, game tidak terganggu.
        }
    }

    /** Menghapus berkas: tidak ada lagu yang diketahui. */
    @Synchronized
    fun clear(context: Context) {
        lastWritten = null
        track = null
        try {
            val target = file(context)
            if (target.isFile) target.delete()
        } catch (_: Exception) {
        }
    }
}
