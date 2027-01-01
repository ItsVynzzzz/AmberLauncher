package com.israadev.nuxlauncher

import android.content.Context
import com.israadev.nuxlauncher.core.crash.CrashManager
import com.israadev.nuxlauncher.core.crash.GameLogArchive
import com.israadev.nuxlauncher.core.renderer.NuxRendererRegistry
import com.israadev.nuxlauncher.discord.DiscordOptions
import com.israadev.nuxlauncher.discord.DiscordPresence
import com.israadev.nuxlauncher.ui.activities.ErrorActivity
import com.israadev.nuxlauncher.ui.components.GameLoadingOverlay
import com.israadev.nuxlauncher.ui.dialogs.ExitConfirmDialog
import com.israadev.nuxlauncher.ui.dialogs.GameConsolePanel
import com.israadev.nuxlauncher.ui.dialogs.GameLayoutChoice
import com.israadev.nuxlauncher.ui.dialogs.GameMenuSheet
import com.israadev.nuxlauncher.core.streamer.StreamerLogic
import com.israadev.nuxlauncher.ui.streamer.StreamerEditorLayer
import com.israadev.nuxlauncher.ui.streamer.StreamerLayer
import com.israadev.nuxlauncher.ui.streamer.StreamerSidePanel
import com.israadev.nuxlauncher.ui.i18n.Tr
import com.israadev.nuxlauncher.ui.screens.CustomGuiEditorScreen
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import android.content.Intent
import android.os.Build
import android.Manifest
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.israadev.nuxlauncher.core.record.RecordService
import com.israadev.nuxlauncher.core.record.ScreenRecorder
import android.system.Os
import android.graphics.SurfaceTexture
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.HapticFeedbackConstants
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import com.israadev.nuxlauncher.ui.i18n.Toast
import androidx.activity.ComponentActivity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import com.israadev.nuxlauncher.ui.components.clickable
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.israadev.nuxlauncher.ui.i18n.Text
import androidx.compose.runtime.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.israadev.nuxlauncher.core.controls.ControlLayoutManager
import com.israadev.nuxlauncher.core.controls.ControlPresetManager
import com.israadev.nuxlauncher.core.renderer.GlErrorPolicy
import com.israadev.nuxlauncher.core.renderer.MobileGluesConfig
import com.israadev.nuxlauncher.core.renderer.ElfDeps
import com.israadev.nuxlauncher.core.controls.DexClassScanner
import com.israadev.nuxlauncher.core.controls.GyroLook
import com.israadev.nuxlauncher.core.controls.LookTuning
import com.israadev.nuxlauncher.core.controls.GuiScaleReader
import com.israadev.nuxlauncher.core.controls.TouchControllerBridge
import com.israadev.nuxlauncher.core.controls.TouchControllerSupport
import com.israadev.nuxlauncher.core.controls.TouchSink
import com.israadev.nuxlauncher.core.controls.HotbarGeometry
import com.israadev.nuxlauncher.core.controls.models.CustomControlButton
import com.israadev.nuxlauncher.core.game.MCOptions
import com.israadev.nuxlauncher.core.controls.GamepadRouter
import com.israadev.nuxlauncher.core.controls.PhysicalMacroStore
import com.israadev.nuxlauncher.core.settings.CustomResolution
import com.israadev.nuxlauncher.core.settings.SettingsManager
import com.israadev.nuxlauncher.ui.components.GamepadFocusProvider
import com.israadev.nuxlauncher.core.game.input.EfficientAndroidLWJGLKeycode
import com.israadev.nuxlauncher.core.game.input.HidableInputLayout
import com.israadev.nuxlauncher.core.game.input.TypingMirror
import com.israadev.nuxlauncher.core.game.input.TypingPreviewBar
import com.israadev.nuxlauncher.core.game.input.TouchCharInput
import com.israadev.nuxlauncher.ui.components.NuxBadge
import com.israadev.nuxlauncher.ui.components.NuxButton
import com.israadev.nuxlauncher.ui.components.NuxCard
import com.israadev.nuxlauncher.core.device.DeviceProfiles
import com.israadev.nuxlauncher.core.device.PhysicalMouseChecker
import com.israadev.nuxlauncher.core.mods.OptimizationPack
import com.israadev.nuxlauncher.core.perf.GamePerfMonitor
import com.israadev.nuxlauncher.core.runtime.JnaNatives
import com.israadev.nuxlauncher.ui.control.GameControlsLayer
import com.israadev.nuxlauncher.ui.control.LauncherMouse
import com.israadev.nuxlauncher.ui.control.MenuMouse
import com.israadev.nuxlauncher.ui.control.MouseControlMode
import com.israadev.nuxlauncher.ui.control.MouseDiag
import com.israadev.nuxlauncher.ui.control.PhysicalMacroTriggers
import com.israadev.nuxlauncher.ui.control.PointerStyle
import com.israadev.nuxlauncher.ui.control.SwitchableMouseLayout
import com.israadev.nuxlauncher.ui.control.TouchDiag
import com.israadev.nuxlauncher.ui.control.drawPointer
import com.israadev.nuxlauncher.ui.theme.NuxColors
import com.israadev.nuxlauncher.ui.theme.NuxSizes
import com.movtery.inputmap.keycodes.LwjglGlfwKeycode
import com.movtery.zalithlauncher.bridge.CURSOR_DISABLED
import com.movtery.zalithlauncher.bridge.CURSOR_ENABLED
import com.movtery.zalithlauncher.bridge.LoggerBridge
import com.movtery.zalithlauncher.bridge.ZLBridge
import com.movtery.zalithlauncher.bridge.ZLBridgeStates
import com.movtery.zalithlauncher.bridge.ZLNativeInvoker
import com.oracle.dalvik.VMLauncher
import com.movtery.zalithlauncher.game.sdl.SdlBridge
import org.libsdl.app.SDLActivity
import org.libsdl.app.SDLSurface
import org.lwjgl.glfw.CallbackBridge
import java.io.File
import kotlin.concurrent.thread
import kotlin.math.roundToInt

class GameActivity : ComponentActivity(), SurfaceHolder.Callback {

    companion object {
        const val EXTRA_INSTANCE_NAME = "extra_instance_name"
        const val EXTRA_MC_VERSION = "extra_mc_version"
        const val EXTRA_USERNAME = "extra_username"
        const val EXTRA_UUID = "extra_uuid"
        const val EXTRA_GAME_DIR = "extra_game_dir"
        const val EXTRA_OPTIMIZATION_NOTES = "extra_optimization_notes"
        const val EXTRA_ASSETS_DIR = "extra_assets_dir"
        const val EXTRA_ASSET_INDEX = "extra_asset_index"
        const val EXTRA_MAIN_CLASS = "extra_main_class"
        const val EXTRA_CLASSPATH = "extra_classpath"
        const val EXTRA_RUNTIME_NAME = "extra_runtime_name"
        const val EXTRA_RUNTIME_HOME = "extra_runtime_home"
        const val EXTRA_LWJGL_NATIVES_DIR = "extra_lwjgl_natives_dir"
        const val EXTRA_ACCESS_TOKEN = "extra_access_token"
        const val EXTRA_USER_TYPE = "extra_user_type"
        const val EXTRA_AUTHLIB_INJECTOR_PATH = "extra_authlib_injector_path"
        const val EXTRA_AUTHLIB_URL = "extra_authlib_url"
        const val EXTRA_USE_WRAPPER = "extra_use_wrapper"
        const val EXTRA_LOADER = "extra_loader"
        const val EXTRA_LOADER_VERSION = "extra_loader_version"
        const val EXTRA_INSTALLED_MODS = "extra_installed_mods"
        const val EXTRA_EXTRA_JVM_ARGS = "extra_extra_jvm_args"
        // Penimpa pengaturan khusus instance (tidak ada = ikuti global)
        const val EXTRA_OVERRIDE_RAM_MB = "extra_override_ram_mb"
        const val EXTRA_OVERRIDE_RENDERER = "extra_override_renderer"
        const val EXTRA_OVERRIDE_RESOLUTION = "extra_override_resolution"
        const val EXTRA_OVERRIDE_JVM_ARGS = "extra_override_jvm_args"
        const val EXTRA_CONTROL_PRESET_ID = "extra_control_preset_id"
        const val EXTRA_EXTRA_GAME_ARGS = "extra_extra_game_args"

        // Setelah sesi ketik layar berakhir, tombol sisa dari keyboard layar yang datang dalam rentang ini
        // tidak dianggap keyboard fisik (tidak menyembunyikan kontrol).
        private const val SOFT_KEY_GRACE_MS = 1500L

        /** Penyesuaian resolusi saat HP panas (lihat thermalEvaluate): jeda pertama, selang cek, dan jarak antar perubahan. */
        private const val THERMAL_FIRST_MS = 20_000L
        private const val THERMAL_POLL_MS = 15_000L
        private const val THERMAL_LOWER_GAP_MS = 30_000L
        private const val THERMAL_RAISE_GAP_MS = 90_000L
    }

    private val liveLogs = mutableStateListOf<String>()
    private var isGameStarted = false
    private var surfaceHolderRef: SurfaceHolder? = null

    // Minecraft 26.x: permukaan game berupa TextureView (lihat shouldUseTextureView)
    private var useTextureView = false
    private var gameTextureView: TextureView? = null

    // Ukuran buffer TextureView yang seharusnya (resolusi game, mis. 80% layar). 0 = belum ada permukaan.
    // TextureView bisa mengembalikan ukuran buffer ke ukuran View tanpa memberi tahu; nilai ini dipasang ulang.
    private var textureBufferW = 0
    private var textureBufferH = 0
    private var textureUpdateCount = 0
    // Tampilan Compose penuh layar. Dipakai MenuMouse untuk mengubah koordinat jendela ke koordinat game.
    private var gameComposeView: View? = null
    private var gameTextureSurface: android.view.Surface? = null
    private val isControlVisibleState = mutableStateOf(true)
    private val isGameRenderingState = mutableStateOf(false)

    // Mod TouchController: terisi hanya bila modnya terpasang, pengaturannya aktif, dan klien proxy
    // berhasil jalan. Selama null, kontrol bawaan launcher dipakai seperti biasa.
    private val touchSinkState = mutableStateOf<TouchSink?>(null)
    @Volatile private var touchBridge: TouchControllerBridge? = null

    private var isManualExit = false
    /** True setelah game sampai ke menu: paket mod optimasi (bila ada) terbukti bisa dipakai. */
    @Volatile private var optimizationVerified = false
    private var sessionStartTime = System.currentTimeMillis()
    private var gameLogArchived = false

    // ---- Rekam layar bawaan -------------------------------------------------------------
    // Alurnya: (izin mikrofon/notifikasi bila perlu) -> dialog izin tangkap layar sistem ->
    // RecordService (foreground) -> ScreenRecorder (encoder perangkat keras). Peluncur hasil
    // harus didaftarkan sebelum Activity mulai, jadi dibuat sebagai properti.
    private var askedRecordPermissions = false

    private val projectionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        if (result.resultCode == android.app.Activity.RESULT_OK && data != null) {
            val (w, h, dpi) = screenForRecording()
            RecordService.start(this, result.resultCode, data, w, h, dpi)
        } else {
            com.israadev.nuxlauncher.ui.i18n.Toast.makeText(
                this, "Izin merekam layar tidak diberikan", com.israadev.nuxlauncher.ui.i18n.Toast.LENGTH_SHORT
            ).show()
        }
    }

    private val recordPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        if (grants[Manifest.permission.RECORD_AUDIO] == false) {
            com.israadev.nuxlauncher.ui.i18n.Toast.makeText(
                this, "Izin mikrofon ditolak, merekam tanpa suara", com.israadev.nuxlauncher.ui.i18n.Toast.LENGTH_SHORT
            ).show()
        }
        launchProjectionPrompt()
    }

    /** Ketuk tombol Rekam di menu: berhenti bila sedang merekam, selain itu mulai alur izin. */
    private fun toggleRecording() {
        if (ScreenRecorder.isRecording) {
            ScreenRecorder.stop()
            return
        }
        val needed = ArrayList<String>()
        if (SettingsManager.settings.value.recordMic &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED
        ) {
            needed.add(Manifest.permission.RECORD_AUDIO)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            needed.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        // Minta izin tambahan paling banyak sekali per sesi game supaya tidak mengganggu.
        if (needed.isNotEmpty() && !askedRecordPermissions) {
            askedRecordPermissions = true
            recordPermissionLauncher.launch(needed.toTypedArray())
        } else {
            launchProjectionPrompt()
        }
    }

    private fun launchProjectionPrompt() {
        try {
            val mpm = getSystemService(android.content.Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            projectionLauncher.launch(mpm.createScreenCaptureIntent())
        } catch (e: Throwable) {
            com.israadev.nuxlauncher.ui.i18n.Toast.makeText(
                this, "Perekam layar tidak tersedia di HP ini", com.israadev.nuxlauncher.ui.i18n.Toast.LENGTH_SHORT
            ).show()
        }
    }

    /** Lebar, tinggi (landscape), dan densitas layar asli untuk menentukan ukuran rekaman. */
    private fun screenForRecording(): Triple<Int, Int, Int> {
        val (rawW, rawH) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager.currentWindowMetrics.bounds
            Pair(bounds.width(), bounds.height())
        } else {
            val dm = android.util.DisplayMetrics()
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.getRealMetrics(dm)
            Pair(dm.widthPixels, dm.heightPixels)
        }
        return Triple(maxOf(rawW, rawH), minOf(rawW, rawH), resources.displayMetrics.densityDpi)
    }

    // Keluar dari layar game (Home, aplikasi lain): jeda rekaman supaya layar lain tidak ikut
    // terekam dan encoder tidak bekerja sia-sia. Kembali ke game: lanjut.
    override fun onStart() {
        super.onStart()
        ScreenRecorder.release(ScreenRecorder.Hold.SCREEN)
    }

    override fun onStop() {
        MenuMouse.reset()
        PhysicalMacroTriggers.releaseAll()
        MouseDiag.summary("berhenti")
        MouseDiag.clicks("berhenti")
        LoggerBridge.append("▷ [Cache shader] berhenti: ${com.israadev.nuxlauncher.core.perf.GameDiag.shaderCacheSummary(this)}")
        MouseDiag.devices()
        TouchDiag.report(packageManager, MouseDiag.sink)
        ScreenRecorder.hold(ScreenRecorder.Hold.SCREEN)
        // Jari yang masih tercatat di mod tidak akan pernah menerima "angkat" bila aplikasi keluar layar.
        touchBridge?.onCancelAll()
        GamepadRouter.reset()
        super.onStop()
    }

    private fun handleGameExit(exitCode: Int, isSignal: Boolean, errorDetail: String? = null) {
        // Pindahkan baris log yang masih mengantre supaya laporan crash memuat baris terakhirnya
        flushPendingLogs()

        // Cek apakah game keluar bersih secara normal atas instruksi user (klik quit game / pause exit)
        val isNormalExit = isManualExit || (exitCode == 0 && !isSignal)
        // Gagal sebelum sampai ke menu: peluncuran berikutnya melepas mod paket optimasi.
        if (isNormalExit) {
            OptimizationPack.markLaunchSucceeded(File(gameDirPath))
        } else if (!optimizationVerified) {
            OptimizationPack.markLaunchFailed(File(gameDirPath))
        }

        if (!isNormalExit) {
            // Ini adalah CRASH (JVM Exit code != 0, fatal signal, OOM, atau exception)
            val crashReportsDir = File(gameDirPath, "crash-reports")
            val latestCrashReport = if (crashReportsDir.exists() && crashReportsDir.isDirectory) {
                crashReportsDir.listFiles { f -> f.isFile && f.name.startsWith("crash-") && f.name.endsWith(".txt") }
                    ?.maxByOrNull { it.lastModified() }
            } else null

            val hasRecentCrashReport = latestCrashReport != null && (latestCrashReport.lastModified() >= sessionStartTime - 10000L)
            val logFile = File(filesDir, "latestlog.txt")
            val effectiveLogPath = if (hasRecentCrashReport && latestCrashReport != null) latestCrashReport.absolutePath else if (logFile.exists()) logFile.absolutePath else ""

            val finalExitCode = if (exitCode != 0) exitCode else 1

            // 1. Rekam di CrashManager agar MainActivity juga tahu jika dibuka kembali
            CrashManager.recordCrash(
                context = this,
                instanceName = instanceName,
                mcVersion = mcVersion,
                exitCode = finalExitCode,
                isSignal = isSignal,
                gameDirPath = gameDirPath,
                liveLogs = liveLogs.toList(),
                exceptionDetail = errorDetail,
                loader = loader,
                loaderVersion = loaderVersion,
                installedMods = installedMods,
                graphicsInfo = graphicsSummary
            )

            // 2. Langsung luncurkan ErrorActivity mandiri (persis seperti Zalith Launcher)
            try {
                ErrorActivity.showGameCrash(
                    context = this,
                    exitCode = finalExitCode,
                    isSignal = isSignal,
                    logPath = effectiveLogPath,
                    instanceName = instanceName,
                    mcVersion = mcVersion
                )
            } catch (e: Throwable) {
                try {
                    val launcherIntent = Intent(this, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    }
                    startActivity(launcherIntent)
                } catch (_: Throwable) {}
            }
        } else {
            // Normal Exit
            CrashManager.onGameSessionEnded(this)
            try {
                val launcherIntent = Intent(this, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                startActivity(launcherIntent)
            } catch (_: Throwable) {}
        }

        terminateGameProcess()
    }

    /** Menyimpan log sesi ini ke folder logs (sekali saja per sesi); dipanggil sebelum proses game dimatikan. */
    private fun archiveGameLogOnce() {
        if (gameLogArchived) return
        gameLogArchived = true
        try { GameLogArchive.archiveSession(this) } catch (_: Throwable) {}
    }

    private fun terminateGameProcess() {
        archiveGameLogOnce()
        // Hapus presence Discord dulu (menunggu paling lama 0,8 detik); proses ini dimatikan paksa di bawah.
        try { DiscordPresence.stopBlocking() } catch (_: Throwable) {}
        // Selesaikan berkas rekaman dulu; proses ini dimatikan paksa di bawah.
        try { ScreenRecorder.stopBlocking() } catch (_: Throwable) {}
        try {
            isManualExit = true
            CrashManager.onGameSessionEnded(this)
            ZLBridge.releaseBridgeWindow()
            com.israadev.nuxlauncher.core.skin.OfflineSkinServerManager.stopServer()
            com.israadev.nuxlauncher.core.account.offline.OfflineYggdrasilServer.activeInstance?.stop()
        } catch (_: Throwable) {}
        finish()
        android.os.Process.killProcess(android.os.Process.myPid())
    }

    override fun onDestroy() {
        super.onDestroy()
        thermalHandler.removeCallbacks(thermalTick)
        MouseDiag.sink = null
        archiveGameLogOnce()
        // Hapus presence Discord dulu (menunggu paling lama 0,8 detik); proses ini dimatikan paksa di bawah.
        try { DiscordPresence.stopBlocking() } catch (_: Throwable) {}
        // Selesaikan berkas rekaman dulu; proses ini dimatikan paksa di bawah.
        try { ScreenRecorder.stopBlocking() } catch (_: Throwable) {}
        try {
            isManualExit = true
            CrashManager.onGameSessionEnded(this)
            ZLBridge.releaseBridgeWindow()
            com.israadev.nuxlauncher.core.skin.OfflineSkinServerManager.stopServer()
            com.israadev.nuxlauncher.core.account.offline.OfflineYggdrasilServer.activeInstance?.stop()
        } catch (_: Throwable) {}
        android.os.Process.killProcess(android.os.Process.myPid())
    }

    /**
     * Android memberi tahu bila RAM HP hampir habis (tingkat 10 = rendah, 15 = kritis). Hanya dicatat
     * di log: kalau proses game lalu ditutup sistem, penyebabnya terbaca dari log, bukan ditebak.
     */
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= 10 && level < 20) {
            try {
                LoggerBridge.append("▷ [Kinerja] RAM HP hampir habis (tingkat $level dari 15): Android meminta aplikasi melepas memori")
            } catch (_: Throwable) {}
        }
    }

    private var instanceName = "Minecraft"
    private var mcVersion = "Unknown"
    private var username = "Player"
    private var uuid = "00000000-0000-0000-0000-000000000000"
    private var gameDirPath = ""

    // Hotbar sentuh: GUI scale Minecraft dibaca dari options.txt, hanya saat jari menyentuh hotbar.
    private var guiScaleReader: GuiScaleReader? = null

    private fun currentGuiScale(): Int {
        var reader = guiScaleReader
        if (reader == null) {
            if (gameDirPath.isEmpty()) return 0
            reader = GuiScaleReader(File(gameDirPath, "options.txt"))
            guiScaleReader = reader
        }
        return reader.get(SystemClock.uptimeMillis())
    }
    private var assetsDirPath = ""
    private var assetIndexId = ""
    private var mainClass = "net.minecraft.client.main.Main"
    private var classpath = ""
    private var runtimeName = "jre-17"
    private var runtimeHomePath = ""
    private var lwjglNativesDirPath = ""
    private var accessToken = "0"
    private var userType = "mojang"
    private var authlibInjectorPath: String? = null
    private var authlibUrl: String? = null
    private var useWrapper = false
    private var loader = "vanilla"
    private var loaderVersion: String? = null
    /** Ringkasan renderer + backend grafis sesi ini; ikut ke laporan crash supaya penyebab "layar miring/hitam" mudah dilacak. */
    private var graphicsSummary: String? = null
    private var installedMods: List<String> = emptyList()

    // Argumen tambahan dari mod loader (Forge): sebelum -cp dan sesudah argumen game biasa
    private var extraJvmArgs: List<String> = emptyList()
    private var extraGameArgs: List<String> = emptyList()

    private fun getScaledDisplayDimensions(): Pair<Int, Int> {
        val settings = SettingsManager.settings.value
        // Skala tambahan saat HP panas (lihat thermalEvaluate); 100 berarti tidak ada pembatasan.
        val thermal = thermalScalePercent / 100f
        val ratio = (settings.resolutionRatio / 100f * thermal).coerceIn(0.35f, 1.5f)
        val (rawW, rawH) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager.currentWindowMetrics.bounds
            Pair(bounds.width(), bounds.height())
        } else {
            val dm = android.util.DisplayMetrics()
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.getRealMetrics(dm)
            Pair(dm.widthPixels, dm.heightPixels)
        }
        // GameActivity adalah sensorLandscape, pastikan lebar horizontal selalu lebih besar dari tinggi vertikal
        val screenW = maxOf(rawW, rawH)
        val screenH = minOf(rawW, rawH)
        // Mode "Kustom": ukuran piksel yang diketik pemain (Pengaturan > Resolusi dan FPS), bukan persen layar.
        if (settings.customResolution) {
            val (customW, customH) = CustomResolution.gameSize(settings, screenW, screenH)
            return Pair(
                (customW * thermal).roundToInt().coerceAtLeast((screenW * 0.35f).roundToInt()),
                (customH * thermal).roundToInt().coerceAtLeast((screenH * 0.35f).roundToInt())
            )
        }
        val width = (screenW * ratio).roundToInt()
        val height = (screenH * ratio).roundToInt()
        return Pair(width, height)
    }

    /** Memasang ukuran buffer game pada [st] (lihat [textureListener]). Tidak berbuat apa pun bila belum ada permukaan. */
    private fun reapplyTextureBufferSize(st: SurfaceTexture?) {
        val w = textureBufferW
        val h = textureBufferH
        if (st == null || w <= 0 || h <= 0) return
        try {
            st.setDefaultBufferSize(w, h)
        } catch (_: Throwable) {
        }
    }

    // ---- Penyesuaian resolusi saat HP panas ----
    // Di log HP uji, FPS jatuh bertahap mengikuti suhu: 58 FPS di "panas sedang", 31-34 di "panas berat", lalu 5-10
    // saat prosesor ditekan habis oleh Android. Karena itu, bila Android melaporkan status panas MODERATE atau lebih,
    // resolusi game diturunkan sementara (beban GPU dan panasnya berkurang) dan dikembalikan setelah HP dingin.
    // Hanya di mode optimasi Auto dan Performa; "Default" berarti tanpa penyetelan dari launcher.
    // Pengaturan resolusi pemain tidak diubah: skala ini hanya pengali sementara.
    @Volatile private var thermalScalePercent = 100
    private var thermalLastChangeMs = 0L
    private val thermalHandler by lazy { android.os.Handler(android.os.Looper.getMainLooper()) }
    private val thermalTick = object : Runnable {
        override fun run() {
            thermalEvaluate()
            thermalHandler.postDelayed(this, THERMAL_POLL_MS)
        }
    }

    /** True bila "Uji mesin murni" menyala: sistem tambahan Amber tidak dijalankan selama bermain. */
    private val bareEngine: Boolean get() = SettingsManager.settings.value.bareEngineTest

    private fun thermalEvaluate() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        if (surfaceHolderRef == null && gameTextureView == null) return
        val mode = DeviceProfiles.normalizeGeneralGcMode(SettingsManager.settings.value.generalGcMode)
        val status = try {
            (getSystemService(POWER_SERVICE) as android.os.PowerManager).currentThermalStatus
        } catch (_: Throwable) {
            return
        }
        val wanted = if (mode == DeviceProfiles.GC_DEFAULT || bareEngine) 100 else when {
            status >= 4 -> 50
            status == 3 -> 65
            status == 2 -> 80
            else -> 100
        }
        if (wanted == thermalScalePercent) return
        val now = SystemClock.elapsedRealtime()
        val lowering = wanted < thermalScalePercent
        // Turun cepat (30 detik antar perubahan), naik pelan (90 detik) supaya tidak bolak-balik dan tidak patah-patah.
        if (now - thermalLastChangeMs < (if (lowering) THERMAL_LOWER_GAP_MS else THERMAL_RAISE_GAP_MS)) return
        thermalScalePercent = wanted
        thermalLastChangeMs = now
        LoggerBridge.append("▷ [Suhu] Status panas Android $status: skala resolusi tambahan $wanted%")
        pushResolutionToSurface("${SettingsManager.settings.value.resolutionRatio}% x $wanted% (suhu)")
    }

    /** Skala persen dari menu dalam game. Memilihnya berarti keluar dari mode ukuran kustom (bila sedang aktif). */
    private fun applyDynamicResolution(newRatio: Int) {
        val current = SettingsManager.settings.value
        val updated = current.copy(resolutionRatio = newRatio, customResolution = false)
        SettingsManager.updateSettings(this, updated)
        pushResolutionToSurface("$newRatio%")
    }

    /** Memasang ukuran game yang berlaku sekarang (skala atau kustom) ke permukaan, lalu memberi tahu game. */
    private fun pushResolutionToSurface(label: String) {
        val (targetW, targetH) = getScaledDisplayDimensions()
        surfaceHolderRef?.setFixedSize(targetW, targetH)
        gameTextureView?.surfaceTexture?.setDefaultBufferSize(targetW, targetH)
        if (gameTextureView != null) {
            textureBufferW = targetW
            textureBufferH = targetH
        }
        CallbackBridge.sendUpdateWindowSize(targetW, targetH)
        LoggerBridge.append("▷ [In-Game Resolution] Dinamis diperbarui ke $label (${targetW}x${targetH})")
    }

    /** Mode notch jendela game sesuai pengaturan "Abaikan notch": diperluas ke bawah notch, atau dibatasi di luar notch. */
    private fun cutoutMode(): Int =
        if (SettingsManager.settings.value.ignoreNotch) {
            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        } else {
            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_NEVER
        }

    /** Dipanggil saat "Abaikan notch" diubah di menu dalam game: terapkan mode baru, lalu sesuaikan ukuran game dengan jendela. */
    private fun onIgnoreNotchChanged() {
        applyImmersiveFullscreen()
        window.decorView.postDelayed({
            try {
                val cur = SettingsManager.settings.value
                pushResolutionToSurface(if (cur.customResolution) "kustom" else "${cur.resolutionRatio}%")
            } catch (_: Throwable) {
            }
        }, 400L)
    }

    private fun applyImmersiveFullscreen() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val params = window.attributes
                params.layoutInDisplayCutoutMode = cutoutMode()
                window.attributes = params
            }
            WindowCompat.setDecorFitsSystemWindows(window, false)

            val decor = window.peekDecorView() ?: try { window.decorView } catch (_: Throwable) { null }
            if (decor != null) {
                val insetsController = WindowCompat.getInsetsController(window, decor)
                insetsController.hide(
                    WindowInsetsCompat.Type.systemBars() or
                    WindowInsetsCompat.Type.displayCutout()
                )
                insetsController.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE

                @Suppress("DEPRECATION")
                decor.systemUiVisibility = (
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_FULLSCREEN
                )
            }
        } catch (_: Throwable) {}
    }

    override fun onPointerCaptureChanged(hasCapture: Boolean) {
        super.onPointerCaptureChanged(hasCapture)
        // Keadaan sebenarnya dari Android: menentukan apakah kursor launcher atau penunjuk sistem yang dipakai di menu.
        LauncherMouse.captureHeld.value = hasCapture
        MouseDiag.captureChanged(hasCapture)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            applyImmersiveFullscreen()
            gameTextureView?.let { tv ->
                // Lapisan TextureView dibuat ulang saat frame berikutnya digambar, jadi pasang ulang setelahnya juga.
                reapplyTextureBufferSize(tv.surfaceTexture)
                tv.postDelayed({ reapplyTextureBufferSize(tv.surfaceTexture) }, 250L)
                if (textureBufferW > 0) {
                    try {
                        LoggerBridge.append("▷ [Kembali] TextureView ${tv.width}x${tv.height}, buffer game ${textureBufferW}x${textureBufferH}")
                    } catch (_: Throwable) {
                    }
                }
            }
        } else {
            GamepadRouter.reset()
            MenuMouse.reset()
            PhysicalMacroTriggers.releaseAll()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        thermalHandler.postDelayed(thermalTick, THERMAL_FIRST_MS)
        PhysicalMouseChecker.initChecker(this)
        // Activity baru belum memegang pointer capture, apa pun keadaan activity sebelumnya.
        LauncherMouse.captureHeld.value = false
        // Catatan jalur masuk mouse fisik (satu baris per jalur per sesi) ke log game.
        MouseDiag.sink = { line -> runOnUiThread { liveLogs.add(line) } }
        MouseDiag.devices()
        SettingsManager.init(this)
        // Pengaturan khusus instance yang dimainkan menimpa nilai global untuk sesi ini saja. Dipanggil juga bila semuanya
        // kosong, supaya penimpa dari sesi sebelumnya tidak terbawa (proses game bisa dipakai ulang).
        SettingsManager.applyInstanceOverrides(
            ramMb = if (intent.hasExtra(EXTRA_OVERRIDE_RAM_MB)) intent.getIntExtra(EXTRA_OVERRIDE_RAM_MB, 0) else null,
            renderer = intent.getStringExtra(EXTRA_OVERRIDE_RENDERER),
            resolutionRatio = if (intent.hasExtra(EXTRA_OVERRIDE_RESOLUTION)) intent.getIntExtra(EXTRA_OVERRIDE_RESOLUTION, 100) else null,
            jvmArgs = intent.getStringExtra(EXTRA_OVERRIDE_JVM_ARGS)
        )
        // GameActivity jalan di proses :game, terpisah dari MainActivity: warna aksen dan gaya pilihan pemain
        // harus diterapkan di sini juga, kalau tidak sidebar dan layar loading selalu memakai aksen bawaan.
        SettingsManager.settings.value.let {
            com.israadev.nuxlauncher.ui.theme.AmberUi.applySettings(it)
            com.israadev.nuxlauncher.ui.theme.AmberFonts.apply(this, it)
        }
        ControlLayoutManager.init(this)
        // Makro mouse/keyboard fisik (Pengaturan > Kontrol), dibaca ulang tiap game dibuka.
        PhysicalMacroStore.load(this)
        // Preset kontrol milik instance (bila ada) dipakai untuk sesi ini; null memastikan layout global dipakai.
        ControlLayoutManager.useInstancePreset(this, intent.getStringExtra(EXTRA_CONTROL_PRESET_ID))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && SettingsManager.settings.value.sustainedPerformanceMode) {
            window.setSustainedPerformanceMode(true)
        }
        CallbackBridge.sContext = this

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val params = window.attributes
            params.layoutInDisplayCutoutMode = cutoutMode()
            window.clearFlags(WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN)
            window.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN)
            window.attributes = params
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)

        instanceName = intent.getStringExtra(EXTRA_INSTANCE_NAME) ?: "Minecraft"
        mcVersion = intent.getStringExtra(EXTRA_MC_VERSION) ?: "Unknown"
        username = intent.getStringExtra(EXTRA_USERNAME) ?: "Player"
        uuid = intent.getStringExtra(EXTRA_UUID) ?: "00000000-0000-0000-0000-000000000000"
        gameDirPath = intent.getStringExtra(EXTRA_GAME_DIR) ?: filesDir.absolutePath
        assetsDirPath = intent.getStringExtra(EXTRA_ASSETS_DIR) ?: File(filesDir, "minecraft/assets").absolutePath
        assetIndexId = intent.getStringExtra(EXTRA_ASSET_INDEX) ?: mcVersion
        mainClass = intent.getStringExtra(EXTRA_MAIN_CLASS) ?: "net.minecraft.client.main.Main"
        classpath = intent.getStringExtra(EXTRA_CLASSPATH) ?: ""
        runtimeName = intent.getStringExtra(EXTRA_RUNTIME_NAME) ?: "jre-17"
        runtimeHomePath = intent.getStringExtra(EXTRA_RUNTIME_HOME) ?: ""
        lwjglNativesDirPath = intent.getStringExtra(EXTRA_LWJGL_NATIVES_DIR) ?: ""
        accessToken = intent.getStringExtra(EXTRA_ACCESS_TOKEN) ?: "0"
        userType = intent.getStringExtra(EXTRA_USER_TYPE) ?: "mojang"
        authlibInjectorPath = intent.getStringExtra(EXTRA_AUTHLIB_INJECTOR_PATH)
        authlibUrl = intent.getStringExtra(EXTRA_AUTHLIB_URL)
        useWrapper = intent.getBooleanExtra(EXTRA_USE_WRAPPER, false)
        loader = intent.getStringExtra(EXTRA_LOADER) ?: "vanilla"
        loaderVersion = intent.getStringExtra(EXTRA_LOADER_VERSION)
        installedMods = intent.getStringArrayListExtra(EXTRA_INSTALLED_MODS) ?: CrashManager.getInstalledMods(gameDirPath)
        extraJvmArgs = intent.getStringArrayListExtra(EXTRA_EXTRA_JVM_ARGS) ?: emptyList()
        extraGameArgs = intent.getStringArrayListExtra(EXTRA_EXTRA_GAME_ARGS) ?: emptyList()
        useTextureView = shouldUseTextureView()

        // Discord Rich Presence (opsional): hanya pada build yang membawa SDK dan bila pemain menyalakannya.
        // Tanpa aplikasi Discord di HP ini, attach() langsung menyerah dan tidak ada yang berjalan.
        if (BuildConfig.HAS_DISCORD_SDK && SettingsManager.settings.value.discordRpcEnabled && !bareEngine) {
            val rpc = SettingsManager.settings.value
            DiscordPresence.startGame(
                this, mcVersion, loader, instanceName,
                DiscordOptions(rpc.discordRpcShowServer, rpc.discordRpcShowInstance, rpc.discordRpcServerIcon)
            )
        }

        // Setup real-time native LoggerBridge
        setupLogger()

        // Setup exit callback
        ZLNativeInvoker.onExitCallback = { exitCode, isSignal ->
            runOnUiThread {
                liveLogs.add("[Amber Engine] Game process ended (code: $exitCode, signal: $isSignal)")
                handleGameExit(exitCode, isSignal)
            }
        }

        // Setup Graphic Output Listener (Mendeteksi Logo Mojang mulai dirender)
        CallbackBridge.setGraphicOutputListener {
            runOnUiThread {
                isGameRenderingState.value = true
                liveLogs.add("🎨 [Render Engine] First graphical frame rendered on Surface!")
                val tc = touchBridge
                if (tc != null && !tc.isConnected) {
                    LoggerBridge.append("▷ [TouchController] Game sudah tampil tetapi mod belum tersambung; kontrol bawaan tetap dipakai")
                }
                val midX = (CallbackBridge.windowWidth.takeIf { it > 0 } ?: 1280) / 2f
                val midY = (CallbackBridge.windowHeight.takeIf { it > 0 } ?: 720) / 2f
                CallbackBridge.sendCursorPos(midX, midY)
            }
        }

        val composeView = ComposeView(this).apply {
            setContent {
              com.israadev.nuxlauncher.ui.theme.AmberFontLocal {
              GamepadFocusProvider {
                GameScreen(
                    instanceName = instanceName,
                    mcVersion = mcVersion,
                    loaderLabel = com.israadev.nuxlauncher.core.forge.ForgeFlavor.label(loader),
                    username = username,
                    mainClass = mainClass,
                    runtimeName = runtimeName,
                    liveLogs = liveLogs,
                    isControlVisibleState = isControlVisibleState,
                    isGameRenderingState = isGameRenderingState,
                    touchSinkState = touchSinkState,
                    onSurfaceReady = { surfaceHolder ->
                        surfaceHolderRef = surfaceHolder
                        val (targetWidth, targetHeight) = getScaledDisplayDimensions()
                        surfaceHolder.setFixedSize(targetWidth, targetHeight)
                        surfaceHolder.addCallback(this@GameActivity)
                    },
                    useTextureView = useTextureView,
                    onTextureViewReady = { textureView ->
                        gameTextureView = textureView
                        textureView.surfaceTextureListener = textureListener
                    },
                    onResolutionChange = { newRatio ->
                        applyDynamicResolution(newRatio)
                    },
                    onIgnoreNotchChange = { onIgnoreNotchChanged() },
                    onToggleRecord = { toggleRecording() },
                    guiScaleProvider = { currentGuiScale() },
                    onExit = {
                        isManualExit = true
                        terminateGameProcess()
                    }
                )
              }
              }
            }
        }

        gameComposeView = composeView
        setContentView(composeView)
        applyImmersiveFullscreen()
        applyDeviceDisplayProfile()
    }

    /**
     * Kunci frekuensi layar selama game berjalan, mengikuti saklar "Kunci layar 60 Hz" di
     * Pengaturan > Game > Performa (bawaan mati). Di layar 90/120 Hz, game di HP lemah jarang mencapai
     * frekuensi itu; pada 20/30/45 FPS ritme tampil di 90 Hz tidak rata (frame bergantian tampil
     * 1 dan 2 kali) dan terasa patah-patah. 60 Hz kelipatan 20/30 sehingga ritmenya rata, dan
     * sedikit lebih hemat panas. Bisa dinyalakan/dimatikan di Pengaturan untuk dibandingkan.
     */
    private fun applyDeviceDisplayProfile() {
        val targetHz = DeviceProfiles.refreshLockTarget(SettingsManager.settings.value)
        if (targetHz <= 0f) return
        try {
            val params = window.attributes
            params.preferredRefreshRate = targetHz
            val modeId = DeviceProfiles.findDisplayModeId(this, targetHz)
            if (modeId != 0) {
                params.preferredDisplayModeId = modeId
            }
            window.attributes = params
            LoggerBridge.append("▷ [Layar] Meminta ${targetHz.toInt()} Hz (modeId=$modeId)")
        } catch (e: Throwable) {
            try {
                LoggerBridge.append("▷ [Layar] Gagal mengunci refresh rate: ${e.message}")
            } catch (_: Throwable) {
            }
        }
    }

    // Log game dari thread native ditampung dulu, lalu dipindah ke daftar tampilan paling cepat
    // tiap 250 ms. Sebelumnya SETIAP baris log memicu runOnUiThread + gambar ulang seluruh layar
    // kontrol; saat game ramai mencatat log (chat server, peringatan renderer, mod) thread utama
    // kewalahan dan FPS ikut turun. Berkas latestlog.txt tetap menerima semua baris (ditulis native).
    private val pendingLogs = java.util.concurrent.ArrayBlockingQueue<String>(2000)
    private val logFlushScheduled = java.util.concurrent.atomic.AtomicBoolean(false)
    private val logHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val logFlushRunnable = Runnable { flushPendingLogs() }

    private fun flushPendingLogs() {
        logFlushScheduled.set(false)
        var moved = 0
        // Baris dikumpulkan dulu lalu dimasukkan ke daftar sekaligus: tiap perubahan daftar Compose menyalin
        // daftar dan menandai tampilan kotor, jadi ratusan perubahan per putaran membuat thread utama
        // tersendat di HP lemah saat game ramai mencatat log (memuat dunia, mod yang cerewet).
        val batch = ArrayList<String>(64)
        while (moved < 500) {
            val line = pendingLogs.poll() ?: break
            moved++
            batch.add(line)
            // Deteksi sekunder jika frame grafik atau sistem audio game mulai aktif
            if (!isGameRenderingState.value) {
                if (line.contains("OpenAL initialized") ||
                    line.contains("Reloading ResourceManager") ||
                    line.contains("Sound engine started") ||
                    line.contains("Setting user: ")) {
                    isGameRenderingState.value = true
                }
            }
        }
        if (batch.isNotEmpty()) {
            liveLogs.addAll(batch)
            val excess = liveLogs.size - 200
            if (excess > 0) liveLogs.subList(0, excess).clear()
        }
        // Masih ada sisa (lonjakan log): jadwalkan putaran berikutnya.
        if (!pendingLogs.isEmpty() && logFlushScheduled.compareAndSet(false, true)) {
            logHandler.postDelayed(logFlushRunnable, 250L)
        }
    }

    private fun setupLogger() {
        val logFile = File(filesDir, "latestlog.txt")
        // Sesi sebelumnya yang belum sempat tersimpan (mis. proses game dimatikan Android) disimpan dulu,
        // sebelum berkas log-nya ditimpa oleh sesi ini.
        try { GameLogArchive.archiveIfNeeded(this) } catch (_: Throwable) {}
        if (logFile.exists()) logFile.delete()
        logFile.createNewFile()
        try {
            GameLogArchive.beginSession(this, sessionStartTime, instanceName, mcVersion, loader, loaderVersion, gameDirPath)
        } catch (_: Throwable) {}

        LoggerBridge.setListener { text ->
            // Tetap dicek saat uji mesin murni: tanpa ini paket optimasi dianggap selalu gagal.
            if (text != null && !optimizationVerified &&
                (text.contains("Sound engine started") || text.contains("OpenAL initialized"))
            ) {
                optimizationVerified = true
                val dir = File(gameDirPath)
                Thread { OptimizationPack.markLaunchSucceeded(dir) }.start()
            }
            // Uji mesin murni: baris log tetap dibaca (supaya pipa keluaran game tidak penuh) tetapi tidak diproses.
            if (text != null && !bareEngine) {
                // Discord: baca server dari log (langsung kembali bila fitur mati atau build tanpa SDK)
                if (BuildConfig.HAS_DISCORD_SDK) DiscordPresence.onGameLogLine(text)
                pendingLogs.offer(text)
                if (logFlushScheduled.compareAndSet(false, true)) {
                    logHandler.postDelayed(logFlushRunnable, 250L)
                }
            }
        }

        try {
            LoggerBridge.start(logFile.absolutePath)
            LoggerBridge.appendTitle("AmberLauncher Game Session")
            LoggerBridge.append("▷ Starting $instanceName ($mcVersion) on $runtimeName")
        } catch (e: Throwable) {
            liveLogs.add("[LoggerBridge Init] ${e.message}")
        }
    }

    /**
     * Minecraft 26.x punya backend Vulkan sendiri (dan bisa jatuh ke Vulkan bila OpenGL gagal). Swapchain
     * Vulkan di Android membaca "transform hint" permukaannya. Pada SurfaceView di HP berlayar-alami-portrait,
     * hint itu 90/270 derajat, dan backend Vulkan Mojang memakainya sebagai preTransform tanpa memutar isi
     * gambar (pre-rotation), sehingga buffer landscape diputar 90 derajat lalu diregangkan: seluruh tampilan game
     * terlihat portrait/miring padahal launcher landscape. Permukaan TextureView seharusnya tidak punya hint itu (0),
     * sehingga swapchain memakai orientasi normal dan gambarnya tegak. (Belum diuji di perangkat: bila
     * layar masih miring, cek baris log "[Graphics]" untuk tahu permukaan dan backend yang dipakai.)
     *
     * TextureView sedikit lebih berat dari SurfaceView, jadi hanya dipakai untuk 26.x, dan tidak dipakai bila
     * pemain sudah memilih "Prefer OpenGL" di options.txt (preferredGraphicsBackend:"opengl") dengan renderer yang
     * tidak membuat swapchain Vulkan sendiri. Zink (Kopper) membuatnya walau game memakai backend OpenGL, jadi untuk
     * renderer itu TextureView tetap dipakai. Saklar "Permukaan game TextureView" di Pengaturan memaksanya untuk
     * semua versi dan renderer.
     */
    private fun shouldUseTextureView(): Boolean {
        val settings = SettingsManager.settings.value
        if (settings.forceTextureView) return true
        if (!GlErrorPolicy.hasBackendChoice(mcVersion)) return false
        val selected = settings.selectedRenderer
        if (selected.contains("zink", ignoreCase = true) ||
            selected.contains("kopper", ignoreCase = true) ||
            selected.contains("vulkan", ignoreCase = true)
        ) return true
        val backend = runCatching {
            File(gameDirPath, "options.txt").useLines { lines ->
                lines.map { it.trim() }
                    .firstOrNull { it.startsWith("preferredGraphicsBackend:") }
                    ?.substringAfter(':')
                    ?.trim()
            }
        }.getOrNull()
        return backend != "\"opengl\""
    }

    private val textureListener = object : TextureView.SurfaceTextureListener {
        override fun onSurfaceTextureAvailable(st: SurfaceTexture, width: Int, height: Int) {
            val (targetWidth, targetHeight) = getScaledDisplayDimensions()
            st.setDefaultBufferSize(targetWidth, targetHeight)
            textureBufferW = targetWidth
            textureBufferH = targetHeight
            val surface = android.view.Surface(st)
            gameTextureSurface = surface
            onGameSurfaceCreated(surface, this, targetWidth, targetHeight, "TextureView")
            CallbackBridge.sendUpdateWindowSize(targetWidth, targetHeight)
            LoggerBridge.append("▷ [SurfaceChanged] Native TextureView buffer: ${targetWidth}x${targetHeight} (Scale: ${SettingsManager.settings.value.resolutionRatio}%)")
        }

        // Saat ukuran View berubah, TextureView sendiri mengembalikan ukuran buffer ke ukuran View (layar penuh)
        // sebelum memanggil ini. Game masih menggambar sebesar resolusinya, jadi ukuran yang benar dipasang lagi.
        override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, width: Int, height: Int) {
            reapplyTextureBufferSize(st)
        }

        override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
            onGameSurfaceDestroyed(this)
            try {
                gameTextureSurface?.release()
            } catch (_: Throwable) {
            }
            gameTextureSurface = null
            textureBufferW = 0
            textureBufferH = 0
            return true
        }

        // Penjaga: setelah aplikasi kembali dari latar belakang, TextureView membuat ulang lapisannya dan mengembalikan
        // ukuran buffer ke ukuran View TANPA memanggil listener mana pun. Tanpa ini gambar game (mis. 80%) tampak
        // mengecil dan menempel di pojok kiri bawah. Dipasang ulang tiap beberapa frame (murah, nilainya sama).
        override fun onSurfaceTextureUpdated(st: SurfaceTexture) {
            if ((++textureUpdateCount and 7) == 0) reapplyTextureBufferSize(st)
        }
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        val (targetWidth, targetHeight) = getScaledDisplayDimensions()
        holder.setFixedSize(targetWidth, targetHeight)
        onGameSurfaceCreated(holder.surface, holder, targetWidth, targetHeight, "SurfaceView")
    }

    private fun onGameSurfaceCreated(
        surface: android.view.Surface,
        source: Any,
        targetWidth: Int,
        targetHeight: Int,
        kind: String
    ) {
        // Kunci layar (saklar "Kunci layar 60 Hz"): beri tahu sistem bahwa surface game cukup 60 Hz (Android 11+)
        val lockHz = DeviceProfiles.refreshLockTarget(SettingsManager.settings.value)
        if (lockHz > 0f && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                surface.setFrameRate(lockHz, android.view.Surface.FRAME_RATE_COMPATIBILITY_DEFAULT)
            } catch (_: Throwable) {
            }
        }
        val rootLayout = window.decorView as? ViewGroup
        SdlBridge.prepareSurface(this, surface, rootLayout, source)
        try {
            ZLBridge.setupBridgeWindow(surface)
            liveLogs.add("[Render Bridge] Native window bound to $kind (${targetWidth}x${targetHeight}).")
        } catch (e: Throwable) {
            liveLogs.add("[Render Bridge Error] ${e.message}")
        }

        if (!isGameStarted) {
            isGameStarted = true
            startGameJVM()
        }
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        val landscapeW = maxOf(width, height)
        val landscapeH = minOf(width, height)
        CallbackBridge.sendUpdateWindowSize(landscapeW, landscapeH)
        LoggerBridge.append("▷ [SurfaceChanged] Native surface buffer: ${landscapeW}x${landscapeH} (Scale: ${SettingsManager.settings.value.resolutionRatio}%)")
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        onGameSurfaceDestroyed(holder)
    }

    private fun onGameSurfaceDestroyed(source: Any) {
        try {
            val nativeSurface = SDLSurface.getNativeSurface()
            if (SdlBridge.beginSurfaceDestroy(source, nativeSurface)) {
                if (SdlBridge.sdlEnabled) {
                    SDLActivity.getSDLSurface()?.surfaceDestroyed()
                }
                SdlBridge.unregisterSurface(nativeSurface)
            }
            ZLBridge.releaseBridgeWindow()
        } catch (_: Throwable) {}
    }

    /**
     * Menyembunyikan tombol layar karena perangkat input lain dipakai, dan mencatat penyebabnya ke log game
     * SEKALI setiap kali tombol berubah dari terlihat ke tersembunyi (tanpa banjir log), supaya laporan
     * "kontrol tiba-tiba hilang" bisa ditelusuri dari log.
     */
    private fun hideControlsFor(reason: String) {
        if (!isControlVisibleState.value) return
        isControlVisibleState.value = false
        noteControlsHidden(reason)
    }

    private fun noteControlsHidden(reason: String) {
        try {
            LoggerBridge.append("▷ [Kontrol] Tombol layar disembunyikan otomatis: $reason")
        } catch (_: Throwable) {
            // Pustaka log belum siap: tombol tetap disembunyikan, hanya catatannya yang dilewati.
        }
    }

    /**
     * True bila tombol ini berasal dari keyboard fisik. Tombol dari keyboard layar (IME) tidak dihitung: ia
     * bertanda FLAG_SOFT_KEYBOARD dan/atau datang dari perangkat virtual (id negatif), dan sisanya masih bisa
     * dikirim sesaat setelah sesi ketik layar ditutup.
     */
    private fun isPhysicalKeyboardKey(event: KeyEvent): Boolean =
        event.deviceId >= 0 &&
            (event.flags and KeyEvent.FLAG_SOFT_KEYBOARD) == 0 &&
            !isSystemHardwareKey(event.keyCode) &&
            !TouchCharInput.recentlyActive(SOFT_KEY_GRACE_MS)

    /**
     * True bila perangkat pengirim tombol ini keyboard sungguhan (USB/Bluetooth), bukan bagian dari HP. Panel sentuh dan
     * sensor sidik jari bawaan juga "mengirim tombol" lewat jalur keyboard: HP vivo mengirim KEYCODE_TS_LARGE_SUPPRESSION
     * saat panel sentuhnya mendeteksi telapak atau banyak jari sekaligus. Dulu itu dianggap keyboard fisik dan seluruh
     * tombol layar tersembunyi ("cuma bisa klik satu tombol": tinggal pil menu). Yang dihitung keyboard: bukan perangkat
     * virtual, bukan panel sentuh, tombolnya dikenal game, dan perangkatnya keyboard berhuruf atau perangkat luar.
     */
    private fun isKeyboardDevice(event: KeyEvent): Boolean {
        val device = event.device ?: return false
        if (device.isVirtual) return false
        if ((device.sources and InputDevice.SOURCE_TOUCHSCREEN) == InputDevice.SOURCE_TOUCHSCREEN) return false
        if (EfficientAndroidLWJGLKeycode.getIndexByKey(event.keyCode) < 0) return false
        if (device.keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC) return true
        // Keypad atau remote tanpa huruf: hanya bila dicolok dari luar (perangkat bawaan HP bukan keyboard).
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && device.isExternal
    }

    /** Perangkat bawaan yang tombolnya diabaikan dicatat sekali per perangkat, supaya laporan "kontrol hilang" bisa ditelusuri. */
    private val ignoredKeyDevices = HashSet<Int>()

    private fun noteIgnoredKey(event: KeyEvent) {
        if (!ignoredKeyDevices.add(event.deviceId)) return
        try {
            val device = event.device
            LoggerBridge.append(
                "▷ [Kontrol] Tombol dari perangkat bawaan diabaikan, tombol layar tetap tampil: " +
                    "${KeyEvent.keyCodeToString(event.keyCode)}, device=${event.deviceId} ${device?.name ?: "?"} " +
                    "(sumber=0x${Integer.toHexString(event.source)}, tipe keyboard=${device?.keyboardType ?: -1})"
            )
        } catch (_: Throwable) {
        }
    }

    /**
     * Tombol bawaan HP (volume, daya, kamera) dan tombol media dari headset: datang dari "perangkat keyboard" milik
     * HP sendiri, tapi bukan tanda pengguna memakai keyboard fisik. Dulu menekan volume saja menyembunyikan semua
     * tombol layar.
     */
    private fun isSystemHardwareKey(keyCode: Int): Boolean = when (keyCode) {
        KeyEvent.KEYCODE_VOLUME_UP,
        KeyEvent.KEYCODE_VOLUME_DOWN,
        KeyEvent.KEYCODE_VOLUME_MUTE,
        KeyEvent.KEYCODE_POWER,
        KeyEvent.KEYCODE_CAMERA,
        KeyEvent.KEYCODE_HEADSETHOOK,
        KeyEvent.KEYCODE_MEDIA_PLAY,
        KeyEvent.KEYCODE_MEDIA_PAUSE,
        KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
        KeyEvent.KEYCODE_MEDIA_STOP,
        KeyEvent.KEYCODE_MEDIA_NEXT,
        KeyEvent.KEYCODE_MEDIA_PREVIOUS,
        KeyEvent.KEYCODE_MEDIA_REWIND,
        KeyEvent.KEYCODE_MEDIA_FAST_FORWARD,
        KeyEvent.KEYCODE_BRIGHTNESS_UP,
        KeyEvent.KEYCODE_BRIGHTNESS_DOWN,
        KeyEvent.KEYCODE_SLEEP,
        KeyEvent.KEYCODE_WAKEUP,
        KeyEvent.KEYCODE_ASSIST,
        KeyEvent.KEYCODE_VOICE_ASSIST -> true
        else -> false
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        // If soft keyboard IME input view is active, allow standard handling
        if (TouchCharInput.isActive()) {
            return super.dispatchKeyEvent(event)
        }

        // Controller: diteruskan ke mod (SDL/GLFW) atau diterjemahkan menjadi keyboard+mouse
        if (GamepadRouter.isPadKey(event)) {
            if (event.action == KeyEvent.ACTION_DOWN) hideControlsFor("tombol controller")
            if (GamepadRouter.onKey(event)) return true
        }

        val source = event.source

        // Tombol panah sintetis: Android mengubah gerakan mouse/trackball yang tidak tertangani
        // (sumber kelas trackball) menjadi DPAD. Jangan diteruskan ke game, kalau tidak fokus
        // menu Minecraft berpindah sendiri saat mouse digerakkan. Panah keyboard asli bersumber
        // keyboard, jadi tidak terpengaruh.
        if (source and InputDevice.SOURCE_CLASS_TRACKBALL != 0 && event.isDpadArrow()) {
            MouseDiag.once(MouseDiag.ARROW_SWALLOWED, source, 0, event.action, 0)
            return true
        }

        // Intercept right click from mouse being treated as KEYCODE_BACK
        if (source and InputDevice.SOURCE_MOUSE == InputDevice.SOURCE_MOUSE ||
            source and InputDevice.SOURCE_MOUSE_RELATIVE == InputDevice.SOURCE_MOUSE_RELATIVE) {
            if (event.keyCode == KeyEvent.KEYCODE_BACK) {
                val isDown = event.action == KeyEvent.ACTION_DOWN
                // Di menu game tombolnya lewat pelacak yang sama dengan event gerak mouse (tidak terkirim ganda).
                if (!MenuMouse.onBackKey(isDown)) {
                    // Pelacak yang sama dengan jalur gerak/tangkap: klik kanan yang datang dua kali tidak terkirim ganda.
                    MenuMouse.sendButton(LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_RIGHT, isDown)
                }
                return true
            }
        }

        // Physical keyboard key pressed -> automatically hide touch controls. Tombol dari keyboard layar tidak
        // termasuk (lihat isPhysicalKeyboardKey): dulu semua tombol di sini menyembunyikan kontrol, jadi tombol
        // sisa dari keyboard layar yang baru ditutup ikut menghilangkan seluruh kontrol.
        if (event.action == KeyEvent.ACTION_DOWN && isPhysicalKeyboardKey(event)) {
            if (isKeyboardDevice(event)) {
                hideControlsFor("keyboard fisik (${KeyEvent.keyCodeToString(event.keyCode)}, device=${event.deviceId} ${event.device?.name ?: "?"})")
            } else if (isControlVisibleState.value) {
                noteIgnoredKey(event)
            }
        }

        val index = EfficientAndroidLWJGLKeycode.getIndexByKey(event.keyCode)
        if (index >= 0) {
            // Tombol yang menjadi pemicu makro fisik (Pengaturan > Kontrol) milik makro itu, bukan milik game.
            // Lepasnya tombol yang sudah ditelan saat ditekan juga ditelan, jadi tidak ada tombol yang tersangkut.
            if (PhysicalMacroTriggers.onKey(
                    EfficientAndroidLWJGLKeycode.getValueByIndex(index).toInt(),
                    event.action == KeyEvent.ACTION_DOWN,
                    event.repeatCount > 0,
                    isPhysicalKeyboardKey(event)
                )
            ) {
                return true
            }
            EfficientAndroidLWJGLKeycode.execKey(event, index)
            return true
        }

        return super.dispatchKeyEvent(event)
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (GamepadRouter.isPadMotion(event)) {
            // Controller dipakai: tombol layar disembunyikan otomatis, seperti saat mouse fisik dipakai.
            if (GamepadRouter.isDeliberate(event)) hideControlsFor("gerakan controller")
            if (GamepadRouter.onMotion(event)) return true
        }
        if (event.isFromSource(InputDevice.SOURCE_MOUSE) || event.isFromSource(InputDevice.SOURCE_MOUSE_RELATIVE)) {
            // Physical mouse action detected -> hide touch controls
            hideControlsFor("mouse fisik (gerak/klik/gulir)")
            MouseDiag.actGeneric++
            MouseDiag.once(MouseDiag.ACT_GENERIC, event)
            MouseDiag.combo(MouseDiag.COMBO_GENERIC, event.actionMasked, event.buttonState)
            // Menu game: tombol dan gulir mouse dikirim dari sini, sebelum Compose (lihat MenuMouse).
            MenuMouse.onGeneric(event)
        }
        return super.dispatchGenericMotionEvent(event)
    }

    /**
     * Mouse/touchpad yang dilaporkan sebagai trackball (gerakan relatif, bukan hover absolut) tidak
     * lewat jalur hover maupun pointer capture. Tanpa penanganan ini Android mengubahnya menjadi
     * tombol panah, jadi kursor diam tapi fokus menu berpindah. Di sini gerakannya diteruskan sebagai
     * mouse: delta kamera saat game menangkap kursor, selain itu menggeser kursor menu.
     * Hanya berjalan saat ada event; tanpa alokasi dan tanpa polling.
     */
    override fun dispatchTrackballEvent(event: MotionEvent): Boolean {
        if (event.source and InputDevice.SOURCE_CLASS_TRACKBALL == 0) {
            return super.dispatchTrackballEvent(event)
        }
        if (event.actionMasked == MotionEvent.ACTION_MOVE) {
            MouseDiag.trackballEvents++
            MouseDiag.once(MouseDiag.TRACKBALL, event)
            hideControlsFor("trackball/touchpad")
            val s = SettingsManager.settings.value
            if (ZLBridgeStates.cursorMode.value == CURSOR_DISABLED) {
                val sens = s.captureSensitivity / 100f
                CallbackBridge.sendCursorDelta(event.x * sens, event.y * sens)
            } else {
                val sens = s.cursorSensitivity / 100f
                GamepadRouter.cursorMover?.invoke(event.x * sens, event.y * sens)
            }
        }
        // Ditelan semua (gerak/klik): jangan biarkan Android membuat tombol panah dari event ini.
        return true
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (event.isFromSource(InputDevice.SOURCE_MOUSE) || event.isFromSource(InputDevice.SOURCE_MOUSE_RELATIVE)) {
            hideControlsFor("mouse fisik (sentuhan dari sumber mouse)")
            MouseDiag.actTouch++
            MouseDiag.once(MouseDiag.ACT_TOUCH, event)
            MouseDiag.combo(MouseDiag.COMBO_TOUCH, event.actionMasked, event.buttonState)
            // Menu game: klik dan seret mouse dikirim dari sini, sebelum Compose (lihat MenuMouse).
            MenuMouse.onTouch(event, gameComposeView)
        } else {
            TouchDiag.onTouch(event)
        }
        return super.dispatchTouchEvent(event)
    }

    private fun startGameJVM() {
        thread(name = "Amber-JVM-Thread") {
            try {
                val nativeLibDir = applicationInfo.nativeLibraryDir
                val runtimeHome = File(runtimeHomePath)
                val gameDir = File(gameDirPath)
                val assetsDir = File(assetsDirPath)

                liveLogs.add("[AmberLauncher] Menyiapkan environment JVM...")

                val activeSettings = SettingsManager.settings.value
                val (targetWidth, targetHeight) = getScaledDisplayDimensions()

                // Jarak pandang awal mengikuti RAM HP. HP 4 GB ke bawah tetap 2 chunk seperti biasa;
                // HP yang lebih besar mendapat nilai lebih lega. Hanya dipakai bila options.txt belum
                // punya nilainya (pertama kali instance dijalankan), jadi pilihan pemain tidak ditimpa.
                val totalRamForOptions = SettingsManager.getTotalDeviceMemoryMb(this@GameActivity)
                val defaultRenderDistance = when {
                    totalRamForOptions >= 7000 -> "6"
                    totalRamForOptions >= 5000 -> "4"
                    else -> "2"
                }

                // Setup & Optimize Minecraft options.txt (Zalith pure behavior)
                MCOptions.setup(this@GameActivity, gameDir)
                MCOptions.apply {
                    set("fullscreen", "false")
                    set("touchscreen", "false")
                    set("options.narrator", "0")
                    set("narrator", "0")

                    // Ensure default low-end mobile performance options if enabled in settings
                    if (activeSettings.autoOptimizeMinecraft) {
                        if (!containsKey("clouds")) set("clouds", "false")
                        if (!containsKey("renderClouds")) set("renderClouds", "false")
                        if (!containsKey("entityShadows")) set("entityShadows", "false")
                        if (!containsKey("renderDistance")) set("renderDistance", defaultRenderDistance)
                        if (!containsKey("simulationDistance")) set("simulationDistance", "5")
                        // Pilihan grafis paling hemat (daun tanpa transparansi, partikel minimal, tanpa
                        // pencampuran warna bioma, entitas jauh dikurangi). Hanya diisi bila belum ada,
                        // jadi pilihan pemain di dalam game tidak pernah ditimpa; kunci yang tidak
                        // dikenal versi lama diabaikan Minecraft.
                        if (!containsKey("graphicsMode")) set("graphicsMode", "0")
                        if (!containsKey("particles")) set("particles", "2")
                        if (!containsKey("biomeBlendRadius")) set("biomeBlendRadius", "0")
                        if (!containsKey("entityDistanceScaling")) set("entityDistanceScaling", "0.5")
                    }

                    set("overrideWidth", "$targetWidth")
                    set("overrideHeight", "$targetHeight")
                    save()
                }
                if (GlErrorPolicy.hasBackendChoice(mcVersion)) {
                    @Suppress("DEPRECATION")
                    val displayRotation = try { windowManager.defaultDisplay.rotation * 90 } catch (_: Throwable) { -1 }
                    LoggerBridge.append("▷ [Graphics] preferredGraphicsBackend=${MCOptions.get("preferredGraphicsBackend") ?: "(belum ada)"}, permukaan game=${if (useTextureView) "TextureView" else "SurfaceView"}, renderer=${activeSettings.selectedRenderer}, rotasi layar=${displayRotation} derajat")
                }
                LoggerBridge.append("▷ [MCOptions] Minecraft options verified (res=${targetWidth}x${targetHeight}, autoOptimize=${activeSettings.autoOptimizeMinecraft})")
                LoggerBridge.append("▷ [Opsi game] ${com.israadev.nuxlauncher.core.perf.GameDiag.effectiveOptions()}")
                LoggerBridge.append("▷ [Cache shader] mulai: ${com.israadev.nuxlauncher.core.perf.GameDiag.shaderCacheSummary(this)}")

                // Verify & Ensure OpenJDK Runtime is fully installed
                if (!com.israadev.nuxlauncher.core.runtime.JavaRuntimeManager.isRuntimeInstalled(this@GameActivity, runtimeName)) {
                    liveLogs.add("[Amber Runtime] Mempersiapkan OpenJDK ($runtimeName)...")
                    LoggerBridge.append("▷ [Amber Runtime] Runtime $runtimeName missing or incomplete, extracting from assets...")
                    val extRes = kotlinx.coroutines.runBlocking {
                        com.israadev.nuxlauncher.core.runtime.JavaRuntimeManager.extractRuntime(this@GameActivity, runtimeName) { msg ->
                            liveLogs.add("[Amber Runtime] $msg")
                            LoggerBridge.append("▷ [Amber Runtime] $msg")
                        }
                    }
                    if (extRes.isFailure) {
                        val errMsg = extRes.exceptionOrNull()?.message ?: "Extraction failed"
                        liveLogs.add("[ERROR] Gagal mengekstrak OpenJDK $runtimeName: $errMsg")
                        LoggerBridge.append("[ERROR] Gagal mengekstrak OpenJDK: $errMsg")
                        throw Exception("Gagal menyiapkan OpenJDK ($runtimeName): $errMsg")
                    }
                    liveLogs.add("[Amber Runtime] OpenJDK ($runtimeName) siap digunakan!")
                }

                // Combined Library Path (Include Java runtime libraries for pojavexec dlopen)
                val javaLibDir = File(runtimeHome, "lib")
                val javaServerDir = File(runtimeHome, "lib/server")
                val javaJliDir = File(runtimeHome, "lib/jli")

                val javaLibPaths = listOf(javaLibDir, javaServerDir, javaJliDir)
                    .filter { it.exists() }
                    .map { it.absolutePath }

                // Resolve Selected Graphics Renderer
                try {
                    com.israadev.nuxlauncher.core.renderer.NuxRendererPluginManager.scanPlugins(this)
                } catch (e: Throwable) {
                    LoggerBridge.append("▷ [Renderer] Plugin scan error: ${e.message}")
                }

                val targetRenderer = NuxRendererRegistry.resolveRenderer(
                    selectedId = activeSettings.selectedRenderer,
                    mcVersion = mcVersion,
                    nativeLibDir = File(nativeLibDir),
                    context = this
                )
                // LTW hanya menerjemahkan OpenGL (tanpa Vulkan). Minecraft 26.x yang belum punya pilihan backend di
                // options.txt memilih sendiri, dan dari 26.4 yang bawaannya Vulkan: di HP tanpa Vulkan game gagal
                // dimulai. Untuk LTW diisi OpenGL; pilihan yang sudah ada di options.txt tidak pernah diubah.
                if (targetRenderer.id == NuxRendererRegistry.RENDERER_LTW.id &&
                    GlErrorPolicy.hasBackendChoice(mcVersion) &&
                    !MCOptions.containsKey("preferredGraphicsBackend")
                ) {
                    MCOptions.set("preferredGraphicsBackend", "\"opengl\"")
                    MCOptions.save()
                    LoggerBridge.append("\u25B7 [Renderer] LTW: preferredGraphicsBackend diisi \"opengl\" (belum ada di options.txt)")
                }
                val rendererId = targetRenderer.rendererId
                val rendererSoName = targetRenderer.libraryName

                LoggerBridge.append("▷ [Renderer] Active Backend: ${targetRenderer.displayName} ($rendererId)")
                LoggerBridge.append("▷ [Renderer] Library: $rendererSoName, Selection: ${activeSettings.selectedRenderer}, IsPlugin: ${targetRenderer.isPlugin}")
                graphicsSummary = "${targetRenderer.displayName} ($rendererId, $rendererSoName), " +
                    "backend=${MCOptions.get("preferredGraphicsBackend") ?: "-"}, " +
                    "surface=${if (useTextureView) "TextureView" else "SurfaceView"}"

                val runtimeHomeStr = runtimeHome.absolutePath
                // Ditentukan dari bitness proses ini (bukan daftar ABI HP): APK 32-bit di HP 64-bit
                // tetap perlu /system/lib, bukan /system/lib64.
                val libDirName = if (android.os.Process.is64Bit()) "lib64" else "lib"

                // Plugin native library (Distant Horizons dkk). Hasil pemindaian di atas sudah memuatnya, jadi ini
                // hanya membaca daftar di memori. Tanpa plugin terpasang rencananya kosong dan tidak ada yang berubah.
                val nativePlan = com.israadev.nuxlauncher.core.plugin.NativePluginManager.planFor(
                    mcVersion, activeSettings.disabledNativePlugins
                )
                nativePlan.active.forEach {
                    LoggerBridge.append("▷ [Plugin Native] ${it.displayName} (${it.packageName}): ${it.nativeLibDir}")
                }
                nativePlan.skipped.forEach { LoggerBridge.append("▷ [Plugin Native] dilewati - $it") }

                // 1. Runtime linker library path (Dipakai oleh ZLBridge.setLdLibraryPath untuk memperbarui Android Bionic Linker)
                val runtimeLdPaths = mutableListOf<String>()
                if (targetRenderer.isPlugin && !targetRenderer.pluginNativePath.isNullOrBlank()) {
                    runtimeLdPaths.add(targetRenderer.pluginNativePath!!)
                }
                // Deteksi subdirektori arsitektur Java 8 (misal lib/aarch64/)
                val archSubDir = listOf("aarch64", "aarch32", "arm", "i386", "amd64", "x86_64")
                    .map { File("$runtimeHomeStr/lib", it) }
                    .firstOrNull { it.exists() && it.isDirectory }

                if (archSubDir != null) {
                    runtimeLdPaths.add("${archSubDir.absolutePath}/jli")
                    runtimeLdPaths.add("${archSubDir.absolutePath}/server")
                    runtimeLdPaths.add("${archSubDir.absolutePath}/client")
                    runtimeLdPaths.add(archSubDir.absolutePath)
                }

                runtimeLdPaths.add("$runtimeHomeStr/lib/jli")
                if (File("$runtimeHomeStr/jre").exists()) {
                    runtimeLdPaths.add("$runtimeHomeStr/jre/lib/server")
                    runtimeLdPaths.add("$runtimeHomeStr/jre/lib")
                } else {
                    runtimeLdPaths.add("$runtimeHomeStr/lib/server")
                    runtimeLdPaths.add("$runtimeHomeStr/lib")
                }
                if (lwjglNativesDirPath.isNotBlank()) runtimeLdPaths.add(lwjglNativesDirPath)
                runtimeLdPaths.add(nativeLibDir)
                // Setelah folder milik launcher: pustaka launcher (mis. libc++_shared) tidak boleh tertimpa
                // salinan di dalam plugin, tapi pustaka unik plugin tetap ditemukan lewat linker.
                runtimeLdPaths.addAll(nativePlan.libPaths)
                runtimeLdPaths.add("/system/$libDirName")
                runtimeLdPaths.add("/vendor/$libDirName")
                runtimeLdPaths.add("/vendor/$libDirName/hw")
                runtimeLdPaths.add("/system_ext/$libDirName")

                val runtimeLdLibraryPath = runtimeLdPaths.distinct().joinToString(":")
                ZLBridge.setLdLibraryPath(runtimeLdLibraryPath)

                // 2. Game LD_LIBRARY_PATH (Identik dengan ZalithLauncher2 getLibraryPath() - JANGAN SAMPAI ADA FOLDER JRE lib/server / lib/jli!)
                // Jika LD_LIBRARY_PATH mengandung 'lib/server' atau 'lib/client', OpenJDK libjli.so akan mengira perlu re-exec
                // dan memanggil execve(bin/java) yang otomatis ditolak Android kernel (Permission denied)!
                val gameLdPaths = mutableListOf<String>()
                if (lwjglNativesDirPath.isNotBlank()) gameLdPaths.add(lwjglNativesDirPath)
                gameLdPaths.add("/system/$libDirName")
                gameLdPaths.add("/vendor/$libDirName")
                gameLdPaths.add("/vendor/$libDirName/hw")
                gameLdPaths.add("/system_ext/$libDirName")
                if (targetRenderer.isPlugin && !targetRenderer.pluginNativePath.isNullOrBlank()) {
                    gameLdPaths.add(targetRenderer.pluginNativePath!!)
                }
                // Folder pustaka Android untuk mod (mis. Yes Steve Model). Mod mengetahuinya lewat env
                // MOD_ANDROID_RUNTIME (sama seperti ZalithLauncher 2); folder ini kosong sampai mod mengisinya.
                val modRuntimeDir = getDir("runtime_mod", MODE_PRIVATE)
                gameLdPaths.add(modRuntimeDir.absolutePath)
                gameLdPaths.add(nativeLibDir)
                // Plugin native library: dipakai System.loadLibrary mod (java.library.path) dan dlopen via nama.
                gameLdPaths.addAll(nativePlan.libPaths)
                val gameLdLibraryPath = gameLdPaths.distinct().joinToString(":")

                val glLibPath = if (targetRenderer.isPlugin && !targetRenderer.pluginNativePath.isNullOrBlank()) {
                    if (rendererSoName.startsWith("/")) rendererSoName else "${targetRenderer.pluginNativePath}/$rendererSoName"
                } else {
                    "$nativeLibDir/$rendererSoName"
                }

                val actualPojavRenderer = when {
                    rendererId.startsWith("opengles") -> rendererId
                    rendererId.startsWith("vulkan") -> rendererId
                    rendererId.startsWith("gallium") -> rendererId
                    rendererId == "custom_gallium" -> rendererId
                    else -> "opengles3"
                }
                Os.setenv("POJAV_NATIVEDIR", nativeLibDir, true)
                Os.setenv("POJAV_RENDERER", actualPojavRenderer, true)
                Os.setenv("POJAV_SDL_REUSE_WINDOW", "1", true)
                Os.setenv("SDL_OPENGL_LIBRARY", glLibPath, true)

                // Apply renderer specific environment variables
                targetRenderer.envVariables.forEach { (k, v) ->
                    Os.setenv(k, v, true)
                }

                // Apply Renderer V2 Environment Variables (persis Zalith fclPlugin_V2 & MobileGlues)
                try {
                    val v2Envs = com.israadev.nuxlauncher.core.renderer.v2.NuxRendererV2Manager.getEffectiveEnv(targetRenderer)
                    v2Envs.forEach { (k, v) ->
                        Os.setenv(k, v, true)
                        LoggerBridge.append("▷ [Renderer V2 Env] $k = $v")
                    }
                } catch (e: Exception) {
                    LoggerBridge.append("▷ [Renderer V2 Env Warning] Gagal menginjeksi V2 env: ${e.message}")
                }
                // MobileGlues hanya membaca config.json (cache shader dan lain-lain) bila launcher dikenalnya.
                // Tanpa MG_DIR_PATH ia berkata "Unsupported launcher detected" dan memaksa semua ke bawaan, termasuk
                // cache terjemahan shader mati. Bila MG_DIR_PATH sudah diisi renderer/plugin, itu dihormati.
                try {
                    if (activeSettings.mobileGluesConfig &&
                        MobileGluesConfig.isMobileGlues(rendererSoName) &&
                        Os.getenv(MobileGluesConfig.ENV_DIR).isNullOrBlank()
                    ) {
                        val mgDir = MobileGluesConfig.prepare(this@GameActivity, File(glLibPath))
                        if (mgDir != null) {
                            Os.setenv(MobileGluesConfig.ENV_DIR, mgDir.absolutePath, true)
                            LoggerBridge.append("▷ [MobileGlues] Config launcher dipakai: ${mgDir.absolutePath}")
                        } else {
                            LoggerBridge.append("▷ [MobileGlues Warning] Config launcher tidak bisa disiapkan, MobileGlues memakai bawaannya")
                        }
                    }
                } catch (e: Throwable) {
                    LoggerBridge.append("▷ [MobileGlues Warning] Config launcher dilewati: ${e.message}")
                }
                try {
                    Os.getenv("MG_DIR_PATH")?.takeIf { it.isNotBlank() }?.let { GameLogArchive.noteMgDir(this@GameActivity, it) }
                } catch (_: Throwable) {}

                // Minecraft 26.x memeriksa glGetError saat membuat backend OpenGL. "LIBGL_NOERROR=1"
                // (bawaan Krypton/GL4ES demi kecepatan) membuatnya selalu menjawab "tanpa galat" dan
                // game berhenti dengan "glGetError mismatch". Matikan hanya untuk versi itu.
                if (GlErrorPolicy.needsRealGlError(mcVersion)) {
                    Os.setenv("LIBGL_NOERROR", "0", true)
                    LoggerBridge.append("▷ [Renderer] Minecraft $mcVersion memeriksa glGetError: LIBGL_NOERROR dimatikan")
                }

                // Pastikan flag GLSL & Extension compatibility selalu aktif untuk non-GL4ES renderers
                // (Standar kompatibilitas Zalith Launcher 2 untuk MobileGL, Zink, Mesa, dan Custom Renderer)
                val isPureLegacyGl4es = targetRenderer.id == "gl4es" || targetRenderer.rendererId == "opengles2"
                if (!isPureLegacyGl4es) {
                    Os.setenv("allow_higher_compat_version", "true", true)
                    Os.setenv("allow_glsl_extension_directive_midshader", "true", true)
                    Os.setenv("force_glsl_extensions_warn", "true", true)
                    LoggerBridge.append("▷ [GLSL Compat] Injected allow_glsl_extension_directive_midshader=true, allow_higher_compat_version=true, force_glsl_extensions_warn=true")
                }

                // Apply EGL specific library path if specified (full absolute path for plugins)
                val eglPath = if (!targetRenderer.eglName.isNullOrBlank()) {
                    val rawEgl = targetRenderer.eglName!!
                    if (rawEgl.startsWith("/")) rawEgl
                    else if (targetRenderer.isPlugin && !targetRenderer.pluginNativePath.isNullOrBlank()) "${targetRenderer.pluginNativePath}/$rawEgl"
                    else "$nativeLibDir/$rawEgl"
                } else null

                if (!eglPath.isNullOrBlank()) {
                    Os.setenv("POJAVEXEC_EGL", eglPath, true)
                    Os.setenv("SDL_EGL_LIBRARY", eglPath, true)
                }

                // Apply Vulkan / Zink / Graphics API settings
                if (activeSettings.zinkPreferSystemDriver) {
                    Os.setenv("POJAV_ZINK_PREFER_SYSTEM_DRIVER", "1", true)
                    LoggerBridge.append("▷ [Renderer Config] POJAV_ZINK_PREFER_SYSTEM_DRIVER=1")
                }
                if (activeSettings.vsyncInZink) {
                    Os.setenv("POJAV_VSYNC_IN_ZINK", "1", true)
                    LoggerBridge.append("▷ [Renderer Config] POJAV_VSYNC_IN_ZINK=1")
                }
                if (activeSettings.graphicsApi != "DEFAULT") {
                    Os.setenv("POJAV_GRAPHICS_API", activeSettings.graphicsApi, true)
                    LoggerBridge.append("▷ [Renderer Config] POJAV_GRAPHICS_API=${activeSettings.graphicsApi}")
                }
                if (activeSettings.vulkanDriver != "auto" && activeSettings.vulkanDriver.isNotBlank()) {
                    Os.setenv("POJAV_VULKAN_DRIVER", activeSettings.vulkanDriver, true)
                    LoggerBridge.append("▷ [Renderer Config] POJAV_VULKAN_DRIVER=${activeSettings.vulkanDriver}")
                }

                // Pre-dlopen plugin libraries from the plugin's own directory ONLY
                if (targetRenderer.isPlugin && !targetRenderer.pluginNativePath.isNullOrBlank()) {
                    val pluginDir = File(targetRenderer.pluginNativePath)

                    // Muat dulu dependensi pustaka plugin (mis. libSDL3.so). Pustaka di folder aplikasi
                    // plugin tidak bisa menemukannya sendiri, dan game berhenti dengan
                    // "dlopen failed: library libSDL3.so not found". Setelah dimuat lewat path lengkap,
                    // Android mengenalinya berdasarkan nama. Folder launcher dicari lebih dulu supaya
                    // SDL3 yang dipakai plugin sama dengan yang dipakai integrasi SDL launcher.
                    var preloadedDeps: Set<String> = emptySet()
                    try {
                        val depDirs = listOf(File(nativeLibDir), pluginDir)
                        val depRoots = listOfNotNull(File(glLibPath), eglPath?.let { File(it) })
                            .filter { it.isFile }
                        val deps = depRoots.flatMap { ElfDeps.loadOrder(it, depDirs) }.distinct()
                        preloadedDeps = deps.map { it.name }.toSet()
                        deps.forEach { dep ->
                            val ok = try { ZLBridge.dlopen(dep.absolutePath) } catch (e: Throwable) { false }
                            LoggerBridge.append(
                                if (ok) "▷ [Plugin Dependency] ${dep.name} dimuat dari ${dep.parent}"
                                else "▷ [Plugin Dependency Warning] ${dep.name} gagal dimuat"
                            )
                        }
                    } catch (e: Throwable) {
                        LoggerBridge.append("▷ [Plugin Dependency Warning] ${e.message}")
                    }

                    targetRenderer.dlopenLibs.forEach { dlName ->
                        val dlFile = File(pluginDir, dlName)
                        // Yang sudah dimuat sebagai dependensi tidak dimuat lagi dari folder plugin
                        // (salinan kedua dengan nama sama akan menjadi pustaka terpisah).
                        if (dlName !in preloadedDeps && dlFile.exists()) {
                            try {
                                ZLBridge.dlopen(dlFile.absolutePath)
                                LoggerBridge.append("▷ [Plugin DLOPEN] $dlName")
                            } catch (e: Throwable) {
                                LoggerBridge.append("▷ [Plugin DLOPEN Warning] $dlName: ${e.message}")
                            }
                        }
                    }
                    val targetSo = File(glLibPath)
                    if (targetSo.exists()) {
                        try {
                            if (ZLBridge.dlopen(targetSo.absolutePath)) {
                                LoggerBridge.append("▷ [Plugin GL Loaded] ${targetSo.absolutePath}")
                            } else {
                                LoggerBridge.append("▷ [Plugin GL Warning] ${targetRenderer.libraryName}: dlopen gagal (dependensi tidak ditemukan?)")
                            }
                        } catch (e: Throwable) {
                            LoggerBridge.append("▷ [Plugin GL Warning] ${targetRenderer.libraryName}: ${e.message}")
                        }
                    }
                    if (!eglPath.isNullOrBlank() && eglPath != glLibPath) {
                        val eglFile = File(eglPath)
                        if (eglFile.exists()) {
                            try {
                                ZLBridge.dlopen(eglFile.absolutePath)
                                LoggerBridge.append("▷ [Plugin EGL Loaded] ${eglFile.absolutePath}")
                            } catch (e: Throwable) {
                                LoggerBridge.append("▷ [Plugin EGL Warning]: ${e.message}")
                            }
                        }
                    }
                }

                // Mesa GLSL Cache Directory
                if (rendererId.startsWith("gallium") || rendererId.contains("zink")) {
                    Os.setenv("MESA_GLSL_CACHE_DIR", cacheDir.absolutePath, true)
                }
                Os.setenv("JAVA_HOME", runtimeHome.absolutePath, true)
                Os.setenv("HOME", gameDir.absolutePath, true)
                Os.setenv("TMPDIR", cacheDir.absolutePath, true)
                Os.setenv("PATH", "${runtimeHome.absolutePath}/bin:" + (Os.getenv("PATH") ?: "/system/bin"), true)
                Os.setenv("LD_LIBRARY_PATH", gameLdLibraryPath, true)
                Os.setenv("AWTSTUB_WIDTH", "$targetWidth", true)
                Os.setenv("AWTSTUB_HEIGHT", "$targetHeight", true)
                Os.setenv("ALSOFT_DRIVERS", "opensl", true)
                Os.setenv("MOD_ANDROID_RUNTIME", modRuntimeDir.absolutePath, true)

                // Mod TouchController: socket harus sudah dikenal lewat env sebelum JVM berjalan.
                // Tanpa modnya, tidak ada yang dibuat sama sekali (tanpa thread, socket, atau penelusuran).
                if (activeSettings.touchControllerEnabled && TouchControllerSupport.isModInstalled(installedMods)) {
                    val socketName = TouchControllerSupport.newSocketName()
                    val waitStart = System.currentTimeMillis()
                    val bridge = TouchControllerBridge.start(
                        socketName = socketName,
                        scanner = TouchControllerBridge.ClassScanner { DexClassScanner.find(this@GameActivity, it) },
                        log = { LoggerBridge.append("▷ $it") },
                        // Sentuhan baru diteruskan ke mod setelah modnya benar-benar tersambung;
                        // sebelum itu (dan bila tidak pernah) layar dipakai seperti biasa.
                        onConnected = { connected ->
                            val sec = (System.currentTimeMillis() - waitStart) / 1000
                            LoggerBridge.append(
                                "▷ [TouchController] Mod tersambung (${sec}s setelah dimulai): " +
                                    "sentuhan juga diteruskan ke mod, kontrol bawaan tetap aktif"
                            )
                            touchSinkState.value = connected
                        }
                    )
                    if (bridge != null) {
                        Os.setenv(TouchControllerSupport.ENV_SOCKET, socketName, true)
                        touchBridge = bridge
                    }
                }

                // Android DNS Resolver Setup (Direct match with Zalith Launcher 2 & Pojav)
                val resolvConf = File(gameDir, "resolv.conf")
                val dnsServers = buildSet {
                    try {
                        val cm = getSystemService(android.net.ConnectivityManager::class.java)
                        val activeNet = cm?.activeNetwork
                        if (activeNet != null) {
                            val lp = cm.getLinkProperties(activeNet)
                            lp?.dnsServers
                                ?.mapNotNull { it.hostAddress?.takeIf(String::isNotEmpty) }
                                ?.filterNot { it.contains(':') }
                                ?.let { addAll(it) }
                        }
                    } catch (_: Throwable) {}
                    add("1.1.1.1")
                    add("1.0.0.1")
                }
                val configText = dnsServers.joinToString(separator = "\n") { "nameserver $it" }
                runCatching {
                    if (!resolvConf.exists() || resolvConf.readText().trim() != configText.trim()) {
                        resolvConf.writeText(configText)
                    }
                    val altResolv = File(filesDir, "resolv.conf")
                    if (!altResolv.exists() || altResolv.readText().trim() != configText.trim()) {
                        altResolv.writeText(configText)
                    }
                }
                try {
                    Os.setenv("RESOLV_CONF", resolvConf.absolutePath, true)
                } catch (_: Throwable) {}

                // Pre-dlopen Java Runtime core libraries (Identical to Zalith Launcher 2 dlopenJavaRuntime)
                val isJava8 = File(runtimeHome, "jre").exists() || File(runtimeHome, "lib/rt.jar").exists() || File(runtimeHome, "lib/rt.jar.pack").exists()
                val rtLibDir = if (File(runtimeHome, "jre/lib").exists()) File(runtimeHome, "jre/lib") else File(runtimeHome, "lib")
                val archLibDir = listOf("aarch64", "aarch32", "arm", "i386", "amd64", "x86_64")
                    .map { File(rtLibDir, it) }
                    .firstOrNull { it.exists() && it.isDirectory } ?: rtLibDir

                val rtJliDir = when {
                    File(rtLibDir, "jli/libjli.so").exists() -> File(rtLibDir, "jli")
                    File(archLibDir, "jli/libjli.so").exists() -> File(archLibDir, "jli")
                    else -> rtLibDir
                }
                val rtJvmDir = when {
                    File(rtLibDir, "server/libjvm.so").exists() -> File(rtLibDir, "server")
                    File(rtLibDir, "client/libjvm.so").exists() -> File(rtLibDir, "client")
                    File(archLibDir, "server/libjvm.so").exists() -> File(archLibDir, "server")
                    File(archLibDir, "client/libjvm.so").exists() -> File(archLibDir, "client")
                    else -> rtLibDir
                }

                val essentialLibs = listOf(
                    File(rtJliDir, "libjli.so"),
                    File(rtJvmDir, "libjvm.so"),
                    File(rtLibDir, "libfreetype.so"),
                    File(archLibDir, "libfreetype.so"),
                    File(rtLibDir, "libverify.so"),
                    File(archLibDir, "libverify.so"),
                    File(rtLibDir, "libjava.so"),
                    File(archLibDir, "libjava.so"),
                    File(rtLibDir, "libnet.so"),
                    File(archLibDir, "libnet.so"),
                    File(rtLibDir, "libnio.so"),
                    File(archLibDir, "libnio.so"),
                    File(rtLibDir, "libawt.so"),
                    File(archLibDir, "libawt.so"),
                    File(rtLibDir, "libawt_headless.so"),
                    File(archLibDir, "libawt_headless.so"),
                    File(rtLibDir, "libfontmanager.so"),
                    File(archLibDir, "libfontmanager.so")
                )
                essentialLibs.forEach { so ->
                    if (so.exists()) {
                        try {
                            ZLBridge.dlopen(so.absolutePath)
                            LoggerBridge.append("▷ [Pre-dlopen] Loaded ${so.name}")
                        } catch (e: Throwable) {
                            LoggerBridge.append("▷ [Pre-dlopen Warning] ${so.name}: ${e.message}")
                        }
                    }
                }

                // Pre-dlopen all remaining runtime shared libraries (.so) as Zalith does
                runtimeHome.walkTopDown().filter { it.isFile && it.name.endsWith(".so") }.forEach { so ->
                    try {
                        ZLBridge.dlopen(so.absolutePath)
                    } catch (_: Throwable) {}
                }

                // Pre-dlopen OpenAL engine (Matches Zalith dlopenEngine)
                val openalFile = File(nativeLibDir, "libopenal.so")
                if (openalFile.exists()) {
                    try {
                        ZLBridge.dlopen(openalFile.absolutePath)
                        LoggerBridge.append("▷ [Pre-dlopen] Loaded libopenal.so")
                    } catch (_: Throwable) {}
                }

                // Pre-dlopen internal renderer ONLY if NOT a plugin (prevents overriding plugin libraries with internal ones)
                if (!targetRenderer.isPlugin) {
                    try {
                        val rendererFile = File(nativeLibDir, rendererSoName)
                        if (rendererFile.exists()) {
                            ZLBridge.dlopen(rendererFile.absolutePath)
                            LoggerBridge.append("▷ [Pre-dlopen] Loaded internal renderer: $rendererSoName")
                        } else {
                            LoggerBridge.append("▷ [Pre-dlopen Warning] Renderer file not found: $rendererSoName")
                        }
                    } catch (e: Throwable) {
                        LoggerBridge.append("▷ [Pre-dlopen Warning] Renderer $rendererSoName: ${e.message}")
                    }

                    if (!eglPath.isNullOrBlank() && eglPath != glLibPath) {
                        val eglFile = File(eglPath)
                        if (eglFile.exists()) {
                            try {
                                ZLBridge.dlopen(eglFile.absolutePath)
                                LoggerBridge.append("▷ [Pre-dlopen] Loaded internal EGL: ${eglFile.name}")
                            } catch (_: Throwable) {}
                        }
                    }
                }

                // Pre-dlopen SPIRV-Cross if available
                val spirvLibFile = File(nativeLibDir, "libspirv-cross-c-shared.so")
                if (spirvLibFile.exists()) {
                    try {
                        ZLBridge.dlopen(spirvLibFile.absolutePath)
                        LoggerBridge.append("▷ [Pre-dlopen] Loaded libspirv-cross-c-shared.so")
                    } catch (e: Throwable) {
                        LoggerBridge.append("▷ [Pre-dlopen Warning] spirv: ${e.message}")
                    }
                }

                // Pre-dlopen LWJGL natives
                if (lwjglNativesDirPath.isNotBlank()) {
                    val lwjglDir = File(lwjglNativesDirPath)
                    listOf("liblwjgl.so", "liblwjgl_opengl.so", "liblwjgl_stb.so", "liblwjgl_tinyfd.so", "libfreetype.so", "libshaderc.so", "liblwjgl_vma.so", "libspirv-cross.so").forEach { libName ->
                        val so = File(lwjglDir, libName)
                        if (so.exists()) {
                            try {
                                ZLBridge.dlopen(so.absolutePath)
                                LoggerBridge.append("▷ [Pre-dlopen] Loaded ${so.name}")
                            } catch (e: Throwable) {
                                LoggerBridge.append("▷ [Pre-dlopen Warning] ${so.name}: ${e.message}")
                            }
                        }
                    }
                }

                ZLBridge.setupExitMethod(this@GameActivity)
                ZLBridge.initializeGameExitHook()
                ZLBridge.chdir(gameDir.absolutePath)

                // Build JVM Launch Arguments
                val effectiveLwjglDir = if (lwjglNativesDirPath.isNotBlank()) lwjglNativesDirPath else nativeLibDir
                val freetypeLib = if (lwjglNativesDirPath.isNotBlank() && File(lwjglNativesDirPath, "libfreetype.so").exists()) {
                    File(lwjglNativesDirPath, "libfreetype.so").absolutePath
                } else {
                    "$nativeLibDir/libfreetype.so"
                }

                val spirvLibPath = if (lwjglNativesDirPath.isNotBlank() && File(lwjglNativesDirPath, "libspirv-cross.so").exists()) {
                    File(lwjglNativesDirPath, "libspirv-cross.so").absolutePath
                } else if (File(nativeLibDir, "libspirv-cross-c-shared.so").exists()) {
                    File(nativeLibDir, "libspirv-cross-c-shared.so").absolutePath
                } else {
                    "libspirv-cross-c-shared.so"
                }

                // Pastikan permission executable (0755) pada bin/java dan runtime native libraries
                // (hanya dikerjakan penuh sekali per instalasi runtime; selanjutnya cukup cek satu penanda)
                com.israadev.nuxlauncher.core.runtime.JavaRuntimeManager.ensureExecutablePermissionsOnce(runtimeHome)

                val jvmArgs = mutableListOf<String>()
                jvmArgs.add("${runtimeHome.absolutePath}/bin/java")
                jvmArgs.add("-Djava.home=${runtimeHome.absolutePath}")
                jvmArgs.add("-Djava.io.tmpdir=${cacheDir.absolutePath}")
                jvmArgs.add("-Djava.library.path=$gameLdLibraryPath")
                jvmArgs.add("-Dorg.lwjgl.librarypath=$effectiveLwjglDir")
                jvmArgs.add("-Dorg.lwjgl.opengl.libname=$glLibPath")
                jvmArgs.add("-Dorg.lwjgl.openal.libname=$nativeLibDir/libopenal.so")
                jvmArgs.add("-Dorg.lwjgl.vulkan.libname=libvulkan.so")
                jvmArgs.add("-Dorg.lwjgl.freetype.libname=$freetypeLib")
                jvmArgs.add("-Dorg.lwjgl.spvc.libname=$spirvLibPath")
                jvmArgs.add("-Dorg.lwjgl.spvc.defaultname=spirv-cross-c-shared")
                jvmArgs.add("-Dorg.lwjgl.system.allocator=system")
                // JNA bawaan Minecraft <= 1.20.4 menolak libjnidispatch bawaan aplikasi (native 7.x): pakai yang cocok lebih dulu.
                val jnaDir = JnaNatives.prepare(
                    root = File(filesDir, "components/jna"),
                    classpath = classpath,
                    extraArgs = extraJvmArgs,
                    is64Bit = android.os.Process.is64Bit(),
                    assetVersion = { assets.open("runtimes/jna/version").bufferedReader().use { it.readText().trim() } },
                    openZip = { assets.open("runtimes/jna/jna-arm64.zip") }
                )
                if (jnaDir != null) LoggerBridge.append("\u25B7 [JNA] Memakai libjnidispatch untuk JNA ${jnaDir.name}")
                jvmArgs.add("-Djna.boot.library.path=" + (jnaDir?.let { it.absolutePath + File.pathSeparator } ?: "") + nativeLibDir)
                jvmArgs.add("-Dglfwstub.windowWidth=$targetWidth")
                jvmArgs.add("-Dglfwstub.windowHeight=$targetHeight")
                jvmArgs.add("-Dglfwstub.initEgl=false")
                jvmArgs.add("-Dos.name=Linux")
                jvmArgs.add("-Dos.version=Android-${Build.VERSION.RELEASE}")
                jvmArgs.add("-Duser.home=${gameDir.parentFile?.absolutePath ?: gameDir.absolutePath}")
                jvmArgs.add("-Dnet.minecraft.clientmodname=AmberLauncher")
                jvmArgs.add("-Dlog4j2.formatMsgNoLookups=true")
                jvmArgs.add("-Djava.rmi.server.useCodebaseOnly=true")
                jvmArgs.add("-Dcom.sun.jndi.rmi.object.trustURLCodebase=false")
                jvmArgs.add("-Dcom.sun.jndi.cosnaming.object.trustURLCodebase=false")
                jvmArgs.add("-Dfml.earlyprogresswindow=false")
                jvmArgs.add("-Dfml.ignoreInvalidMinecraftCertificates=true")
                jvmArgs.add("-Dfml.ignorePatchDiscrepancies=true")
                jvmArgs.add("-Dloader.disable_forked_guis=true")
                jvmArgs.add("-Djdk.lang.Process.launchMechanism=FORK")
                jvmArgs.add("-Dsodium.checks.issue2561=false")
                jvmArgs.add("-Dfile.encoding=UTF-8")
                jvmArgs.add("-Dsun.stdout.encoding=UTF-8")
                jvmArgs.add("-Dsun.stderr.encoding=UTF-8")

                // High-performance Android Network & Netty Socket stabilization (Direct match with Zalith)
                jvmArgs.add("-Dext.net.resolvPath=${resolvConf.absolutePath}")
                jvmArgs.add("-Djava.net.preferIPv4Stack=true")
                jvmArgs.add("-Djava.net.preferIPv6Addresses=false")
                jvmArgs.add("-Dio.netty.native.workdir=${cacheDir.absolutePath}")
                jvmArgs.add("-Djna.tmpdir=${cacheDir.absolutePath}")
                jvmArgs.add("-Dorg.lwjgl.system.SharedLibraryExtractPath=${cacheDir.absolutePath}")
                jvmArgs.add("-Dio.netty.tryReflectionSetAccessible=true")

                // Properti sistem dari plugin native library (mis. -Dorg.sqlite.lib.path=...). Sudah disaring
                // di NativePluginManager; argumen JVM kustom pengguna di bawah tetap bisa menimpanya.
                nativePlan.jvmArgs.forEach { jvmArgs.add(it) }

                jvmArgs.add("-XX:ActiveProcessorCount=${Runtime.getRuntime().availableProcessors()}")
                // Data kinerja JVM (untuk jstat/jcmd) tidak terpakai di HP: mematikannya menghapus tugas
                // pencuplik yang bangun 20 kali per detik di thread watcher JVM. Tidak mengubah isi game.
                jvmArgs.add("-XX:-UsePerfData")

                // Satu jalur untuk semua HP (tidak ada profil per model): heap awal disamakan dengan heap
                // maksimum (GC tidak perlu membesarkan heap sedikit demi sedikit) dan, sesuai mode optimasi
                // pilihan pengguna (Auto, Performa, Default), flag GC dipasang di semua HP. Java 8 tidak diubah.
                val deviceTotalRamMb = SettingsManager.getTotalDeviceMemoryMb(this)
                var heapMaxMb = activeSettings.ramMb
                var heapInitMb = DeviceProfiles.generalInitialHeapMb(activeSettings.initialHeapMb, heapMaxMb, isJava8)
                var profileFlags: List<String> = DeviceProfiles.generalJvmFlags(
                    isJava8, activeSettings.customJvmArgs, activeSettings.generalGcMode
                )
                LoggerBridge.append(
                    "▷ [JVM] Mode optimasi: ${DeviceProfiles.normalizeGeneralGcMode(activeSettings.generalGcMode)}"
                )
                LoggerBridge.append("▷ [Perangkat] ${DeviceProfiles.describeDevice()}")
                if (!android.os.Process.is64Bit()) {
                    // Proses 32-bit hanya punya ruang alamat 3-4 GB, dan sebagian sudah terpakai
                    // pustaka dan driver grafis. Heap lebih besar dari ini membuat JVM gagal start
                    // ("Could not reserve enough space"). Tidak berlaku di APK 64-bit.
                    val heapCap32Mb = 1280
                    if (heapMaxMb > heapCap32Mb) {
                        LoggerBridge.append("▷ [JVM] Proses 32-bit: heap maksimum dibatasi $heapCap32Mb MB (diminta $heapMaxMb MB)")
                        heapMaxMb = heapCap32Mb
                    }
                    if (heapInitMb > heapMaxMb) heapInitMb = heapMaxMb
                }
                // Heap hanya sebagian memori game (JIT, driver grafis, dan tekstur memakai memori di luar heap).
                // Heap di atas ~60% RAM HP hampir pasti membuat Android mematikan game (kode 137), jadi nilai
                // tersimpan yang lebih besar dari batas slider Pengaturan dibatasi di sini. Lantai 1024 MB sama dengan slider.
                val heapCapByDeviceMb = maxOf((deviceTotalRamMb * 0.6f).toInt(), 1024)
                if (heapMaxMb > heapCapByDeviceMb) {
                    LoggerBridge.append("▷ [JVM] RAM game diminta $heapMaxMb MB, RAM HP $deviceTotalRamMb MB: heap dibatasi $heapCapByDeviceMb MB")
                    heapMaxMb = heapCapByDeviceMb
                    if (heapInitMb > heapMaxMb) heapInitMb = heapMaxMb
                }
                // Flag JIT dan metaspace (mode Auto dan Performa): mencegah GC penuh berulang karena "CodeCache GC
                // Threshold" dan "Metadata GC Threshold", yang di GC Serial membekukan game 1 sampai 3 detik.
                profileFlags = profileFlags + DeviceProfiles.jitStabilityFlags(profileFlags, activeSettings.customJvmArgs)
                LoggerBridge.append(
                    "▷ [JVM] Flag GC: ${if (profileFlags.isEmpty()) "(bawaan JVM)" else profileFlags.joinToString(" ")}"
                )
                jvmArgs.add("-Xms${heapInitMb}M")
                jvmArgs.add("-Xmx${heapMaxMb}M")
                profileFlags.forEach { jvmArgs.add(it) }
                // Log GC untuk pemantau kinerja (Java 9 ke atas; Java 8 tidak mengenal -Xlog). Berkas
                // lama dihapus dulu supaya tiap sesi mulai dari nol.
                val gcLogFile: File? = if (isJava8) null else File(cacheDir, "amber-gc.log")
                if (gcLogFile != null) {
                    gcLogFile.delete()
                    jvmArgs.add("-Xlog:gc:file=${gcLogFile.absolutePath}:uptime:filecount=0")
                }
                LoggerBridge.append(
                    "▷ [JVM] Heap awal $heapInitMb MB, maksimum $heapMaxMb MB | " +
                        "RAM HP total $deviceTotalRamMb MB, " +
                        "tersedia ${SettingsManager.getAvailableDeviceMemoryMb(this)} MB"
                )
                LoggerBridge.append(
                    "▷ [Konfigurasi] sidik=" + DeviceProfiles.configFingerprint(
                        profileFlags, heapMaxMb, heapInitMb, activeSettings.selectedRenderer,
                        activeSettings.resolutionRatio, activeSettings.generalGcMode
                    ) + " | sama di semua versi bila pengaturan performa sama"
                )
                if (activeSettings.customJvmArgs.isNotBlank()) {
                    activeSettings.customJvmArgs.split(" ")
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .forEach { jvmArgs.add(it) }
                }

                // Hanya salinan pribadi yang diekstrak dari aset aplikasi yang dipakai sebagai agent. Berkas di
                // penyimpanan bersama bisa diganti aplikasi lain, dan agent berjalan dengan hak penuh di dalam game.
                val patcherJar = File(filesDir, "components/launcher/MioLibPatcher.jar")
                if (patcherJar.exists()) {
                    jvmArgs.add("-javaagent:${patcherJar.absolutePath}")
                    LoggerBridge.append("▷ Enabled MioLibPatcher bytecode agent")
                }

                // Profil thread render: hanya mencatat ke log fungsi mana yang makan waktu frame (tiap 30 detik).
                val profilerJar = File(filesDir, "components/launcher/AmberProfiler.jar")
                if (!bareEngine && profilerJar.exists()) {
                    jvmArgs.add("-javaagent:${profilerJar.absolutePath}")
                }

                // Enable authlib-injector if using Ely.by or custom auth server
                if (!authlibInjectorPath.isNullOrBlank() && !authlibUrl.isNullOrBlank()) {
                    val authlibJar = File(authlibInjectorPath!!)
                    if (authlibJar.exists()) {
                        jvmArgs.add("-javaagent:${authlibJar.absolutePath}=$authlibUrl")
                        jvmArgs.add("-Dauthlibinjector.side=client")
                        LoggerBridge.append("▷ Enabled authlib-injector for external auth ($authlibUrl)")
                    }
                }

                if (!isJava8) {
                    jvmArgs.add("--add-opens=java.base/java.lang=ALL-UNNAMED")
                    jvmArgs.add("--add-opens=java.base/java.lang.reflect=ALL-UNNAMED")
                    jvmArgs.add("--add-opens=java.base/java.util=ALL-UNNAMED")
                    jvmArgs.add("--add-opens=java.base/java.text=ALL-UNNAMED")
                    jvmArgs.add("--add-opens=java.base/java.net=ALL-UNNAMED")
                    jvmArgs.add("--add-opens=jdk.naming.dns/com.sun.jndi.dns=ALL-UNNAMED")
                    jvmArgs.add("--add-exports=jdk.naming.dns/com.sun.jndi.dns=ALL-UNNAMED")
                    jvmArgs.add("--add-opens=java.desktop/sun.awt=ALL-UNNAMED")
                    jvmArgs.add("--add-opens=java.desktop/java.awt=ALL-UNNAMED")
                    jvmArgs.add("--add-opens=java.desktop/sun.font=ALL-UNNAMED")
                    jvmArgs.add("--add-opens=java.desktop/sun.java2d=ALL-UNNAMED")

                    if (mainClass.contains(".")) {
                        val pkg = mainClass.substring(0, mainClass.lastIndexOf("."))
                        jvmArgs.add("--add-exports")
                        jvmArgs.add("$pkg/$pkg=ALL-UNNAMED")
                    }
                }

                // Sanitasi classpath: buang duplikat dan pastikan tidak ada bentrok versi ASM jika menjalankan Fabric/Knot
                val effectiveClasspath = if (mainClass.contains("knot") || mainClass.contains("fabric")) {
                    val entries = classpath.split(File.pathSeparator).filter { it.isNotBlank() }
                    val hasModernAsm = entries.any { it.contains("org/ow2/asm") && !it.contains("/9.6/") }
                    if (hasModernAsm) {
                        entries.filterNot { it.contains("org/ow2/asm") && it.contains("/9.6/") }
                    } else {
                        entries
                    }.distinct().joinToString(File.pathSeparator)
                } else {
                    classpath.split(File.pathSeparator).filter { it.isNotBlank() }.distinct().joinToString(File.pathSeparator)
                }

                // Argumen JVM mod loader (Forge 1.17+: module path, --add-opens, -DignoreList, dst.)
                extraJvmArgs.forEach { jvmArgs.add(it) }

                jvmArgs.add("-cp")
                jvmArgs.add(effectiveClasspath)
                if (useWrapper) {
                    jvmArgs.add("mio.Wrapper")
                }
                jvmArgs.add(mainClass)
                jvmArgs.add("--username")
                jvmArgs.add(username)
                jvmArgs.add("--version")
                jvmArgs.add(mcVersion)
                jvmArgs.add("--gameDir")
                jvmArgs.add(gameDir.absolutePath)
                jvmArgs.add("--assetsDir")
                jvmArgs.add(assetsDir.absolutePath)
                jvmArgs.add("--assetIndex")
                jvmArgs.add(assetIndexId)
                jvmArgs.add("--uuid")
                jvmArgs.add(uuid)
                jvmArgs.add("--accessToken")
                jvmArgs.add(accessToken)
                jvmArgs.add("--userType")
                jvmArgs.add(userType)
                jvmArgs.add("--versionType")
                jvmArgs.add("release")
                // Argumen game mod loader (Forge: --launchTarget, --fml.*)
                extraGameArgs.forEach { jvmArgs.add(it) }

                LoggerBridge.appendTitle("JVM Launch Command")
                // Nilai setelah --accessToken tidak dicatat. Token ada di baris tersendiri, sehingga penyamar log
                // (yang bekerja per baris) tidak mengenalinya bila bentuknya bukan JWT.
                var maskNextArg = false
                jvmArgs.forEach { arg ->
                    LoggerBridge.append(if (maskNextArg) "▷ ***" else "▷ $arg")
                    maskNextArg = arg == "--accessToken"
                }

                CrashManager.onGameSessionStarted(
                    context = this,
                    instanceName = instanceName,
                    mcVersion = mcVersion,
                    rendererId = activeSettings.selectedRenderer,
                    gameDirPath = gameDir.absolutePath,
                    loader = loader,
                    loaderVersion = loaderVersion,
                    installedMods = installedMods,
                    graphicsInfo = graphicsSummary
                )
                liveLogs.add("[Amber Engine] Memulai eksekusi VMLauncher.launchJVM()...")
                // Pemantau hanya mencatat ke log tiap 30 detik; tidak mengubah apa pun pada game.
                // Uji mesin murni: tanpa pemantau sama sekali.
                val perfMonitor = if (bareEngine) null else GamePerfMonitor(this, gcLogFile)
                perfMonitor?.start()
                if (bareEngine) {
                    LoggerBridge.append("▷ [Uji] Mesin murni: pemantau kinerja, Discord, penyesuaian suhu, salinan log, dan HUD FPS dimatikan")
                }
                intent.getStringArrayListExtra(EXTRA_OPTIMIZATION_NOTES)?.forEach {
                    LoggerBridge.append("▷ [Optimasi] $it")
                }
                OptimizationPack.markLaunchStarted(gameDir)
                val exitCode = try {
                    VMLauncher.launchJVM(jvmArgs.toTypedArray())
                } finally {
                    perfMonitor?.stop()
                }
                liveLogs.add("[Amber Engine] JVM selesai dengan kode keluar: $exitCode")
                runOnUiThread {
                    handleGameExit(exitCode, false)
                }
            } catch (e: Throwable) {
                LoggerBridge.append("[ERROR JVM Launch] ${e.message}")
                e.printStackTrace()
                runOnUiThread {
                    handleGameExit(-1, false, e.stackTraceToString())
                }
            }
        }
    }
}

enum class FpsMode {
    NORMAL,    // Siklus 3 / Awal: Mengikuti visibilitas GUI (isControlVisible), log tertutup
    PINNED,    // Siklus 1: FPS di-pin, tetap tampil meski GUI di-hide, log tertutup
    SHOW_LOG   // Siklus 2: Memunculkan log in-game (isConsoleVisible = true)
}

/** Tombol panah D-pad (atas/bawah/kiri/kanan), dipakai untuk menyaring tombol panah sintetis. */
private fun KeyEvent.isDpadArrow(): Boolean = when (keyCode) {
    KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN,
    KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT -> true
    else -> false
}

/**
 * Teks RAM untuk tampilan FPS di layar: "RAM 2.1/3.6 GB" (memori HP yang terpakai dari total). Pasangan hasil:
 * (teks, peringatan?). Peringatan = memori kosong HP tinggal sedikit, saat sistem mulai menukar memori atau menutup
 * aplikasi (penyebab umum FPS jatuh di HP RAM kecil). Teks kosong = info tidak tersedia.
 */
private fun buildRamReadout(context: Context): Pair<String, Boolean> {
    return try {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? android.app.ActivityManager
        if (am == null) {
            Pair("", false)
        } else {
            val mi = android.app.ActivityManager.MemoryInfo()
            am.getMemoryInfo(mi)
            val gb = 1024.0 * 1024.0 * 1024.0
            val totalGb = mi.totalMem / gb
            val usedGb = (mi.totalMem - mi.availMem) / gb
            val availMb = (mi.availMem / (1024L * 1024L)).toInt()
            val text = String.format(java.util.Locale.ROOT, "RAM %.1f/%.1f GB", usedGb, totalGb)
            Pair(text, mi.lowMemory || availMb < 450)
        }
    } catch (_: Throwable) {
        Pair("", false)
    }
}

@Composable
fun GameScreen(
    instanceName: String,
    mcVersion: String,
    loaderLabel: String,
    username: String,
    mainClass: String,
    runtimeName: String,
    liveLogs: List<String>,
    isControlVisibleState: MutableState<Boolean>,
    isGameRenderingState: MutableState<Boolean>,
    touchSinkState: State<TouchSink?>,
    onSurfaceReady: (SurfaceHolder) -> Unit,
    useTextureView: Boolean = false,
    onTextureViewReady: (TextureView) -> Unit = {},
    onResolutionChange: (Int) -> Unit = {},
    onIgnoreNotchChange: () -> Unit = {},
    onToggleRecord: () -> Unit = {},
    guiScaleProvider: () -> Int = { 0 },
    onExit: () -> Unit
) {
    var isControlVisible by isControlVisibleState
    var isGameRendering by isGameRenderingState
    val showLoadingOverlay = !isGameRendering
    // Tombol layar baru muncul setelah logo Mojang tampil, supaya layar loading bersih. Bila loading
    // sangat lama (game macet), tombol dimunculkan juga agar pemain bisa membuka menu: lihat log atau keluar.
    var loadingTooLong by remember { mutableStateOf(false) }
    LaunchedEffect(isGameRendering) {
        if (!isGameRendering) {
            delay(60_000L)
            loadingTooLong = true
        }
    }
    val controlsAllowed = isGameRendering || loadingTooLong

    var showInGameSettingsDialog by remember { mutableStateOf(false) }
    var isCustomGuiEditorActive by remember { mutableStateOf(false) }
    // Non-null = mod TouchController yang memegang kontrol sentuh (kontrol bawaan disembunyikan).
    val touchSink = touchSinkState.value
    // Lapisan sentuh tertutup menu/editor: jari yang masih tercatat di mod dilepas supaya tidak menggantung.
    // Editor overlay streamer di layar (dibuka dari sidebar kiri menu): menutupi game selama terbuka.
    var streamerEditorOpen by remember { mutableStateOf(false) }
    LaunchedEffect(touchSink, showInGameSettingsDialog, isCustomGuiEditorActive, streamerEditorOpen) {
        if (touchSink != null && (showInGameSettingsDialog || isCustomGuiEditorActive || streamerEditorOpen)) touchSink.onCancelAll()
    }
    var isKeyboardRequested by remember { mutableStateOf(false) }
    // Huruf yang dikirim keyboard layar ke game; dibaca bar preview di atas keyboard.
    val typingMirror = remember { TypingMirror() }
    var isConsoleVisible by remember { mutableStateOf(false) }
    var isConsoleExpanded by remember { mutableStateOf(false) }
    var showExitConfirmDialog by remember { mutableStateOf(false) }
    // Lapisan launcher menutupi game: klik mouse di atasnya milik lapisan itu, bukan milik game.
    // MenuMouse (di GameActivity) membaca ini; tombol yang masih tertahan dilepas saat lapisan terbuka.
    val overlayCoversGame = showInGameSettingsDialog || showExitConfirmDialog || isCustomGuiEditorActive || showLoadingOverlay || streamerEditorOpen
    SideEffect { MenuMouse.overlayOpen = overlayCoversGame }
    LaunchedEffect(overlayCoversGame) {
        if (overlayCoversGame) {
            MenuMouse.reset()
            PhysicalMacroTriggers.releaseAll()
        }
    }
    var currentFps by remember { mutableIntStateOf(0) }
    var fpsMode by remember { mutableStateOf(FpsMode.NORMAL) }
    val context = LocalContext.current

    // Handler siklus 3-klik tombol FPS
    val cycleFpsMode: () -> Unit = {
        when (fpsMode) {
            FpsMode.NORMAL -> {
                fpsMode = FpsMode.PINNED
                isConsoleVisible = false
                Toast.makeText(context, "📌 FPS Di-Pin (Tetap tampil saat GUI disembunyikan)", Toast.LENGTH_SHORT).show()
            }
            FpsMode.PINNED -> {
                fpsMode = FpsMode.SHOW_LOG
                isConsoleVisible = true
                Toast.makeText(context, "📜 Menampilkan Live Log Minecraft", Toast.LENGTH_SHORT).show()
            }
            FpsMode.SHOW_LOG -> {
                fpsMode = FpsMode.NORMAL
                isConsoleVisible = false
                Toast.makeText(context, "FPS Mode Normal (Mengikuti visibilitas GUI)", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // Info kondisi HP di samping FPS (sisa RAM / PANAS); amber bila kondisinya mepet
    var perfText by remember { mutableStateOf("") }
    var perfWarn by remember { mutableStateOf(false) }

    // Info RAM/panas hanya tampil di teks FPS, jadi hanya dihitung saat teks FPS terlihat.
    val wantPerfHint by rememberUpdatedState(isControlVisible || fpsMode == FpsMode.PINNED)

    // Periodically update FPS counter from native engine (1x per detik: tiap angka baru = satu
    // penggambaran UI, jadi tidak perlu lebih sering dari yang bisa dibaca mata)
    LaunchedEffect(Unit) {
        var tick = 0
        while (isActive) {
            // Tampilan FPS dan RAM dimatikan di Pengaturan atau menu: tidak ada yang membaca angkanya (kecuali menu atau
            // panel log yang sedang terbuka), jadi pembacaan dan penggambarannya dilewati sama sekali.
            val hudShown = SettingsManager.settings.value.showFpsHud && wantPerfHint && !SettingsManager.settings.value.bareEngineTest
            if (hudShown || showInGameSettingsDialog || isConsoleVisible) {
                try {
                    currentFps = CallbackBridge.getCurrentFps()
                } catch (_: Throwable) {
                }
            }
            if ((tick % 3 == 0 || perfText.isEmpty()) && hudShown) {
                // Panggilan ke sistem (memori) dikerjakan di luar thread utama.
                val hint = withContext(Dispatchers.Default) {
                    try { buildRamReadout(context) } catch (_: Throwable) { Pair("", false) }
                }
                if (hint.first != perfText) perfText = hint.first
                if (hint.second != perfWarn) perfWarn = hint.second
            }
            tick++
            delay(1000)
        }
    }

    val gameCursorMode by ZLBridgeStates.cursorMode.collectAsState()
    // Catatan diagnosis mouse: kursor game berganti antara menu dan bermain (hanya beberapa kali per sesi).
    LaunchedEffect(gameCursorMode) {
        // Game mengunci kursor (mis. klik "Play" lalu dunia dimuat): tombol menu yang tertahan dilepas.
        if (gameCursorMode == CURSOR_DISABLED) MenuMouse.reset()
        MouseDiag.cursorMode(gameCursorMode == CURSOR_DISABLED)
    }
    val launcherSettings by SettingsManager.settings.collectAsState()
    val customButtons by ControlLayoutManager.buttons.collectAsState()

    // Ganti layout kontrol dari menu tanpa keluar game. Hanya berlaku untuk sesi ini: pilihan layout instance di
    // penyimpanan tidak berubah (lihat ControlLayoutManager.switchLayout). Daftar preset dibaca di thread latar setiap
    // menu dibuka (berkas JSON kecil); selebihnya tidak ada pekerjaan berjalan.
    var layoutChoices by remember { mutableStateOf<List<GameLayoutChoice>?>(null) }
    var activeLayoutId by remember { mutableStateOf(ControlLayoutManager.activePresetId) }
    var layoutSwitching by remember { mutableStateOf(false) }
    // Naik tiap kali layout diganti: lapisan tombol disusun dari awal supaya tombol yang masih tertahan, toggle yang
    // menyala, dan makro yang berjalan dari layout lama dilepas (tombol ber-id sama tidak ikut terbawa).
    var layoutSwitchEpoch by remember { mutableIntStateOf(0) }
    val layoutScope = rememberCoroutineScope()
    LaunchedEffect(showInGameSettingsDialog) {
        if (showInGameSettingsDialog) {
            layoutChoices = withContext(Dispatchers.IO) { loadLayoutChoices(context) }
        }
    }
    val mouseControlMode = if (launcherSettings.mouseControlMode == "CLICK") MouseControlMode.CLICK else MouseControlMode.SLIDE

    // Kamera dengan gyro (lihat GyroLook). Sensor hanya hidup selama gyro dinyalakan dan game ada di depan layar;
    // gerakannya hanya dipakai saat game menangkap kursor (bermain) dan tidak ada menu yang menutupi game.
    val gyroLook = remember {
        GyroLook(context) { ZLBridgeStates.cursorMode.value == CURSOR_DISABLED && !MenuMouse.overlayOpen }
    }
    val gyroActive = launcherSettings.gyroEnabled && gyroLook.supported
    DisposableEffect(gyroActive) {
        if (!gyroActive) return@DisposableEffect onDispose { }
        val lifecycle = (context as? ComponentActivity)?.lifecycle
        if (lifecycle == null) {
            gyroLook.start()
            return@DisposableEffect onDispose { gyroLook.stop() }
        }
        // addObserver mengulang kejadian sampai keadaan sekarang, jadi bila game sudah tampil, ON_RESUME langsung datang.
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> gyroLook.start()
                Lifecycle.Event.ON_PAUSE -> gyroLook.stop()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            gyroLook.stop()
        }
    }

    // Rekam mode "Game saja": perekam menangkap seluruh layar, jadi tombol layar dibuat transparan
    // selama merekam (tetap bisa disentuh, hanya tidak tergambar) supaya tidak ikut terekam.
    val recState by ScreenRecorder.state.collectAsState()
    val ghostControls = recState.recording && !launcherSettings.recordWithControls
    // Tanda mulai/berhenti merekam berupa getar singkat (toast akan ikut terekam).
    val hostView = LocalView.current
    var wasRecording by remember { mutableStateOf(false) }
    LaunchedEffect(recState.recording) {
        if (recState.recording != wasRecording) {
            wasRecording = recState.recording
            hostView.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        val screenWidth = constraints.maxWidth.toFloat()
        val screenHeight = constraints.maxHeight.toFloat()

        // Hotbar sentuh gaya Bedrock (bila dinyalakan): titik sentuh -> slot 0..8 atau -1.
        val hotbarLookup: ((Offset) -> Int)? = if (launcherSettings.hotbarTouchEnabled) {
            val lookup: (Offset) -> Int = { pos ->
                HotbarGeometry.slotAt(
                    pos.x, pos.y,
                    screenWidth, screenHeight,
                    CallbackBridge.windowWidth, CallbackBridge.windowHeight,
                    guiScaleProvider()
                )
            }
            lookup
        } else {
            null
        }

        var cursorX by remember { mutableFloatStateOf(0f) }
        var cursorY by remember { mutableFloatStateOf(0f) }
        var isMousePressed by remember { mutableStateOf(false) }
        var padCursorShown by remember { mutableStateOf(false) }

        LaunchedEffect(screenWidth, screenHeight) {
            if (cursorX == 0f && screenWidth > 0f) {
                cursorX = screenWidth / 2f
                cursorY = screenHeight / 2f
                val winW = CallbackBridge.windowWidth
                val winH = CallbackBridge.windowHeight
                val targetX = if (screenWidth > 0 && winW > 0) cursorX * (winW.toFloat() / screenWidth) else cursorX
                val targetY = if (screenHeight > 0 && winH > 0) cursorY * (winH.toFloat() / screenHeight) else cursorY
                CallbackBridge.sendCursorPos(targetX, targetY)
            }
        }

        // Kursor ke tengah saat masuk menu: tiap kali game berpindah dari bermain (kursor terkunci) ke menu atau UI
        // (menu jeda, inventory, dan sebagainya), kursor launcher yang terlihat dan kursor game dipindah ke tengah
        // layar, seperti kursor Minecraft di PC. Berpindah antar layar menu tidak memusatkan ulang. Berlaku untuk
        // kursor virtual dan mouse fisik yang ditangkap launcher (keduanya memakai kursor ini); penunjuk sistem
        // Android tidak bisa dipindahkan dari aplikasi.
        var previousCursorMode by remember { mutableStateOf(gameCursorMode) }
        LaunchedEffect(gameCursorMode) {
            val enteredMenu = previousCursorMode == CURSOR_DISABLED && gameCursorMode != CURSOR_DISABLED
            previousCursorMode = gameCursorMode
            if (enteredMenu && launcherSettings.menuCursorCenter && screenWidth > 0f && screenHeight > 0f) {
                cursorX = screenWidth / 2f
                cursorY = screenHeight / 2f
                val winW = CallbackBridge.windowWidth
                val winH = CallbackBridge.windowHeight
                CallbackBridge.sendCursorPos(
                    if (winW > 0) winW / 2f else cursorX,
                    if (winH > 0) winH / 2f else cursorY
                )
            }
        }

        // Controller menggeser kursor menu: posisi tampilan dan posisi di game ikut diperbarui.
        DisposableEffect(screenWidth, screenHeight) {
            GamepadRouter.cursorMover = { dx, dy ->
                if (screenWidth > 0f && screenHeight > 0f) {
                    val nx = (cursorX + dx).coerceIn(0f, screenWidth)
                    val ny = (cursorY + dy).coerceIn(0f, screenHeight)
                    cursorX = nx
                    cursorY = ny
                    padCursorShown = true
                    val winW = CallbackBridge.windowWidth
                    val winH = CallbackBridge.windowHeight
                    CallbackBridge.sendCursorPos(
                        if (winW > 0) nx * (winW.toFloat() / screenWidth) else nx,
                        if (winH > 0) ny * (winH.toFloat() / screenHeight) else ny
                    )
                }
            }
            onDispose { GamepadRouter.cursorMover = null }
        }

        // 1. OpenGL/Vulkan Surface View (Pure rendering surface)
        AndroidView(
            factory = { ctx ->
                if (useTextureView) {
                    TextureView(ctx).apply {
                        isOpaque = true
                        onTextureViewReady(this)
                    }
                } else {
                    SurfaceView(ctx).apply {
                        onSurfaceReady(holder)
                    }
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        if (isCustomGuiEditorActive) {
            // Live In-Game Custom GUI Editor (Overlay di atas SurfaceView game dengan latar transparan blur)
            CustomGuiEditorScreen(
                isIngame = true,
                onNavigateBack = {
                    isCustomGuiEditorActive = false
                }
            )
        } else {
            // Mouse fisik sedang dipakai (dari event). Penunjuk virtual disembunyikan; yang terlihat
            // adalah penunjuk sistem Android.
            var isPhysicalMouseMode by remember {
                mutableStateOf(PhysicalMouseChecker.physicalMouseConnected)
            }

        // 2. Zalith-Style Touchpad & Input Controller Layer
        SwitchableMouseLayout(
            modifier = Modifier.fillMaxSize(),
            screenWidth = screenWidth,
            screenHeight = screenHeight,
            cursorMode = gameCursorMode,
            controlMode = mouseControlMode,
            cursorPosition = { Offset(cursorX, cursorY) },
            cursorSensitivity = launcherSettings.cursorSensitivity / 100f,
            touchAttackEnabled = launcherSettings.touchAttackEnabled,
            // Lapisan launcher di atas game memakai penunjuk sistem; tanpa lapisan itu, mouse ditangkap.
            // Pilihan "Pakai kursor sistem Android" mematikan penangkapan di menu: yang terlihat penunjuk sistem.
            menuCaptureAllowed = !overlayCoversGame && !launcherSettings.physicalMouseSystemPointer,
            physicalCursorSpeed = launcherSettings.physicalMouseCursorSpeed.coerceIn(10, 400) / 100f,
            physicalCameraSpeed = launcherSettings.physicalMouseCameraSpeed.coerceIn(10, 400) / 100f,
            hotbarSlotAt = hotbarLookup,
            touchSink = touchSink,
            onHotbarSelect = { slot ->
                val key = LwjglGlfwKeycode.GLFW_KEY_1 + slot
                CallbackBridge.sendKeyPress(key, true)
                CallbackBridge.sendKeyPress(key, false)
                hostView.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            },
            onCursorPositionChange = { newPos ->
                cursorX = newPos.x
                cursorY = newPos.y
            },
            onPhysicalMouseModeChange = { isPhysical ->
                isPhysicalMouseMode = isPhysical
            },
            onMouse = {
                isPhysicalMouseMode = true
                if (isControlVisible) {
                    isControlVisible = false
                    try {
                        LoggerBridge.append("▷ [Kontrol] Tombol layar disembunyikan otomatis: mouse terdeteksi di lapisan sentuh")
                    } catch (_: Throwable) {
                    }
                }
            },
            onTouch = {
                isPhysicalMouseMode = false
                padCursorShown = false
            },
            onTap = { pos ->
                val winW = CallbackBridge.windowWidth
                val winH = CallbackBridge.windowHeight
                val targetX = if (screenWidth > 0 && winW > 0) pos.x * (winW.toFloat() / screenWidth) else pos.x
                val targetY = if (screenHeight > 0 && winH > 0) pos.y * (winH.toFloat() / screenHeight) else pos.y
                CallbackBridge.putMouseEventWithCoords(
                    LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_LEFT,
                    targetX,
                    targetY
                )
            },
            onLongPress = {
                isMousePressed = true
                CallbackBridge.putMouseEvent(LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_LEFT, true)
            },
            onLongPressEnd = {
                isMousePressed = false
                CallbackBridge.putMouseEvent(LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_LEFT, false)
            },
            onCapturedMove = { delta ->
                // Geseran diukur menurut ukuran layar (dp), bukan piksel mentah, supaya sama di layar HD+ dan FHD+.
                val sens = launcherSettings.captureSensitivity / 100f *
                    LookTuning.factor(launcherSettings.lookDensityNormalize)
                CallbackBridge.sendCursorDelta(delta.x * sens, delta.y * sens)
            }
        )

        // 2b. Game Loading Screen Overlay with Launcher Tips (Muncul sebelum logo Mojang)
        GameLoadingOverlay(
            visible = showLoadingOverlay,
            instanceName = instanceName,
            mcVersion = mcVersion,
            loaderLabel = loaderLabel,
            // Daftar log hanya dibaca saat layar loading tampil; selebihnya layar tidak ikut
            // digambar ulang setiap ada log baru.
            latestLog = if (showLoadingOverlay) (liveLogs.lastOrNull() ?: "") else "",
            // X: batal dan keluar (jalur yang sama dengan "Keluar dari game"), tanpa konfirmasi karena
            // belum ada dunia yang terbuka. Disembunyikan begitu tombol layar muncul (setelah 60 detik).
            onClose = onExit,
            modifier = Modifier.fillMaxSize(),
            showClose = !controlsAllowed
        )

        // Hidden IME soft keyboard layer
        if (isKeyboardRequested) {
            HidableInputLayout(
                onClose = {
                    isKeyboardRequested = false
                },
                mirror = typingMirror
            )
        }

        // 3. Kursor menu milik launcher. Terlihat di menu untuk jari/controller, dan untuk mouse fisik yang sedang
        // ditangkap (penunjuk sistem Android hilang selama capture). Tanpa capture, mouse memakai penunjuk sistem.
        val launcherMouseOn = isPhysicalMouseMode && !overlayCoversGame && LauncherMouse.captureHeld.value
        val shouldShowPointer = if (launcherMouseOn) {
            gameCursorMode == CURSOR_ENABLED
        } else if (padCursorShown) {
            // Kursor digerakkan controller: panah harus terlihat walau mode ketuk menyembunyikannya.
            gameCursorMode == CURSOR_ENABLED
        } else if (mouseControlMode == MouseControlMode.CLICK && launcherSettings.hideMouseInClickMode) {
            false
        } else if (isPhysicalMouseMode) {
            // Mouse fisik tanpa capture (cadangan): penunjuk sistem Android yang terlihat, bukan panah launcher.
            false
        } else {
            gameCursorMode == CURSOR_ENABLED
        }

        // Posisi kursor dibaca hanya saat menggeser lapisan kursor (lihat VirtualCursorPointer),
        // jadi menggerakkan kursor tidak menyusun ulang layar game.
        if (shouldShowPointer) {
            VirtualCursorPointer(
                x = { cursorX },
                y = { cursorY },
                isPressed = { isMousePressed },
                cursorSizeDp = launcherSettings.mouseSizeDp,
                hotspots = launcherSettings.pointerHotspots
            )
        }

        // 3. Panel log mesin (hanya saat dibuka; daftar log dibaca di dalam panelnya saja)
        if (isConsoleVisible) {
            GameConsolePanel(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(16.dp),
                fps = { currentFps },
                logs = liveLogs,
                expanded = isConsoleExpanded,
                onToggleExpanded = { isConsoleExpanded = !isConsoleExpanded },
                onFpsClick = { showInGameSettingsDialog = true },
                onClose = {
                    isConsoleVisible = false
                    fpsMode = FpsMode.NORMAL
                }
            )
        }

        // 4. Tombol layar (gaya dan logikanya ada di ui/control/ControlOverlay.kt). Dibungkus Box
        // penuh layar agar bisa dibuat transparan (alpha 0, tetap menerima sentuhan) saat merekam
        // "Game saja". Box tanpa penangan sentuhan tidak menghalangi sentuhan ke lapisan di bawahnya.
        if (controlsAllowed) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (ghostControls) Modifier.graphicsLayer { alpha = 0f } else Modifier)
            ) {
                key(layoutSwitchEpoch) {
                    GameControlsLayer(
                        buttons = customButtons,
                        screenWidth = screenWidth,
                        screenHeight = screenHeight,
                        controlsVisible = isControlVisible,
                        fpsMode = fpsMode,
                        consoleVisible = isConsoleVisible,
                        keyboardActive = isKeyboardRequested,
                        fps = { currentFps },
                        perfText = { perfText },
                        perfWarn = { perfWarn },
                        fpsHudEnabled = launcherSettings.showFpsHud && !launcherSettings.bareEngineTest,
                        onFpsClick = { showInGameSettingsDialog = true },
                        onToggleKeyboard = { isKeyboardRequested = !isKeyboardRequested },
                        onToggleControls = { isControlVisible = !isControlVisible },
                        onOpenMenu = { showInGameSettingsDialog = true },
                        inMenu = gameCursorMode != CURSOR_DISABLED
                    )
                }
            }
        }

        // Overlay mode streamer: teks, gambar, link/QR, timer, dan overlay web di atas game. Menyalakan dan
        // mematikannya lewat panel kiri di menu dalam game (tidak ada gagang di tepi layar). Di bawah menu.
        // Saat editor terbuka, editor menggambar overlay sendiri, jadi lapisan ini disembunyikan.
        if (launcherSettings.streamerMode && controlsAllowed && !streamerEditorOpen) {
            StreamerLayer(
                items = launcherSettings.streamerItems,
                chromeVisible = !showInGameSettingsDialog
            )
        }

        // Preview ketikan di atas keyboard layar: di atas tombol kontrol supaya tidak tertutup, di bawah dialog.
        if (isKeyboardRequested && launcherSettings.typingPreview) {
            TypingPreviewBar(typingMirror)
        }

        // Editor overlay streamer: geser bebas, ukuran, warna, dan transparansi langsung di atas game.
        // Di atas tombol layar dan preview ketikan, di bawah konfirmasi dan menu.
        if (streamerEditorOpen) {
            StreamerEditorLayer(
                items = launcherSettings.streamerItems,
                onDone = { list ->
                    SettingsManager.updateSettings(
                        context,
                        SettingsManager.settings.value.copy(streamerItems = StreamerLogic.sanitize(list))
                    )
                    streamerEditorOpen = false
                }
            )
        }

        // Konfirmasi keluar
        if (showExitConfirmDialog) {
            ExitConfirmDialog(
                onCancel = { showExitConfirmDialog = false },
                onConfirm = {
                    showExitConfirmDialog = false
                    onExit()
                }
            )
        }

        // Panel kiri menu pengaturan: daftar ringkas overlay streamer dan tombol untuk mengaturnya di layar.
        // Hanya dibuat saat menu terbuka.
        val streamerSidePanel: @Composable BoxScope.() -> Unit = {
            StreamerSidePanel(
                items = launcherSettings.streamerItems,
                onArrange = {
                    showInGameSettingsDialog = false
                    streamerEditorOpen = true
                },
                onClose = { showInGameSettingsDialog = false },
                modifier = Modifier.align(Alignment.CenterStart)
            )
        }

        // Menu dalam game (ketuk gerigi atau angka FPS untuk membuka; keluar lewat tombol merah di dalamnya)
        GameMenuSheet(
            visible = showInGameSettingsDialog,
            onDismissRequest = { showInGameSettingsDialog = false },
            fps = { currentFps },
            instanceName = instanceName,
            mcVersion = mcVersion,
            currentResolutionRatio = launcherSettings.resolutionRatio,
            onResolutionChange = { newRatio ->
                onResolutionChange(newRatio)
            },
            customResolutionSize = if (launcherSettings.customResolution) {
                CustomResolution.gameSize(launcherSettings, 0, 0)
            } else {
                null
            },
            fpsMode = fpsMode,
            onFpsModeChange = { newMode ->
                fpsMode = newMode
            },
            showFpsHud = launcherSettings.showFpsHud,
            onShowFpsHudChange = { on ->
                SettingsManager.updateSettings(context, launcherSettings.copy(showFpsHud = on))
            },
            ignoreNotch = launcherSettings.ignoreNotch,
            onIgnoreNotchChange = { on ->
                SettingsManager.updateSettings(context, launcherSettings.copy(ignoreNotch = on))
                onIgnoreNotchChange()
            },
            onOpenConsoleLog = {
                fpsMode = FpsMode.SHOW_LOG
                isConsoleVisible = true
            },
            cursorSensitivity = launcherSettings.cursorSensitivity,
            onCursorSensitivityChange = { newSens ->
                SettingsManager.updateSettings(
                    context,
                    launcherSettings.copy(cursorSensitivity = newSens)
                )
            },
            captureSensitivity = launcherSettings.captureSensitivity,
            onCaptureSensitivityChange = { newSens ->
                SettingsManager.updateSettings(
                    context,
                    launcherSettings.copy(captureSensitivity = newSens)
                )
            },
            mouseControlMode = mouseControlMode,
            onMouseControlModeChange = { newMode ->
                SettingsManager.updateSettings(
                    context,
                    launcherSettings.copy(mouseControlMode = if (newMode == MouseControlMode.CLICK) "CLICK" else "SLIDE")
                )
            },
            buttonLookDrag = launcherSettings.buttonLookDrag,
            onButtonLookDragChange = { on ->
                SettingsManager.updateSettings(
                    context,
                    launcherSettings.copy(buttonLookDrag = on)
                )
            },
            buttonSlide = launcherSettings.buttonSlide,
            onButtonSlideChange = { on ->
                SettingsManager.updateSettings(
                    context,
                    launcherSettings.copy(buttonSlide = on)
                )
            },
            showGyro = true,
            gyroSupported = gyroLook.supported,
            gyroEnabled = launcherSettings.gyroEnabled,
            onGyroEnabledChange = { on ->
                SettingsManager.updateSettings(context, launcherSettings.copy(gyroEnabled = on))
            },
            gyroSensitivity = launcherSettings.gyroSensitivity,
            onGyroSensitivityChange = { value ->
                SettingsManager.updateSettings(context, launcherSettings.copy(gyroSensitivity = value))
            },
            gyroInvertY = launcherSettings.gyroInvertY,
            onGyroInvertYChange = { on ->
                SettingsManager.updateSettings(context, launcherSettings.copy(gyroInvertY = on))
            },
            gyroSmoothing = GyroLook.effectiveSmoothing(launcherSettings.gyroSmoothing, gyroLook.kind),
            onGyroSmoothingChange = { value ->
                SettingsManager.updateSettings(context, launcherSettings.copy(gyroSmoothing = value))
            },
            gyroSoftware = gyroLook.isSoftware,
            showScreenControls = true,
            controlOpacityPercent = launcherSettings.controlOpacityPercent,
            onControlOpacityChange = { value ->
                SettingsManager.updateSettings(context, launcherSettings.copy(controlOpacityPercent = value))
            },
            touchAttack = launcherSettings.touchAttackEnabled,
            onTouchAttackChange = { on ->
                SettingsManager.updateSettings(context, launcherSettings.copy(touchAttackEnabled = on))
            },
            hotbarTouch = launcherSettings.hotbarTouchEnabled,
            onHotbarTouchChange = { on ->
                SettingsManager.updateSettings(context, launcherSettings.copy(hotbarTouchEnabled = on))
            },
            isControlVisible = isControlVisible,
            onToggleControlVisibility = {
                isControlVisible = !isControlVisible
            },
            onRequestKeyboard = {
                isKeyboardRequested = true
            },
            onSendKeycode = { keycode ->
                CallbackBridge.sendKeyPress(keycode, true)
                CallbackBridge.sendKeyPress(keycode, false)
            },
            onExitRequest = {
                showExitConfirmDialog = true
            },
            onOpenCustomGui = {
                showInGameSettingsDialog = false
                isCustomGuiEditorActive = true
            },
            layoutChoices = layoutChoices,
            activeLayoutId = activeLayoutId,
            onSwitchLayout = { choice ->
                if (!layoutSwitching && choice.id != activeLayoutId) {
                    layoutSwitching = true
                    layoutScope.launch {
                        // Membaca preset dari berkas: di thread latar, bukan di thread UI.
                        val ok = withContext(Dispatchers.IO) { ControlLayoutManager.switchLayout(context, choice.id) }
                        layoutSwitching = false
                        if (ok) {
                            activeLayoutId = ControlLayoutManager.activePresetId
                            layoutSwitchEpoch++
                        } else {
                            Toast.makeText(context, "Preset tidak bisa dibaca", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            },
            onToggleRecord = onToggleRecord,
            recordWithControls = launcherSettings.recordWithControls,
            onRecordWithControlsChange = { withControls ->
                SettingsManager.updateSettings(
                    context,
                    launcherSettings.copy(recordWithControls = withControls)
                )
            },
            // Pengaturan tambahan di sidebar (ukuran kursor, preview ketikan, mouse fisik, kualitas rekaman).
            // Basis perubahan selalu SettingsManager.settings.value, bukan launcherSettings yang tertangkap,
            // supaya dua perubahan beruntun dari menu tidak saling menimpa.
            settings = launcherSettings,
            onUpdateSettings = { change ->
                SettingsManager.updateSettings(context, change(SettingsManager.settings.value))
            },
            leftPanel = if (launcherSettings.streamerMode) streamerSidePanel else null
        )
        }
    }
}

/**
 * Pilihan layout untuk menu dalam game: layout global, lalu semua preset (terbaru di atas, urutan yang sama dengan
 * daftar preset di Pengaturan). Membaca berkas, jadi panggil dari thread latar.
 */
private fun loadLayoutChoices(context: Context): List<GameLayoutChoice> {
    val out = ArrayList<GameLayoutChoice>()
    out.add(GameLayoutChoice(null, "Layout global"))
    for (p in ControlPresetManager.list(ControlPresetManager.dir(context))) {
        out.add(GameLayoutChoice(p.id, p.name, p.buttonCount))
    }
    return out
}

/**
 * Kursor menu game, dalam bentuk yang mengikuti kursor game (panah, tangan, kolom teks, dst.). Posisinya diberikan
 * lewat lambda dan hanya dibaca saat lapisan digeser (graphicsLayer): menggerakkan kursor tidak menyusun ulang
 * dan tidak menggambar ulang gambarnya. Hanya pergantian bentuk atau gambar yang menyusun ulang fungsi ini.
 * Gambar bawaan berupa path vektor kecil, gambar kustom didecode sekali dan disimpan (lihat [PointerStyle]).
 * Hotspot (titik ujung kursor) diletakkan tepat di posisi kursor. Belum ada posisi (0, 0) = tidak terlihat.
 */
@Composable
fun VirtualCursorPointer(
    x: () -> Float,
    y: () -> Float,
    isPressed: () -> Boolean = { false },
    cursorSizeDp: Int = 24,
    hotspots: Map<String, Int> = emptyMap(),
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val d = LocalDensity.current.density
    val shape by ZLBridgeStates.cursorShape.collectAsStateWithLifecycle()
    val glyph = PointerStyle.glyphFor(shape, d)
    val custom = PointerStyle.bitmap(context, shape)
    val hotX = PointerStyle.hotspotX(hotspots, shape) / 100f
    val hotY = PointerStyle.hotspotY(hotspots, shape) / 100f
    val sizePx = cursorSizeDp * d

    Box(
        modifier = modifier
            .size(cursorSizeDp.dp)
            .graphicsLayer {
                val px = x()
                val py = y()
                translationX = px - hotX * sizePx
                translationY = py - hotY * sizePx
                alpha = if (px > 0f && py > 0f) 1f else 0f
            }
            .drawBehind { drawPointer(glyph, custom, d, sizePx, hotX, hotY, isPressed()) }
    )
}
