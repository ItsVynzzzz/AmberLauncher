package com.israadev.nuxlauncher.ui.control

import com.israadev.nuxlauncher.core.controls.PhysicalMacro
import com.israadev.nuxlauncher.core.controls.PhysicalMacroStore
import com.israadev.nuxlauncher.core.controls.MacroRunner
import com.israadev.nuxlauncher.core.controls.MacroScript
import com.israadev.nuxlauncher.core.controls.MacroStep
import com.israadev.nuxlauncher.core.controls.PhysicalTrigger
import com.israadev.nuxlauncher.core.controls.models.CustomControlButton
import com.israadev.nuxlauncher.core.controls.models.MacroRunMode
import com.movtery.inputmap.keycodes.LwjglGlfwKeycode
import com.movtery.zalithlauncher.bridge.CURSOR_DISABLED
import com.movtery.zalithlauncher.bridge.ZLBridgeStates
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.lwjgl.glfw.CallbackBridge

/*
 * Menjalankan makro dari mouse atau keyboard FISIK. Saat memakai mouse/keyboard, tombol layar
 * disembunyikan, jadi tombol makro sentuh tidak bisa dipakai lagi. Karena itu makro fisik punya daftar
 * sendiri di Pengaturan > Kontrol > Keyboard & mouse > Makro (PhysicalMacro), terpisah dari layout tombol
 * sentuh. Tiap makro punya satu pemicu: klik kiri, kanan, atau tengah mouse, atau satu tombol keyboard.
 * Menekan pemicu itu sama dengan menekan tombol makro sentuh:
 *  - Klik cepat (Turbo) dan Kombinasi: berjalan selama pemicu ditahan (atau sampai ditekan lagi bila
 *    "Nyala terus" menyala).
 *  - Urutan Aksi: mengikuti mode jalannya (sekali, selama ditahan, atau sampai ditekan lagi).
 *  - Ketik chat: sekali tiap tekan.
 *
 * Aturan:
 *  - Pemicu hanya bekerja saat bermain (kursor game terkunci dan tidak ada lapisan launcher di atasnya).
 *    Di menu, inventori, dan chat, mouse dan keyboard bekerja seperti biasa.
 *  - Klik atau tombol yang menjadi pemicu TIDAK diteruskan ke game (kalau diteruskan, klik kiri akan
 *    dihitung dua kali bersama klik cepatnya). Lepasnya tombol yang sudah ditelan saat ditekan selalu
 *    ikut ditelan, di keadaan apa pun, jadi tidak ada tombol yang tersangkut.
 *  - Keluaran makro dikirim langsung ke game, tidak lewat pintu mouse/keyboard fisik ini, jadi tidak
 *    pernah memicu dirinya sendiri.
 *  - Semua makro dihentikan dan tombolnya dilepas saat lapisan launcher menutupi game, jendela
 *    kehilangan fokus, atau game dihentikan ([releaseAll]).
 *
 * Murni digerakkan event, hanya di thread utama: tanpa polling dan tanpa alokasi per event. Bila tidak
 * ada makro yang punya pemicu, setiap event keluar setelah satu perbandingan referensi.
 */
internal object PhysicalMacroTriggers {
    private class Run(val id: String, val trigger: Int, val stopOnRelease: Boolean) {
        var job: Job? = null
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val runs = HashMap<String, Run>()
    private val scratch = ArrayList<Run>()

    // Tabel makro yang aktif dan punya pemicu, dibangun ulang hanya saat daftar makro diganti (bukan tiap event).
    private var source: List<PhysicalMacro>? = null
    private var table: Array<PhysicalMacro> = emptyArray()

    // Tombol yang ditelan saat ditekan; lepasnya juga harus ditelan.
    private var consumedMouse = 0
    private val consumedKeys = BooleanArray(LwjglGlfwKeycode.GLFW_KEY_LAST + 1)

    private fun triggers(): Array<PhysicalMacro> {
        val list = PhysicalMacroStore.macros.value
        if (list !== source) {
            source = list
            table = list.filter { it.enabled && it.trigger != PhysicalTrigger.NONE }.toTypedArray()
        }
        return table
    }

    private fun gameplay(): Boolean =
        ZLBridgeStates.cursorMode.value == CURSOR_DISABLED && !MenuMouse.overlayOpen

    /**
     * Tombol mouse fisik [glfw] (GLFW: 0 kiri, 1 kanan, 2 tengah) berubah. True bila klik ini milik
     * makro dan tidak boleh diteruskan ke game.
     */
    fun onMouse(glfw: Int, pressed: Boolean): Boolean {
        if (glfw < 0 || glfw > LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_MIDDLE) return false
        val bit = 1 shl glfw
        if (!pressed) {
            if (consumedMouse and bit == 0) return false
            consumedMouse = consumedMouse and bit.inv()
            released(PhysicalTrigger.mouse(glfw))
            return true
        }
        if (consumedMouse and bit != 0) return true
        if (!triggered(PhysicalTrigger.mouse(glfw))) return false
        consumedMouse = consumedMouse or bit
        return true
    }

    /**
     * Tombol keyboard fisik [glfwKey] (kode GLFW) berubah. [repeat] = tekan ulang karena ditahan,
     * [physical] = berasal dari keyboard fisik. True bila tombol ini milik makro dan tidak boleh
     * diteruskan ke game.
     */
    fun onKey(glfwKey: Int, down: Boolean, repeat: Boolean, physical: Boolean): Boolean {
        if (glfwKey <= 0 || glfwKey >= consumedKeys.size) return false
        if (!down) {
            if (!consumedKeys[glfwKey]) return false
            consumedKeys[glfwKey] = false
            released(glfwKey)
            return true
        }
        // Tekan ulang karena ditahan: yang sudah ditelan tetap ditelan, sisanya bukan pemicu baru.
        if (consumedKeys[glfwKey]) return true
        if (repeat || !physical) return false
        if (!triggered(glfwKey)) return false
        consumedKeys[glfwKey] = true
        return true
    }

    /** Hentikan semua makro berpemicu, lepaskan tombol yang mereka tahan, dan lupakan tombol yang ditelan. */
    fun releaseAll() {
        consumedMouse = 0
        java.util.Arrays.fill(consumedKeys, false)
        if (runs.isEmpty()) return
        scratch.clear()
        scratch.addAll(runs.values)
        runs.clear()
        for (run in scratch) run.job?.cancel()
        scratch.clear()
    }

    /** Pemicu [code] ditekan. True bila ada makro berpemicu itu dan kita sedang bermain. */
    private fun triggered(code: Int): Boolean {
        val macros = triggers()
        if (macros.isEmpty() || !gameplay()) return false
        var hit = false
        for (entry in macros) {
            if (entry.trigger != code) continue
            hit = true
            press(entry.macro, code)
        }
        return hit
    }

    /** Pemicu [code] dilepas: hentikan makro yang hanya berjalan selama pemicunya ditahan. */
    private fun released(code: Int) {
        if (runs.isEmpty()) return
        scratch.clear()
        for (run in runs.values) if (run.trigger == code && run.stopOnRelease) scratch.add(run)
        for (run in scratch) stop(run)
        scratch.clear()
    }

    private fun stop(run: Run) {
        if (runs[run.id] === run) runs.remove(run.id)
        run.job?.cancel()
    }

    private fun start(button: CustomControlButton, code: Int, stopOnRelease: Boolean, body: suspend () -> Unit) {
        val run = Run(button.id, code, stopOnRelease)
        runs[button.id] = run
        // UNDISPATCHED: langkah pertama (klik pertama) langsung terkirim di event ini, tanpa menunggu giliran.
        val job = scope.launch(start = CoroutineStart.UNDISPATCHED) { body() }
        run.job = job
        job.invokeOnCompletion { if (runs[run.id] === run) runs.remove(run.id) }
    }

    private fun press(button: CustomControlButton, code: Int) {
        val running = runs[button.id]
        when (button.macroType) {
            "COMMAND" -> {
                val text = button.macroCommand.trim()
                // Satu perintah selesai dulu sebelum yang berikutnya, supaya teksnya tidak tercampur.
                if (running == null && text.isNotEmpty()) {
                    start(button, code, stopOnRelease = false) {
                        MacroRunner.run(BridgeMacroIO, listOf(MacroStep.Type(text)), 1, 0L, 0)
                    }
                }
            }

            "SEQUENCE" -> {
                // Menekan lagi saat makro berjalan = hentikan, sama seperti mengetuk tombolnya di layar.
                if (running != null) {
                    stop(running)
                    return
                }
                val steps = MacroScript.parseAll(button.macroSteps)
                if (steps.isEmpty()) return
                val mode = button.macroRunMode
                val loops = mode == MacroRunMode.HOLD || mode == MacroRunMode.TOGGLE
                val repeat = if (loops) 0 else button.macroRepeat.coerceIn(1, MacroScript.MAX_REPEAT)
                val loopDelay = button.macroLoopDelayMs.toLong()
                val jitter = button.macroJitterPercent
                start(button, code, stopOnRelease = mode == MacroRunMode.HOLD) {
                    MacroRunner.run(BridgeMacroIO, steps, repeat, loopDelay, jitter)
                }
            }

            "TURBO" -> holdOrToggle(button, code, running) { turbo(button) }

            // COMBO, dan jenis tak dikenal (tombol biasa): tahan selama pemicu ditahan.
            else -> holdOrToggle(button, code, running) { combo(button) }
        }
    }

    /** Berjalan selama pemicu ditahan; dengan "Tahan otomatis", ditekan sekali = jalan, ditekan lagi = berhenti. */
    private fun holdOrToggle(button: CustomControlButton, code: Int, running: Run?, body: suspend () -> Unit) {
        if (button.isToggle) {
            if (running != null) stop(running) else start(button, code, stopOnRelease = false, body = body)
        } else if (running == null) {
            start(button, code, stopOnRelease = true, body = body)
        }
    }

    /** Klik cepat: sama dengan tombol Turbo di layar (lama tekan setengah selang, jeda sisanya). */
    private suspend fun turbo(button: CustomControlButton) {
        val interval = button.macroTurboIntervalMs.coerceAtLeast(30L)
        val downTime = (interval / 2).coerceAtLeast(15L)
        val upTime = (interval - downTime).coerceAtLeast(15L)
        val jitter = button.macroJitterPercent
        var pressed = false
        try {
            while (true) {
                // Di luar permainan (menu, inventori, chat) klik tidak dikirim, tapi makronya tetap hidup.
                if (gameplay()) {
                    sendPress(button, true)
                    pressed = true
                }
                delay(MacroRunner.jitter(downTime, jitter))
                if (pressed) {
                    sendPress(button, false)
                    pressed = false
                }
                delay(MacroRunner.jitter(upTime, jitter))
            }
        } finally {
            if (pressed) sendPress(button, false)
        }
    }

    /** Kombinasi: tekan tombol-tombolnya berurutan, lalu tombol utama; saat berhenti dilepas terbalik. */
    private suspend fun combo(button: CustomControlButton) {
        val keys = when {
            button.macroComboKeys.isNotEmpty() -> button.macroComboKeys
            button.macroComboKey != 0 -> listOf(button.macroComboKey)
            else -> emptyList()
        }
        var pressedKeys = 0
        var mainDown = false
        try {
            for (key in keys) {
                CallbackBridge.sendKeyPress(key, true)
                pressedKeys++
                delay(COMBO_GAP_MS)
            }
            sendPress(button, true)
            mainDown = true
            awaitCancellation()
        } finally {
            // Dilepas walau dibatalkan, termasuk bila dibatalkan di tengah penekanan.
            withContext(NonCancellable) {
                if (mainDown) sendPress(button, false)
                for (i in pressedKeys - 1 downTo 0) CallbackBridge.sendKeyPress(keys[i], false)
            }
        }
    }

    /** Fungsi utama tombol: klik mouse bila diatur begitu, selain itu tombol keyboard (kode 0 = belum diatur). */
    private fun sendPress(button: CustomControlButton, down: Boolean) {
        if (button.isMouseButton) {
            CallbackBridge.putMouseEvent(button.mouseButton, down)
        } else if (button.keyCode != 0) {
            CallbackBridge.sendKeyPress(button.keyCode, down)
        }
    }

    private const val COMBO_GAP_MS = 12L
}
