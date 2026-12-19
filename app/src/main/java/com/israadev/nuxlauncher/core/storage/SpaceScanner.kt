package com.israadev.nuxlauncher.core.storage

import android.content.Context
import com.israadev.nuxlauncher.core.crash.LauncherLog
import com.israadev.nuxlauncher.core.horizon.StarlingEngine
import com.israadev.nuxlauncher.core.instance.InstanceManager
import java.io.File

/**
 * Jembatan Android untuk [SpaceCleaner]: mengumpulkan folder milik aplikasi, daftar instance, dan apakah game sedang
 * berjalan. Semua aturannya ada di [SpaceCleaner]. Panggil dari thread latar (membaca dan menghapus banyak berkas).
 */
object SpaceScanner {
    private const val TAG = "KelolaRuang"

    /** Keadaan terbaru; dibuat ulang tiap pindai dan tiap hapus supaya status "sibuk" tidak basi. */
    private fun env(context: Context): SpaceCleaner.Env {
        val app = context.applicationContext ?: context
        // Instance Rust tidak memakai versions/ dan assets/ milik Amber (mesin menyimpan berkasnya sendiri)
        val versions = InstanceManager.instances.value
            .filter { !StarlingEngine.isEngine(it.loader) }
            .map { it.mcVersion.trim() }
            .filter { it.isNotEmpty() }
            .toSet()
        return SpaceCleaner.Env(
            rustHome = StarlingEngine.engineHome(app),
            oldHorizon = File(app.filesDir, "horizon"),
            dataRoot = DataLocation.root(app),
            filesDir = app.filesDir,
            cacheDirs = listOfNotNull(app.cacheDir, app.externalCacheDir),
            javaMcVersions = versions,
            busy = InstanceManager.isBusy(app) || StarlingEngine.isProcessAlive(app)
        )
    }

    fun scan(context: Context): SpaceCleaner.Report? =
        try {
            SpaceCleaner.scan(env(context))
        } catch (e: Exception) {
            LauncherLog.w(TAG, "Pemindaian ruang gagal: ${e.message}", e)
            null
        }

    fun delete(context: Context, item: SpaceCleaner.Item): SpaceCleaner.Outcome {
        val outcome = try {
            SpaceCleaner.delete(item, env(context))
        } catch (e: Exception) {
            LauncherLog.w(TAG, "Penghapusan ${item.id} gagal: ${e.message}", e)
            SpaceCleaner.Outcome(0L, item.paths.size, false)
        }
        LauncherLog.event(
            TAG,
            "Hapus ${item.id}: bebas ${StorageMigration.formatSize(outcome.freedBytes)}, gagal=${outcome.failedPaths}, ditolak=${outcome.refused}"
        )
        return outcome
    }
}
