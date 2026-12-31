package com.israadev.nuxlauncher.core.mods

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.google.gson.Gson
import com.israadev.nuxlauncher.core.crash.LauncherLog
import com.israadev.nuxlauncher.core.models.Instance
import com.israadev.nuxlauncher.core.models.ModrinthVersion
import com.israadev.nuxlauncher.core.models.ModrinthVersionFile
import com.israadev.nuxlauncher.core.renderer.NuxRendererRegistry
import com.israadev.nuxlauncher.core.settings.SettingsManager
import com.israadev.nuxlauncher.ui.i18n.Toast
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import okhttp3.HttpUrl.Companion.toHttpUrl

/** Menjalankan [OptimizationPack] dari proses launcher, sebelum game dibuka (dipanggil di thread latar). */
object OptimizationPackLauncher {

    private const val MAX_FILE_BYTES = 64L * 1024L * 1024L

    private object ModrinthCatalog : OptimizationPack.Catalog {
        private val client by lazy {
            NuxModManager.httpClient.newBuilder().callTimeout(20, TimeUnit.SECONDS).build()
        }

        override fun versions(project: String, mcVersion: String, loader: String): List<ModrinthVersion> {
            val url = "${NuxModManager.MODRINTH_API_BASE}/project/$project/version".toHttpUrl().newBuilder()
                .addQueryParameter("loaders", "[\"$loader\"]")
                .addQueryParameter("game_versions", "[\"$mcVersion\"]")
                .build()
            val request = okhttp3.Request.Builder()
                .url(url)
                .header("User-Agent", NuxModManager.USER_AGENT)
                .build()
            client.newCall(request).execute().use { response ->
                if (response.code == 404) return emptyList()
                if (!response.isSuccessful) throw IOException("Modrinth HTTP ${response.code}")
                val body = response.body?.string() ?: throw IOException("Jawaban Modrinth kosong")
                return Gson().fromJson(body, Array<ModrinthVersion>::class.java)?.toList().orEmpty()
            }
        }

        override fun download(file: ModrinthVersionFile, dest: File) {
            NuxModManager.downloadFile(file.url, dest, maxBytes = MAX_FILE_BYTES, expectedBytes = file.size)
            NuxModManager.verifyHashes(dest, file.hashes)
        }
    }

    /** Mengembalikan baris catatan untuk log game. Kegagalan apa pun tidak boleh menggagalkan peluncuran. */
    fun prepare(context: Context, instance: Instance, gameDir: File): ArrayList<String> {
        val app = context.applicationContext
        val lines = try {
            val settings = SettingsManager.settings.value
            val renderer = NuxRendererRegistry.resolveRenderer(
                selectedId = instance.overrideRenderer?.takeIf { it.isNotBlank() } ?: settings.selectedRenderer,
                mcVersion = instance.mcVersion,
                nativeLibDir = File(app.applicationInfo.nativeLibraryDir),
                context = app
            )
            val request = OptimizationPack.Request(
                gameDir = gameDir,
                mcVersion = instance.mcVersion,
                loader = instance.loader,
                loaderVersion = instance.loaderVersion,
                rendererId = renderer.id,
                enabled = settings.autoOptimizationMods
            )
            OptimizationPack.sync(request, ModrinthCatalog) {
                Handler(Looper.getMainLooper()).post {
                    Toast.makeText(app, "Mengunduh mod optimasi (sekali saja)...", Toast.LENGTH_LONG).show()
                }
            }
        } catch (t: Throwable) {
            if (t is VirtualMachineError) throw t
            listOf("Paket mod optimasi dilewati: ${t.message}")
        }
        lines.forEach { LauncherLog.event("Optimasi", it) }
        return ArrayList(lines)
    }
}
