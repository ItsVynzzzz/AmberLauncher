package com.israadev.nuxlauncher.core.download

import android.content.Context
import com.google.gson.Gson
import com.israadev.nuxlauncher.core.crash.LauncherLog
import com.israadev.nuxlauncher.core.instance.InstanceManager
import com.israadev.nuxlauncher.core.manifest.MojangManifestService
import com.israadev.nuxlauncher.core.models.AssetIndexContent
import com.israadev.nuxlauncher.core.models.Instance
import com.israadev.nuxlauncher.core.models.Library
import com.israadev.nuxlauncher.core.models.VersionDetail
import com.israadev.nuxlauncher.core.utils.SafePaths
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/** Isi unduhan tidak cocok dengan sidik jari resmi: jangan dicoba ulang dari alamat yang sama. */
private class HashMismatchException(message: String) : IOException(message)

/**
 * Sebagian berkas wajib belum terunduh (biasanya koneksi terputus). Instance TIDAK ditandai terpasang; UNDUH
 * berikutnya hanya mengunduh berkas yang kurang. Dulu kegagalan seperti ini hanya dicatat di log lalu instalasi
 * dilaporkan "selesai", dan penggunanya baru tahu saat game mogok dengan galat yang tidak jelas.
 */
class IncompleteInstallException(message: String) : IOException(message)

class MinecraftDownloader(
    private val context: Context,
    clientOverride: OkHttpClient? = null,
    private val gson: Gson = Gson()
) {
    private companion object {
        /** Batas baris galat per jenis unduhan di buku harian, supaya jaringan putus tidak membanjiri log. */
        const val MAX_LOGGED_FAILURES = 30
    }

    private val client: OkHttpClient = clientOverride ?: OkHttpClient.Builder()
        .dispatcher(okhttp3.Dispatcher().apply {
            maxRequests = 128
            maxRequestsPerHost = 64
        })
        .connectionPool(okhttp3.ConnectionPool(64, 5, TimeUnit.MINUTES))
        .dns(com.israadev.nuxlauncher.core.network.NuxDns)
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .retryOnConnectionFailure(true)
        .build()

    /**
     * Cadangan bila HTTP/2 direset di tengah jalan ("stream was reset: PROTOCOL_ERROR"), yang terjadi di sebagian
     * jaringan (operator, proxy, VPN). Berbagi kolam sambungan dan dispatcher dengan [client]; hanya dibuat bila perlu.
     */
    private val http1Client: OkHttpClient by lazy {
        client.newBuilder().protocols(listOf(Protocol.HTTP_1_1)).build()
    }

    /** Menghapus berkas sementara unduhan (`.part_`) yang sudah lama tidak disentuh, di semua folder [roots]. */
    private fun cleanStaleParts(vararg roots: File) {
        val cutoff = System.currentTimeMillis() - 10L * 60L * 1000L
        for (root in roots) {
            try {
                root.walkTopDown()
                    .filter { it.isFile && it.name.contains(".part_") && it.lastModified() < cutoff }
                    .forEach { it.delete() }
            } catch (_: Throwable) {}
        }
    }

    /** Mengunduh instance; awal, hasil, dan galatnya dicatat di buku harian launcher ([LauncherLog]). */
    suspend fun downloadInstance(
        instance: Instance,
        onProgress: (Float, String) -> Unit
    ): Result<Unit> {
        LauncherLog.event("Unduhan", "Mulai mengunduh ${instance.name} (Minecraft ${instance.mcVersion}, loader=${instance.loader})")
        val result = downloadInstanceInternal(instance, onProgress)
        val err = result.exceptionOrNull()
        if (err == null) {
            LauncherLog.event("Unduhan", "Unduhan ${instance.name} selesai")
        } else if (err is java.util.concurrent.CancellationException) {
            LauncherLog.event("Unduhan", "Unduhan ${instance.name} dibatalkan")
        } else {
            LauncherLog.e("Unduhan", "Unduhan ${instance.name} gagal: ${err.message}", err)
        }
        return result
    }

    private suspend fun downloadInstanceInternal(
        instance: Instance,
        onProgress: (Float, String) -> Unit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            onProgress(0.05f, "Mengambil metadata versi ${instance.mcVersion}...")
            val manifestRes = MojangManifestService.getVersionManifest()
            val manifest = manifestRes.getOrNull() ?: return@withContext Result.failure(manifestRes.exceptionOrNull()!!)

            val versionItem = manifest.versions.find { it.id == instance.mcVersion }
                ?: return@withContext Result.failure(IllegalStateException("Versi ${instance.mcVersion} tidak ditemukan di manifest Mojang"))

            onProgress(0.10f, "Membaca konfigurasi versi...")
            val detailRes = MojangManifestService.getVersionDetail(versionItem.url, versionItem.sha1)
            val detail = detailRes.getOrNull() ?: return@withContext Result.failure(detailRes.exceptionOrNull()!!)

            val versionDir = File(InstanceManager.getVersionsDir(context), instance.mcVersion)
            if (!versionDir.exists()) versionDir.mkdirs()

            // Sisa berkas sementara dari unduhan yang terputus (proses dimatikan sistem) tidak pernah dihapus
            // sendiri; di HP berpenyimpanan kecil lama-lama memakan ruang. Dibersihkan sebelum mengunduh lagi.
            cleanStaleParts(
                versionDir,
                InstanceManager.getLibrariesDir(context),
                File(InstanceManager.getAssetsDir(context), "objects")
            )

            // Unduhan baru butuh sekitar setengah GB. Gagal di tengah jalan karena penyimpanan penuh hanya
            // memunculkan galat samar, jadi dicek di awal dengan pesan yang jelas.
            if (!File(versionDir, "${instance.mcVersion}.jar").exists()) {
                val freeBytes = try { versionDir.usableSpace } catch (_: Throwable) { Long.MAX_VALUE }
                val minFreeBytes = 400L * 1024L * 1024L
                if (freeBytes < minFreeBytes) {
                    val freeMb = freeBytes / (1024L * 1024L)
                    return@withContext Result.failure(
                        IOException("Ruang penyimpanan tinggal $freeMb MB. Kosongkan minimal 500 MB lalu coba unduh lagi.")
                    )
                }
            }

            // 1. Save version.json
            val versionJsonFile = File(versionDir, "${instance.mcVersion}.json")
            if (!versionJsonFile.exists()) {
                downloadFile(versionItem.url, versionJsonFile, expectedSha1 = versionItem.sha1)
            }

            // 2. Download Client JAR
            val clientJar = File(versionDir, "${instance.mcVersion}.jar")
            val clientUrl = detail.downloads?.client?.url
            val expectedClientSize = detail.downloads?.client?.size ?: 0L
            val needsClientDownload = !clientJar.exists() || clientJar.length() == 0L || (expectedClientSize > 0L && clientJar.length() != expectedClientSize)
            if (clientUrl != null && needsClientDownload) {
                downloadFile(
                    url = clientUrl,
                    targetFile = clientJar,
                    expectedSize = expectedClientSize,
                    expectedSha1 = detail.downloads?.client?.sha1,
                    onProgress = { bytesRead, totalBytes ->
                        val total = if (totalBytes > 0) totalBytes else expectedClientSize
                        val mbRead = bytesRead / (1024 * 1024f)
                        val mbTotal = total / (1024 * 1024f)
                        val frac = if (total > 0) (bytesRead.toFloat() / total).coerceIn(0f, 1f) else 0f
                        val p = 0.20f + frac * 0.15f
                        val percent = (frac * 100).toInt()
                        onProgress(p, String.format(java.util.Locale.US, "Mengunduh client Minecraft (%.1f / %.1f MB - %d%%)...", mbRead, mbTotal, percent))
                    }
                )
            }

            // Berkas wajib (library game dan library Fabric) yang gagal diunduh; bila ada, instalasi tidak dianggap selesai.
            val failedRequired = AtomicInteger(0)
            // Aset (suara, bahasa) yang gagal: game tetap bisa jalan tanpa sebagian kecilnya, jadi ada toleransi.
            var assetFailures = 0
            var assetTotal = 0

            // 3. Download Libraries (paralel, sampai 20 thread; lebih sedikit di HP RAM kecil)
            val libraries = detail.libraries ?: emptyList()
            // org.lwjgl milik Mojang (versi desktop) tidak dipakai: GameLauncher dan Forge melewatinya dan memakai LWJGL
            // Amber untuk Android, jadi tidak perlu diunduh (sama dengan cabang Fabric di bawah).
            val (lwjglLibs, allowedLibs) = libraries
                .filter { isLibraryAllowed(it) }
                .partition { (it.name ?: "").contains("org.lwjgl") }
            if (lwjglLibs.isNotEmpty()) {
                val skippedBytes = lwjglLibs.sumOf { it.downloads?.artifact?.size ?: 0L }
                LauncherLog.event(
                    "Unduhan",
                    "${lwjglLibs.size} library LWJGL Mojang dilewati (${skippedBytes / 1024} KiB), Amber memakai LWJGL sendiri"
                )
            }
            val libDir = InstanceManager.getLibrariesDir(context)
            if (!libDir.exists()) libDir.mkdirs()

            val libThreads = parallelism(20)

            val totalLibs = allowedLibs.size
            if (totalLibs > 0) {
                val downloadedLibs = AtomicInteger(0)
                val failedLibs = AtomicInteger(0)
                val semaphore = Semaphore(libThreads)

                val libJobs = allowedLibs.map { lib ->
                    async {
                        semaphore.withPermit {
                            val artifact = lib.downloads?.artifact
                            if (artifact?.url != null && artifact.path != null) {
                                // Path dari manifest harus tetap di dalam folder libraries
                                val targetFile = SafePaths.resolveInside(libDir, artifact.path)
                                val expectedSize = artifact.size ?: 0L
                                val needsDownload = targetFile != null &&
                                    (!targetFile.exists() || targetFile.length() == 0L || (expectedSize > 0L && targetFile.length() != expectedSize))
                                if (targetFile != null && needsDownload) {
                                    targetFile.parentFile?.mkdirs()
                                    try {
                                        downloadFile(artifact.url, targetFile, expectedSize, expectedSha1 = artifact.sha1)
                                    } catch (e: Exception) {
                                        e.printStackTrace()
                                        failedRequired.incrementAndGet()
                                        if (failedLibs.incrementAndGet() <= MAX_LOGGED_FAILURES) {
                                            LauncherLog.w("Unduhan", "Library gagal: ${artifact.path}: ${e.message}")
                                        }
                                    }
                                }
                            }
                            val count = downloadedLibs.incrementAndGet()
                            val p = 0.20f + (count.toFloat() / totalLibs) * 0.40f
                            onProgress(p, "Mengunduh libraries ($count/$totalLibs)...")
                        }
                    }
                }
                libJobs.awaitAll()
                if (failedLibs.get() > 0) {
                    LauncherLog.w("Unduhan", "${failedLibs.get()} dari $totalLibs library gagal diunduh (game bisa gagal dimulai)")
                }
            }

            // 4. Download Asset Index
            val assetIndex = detail.assetIndex
            if (assetIndex != null) {
                onProgress(0.65f, "Memverifikasi asset index ${assetIndex.id}...")
                val assetsDir = InstanceManager.getAssetsDir(context)
                val indexesDir = File(assetsDir, "indexes")
                if (!indexesDir.exists()) indexesDir.mkdirs()
                val indexFile = File(indexesDir, SafePaths.fileName("${assetIndex.id}.json"))
                if (!indexFile.exists() || indexFile.length() == 0L) {
                    downloadFile(assetIndex.url, indexFile, expectedSha1 = assetIndex.sha1)
                }

                // Download objects (paralel, sampai 24 thread; lebih sedikit di HP RAM kecil)
                if (indexFile.exists()) {
                    try {
                        val indexContent = gson.fromJson(indexFile.readText(), AssetIndexContent::class.java)
                        // Berkas terbesar (musik dan suara) diunduh lebih dulu. Kalau berada di ujung antrean, satu berkas
                        // besar yang lambat menahan seluruh unduhan padahal koneksi lainnya sudah menganggur.
                        val objects = indexContent.objects.entries.sortedByDescending { it.value.size }
                        val totalObjects = objects.size
                        val totalBytes = objects.sumOf { it.value.size.coerceAtLeast(0L) }
                        val doneBytes = java.util.concurrent.atomic.AtomicLong(0L)
                        val objectsDir = File(assetsDir, "objects")

                        val downloadedAssets = AtomicInteger(0)
                        val failedAssets = AtomicInteger(0)
                        val assetThreads = parallelism(24)
                        val semaphore = Semaphore(assetThreads)

                        val assetJobs = objects.map { entry ->
                            async {
                                semaphore.withPermit {
                                    val hash = entry.value.hash
                                    // Nama aset adalah SHA-1 isinya (40 karakter hex); selain itu dilewati agar tidak jadi path aneh
                                    if (hash.length == 40 && hash.all { it in '0'..'9' || it in 'a'..'f' }) {
                                        val prefix = hash.substring(0, 2)
                                        val targetObj = File(objectsDir, "$prefix/$hash")
                                        val expectedSize = entry.value.size
                                        if (!targetObj.exists() || targetObj.length() == 0L || (expectedSize > 0L && targetObj.length() != expectedSize)) {
                                            targetObj.parentFile?.mkdirs()
                                            val objUrl = "https://resources.download.minecraft.net/$prefix/$hash"
                                            try {
                                                downloadFile(objUrl, targetObj, expectedSize, expectedSha1 = hash)
                                            } catch (e: Exception) {
                                                if (failedAssets.incrementAndGet() <= MAX_LOGGED_FAILURES) {
                                                    LauncherLog.w("Unduhan", "Aset gagal: $hash: ${e.message}")
                                                }
                                            }
                                        }
                                    }
                                    val count = downloadedAssets.incrementAndGet()
                                    val done = doneBytes.addAndGet(entry.value.size.coerceAtLeast(0L))
                                    // Progres menurut ukuran berkas, bukan jumlahnya: ribuan berkas kecil tidak lagi membuat
                                    // bar melompat ke 90% lalu berhenti lama di berkas-berkas besar.
                                    val fraction = if (totalBytes > 0L) done.toFloat() / totalBytes else count.toFloat() / totalObjects
                                    val p = 0.65f + fraction * 0.27f
                                    onProgress(p, "Mengunduh aset game ($count/$totalObjects)...")
                                }
                            }
                        }
                        assetJobs.awaitAll()
                        assetFailures = failedAssets.get()
                        assetTotal = totalObjects
                        if (failedAssets.get() > 0) {
                            LauncherLog.w("Unduhan", "${failedAssets.get()} dari $totalObjects aset gagal diunduh (suara atau bahasa bisa hilang di game)")
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                        LauncherLog.w("Unduhan", "Daftar aset tidak bisa diproses: ${e.message}", e)
                    }
                }
            }

            // 5. Download Fabric Loader & Libraries if instance uses Fabric
            if (instance.loader.equals("fabric", ignoreCase = true)) {
                onProgress(0.92f, "Menyiapkan Fabric Loader...")
                var loaderVer = instance.loaderVersion
                if (loaderVer.isBlank()) {
                    val loaderListRes = com.israadev.nuxlauncher.core.fabric.FabricService.getFabricLoaders(instance.mcVersion)
                    val list = loaderListRes.getOrNull()
                    if (!list.isNullOrEmpty()) {
                        loaderVer = list.first()
                        instance.loaderVersion = loaderVer
                    } else {
                        throw IllegalStateException("Tidak dapat menemukan Fabric loader untuk versi ${instance.mcVersion}")
                    }
                }

                onProgress(0.94f, "Mengambil profil Fabric ($loaderVer)...")
                val profileRes = com.israadev.nuxlauncher.core.fabric.FabricService.getFabricProfile(instance.mcVersion, loaderVer)
                val profile = profileRes.getOrNull()
                    ?: throw IllegalStateException("Gagal memuat profil Fabric: ${profileRes.exceptionOrNull()?.message}")

                // Simpan file profil Fabric
                val fabricJsonFile = File(versionDir, SafePaths.fileName("fabric-$loaderVer.json"))
                fabricJsonFile.writeText(gson.toJson(profile))

                // Unduh seluruh library Fabric (Parallel with 32 concurrent workers)
                val fabricLibs = profile.libraries.filter { !it.name.contains("org.lwjgl") }
                val totalFabricLibs = fabricLibs.size
                if (totalFabricLibs > 0) {
                    val downloadedFabric = AtomicInteger(0)
                    val sem = Semaphore(parallelism(32))
                    val fabricJobs = fabricLibs.map { lib ->
                        async {
                            sem.withPermit {
                                val relPath = com.israadev.nuxlauncher.core.fabric.FabricService.artifactToPath(lib.name)
                                // Koordinat library dari server tidak boleh membawa path keluar dari folder libraries
                                val targetFile = if (relPath != null) SafePaths.resolveInside(libDir, relPath) else null
                                if (targetFile != null) {
                                    val expectedSize = lib.size ?: 0L
                                    val needsLibDownload = !targetFile.exists() || targetFile.length() == 0L || (expectedSize > 0L && targetFile.length() != expectedSize)
                                    if (needsLibDownload) {
                                        targetFile.parentFile?.mkdirs()
                                        val candidateUrls = com.israadev.nuxlauncher.core.fabric.FabricService.getLibraryCandidateUrls(lib)
                                        var success = false
                                        for (u in candidateUrls) {
                                            try {
                                                downloadFile(u, targetFile, expectedSize, expectedSha1 = lib.sha1)
                                                if (targetFile.exists() && targetFile.length() > 0L) {
                                                    success = true
                                                    break
                                                }
                                            } catch (_: Exception) {}
                                        }
                                        if (!success) {
                                            failedRequired.incrementAndGet()
                                            LauncherLog.w("MinecraftDownloader", "Gagal mengunduh library Fabric: ${lib.name}")
                                        }
                                    }
                                }
                                val count = downloadedFabric.incrementAndGet()
                                val p = 0.94f + (count.toFloat() / totalFabricLibs) * 0.05f
                                onProgress(p, "Mengunduh library Fabric ($count/$totalFabricLibs)...")
                            }
                        }
                    }
                    fabricJobs.awaitAll()
                }
            }

            // Berkas wajib yang kurang: berhenti di sini (sebelum memasang Forge yang berat) dan jangan tandai terpasang.
            // Toleransi aset kecil (maks. 1%, minimal 5 berkas): bila server aset sesekali menolak, game tetap layak main.
            val tolerableAssets = maxOf(5, assetTotal / 100)
            if (failedRequired.get() > 0 || assetFailures > tolerableAssets) {
                val parts = mutableListOf<String>()
                if (failedRequired.get() > 0) parts.add("${failedRequired.get()} library")
                if (assetFailures > tolerableAssets) parts.add("$assetFailures aset suara/bahasa")
                val msg = "Sebagian file game belum terunduh (${parts.joinToString(" dan ")}), biasanya karena koneksi terputus. " +
                    "Tekan UNDUH lagi: hanya file yang kurang yang diunduh ulang."
                LauncherLog.w("Unduhan", "Instalasi ${instance.name} belum lengkap: ${parts.joinToString(", ")}")
                return@withContext Result.failure(IncompleteInstallException(msg))
            }
            if (assetFailures > 0) {
                LauncherLog.w("Unduhan", "$assetFailures aset belum terunduh (di bawah batas toleransi $tolerableAssets); instalasi tetap dianggap selesai")
            }

            // 6. Pasang Forge (1.7.10+) atau NeoForge (1.20.2+). Installer Forge modern dijalankan sekali
            // di proses terpisah; sesudahnya tidak ada biaya apa pun saat launcher berjalan.
            val forgeFlavor = com.israadev.nuxlauncher.core.forge.ForgeFlavor.of(instance.loader)
            if (forgeFlavor != null) {
                var forgeVer = instance.loaderVersion
                if (forgeVer.isBlank()) {
                    val builds = com.israadev.nuxlauncher.core.forge.ForgeService.getBuilds(instance.mcVersion, forgeFlavor).getOrNull()
                    val pick = builds?.let { com.israadev.nuxlauncher.core.forge.ForgeService.pickDefault(it) }
                        ?: throw IllegalStateException("Tidak dapat menemukan ${forgeFlavor.displayName} untuk versi ${instance.mcVersion}")
                    forgeVer = pick.version
                    instance.loaderVersion = forgeVer
                }
                com.israadev.nuxlauncher.core.forge.ForgeInstaller.ensureInstalled(
                    context = context,
                    downloader = this@MinecraftDownloader,
                    mcVersion = instance.mcVersion,
                    forgeVersion = forgeVer,
                    onProgress = onProgress,
                    flavor = forgeFlavor
                ).getOrThrow()
            }

            onProgress(1.0f, "Instalasi selesai!")
            instance.isDownloaded = true
            InstanceManager.updateInstance(context, instance)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun isLibraryAllowed(library: Library): Boolean {
        val rules = library.rules ?: return true
        var allowed = false
        for (rule in rules) {
            if (rule.action == "allow") {
                if (rule.os == null || rule.os.name == "linux") {
                    allowed = true
                }
            } else if (rule.action == "disallow") {
                if (rule.os != null && (rule.os.name == "osx" || rule.os.name == "windows")) {
                    // Do nothing
                } else {
                    allowed = false
                }
            }
        }
        return allowed
    }

    private fun getMirrorUrls(url: String): List<String> {
        val urls = mutableListOf<String>()
        // Official Mojang CDN uses Cloudflare/Akamai/Fastly edge servers in Indonesia/SE Asia (ultra fast)
        urls.add(url)
        if (url.startsWith("https://piston-data.mojang.com")) {
            urls.add(url.replace("https://piston-data.mojang.com", "https://bmclapi2.bangbang93.com"))
        } else if (url.startsWith("https://piston-meta.mojang.com")) {
            urls.add(url.replace("https://piston-meta.mojang.com", "https://bmclapi2.bangbang93.com"))
        } else if (url.startsWith("https://libraries.minecraft.net")) {
            urls.add(url.replace("https://libraries.minecraft.net", "https://bmclapi2.bangbang93.com/libraries"))
        } else if (url.startsWith("https://resources.download.minecraft.net")) {
            urls.add(url.replace("https://resources.download.minecraft.net", "https://bmclapi2.bangbang93.com/assets"))
        } else if (url.startsWith("https://meta.fabricmc.net")) {
            urls.add(url.replace("https://meta.fabricmc.net", "https://bmclapi2.bangbang93.com/fabric-meta"))
        } else if (url.startsWith("https://maven.fabricmc.net")) {
            urls.add(url.replace("https://maven.fabricmc.net", "https://bmclapi2.bangbang93.com/maven"))
        } else if (url.startsWith("https://maven.minecraftforge.net")) {
            urls.add(url.replace("https://maven.minecraftforge.net", "https://bmclapi2.bangbang93.com/maven"))
        } else if (url.startsWith("https://maven.neoforged.net/releases")) {
            urls.add(url.replace("https://maven.neoforged.net/releases", "https://bmclapi2.bangbang93.com/maven"))
        } else if (url.startsWith("https://files.minecraftforge.net/maven")) {
            urls.add(url.replace("https://files.minecraftforge.net/maven", "https://bmclapi2.bangbang93.com/maven"))
        }
        return urls
    }

    /**
     * Jumlah koneksi unduh paralel. Unduhan aset berupa ribuan berkas kecil yang dibatasi latensi, bukan kecepatan,
     * jadi koneksi yang banyak jauh lebih cepat, dan tiap koneksi hanya memakai buffer kecil. Hanya HP dengan RAM
     * sangat kecil yang dibatasi.
     */
    private fun parallelism(base: Int): Int {
        val ramMb = com.israadev.nuxlauncher.core.settings.SettingsManager.getTotalDeviceMemoryMb(context)
        return when {
            ramMb < 2500 -> minOf(base, 12)
            else -> base
        }
    }

    /**
     * Mengunduh file secara cepat menggunakan buffer 64KB dan retry otomatis jika terjadi gangguan jaringan.
     * Menggunakan mirror BMCLAPI berkecepatan tinggi dengan fallback otomatis ke server resmi Mojang.
     *
     * Hanya alamat HTTPS yang dipakai. Unduhan selalu ditulis ke berkas sementara dulu dan baru dipindah
     * setelah selesai, jadi unduhan yang terputus tidak tertinggal sebagai berkas rusak. Bila [expectedSha1]
     * diberikan, isi unduhan dicocokkan dengan sidik jari resmi (mirror yang isinya berbeda ditolak,
     * lalu dicoba alamat berikutnya).
     */
    internal fun downloadFile(
        url: String,
        targetFile: File,
        expectedSize: Long = 0L,
        onProgress: ((bytesRead: Long, totalBytes: Long) -> Unit)? = null,
        retries: Int = 3,
        expectedSha1: String? = null
    ) {
        val candidateUrls = getMirrorUrls(url).filter { it.startsWith("https://", ignoreCase = true) }
        if (candidateUrls.isEmpty()) {
            throw IOException("Alamat unduhan ditolak karena tidak memakai HTTPS: $url")
        }
        val wantedSha1 = expectedSha1?.trim()?.lowercase()
            ?.takeIf { hash -> hash.length == 40 && hash.all { it in '0'..'9' || it in 'a'..'f' } }
        var lastError: Exception? = null
        val tempFile = File(targetFile.parentFile, "${targetFile.name}.part_${System.nanoTime()}")

        // Setelah satu kegagalan, sisa percobaan memakai HTTP/1.1: tiap permintaan punya sambungan sendiri, jadi galat
        // reset HTTP/2 dari jaringan yang rewel tidak ikut terulang.
        var useHttp1 = false

        for (candidateUrl in candidateUrls) {
            for (attempt in 1..retries) {
                try {
                    val request = Request.Builder()
                        .url(candidateUrl)
                        .header("User-Agent", "AmberLauncher/1.0 (Android)")
                        .build()
                    val response = (if (useHttp1) http1Client else client).newCall(request).execute()
                    if (!response.isSuccessful) {
                        response.close()
                        throw IOException("Failed to download $candidateUrl: ${response.code}")
                    }

                    val body = response.body ?: throw IOException("Empty body for $candidateUrl")
                    val totalLength = if (body.contentLength() > 0) body.contentLength() else expectedSize
                    targetFile.parentFile?.mkdirs()

                    val digest = if (wantedSha1 != null) MessageDigest.getInstance("SHA-1") else null
                    var bytesCopied = 0L
                    var lastReportTime = 0L
                    FileOutputStream(tempFile).use { output ->
                        body.byteStream().use { input ->
                            val buffer = ByteArray(64 * 1024)
                            var read: Int
                            while (input.read(buffer).also { read = it } != -1) {
                                output.write(buffer, 0, read)
                                digest?.update(buffer, 0, read)
                                bytesCopied += read
                                if (onProgress != null) {
                                    val now = System.currentTimeMillis()
                                    if (now - lastReportTime >= 100L) {
                                        lastReportTime = now
                                        onProgress.invoke(bytesCopied, totalLength)
                                    }
                                }
                            }
                            output.flush()
                        }
                    }
                    onProgress?.invoke(bytesCopied, totalLength)

                    if (digest != null) {
                        val actual = digest.digest().joinToString("") { "%02x".format(it) }
                        if (actual != wantedSha1) {
                            throw HashMismatchException("Isi unduhan tidak cocok dengan sidik jari resmi: $candidateUrl")
                        }
                    }

                    if (tempFile.exists() && tempFile.length() > 0L) {
                        if (targetFile.exists()) targetFile.delete()
                        if (tempFile.renameTo(targetFile)) {
                            return
                        } else {
                            tempFile.copyTo(targetFile, overwrite = true)
                            tempFile.delete()
                            return
                        }
                    }
                } catch (e: Exception) {
                    lastError = e
                    try { tempFile.delete() } catch (_: Exception) {}
                    // Isi yang salah tidak akan benar di percobaan ulang: langsung ke alamat berikutnya
                    if (e is HashMismatchException) break
                    useHttp1 = true
                    if (attempt < retries) {
                        Thread.sleep(100L * attempt)
                    }
                }
            }
        }
        throw lastError ?: IOException("Failed to download $url")
    }
}
