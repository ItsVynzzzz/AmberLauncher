package com.israadev.nuxlauncher.starling

import android.app.Activity
import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.OnBackPressedDispatcherOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.israadev.nuxlauncher.FpsMode
import com.israadev.nuxlauncher.core.controls.ControlLayoutManager
import com.israadev.nuxlauncher.core.crash.LauncherLog
import com.israadev.nuxlauncher.core.device.SystemBars
import com.israadev.nuxlauncher.core.horizon.RustTouchLayout
import com.israadev.nuxlauncher.core.horizon.StarlingEngine
import com.israadev.nuxlauncher.core.settings.SettingsManager
import com.israadev.nuxlauncher.ui.screens.CustomGuiEditorScreen
import com.israadev.nuxlauncher.ui.control.GameControlsLayer
import com.israadev.nuxlauncher.ui.control.MouseControlMode
import com.israadev.nuxlauncher.ui.control.SwitchableMouseLayout
import com.israadev.nuxlauncher.ui.dialogs.ExitConfirmDialog
import com.israadev.nuxlauncher.ui.dialogs.GameMenuSheet
import com.movtery.zalithlauncher.bridge.CURSOR_DISABLED
import com.movtery.zalithlauncher.bridge.CURSOR_ENABLED
import com.movtery.zalithlauncher.bridge.ZLBridgeStates
import java.util.function.IntSupplier
import kotlinx.coroutines.delay
import org.lwjgl.glfw.CallbackBridge
import com.movtery.inputmap.keycodes.LwjglGlfwKeycode

/**
 * Kontrol dan menu Amber di atas mesin Starling (proses :rust): tombol, joystick, kamera, dan menu dalam game yang
 * sama dengan game Java ([GameControlsLayer], [SwitchableMouseLayout], [GameMenuSheet]), menggantikan tombol, tombol
 * hitam, dan pop-up milik mesin (yang dimatikan oleh AMBER_CONTROLS, patch amber5/0005). Yang ditekan masuk lewat
 * [CallbackBridge] -> [StarlingInput] -> [StarlingBridge]. Menu dan layar mesin tetap disentuh langsung: lapisan kamera
 * hanya ada saat bermain.
 */
object StarlingOverlay {
    /** Bit keadaan layar mesin (amber_input.rs). */
    private const val ALIVE = 1
    private const val MENU = 2

    /** Bit di keadaan layar mesin: pemain meminta editor kontrol Amber (amber_input::EDIT, patch amber7/0017). */
    private const val EDIT = 8

    private var dialog: Dialog? = null
    private var owner: OverlayOwner? = null

    // Editor kontrol Amber di atas game (attachEditor). Semuanya diakses dari thread utama.
    private var editorHandler: Handler? = null
    private var editorDialog: Dialog? = null
    private var editorOwner: OverlayOwner? = null
    private var editorShown = false
    private var editorBroken = false

    /** Dipasang dari GameActivity milik Starling bila launcher memintanya (extra amber_controls). */
    fun attach(activity: Activity, bridge: StarlingBridge) {
        if (dialog != null) return
        try {
            SettingsManager.init(activity)
        } catch (_: Throwable) {
        }
        try {
            ControlLayoutManager.init(activity)
        } catch (_: Throwable) {
        }
        StarlingInput.bridge = bridge
        CallbackBridge.sink = StarlingInput
        val host = OverlayOwner().also { it.start() }
        val instanceName = activity.intent?.getStringExtra("amber_instance").orEmpty().ifBlank { "Rust" }
        val mcVersion = activity.intent?.getStringExtra("amber_mc_version").orEmpty()
        // Jendela terpisah di atas jendela mesin. Mesin (NativeActivity) mengambil alih permukaan jendela Activity-nya, jadi
        // View yang ditambahkan ke Activity itu tidak pernah tergambar; jendela milik Dialog punya permukaan sendiri.
        val overlay = Dialog(activity, android.R.style.Theme_Translucent_NoTitleBar_Fullscreen)
        val window = overlay.window ?: return
        window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        // Tidak mengambil fokus (tombol dan penunjuk tetap ke mesin) dan awalnya tidak menerima sentuhan: di menu dan layar
        // mesin sentuhan langsung ke mesin; jendela ini baru menerimanya saat bermain (setTouchable).
        window.addFlags(
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        )
        window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        window.attributes = window.attributes.also {
            it.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }
        val decor = window.decorView
        decor.setViewTreeLifecycleOwner(host)
        decor.setViewTreeViewModelStoreOwner(host)
        decor.setViewTreeSavedStateRegistryOwner(host)
        val compose = ComposeView(activity).apply {
            setContent { OverlayContent(bridge, instanceName, mcVersion) }
        }
        overlay.setCancelable(false)
        overlay.setContentView(compose)
        try {
            overlay.show()
        } catch (error: Throwable) {
            log("Jendela kontrol gagal ditampilkan: $error")
            return
        }
        dialog = overlay
        owner = host
        log("Kontrol Amber dipasang di jendela terpisah (instance $instanceName)")
    }

    /**
     * Editor kontrol Amber di atas mesin Rust (patch amber7/0017). Dipasang bersama sidebar Amber ("Kontrol Amber"
     * menyala); mesin sendiri yang menggambar tombolnya, jadi tidak ada jendela Android permanen di atas game. Saat
     * pemain mengetuk "Edit tombol" di sidebar, mesin menaikkan bit [EDIT] di [state]; jendela editor baru dibuat saat itu
     * (editor yang sama dengan di game Java, [CustomGuiEditorScreen]), dan dilepas begitu pemain menutupnya. Tata letak
     * yang disimpan ke preset instance (atau layout global) langsung ditulis ke berkas mesin dan [closed] memberi tahu
     * mesin untuk membacanya lagi. [opened] memberi tahu mesin bahwa editor tampil; tanpa itu mesin membuka editornya
     * sendiri setelah beberapa detik.
     */
    fun attachEditor(activity: Activity, state: IntSupplier, opened: Runnable, closed: Runnable) {
        if (editorHandler != null) return
        try {
            SettingsManager.init(activity)
        } catch (_: Throwable) {
        }
        val presetId = activity.intent?.getStringExtra("amber_control_preset").orEmpty()
        val handler = Handler(Looper.getMainLooper())
        editorHandler = handler
        val poll = object : Runnable {
            override fun run() {
                if (editorHandler == null) return
                try {
                    if (!editorShown && !editorBroken && (state.asInt and EDIT) != 0) {
                        showEditor(activity, presetId, opened, closed)
                    }
                } catch (error: Throwable) {
                    editorBroken = true
                    log("Editor kontrol Amber gagal dibuka: $error")
                }
                editorHandler?.postDelayed(this, 100)
            }
        }
        handler.post(poll)
        log("Editor kontrol Amber siap (preset instance: ${presetId.ifBlank { "global" }})")
    }

    private fun showEditor(activity: Activity, presetId: String, opened: Runnable, closed: Runnable) {
        editorShown = true
        // Layout yang diedit: preset instance bila ada, selain itu layout global (sama dengan yang ditulis ke mesin saat PLAY).
        // Urutannya penting: sisa preset sesi sebelumnya dilepas dulu (init tidak menimpa layout selama ada preset), layout
        // global dibaca ulang dari berkas (proses utama bisa menyimpannya setelah proses ini terakhir membacanya), baru
        // preset instance dipakai.
        try {
            ControlLayoutManager.useInstancePreset(activity, null)
            ControlLayoutManager.init(activity)
            ControlLayoutManager.useInstancePreset(activity, presetId.ifBlank { null })
        } catch (error: Throwable) {
            log("Layout kontrol tidak terbaca: $error")
        }
        val host = OverlayOwner().also { it.start() }
        val editor = Dialog(activity, android.R.style.Theme_Translucent_NoTitleBar_Fullscreen)
        val window = editor.window
        if (window == null) {
            host.stop()
            editorBroken = true
            editorShown = false
            return
        }
        window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        // Berbeda dengan jendela kontrol: editor menerima sentuhan dan fokus (kolom teks, papan ketik) selama terbuka.
        window.addFlags(
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        )
        window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        window.attributes = window.attributes.also {
            it.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }
        val decor = window.decorView
        decor.setViewTreeLifecycleOwner(host)
        decor.setViewTreeViewModelStoreOwner(host)
        decor.setViewTreeSavedStateRegistryOwner(host)
        var finished = false
        val compose = ComposeView(activity).apply {
            setContent {
                // NativeActivity bukan ComponentActivity: tanpa ini BackHandler di editor (Pratinjau) melempar dan game crash.
                CompositionLocalProvider(LocalOnBackPressedDispatcherOwner provides host) {
                    CustomGuiEditorScreen(
                        onNavigateBack = {
                            if (!finished) {
                                finished = true
                                closeEditor(activity, closed)
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                        isIngame = true
                    )
                }
            }
        }
        editor.setCancelable(false)
        // Tombol Kembali sistem menjalankan BackHandler milik editor (misalnya keluar dari Pratinjau); tidak menutup editor
        // (yang ditutup dengan tombol SELESAI supaya perubahannya pasti tersimpan).
        editor.setOnKeyListener { _, keyCode, event ->
            if (keyCode == KeyEvent.KEYCODE_BACK) {
                if (event.action == KeyEvent.ACTION_UP) host.onBackPressedDispatcher.onBackPressed()
                true
            } else {
                false
            }
        }
        editor.setContentView(compose)
        try {
            editor.show()
            // Jendela dialog tidak ikut mode layar penuh milik Activity: tanpa ini bilah sistem muncul dan layar game berubah ukuran.
            SystemBars.hide(window)
        } catch (error: Throwable) {
            log("Jendela editor kontrol gagal ditampilkan: $error")
            host.stop()
            editorBroken = true
            editorShown = false
            return
        }
        editorDialog = editor
        editorOwner = host
        opened.run()
        log("Editor kontrol Amber dibuka")
    }

    /** Menutup editor, menulis tata letak yang disimpan ke berkas mesin (thread latar), lalu mengabari mesin. */
    private fun closeEditor(activity: Activity, closed: Runnable) {
        dismissEditor()
        val layout = ControlLayoutManager.buttons.value
        Thread {
            try {
                RustTouchLayout.sync(
                    activity,
                    true,
                    layout,
                    engineDir = StarlingEngine.engineHome(activity),
                    macros = true,
                    amberMenu = true
                )
            } catch (error: Throwable) {
                log("Tata letak baru tidak ditulis ke mesin: $error")
            }
            // Mesin membaca berkasnya lagi dan menampilkan tombol baru; dikabari dari thread mana pun aman.
            try {
                closed.run()
            } catch (error: Throwable) {
                log("Mesin tidak dikabari editor sudah tertutup: $error")
            }
            Handler(Looper.getMainLooper()).post { editorShown = false }
            log("Editor kontrol Amber ditutup, ${layout.size} tombol ditulis ke mesin")
        }.start()
    }

    private fun dismissEditor() {
        try {
            editorDialog?.dismiss()
        } catch (_: Throwable) {
        }
        editorDialog = null
        editorOwner?.stop()
        editorOwner = null
    }

    /** Dicatat ke log launcher (bisa diekspor) dan logcat: lapisan ini jalan di proses :rust yang tidak terlihat pemain. */
    private fun log(message: String) {
        try {
            LauncherLog.event("KontrolAmber", message)
        } catch (_: Throwable) {
        }
        try {
            android.util.Log.i("AmberControls", message)
        } catch (_: Throwable) {
        }
    }

    fun detach() {
        editorHandler?.removeCallbacksAndMessages(null)
        editorHandler = null
        dismissEditor()
        editorShown = false
        CallbackBridge.sink = null
        StarlingInput.bridge = null
        try {
            dialog?.dismiss()
        } catch (_: Throwable) {
        }
        dialog = null
        owner?.stop()
        owner = null
    }

    /** Jendela kontrol menerima sentuhan hanya saat bermain; selain itu sentuhan lewat langsung ke mesin. */
    private fun setTouchable(touchable: Boolean) {
        val window = dialog?.window ?: return
        if (touchable) {
            window.clearFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)
            StarlingInput.resetLookNote()
        } else {
            window.addFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)
        }
        // Dicatat tiap pergantian (bukan tiap frame), supaya log menunjukkan apakah mesin melapor "bermain".
        log(if (touchable) "Bermain: kontrol Amber tampil dan menerima sentuhan" else "Menu/layar mesin: tombol Amber jadi jendela kecil, sentuhan lainnya langsung ke mesin")
    }

    @Composable
    private fun OverlayContent(bridge: StarlingBridge, instanceName: String, mcVersion: String) {
        val context = LocalContext.current
        val settings by SettingsManager.settings.collectAsState()
        val buttons by ControlLayoutManager.buttons.collectAsState()
        var state by remember { mutableIntStateOf(0) }
        var controlsVisible by remember { mutableStateOf(true) }
        var menuOpen by remember { mutableStateOf(false) }
        var exitAsk by remember { mutableStateOf(false) }

        // Keadaan layar mesin dibaca tiap ~50 ms: cukup halus untuk berganti antara kontrol bermain dan menu.
        LaunchedEffect(Unit) {
            var failed = false
            while (true) {
                val next = try {
                    bridge.state()
                } catch (error: Throwable) {
                    if (!failed) log("Keadaan mesin tidak terbaca (fungsi native hilang?): $error")
                    failed = true
                    0
                }
                if (next != state) {
                    if (state == 0) log("Mesin melapor berjalan (keadaan $next): kontrol Amber ditampilkan")
                    state = next
                }
                delay(50)
            }
        }
        val alive = state and ALIVE != 0
        val inMenu = state and MENU != 0
        val playing = alive && !inMenu
        // Lapisan Amber membaca mode kursor dari sini: tertangkap saat bermain, kursor biasa di menu.
        LaunchedEffect(playing) {
            ZLBridgeStates.changeCursorMode(if (playing) CURSOR_DISABLED else CURSOR_ENABLED)
            setTouchable(playing)
        }
        val mouseControlMode = if (settings.mouseControlMode == "CLICK") MouseControlMode.CLICK else MouseControlMode.SLIDE

        BoxWithConstraints(Modifier.fillMaxSize()) {
            val screenWidth = constraints.maxWidth.toFloat()
            val screenHeight = constraints.maxHeight.toFloat()
            if (playing) {
                // Kamera dan ketukan hanya saat bermain; di menu sentuhan lewat ke mesin (tidak ada penyerap di sini).
                SwitchableMouseLayout(
                    modifier = Modifier.fillMaxSize(),
                    screenWidth = screenWidth,
                    screenHeight = screenHeight,
                    cursorMode = CURSOR_DISABLED,
                    controlMode = mouseControlMode,
                    cursorPosition = { Offset.Zero },
                    cursorSensitivity = settings.cursorSensitivity / 100f,
                    touchAttackEnabled = settings.touchAttackEnabled,
                    menuCaptureAllowed = false,
                    onHotbarSelect = { slot ->
                        val key = LwjglGlfwKeycode.GLFW_KEY_1 + slot
                        CallbackBridge.sendKeyPress(key, true)
                        CallbackBridge.sendKeyPress(key, false)
                    },
                    onCursorPositionChange = {}
                )
            }
            // Tombol tampil saat bermain dan juga di menu (inventori, chat, jeda), sesuai mode tampil tiap tombol. Saat bermain
            // mereka ada di jendela penuh ini; di menu tiap tombol jadi jendela kecil sendiri, supaya sentuhan di luar tombol
            // langsung ke mesin dan inventori tetap bisa disentuh.
            if (alive) {
                GameControlsLayer(
                    buttons = buttons,
                    screenWidth = screenWidth,
                    screenHeight = screenHeight,
                    controlsVisible = controlsVisible,
                    fpsMode = FpsMode.NORMAL,
                    consoleVisible = false,
                    keyboardActive = false,
                    fps = { 0 },
                    perfText = { "" },
                    perfWarn = { false },
                    onFpsClick = {},
                    onToggleKeyboard = {},
                    onToggleControls = { controlsVisible = !controlsVisible },
                    onOpenMenu = { menuOpen = true },
                    inMenu = inMenu,
                    fpsHudEnabled = false,
                    buttonsAsWindows = !playing
                )
            }
            GameMenuSheet(
                visible = menuOpen,
                onDismissRequest = { menuOpen = false },
                fps = { 0 },
                instanceName = instanceName,
                mcVersion = mcVersion,
                currentResolutionRatio = settings.resolutionRatio,
                onResolutionChange = {},
                fpsMode = FpsMode.NORMAL,
                onFpsModeChange = {},
                onOpenConsoleLog = {},
                cursorSensitivity = settings.cursorSensitivity,
                onCursorSensitivityChange = { SettingsManager.updateSettings(context, settings.copy(cursorSensitivity = it)) },
                captureSensitivity = settings.captureSensitivity,
                onCaptureSensitivityChange = { SettingsManager.updateSettings(context, settings.copy(captureSensitivity = it)) },
                mouseControlMode = mouseControlMode,
                onMouseControlModeChange = {
                    SettingsManager.updateSettings(
                        context,
                        settings.copy(mouseControlMode = if (it == MouseControlMode.CLICK) "CLICK" else "SLIDE")
                    )
                },
                isControlVisible = controlsVisible,
                onToggleControlVisibility = { controlsVisible = !controlsVisible },
                onRequestKeyboard = {},
                onSendKeycode = { code ->
                    CallbackBridge.sendKeyPress(code, true)
                    CallbackBridge.sendKeyPress(code, false)
                },
                onExitRequest = {
                    menuOpen = false
                    exitAsk = true
                },
                onOpenCustomGui = {}
            )
            if (exitAsk) {
                ExitConfirmDialog(
                    onCancel = { exitAsk = false },
                    onConfirm = {
                        exitAsk = false
                        bridge.exit()
                    }
                )
            }
        }
    }

    /** Pemilik siklus hidup untuk ComposeView di Activity bawaan sistem (NativeActivity bukan ComponentActivity). */
    private class OverlayOwner : LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner, OnBackPressedDispatcherOwner {
        private val registry = LifecycleRegistry(this)
        private val controller = SavedStateRegistryController.create(this)
        private val store = ViewModelStore()
        private val backDispatcher = OnBackPressedDispatcher()

        override val onBackPressedDispatcher: OnBackPressedDispatcher get() = backDispatcher

        override val lifecycle: Lifecycle get() = registry
        override val savedStateRegistry: SavedStateRegistry get() = controller.savedStateRegistry
        override val viewModelStore: ViewModelStore get() = store

        fun start() {
            controller.performRestore(null)
            registry.currentState = Lifecycle.State.RESUMED
        }

        fun stop() {
            registry.currentState = Lifecycle.State.DESTROYED
            store.clear()
        }
    }
}
