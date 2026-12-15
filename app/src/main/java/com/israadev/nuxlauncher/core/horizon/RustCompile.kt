package com.israadev.nuxlauncher.core.horizon

import android.content.Context
import com.israadev.nuxlauncher.core.crash.LauncherLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.io.IOException
import java.util.concurrent.CancellationException

/**
 * Compile mod native Rust lewat layanan GitHub (compile-service/README.md): mod `.hnmod` yang diimpor pemain dikirim ke
 * gateway, GitHub Actions membangun mesin Amber yang sama + mod itu, dan pustakanya dipasang di `native/` (dipilih lewat
 * `native/current`) supaya game memuatnya menggantikan pustaka bawaan APK. Tanpa alamat layanan di
 * `assets/compile-service.txt` fitur ini tidak tampil.
 *
 * Pekerjaan berjalan di cakupan proses, bukan di layar: pemain boleh pindah layar. Mengulang Compile untuk mod yang sama
 * menyambung ke pekerjaan yang sama di server (id-nya hash isi mod), jadi tidak ada yang perlu disimpan.
 */
internal object RustCompile {
    /** Nama pustaka di folder build; dibaca NativeMods.java milik mesin. */
    const val LIBRARY = "libhorizon_android.so"

    /** Penanda build milik layanan ini (isinya id pekerjaan): build lain di native/ adalah sisa mesin lama dan dibuang. */
    const val MARKER = "amber-compile"

    /** Berkas di `native/` yang memberi tahu game alamat layanan dan id mesin APK ini (lihat [syncServiceFile]). */
    private const val SERVICE_FILE = "amber-compile.txt"

    private const val SERVICE_ASSET = "compile-service.txt"
    private const val ENGINE_ASSET = "rust-engine-id.txt"
    private const val TAG = "RustCompile"

    sealed interface State {
        object Idle : State
        class Working(val step: RustCompileClient.Step) : State
        class Done(val mods: List<String>) : State
        class Failed(val message: String) : State
    }

    class Active(val job: String, val mods: List<String>)

    private val _state = MutableStateFlow<State>(State.Idle)
    val state: StateFlow<State> = _state

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var running: Job? = null

    @Volatile
    private var cancelRequested = false

    /** Alamat gateway dari aset, atau null bila belum diisi (fitur mati). Hanya https. */
    fun serviceUrl(context: Context): String? = try {
        context.applicationContext.assets.open(SERVICE_ASSET).use { it.readBytes().toString(Charsets.UTF_8) }
            .lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() && !it.startsWith("#") }
            ?.takeIf { it.startsWith("https://") && it.length < 300 && ' ' !in it }
            ?.trimEnd('/')
    } catch (_: IOException) {
        null
    }

    /** Id mesin di APK ini (assets/rust-engine-id.txt, ditulis scripts/fetch-horizon-engine.sh), null bila tidak ada. */
    fun engineId(context: Context): String? = try {
        context.applicationContext.assets.open(ENGINE_ASSET).use { it.readBytes().toString(Charsets.UTF_8) }.trim()
            .takeIf { Regex("[0-9a-f]{12}-[a-z0-9]{1,20}-[0-9a-f]{8}").matches(it) }
    } catch (_: IOException) {
        null
    }

    fun available(context: Context): Boolean = serviceUrl(context) != null && engineId(context) != null

    private fun nativeDir(context: Context): File = File(StarlingEngine.engineHome(context), "native")

    private fun versionName(context: Context): String? = try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
    } catch (_: Exception) {
        null
    }

    private fun stamp(context: Context): String? = try {
        context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime.toString()
    } catch (_: Exception) {
        null
    }

    private fun read(file: File): String? = try {
        file.readText().trim().ifEmpty { null }
    } catch (_: Exception) {
        null
    }

    /** Mod `.hnmod` yang diimpor pemain (semuanya ikut dikirim: tiap compile membangun mesin dari awal). */
    fun nativeFiles(home: File): List<File> =
        (File(HorizonContent.gameHome(home), HorizonMods.NATIVE_FOLDER).listFiles() ?: emptyArray())
            .filter { it.isFile && !it.name.startsWith(".") && it.name.endsWith(HorizonMods.NATIVE_EXTENSION) }
            .sortedBy { it.name }

    /**
     * Build layanan yang sedang dipilih (`native/current`), dibaca dari berkas saja. null bila tidak ada, bukan milik
     * layanan ini, atau rusak. Kecocokan dengan APK ini diurus [reconcile].
     */
    fun active(home: File): Active? {
        val dir = File(home, "native")
        val key = read(File(dir, "current")) ?: return null
        if (key.contains('/') || key.startsWith(".")) return null
        val build = File(dir, key)
        val job = read(File(build, MARKER)) ?: return null
        if (!File(build, LIBRARY).isFile) return null
        val mods = try {
            val array = org.json.JSONObject(File(build, "build.json").readText()).optJSONArray("mods") ?: return null
            (0 until array.length()).mapNotNull { array.optJSONObject(it)?.optString("id")?.takeIf { id -> id.isNotEmpty() } }
        } catch (_: Exception) {
            return null
        }
        return Active(job, mods)
    }

    fun activeMods(home: File): Set<String> = active(home)?.mods?.toSet() ?: emptySet()

    /**
     * Menyamakan native/ dengan kenyataan, dipanggil sebelum game dibuka dan sebelum daftar mod dibuat. Pilihan dari
     * mesin sebelumnya (bukan milik layanan ini) dilepas seperti dulu, supaya yang jalan pustaka bawaan APK. Build
     * layanan yang dibuat untuk APK lain (versi, pemasangan, atau mesin berbeda) tidak akan dimuat game, jadi dibuang
     * sekalian: pemain tinggal compile lagi.
     */
    fun reconcile(context: Context) {
        syncServiceFile(context)
        try {
            val dir = nativeDir(context)
            val key = read(File(dir, "current")) ?: return
            val build = File(dir, key)
            val ours = !key.contains('/') && !key.startsWith(".") && File(build, MARKER).isFile
            val valid = ours && File(build, LIBRARY).isFile &&
                read(File(build, "for")) == versionName(context) &&
                read(File(build, "apk")) == stamp(context) &&
                read(File(build, "engine")) == engineId(context)
            if (valid) return
            File(dir, "current").delete()
            if (ours) build.deleteRecursively()
        } catch (e: Exception) {
            LauncherLog.w(TAG, "Merapikan native/ gagal: ${e.message}", e)
        }
    }

    /**
     * Memberi tahu game (mesin Rust) di mana layanan Compile Amber berada dan mesin APK ini yang mana, lewat
     * `native/amber-compile.txt` (baris 1: alamat https, baris 2: id mesin). Dengan berkas itu tombol Compile di dalam
     * game (katalog dan layar Mod) hidup dan membangun lewat layanan yang sama; tanpa layanan (alamatnya belum diisi)
     * berkasnya dihapus dan tombol itu tetap mati. Dibaca game setiap kali ia perlu, jadi cukup ditulis sebelum game dibuka.
     */
    private fun syncServiceFile(context: Context) {
        try {
            val file = File(nativeDir(context), SERVICE_FILE)
            val url = serviceUrl(context)
            val engine = engineId(context)
            if (url == null || engine == null) {
                file.delete()
                return
            }
            val text = "$url\n$engine\n"
            if (file.isFile && file.readText() == text) return
            file.parentFile?.mkdirs()
            val temp = File(file.parentFile, "$SERVICE_FILE.part")
            temp.writeText(text)
            if (!temp.renameTo(file)) {
                file.writeText(text)
                temp.delete()
            }
        } catch (e: Exception) {
            LauncherLog.w(TAG, "Menulis $SERVICE_FILE gagal: ${e.message}", e)
        }
    }

    /** Kembali ke pustaka bawaan APK: build hasil compile dibuang. */
    fun clear(context: Context) {
        try {
            val dir = nativeDir(context)
            val key = read(File(dir, "current"))
            File(dir, "current").delete()
            dir.listFiles()?.forEach {
                if (it.isDirectory && (it.name.startsWith(RustCompileClient.KEY_PREFIX) || it.name.startsWith(RustCompileClient.IN_GAME_PREFIX))) {
                    it.deleteRecursively()
                }
            }
            if (key != null) LauncherLog.i(TAG, "Pustaka hasil compile dibuang ($key)")
        } catch (e: Exception) {
            LauncherLog.w(TAG, "Membuang pustaka hasil compile gagal: ${e.message}", e)
        }
    }

    /** Mulai compile semua mod `.hnmod` yang diimpor. Tidak berbuat apa-apa bila sudah berjalan. */
    @Synchronized
    fun start(context: Context) {
        if (_state.value is State.Working) return
        val app = context.applicationContext
        val url = serviceUrl(app)
        val engine = engineId(app)
        val version = versionName(app)
        val stampValue = stamp(app)
        if (url == null || engine == null || version == null || stampValue == null) {
            _state.value = State.Failed("Layanan compile belum diaktifkan di aplikasi ini.")
            return
        }
        val home = StarlingEngine.engineHome(app)
        val files = nativeFiles(home)
        cancelRequested = false
        _state.value = State.Working(RustCompileClient.Step.Upload)
        running = scope.launch {
            val client = RustCompileClient(url, engine, nativeDir(app), version, stampValue)
            _state.value = try {
                val built = client.run(files, { step -> _state.value = State.Working(step) }, { cancelRequested })
                StarlingEngine.compiledNativeModsChanged()
                LauncherLog.i(TAG, "Compile selesai: job ${built.job}, mod: ${built.mods.joinToString(",")}")
                State.Done(built.mods)
            } catch (_: CancellationException) {
                State.Idle
            } catch (e: RustCompileClient.Failure) {
                LauncherLog.w(TAG, "Compile gagal: ${e.message}", e)
                State.Failed(e.message ?: "Compile gagal.")
            } catch (e: Exception) {
                LauncherLog.w(TAG, "Compile gagal: ${e.message}", e)
                State.Failed("Compile gagal: ${e.message ?: e.javaClass.simpleName}")
            }
        }
    }

    /** Berhenti menunggu. Pekerjaan di server jalan terus; mengulang Compile menyambung ke yang sama. */
    fun cancel() {
        cancelRequested = true
    }

    /** Menutup kartu hasil (Selesai atau Gagal) setelah pemain membacanya. */
    fun dismiss() {
        if (_state.value is State.Done || _state.value is State.Failed) _state.value = State.Idle
    }
}
