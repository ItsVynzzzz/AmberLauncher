package com.israadev.nuxlauncher.ui.control

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.unit.dp
import com.israadev.nuxlauncher.core.controls.LookJitterFilter
import com.israadev.nuxlauncher.core.controls.TouchForwarder
import com.israadev.nuxlauncher.core.controls.TouchSink
import com.israadev.nuxlauncher.core.device.PhysicalMouseChecker
import com.israadev.nuxlauncher.core.settings.SettingsManager
import com.israadev.nuxlauncher.ui.components.FocusableBox
import com.movtery.inputmap.keycodes.LwjglGlfwKeycode
import com.movtery.zalithlauncher.bridge.CURSOR_DISABLED
import com.movtery.zalithlauncher.bridge.CURSOR_ENABLED
import com.movtery.zalithlauncher.bridge.ZLBridgeStates
import com.movtery.zalithlauncher.game.sdl.SdlBridge
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.lwjgl.glfw.CallbackBridge

/**
 * Mode Ketuk di menu: lama menahan jari (tanpa bergeser) sebelum tombol kiri "menempel" ke titik sentuh, supaya
 * scrollbar putih Minecraft (atau slider) bisa diseret. Lebih singkat dari tekan-tahan biasa agar tidak terasa lambat.
 */
private const val MENU_GRAB_HOLD_MS = 300L

enum class MouseControlMode {
    SLIDE, // Trackpad mode: Drag to move cursor, tap anywhere to click at cursor
    CLICK  // Direct touch: Tap or drag directly sets cursor to finger and clicks
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun SwitchableMouseLayout(
    modifier: Modifier = Modifier,
    screenWidth: Float,
    screenHeight: Float,
    cursorMode: Int,
    controlMode: MouseControlMode,
    // Lambda supaya posisi kursor dibaca hanya saat jari bergerak, bukan saat menyusun ulang.
    cursorPosition: () -> Offset,
    cursorSensitivity: Float = 1.0f,
    touchAttackEnabled: Boolean = true,
    // Mouse launcher di menu: false saat lapisan launcher (menu dalam game, dialog, editor, loading) menutupi
    // game, supaya penunjuk sistem Android bisa dipakai di lapisan itu.
    menuCaptureAllowed: Boolean = true,
    // Pengali kecepatan khusus mouse fisik (1 = sama dengan sensitivitas di atas): kursor launcher di menu dan
    // kamera saat bermain. Tidak memengaruhi jari.
    physicalCursorSpeed: Float = 1f,
    physicalCameraSpeed: Float = 1f,
    // Hotbar sentuh: mengembalikan slot 0..8 di titik sentuh (atau -1). Null = fitur mati.
    hotbarSlotAt: ((Offset) -> Int)? = null,
    onHotbarSelect: (Int) -> Unit = {},
    // Mod TouchController tersambung: sentuhan jari saat bermain juga diteruskan mentah ke penerima ini
    // (koordinat 0..1), sementara lapisan ini tetap bekerja seperti biasa.
    touchSink: TouchSink? = null,
    onCursorPositionChange: (Offset) -> Unit,
    onPhysicalMouseModeChange: (Boolean) -> Unit = {},
    onMouse: () -> Unit = {},
    onTouch: () -> Unit = {},
    onTap: (Offset) -> Unit = { pos ->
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
    onLongPress: (Offset) -> Unit = {
        CallbackBridge.putMouseEvent(LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_LEFT, true)
    },
    onLongPressEnd: () -> Unit = {
        CallbackBridge.putMouseEvent(LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_LEFT, false)
    },
    onCapturedMove: (Offset) -> Unit = { delta ->
        CallbackBridge.sendCursorDelta(delta.x, delta.y)
    }
) {
    val coroutineScope = rememberCoroutineScope()
    val viewConfiguration = LocalViewConfiguration.current
    val haptic = LocalHapticFeedback.current
    val currentControlMode by rememberUpdatedState(controlMode)
    val currentCursorMode by rememberUpdatedState(cursorMode)
    val currentCursorPos by rememberUpdatedState(cursorPosition)
    val currentSensitivity by rememberUpdatedState(cursorSensitivity)
    val currentPhysicalCursorSpeed by rememberUpdatedState(physicalCursorSpeed)
    val currentPhysicalCameraSpeed by rememberUpdatedState(physicalCameraSpeed)
    val currentTouchAttack by rememberUpdatedState(touchAttackEnabled)
    val currentHotbarSlotAt by rememberUpdatedState(hotbarSlotAt)
    val currentOnHotbarSelect by rememberUpdatedState(onHotbarSelect)
    val currentTouchSink by rememberUpdatedState(touchSink)
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnLongPress by rememberUpdatedState(onLongPress)
    val currentOnLongPressEnd by rememberUpdatedState(onLongPressEnd)
    val currentOnCapturedMove by rememberUpdatedState(onCapturedMove)
    val currentOnCursorPositionChange by rememberUpdatedState(onCursorPositionChange)
    val currentOnPhysicalMouseModeChange by rememberUpdatedState(onPhysicalMouseModeChange)
    val currentOnMouse by rememberUpdatedState(onMouse)
    val currentOnTouch by rememberUpdatedState(onTouch)
    // Blok sentuh di bawah tidak pernah dimulai ulang, jadi nilai yang bisa berubah dibaca lewat State.
    val currentScreenWidth by rememberUpdatedState(screenWidth)
    val currentScreenHeight by rememberUpdatedState(screenHeight)

    val isCaptured = currentCursorMode == CURSOR_DISABLED

    // Mouse fisik sedang dipakai (diketahui dari event, bukan dari pengaturan). Di menu, mouse ditangkap dan
    // kursor yang terlihat milik launcher; bila Android belum memberi capture, penunjuk sistem jadi cadangan.
    var isPhysicalMouseMode by remember { mutableStateOf(PhysicalMouseChecker.physicalMouseConnected) }

    // Mouse sungguhan (bukan touchpad, bukan stylus) terlihat memakai event. Hanya ini yang boleh ditangkap di
    // menu. Tidak diisi dari daftar perangkat: sebagian keyboard 2.4G memuat antarmuka mouse yang tidak pernah
    // bergerak, dan itu akan menyembunyikan penunjuk sistem tanpa ada mouse yang dipakai.
    var realMouseActive by remember { mutableStateOf(false) }

    fun checkPhysicalMouseMode(using: Boolean) {
        if (!using) realMouseActive = false
        if (isPhysicalMouseMode != using) {
            isPhysicalMouseMode = using
            currentOnPhysicalMouseModeChange(using)
        }
    }

    // Mouse fisik ditangkap Android (penunjuk sistem hilang) dalam dua keadaan:
    //  - bermain (kursor game terkunci): gerakan relatif menggerakkan kamera;
    //  - menu, selama mouse fisik sedang dipakai dan tidak ada lapisan launcher di atas game: gerakan relatif
    //    menggeser kursor milik launcher (digambar GameActivity), sama seperti jari di mode trackpad.
    // Penunjuk sistem hanya dipakai sebagai cadangan selama Android belum benar-benar memberi capture.
    val menuCaptureWanted = !isCaptured && realMouseActive && menuCaptureAllowed
    val capturePointer = isCaptured || menuCaptureWanted
    val captureHeld by LauncherMouse.captureHeld
    val launcherMouseOn = menuCaptureWanted && captureHeld

    // Bentuk penunjuk sistem mengikuti bentuk kursor game. State-nya hanya dibaca di FocusableBox,
    // jadi pergantian bentuk tidak menyusun ulang lapisan ini.
    val cursorShapeState = ZLBridgeStates.cursorShape.collectAsStateWithLifecycle()
    val hoverIcon = remember { derivedStateOf { cursorShapeState.value.composeIcon } }

    // Penerus tombol dan gulir mouse fisik ke game. Satu instance dipakai kedua jalur (menu dan bermain).
    val sendMouseButton = remember<(Int, Boolean) -> Unit> {
        { button, pressed ->
            val glfwBtn = MouseButtons.toGlfw(button)
            if (glfwBtn != null) {
                MouseDiag.buttonsSent++
                // Pintu bersama semua jalur mouse fisik: tekan/lepas ganda dibuang, dan tombol yang tertahan
                // bisa dilepas sekaligus saat fokus hilang (MenuMouse.reset).
                MenuMouse.sendButton(glfwBtn, pressed)
            } else {
                MouseDiag.buttonsDropped++
            }
        }
    }
    val sendMouseScroll = remember<(Offset) -> Unit> {
        { scroll ->
            MouseDiag.scrollSent++
            CallbackBridge.sendScroll(scroll.x.toDouble(), scroll.y.toDouble())
        }
    }

    val composeFocusCount by SdlBridge.composeFocus.collectAsStateWithLifecycle()

    fun sendScaledCursor(x: Float, y: Float) {
        val winW = CallbackBridge.windowWidth
        val winH = CallbackBridge.windowHeight
        val sw = currentScreenWidth
        val sh = currentScreenHeight
        val targetX = if (sw > 0 && winW > 0) x * (winW.toFloat() / sw) else x
        val targetY = if (sh > 0 && winH > 0) y * (winH.toFloat() / sh) else y
        CallbackBridge.sendCursorPos(targetX, targetY)
    }

    // Mouse launcher di menu: menggeser kursor launcher sebesar gerakan relatif mouse, lalu memberi tahu game.
    fun moveMenuCursor(delta: Offset) {
        val cur = currentCursorPos()
        val sens = currentSensitivity * currentPhysicalCursorSpeed
        val nx = (cur.x + delta.x * sens).coerceIn(0f, currentScreenWidth)
        val ny = (cur.y + delta.y * sens).coerceIn(0f, currentScreenHeight)
        MouseDiag.cursorSent++
        currentOnCursorPositionChange(Offset(nx, ny))
        sendScaledCursor(nx, ny)
    }

    // Game bisa memindahkan kursornya sendiri (ke tengah saat layar baru terbuka): posisi kursor launcher
    // disamakan sebelum klik dan gulir.
    DisposableEffect(Unit) {
        LauncherMouse.syncCursor = {
            val p = currentCursorPos()
            sendScaledCursor(p.x, p.y)
        }
        onDispose { LauncherMouse.syncCursor = null }
    }

    FocusableBox(
        modifier = modifier
            .fillMaxSize()
            // 1. Touchscreen input processing.
            // Kunci Unit: blok ini TIDAK dimulai ulang saat mode kursor atau mode kontrol berganti.
            // Dulu dimulai ulang tiap inventori dibuka/ditutup, sehingga jari yang sudah menempel
            // dilupakan dan baru bergerak lagi setelah diangkat. Semua nilai berubah dibaca lewat State.
            .pointerInput(Unit) {
                coroutineScope {
                    var activePointerId: PointerId? = null
                    var startPosition = Offset.Zero
                    var isDragging = false
                    var longPressTriggered = false
                    var longPressJob: Job? = null
                    // Slot hotbar yang disentuh jari ini (-1 = bukan hotbar). Hanya saat bermain.
                    var hotbarSlot = -1
                    // Jari KEDUA yang mengetuk hotbar saat jari pertama masih memegang kamera (atau ketukan lain).
                    // Dulu hanya satu jari yang dilacak, jadi hotbar tidak bisa diketuk selama layar sedang digeser.
                    // Jari ini tidak menggerakkan kamera; ketukan singkatnya saja yang memilih slot.
                    var hotbarPointerId: PointerId? = null
                    var hotbarPointerSlot = -1
                    var hotbarPointerStart = Offset.Zero
                    var hotbarPointerMoved = false
                    // Jari CADANGAN di area kosong saat jari pertama sudah ada (mis. telapak atau jempol lain yang
                    // cuma menempel). Dulu jari ini diabaikan total, jadi kamera tidak bisa digeser.
                    var lookPointerId: PointerId? = null
                    var lookStart = Offset.Zero
                    var lookDragging = false
                    // Jari yang sedang diteruskan ke mod.
                    val forwarder = TouchForwarder()
                    // Status kursor terkunci pada kejadian sebelumnya, untuk mendeteksi pergantian mode.
                    var lastCaptured = currentCursorMode == CURSOR_DISABLED
                    // Mode Ketuk di menu: geseran jari ke atas/bawah dikumpulkan di sini, lalu dikirim ke game sebagai
                    // roda mouse (satu langkah tiap scrollStepPx). Tanpa ini daftar (mod, dunia, pengaturan) tidak bisa
                    // digulir dengan jari, karena game hanya mengenal roda mouse dan tombol kiri yang ditahan.
                    var scrollAccum = 0f
                    val scrollStepPx = viewConfiguration.touchSlop * 3f
                    // Penyaring gerak kamera: meredam getaran jari yang diam dan loncatan saat jari lain menekan
                    // tombol (lihat LookJitterFilter). Batasnya setengah dp, jadi sama di layar mana pun.
                    val lookFilter = LookJitterFilter()
                    val lookBandPx = 0.5.dp.toPx()
                    fun emitLook(d: Offset, nowMs: Long) {
                        val on = SettingsManager.settings.value.lookJitterFilter
                        if (lookFilter.accept(d.x, d.y, nowMs, lookBandPx, on)) {
                            currentOnCapturedMove(Offset(lookFilter.outX, lookFilter.outY))
                        }
                    }

                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()

                            // Jumlah jari yang menempel: saat berubah (jari lain menekan tombol), bidang sentuh jari
                            // kamera ikut bergeser sedikit dan kamera bisa meloncat; penyaring menahannya sekejap.
                            var pressedNow = 0
                            val allChanges = event.changes
                            for (pi in allChanges.indices) {
                                if (allChanges[pi].pressed) pressedNow++
                            }
                            if (allChanges.isNotEmpty()) lookFilter.onPointers(pressedNow, allChanges[0].uptimeMillis)

                            // Mod TouchController (lihat touchSink di atas).
                            val sink = currentTouchSink
                            if (sink != null) {
                                // Berdampingan: sentuhan tetap diproses launcher di bawah (tidak dikonsumsi),
                                // dan salinannya dikirim ke mod hanya saat bermain (kursor terkunci). Di menu
                                // game launcher yang bekerja sendiri, kalau tidak klik akan terhitung dua kali.
                                val invW = if (currentScreenWidth > 0f) 1f / currentScreenWidth else 0f
                                val invH = if (currentScreenHeight > 0f) 1f / currentScreenHeight else 0f
                                val fChanges = event.changes
                                for (ci in fChanges.indices) {
                                    val c = fChanges[ci]
                                    if (c.type != PointerType.Touch) continue
                                    val key = c.id.value
                                    if (c.changedToDown()) {
                                        // Jari yang sudah dipakai tombol launcher (sudah dikonsumsi) tidak ikut dikirim.
                                        if (!c.isConsumed && currentCursorMode == CURSOR_DISABLED) {
                                            forwarder.down(sink, key, c.position.x * invW, c.position.y * invH)
                                        }
                                    } else if (c.changedToUpIgnoreConsumed()) {
                                        forwarder.up(sink, key)
                                    } else if (c.pressed && c.positionChanged()) {
                                        forwarder.move(sink, key, c.position.x * invW, c.position.y * invH)
                                    }
                                }
                            }

                            // Mode kursor berganti (inventori dibuka/ditutup) saat jari sudah menempel: jari yang
                            // sama diteruskan ke mode baru tanpa harus diangkat dulu.
                            val capturedNow0 = currentCursorMode == CURSOR_DISABLED
                            if (capturedNow0 != lastCaptured) {
                                lastCaptured = capturedNow0
                                // Ketukan hotbar tambahan tidak berlaku lagi setelah mode berganti (inventori dibuka/ditutup).
                                hotbarPointerId = null
                                lookPointerId = null
                                val heldId = activePointerId
                                if (heldId != null) {
                                    longPressJob?.cancel()
                                    if (longPressTriggered) {
                                        // Tombol kiri yang sedang ditahan dilepas, supaya tidak ikut tertahan di mode baru.
                                        longPressTriggered = false
                                        currentOnLongPressEnd()
                                    }
                                    hotbarSlot = -1
                                    // Dianggap sudah menggeser: jari langsung menggerakkan kamera/kursor, dan saat
                                    // diangkat tidak menghasilkan ketukan (pukul/klik) yang tidak disengaja.
                                    isDragging = true
                                    val heldChange = event.changes.firstFast { it.id == heldId }
                                    if (heldChange != null) {
                                        startPosition = heldChange.position
                                        if (!capturedNow0 && currentControlMode == MouseControlMode.CLICK) {
                                            currentOnCursorPositionChange(heldChange.position)
                                            sendScaledCursor(heldChange.position.x, heldChange.position.y)
                                        }
                                    }
                                }
                            }

                            // Touch Down (perulangan biasa: tanpa membuat daftar baru di tiap kejadian sentuh)
                            val changes = event.changes
                            for (ci in changes.indices) {
                                val downEvent = changes[ci]
                                if (!downEvent.changedToDown() || downEvent.type != PointerType.Touch) {
                                    continue
                                }

                                checkPhysicalMouseMode(false)
                                currentOnTouch()

                                // Jari tambahan saat bermain (kursor terkunci): satu jari sudah memegang kamera atau
                                // ketukan, tetapi hotbar tetap harus bisa diketuk dengan jari lain.
                                if (activePointerId != null && !downEvent.isConsumed &&
                                    hotbarPointerId == null && currentCursorMode == CURSOR_DISABLED
                                ) {
                                    val lookup = currentHotbarSlotAt
                                    if (lookup != null) {
                                        val slotHere = lookup(downEvent.position)
                                        if (slotHere >= 0) {
                                            // Jari baru jatuh di hotbar: ketukan singkatnya memilih slot dan jari
                                            // pertama (kamera) tidak terganggu.
                                            hotbarPointerId = downEvent.id
                                            hotbarPointerSlot = slotHere
                                            hotbarPointerStart = downEvent.position
                                            hotbarPointerMoved = false
                                        } else if (hotbarSlot >= 0 && !isDragging && !longPressTriggered) {
                                            // Jari pertama masih menunggu ketukan di hotbar, lalu jari baru jatuh di luar
                                            // hotbar: jari baru menjadi jari kamera, jari pertama tetap menjadi ketukan hotbar.
                                            hotbarPointerId = activePointerId
                                            hotbarPointerSlot = hotbarSlot
                                            hotbarPointerStart = startPosition
                                            hotbarPointerMoved = false
                                            longPressJob?.cancel()
                                            activePointerId = null
                                            hotbarSlot = -1
                                        }
                                    }
                                }

                                // Jari tambahan yang bukan untuk hotbar: calon penggeser kamera (yang terbaru dipakai).
                                if (activePointerId != null && !downEvent.isConsumed &&
                                    downEvent.id != hotbarPointerId && currentCursorMode == CURSOR_DISABLED
                                ) {
                                    lookPointerId = downEvent.id
                                    lookStart = downEvent.position
                                    lookDragging = false
                                }

                                if (activePointerId == null && !downEvent.isConsumed) {
                                    activePointerId = downEvent.id
                                    startPosition = downEvent.position
                                    isDragging = false
                                    longPressTriggered = false
                                    scrollAccum = 0f
                                    lookFilter.reset()

                                    val capturedNow = currentCursorMode == CURSOR_DISABLED
                                    hotbarSlot = if (capturedNow) {
                                        currentHotbarSlotAt?.invoke(downEvent.position) ?: -1
                                    } else {
                                        -1
                                    }

                                    if (!capturedNow && currentControlMode == MouseControlMode.CLICK) {
                                        currentOnCursorPositionChange(downEvent.position)
                                        sendScaledCursor(downEvent.position.x, downEvent.position.y)
                                    }

                                    longPressJob?.cancel()
                                    // Di menu dengan mode Ketuk, tahan singkat sudah cukup untuk "memegang" scrollbar/slider.
                                    val menuGrab = !capturedNow && currentControlMode == MouseControlMode.CLICK
                                    val holdMs = if (menuGrab) {
                                        minOf(viewConfiguration.longPressTimeoutMillis, MENU_GRAB_HOLD_MS)
                                    } else {
                                        viewConfiguration.longPressTimeoutMillis
                                    }
                                    longPressJob = launch {
                                        delay(holdMs)
                                        // Saat bermain (kursor terkunci), tahan di layar hanya memukul bila diizinkan
                                        if (!isDragging && activePointerId == downEvent.id && hotbarSlot < 0 &&
                                            (!capturedNow || currentTouchAttack)
                                        ) {
                                            longPressTriggered = true
                                            if (menuGrab) {
                                                // Getar singkat: tanda tombol kiri sudah menempel, jari boleh digeser.
                                                try {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                } catch (_: Throwable) {
                                                }
                                            }
                                            val targetPos = if (capturedNow) {
                                                Offset.Zero
                                            } else if (currentControlMode == MouseControlMode.CLICK) {
                                                startPosition
                                            } else {
                                                currentCursorPos()
                                            }
                                            currentOnLongPress(targetPos)
                                        }
                                    }
                                }
                            }

                            // Gerakan jari cadangan pada kejadian ini (nol bila diam).
                            var lookDelta = Offset.Zero
                            lookPointerId?.let { id ->
                                val lc = event.changes.firstFast { it.id == id }
                                if (lc == null || !lc.pressed) {
                                    lookPointerId = null
                                } else if (currentCursorMode == CURSOR_DISABLED) {
                                    if (lookDragging) {
                                        lookDelta = lc.positionChange()
                                    } else if ((lc.position - lookStart).getDistance() > viewConfiguration.touchSlop) {
                                        lookDragging = true
                                        lookDelta = lc.position - lookStart
                                    }
                                    lc.consume()
                                }
                            }

                            // Touch Move
                            activePointerId?.let { pointerId ->
                                event.changes.firstFast { it.id == pointerId && it.positionChanged() && !it.isConsumed }?.let { moveChange ->
                                    val distanceFromStart = (moveChange.position - startPosition).getDistance()
                                    // Kejadian ini baru melewati ambang geser: gerak sebelumnya (di dalam ambang)
                                    // belum dipakai di beberapa mode, jadi dihitung dari titik awal agar tidak hilang.
                                    var crossedSlop = false
                                    if (!isDragging && distanceFromStart > viewConfiguration.touchSlop) {
                                        isDragging = true
                                        crossedSlop = true
                                        longPressJob?.cancel()
                                    }

                                    if (currentCursorMode == CURSOR_DISABLED) {
                                        // In gameplay: touch drag rotates the camera. Ketukan di hotbar tidak
                                        // menggoyang kamera selama jari belum benar-benar menggeser.
                                        if (hotbarSlot < 0 || isDragging) {
                                            val delta = if (crossedSlop && hotbarSlot >= 0) {
                                                moveChange.position - startPosition
                                            } else {
                                                moveChange.positionChange()
                                            }
                                            // Dua jari bergerak bersamaan: pakai yang geraknya lebih besar, jangan
                                            // dijumlah, supaya jari yang cuma gemetar tidak mengalahkan jari yang
                                            // membidik dan kamera tidak jadi dua kali lebih cepat.
                                            if (delta.getDistanceSquared() >= lookDelta.getDistanceSquared()) {
                                                emitLook(delta, moveChange.uptimeMillis)
                                                lookDelta = Offset.Zero
                                            }
                                        }
                                    } else {
                                        // In menu: move cursor
                                        if (currentControlMode == MouseControlMode.SLIDE) {
                                            if (isDragging || longPressTriggered) {
                                                val delta = if (crossedSlop && !longPressTriggered) {
                                                    moveChange.position - startPosition
                                                } else {
                                                    moveChange.positionChange()
                                                }
                                                val cur = currentCursorPos()
                                                val newX = (cur.x + delta.x * currentSensitivity).coerceIn(0f, currentScreenWidth)
                                                val newY = (cur.y + delta.y * currentSensitivity).coerceIn(0f, currentScreenHeight)
                                                val newPos = Offset(newX, newY)
                                                currentOnCursorPositionChange(newPos)
                                                sendScaledCursor(newX, newY)
                                            }
                                        } else {
                                            currentOnCursorPositionChange(moveChange.position)
                                            sendScaledCursor(moveChange.position.x, moveChange.position.y)
                                            // Geser jari = gulir daftar (isi daftar mengikuti jari). Tidak berlaku saat jari
                                            // menahan tombol kiri (tekan-tahan), supaya scrollbar putih dan slider tetap
                                            // bisa diseret seperti biasa.
                                            if (isDragging && !longPressTriggered) {
                                                scrollAccum += if (crossedSlop) {
                                                    moveChange.position.y - startPosition.y
                                                } else {
                                                    moveChange.positionChange().y
                                                }
                                                while (scrollAccum >= scrollStepPx) {
                                                    // Jari turun: isi daftar turun, tampilkan yang di atas.
                                                    CallbackBridge.sendScroll(0.0, 1.0)
                                                    scrollAccum -= scrollStepPx
                                                }
                                                while (scrollAccum <= -scrollStepPx) {
                                                    CallbackBridge.sendScroll(0.0, -1.0)
                                                    scrollAccum += scrollStepPx
                                                }
                                            }
                                        }
                                    }
                                    moveChange.consume()
                                }
                            }

                            // Touch Up
                            activePointerId?.let { pointerId ->
                                event.changes.firstFast { it.id == pointerId && it.changedToUpIgnoreConsumed() }?.let { upChange ->
                                    longPressJob?.cancel()
                                    if (longPressTriggered) {
                                        currentOnLongPressEnd()
                                    } else if (!isDragging) {
                                        if (hotbarSlot >= 0 && currentCursorMode == CURSOR_DISABLED) {
                                            // Ketuk hotbar = pilih slot (gaya Bedrock)
                                            currentOnHotbarSelect(hotbarSlot)
                                        } else if (currentCursorMode == CURSOR_DISABLED) {
                                            // Ketuk layar saat bermain = pukul; hanya bila diizinkan di Pengaturan
                                            if (currentTouchAttack) {
                                                CallbackBridge.putMouseEvent(LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_LEFT)
                                            }
                                        } else {
                                            val clickPos = if (currentControlMode == MouseControlMode.CLICK) {
                                                upChange.position
                                            } else {
                                                currentCursorPos()
                                            }
                                            currentOnTap(clickPos)
                                        }
                                    }
                                    upChange.consume()
                                    activePointerId = null
                                    hotbarSlot = -1

                                    // Jari pertama diangkat, jari cadangan masih menempel: ia mengambil alih kamera
                                    // tanpa harus diangkat dulu. Dianggap sudah menggeser, jadi tidak memukul.
                                    val nextId = lookPointerId
                                    val next = if (nextId == null) null else {
                                        event.changes.firstFast { it.id == nextId && it.pressed }
                                    }
                                    if (next != null && currentCursorMode == CURSOR_DISABLED) {
                                        activePointerId = next.id
                                        startPosition = next.position
                                        isDragging = true
                                        longPressTriggered = false
                                    }
                                    lookPointerId = null
                                }
                            }

                            // Jari pertama diam atau geraknya lebih kecil: kamera mengikuti jari cadangan.
                            if (lookDelta != Offset.Zero) {
                                emitLook(lookDelta, event.changes[0].uptimeMillis)
                            }

                            // Jari hotbar tambahan: tidak menggerakkan kamera. Bila diangkat tanpa bergeser, slotnya dipilih.
                            hotbarPointerId?.let { hotbarId ->
                                val hc = event.changes.firstFast { it.id == hotbarId }
                                if (hc == null) {
                                    hotbarPointerId = null
                                } else if (hc.changedToUpIgnoreConsumed()) {
                                    if (!hotbarPointerMoved && currentCursorMode == CURSOR_DISABLED) {
                                        currentOnHotbarSelect(hotbarPointerSlot)
                                    }
                                    hc.consume()
                                    hotbarPointerId = null
                                } else if (!hotbarPointerMoved &&
                                    (hc.position - hotbarPointerStart).getDistance() > viewConfiguration.touchSlop
                                ) {
                                    hotbarPointerMoved = true
                                }
                            }

                            if (!event.changes.anyPressed()) {
                                activePointerId = null
                                hotbarSlot = -1
                                hotbarPointerId = null
                                lookPointerId = null
                                isDragging = false
                                longPressJob?.cancel()
                            }
                        }
                    }
                }
            }
            // 2. Mouse fisik di menu game (kursor tidak terkunci): posisi absolut, klik, gulir.
            .then(
                Modifier.physicalMouseHover(
                    // Mati hanya bila capture benar-benar dipegang (bermain, atau mouse launcher di menu).
                    // Selama menunggu capture di menu, penunjuk sistem tetap berfungsi sebagai cadangan.
                    disabled = isCaptured || launcherMouseOn,
                    onMouse = {
                        checkPhysicalMouseMode(true)
                        currentOnMouse()
                    },
                    onRealMouse = { realMouseActive = true },
                    onStylus = { realMouseActive = false },
                    onMouseMove = { pos ->
                        val newX = pos.x.coerceIn(0f, currentScreenWidth)
                        val newY = pos.y.coerceIn(0f, currentScreenHeight)
                        MouseDiag.cursorSent++
                        currentOnCursorPositionChange(Offset(newX, newY))
                        sendScaledCursor(newX, newY)
                    },
                    onMouseScroll = sendMouseScroll,
                    onMouseButton = sendMouseButton
                )
            ),
        requestKey = cursorMode to composeFocusCount,
        hoverIcon = hoverIcon
    )

    // 3. Pointer capture (aktif saat bermain / CURSOR_DISABLED): gerakan relatif jadi delta kamera.
    PhysicalMouseCapture(
        enabled = capturePointer,
        onMouse = {
            checkPhysicalMouseMode(true)
            currentOnMouse()
        },
        onRealMouse = { realMouseActive = true },
        onMouseMove = { delta ->
            if (currentCursorMode == CURSOR_DISABLED) {
                MouseDiag.deltaSent++
                currentOnCapturedMove(delta * currentPhysicalCameraSpeed)
            } else {
                moveMenuCursor(delta)
            }
        },
        onMouseScroll = { scroll ->
            if (currentCursorMode != CURSOR_DISABLED) LauncherMouse.syncCursor?.invoke()
            sendMouseScroll(scroll)
        },
        onMouseButton = { button, pressed ->
            if (currentCursorMode == CURSOR_DISABLED) {
                sendMouseButton(button, pressed)
            } else {
                // Menu: pelacak yang sama dengan klik kanan KEYCODE_BACK, jadi tidak terkirim dua kali.
                MenuMouse.setButton(button, pressed)
            }
        }
    )
}

/** Pengganti firstOrNull untuk jalur sentuhan: perulangan berindeks tanpa membuat iterator. */
internal inline fun List<PointerInputChange>.firstFast(predicate: (PointerInputChange) -> Boolean): PointerInputChange? {
    for (i in indices) {
        val c = this[i]
        if (predicate(c)) return c
    }
    return null
}

internal fun List<PointerInputChange>.anyPressed(): Boolean {
    for (i in indices) {
        if (this[i].pressed) return true
    }
    return false
}
