package com.israadev.nuxlauncher.core.launch

import android.content.Context
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

object LwjglManager {

    // libshaderc.so identik (byte demi byte) di semua versi LWJGL, jadi APK hanya membawa satu salinan
    // (di folder 3.3.3) dan disalin ke folder natives versi lain saat diekstrak. Hemat sekitar 3 MB APK.
    private const val SHARED_NATIVE_NAME = "libshaderc.so"
    private const val SHARED_NATIVE_ASSET = "app_runtime/lwjgl/3.3.3/natives/libshaderc.so"

    fun getLwjglVersion(mcVersion: String, versionJsonFile: File? = null): String {
        if (versionJsonFile != null && versionJsonFile.exists()) {
            try {
                val content = versionJsonFile.readText()
                if (content.contains("org.lwjgl:lwjgl:3.4.") || content.contains("org.lwjgl.lwjgl:lwjgl:3.4.")) {
                    return "3.4.1"
                }
            } catch (_: Exception) {}
        }
        if (mcVersion.startsWith("26.") || mcVersion.startsWith("25w") || mcVersion.startsWith("24w") || mcVersion.contains("snapshot")) {
            return "3.4.1"
        }
        return "3.3.3"
    }

    /**
     * Versi yang memakai LWJGL 2 (Minecraft 1.12.2 ke bawah) butuh jembatan lwjglx di classpath supaya
     * kelas LWJGL 2 seperti org.lwjgl.opengl.Display dan org.lwjgl.input.Keyboard tersedia di atas LWJGL 3.
     * Tanpa itu game langsung crash dengan NoClassDefFoundError. Penentu utamanya berkas versi Mojang
     * (library org.lwjgl.lwjgl:lwjgl:2.x); nomor versi dipakai hanya bila berkasnya belum terbaca.
     */
    fun usesLwjgl2(mcVersion: String, versionJsonFile: File? = null): Boolean {
        if (versionJsonFile != null && versionJsonFile.exists()) {
            try {
                val content = versionJsonFile.readText()
                if (content.contains("org.lwjgl.lwjgl:lwjgl:2.")) return true
                if (content.contains("org.lwjgl:lwjgl:3.")) return false
            } catch (_: Exception) {}
        }
        val minor = Regex("""^1\.(\d+)""").find(mcVersion)?.groupValues?.get(1)?.toIntOrNull() ?: return false
        return minor <= 12
    }

    fun prepareLauncherComponents(context: Context): File? {
        val launcherDir = File(context.filesDir, "components/launcher")
        launcherDir.mkdirs()
        val patcher = File(launcherDir, "MioLibPatcher.jar")
        try {
            context.assets.open("components/launcher/MioLibPatcher.jar").use { input ->
                val assetLen = input.available().toLong()
                if (!patcher.exists() || patcher.length() != assetLen) {
                    FileOutputStream(patcher).use { output ->
                        input.copyTo(output)
                    }
                }
            }
        } catch (_: Exception) {}
        prepareLaunchWrapper(context)
        prepareProfiler(context)
        return patcher
    }

    /** Agent pencatat profil thread render (lihat third_party/amber-profiler). Disalin ulang bila isinya berubah. */
    private fun prepareProfiler(context: Context) {
        val target = File(context.filesDir, "components/launcher/AmberProfiler.jar")
        try {
            val bytes = context.assets.open("components/launcher/AmberProfiler.jar").use { it.readBytes() }
            if (!target.exists() || !target.readBytes().contentEquals(bytes)) target.writeBytes(bytes)
        } catch (_: Exception) {}
    }

    /** True bila isi [installed] sama dengan berkas aset [asset]; aset yang tidak terbaca dianggap cocok. */
    private fun installedMatchesAsset(context: Context, asset: String, installed: File): Boolean {
        val expected = try {
            context.assets.open(asset).bufferedReader().use { it.readText().trim() }
        } catch (_: Exception) {
            return true
        }
        return try {
            installed.readText().trim() == expected
        } catch (_: Exception) {
            false
        }
    }

    fun prepareLaunchWrapper(context: Context): File? {
        val launcherDir = File(context.filesDir, "components/launcher")
        launcherDir.mkdirs()
        val wrapper = File(launcherDir, "MioLaunchWrapper.jar")
        try {
            context.assets.open("components/launcher/MioLaunchWrapper.jar").use { input ->
                val assetLen = input.available().toLong()
                if (!wrapper.exists() || wrapper.length() != assetLen) {
                    FileOutputStream(wrapper).use { output ->
                        input.copyTo(output)
                    }
                }
            }
        } catch (_: Exception) {
            return null
        }
        return wrapper
    }

    fun prepareAuthLibInjector(context: Context): File? {
        val authDir = File(context.filesDir, "components/auth_libs")
        authDir.mkdirs()
        val jar = File(authDir, "authlib-injector.jar")
        if (!jar.exists() || jar.length() == 0L) {
            try {
                context.assets.open("components/auth_libs/authlib-injector.jar").use { input ->
                    FileOutputStream(jar).use { output ->
                        input.copyTo(output)
                    }
                }
            } catch (_: Exception) {
                return null
            }
        }
        return jar
    }

    // Dikunci: pemanasan di latar (setelah unduh) dan PLAY bisa tiba bersamaan, dan keduanya tidak boleh
    // menyalin berkas yang sama sekaligus.
    @Synchronized
    fun prepareLwjgl(context: Context, lwjglVersion: String = "3.3.3"): File {
        val targetDir = File(context.filesDir, "components/lwjgl/$lwjglVersion")
        val nativesDir = File(targetDir, "natives")

        val marker = File(targetDir, ".extracted")
        // Penanda saja tidak cukup: bila ekstraksi sebelumnya tidak lengkap (atau versi lama aplikasi
        // belum membawa jembatan lwjglx), berkas inti dicek dulu dan ekstraksi diulang bila ada yang hilang.
        // Berkas "version" berisi sidik jar bawaan: bila aplikasi membawa jar baru (mis. tambalan GLFW),
        // salinan lama di HP disalin ulang.
        val extractionComplete = marker.exists() &&
            File(targetDir, "lwjgl.jar").exists() &&
            File(targetDir, "lwjgl-lwjglx.jar").exists() &&
            File(nativesDir, "liblwjgl.so").exists() &&
            installedMatchesAsset(context, "app_runtime/lwjgl/$lwjglVersion/version", File(targetDir, "version"))
        if (extractionComplete) {
            ensureSharedNatives(context, nativesDir)
            ensureSpirvCross(context, nativesDir)
            ensureNoFfmVariants(targetDir)
            return nativesDir
        }

        targetDir.mkdirs()
        nativesDir.mkdirs()

        // Extract jars and natives from assets/app_runtime/lwjgl/$lwjglVersion
        val assetBasePath = "app_runtime/lwjgl/$lwjglVersion"
        copyAssetFolder(context, assetBasePath, targetDir)

        ensureSharedNatives(context, nativesDir)
        ensureSpirvCross(context, nativesDir)
        ensureNoFfmVariants(targetDir)

        marker.createNewFile()
        return nativesDir
    }

    // Varian kelas LWJGL untuk Java 25 yang memanggil fungsi native lewat FFM (Foreign Function & Memory API Java).
    private const val FFM_VARIANTS_DIR = "META-INF/versions/25/"

    /**
     * Di proses 32-bit, membuang varian FFM dari lwjgl.jar (LWJGL 3.4 ke atas).
     *
     * lwjgl.jar adalah jar multi-rilis: di Java 25 JVM otomatis memakai kelas di META-INF/versions/25, yang memanggil
     * semua fungsi native lewat FFM. Java 25 di ARM 32-bit tidak punya native linker untuk FFM ("Platform does not
     * support native linker"), jadi setiap panggilan native LWJGL gagal dan game macet di layar memuat. Tanpa varian itu
     * LWJGL memakai kelas JNI biasa (lebih dari seribu metode native yang memang sudah ada di liblwjgl.so), yang
     * dipakai juga di Java 21 ke bawah. Di APK 64-bit FFM berfungsi dan tidak diubah. Aman dipanggil berulang: bila
     * varian sudah tidak ada, tidak ada yang ditulis. Dipanggil juga untuk hasil ekstraksi lama, karena penanda
     * ekstraksi mencegah salinan baru dari APK setelah pembaruan aplikasi.
     */
    private fun ensureNoFfmVariants(targetDir: File) {
        if (android.os.Process.is64Bit()) return
        val jar = File(targetDir, "lwjgl.jar")
        if (!jar.isFile) return
        stripFfmVariants(jar)
    }

    /** Menulis ulang [jar] tanpa isi META-INF/versions/25. Mengembalikan true bila jar diubah. Tidak melempar galat. */
    internal fun stripFfmVariants(jar: File): Boolean {
        val tmp = File(jar.parentFile, jar.name + ".tmp")
        return try {
            val hasFfm = ZipFile(jar).use { zip ->
                val entries = zip.entries()
                var found = false
                while (entries.hasMoreElements()) {
                    if (entries.nextElement().name.startsWith(FFM_VARIANTS_DIR)) {
                        found = true
                        break
                    }
                }
                found
            }
            if (!hasFfm) return false
            ZipFile(jar).use { zin ->
                ZipOutputStream(BufferedOutputStream(FileOutputStream(tmp), 64 * 1024)).use { out ->
                    val entries = zin.entries()
                    while (entries.hasMoreElements()) {
                        val entry = entries.nextElement()
                        if (entry.name.startsWith(FFM_VARIANTS_DIR)) continue
                        val copy = ZipEntry(entry.name)
                        copy.time = entry.time
                        out.putNextEntry(copy)
                        if (!entry.isDirectory) zin.getInputStream(entry).use { it.copyTo(out) }
                        out.closeEntry()
                    }
                }
            }
            // Hasilnya harus bisa dibaca dan benar-benar bebas varian sebelum menggantikan jar asli
            val clean = ZipFile(tmp).use { zip ->
                val entries = zip.entries()
                var ok = true
                while (entries.hasMoreElements()) {
                    if (entries.nextElement().name.startsWith(FFM_VARIANTS_DIR)) ok = false
                }
                ok
            }
            if (!clean) {
                tmp.delete()
                return false
            }
            if (!tmp.renameTo(jar)) {
                jar.delete()
                tmp.renameTo(jar)
            }
            true
        } catch (_: Throwable) {
            tmp.delete()
            false
        }
    }

    fun getLwjglJars(context: Context, lwjglVersion: String = "3.3.3", withLwjglx: Boolean = false): List<File> {
        // Idempoten dan murah bila sudah lengkap; memperbaiki ekstraksi yang tidak lengkap.
        prepareLwjgl(context, lwjglVersion)
        val targetDir = File(context.filesDir, "components/lwjgl/$lwjglVersion")
        val isLwjgl2 = withLwjglx || lwjglVersion.startsWith("2.")
        val jars = targetDir.listFiles { file ->
            file.isFile && file.name.endsWith(".jar") && (isLwjgl2 || file.name != "lwjgl-lwjglx.jar")
        } ?: emptyArray()
        return jars.sortedWith(Comparator { a, b ->
            when {
                a.name == "lwjgl.jar" -> -1
                b.name == "lwjgl.jar" -> 1
                a.name.contains("merged") -> -1
                b.name.contains("merged") -> 1
                else -> a.name.compareTo(b.name)
            }
        })
    }

    fun getNativesDir(context: Context, lwjglVersion: String = "3.3.3"): File {
        return prepareLwjgl(context, lwjglVersion)
    }

    /** Menyalin pustaka native yang dipakai bersama bila belum ada di folder natives versi ini. */
    private fun ensureSharedNatives(context: Context, nativesDir: File) {
        val dest = File(nativesDir, SHARED_NATIVE_NAME)
        if (dest.exists() && dest.length() > 0L) return
        try {
            nativesDir.mkdirs()
            context.assets.open(SHARED_NATIVE_ASSET).use { input ->
                FileOutputStream(dest).use { output ->
                    input.copyTo(output)
                }
            }
        } catch (_: Throwable) {
            // Jangan tinggalkan berkas setengah jadi; percobaan berikutnya mengulang dari awal.
            try { dest.delete() } catch (_: Throwable) {}
        }
    }

    fun ensureSpirvCross(context: Context, nativesDir: File) {
        try {
            val nativeLibDir = File(context.applicationInfo.nativeLibraryDir)
            val spirvSrc = File(nativeLibDir, "libspirv-cross-c-shared.so")
            if (spirvSrc.exists()) {
                val targets = listOf("libspirv-cross.so", "libspirv-cross-c-shared.so")
                for (name in targets) {
                    val dest = File(nativesDir, name)
                    if (!dest.exists() || dest.length() == 0L) {
                        try {
                            android.system.Os.symlink(spirvSrc.absolutePath, dest.absolutePath)
                        } catch (_: Throwable) {
                            try {
                                spirvSrc.copyTo(dest, overwrite = true)
                            } catch (_: Throwable) {}
                        }
                    }
                }
            }
        } catch (_: Throwable) {}
    }

    private fun copyAssetFolder(context: Context, assetFolder: String, targetFolder: File) {
        val assets = context.assets.list(assetFolder) ?: return
        for (item in assets) {
            val subAssetPath = "$assetFolder/$item"
            val subAssets = context.assets.list(subAssetPath)
            if (subAssets != null && subAssets.isNotEmpty()) {
                val subTarget = File(targetFolder, item)
                subTarget.mkdirs()
                copyAssetFolder(context, subAssetPath, subTarget)
            } else {
                val destFile = File(targetFolder, item)
                try {
                    context.assets.open(subAssetPath).use { input ->
                        FileOutputStream(destFile).use { output ->
                            input.copyTo(output)
                        }
                    }
                } catch (e: Exception) {
                    // Try directory if open failed
                    val subTarget = File(targetFolder, item)
                    subTarget.mkdirs()
                    copyAssetFolder(context, subAssetPath, subTarget)
                }
            }
        }
    }
}
