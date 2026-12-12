package com.israadev.nuxlauncher.core.launch

import java.io.File
import java.security.MessageDigest

/**
 * Memastikan jar game (`<versi>.jar`) sama persis dengan yang dikeluarkan Mojang sebelum game dijalankan.
 *
 * Pengunduh hanya mencocokkan SHA-1 saat berkas baru diunduh; berkas yang sudah ada dipakai ulang bila
 * ukurannya sama. Jar yang berbeda isi tetapi sama ukuran (rusak, tertukar, atau sisa unduhan lama)
 * lolos begitu saja, lalu JVM menolaknya dengan galat samar seperti VerifyError dan layar game hitam.
 *
 * Hasil cocok disimpan di berkas kecil di samping jar (ukuran, waktu ubah, dan sidik jari resmi), jadi
 * menghitung SHA-1 puluhan MB hanya terjadi sekali per jar, bukan tiap PLAY.
 */
object ClientJarVerifier {
    enum class Verdict { MATCH, MISMATCH, UNKNOWN }

    class Outcome(val verdict: Verdict, val actualSha1: String?, val fromCache: Boolean)

    private const val CACHE_SUFFIX = ".sha1ok"
    private const val SHA1_HEX_LENGTH = 40

    fun verify(jar: File, expectedSha1: String?): Outcome {
        val wanted = expectedSha1?.trim()?.lowercase()
            ?.takeIf { hash -> hash.length == SHA1_HEX_LENGTH && hash.all { it in '0'..'9' || it in 'a'..'f' } }
            ?: return Outcome(Verdict.UNKNOWN, null, false)
        if (!jar.isFile) return Outcome(Verdict.UNKNOWN, null, false)

        val cache = cacheFile(jar)
        val stamp = "${jar.length()}|${jar.lastModified()}|$wanted"
        val cached = try { if (cache.isFile) cache.readText().trim() else null } catch (_: Exception) { null }
        if (cached == stamp) return Outcome(Verdict.MATCH, wanted, true)

        val actual = try {
            sha1Of(jar)
        } catch (_: Exception) {
            return Outcome(Verdict.UNKNOWN, null, false)
        }
        return if (actual == wanted) {
            try { cache.writeText(stamp) } catch (_: Exception) {}
            Outcome(Verdict.MATCH, actual, false)
        } else {
            forget(jar)
            Outcome(Verdict.MISMATCH, actual, false)
        }
    }

    /** Menghapus catatan "sudah dicek" milik [jar]; dipanggil saat jar dibuang. */
    fun forget(jar: File) {
        try { cacheFile(jar).delete() } catch (_: Exception) {}
    }

    private fun cacheFile(jar: File) = File(jar.parentFile, jar.name + CACHE_SUFFIX)

    private fun sha1Of(file: File): String {
        val digest = MessageDigest.getInstance("SHA-1")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            var read: Int
            while (input.read(buffer).also { read = it } != -1) {
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
