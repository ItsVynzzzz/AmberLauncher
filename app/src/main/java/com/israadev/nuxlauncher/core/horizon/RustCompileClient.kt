package com.israadev.nuxlauncher.core.horizon

import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.CancellationException

/**
 * Klien layanan "Compile mod Rust" (compile-service/README.md): mengunggah mod `.hnmod`, menunggu GitHub Actions membangun
 * mesin Amber + mod itu, mengunduh pustakanya, lalu memasangnya di `native/` supaya dimuat game menggantikan pustaka bawaan
 * APK (NativeMods.java di mesin: `native/current` memilih folder build, `for` = versionName, `apk` = stamp pemasangan).
 *
 * Murni Java/Kotlin standar (tanpa Android), supaya bisa diuji di JVM. Memblokir: panggil dari thread latar.
 */
internal class RustCompileClient(
    base: String,
    private val engine: String,
    private val nativeDir: File,
    private val version: String,
    private val stamp: String,
    private val pollMs: Long = POLL_MS,
    private val maxWaitMs: Long = MAX_WAIT_MS,
) {
    /** Kegagalan yang pesannya layak ditampilkan ke pemain (bahasa Indonesia). */
    class Failure(message: String) : Exception(message)

    /** Tahap yang sedang jalan, untuk teks kemajuan. */
    sealed interface Step {
        object Upload : Step
        object Queued : Step
        data class Building(val minutes: Int) : Step
        data class Download(val percent: Int) : Step
        object Install : Step
    }

    class Built(val job: String, val mods: List<String>)

    private val base = base.trimEnd('/')

    fun run(bundles: List<File>, onStep: (Step) -> Unit, cancelled: () -> Boolean): Built {
        val body = bundlesBody(bundles)
        onStep(Step.Upload)
        var job = parseJob(
            request("POST", "/v1/build?engine=$engine&lang=id", body)
        )
        val started = System.currentTimeMillis()
        var errors = 0
        while (job.state == "queued" || job.state == "building") {
            if (cancelled()) throw CancellationException()
            onStep(if (job.state == "queued") Step.Queued else Step.Building(((job.seconds ?: 0) / 60).toInt()))
            if (System.currentTimeMillis() - started > maxWaitMs) throw Failure("Terlalu lama menunggu. Coba lagi nanti.")
            sleep(pollMs, cancelled)
            try {
                job = parseJob(request("GET", "/v1/job/${job.id}?lang=id", null))
                errors = 0
            } catch (e: IOException) {
                if (++errors >= MAX_POLL_ERRORS) throw Failure("Koneksi ke layanan compile terputus.")
            }
        }
        if (job.state != "done") throw Failure(job.error ?: "Compile gagal.")
        val sha = job.sha256 ?: throw Failure("Jawaban server tidak lengkap.")
        val size = job.size ?: throw Failure("Jawaban server tidak lengkap.")
        val mods = job.mods.ifEmpty { throw Failure("Jawaban server tidak lengkap.") }
        download(job.id, sha, size, mods, onStep, cancelled)
        return Built(job.id, mods)
    }

    // ------------------------------------------------------------------------------------------
    // Permintaan
    // ------------------------------------------------------------------------------------------

    private class Job(
        val id: String,
        val state: String,
        val error: String?,
        val sha256: String?,
        val size: Long?,
        val mods: List<String>,
        val seconds: Long?,
    )

    private fun parseJob(json: JSONObject): Job {
        val id = json.optString("job")
        if (!JOB_ID.matches(id)) throw Failure(json.optString("error").ifBlank { "Jawaban server tidak dikenal." })
        val mods = ArrayList<String>()
        json.optJSONObject("build")?.optJSONArray("mods")?.let { arr ->
            for (i in 0 until arr.length()) {
                // Bentuk build.json layanan: {id, permissions}; string polos (bentuk lama) tetap diterima.
                val m = arr.optJSONObject(i)?.optString("id") ?: arr.optString(i)
                if (MOD_ID.matches(m)) mods.add(m)
            }
        }
        return Job(
            id = id,
            state = json.optString("state"),
            error = json.optString("error").ifBlank { null },
            sha256 = json.optString("sha256").ifBlank { null }?.lowercase(),
            size = if (json.has("size")) json.optLong("size") else null,
            mods = mods,
            seconds = if (json.has("seconds")) json.optLong("seconds") else null,
        )
    }

    /** Permintaan JSON ke gateway. Jawaban galat (4xx/5xx) yang punya `error` menjadi [Failure] dengan pesan itu. */
    private fun request(method: String, path: String, body: ByteArray?): JSONObject {
        val conn = open(path)
        try {
            conn.requestMethod = method
            if (body != null) {
                conn.doOutput = true
                conn.setFixedLengthStreamingMode(body.size)
                conn.setRequestProperty("Content-Type", "application/octet-stream")
                conn.outputStream.use { it.write(body) }
            }
            val code = conn.responseCode
            val text = (if (code < 400) conn.inputStream else conn.errorStream)?.use { it.readBytes().toString(Charsets.UTF_8) }.orEmpty()
            val json = try {
                JSONObject(text)
            } catch (_: Exception) {
                if (code >= 500) throw IOException("HTTP $code")
                throw Failure("Layanan compile menjawab dengan format yang tidak dikenal (HTTP $code).")
            }
            // Gagal yang sudah berupa pekerjaan (mis. 502 dengan state failed) dibaca sebagai pekerjaan.
            if (code >= 400 && !JOB_ID.matches(json.optString("job"))) {
                val message = json.optString("error")
                if (code >= 500 && message.isBlank()) throw IOException("HTTP $code")
                throw Failure(message.ifBlank { "Layanan compile menolak permintaan (HTTP $code)." })
            }
            return json
        } finally {
            conn.disconnect()
        }
    }

    private fun open(path: String): HttpURLConnection {
        val conn = URL(base + path).openConnection() as HttpURLConnection
        conn.connectTimeout = 20_000
        conn.readTimeout = 40_000
        conn.setRequestProperty("User-Agent", "AmberLauncher")
        conn.setRequestProperty("Accept", "application/json")
        return conn
    }

    // ------------------------------------------------------------------------------------------
    // Unduh dan pasang
    // ------------------------------------------------------------------------------------------

    private fun download(job: String, sha: String, size: Long, mods: List<String>, onStep: (Step) -> Unit, cancelled: () -> Boolean) {
        if (!SHA256.matches(sha) || size < MIN_LIB_BYTES || size > MAX_LIB_BYTES) throw Failure("Jawaban server tidak masuk akal.")
        val key = KEY_PREFIX + job.take(12)
        if (!nativeDir.isDirectory && !nativeDir.mkdirs()) throw Failure("Tidak bisa menyiapkan folder mesin.")
        val part = File(nativeDir, ".$key.part")
        part.delete()
        try {
            val conn = open("/v1/job/$job/lib")
            val digest = MessageDigest.getInstance("SHA-256")
            var got = 0L
            try {
                conn.connectTimeout = 30_000
                conn.readTimeout = 60_000
                if (conn.responseCode != 200) throw IOException("HTTP ${conn.responseCode}")
                conn.inputStream.use { input ->
                    part.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var lastPercent = -1
                        while (true) {
                            if (cancelled()) throw CancellationException()
                            val n = input.read(buffer)
                            if (n < 0) break
                            got += n
                            if (got > size) throw Failure("Pustaka yang diunduh lebih besar dari yang dijanjikan.")
                            digest.update(buffer, 0, n)
                            output.write(buffer, 0, n)
                            val percent = (got * 100 / size).toInt()
                            if (percent != lastPercent) {
                                lastPercent = percent
                                onStep(Step.Download(percent))
                            }
                        }
                    }
                }
            } finally {
                conn.disconnect()
            }
            if (got != size) throw Failure("Unduhan pustaka terpotong. Coba lagi.")
            val actual = digest.digest().joinToString("") { "%02x".format(it) }
            if (actual != sha) throw Failure("Pustaka yang diunduh tidak cocok dengan catatan server, dibuang.")
            if (!isArm64Elf(part)) throw Failure("Pustaka yang diunduh bukan pustaka arm64 yang sah.")
            onStep(Step.Install)
            install(part, key, job, sha, mods)
        } catch (e: IOException) {
            throw Failure("Unduhan pustaka gagal: ${e.message ?: "koneksi terputus"}")
        } finally {
            part.delete()
        }
    }

    /** Menyusun native/<key>/ seperti yang dibaca NativeMods.chosen(), lalu memilihnya lewat native/current. */
    private fun install(lib: File, key: String, job: String, sha: String, mods: List<String>) {
        val target = File(nativeDir, key)
        target.deleteRecursively()
        if (!target.mkdirs()) throw IOException("tidak bisa membuat folder build")
        try {
            if (!lib.renameTo(File(target, RustCompile.LIBRARY))) {
                lib.copyTo(File(target, RustCompile.LIBRARY), overwrite = true)
            }
            File(target, "for").writeText(version)
            File(target, "apk").writeText(stamp)
            File(target, "engine").writeText(engine)
            File(target, RustCompile.MARKER).writeText(job)
            val modArray = JSONArray()
            for (m in mods) modArray.put(JSONObject().put("id", m))
            File(target, "build.json").writeText(
                JSONObject()
                    .put("job", job).put("engine", engine).put("sha256", sha)
                    .put("built", System.currentTimeMillis() / 1000).put("mods", modArray).toString()
            )
            // Build layanan lain yang lebih lama dibuang; yang baru dipilih paling akhir.
            nativeDir.listFiles()?.forEach {
                // Termasuk build yang dibuat tombol Compile di dalam game (`compiled-...`): satu build saja yang disimpan.
                if (it.isDirectory && (it.name.startsWith(KEY_PREFIX) || it.name.startsWith(IN_GAME_PREFIX)) && it.name != key) {
                    it.deleteRecursively()
                }
            }
            File(nativeDir, "starts").delete()
            File(nativeDir, "notice").delete()
            File(nativeDir, "current").writeText(key)
        } catch (e: IOException) {
            target.deleteRecursively()
            throw e
        }
    }

    // ------------------------------------------------------------------------------------------
    // Bantuan
    // ------------------------------------------------------------------------------------------

    private fun sleep(ms: Long, cancelled: () -> Boolean) {
        var left = ms
        while (left > 0) {
            if (cancelled()) throw CancellationException()
            val step = minOf(left, 250L)
            try {
                Thread.sleep(step)
            } catch (_: InterruptedException) {
                throw CancellationException()
            }
            left -= step
        }
    }

    companion object {
        const val POLL_MS = 15_000L
        const val MAX_WAIT_MS = 125L * 60_000L
        private const val MAX_POLL_ERRORS = 6
        private const val MAX_BUNDLES = 8
        private const val MAX_BODY = 8 * 1024 * 1024
        private const val MIN_LIB_BYTES = 1024L
        private const val MAX_LIB_BYTES = 400L * 1024 * 1024
        const val KEY_PREFIX = "svc-"

        /** Awalan nama folder build yang dibuat tombol Compile di dalam game (mesin Rust). */
        const val IN_GAME_PREFIX = "compiled-"
        private val JOB_ID = Regex("[0-9a-f]{24}")
        private val MOD_ID = Regex("[a-z0-9_]{1,64}")
        private val SHA256 = Regex("[0-9a-f]{64}")

        /** Badan permintaan: tiap bundel didahului panjangnya (u32 besar); sama dengan yang dibaca gateway. */
        fun bundlesBody(files: List<File>): ByteArray {
            if (files.isEmpty()) throw Failure("Tidak ada mod .hnmod untuk dikompilasi.")
            if (files.size > MAX_BUNDLES) throw Failure("Paling banyak $MAX_BUNDLES mod sekali compile.")
            val out = ByteArrayOutputStream()
            for (file in files) {
                val bytes = file.readBytes()
                if (bytes.size < 30 || bytes[0] != 0x50.toByte() || bytes[1] != 0x4b.toByte()) {
                    throw Failure("${file.name} bukan berkas .hnmod yang sah.")
                }
                out.write(
                    byteArrayOf(
                        (bytes.size ushr 24).toByte(), (bytes.size ushr 16).toByte(),
                        (bytes.size ushr 8).toByte(), bytes.size.toByte()
                    )
                )
                out.write(bytes)
                if (out.size() > MAX_BODY) throw Failure("Mod terlalu besar (maksimal 8 MB bersama-sama).")
            }
            return out.toByteArray()
        }

        /** ELF 64-bit little-endian untuk arm64 (e_machine 0xB7). */
        fun isArm64Elf(file: File): Boolean {
            val head = ByteArray(20)
            val read = file.inputStream().use { it.read(head) }
            return read == 20 && head[0] == 0x7f.toByte() && head[1] == 'E'.code.toByte() && head[2] == 'L'.code.toByte() &&
                head[3] == 'F'.code.toByte() && head[4] == 2.toByte() && head[5] == 1.toByte() &&
                head[18] == 0xb7.toByte() && head[19] == 0.toByte()
        }
    }
}
