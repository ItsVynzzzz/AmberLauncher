package com.israadev.nuxlauncher.core.seasonal

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack

/**
 * Memutar suara sambutan Natal ([ChristmasChimeSynth]). Tanpa izin apa pun, tanpa meminta fokus audio (musik yang
 * sedang diputar tidak dijeda), mengikuti volume media, dan dilewati bila ponsel disetel senyap atau getar.
 *
 * Dibuat dua langkah supaya animasi bisa mulai tepat saat suara mulai: [prepare] (berat, jalankan di thread latar)
 * menyusun suara dan [Prepared.play] hanya menekan tombol putar.
 */
object ChristmasChime {
    class Prepared internal constructor(private val track: AudioTrack, private val lengthMs: Long) {
        fun play() {
            try {
                track.play()
            } catch (_: Throwable) {
                release()
                return
            }
            // Bebaskan pemutar setelah suaranya habis (tanpa menahan thread utama).
            Thread({
                try {
                    Thread.sleep(lengthMs + 300L)
                } catch (_: InterruptedException) {
                }
                release()
            }, "amber-chime-release").apply { isDaemon = true }.start()
        }

        fun release() {
            try {
                track.release()
            } catch (_: Throwable) {
            }
        }
    }

    /** Null bila tidak perlu/tidak bisa bersuara (mode senyap/getar, atau perangkat menolak). Tidak pernah melempar. */
    fun prepare(context: Context): Prepared? {
        return try {
            val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            if (audio != null && audio.ringerMode != AudioManager.RINGER_MODE_NORMAL) return null
            val pcm = ChristmasChimeSynth.render()
            val rate = ChristmasChimeSynth.SAMPLE_RATE
            val bytes = pcm.size * 2
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(rate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(bytes)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            if (track.write(pcm, 0, pcm.size) <= 0) {
                track.release()
                return null
            }
            Prepared(track, (pcm.size * 1000L) / rate)
        } catch (_: Throwable) {
            null
        }
    }
}
