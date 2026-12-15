package com.israadev.nuxlauncher.core.network

import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import java.io.IOException
import java.net.URI
import java.security.MessageDigest

/**
 * Mengambil berkas kecil (manifest, konfigurasi versi) lewat jaringan yang rewel. Satu percobaan yang gagal tidak
 * lagi langsung menggagalkan pemasangan: tiap alamat dicoba beberapa kali, dan setelah gagal pertama dicoba lewat
 * HTTP/1.1.
 *
 * HTTP/2 memuat banyak permintaan dalam satu sambungan, dan sebagian jaringan (operator, proxy, VPN, DNS pribadi)
 * memutusnya dengan galat "stream was reset: PROTOCOL_ERROR". Di HTTP/1.1 tiap permintaan punya sambungan sendiri,
 * jadi galat jenis itu hampir selalu hilang. Jaringan yang normal tidak merasakan apa pun: HTTP/1.1 hanya dipakai
 * setelah gagal.
 */
object ResilientHttp {

    /** Galat yang tidak sembuh dengan mengulang alamat yang sama (HTTP 4xx, isi tidak lolos pemeriksaan). */
    private class PermanentFailure(message: String) : IOException(message)

    /**
     * Mengambil isi [urls] sebagai bytes. Alamat dicoba berurutan; tiap alamat sampai [attemptsPerUrl] kali.
     * [isValid] memeriksa isi (mis. sidik jari): isi yang ditolak langsung pindah ke alamat berikutnya.
     * Bila semuanya gagal, galat terakhir dilempar dengan nama server dan jumlah percobaan di pesannya
     * (muncul di "Salin detail"), dan galat aslinya tetap ada sebagai penyebab.
     */
    fun getBytes(
        client: OkHttpClient,
        urls: List<String>,
        attemptsPerUrl: Int = 3,
        isValid: (ByteArray) -> Boolean = { true }
    ): ByteArray {
        require(urls.isNotEmpty()) { "Daftar alamat kosong" }
        // Berbagi kolam sambungan dan dispatcher dengan [client]; hanya dibuat bila memang dibutuhkan.
        val http1 by lazy(LazyThreadSafetyMode.NONE) {
            client.newBuilder().protocols(listOf(Protocol.HTTP_1_1)).build()
        }
        var last: IOException? = null
        var tries = 0
        for (url in urls) {
            var useHttp1 = false
            for (attempt in 1..attemptsPerUrl) {
                tries++
                try {
                    val call = (if (useHttp1) http1 else client).newCall(Request.Builder().url(url).build())
                    call.execute().use { response ->
                        if (!response.isSuccessful) {
                            val code = response.code
                            val message = "HTTP Error $code from $url"
                            // 4xx (kecuali 408 dan 429) tidak berubah bila diulang
                            if (code in 400..499 && code != 408 && code != 429) throw PermanentFailure(message)
                            throw IOException(message)
                        }
                        val bytes = response.body?.bytes() ?: throw IOException("Empty response body from $url")
                        if (bytes.isEmpty()) throw IOException("Empty response body from $url")
                        if (!isValid(bytes)) throw PermanentFailure("Isi tidak cocok dengan sidik jari resmi: $url")
                        return bytes
                    }
                } catch (e: PermanentFailure) {
                    last = e
                    break
                } catch (e: IOException) {
                    last = e
                    useHttp1 = true
                    if (attempt < attemptsPerUrl) Thread.sleep(300L * attempt)
                }
            }
        }
        val host = try { URI(urls.last()).host } catch (_: Exception) { null } ?: urls.last()
        throw IOException("${last?.message} [$host, $tries percobaan]", last)
    }

    fun sha1Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-1").digest(bytes).joinToString("") { "%02x".format(it) }
}
