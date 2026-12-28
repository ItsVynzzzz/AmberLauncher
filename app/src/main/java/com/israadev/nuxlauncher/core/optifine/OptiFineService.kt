package com.israadev.nuxlauncher.core.optifine

import android.content.Context
import com.google.gson.JsonParser
import com.israadev.nuxlauncher.core.fabric.FabricService
import com.israadev.nuxlauncher.core.instance.InstanceManager
import com.israadev.nuxlauncher.core.models.Instance
import com.israadev.nuxlauncher.core.mods.NuxModManager
import com.israadev.nuxlauncher.core.utils.NuxVersionUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.URLEncoder
import java.util.zip.ZipFile

/** Satu rilis OptiFine untuk satu versi Minecraft. */
data class OptiFineVersion(
    val mcVersion: String,
    /** "HD_U" untuk rilis; untuk preview berisi jenis rilis yang dituju, mis. "HD_U_I6". */
    val type: String,
    /** "I6" untuk rilis; "pre3" untuk preview. */
    val patch: String,
    /** Nama berkas resmi, mis. OptiFine_1.20.1_HD_U_I6.jar. Selalu aman dipakai sebagai nama berkas. */
    val fileName: String,
    /** Syarat Forge yang diumumkan OptiFine (mis. "Forge 47.2.18", "Forge #2847", "NeoForge #118"), atau null. */
    val requirement: String? = null
) {
    /** Rilis uji coba (preview): bisa bermasalah, jadi disembunyikan secara bawaan. */
    val preview: Boolean
        get() = patch.startsWith("pre", ignoreCase = true) || fileName.startsWith("preview_", ignoreCase = true)

    /** Nama pendek seperti di situs resmi: "HD U I6", atau "HD U I6 pre3" untuk preview. */
    val label: String
        get() = (type.replace('_', ' ') + " " + patch).trim()
}

/** OptiFine yang sudah ada di folder mods instance. [enabled] false = berkasnya berakhiran .disabled. */
data class InstalledOptiFine(val file: File, val enabled: Boolean) {
    val label: String
        get() = OptiFineService.parseFileName(file.name.removeSuffix(".disabled"))?.label ?: file.name
}

/** Hasil pencocokan satu rilis OptiFine dengan loader instance. */
sealed interface OptiFineCompat {
    object Ok : OptiFineCompat

    /** Rilis ini dibuat untuk [needs] ("Forge" atau "NeoForge"), bukan loader instance. */
    data class WrongLoader(val needs: String) : OptiFineCompat

    /** Loader instance lebih lama dari yang diminta OptiFine; [needs] contoh "47.2.18" atau "2847" (nomor build). */
    data class LoaderTooOld(val flavor: String, val needs: String) : OptiFineCompat
}

/**
 * OptiFine sebagai mod: daftar rilis, unduh, pasang ke folder mods, dan lepas.
 *
 * Yang didukung adalah OptiFine yang dimuat Forge (dan NeoForge untuk rilis yang mendukungnya): berkas jar-nya cukup
 * ditaruh di folder mods, tanpa pemasang OptiFine. OptiFine mandiri tanpa Forge butuh langkah menambal klien Minecraft
 * dan tidak dilakukan di sini.
 *
 * Daftar rilis dari BMCLAPI (mirror yang juga dipakai bagian lain launcher); bila tak terjangkau, dari halaman unduhan
 * resmi optifine.net. Berkas diunduh dari BMCLAPI, dan bila gagal dari optifine.net lewat halaman "mirror"-nya.
 * Launcher tidak menyimpan atau membagikan berkas OptiFine: ia hanya mengunduhnya atas permintaan pengguna.
 */
object OptiFineService {

    private const val BMCL_ROOT = "https://bmclapi2.bangbang93.com/optifine"
    private const val OFFICIAL_ROOT = "https://optifine.net"
    private const val BROWSER_UA =
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36"
    private const val MAX_JAR_BYTES = 64L * 1024 * 1024
    private const val MIN_JAR_BYTES = 100_000L
    private const val CACHE_MS = 10 * 60 * 1000L

    private val safeFileName = Regex("""^[A-Za-z0-9._-]{1,150}\.jar$""")
    private val officialFile = Regex("""adloadx\?f=((?:preview_)?OptiFine_[0-9][A-Za-z0-9._-]*\.jar)""")
    private val installedName =
        Regex("""^(?:preview_)?OptiFine_[0-9][A-Za-z0-9._-]*\.jar(?:\.disabled)?$""", RegexOption.IGNORE_CASE)
    private val hintRegex = Regex("""^(Neo)?Forge\s+#?\s*(\S+)$""", RegexOption.IGNORE_CASE)
    private val baseRegex = Regex("""^([A-Za-z])(\d+)""")
    private val digits = Regex("""\d+""")

    @Volatile
    private var cached: Pair<Long, List<OptiFineVersion>>? = null

    /** Terbaru lebih dulu; rilis resmi mendahului preview pada tingkat yang sama. */
    private val newestFirst: Comparator<OptiFineVersion> =
        compareByDescending<OptiFineVersion> { base(it).first }
            .thenByDescending { base(it).second }
            .thenBy { it.preview }
            .thenByDescending { if (it.preview) digits.find(it.patch)?.value?.toIntOrNull() ?: 0 else 0 }
            .thenBy { it.type }

    private fun base(v: OptiFineVersion): Pair<Int, Int> {
        val source = if (v.preview) v.type.substringAfterLast('_') else v.patch
        val m = baseRegex.find(source) ?: return 0 to 0
        return m.groupValues[1].uppercase()[0].code to (m.groupValues[2].toIntOrNull() ?: 0)
    }

    // ---- Daftar rilis ----

    /** Rilis OptiFine untuk [mcVersion], terbaru lebih dulu. Hasil dari seluruh daftar disimpan sebentar di memori. */
    suspend fun versionsFor(mcVersion: String, forceRefresh: Boolean = false): Result<List<OptiFineVersion>> =
        withContext(Dispatchers.IO) {
            loadAll(forceRefresh).map { all -> all.filter { it.mcVersion == mcVersion }.sortedWith(newestFirst) }
        }

    private fun loadAll(forceRefresh: Boolean): Result<List<OptiFineVersion>> {
        val hit = cached
        if (!forceRefresh && hit != null && System.currentTimeMillis() - hit.first < CACHE_MS) {
            return Result.success(hit.second)
        }
        var failure: Exception? = null
        var parsed: List<OptiFineVersion>? = null
        try {
            parsed = parseBmclList(httpGet("$BMCL_ROOT/versionList", browser = false)).takeIf { it.isNotEmpty() }
        } catch (e: Exception) {
            failure = e
        }
        if (parsed == null) {
            // Cadangan: halaman unduhan resmi (tanpa syarat Forge, tapi semua rilis tetap terdaftar)
            try {
                parsed = parseOfficialPage(httpGet("$OFFICIAL_ROOT/downloads", browser = true)).takeIf { it.isNotEmpty() }
            } catch (e: Exception) {
                if (failure == null) failure = e
            }
        }
        if (parsed == null) return Result.failure(failure ?: IOException("Daftar OptiFine kosong"))
        cached = System.currentTimeMillis() to parsed
        return Result.success(parsed)
    }

    internal fun parseBmclList(json: String): List<OptiFineVersion> {
        val array = JsonParser.parseString(json).asJsonArray
        val seen = HashSet<String>()
        val out = ArrayList<OptiFineVersion>(array.size())
        for (element in array) {
            val o = element.takeIf { it.isJsonObject }?.asJsonObject ?: continue
            fun text(key: String): String =
                o.get(key)?.takeIf { it.isJsonPrimitive }?.asString?.trim().orEmpty()
            val mc = text("mcversion")
            val type = text("type")
            val patch = text("patch")
            if (mc.isEmpty() || type.isEmpty() || patch.isEmpty()) continue
            val declared = text("filename")
            val fileName = if (safeFileName.matches(declared)) declared else "OptiFine_${mc}_${type}_$patch.jar"
            if (!safeFileName.matches(fileName) || !seen.add(fileName)) continue
            out.add(OptiFineVersion(mc, type, patch, fileName, text("forge").ifEmpty { null }))
        }
        return out
    }

    internal fun parseOfficialPage(html: String): List<OptiFineVersion> =
        officialFile.findAll(html)
            .map { it.groupValues[1] }
            .distinct()
            .mapNotNull { parseFileName(it) }
            .toList()

    /**
     * Memecah nama berkas resmi menjadi rilis: "OptiFine_1.12.2_HD_U_G5.jar" -> jenis HD_U, tambalan G5;
     * "preview_OptiFine_1.12.2_HD_U_G6_pre1.jar" -> jenis HD_U_G6, tambalan pre1. Null bila bukan nama OptiFine.
     */
    internal fun parseFileName(fileName: String): OptiFineVersion? {
        if (!safeFileName.matches(fileName)) return null
        val stripped = fileName.removePrefix("preview_")
        if (!stripped.startsWith("OptiFine_", ignoreCase = true)) return null
        val core = stripped.substring("OptiFine_".length).removeSuffix(".jar")
        val mc = core.substringBefore('_')
        val rest = core.substringAfter('_', "")
        if (mc.isEmpty() || !mc[0].isDigit() || rest.isEmpty() || !rest.contains('_')) return null
        return OptiFineVersion(mc, rest.substringBeforeLast('_'), rest.substringAfterLast('_'), fileName)
    }

    // ---- Kecocokan dengan loader ----

    /** Cocokkan syarat Forge rilis [version] dengan loader instance. Tidak pernah memblokir pemasangan; hanya peringatan. */
    fun compatibility(version: OptiFineVersion, loader: String, loaderVersion: String): OptiFineCompat {
        val m = hintRegex.find(version.requirement?.trim().orEmpty()) ?: return OptiFineCompat.Ok
        val flavorName = if (m.groupValues[1].isNotEmpty()) "NeoForge" else "Forge"
        val needed = m.groupValues[2].trim()
        // "N/A" atau bentuk tak dikenal: tidak ada patokan, jadi tidak ada peringatan
        if (!needed.matches(Regex("""\d+(\.\d+)*"""))) return OptiFineCompat.Ok
        if (!loader.equals(flavorName, ignoreCase = true)) return OptiFineCompat.WrongLoader(flavorName)

        // Akhiran cabang Forge lama ("11.15.1.2318-1.8.9") bukan bagian nomor versi
        val current = loaderVersion.trim().substringBefore('-')
        if (current.isEmpty()) return OptiFineCompat.Ok
        val tooOld = if (needed.contains('.')) {
            NuxVersionUtils.compare(current, needed) < 0
        } else {
            // Hanya nomor build ("#2847"): dibandingkan dengan angka terakhir versi loader
            val build = digits.findAll(current).lastOrNull()?.value?.toIntOrNull() ?: return OptiFineCompat.Ok
            val wanted = needed.toIntOrNull() ?: return OptiFineCompat.Ok
            build < wanted
        }
        return if (tooOld) OptiFineCompat.LoaderTooOld(flavorName, needed) else OptiFineCompat.Ok
    }

    // ---- Yang terpasang ----

    /** OptiFine di folder mods instance (aktif maupun nonaktif). Hanya membaca nama berkas. */
    fun findInstalled(context: Context, instance: Instance): List<InstalledOptiFine> =
        findInstalledIn(File(InstanceManager.getInstanceGameDir(context, instance), "mods"))

    private fun findInstalledIn(modsDir: File): List<InstalledOptiFine> =
        modsDir.listFiles()
            ?.filter { it.isFile && installedName.matches(it.name) }
            ?.sortedBy { it.name }
            ?.map { InstalledOptiFine(it, enabled = !it.name.endsWith(".disabled", ignoreCase = true)) }
            ?: emptyList()

    /** Menghapus semua OptiFine dari folder mods instance. Mengembalikan jumlah berkas yang terhapus. */
    suspend fun uninstall(context: Context, instance: Instance): Int = withContext(Dispatchers.IO) {
        findInstalled(context, instance).count { it.file.delete() }
    }

    /**
     * Mengunduh [version] lalu menaruhnya di folder mods instance, menggantikan OptiFine lain yang ada. OptiFine lama
     * baru dihapus setelah yang baru terunduh dan terbukti jar OptiFine, jadi unduhan yang gagal tidak merusak apa pun.
     */
    suspend fun install(
        context: Context,
        instance: Instance,
        version: OptiFineVersion,
        onProgress: (Float) -> Unit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val staging = File(context.cacheDir, "optifine").apply { mkdirs() }
        val staged = File(staging, version.fileName)
        try {
            staged.delete()
            var failure: Exception? = null
            var ready = false
            for (official in listOf(false, true)) {
                try {
                    val url = if (official) resolveOfficialUrl(version.fileName) else bmclUrl(version)
                    download(url, staged, onProgress, browser = official)
                    if (!looksLikeOptiFine(staged)) throw IOException("Berkas unduhan bukan jar OptiFine yang sah")
                    ready = true
                    break
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (failure == null) failure = e
                    staged.delete()
                }
            }
            if (!ready) throw failure ?: IOException("Gagal mengunduh OptiFine")
            ensureActive()

            val modsDir = NuxModManager.getTargetDir(context, instance, "mods")
            val target = File(modsDir, version.fileName)
            val part = File(modsDir, version.fileName + ".part")
            staged.copyTo(part, overwrite = true)
            findInstalledIn(modsDir).forEach { it.file.delete() }
            target.delete()
            if (!part.renameTo(target)) {
                part.copyTo(target, overwrite = true)
                part.delete()
            }
            onProgress(1f)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure<Unit>(e)
        } finally {
            staged.delete()
        }
    }

    // ---- Jaringan ----

    private fun bmclUrl(v: OptiFineVersion): String {
        fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
        return "$BMCL_ROOT/${enc(v.mcVersion)}/${enc(v.type)}/${enc(v.patch)}"
    }

    /** Halaman "mirror" resmi memuat tautan unduhan sekali pakai (downloadx?f=...&x=...); tautan itu diambil dari sana. */
    private fun resolveOfficialUrl(fileName: String): String {
        val page = httpGet("$OFFICIAL_ROOT/adloadx?f=$fileName", browser = true)
        val link = Regex("""downloadx\?f=${Regex.escape(fileName)}&(?:amp;)?x=[0-9A-Za-z]+""").find(page)
            ?: throw IOException("Tautan unduhan resmi OptiFine tidak ditemukan")
        return "$OFFICIAL_ROOT/" + link.value.replace("&amp;", "&")
    }

    private fun httpGet(url: String, browser: Boolean): String {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", if (browser) BROWSER_UA else NuxModManager.USER_AGENT)
            .build()
        FabricService.client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code} dari ${request.url.host}")
            return response.body?.string() ?: throw IOException("Jawaban kosong dari ${request.url.host}")
        }
    }

    private fun download(url: String, dest: File, onProgress: (Float) -> Unit, browser: Boolean) {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", if (browser) BROWSER_UA else NuxModManager.USER_AGENT)
            .apply { if (browser) header("Referer", "$OFFICIAL_ROOT/") }
            .build()
        FabricService.client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code} dari ${request.url.host}")
            // Jar tidak boleh datang lewat sambungan tanpa enkripsi (mis. dialihkan ke http)
            if (!response.request.url.isHttps) throw IOException("Unduhan dialihkan ke alamat tanpa HTTPS")
            val body = response.body ?: throw IOException("Jawaban kosong dari ${request.url.host}")
            val total = body.contentLength()
            body.byteStream().use { input ->
                FileOutputStream(dest).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var done = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        done += read
                        if (done > MAX_JAR_BYTES) throw IOException("Berkas unduhan terlalu besar")
                        output.write(buffer, 0, read)
                        if (total > 0L) onProgress((done.toFloat() / total).coerceIn(0f, 1f))
                    }
                }
            }
        }
    }

    /** Berkas yang diunduh harus zip yang berisi kelas OptiFine; halaman galat atau iklan yang tersimpan sebagai .jar ditolak. */
    private fun looksLikeOptiFine(file: File): Boolean {
        if (!file.isFile || file.length() < MIN_JAR_BYTES) return false
        return try {
            ZipFile(file).use { zip ->
                val entries = zip.entries()
                while (entries.hasMoreElements()) {
                    if (entries.nextElement().name.startsWith("optifine/")) return true
                }
                false
            }
        } catch (_: Exception) {
            false
        }
    }
}
