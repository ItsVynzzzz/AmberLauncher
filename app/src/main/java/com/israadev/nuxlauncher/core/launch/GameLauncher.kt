package com.israadev.nuxlauncher.core.launch

import android.content.Context
import android.content.Intent
import com.google.gson.Gson
import com.israadev.nuxlauncher.GameActivity
import com.israadev.nuxlauncher.core.account.AccountManager
import com.israadev.nuxlauncher.core.account.microsoft.MicrosoftAuthService
import com.israadev.nuxlauncher.core.crash.LauncherLog
import com.israadev.nuxlauncher.core.horizon.StarlingEngine
import com.israadev.nuxlauncher.core.instance.InstanceManager
import com.israadev.nuxlauncher.core.models.Instance
import com.israadev.nuxlauncher.core.models.UserAccount
import com.israadev.nuxlauncher.core.models.VersionDetail
import com.israadev.nuxlauncher.ui.i18n.Toast
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

object GameLauncher {
    private val gson = Gson()

    // Batas menunggu pembaruan sesi Microsoft sebelum game tetap dijalankan.
    private const val SESSION_REFRESH_TIMEOUT_MS = 12_000L
    private val refreshScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val busyFlag = AtomicBoolean(false)
    private val _busy = MutableStateFlow(false)

    /**
     * True selama PLAY sedang diproses (pembaruan sesi Microsoft + persiapan berkas). Tombol PLAY memakainya
     * untuk menampilkan "Menyiapkan..." dan menolak ketukan ganda. Persiapan dulu berjalan di thread UI sehingga
     * layar membeku (pembukaan pertama menyalin LWJGL puluhan MB); kini berjalan di thread latar.
     */
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    /** Dilempar bila game memang belum bisa dimulai dan penggunanya perlu diberi tahu apa langkah berikutnya. */
    private class LaunchBlocked(message: String) : Exception(message)

    /**
     * Menjalankan game. Untuk akun Microsoft yang token Minecraft-nya sudah lama, sesi diperbarui
     * dulu (token hanya berlaku sekitar 24 jam); tanpa ini server online menolak dengan "Invalid session".
     * Bila pembaruan gagal atau terlalu lama, game tetap dijalankan dengan token yang ada.
     */
    fun launch(context: Context, instance: Instance, account: UserAccount) {
        // Jaring pengaman: instance mesin Rust tidak lewat JVM (tombol PLAY di Beranda sudah mencabangkannya lebih dulu)
        if (StarlingEngine.isEngine(instance.loader)) {
            StarlingEngine.launch(context, instance, account)
            return
        }
        LauncherLog.event(
            "Peluncuran",
            "PLAY ditekan: instance=" + instance.name + ", Minecraft " + instance.mcVersion +
                ", loader=" + instance.loader + " " + instance.loaderVersion + ", akun=" + account.safeAccountType
        )
        // Ketukan ganda pada tombol main tidak boleh memulai dua persiapan (atau dua pembaruan sesi) sekaligus.
        if (!busyFlag.compareAndSet(false, true)) {
            LauncherLog.event("Peluncuran", "Ketukan PLAY diabaikan: persiapan sebelumnya masih berjalan")
            return
        }
        _busy.value = true

        val appContext = context.applicationContext
        refreshScope.launch {
            try {
                var launchAccount = account
                if (MicrosoftAuthService.needsRefresh(account)) {
                    launchAccount = refreshSession(appContext, account)
                }
                launchPreparedOffMain(appContext, instance, launchAccount)
            } finally {
                busyFlag.set(false)
                _busy.value = false
            }
        }
    }

    /** Memperbarui token Microsoft; bila gagal atau melewati batas waktu, mengembalikan akun semula. */
    private suspend fun refreshSession(appContext: Context, account: UserAccount): UserAccount {
        Toast.makeText(appContext, "Memperbarui sesi Microsoft...", Toast.LENGTH_SHORT).show()
        try {
            // Hasil disimpan di dalam tugas ini, jadi tetap tersimpan walau selesai setelah batas waktu.
            val job = refreshScope.async(Dispatchers.IO) {
                MicrosoftAuthService.refreshMicrosoftAccount(account).also { result ->
                    result.getOrNull()?.let { fresh -> AccountManager.updateAccount(appContext, fresh) }
                }
            }
            val result = withTimeoutOrNull(SESSION_REFRESH_TIMEOUT_MS) { job.await() }
            val fresh = result?.getOrNull()
            if (fresh != null) {
                LauncherLog.event("Peluncuran", "Sesi Microsoft diperbarui sebelum main")
                return fresh
            }
            LauncherLog.w("GameLauncher", "Sesi Microsoft tidak diperbarui: ${result?.exceptionOrNull()?.message ?: "melebihi batas waktu"}", result?.exceptionOrNull())
            Toast.makeText(
                appContext,
                "Sesi Microsoft belum bisa diperbarui. Game tetap dijalankan, tetapi fitur online mungkin butuh login ulang.",
                Toast.LENGTH_LONG
            ).show()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            LauncherLog.w("GameLauncher", "Pembaruan sesi Microsoft gagal", e)
        }
        return account
    }

    /** Menyiapkan di thread latar, lalu membuka GameActivity di thread utama. */
    private suspend fun launchPreparedOffMain(appContext: Context, instance: Instance, account: UserAccount) {
        try {
            val t0 = System.nanoTime()
            val intent = withContext(Dispatchers.IO) {
                // Pengaturan yang masih tertunda ditulis dulu: proses game membaca berkasnya sendiri.
                com.israadev.nuxlauncher.core.settings.SettingsManager.flush()
                launchPrepared(appContext, instance, account)
            }
            LauncherLog.event("Peluncuran", "Persiapan selesai dalam ${(System.nanoTime() - t0) / 1_000_000} ms")
            appContext.startActivity(intent)
        } catch (e: CancellationException) {
            throw e
        } catch (b: LaunchBlocked) {
            Toast.makeText(appContext, b.message ?: "Game belum bisa dimulai.", Toast.LENGTH_LONG).show()
        } catch (t: Throwable) {
            LauncherLog.e("Peluncuran", "Persiapan ${instance.name} gagal sebelum game dimulai", t)
            // Kehabisan memori JVM tidak aman dilanjutkan: biarkan layar crash launcher yang menanganinya.
            if (t is VirtualMachineError) throw t
            // Galat lain (berkas versi rusak, library hilang, disk penuh) tidak boleh menjatuhkan seluruh launcher.
            Toast.makeText(
                appContext,
                "Game belum bisa dimulai: ${t.message ?: t.javaClass.simpleName}. Rincian ada di log launcher.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    /**
     * Menyalin LWJGL bawaan ke penyimpanan aplikasi (hanya sekali per versi) di latar, supaya PLAY pertama
     * tidak menunggu salinan puluhan MB. Aman dipanggil kapan saja: tidak melakukan apa pun bila sudah lengkap.
     */
    fun prewarm(context: Context, instance: Instance) {
        val appContext = context.applicationContext
        refreshScope.launch(Dispatchers.IO) {
            try {
                val versionDir = File(InstanceManager.getVersionsDir(appContext), instance.mcVersion)
                val versionJson = File(versionDir, "${instance.mcVersion}.json")
                val version = LwjglManager.getLwjglVersion(instance.mcVersion, versionJson)
                LwjglManager.getLwjglJars(appContext, version, withLwjglx = LwjglManager.usesLwjgl2(instance.mcVersion, versionJson))
            } catch (t: Throwable) {
                if (t is VirtualMachineError) throw t
                LauncherLog.w("Peluncuran", "Pemanasan LWJGL dilewati: ${t.message}", t)
            }
        }
    }

    /**
     * Mencocokkan jar game dengan SHA-1 resmi Mojang (dari berkas versi) sebelum game dijalankan. Jar yang
     * isinya berbeda membuat JVM gagal memuat kelas Minecraft (mis. VerifyError) dan layar game tetap hitam.
     * Bila tidak cocok, jar dihapus dan instance ditandai belum diunduh supaya tombol UNDUH mengambilnya lagi
     * (unduhan baru selalu dicek SHA-1). Hasil cocok disimpan, jadi pengecekan penuh hanya sekali per jar.
     */
    private fun verifyClientJar(context: Context, instance: Instance, versionDir: File, detail: VersionDetail?) {
        val jar = File(versionDir, "${instance.mcVersion}.jar")
        val client = detail?.downloads?.client
        val t0 = System.nanoTime()
        val outcome = ClientJarVerifier.verify(jar, client?.sha1)
        val ms = (System.nanoTime() - t0) / 1_000_000
        when (outcome.verdict) {
            ClientJarVerifier.Verdict.MATCH -> LauncherLog.event(
                "Peluncuran",
                "Jar game ${jar.name}: SHA-1 cocok dengan Mojang (${outcome.actualSha1}, " +
                    (if (outcome.fromCache) "dari catatan sebelumnya" else "dicek $ms ms") + ")"
            )
            ClientJarVerifier.Verdict.UNKNOWN -> LauncherLog.event(
                "Peluncuran",
                "Jar game ${jar.name}: tidak dicek (sidik jari resmi tidak ada di berkas versi, atau jar tidak terbaca)"
            )
            ClientJarVerifier.Verdict.MISMATCH -> {
                LauncherLog.e(
                    "Peluncuran",
                    "Jar game ${jar.name} tidak sama dengan yang dikeluarkan Mojang: SHA-1 ${outcome.actualSha1}, " +
                        "seharusnya ${client?.sha1}, ukuran ${jar.length()} byte (resmi ${client?.size}). Jar dihapus."
                )
                jar.delete()
                ClientJarVerifier.forget(jar)
                InstanceManager.updateInstance(context, instance.copy(isDownloaded = false))
                throw LaunchBlocked(
                    "File game rusak (isinya tidak sama dengan yang dikeluarkan Mojang) dan sudah dihapus. " +
                        "Tekan UNDUH pada instance ini untuk mengunduhnya lagi."
                )
            }
        }
    }

    /** Versi build runtime Java dari berkas `release` bawaan JDK/JRE (mis. 25.0.5), atau "?" bila tidak terbaca. */
    private fun runtimeBuild(runtimeHome: File): String {
        return try {
            val release = File(runtimeHome, "release")
            if (!release.isFile) return "?"
            release.readLines()
                .firstOrNull { it.startsWith("JAVA_VERSION=") }
                ?.substringAfter('=')?.trim()?.trim('"')
                ?.takeIf { it.isNotEmpty() } ?: "?"
        } catch (_: Exception) {
            "?"
        }
    }

    private fun launchPrepared(context: Context, instance: Instance, account: UserAccount): Intent {
        val gameDir = InstanceManager.getInstanceGameDir(context, instance)
        val versionDir = File(InstanceManager.getVersionsDir(context), instance.mcVersion)
        val versionJson = File(versionDir, "${instance.mcVersion}.json")

        var mainClass = "net.minecraft.client.main.Main"
        var assetIndexId = instance.mcVersion
        var mojangJavaMajor: Int? = null
        var versionDetail: VersionDetail? = null

        if (versionJson.exists()) {
            try {
                val detail = gson.fromJson(versionJson.readText(), VersionDetail::class.java)
                versionDetail = detail
                detail.mainClass?.let { mainClass = it }
                detail.assetIndex?.id?.let { assetIndexId = it }
                mojangJavaMajor = detail.javaVersion?.majorVersion
            } catch (e: Exception) {
                LauncherLog.w("Peluncuran", "Berkas versi ${versionJson.name} tidak terbaca: ${e.message}", e)
            }
        } else {
            LauncherLog.w("Peluncuran", "Berkas versi tidak ada: ${versionJson.absolutePath} (instance belum diunduh?)")
        }

        verifyClientJar(context, instance, versionDir, versionDetail)

        val isFabric = instance.loader.equals("fabric", ignoreCase = true)
        var fabricProfile: com.israadev.nuxlauncher.core.models.FabricProfile? = null

        if (isFabric) {
            val fabricJsonFile = File(versionDir, "fabric-${instance.loaderVersion}.json")
            if (fabricJsonFile.exists()) {
                try {
                    fabricProfile = gson.fromJson(fabricJsonFile.readText(), com.israadev.nuxlauncher.core.models.FabricProfile::class.java)
                } catch (_: Exception) {}
            }
            if (fabricProfile == null) {
                val files = versionDir.listFiles { f -> f.name.startsWith("fabric-") && f.name.endsWith(".json") }
                if (!files.isNullOrEmpty()) {
                    try {
                        fabricProfile = gson.fromJson(files.first().readText(), com.israadev.nuxlauncher.core.models.FabricProfile::class.java)
                    } catch (_: Exception) {}
                }
            }

            if (fabricProfile == null) {
                throw LaunchBlocked("Profil Fabric (${instance.loaderVersion}) belum terpasang. Silakan tekan tombol UNDUH pada instance!")
            }

            fabricProfile.mainClass?.let { mainClass = it } ?: run {
                mainClass = "net.fabricmc.loader.impl.launch.knot.KnotClient"
            }
        }

        // Forge/NeoForge: profil dibuat saat instance diunduh; peluncuran hanya membaca berkas kecil itu
        val forgeFlavor = com.israadev.nuxlauncher.core.forge.ForgeFlavor.of(instance.loader)
        var forgeLaunch: com.israadev.nuxlauncher.core.forge.ForgeLaunchInfo? = null
        if (forgeFlavor != null) {
            val forgeProfileFile = com.israadev.nuxlauncher.core.forge.ForgeInstaller.findProfileFile(
                context, instance.mcVersion, instance.loaderVersion, forgeFlavor
            )
            forgeLaunch = forgeProfileFile?.let {
                com.israadev.nuxlauncher.core.forge.ForgeLaunch.resolve(
                    it, InstanceManager.getLibrariesDir(context), instance.mcVersion
                )
            }
            if (forgeLaunch == null) {
                throw LaunchBlocked("Profil ${forgeFlavor.displayName} (${instance.loaderVersion}) belum terpasang. Silakan tekan tombol UNDUH pada instance!")
            }
            mainClass = forgeLaunch.mainClass
        }

        // Forge 1.12.2 ke bawah: LaunchWrapper hanya jalan di Java 8, dan layar muat Forge harus dimatikan
        val legacyForge = forgeLaunch != null && forgeFlavor == com.israadev.nuxlauncher.core.forge.ForgeFlavor.FORGE &&
            com.israadev.nuxlauncher.core.forge.ForgeService.isLegacyMc(instance.mcVersion)
        if (legacyForge) {
            com.israadev.nuxlauncher.core.forge.ForgeLaunch.disableLegacySplash(gameDir)
        }

        val requestedRuntime = if (instance.javaRuntime != "auto") instance.javaRuntime else {
            com.israadev.nuxlauncher.core.runtime.JavaRuntimeManager.getRecommendedRuntime(instance.mcVersion, mojangJavaMajor)
        }
        val runtimeName = if (legacyForge && requestedRuntime != "jre-8") {
            LauncherLog.w("Peluncuran", "Forge ${instance.mcVersion} hanya jalan di Java 8; $requestedRuntime diganti jre-8")
            "jre-8"
        } else {
            requestedRuntime
        }
        val runtimeHome = com.israadev.nuxlauncher.core.runtime.JavaRuntimeManager.getRuntimeHome(context, runtimeName)

        // Prepare Android-native LWJGL components
        val versionJsonFile = File(versionDir, "${instance.mcVersion}.json")
        val lwjglVersion = LwjglManager.getLwjglVersion(instance.mcVersion, versionJsonFile)
        val lwjglNativesDir = LwjglManager.getNativesDir(context, lwjglVersion)
        // Minecraft 1.12.2 ke bawah memakai LWJGL 2: tanpa jembatan lwjglx game crash karena kelas LWJGL tidak ditemukan
        val needsLwjglx = LwjglManager.usesLwjgl2(instance.mcVersion, versionJsonFile)
        val lwjglJars = LwjglManager.getLwjglJars(context, lwjglVersion, withLwjglx = needsLwjglx)
        LwjglManager.prepareLauncherComponents(context)

        // Build classpath: Android LWJGL jars first, Fabric libraries, Mojang non-LWJGL libraries, then client.jar
        val libDir = InstanceManager.getLibrariesDir(context)
        val classpathEntries = mutableListOf<String>()

        // 1. Android LWJGL Jars
        lwjglJars.forEach { jar ->
            classpathEntries.add(jar.absolutePath)
        }

        // Add MioLaunchWrapper.jar if available
        val wrapperJar = LwjglManager.prepareLaunchWrapper(context)
        val useWrapper = wrapperJar != null && wrapperJar.exists()
        if (useWrapper) {
            classpathEntries.add(wrapperJar.absolutePath)
        }

        // 2. Fabric Libraries
        val loaderArtifactKeys = mutableSetOf<String>()
        val missingLibs = mutableListOf<String>()
        if (isFabric && fabricProfile != null) {
            fabricProfile.libraries.forEach { lib ->
                if (lib.name.contains("org.lwjgl")) return@forEach
                val parts = lib.name.split(":")
                if (parts.size >= 2) {
                    loaderArtifactKeys.add("${parts[0]}:${parts[1]}")
                }
                val relPath = com.israadev.nuxlauncher.core.fabric.FabricService.artifactToPath(lib.name)
                if (relPath != null) {
                    val file = File(libDir, relPath)
                    if (file.exists()) {
                        classpathEntries.add(file.absolutePath)
                    } else {
                        missingLibs.add(relPath)
                    }
                }
            }
        }

        // 2b. Forge libraries (library Mojang dengan group:artifact yang sama dilewati: versi Forge menang)
        if (forgeLaunch != null) {
            forgeLaunch.libraryFiles.forEach { classpathEntries.add(it.absolutePath) }
            loaderArtifactKeys.addAll(forgeLaunch.libraryKeys)
        }

        // 3. Mojang libraries (excluding desktop org.lwjgl and libraries already provided/overridden by mod loader)
        versionDetail?.libraries?.forEach { lib ->
            val name = lib.name ?: ""
            if (name.contains("org.lwjgl")) return@forEach

            val parts = name.split(":")
            if (parts.size >= 2) {
                val groupArtifact = "${parts[0]}:${parts[1]}"
                if (loaderArtifactKeys.contains(groupArtifact)) return@forEach
            }

            // Exclude vanilla ASM when running under Fabric (Fabric strictly provides & requires its own ASM)
            if (isFabric && (name.startsWith("org.ow2.asm:") || lib.downloads?.artifact?.path?.contains("org/ow2/asm") == true)) {
                return@forEach
            }

            val path = lib.downloads?.artifact?.path
            if (path != null) {
                val file = File(libDir, path)
                if (file.exists()) {
                    classpathEntries.add(file.absolutePath)
                } else if (lib.rules == null && !lib.downloads?.artifact?.url.isNullOrBlank()) {
                    // Library beraturan OS (mis. khusus Windows atau macOS) memang tidak diunduh di Android, jadi tidak dihitung.
                    // Hanya yang punya alamat unduhan: itulah yang diunduh MinecraftDownloader, jadi hilangnya berarti unduhan kurang.
                    missingLibs.add(path)
                }
            }
        }

        // 4. Minecraft Client JAR
        val clientJar = File(versionDir, "${instance.mcVersion}.jar")
        if (clientJar.exists()) {
            classpathEntries.add(clientJar.absolutePath)
        } else {
            LauncherLog.w("Peluncuran", "Client Minecraft tidak ada: ${clientJar.absolutePath}")
        }

        val classpath = classpathEntries.distinct().joinToString(File.pathSeparator)
        val assetsDir = InstanceManager.getAssetsDir(context)

        val userType = if (account.safeAccountType == "microsoft") "msa" else "mojang"
        val accessToken = if (account.safeAccessToken.isNotBlank()) account.safeAccessToken else "0"

        val isElyBy = account.safeAccountType == "elyby"
        val isOffline = account.safeAccountType == "offline"

        var authlibJar: File? = null
        var authlibUrl: String? = null
        var playerUuid = account.uuid

        if (isElyBy) {
            authlibJar = LwjglManager.prepareAuthLibInjector(context)
            authlibUrl = account.authServerUrl ?: "https://authserver.ely.by/api/authlib-injector"

            // Pastikan UUID adalah 32-karakter valid yang dikenali server Ely.by
            if (playerUuid.length != 32 || playerUuid.toLongOrNull() != null) {
                val realUuid = com.israadev.nuxlauncher.core.account.elyby.ElyByAuthService.fetchRealPlayerUuid(account.username)
                if (realUuid.isNotBlank()) {
                    playerUuid = realUuid
                    val updated = account.copy(uuid = realUuid)
                    com.israadev.nuxlauncher.core.account.AccountManager.updateAccount(context, updated)
                }
            }
        } else if (isOffline) {
            val skinFile = account.getSkinFile()
            val capeFile = account.getCapeFile()
            val hasCustomSkinOrCape = (skinFile != null && skinFile.exists()) || (capeFile != null && capeFile.exists())

            if (hasCustomSkinOrCape) {
                // Hentikan server sebelumnya jika masih aktif
                com.israadev.nuxlauncher.core.account.offline.OfflineYggdrasilServer.activeInstance?.stop()

                val offlineServer = com.israadev.nuxlauncher.core.account.offline.OfflineYggdrasilServer(0)
                offlineServer.addCharacter(
                    username = account.username,
                    uuid = playerUuid,
                    skinFile = skinFile,
                    capeFile = capeFile,
                    isSlim = account.safeSkinModel == "slim"
                )
                val port = offlineServer.start()
                if (port > 0) {
                    authlibJar = LwjglManager.prepareAuthLibInjector(context)
                    authlibUrl = "http://127.0.0.1:$port"
                    LauncherLog.i("GameLauncher", "Mengaktifkan Offline Yggdrasil server pada port $port untuk ${account.username}")
                }
            }
        }

        // Sebelum daftar mod dibaca, supaya mod paket optimasi ikut tercatat di laporan.
        val optimizationNotes = com.israadev.nuxlauncher.core.mods.OptimizationPackLauncher.prepare(context, instance, gameDir)
        val installedMods = com.israadev.nuxlauncher.core.crash.CrashManager.getInstalledMods(gameDir.absolutePath)

        if (missingLibs.isNotEmpty()) {
            LauncherLog.w(
                "Peluncuran",
                "${missingLibs.size} library wajib tidak ada di folder libraries (unduhan belum lengkap?): " +
                    missingLibs.take(12).joinToString(", ") + (if (missingLibs.size > 12) ", ..." else "")
            )
            // Game pasti mogok dengan galat kelas tidak ditemukan yang tidak jelas bagi pengguna. Lebih baik berhenti di sini,
            // tandai instance belum lengkap (tombol kembali menjadi UNDUH), dan katakan apa yang harus dilakukan.
            InstanceManager.updateInstance(context, instance.copy(isDownloaded = false))
            throw LaunchBlocked(
                "${missingLibs.size} file library game hilang (unduhan belum lengkap atau terhapus). " +
                    "Tekan UNDUH pada instance ini untuk melengkapinya."
            )
        }
        LauncherLog.event(
            "Peluncuran",
            "Memulai game: runtime=$runtimeName (terpasang=${com.israadev.nuxlauncher.core.runtime.JavaRuntimeManager.isRuntimeInstalled(context, runtimeName)}, " +
                "build=${runtimeBuild(runtimeHome)}), " +
                "LWJGL=$lwjglVersion, lwjglx=$needsLwjglx, wrapper=$useWrapper, classpath=${classpathEntries.size} berkas, " +
                "mainClass=$mainClass, mod=${installedMods.size}"
        )

        return Intent(context, GameActivity::class.java).apply {
            putExtra(GameActivity.EXTRA_INSTANCE_NAME, instance.name)
            putExtra(GameActivity.EXTRA_MC_VERSION, instance.mcVersion)
            putExtra(GameActivity.EXTRA_LOADER, instance.loader)
            putExtra(GameActivity.EXTRA_LOADER_VERSION, instance.loaderVersion)
            putStringArrayListExtra(GameActivity.EXTRA_INSTALLED_MODS, ArrayList(installedMods))
            putExtra(GameActivity.EXTRA_USERNAME, account.username)
            putExtra(GameActivity.EXTRA_UUID, playerUuid)
            putExtra(GameActivity.EXTRA_ACCESS_TOKEN, accessToken)
            putExtra(GameActivity.EXTRA_USER_TYPE, userType)
            if (authlibJar != null && authlibUrl != null) {
                putExtra(GameActivity.EXTRA_AUTHLIB_INJECTOR_PATH, authlibJar.absolutePath)
                putExtra(GameActivity.EXTRA_AUTHLIB_URL, authlibUrl)
            }
            putExtra(GameActivity.EXTRA_GAME_DIR, gameDir.absolutePath)
            putStringArrayListExtra(GameActivity.EXTRA_OPTIMIZATION_NOTES, optimizationNotes)
            putExtra(GameActivity.EXTRA_ASSETS_DIR, assetsDir.absolutePath)
            putExtra(GameActivity.EXTRA_ASSET_INDEX, assetIndexId)
            putExtra(GameActivity.EXTRA_MAIN_CLASS, mainClass)
            putExtra(GameActivity.EXTRA_CLASSPATH, classpath)
            putExtra(GameActivity.EXTRA_RUNTIME_NAME, runtimeName)
            putExtra(GameActivity.EXTRA_RUNTIME_HOME, runtimeHome.absolutePath)
            putExtra(GameActivity.EXTRA_LWJGL_NATIVES_DIR, lwjglNativesDir.absolutePath)
            putExtra(GameActivity.EXTRA_USE_WRAPPER, useWrapper)
            if (forgeLaunch != null) {
                putStringArrayListExtra(GameActivity.EXTRA_EXTRA_JVM_ARGS, ArrayList(forgeLaunch.jvmArgs))
                putStringArrayListExtra(GameActivity.EXTRA_EXTRA_GAME_ARGS, ArrayList(forgeLaunch.gameArgs))
            }
            // Pengaturan yang dikunci khusus untuk instance ini; yang kosong mengikuti Pengaturan global.
            instance.overrideRamMb?.let { putExtra(GameActivity.EXTRA_OVERRIDE_RAM_MB, it) }
            instance.overrideRenderer?.takeIf { it.isNotBlank() }?.let { putExtra(GameActivity.EXTRA_OVERRIDE_RENDERER, it) }
            instance.overrideResolutionRatio?.let { putExtra(GameActivity.EXTRA_OVERRIDE_RESOLUTION, it) }
            instance.overrideJvmArgs?.let { putExtra(GameActivity.EXTRA_OVERRIDE_JVM_ARGS, it) }
            // Preset layout kontrol khusus instance ini; kosong = layout kontrol global.
            instance.controlPresetId?.takeIf { it.isNotBlank() }?.let { putExtra(GameActivity.EXTRA_CONTROL_PRESET_ID, it) }
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
}
