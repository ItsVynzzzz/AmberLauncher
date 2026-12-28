import java.util.Properties
import java.io.File
import java.io.FileInputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Dasar nama versi dari berkas VERSION di akar repo: tiga angka, mis. 1.0.0. Rilis pertama memakai isinya;
// rilis berikutnya dinaikkan otomatis oleh workflow (patch/minor/major), jadi berkas ini hanya diubah
// bila ingin melompat ke versi tertentu.
fun baseVersionName(): String =
    rootProject.file("VERSION").takeIf { it.isFile }
        ?.readText()?.trim()?.takeIf { it.isNotEmpty() }
        ?: "1.0.0"

val localProperties = Properties()
val localPropertiesFile = rootProject.file("local.properties")
if (localPropertiesFile.exists()) {
    localPropertiesFile.inputStream().use { stream ->
        localProperties.load(stream)
    }
}

// Kunci tanda tangan rilis (pribadi, tidak disimpan di repo). GitHub Actions memasangnya dari Secrets:
//   AMBER_KEYSTORE_FILE     = jalur berkas keystore PKCS12 (alias "amber")
//   AMBER_KEYSTORE_PASSWORD = kata sandi keystore (sekaligus kata sandi kunci)
val releaseKeystoreFile: File? = System.getenv("AMBER_KEYSTORE_FILE")
    ?.takeIf { it.isNotBlank() }
    ?.let { File(it) }
    ?.takeIf { it.isFile }
val releaseKeystorePassword: String? = System.getenv("AMBER_KEYSTORE_PASSWORD")
    ?.trim()
    ?.takeIf { it.isNotEmpty() }
val hasReleaseKey = releaseKeystoreFile != null && releaseKeystorePassword != null

// Di repo resmi, APK tidak boleh dibuat tanpa kunci rilis. Tanpa pagar ini, APK bertanda tangan kunci
// debug yang tidak rahasia bisa ikut terbit dan dipalsukan orang lain. Fork dan build lokal tetap
// bisa jalan dengan kunci debug.
val isOfficialRepoBuild = System.getenv("GITHUB_REPOSITORY").equals("ItsVynzzzz/AmberLauncher", ignoreCase = true)
if (isOfficialRepoBuild && !hasReleaseKey) {
    throw GradleException(
        "Kunci tanda tangan rilis belum terpasang. Isi Secrets AMBER_KEYSTORE_BASE64 dan " +
            "AMBER_KEYSTORE_PASSWORD di Settings > Secrets and variables > Actions, " +
            "lalu pastikan berkas workflow terbaru (build-apk.yml) sudah diunggah."
    )
}

// APK 32-bit (armeabi-v7a) dibangun terpisah oleh scripts/build-arm32.sh dengan AMBER_ABI=arm32.
// Tanpa variabel itu (build biasa dan APK 64-bit) semua pengaturan di bawah sama persis seperti
// sebelumnya: hanya arm64-v8a, tanpa build native.
val buildArm32 = System.getenv("AMBER_ABI") == "arm32"

// Discord Rich Presence (opsional). SDK resmi Discord berlisensi dan TIDAK boleh ada di repo publik. Workflow
// mengunduhnya ke app/libs/discord_partner_sdk.aar dari repo privat (lihat docs/discord-rpc.md). Fitur ini hanya
// ikut terbangun bila berkas itu ada; tanpanya app terbangun seperti biasa. AMBER_DISCORD=0 mematikannya paksa
// (dipakai workflow untuk membangun ulang tanpa SDK bila build dengan SDK gagal).
val hasDiscordSdk = file("libs/discord_partner_sdk.aar").exists() && System.getenv("AMBER_DISCORD") != "0"

android {
    namespace = "com.israadev.nuxlauncher"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.itsvynzzzz.amberlauncher"
        minSdk = 26
        targetSdk = 34
        // versionCode (dipakai Android untuk menentukan pembaruan) naik sendiri di setiap build GitHub
        // Actions lewat nomor run, jadi JANGAN direset walau nama versi dimulai ulang: Android menolak
        // memasang APK dengan versionCode lebih kecil dari yang sudah terpasang. Build lokal tetap 10.
        versionCode = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull()?.let { 100 + it } ?: 10
        // Nama versi yang dilihat pengguna. GitHub Actions menentukannya lewat AMBER_VERSION_NAME (mis. 1.0.1
        // untuk rilis, 1.0.1-uji.130 untuk build uji). Build lokal memakai isi berkas VERSION dengan akhiran
        // "+dev" (mis. 1.0.0+dev): sama dengan versi dasarnya, jadi hanya rilis yang lebih baru yang ditawarkan.
        versionName = System.getenv("AMBER_VERSION_NAME")?.trim()?.takeIf { it.isNotEmpty() }
            ?: "${baseVersionName()}+dev"


        // Kunci API CurseForge untuk unduhan di layar Mod. Tidak disimpan di repo: diambil dari variabel
        // lingkungan CURSEFORGE_API_KEY (GitHub Actions Secrets) atau local.properties (curseforge.api.key).
        // Kosong = CurseForge tetap aktif, tetapi pengguna mengisi kuncinya sendiri di aplikasi.
        val curseForgeApiKey = (System.getenv("CURSEFORGE_API_KEY") ?: localProperties.getProperty("curseforge.api.key") ?: "")
            .filter { !it.isWhitespace() && it != '"' && it != '\\' }
        buildConfigField("String", "CURSEFORGE_API_KEY", "\"" + curseForgeApiKey + "\"")
        // true bila SDK Discord ikut terbangun; layar Pengaturan dan GameActivity memeriksanya.
        buildConfigField("boolean", "HAS_DISCORD_SDK", hasDiscordSdk.toString())

        // ID aplikasi Microsoft (Azure) yang dipakai untuk login akun Minecraft. Login berjalan atas nama aplikasi ini, jadi
        // pemiliknyalah yang menentukan apakah login tetap berfungsi. Bawaannya ID lama; untuk memakai aplikasi sendiri, isi
        // variabel lingkungan AMBER_MS_CLIENT_ID (GitHub Actions) atau amber.msClientId di local.properties.
        // Cara mendaftarkannya: docs/microsoft-login.md. Nilai yang bukan GUID diabaikan (kembali ke bawaan).
        val defaultMsClientId = "c36a9fb6-4f2a-41ff-90bd-ae7cc92031eb"
        val msClientId = (System.getenv("AMBER_MS_CLIENT_ID") ?: localProperties.getProperty("amber.msClientId") ?: "").trim()
            .takeIf { Regex("^[0-9a-fA-F]{8}(-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}$").matches(it) }
            ?: defaultMsClientId
        buildConfigField("String", "MS_CLIENT_ID", "\"" + msClientId + "\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }

        ndk {
            abiFilters.clear()
            abiFilters.add(if (buildArm32) "armeabi-v7a" else "arm64-v8a")
        }
    }

    if (buildArm32) {
        // Pustaka jembatan (pojavexec, exithook, dst.) untuk 32-bit dibangun dari kode C yang
        // disalin ke src/main/jni oleh scripts/build-arm32.sh. Versi NDK sama dengan proyek hulu.
        ndkVersion = "25.2.9519653"
        externalNativeBuild {
            ndkBuild {
                path = file("src/main/jni/Android.mk")
            }
        }
    }

    if (!buildArm32 && hasDiscordSdk) {
        // Build 64-bit tidak punya build native lain; CMake ini hanya untuk jembatan Discord. NDK 27 sama dengan
        // yang dipakai pembuat SDK (header SDK memakai C++20). Build 32-bit memakai ndk-build (lihat build-arm32.sh).
        ndkVersion = "27.2.12479018"
        externalNativeBuild {
            cmake {
                path = file("src/main/cpp/CMakeLists.txt")
            }
        }
    }

    signingConfigs {
        if (hasReleaseKey) {
            create("amberRelease") {
                storeFile = releaseKeystoreFile
                storeType = "pkcs12"
                storePassword = releaseKeystorePassword
                keyAlias = "amber"
                keyPassword = releaseKeystorePassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            signingConfig = if (hasReleaseKey) {
                signingConfigs.getByName("amberRelease")
            } else {
                // Hanya untuk fork dan build lokal (kunci debug bawaan Android)
                signingConfigs.getByName("debug")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
        // Dibutuhkan Android.mk untuk menautkan bytehook (build 32-bit) dan oleh jembatan Discord (header dan
        // library SDK datang sebagai paket prefab dari AAR-nya).
        prefab = buildArm32 || hasDiscordSdk
    }

    // Mesin Rust: kelas Java, resource, dan aset dari paket mesinnya. scripts/fetch-horizon-engine.sh mengisi
    // src/starling sebelum build; folder itu tidak ada di repo, dan tanpa paketnya kosong.
    sourceSets {
        getByName("main") {
            java.srcDir("src/starling/java")
            res.srcDir("src/starling/res")
            assets.srcDir("src/starling/assets")
        }
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
        jniLibs {
            useLegacyPackaging = true
            if (buildArm32) pickFirsts += listOf("**/libbytehook.so")
        }
    }
}

// ---- Pemangkasan simbol pustaka native (jaring pengaman ukuran) ----
// Beberapa pustaka bawaan repo (libspirv-cross-c-shared, libshaderconv, libc++_shared) masih membawa
// tabel simbol dan info debug: sekitar 47 MB bila terpasang di HP. AGP membuangnya di langkah
// stripReleaseDebugSymbols, tetapi hanya bila NDK ditemukan; tanpa NDK ia diam-diam mengemas apa adanya.
// Setelah langkah itu, pustaka yang masih berisi .symtab dipangkas dengan llvm-strip (cara yang sama
// seperti AGP). Pustaka yang sudah bersih tidak disentuh. Langkah ini tidak pernah menggagalkan build.
fun findLlvmStrip(): File? {
    val exe = if (System.getProperty("os.name").lowercase().contains("win")) "llvm-strip.exe" else "llvm-strip"
    val roots = mutableListOf<File>()
    for (key in listOf("ANDROID_NDK_HOME", "ANDROID_NDK_ROOT", "ANDROID_NDK_LATEST_HOME")) {
        System.getenv(key)?.takeIf { it.isNotBlank() }?.let { roots.add(File(it)) }
    }
    for (key in listOf("ANDROID_HOME", "ANDROID_SDK_ROOT")) {
        System.getenv(key)?.takeIf { it.isNotBlank() }?.let { sdk ->
            File(sdk, "ndk").listFiles()?.sortedByDescending { it.name }?.let { roots.addAll(it) }
        }
    }
    for (root in roots) {
        val hosts = File(root, "toolchains/llvm/prebuilt").listFiles() ?: continue
        for (host in hosts) {
            val tool = File(host, "bin/$exe")
            if (tool.isFile) return tool
        }
    }
    for (dir in (System.getenv("PATH") ?: "").split(File.pathSeparator)) {
        if (dir.isBlank()) continue
        val tool = File(dir, exe)
        if (tool.isFile && tool.canExecute()) return tool
    }
    return null
}

// True bila berkas ELF 64-bit little-endian punya bagian tabel simbol (.symtab, tipe SHT_SYMTAB = 2).
fun elfHasSymbols(file: File): Boolean {
    try {
        RandomAccessFile(file, "r").use { raf ->
            if (raf.length() < 64) return false
            val header = ByteArray(64)
            raf.readFully(header)
            val isElf = header[0].toInt() == 0x7F && header[1].toInt() == 'E'.code &&
                header[2].toInt() == 'L'.code && header[3].toInt() == 'F'.code
            if (!isElf || header[4].toInt() != 2 || header[5].toInt() != 1) return false
            val head = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
            val shoff = head.getLong(0x28)
            val shentsize = head.getShort(0x3A).toInt() and 0xFFFF
            val shnum = head.getShort(0x3C).toInt() and 0xFFFF
            if (shoff <= 0L || shentsize < 64 || shnum == 0) return false
            if (shoff + shentsize.toLong() * shnum > raf.length()) return false
            val entry = ByteArray(8)
            for (i in 0 until shnum) {
                raf.seek(shoff + i.toLong() * shentsize)
                raf.readFully(entry)
                // Bidang sh_name (4 byte) lalu sh_type (4 byte)
                if (ByteBuffer.wrap(entry).order(ByteOrder.LITTLE_ENDIAN).getInt(4) == 2) return true
            }
        }
    } catch (_: Throwable) {
    }
    return false
}

tasks.configureEach {
    if (name == "stripReleaseDebugSymbols") {
        doLast {
            try {
                val unstripped = outputs.files.files
                    .flatMap { root -> if (root.isDirectory) root.walkTopDown().toList() else listOf(root) }
                    .filter { it.isFile && it.name.endsWith(".so") && elfHasSymbols(it) }
                if (unstripped.isNotEmpty()) {
                    val tool = findLlvmStrip()
                    if (tool == null) {
                        logger.warn("[Amber] ${unstripped.size} pustaka native masih berisi simbol, tetapi llvm-strip tidak ditemukan (NDK belum terpasang).")
                    } else {
                        var saved = 0L
                        var done = 0
                        for (lib in unstripped) {
                            val before = lib.length()
                            val proc = ProcessBuilder(tool.absolutePath, "--strip-unneeded", lib.absolutePath)
                                .redirectErrorStream(true)
                                .start()
                            proc.inputStream.readBytes()
                            if (proc.waitFor() == 0) {
                                saved += before - lib.length()
                                done++
                            }
                        }
                        logger.lifecycle("[Amber] Simbol dipangkas dari $done dari ${unstripped.size} pustaka native, hemat ${saved / 1024 / 1024} MB.")
                    }
                }
            } catch (e: Throwable) {
                logger.warn("[Amber] Pemangkasan simbol dilewati: ${e.message}")
            }
        }
    }
}

// ---- Mesin Rust: dipasang otomatis sebelum build ----
// scripts/fetch-horizon-engine.sh mengambil mesin yang sudah dikompilasi dari Release repo ini dan menaruhnya di
// jniLibs dan src/starling (cara kerjanya ada di docs/rust-engine.md). Tanpa konfigurasi, tanpa Release-nya, atau tanpa
// jaringan, skrip itu hanya memberi tahu alasannya, dan build berjalan seperti biasa tanpa mesin Rust. Dilewati di
// build 32-bit (scripts/build-arm32.sh memasang mesin 32-bit sendiri), di Windows (butuh bash), dan bila
// HORIZON_ENGINE=off.
val fetchHorizonEngine by tasks.registering(Exec::class) {
    group = "amber"
    description = "Memasang mesin Rust dari Release repo ini bila tersedia"
    workingDir = rootDir
    commandLine("bash", "scripts/fetch-horizon-engine.sh")
    isIgnoreExitValue = true
    outputs.upToDateWhen { false }
    enabled = !buildArm32 &&
        !System.getProperty("os.name").lowercase().contains("win") &&
        File(rootDir, "scripts/fetch-horizon-engine.sh").isFile
}

tasks.matching { it.name == "preBuild" }.configureEach { dependsOn(fetchHorizonEngine) }

// ---- Renderer LTW: dibangun sekali, lalu disimpan di repo ----
// jniLibs/arm64-v8a/libltw.so kini ikut tersimpan di repo seperti pustaka renderer lain. scripts/build-ltw.sh hanya
// bekerja bila berkas itu belum ada atau commit LTW yang dipatok berganti: ia mengambil sumber LTW (LGPL-3.0) dari
// GitHub, membangunnya dengan NDK, lalu mencatat hasilnya di git supaya ikut tersimpan (cara kerjanya ada di
// docs/ltw-renderer.md). Bila ada langkah yang gagal (tanpa jaringan, NDK tidak ada, kompilasi gagal), skrip hanya
// memberi tahu alasannya dan build berjalan seperti biasa. Dilewati di build 32-bit, di Windows (butuh bash), dan
// bila LTW=off.
val buildLtw by tasks.registering(Exec::class) {
    group = "amber"
    description = "Membangun renderer LTW (libltw.so) bila bisa"
    workingDir = rootDir
    commandLine("bash", "scripts/build-ltw.sh")
    isIgnoreExitValue = true
    outputs.upToDateWhen { false }
    enabled = !buildArm32 &&
        !System.getProperty("os.name").lowercase().contains("win") &&
        File(rootDir, "scripts/build-ltw.sh").isFile
}

tasks.matching { it.name == "preBuild" }.configureEach { dependsOn(buildLtw) }

// ---- Penjaga performa: build gagal bila pengaturan performa berubah tanpa disengaja ----
// scripts/perf-guard.py membandingkan nilai-nilai yang memengaruhi FPS (flag JVM, pengaturan bawaan, konfigurasi
// renderer) dengan perf/contract.txt. Beda dari kontrak berarti build GAGAL, jadi sebuah patch tidak bisa
// menurunkan performa diam-diam; perubahan yang disengaja harus memperbarui kontraknya di patch yang sama
// (cara kerjanya ada di docs/penjaga-performa.md). Dilewati bila python3 tidak ada.
val hasPython3 = try {
    ProcessBuilder("python3", "--version").redirectErrorStream(true).start().waitFor() == 0
} catch (e: Exception) {
    false
}

val verifyPerfContract by tasks.registering(Exec::class) {
    group = "amber"
    description = "Memeriksa pengaturan performa terhadap perf/contract.txt"
    workingDir = rootDir
    commandLine("python3", "scripts/perf-guard.py")
    outputs.upToDateWhen { false }
    enabled = hasPython3 &&
        File(rootDir, "scripts/perf-guard.py").isFile &&
        File(rootDir, "perf/contract.txt").isFile
}

tasks.matching { it.name == "preBuild" }.configureEach { dependsOn(verifyPerfContract) }

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation("androidx.compose.material:material-icons-extended")
    implementation(libs.gson)
    implementation(libs.okhttp)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.commons.compress)
    implementation(libs.xz)
    implementation(libs.bytehook)
    // SDK Discord (opsional, hanya ada di build dengan SDK_TOKEN). Membawa kelas Java, library native, dan paket prefab.
    if (hasDiscordSdk) implementation(files("libs/discord_partner_sdk.aar"))
    // Klien proxy resmi mod TouchController (LGPL-3.0). Dipanggil lewat refleksi, lihat TouchControllerBridge.
    implementation(libs.proxy.client.android)
    implementation("androidx.webkit:webkit:1.12.1")
    // Memasang profil dasar (baseline profile) milik aplikasi dan pustaka AndroidX saat pertama dibuka,
    // termasuk APK yang dipasang di luar Play Store, supaya launcher lebih cepat terbuka di HP lemah.
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")

    debugImplementation(libs.androidx.ui.tooling)
}
