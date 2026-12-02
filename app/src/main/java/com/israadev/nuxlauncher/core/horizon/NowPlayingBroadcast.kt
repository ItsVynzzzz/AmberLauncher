package com.israadev.nuxlauncher.core.horizon

/**
 * Lagu yang sedang diputar menurut siaran (broadcast) pemutar musik. Berkas ini sengaja tanpa kelas Android supaya
 * aturannya mudah diuji. Yang memasang pendengarnya dan menulis berkasnya adalah [NowPlayingBridge].
 */
internal data class NowPlayingTrack(
    val title: String,
    val artist: String = "",
    val album: String = "",
    val durationMs: Long = 0L,
    /** Posisi lagu pada saat [updatedAtMs]. Mod lirik memajukannya sendiri selama [playing]. */
    val positionMs: Long = 0L,
    val playing: Boolean = true,
    val updatedAtMs: Long = 0L
)

internal object NowPlayingBroadcast {
    /**
     * Aksi siaran yang didengarkan. Spotify punya format sendiri (hidupkan "Device Broadcast Status" di aplikasinya,
     * Spotify tidak mengirimnya bila itu mati). Sisanya memakai bentuk siaran musik bawaan Android: judul di `track`.
     * Hanya yang ada di daftar ini yang dibaca; siaran lain diabaikan.
     */
    val ACTIONS = listOf(
        "com.spotify.music.metadatachanged",
        "com.spotify.music.playbackstatechanged",
        "com.android.music.metachanged",
        "com.android.music.playstatechanged",
        "com.android.music.playbackcomplete",
        "com.samsung.sec.android.MusicPlayer.metachanged",
        "com.samsung.sec.android.MusicPlayer.playstatechanged",
        "com.amazon.mp3.metachanged",
        "com.amazon.mp3.playstatechanged"
    )

    /** Kunci isi siaran yang dibaca. Kunci lain tidak disentuh. */
    val EXTRA_KEYS = listOf(
        "track", "artist", "album", "length", "duration", "playbackPosition", "position", "playing", "timeSent"
    )

    private const val MAX_TEXT = 256
    private const val DAY_MS = 24L * 60L * 60L * 1000L

    private enum class Kind { META, STATE, ENDED }

    private fun kindOf(action: String): Kind? = when {
        action.endsWith(".playbackcomplete") -> Kind.ENDED
        action.endsWith(".metadatachanged") || action.endsWith(".metachanged") -> Kind.META
        action.endsWith(".playbackstatechanged") || action.endsWith(".playstatechanged") -> Kind.STATE
        else -> null
    }

    private fun text(value: Any?): String = (value as? String)?.trim().orEmpty().take(MAX_TEXT)

    private fun number(value: Any?): Long? = (value as? Number)?.toLong()

    /** Posisi lagu pada saat [now] bila tidak ada siaran lagi: maju sebesar waktu yang lewat selama diputar. */
    private fun advanced(track: NowPlayingTrack, now: Long): Long {
        if (!track.playing) return track.positionMs
        return (track.positionMs + (now - track.updatedAtMs).coerceAtLeast(0L)).coerceAtLeast(0L)
    }

    /**
     * Keadaan baru setelah satu siaran. [current] = keadaan sebelumnya (null bila belum ada lagu). Hasil null berarti
     * tidak ada lagu yang diketahui: berkas dihapus. Siaran yang tidak dikenal mengembalikan [current] tanpa perubahan.
     */
    fun reduce(current: NowPlayingTrack?, action: String, extras: Map<String, Any?>, nowMs: Long): NowPlayingTrack? {
        val kind = kindOf(action) ?: return current
        if (kind == Kind.ENDED) return null

        // Cap waktu dari pemutar (Spotify: timeSent) bila masuk akal; selain itu waktu terima.
        val sent = number(extras["timeSent"])?.takeIf { kotlin.math.abs(nowMs - it) <= DAY_MS } ?: nowMs
        val title = text(extras["track"])
        val artist = text(extras["artist"])
        val album = text(extras["album"])
        // Panjang lagu: detik atau milidetik tergantung pemutar. Di bawah 10.000 dianggap detik.
        val duration = (number(extras["length"]) ?: number(extras["duration"]))?.let { if (it in 1L..9_999L) it * 1000L else it }
        val position = number(extras["playbackPosition"]) ?: number(extras["position"])
        val playing = extras["playing"] as? Boolean

        val same = current != null && title.isNotEmpty() && current.title == title &&
            (artist.isEmpty() || current.artist == artist)
        val base: NowPlayingTrack = when {
            // Siaran yang membawa judul baru: lagu baru, mulai dari awal.
            title.isNotEmpty() && !same -> NowPlayingTrack(title, artist, album, duration ?: 0L, 0L, true, sent)
            // Tanpa judul: pakai lagu yang sedang berjalan; tanpa lagu, belum ada yang bisa ditulis.
            else -> current ?: return null
        }
        val isNew = !(current != null && base === current)
        val moved = when {
            position != null -> position
            isNew -> 0L
            else -> advanced(base, sent)
        }
        return base.copy(
            album = album.ifEmpty { base.album },
            durationMs = duration ?: base.durationMs,
            playing = playing ?: base.playing,
            positionMs = moved.coerceAtLeast(0L),
            updatedAtMs = sent
        )
    }
}
