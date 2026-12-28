package com.israadev.nuxlauncher

import android.app.Activity
import android.app.Application
import android.os.Bundle
import android.util.Log
import com.israadev.nuxlauncher.core.crash.CrashManager
import com.israadev.nuxlauncher.core.crash.LauncherLog
import com.israadev.nuxlauncher.ui.activities.ErrorActivity
import com.israadev.nuxlauncher.ui.i18n.Tr

class NuxApplication : Application() {

    override fun onCreate() {
        super.onCreate()

        // Buku harian kejadian launcher (tiap proses): masalah di luar game tercatat di sini.
        try {
            LauncherLog.init(this)
            registerLifecycleLogging()
        } catch (_: Throwable) {
        }

        // Build uji saja: bila layar launcher macet, jejak thread utama dicatat ke buku harian supaya penyebabnya terlihat.
        if (BuildConfig.VERSION_NAME.contains("-uji") && isLauncherProcess()) {
            try {
                com.israadev.nuxlauncher.core.crash.MainThreadWatchdog.start()
            } catch (_: Throwable) {
            }
        }

        // Bahasa tampilan (Indonesia / English). Dipanggil di tiap proses, termasuk proses game. Proses mesin Rust
        // (:horizon) tidak menampilkan layar launcher, jadi kamusnya tidak perlu dimuat di sana.
        if (!isEngineProcess()) {
            try {
                Tr.init(this)
            } catch (_: Throwable) {
            }
        }

        // Amber Lyrics: selama game Rust berjalan, proses mesinnya mendengarkan siaran pemutar musik (tanpa izin apa pun).
        if (isRustProcess()) {
            try {
                com.israadev.nuxlauncher.core.horizon.NowPlayingBridge.start(this)
            } catch (_: Throwable) {
            }
        }

        // Renderer yang pustakanya dibangun saat build (LTW) disembunyikan bila tidak ada di APK ini.
        try {
            com.israadev.nuxlauncher.core.renderer.NuxRendererRegistry.detectBundledRenderers(
                java.io.File(applicationInfo.nativeLibraryDir)
            )
        } catch (_: Throwable) {
        }

        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                LauncherLog.crash(thread, throwable)
            } catch (_: Throwable) {
            }
            try {
                Log.e("NuxApplication", "Uncaught exception on thread ${thread.name}", throwable)
                // Catat ke sistem crash manager
                CrashManager.recordLauncherCrash(this, throwable)
                // Tampilkan ErrorActivity mandiri
                ErrorActivity.showLauncherCrash(this, throwable)
            } catch (e: Exception) {
                Log.e("NuxApplication", "Failed to dispatch crash activity", e)
                defaultHandler?.uncaughtException(thread, throwable)
            }

            // Hentikan proses yang mengalami crash agar tidak memicu ANR / loop
            android.os.Process.killProcess(android.os.Process.myPid())
            System.exit(10)
        }
    }

    /** True di proses :horizon (mesin Rust). Mesin itu butuh Android 9 ke atas, jadi di bawahnya selalu false. */
    private fun isEngineProcess(): Boolean = try {
        android.os.Build.VERSION.SDK_INT >= 28 && Application.getProcessName()?.endsWith(":horizon") == true
    } catch (_: Throwable) {
        false
    }

    /** Mencatat layar yang dibuka dan ditutup (tanpa logcat; hanya ke buku harian launcher). */
    private fun registerLifecycleLogging() {
        registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
                LauncherLog.event(
                    "Layar",
                    activity.javaClass.simpleName + " dibuka" + (if (savedInstanceState != null) " (dipulihkan)" else "")
                )
            }

            override fun onActivityDestroyed(activity: Activity) {
                LauncherLog.event(
                    "Layar",
                    activity.javaClass.simpleName + " ditutup" + (if (activity.isFinishing) "" else " (dibuat ulang oleh sistem)")
                )
            }

            override fun onActivityStarted(activity: Activity) {}
            override fun onActivityResumed(activity: Activity) {}
            override fun onActivityPaused(activity: Activity) {}
            override fun onActivityStopped(activity: Activity) {}
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
        })
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        // 10 = RAM mulai sempit, 15 = kritis, 20 = layar launcher tidak terlihat (mis. game berjalan di proses lain),
        // 40 ke atas = proses ini berada di latar dan bisa dimatikan Android.
        if (level == 10 || level == 15 || level == 20 || level >= 40) {
            LauncherLog.event("Memori", "Android meminta aplikasi melepas memori (tingkat $level)")
        }
        // Cache gambar launcher (sampai 32 MB) tidak perlu tertahan selagi game butuh RAM. Hanya di proses launcher:
        // proses game, Forge, dan mesin tidak memakai cache itu, jadi kelasnya tidak perlu dimuat di sana.
        if (isLauncherProcess()) {
            try {
                com.israadev.nuxlauncher.ui.components.trimImageMemory(level)
            } catch (_: Throwable) {
            }
        }
    }

    /** True di proses :rust (activity mesin Rust di manifest). Mesin itu butuh Android 9 ke atas. */
    private fun isRustProcess(): Boolean = try {
        android.os.Build.VERSION.SDK_INT >= 28 && Application.getProcessName()?.endsWith(":rust") == true
    } catch (_: Throwable) {
        false
    }

    /** True di proses utama (layar launcher). Di bawah Android 9 nama proses tidak tersedia: dianggap benar (aman, hanya tak berefek di proses lain). */
    private fun isLauncherProcess(): Boolean = try {
        android.os.Build.VERSION.SDK_INT < 28 || Application.getProcessName() == packageName
    } catch (_: Throwable) {
        true
    }
}
