package com.israadev.nuxlauncher.ui.control

import android.graphics.Paint
import android.graphics.Typeface
import android.os.SystemClock
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.israadev.nuxlauncher.FpsMode
import com.israadev.nuxlauncher.core.controls.models.ControlShowMode
import com.israadev.nuxlauncher.core.controls.models.ScrollDirection
import com.israadev.nuxlauncher.core.controls.models.CustomControlButton
import com.israadev.nuxlauncher.core.controls.models.HiddenUi
import com.israadev.nuxlauncher.core.controls.ControlLayers
import com.israadev.nuxlauncher.core.controls.ControlLimits
import com.israadev.nuxlauncher.core.controls.ControlLook
import com.israadev.nuxlauncher.core.controls.JoystickLogic
import com.israadev.nuxlauncher.core.controls.MacroIO
import com.israadev.nuxlauncher.core.controls.MacroRegistry
import com.israadev.nuxlauncher.core.controls.MacroRunner
import com.israadev.nuxlauncher.core.controls.MacroScript
import com.israadev.nuxlauncher.core.controls.models.MacroRunMode
import com.israadev.nuxlauncher.core.settings.SettingsManager
import com.movtery.inputmap.keycodes.LwjglGlfwKeycode
import com.movtery.zalithlauncher.bridge.CURSOR_DISABLED
import com.movtery.zalithlauncher.bridge.ZLBridgeStates
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.lwjgl.glfw.CallbackBridge
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Lapisan semua tombol layar di atas game. Tiap tombol hanya satu simpul yang menggambar dirinya
 * sendiri di kanvas ([ControlSkin]); posisi dihitung saat tata letak, bukan saat penyusunan.
 * Angka FPS dibaca lewat lambda di dalam teks FPS saja, jadi pembaruan 2x per detik tidak
 * menyusun ulang tombol lain. Tombol gerigi hanya membuka menu; keluar dari game lewat tombol
 * merah di dalam menu. Pil menu (gerigi + mata, lihat [isMenuPill]) selalu tampil, juga saat UI disembunyikan, supaya
 * menu tetap terbuka dengan satu ketukan tanpa memunculkan UI dulu.
 *
 * Tiap tombol punya lapisan gambar (RenderNode) sendiri. Tanpa itu, satu tombol yang berubah
 * (ditekan, angka FPS baru, kenop joystick bergeser) membuat thread utama merekam ulang gambar
 * SEMUA tombol, jadi makin banyak tombol makin berat tiap sentuhan. Dengan lapisan sendiri hanya
 * tombol yang berubah yang direkam ulang; tombol lain cukup memakai daftar gambar yang sudah ada.
 *
 * Dua mode tampil: tiap tombol biasa punya [CustomControlButton.showMode] (selalu / hanya saat main /
 * hanya saat menu). [inMenu] true bila game sedang menampilkan kursor (inventori, chat, jeda). Tombol
 * yang tidak cocok dengan mode saat ini tidak disusun sama sekali, jadi tidak membebani layar.
 *
 * Layer tombol (lihat [ControlLayers]): tombol yang berada di layer tersembunyi tidak disusun sama sekali. Himpunan layer
 * tersembunyi hanya hidup selama lapisan ini ada (dimulai dari tanda tiap tombol) dan diubah oleh tombol yang punya
 * kejadian layer. Tombol sistem tidak pernah punya layer.
 */
@Composable
fun GameControlsLayer(
    buttons: List<CustomControlButton>,
    screenWidth: Float,
    screenHeight: Float,
    controlsVisible: Boolean,
    fpsMode: FpsMode,
    consoleVisible: Boolean,
    keyboardActive: Boolean,
    fps: () -> Int,
    perfText: () -> String,
    perfWarn: () -> Boolean,
    onFpsClick: () -> Unit,
    onToggleKeyboard: () -> Unit,
    onToggleControls: () -> Unit,
    onOpenMenu: () -> Unit,
    // Game sedang menampilkan kursor (menu/GUI). Dibaca dari status kursor game, bukan dari layar.
    inMenu: Boolean = false,
    // Tampilan FPS dan RAM dimatikan pemain (Pengaturan atau menu dalam game).
    fpsHudEnabled: Boolean = true,
    // Tiap tombol menjadi jendela kecil sendiri (bukan satu lapisan penuh layar). Dipakai kontrol Amber di atas mesin
    // Starling saat menu terbuka: hanya area tombol yang menerima sentuhan, sisanya langsung ke mesin di bawahnya.
    buttonsAsWindows: Boolean = false
) {
    val density = LocalDensity.current
    // Layanan getar sistem disimpan sekali (satu pencarian layanan); getarnya sendiri hanya jalan bila fitur dinyalakan.
    val hapticContext = LocalContext.current
    remember { ButtonHaptics.bind(hapticContext) }
    // Lapisan tombol hilang (game ditutup): hentikan semua makro supaya tidak ada yang jalan sendiri.
    DisposableEffect(Unit) {
        onDispose { MacroRegistry.stopAll() }
    }
    // Ada pil menu: tombol "sembunyikan GUI" yang berdiri sendiri tidak digambar (fungsinya sudah ada di pil).
    val hasPill = buttons.any { it.isMenuPill() }
    // Layer yang sedang tersembunyi. Dimulai ulang hanya bila tanda layer di tata letak berubah (bukan tiap tombol digeser).
    val layerSeed = remember(buttons) { ControlLayers.initiallyHidden(buttons) }
    val hiddenLayersState = remember(layerSeed) { mutableStateOf(layerSeed) }
    val hiddenLayers = hiddenLayersState.value
    val runLayerEvents = remember(hiddenLayersState) {
        { events: List<String> -> hiddenLayersState.value = ControlLayers.apply(hiddenLayersState.value, events) }
    }
    // Pengali kepekatan tombol layar dari menu dalam game ("Opasitas tombol"). derivedStateOf: tombol hanya disusun
    // ulang bila nilai ini berubah, bukan setiap kali pengaturan lain disimpan.
    val settingsState = SettingsManager.settings.collectAsState()
    val opacityScale by remember {
        derivedStateOf { settingsState.value.controlOpacityPercent.coerceIn(30, 100) / 100f }
    }
    buttons.forEach { source ->
        // Kotak teks tidak membuat jendela sendiri saat tiap tombol jadi jendela: jendela menelan sentuhan di areanya.
        if (ControlLayers.shown(source, hiddenLayers) && !(source.isLabel && buttonsAsWindows)) key(source.id) {
            // Tampilan FPS dan RAM lebih lebar dari tombol FPS lama; ukurannya diperlebar di sini saja,
            // tata letak yang tersimpan tidak berubah. Tombol biasa dan joystick mengalikan kepekatannya dengan
            // opasitas dari menu dalam game; tombol sistem (pil menu, FPS) tidak, supaya menunya selalu terlihat.
            val btn = remember(source, opacityScale) {
                if (source.isSystem && source.systemAction == "FPS") {
                    source.copy(
                        widthDp = maxOf(source.widthDp, FPS_HUD_MIN_WIDTH_DP),
                        heightDp = maxOf(source.heightDp, FPS_HUD_MIN_HEIGHT_DP)
                    )
                } else if (!source.isSystem && opacityScale < 1f) {
                    source.copy(opacity = (source.opacity * opacityScale).coerceAtLeast(ControlLimits.MIN_OPACITY))
                } else {
                    source
                }
            }
            val widthPx = with(density) { btn.shownWidthDp().dp.toPx() }
            val heightPx = with(density) { btn.heightDp.dp.toPx() }
            val left = (screenWidth * (btn.xPercent / 100f) - widthPx / 2f)
                .coerceIn(0f, (screenWidth - widthPx).coerceAtLeast(0f))
            val top = (screenHeight * (btn.yPercent / 100f) - heightPx / 2f)
                .coerceIn(0f, (screenHeight - heightPx).coerceAtLeast(0f))
            // Posisi dan lapisan gambar tiap tombol diatur PlacedAt (offset di lapisan ini, atau jendela kecil sendiri
            // bila [buttonsAsWindows]); tombol yang tidak tampil tidak membuat jendela.
            if (btn.isSystem) {
                when (btn.systemAction) {
                    "FPS" -> {
                        val show = when (fpsMode) {
                            FpsMode.NORMAL -> controlsVisible && !consoleVisible
                            FpsMode.PINNED -> !consoleVisible
                            FpsMode.SHOW_LOG -> false
                        }
                        if (show && fpsHudEnabled) {
                            PlacedAt(buttonsAsWindows, left, top) { place ->
                                FpsText(btn, place, fpsMode == FpsMode.PINNED, fps, perfText, perfWarn, onFpsClick)
                            }
                        }
                    }
                    "KEYBOARD" -> if (controlsVisible) {
                        PlacedAt(buttonsAsWindows, left, top) { place ->
                            SystemIconButton(btn, place, active = keyboardActive, onTap = onToggleKeyboard)
                        }
                    }
                    // Mata sendiri: hanya bila tata letak tidak punya pil menu. Selalu tampil supaya tombol layar
                    // bisa dimunculkan lagi.
                    "HIDE_GUI" -> if (!hasPill) {
                        PlacedAt(buttonsAsWindows, left, top) { place ->
                            SystemIconButton(btn, place, slash = !controlsVisible, onTap = onToggleControls)
                        }
                    }
                    // Pil menu: gerigi buka menu, mata sembunyikan/munculkan UI. Selalu tampil (juga saat UI
                    // disembunyikan, otomatis atau manual), jadi menu tidak perlu menunggu UI dimunculkan lagi.
                    // "CLOSE" = nama lama tombol ini di tata letak tersimpan.
                    "MENU", "CLOSE" -> PlacedAt(buttonsAsWindows, left, top) { place ->
                        MenuPillButton(
                            btn = btn,
                            modifier = place,
                            uiHidden = !controlsVisible,
                            onMenu = onOpenMenu,
                            onToggleUi = onToggleControls
                        )
                    }
                }
            } else if (controlsVisible && ControlShowMode.visible(btn.showMode, inMenu)) {
                PlacedAt(buttonsAsWindows, left, top) { place ->
                    if (btn.isJoystick) {
                        CustomVirtualJoystick(button = btn, modifier = place)
                    } else {
                        CustomVirtualButton(button = btn, modifier = place, onLayerEvents = runLayerEvents)
                    }
                }
            }
            Unit
        }
    }
}

/**
 * Menempatkan satu tombol di ([left], [top]) piksel. Biasa: offset di lapisan yang sama dengan tombol lain, dengan
 * lapisan gambar sendiri (graphicsLayer harus sebelum size/drawBehind milik tombol, supaya gambarnya masuk ke lapisan
 * itu). [asWindow]: tombol menjadi jendela kecil sendiri sebesar isinya, sehingga sentuhan di luar tombol tidak
 * ditelan dan langsung sampai ke jendela di bawahnya (dipakai kontrol Amber di atas mesin Starling saat menu terbuka).
 * Jendela tidak mengambil fokus dan tidak menutup sendiri.
 */
@Composable
private fun PlacedAt(
    asWindow: Boolean,
    left: Float,
    top: Float,
    content: @Composable (Modifier) -> Unit
) {
    if (asWindow) {
        Popup(
            alignment = Alignment.TopStart,
            offset = IntOffset(left.roundToInt(), top.roundToInt()),
            properties = PopupProperties(
                focusable = false,
                dismissOnBackPress = false,
                dismissOnClickOutside = false,
                clippingEnabled = false
            )
        ) {
            content(Modifier.graphicsLayer { })
        }
    } else {
        content(
            Modifier
                .offset { IntOffset(left.roundToInt(), top.roundToInt()) }
                .graphicsLayer { }
        )
    }
}

/**
 * Wadah makro "ketik perintah". Mengetik / atau T membuka chat, yang mengganti mode ke menu dan
 * bisa membuat tombolnya hilang di tengah jalan; kalau pengetikan ikut terhenti bersama tombolnya,
 * perintahnya setengah terkirim. Karena itu pengetikan jalan di wadah sendiri, bukan di komposisi tombol.
 */
private val macroTypingScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

/** Tombol gulir satu arah yang ditahan: jeda sebelum mulai mengulang, lalu jeda antar ulangan (ms). */
private const val SCROLL_REPEAT_DELAY_MS = 350L
private const val SCROLL_REPEAT_MS = 120L

/** Menyalurkan langkah makro "Urutan Aksi" ke input game. */
internal object BridgeMacroIO : MacroIO {
    override fun key(code: Int, down: Boolean) {
        CallbackBridge.sendKeyPress(code, down)
    }

    override fun mouse(button: Int, down: Boolean) {
        CallbackBridge.putMouseEvent(button, down)
    }

    override fun scroll(direction: Int) {
        CallbackBridge.sendScroll(0.0, if (direction >= 0) 1.0 else -1.0)
    }

    override fun char(c: Char) {
        CallbackBridge.sendChar(c, 0)
    }
}

private val fpsPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    fontFeatureSettings = "tnum"
}

/** Ukuran minimum area tampilan FPS dan RAM (dp); tombol FPS lama berukuran 84 x 26. */
private const val FPS_HUD_MIN_WIDTH_DP = 156
private const val FPS_HUD_MIN_HEIGHT_DP = 26

/**
 * Tampilan FPS dan RAM: satu pil gelap tipis berisi "58 FPS  RAM 2.1/3.6 GB", hanya dua informasi itu. Warna angka FPS
 * mengikuti kondisi (putih, kuning, merah muda) dan RAM jadi kuning bila memori HP tinggal sedikit. Ketuk membuka menu,
 * tempat tampilan ini bisa dimatikan (bisa juga lewat Pengaturan).
 *
 * Seluruhnya satu gambar kanvas tanpa lapisan tambahan: satu isian bulat dan tiga potong teks, tanpa bayangan teks
 * (pilnya yang memberi kontras). Semua nilai dibaca di dalam fase gambar saja: angka baru hanya menggambar ulang
 * pil ini, tanpa menyusun ulang atau mengukur ulang tata letak.
 */
@Composable
private fun FpsText(
    btn: CustomControlButton,
    modifier: Modifier,
    pinned: Boolean,
    fps: () -> Int,
    perfText: () -> String,
    perfWarn: () -> Boolean,
    onClick: () -> Unit
) {
    val click by rememberUpdatedState(onClick)
    Box(
        modifier = modifier
            .size(width = btn.widthDp.dp, height = btn.heightDp.dp)
            .drawBehind { drawFpsReadout(fps(), pinned, perfText(), perfWarn()) }
            .pointerInput(Unit) { detectTapGestures { click() } }
    )
}

private fun drawHudText(cv: android.graphics.Canvas, s: String, x: Float, y: Float, size: Float, spacing: Float, color: Color) {
    fpsPaint.textSize = size
    fpsPaint.letterSpacing = spacing
    fpsPaint.color = color.toArgb()
    cv.drawText(s, x, y, fpsPaint)
}

private fun DrawScope.drawFpsReadout(value: Int, pinned: Boolean, ram: String, ramWarn: Boolean) {
    val tint = when {
        value <= 0 -> Color.White.copy(alpha = 0.45f)
        value >= 50 -> Color.White.copy(alpha = 0.92f)
        value >= 25 -> ControlSkin.YellowSoft
        else -> Color(0xFFFFA399)
    }
    val numSize = 13.dp.toPx()
    val labSize = 8.dp.toPx()
    val ramSize = 9.dp.toPx()
    val gap = 3.dp.toPx()
    val sep = 9.dp.toPx()
    val padX = 9.dp.toPx()
    val num = if (value > 0) value.toString() else "--"
    val hasRam = ram.isNotEmpty()

    fpsPaint.textSize = numSize
    fpsPaint.letterSpacing = 0f
    val numW = fpsPaint.measureText(num)
    fpsPaint.textSize = labSize
    fpsPaint.letterSpacing = 0.1f
    val labW = fpsPaint.measureText("FPS")
    var ramW = 0f
    if (hasRam) {
        fpsPaint.textSize = ramSize
        fpsPaint.letterSpacing = 0f
        ramW = fpsPaint.measureText(ram)
    }

    val contentW = numW + gap + labW + (if (hasRam) sep + ramW else 0f)
    val pillW = (contentW + padX * 2f).coerceAtMost(size.width)
    val pillH = minOf(size.height, 22.dp.toPx())
    val left = (size.width - pillW) / 2f
    val top = (size.height - pillH) / 2f
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.34f),
        topLeft = Offset(left, top),
        size = androidx.compose.ui.geometry.Size(pillW, pillH),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(pillH / 2f)
    )

    val x0 = left + (pillW - contentW) / 2f
    val base = top + pillH / 2f + numSize * 0.36f
    drawIntoCanvas { c ->
        val cv = c.nativeCanvas
        drawHudText(cv, num, x0, base, numSize, 0f, tint)
        drawHudText(
            cv, "FPS", x0 + numW + gap, base, labSize, 0.1f,
            if (pinned) ControlSkin.Yellow else Color.White.copy(alpha = 0.55f)
        )
        if (hasRam) {
            drawHudText(
                cv, ram, x0 + numW + gap + labW + sep, base, ramSize, 0f,
                if (ramWarn) ControlSkin.Yellow else Color.White.copy(alpha = 0.62f)
            )
        }
    }
}

/**
 * Pil menu di kontrol layar: separuh kiri (gerigi) membuka menu, separuh kanan (mata) menyembunyikan atau memunculkan
 * UI. Bagian yang ditekan jadi kuning selama jari menahan. Hanya satu gambar kanvas; status tekan dibaca saat
 * menggambar, jadi menekan tidak menyusun ulang apa pun.
 *
 * Saat UI disembunyikan tampilannya mengikuti pilihan pemain di editor kontrol (lihat [HiddenUi]): gerigi boleh
 * dimatikan (separuh kiri tidak melakukan apa-apa, supaya menu tidak terbuka tanpa sengaja di layar yang bersih) dan pil
 * boleh memudar sendiri bila lama tidak disentuh. Menyentuhnya lagi langsung menerangkannya.
 */
@Composable
private fun MenuPillButton(
    btn: CustomControlButton,
    modifier: Modifier,
    uiHidden: Boolean,
    onMenu: () -> Unit,
    onToggleUi: () -> Unit
) {
    // 0 = tidak ada yang ditekan, 1 = gerigi (kiri), 2 = mata (kanan)
    var pressedSide by remember { mutableIntStateOf(0) }
    val spec = remember(btn, uiHidden) { skinSpecFor(btn, slash = uiHidden) }
    val openMenu by rememberUpdatedState(onMenu)
    val toggleUi by rememberUpdatedState(onToggleUi)
    // Separuh kiri tidak aktif hanya saat UI disembunyikan dan gerigi dimatikan.
    val gearOff = uiHidden && !btn.hiddenGear

    // Pudar sendiri: setelah UI disembunyikan dan tidak disentuh beberapa detik, pil memudar. Tiap sentuhan
    // ([touchTick]) menghitung ulang dari awal.
    var idleFaded by remember { mutableStateOf(false) }
    var touchTick by remember { mutableIntStateOf(0) }
    val autoFade = uiHidden && btn.hiddenAutoFade && btn.hiddenLook != HiddenUi.INVISIBLE
    LaunchedEffect(autoFade, touchTick) {
        idleFaded = false
        if (autoFade) {
            delay(HiddenUi.AUTO_FADE_DELAY_MS)
            idleFaded = true
        }
    }
    val fade by animateFloatAsState(
        targetValue = if (idleFaded) HiddenUi.AUTO_FADE_FACTOR else 1f,
        animationSpec = tween(durationMillis = if (idleFaded) 700 else 120),
        label = "menuPillFade"
    )

    Box(
        modifier = modifier
            .size(width = btn.shownWidthDp().dp, height = btn.heightDp.dp)
            // fade dibaca di sini (saat menggambar), jadi animasinya tidak menyusun ulang tombol.
            .drawBehind { drawControlButton(spec, false, pressedSide = pressedSide, fadeMul = fade) }
            .pointerInput(gearOff, autoFade) {
                detectTapGestures(
                    onPress = { at ->
                        // Hanya perlu menghitung sentuhan bila pudar sendiri menyala (tidak menyusun ulang tombol lain).
                        if (autoFade) touchTick++
                        val side = if (at.x < size.width / 2f) 1 else 2
                        if (!(side == 1 && gearOff)) {
                            ButtonHaptics.tick()
                            pressedSide = side
                            tryAwaitRelease()
                            pressedSide = 0
                        }
                    },
                    onTap = { at ->
                        if (at.x < size.width / 2f) {
                            if (!gearOff) openMenu()
                        } else {
                            toggleUi()
                        }
                    }
                )
            }
    )
}

/** Tombol sistem berbentuk ikon (keyboard, sembunyikan GUI, gerigi menu). */
@Composable
private fun SystemIconButton(
    btn: CustomControlButton,
    modifier: Modifier,
    active: Boolean = false,
    slash: Boolean = false,
    onTap: () -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    val spec = remember(btn, slash) { skinSpecFor(btn, slash = slash) }
    val tap by rememberUpdatedState(onTap)

    Box(
        modifier = modifier
            .size(width = btn.widthDp.dp, height = btn.heightDp.dp)
            .drawBehind { drawControlButton(spec, pressed || active) }
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        ButtonHaptics.tick()
                        pressed = true
                        tryAwaitRelease()
                        pressed = false
                    },
                    onTap = { tap() }
                )
            }
    )
}

/**
 * Menjalankan [block] tiap ada jari BARU yang menyentuh tombol. Sengaja bukan awaitEachGesture + awaitFirstDown:
 * keduanya menunggu SEMUA jari terangkat dulu, jadi satu jari lain atau telapak tangan yang cuma menempel di
 * tombol membuat tombol itu tidak bisa ditekan lagi.
 */
private suspend fun PointerInputScope.awaitEachNewFinger(
    block: suspend AwaitPointerEventScope.(PointerInputChange) -> Unit
) {
    awaitPointerEventScope {
        while (true) {
            val down = awaitPointerEvent().changes.firstFast { it.changedToDownIgnoreConsumed() } ?: continue
            ButtonHaptics.tick()
            block(down)
        }
    }
}

/**
 * Tombol virtual biasa, widget gulir hotbar, dan tombol makro. Tombol serang/pakai/lompat bisa
 * digeser sambil ditahan untuk memutar kamera (satu jempol untuk menggali sambil membidik), tetapi
 * hanya bila "Geser kamera dari tombol" dinyalakan di Pengaturan. Bawaannya mati: jari yang sedikit
 * bergeser saat menahan tombol (PvP) tidak boleh menggeser pandangan. Memutar kamera dengan jari
 * lain di area kosong layar tetap bekerja seperti biasa.
 */
@Composable
fun CustomVirtualButton(
    button: CustomControlButton,
    modifier: Modifier = Modifier,
    // Dipanggil saat tombol yang punya kejadian layer disentuh (lihat [ControlLayers]); hanya GameControlsLayer yang memakainya.
    onLayerEvents: (List<String>) -> Unit = {}
) {
    var isPressed by remember { mutableStateOf(false) }
    val runLayerEvents by rememberUpdatedState(onLayerEvents)
    val coroutineScope = rememberCoroutineScope()
    var turboJob by remember { mutableStateOf<Job?>(null) }
    val spec = remember(button) { skinSpecFor(button) }
    // Makro Urutan Aksi: langkah diurai sekali per perubahan; tombol tampak ditekan selama makronya jalan.
    val isSequence = button.isMacro && button.macroType == "SEQUENCE"
    val script = remember(button.macroSteps) { MacroScript.parseAll(button.macroSteps) }

    // Nilai terbaru tombol dibaca saat dilepas dari layar, bukan salinan saat pertama disusun.
    val currentButton by rememberUpdatedState(button)

    DisposableEffect(button.id) {
        onDispose {
            turboJob?.cancel()
            // Tombol kunci (toggle) yang sedang aktif dilepas saat tombolnya hilang dari layar
            // (mis. kontrol disembunyikan). Tanpa ini tombol (Shift/Ctrl, dll.) tetap tertahan di
            // game padahal tombol di layar sudah terlihat mati, dan butuh dua ketukan untuk memperbaikinya.
            // Kombinasi tombol yang sedang ditahan juga dilepas (mis. tombol hilang karena mode
            // berganti ke menu saat jari masih di atasnya), kalau tidak tombolnya tetap tertahan.
            val b = currentButton
            // Makro berulang (tahan / nyala-mati) berhenti bila tombolnya hilang dari layar; makro sekali jalan
            // dibiarkan selesai (mis. mengetik perintah yang membuka chat).
            if (b.isMacro && b.macroType == "SEQUENCE" && b.macroRunMode != MacroRunMode.ONCE) {
                MacroRegistry.stop(b.id)
            }
            val plainToggle = !b.isScroll && (
                (b.isToggle && !(b.isMacro && b.macroType == "COMMAND")) ||
                    (b.isMacro && b.macroType == "COMBO")
                )
            if (plainToggle && isPressed) {
                if (b.isMacro && b.macroType == "COMBO") {
                    val keys = if (b.macroComboKeys.isNotEmpty()) b.macroComboKeys
                    else if (b.macroComboKey != 0) listOf(b.macroComboKey) else emptyList()
                    if (b.isMouseButton) CallbackBridge.putMouseEvent(b.mouseButton, false)
                    else CallbackBridge.sendKeyPress(b.keyCode, false)
                    for (k in keys.asReversed()) CallbackBridge.sendKeyPress(k, false)
                } else if (b.isMouseButton) {
                    CallbackBridge.putMouseEvent(b.mouseButton, false)
                } else {
                    CallbackBridge.sendKeyPress(b.keyCode, false)
                }
            }
        }
    }

    // Kotak teks: hanya tulisan, tanpa pengolah sentuhan, jadi sentuhan di atasnya langsung ke game di bawahnya.
    if (button.isLabel) {
        Box(
            modifier = modifier
                .size(width = button.widthDp.dp, height = button.heightDp.dp)
                .drawBehind { drawControlButton(spec, false) }
        )
        return
    }

    // Kejadian layer (buka/tutup layer lain) dibaca di giliran awal sentuhan tanpa menelan sentuhannya, jadi tombol
    // yang juga mengirim tombol atau klik tetap bekerja seperti biasa. Hanya jari pertama yang dihitung.
    val layerGate = if (button.layerEvents.isEmpty()) {
        Modifier
    } else {
        Modifier.pointerInput(button.id, button.layerEvents) {
            awaitPointerEventScope {
                while (true) {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    runLayerEvents(button.layerEvents)
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                    } while (event.changes.any { it.pressed })
                }
            }
        }
    }

    // Gulir hotbar satu arah (dari layout Zalith 2): sekali tiap sentuh, atau diulang selama ditahan.
    if (button.scrollDirection.isNotEmpty()) {
        val dy = if (ScrollDirection.isUp(button.scrollDirection)) 1.0 else -1.0
        val once = ScrollDirection.isOnce(button.scrollDirection)
        Box(
            modifier = modifier
                .size(width = button.widthDp.dp, height = button.heightDp.dp)
                .drawBehind { drawControlButton(spec, isPressed) }
                .then(layerGate)
                .pointerInput(button.id, button.scrollDirection) {
                    awaitEachNewFinger { down ->
                        down.consume()
                        isPressed = true
                        CallbackBridge.sendScroll(0.0, dy)
                        var deadline = SystemClock.uptimeMillis() + SCROLL_REPEAT_DELAY_MS
                        try {
                            while (true) {
                                val event = if (once) {
                                    awaitPointerEvent()
                                } else {
                                    withTimeoutOrNull((deadline - SystemClock.uptimeMillis()).coerceAtLeast(1L)) { awaitPointerEvent() }
                                }
                                if (event != null) {
                                    val change = event.changes.firstFast { it.id == down.id } ?: break
                                    change.consume()
                                    if (!change.pressed) break
                                }
                                if (!once && SystemClock.uptimeMillis() >= deadline) {
                                    CallbackBridge.sendScroll(0.0, dy)
                                    deadline = SystemClock.uptimeMillis() + SCROLL_REPEAT_MS
                                }
                            }
                        } finally {
                            isPressed = false
                        }
                    }
                }
        )
        return
    }

    if (button.isScroll) {
        val density = LocalDensity.current
        val thresholdPx = with(density) { 14.dp.toPx() }

        Box(
            modifier = modifier
                .size(width = button.widthDp.dp, height = button.heightDp.dp)
                .drawBehind { drawControlScroll(spec, isPressed) }
                .pointerInput(button.id) {
                    awaitEachNewFinger { down ->
                        isPressed = true
                        val startY = down.position.y
                        var totalDragY = 0f
                        var hasDragged = false

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstFast { it.id == down.id } ?: break
                            if (!change.pressed) {
                                if (!hasDragged) {
                                    // Ketuk: setengah atas gulir naik, setengah bawah gulir turun
                                    val h = size.height
                                    if (startY < h / 2f) {
                                        CallbackBridge.sendScroll(0.0, 1.0)
                                    } else {
                                        CallbackBridge.sendScroll(0.0, -1.0)
                                    }
                                }
                                break
                            }

                            val dy = change.position.y - change.previousPosition.y
                            totalDragY += dy
                            if (abs(totalDragY) > 6f) {
                                hasDragged = true
                            }

                            if (totalDragY <= -thresholdPx) {
                                // Geser ke atas: slot hotbar sebelumnya
                                CallbackBridge.sendScroll(0.0, 1.0)
                                totalDragY = 0f
                            } else if (totalDragY >= thresholdPx) {
                                // Geser ke bawah: slot hotbar berikutnya
                                CallbackBridge.sendScroll(0.0, -1.0)
                                totalDragY = 0f
                            }
                            change.consume()
                        }
                        isPressed = false
                    }
                }
        )
        return
    }

    fun sendPress(down: Boolean) {
        // Tombol yang hanya mengatur layer tidak mengirim apa pun ke game.
        if (button.layerOnly) return
        if (button.isMouseButton) {
            CallbackBridge.putMouseEvent(button.mouseButton, down)
        } else {
            CallbackBridge.sendKeyPress(button.keyCode, down)
        }
    }

    // Tombol biasa (bukan toggle, bukan makro): tahan = aktif.
    val simple = !button.isMacro && !button.isToggle
    // Tombol yang boleh memutar kamera bila digeser (hanya bila dinyalakan di Pengaturan, lihat di bawah).
    val lookDrag = button.isMouseButton || button.keyCode == LwjglGlfwKeycode.GLFW_KEY_SPACE

    // Geser antar tombol (lihat ButtonSlide): tombol biasa mendaftar dengan posisinya di layar, dan cara
    // menekan/melepasnya (termasuk tampilan tertekan) dititipkan lewat setDown. Hanya tombol "tahan = aktif".
    val slideTarget = remember(button.id, button.isMouseButton, button.layerOnly) {
        ButtonSlide.Target(slideable = !button.isMouseButton && !button.layerOnly)
    }
    val applyDown = rememberUpdatedState<(Boolean) -> Unit> { down ->
        isPressed = down
        sendPress(down)
    }
    if (simple) {
        DisposableEffect(slideTarget) {
            slideTarget.setDown = { down -> applyDown.value(down) }
            ButtonSlide.register(slideTarget)
            onDispose { ButtonSlide.unregister(slideTarget) }
        }
    }

    val base = modifier
        .size(width = button.widthDp.dp, height = button.heightDp.dp)
        .drawBehind { drawControlButton(spec, isPressed || (isSequence && MacroRegistry.isRunning(button.id))) }
        .then(layerGate)
        .then(
            if (simple && !button.isMouseButton && !button.layerOnly) {
                Modifier.onGloballyPositioned { c ->
                    slideTarget.origin = c.positionInRoot()
                    slideTarget.size = c.size.toSize()
                }
            } else {
                Modifier
            }
        )

    Box(
        modifier = if (simple) {
            base.pointerInput(button.id, button.isMouseButton, button.mouseButton, button.keyCode, button.lookThrough) {
                val slop = 6.dp.toPx()
                val slideInset = 4.dp.toPx()
                awaitEachNewFinger { down ->
                    down.consume()
                    ButtonSlide.press(slideTarget)
                    // Dibaca tiap jari menyentuh tombol, jadi mengubah pengaturan langsung berlaku.
                    val settings = SettingsManager.settings.value
                    // "Tembus sentuhan" (dari layout Zalith 2) memutar kamera tanpa menunggu pengaturan global.
                    val canLook = (lookDrag && settings.buttonLookDrag) || button.lookThrough
                    // Tombol yang memutar kamera saat digeser (lompat/pukul bila "Geser kamera dari tombol" nyala)
                    // tidak ikut berpindah tombol: geserannya sudah punya arti lain.
                    val canSlide = settings.buttonSlide && slideTarget.slideable && !canLook
                    // Tombol yang sedang ditekan jari ini; berpindah saat jari masuk ke tombol lain.
                    var current = slideTarget
                    var last = down.position
                    var looking = false
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstFast { it.id == down.id } ?: break
                            if (!change.pressed) {
                                change.consume()
                                break
                            }
                            if (canSlide) {
                                val next = ButtonSlide.find(slideTarget.origin + change.position, slideInset, current)
                                if (next != null) {
                                    ButtonHaptics.tick()
                                    // Tombol baru ditekan dulu, baru yang lama dilepas, supaya tidak ada jeda.
                                    ButtonSlide.press(next)
                                    ButtonSlide.release(current)
                                    current = next
                                }
                            }
                            val delta = change.position - last
                            last = change.position
                            if (canLook) {
                                if (!looking && (change.position - down.position).getDistance() > slop) {
                                    looking = true
                                }
                                if (looking && ZLBridgeStates.cursorMode.value == CURSOR_DISABLED) {
                                    val sens = SettingsManager.settings.value.captureSensitivity / 100f
                                    CallbackBridge.sendCursorDelta(delta.x * sens, delta.y * sens)
                                }
                            }
                            change.consume()
                        }
                    } finally {
                        ButtonSlide.release(current)
                    }
                }
            }
        } else {
            base.pointerInput(button.id, button.isToggle, button.isMacro, button.macroType, button.macroCommand, button.macroComboKey, button.macroComboKeys, button.macroTurboIntervalMs, button.macroSteps, button.macroRunMode, button.macroRepeat, button.macroLoopDelayMs, button.macroJitterPercent) {
                detectTapGestures(
                    onPress = {
                        ButtonHaptics.tick()
                        if (button.isMacro) {
                            when (button.macroType) {
                                "COMMAND" -> {
                                    val cmd = button.macroCommand.trim()
                                    if (cmd.isNotEmpty()) {
                                        isPressed = true
                                        macroTypingScope.launch {
                                            try {
                                                if (cmd.startsWith("/")) {
                                                    CallbackBridge.sendKeyPress(LwjglGlfwKeycode.GLFW_KEY_SLASH, true)
                                                    delay(20)
                                                    CallbackBridge.sendKeyPress(LwjglGlfwKeycode.GLFW_KEY_SLASH, false)
                                                    delay(50)
                                                    val chars = cmd.substring(1)
                                                    for (ch in chars) {
                                                        CallbackBridge.sendChar(ch, 0)
                                                        delay(10)
                                                    }
                                                } else {
                                                    CallbackBridge.sendKeyPress(LwjglGlfwKeycode.GLFW_KEY_T, true)
                                                    delay(20)
                                                    CallbackBridge.sendKeyPress(LwjglGlfwKeycode.GLFW_KEY_T, false)
                                                    delay(50)
                                                    for (ch in cmd) {
                                                        CallbackBridge.sendChar(ch, 0)
                                                        delay(10)
                                                    }
                                                }
                                                delay(40)
                                                CallbackBridge.sendKeyPress(LwjglGlfwKeycode.GLFW_KEY_ENTER, true)
                                                delay(25)
                                                CallbackBridge.sendKeyPress(LwjglGlfwKeycode.GLFW_KEY_ENTER, false)
                                            } finally {
                                                delay(50)
                                                isPressed = false
                                            }
                                        }
                                        tryAwaitRelease()
                                    }
                                }
                                "COMBO" -> {
                                    val comboKeys = if (button.macroComboKeys.isNotEmpty()) {
                                        button.macroComboKeys
                                    } else if (button.macroComboKey != 0) {
                                        listOf(button.macroComboKey)
                                    } else emptyList()

                                    if (button.isToggle) {
                                        isPressed = !isPressed
                                        if (isPressed) {
                                            for (k in comboKeys) {
                                                CallbackBridge.sendKeyPress(k, true)
                                                delay(12)
                                            }
                                            sendPress(true)
                                        } else {
                                            sendPress(false)
                                            for (k in comboKeys.reversed()) {
                                                CallbackBridge.sendKeyPress(k, false)
                                                delay(12)
                                            }
                                        }
                                    } else {
                                        isPressed = true
                                        for (k in comboKeys) {
                                            CallbackBridge.sendKeyPress(k, true)
                                            delay(12)
                                        }
                                        sendPress(true)
                                        tryAwaitRelease()
                                        sendPress(false)
                                        for (k in comboKeys.reversed()) {
                                            CallbackBridge.sendKeyPress(k, false)
                                            delay(12)
                                        }
                                        isPressed = false
                                    }
                                }
                                "SEQUENCE" -> {
                                    val id = button.id
                                    val mode = button.macroRunMode
                                    if (MacroRegistry.isRunning(id)) {
                                        // Ketuk saat makro berjalan = hentikan (tombol dilepas pun melepas semua tombol tertahan).
                                        MacroRegistry.stop(id)
                                    } else if (script.isNotEmpty()) {
                                        val repeat = if (mode == MacroRunMode.ONCE) {
                                            button.macroRepeat.coerceIn(1, MacroScript.MAX_REPEAT)
                                        } else {
                                            0 // tanpa batas, berhenti saat dilepas / diketuk lagi
                                        }
                                        val loopDelay = button.macroLoopDelayMs.toLong()
                                        val jitterPct = button.macroJitterPercent
                                        MacroRegistry.start(id, macroTypingScope) {
                                            MacroRunner.run(BridgeMacroIO, script, repeat, loopDelay, jitterPct)
                                        }
                                        if (mode == MacroRunMode.HOLD) {
                                            tryAwaitRelease()
                                            MacroRegistry.stop(id)
                                        }
                                    }
                                }
                                "TURBO" -> {
                                    val interval = button.macroTurboIntervalMs.coerceAtLeast(30L)
                                    val downTime = (interval / 2).coerceAtLeast(15L)
                                    val upTime = (interval - downTime).coerceAtLeast(15L)

                                    if (button.isToggle) {
                                        isPressed = !isPressed
                                        if (isPressed) {
                                            turboJob = coroutineScope.launch {
                                                while (isActive) {
                                                    sendPress(true)
                                                    delay(MacroRunner.jitter(downTime, button.macroJitterPercent))
                                                    sendPress(false)
                                                    delay(MacroRunner.jitter(upTime, button.macroJitterPercent))
                                                }
                                            }
                                        } else {
                                            turboJob?.cancel()
                                            turboJob = null
                                            sendPress(false)
                                        }
                                    } else {
                                        isPressed = true
                                        val job = coroutineScope.launch {
                                            while (isActive) {
                                                sendPress(true)
                                                delay(MacroRunner.jitter(downTime, button.macroJitterPercent))
                                                sendPress(false)
                                                delay(MacroRunner.jitter(upTime, button.macroJitterPercent))
                                            }
                                        }
                                        tryAwaitRelease()
                                        job.cancel()
                                        sendPress(false)
                                        isPressed = false
                                    }
                                }
                                else -> {
                                    if (button.isToggle) {
                                        isPressed = !isPressed
                                        sendPress(isPressed)
                                    } else {
                                        isPressed = true
                                        sendPress(true)
                                        tryAwaitRelease()
                                        isPressed = false
                                        sendPress(false)
                                    }
                                }
                            }
                        } else {
                            if (button.isToggle) {
                                isPressed = !isPressed
                                sendPress(isPressed)
                            } else {
                                isPressed = true
                                sendPress(true)
                                tryAwaitRelease()
                                isPressed = false
                                sendPress(false)
                            }
                        }
                    }
                )
            }
        }
    )
}

/**
 * Joystick WASD dengan kunci lari: dorong sampai tepi lingkaran supaya lari otomatis (Ctrl
 * ditahan) selama maju masih ditahan. Dilepas = berhenti. Lari otomatis bisa dimatikan per joystick
 * di editor tombol ([CustomControlButton.autoSprint]).
 */
@Composable
fun CustomVirtualJoystick(
    button: CustomControlButton,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val sizePx = with(density) { button.widthDp.dp.toPx() }
    val radiusPx = sizePx / 2f
    val knobRadiusPx = radiusPx * 0.36f
    val maxDragDistance = radiusPx - knobRadiusPx

    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    var isTouching by remember { mutableStateOf(false) }
    var sprint by remember { mutableStateOf(false) }
    // Dibaca saat jari bergerak, jadi perubahan dari editor langsung dipakai tanpa menyusun ulang.
    val autoSprint by rememberUpdatedState(button.autoSprint)

    // Posisi kenop yang terakhir digambar. Kenop hanya digambar ulang bila bergeser cukup jauh:
    // jari yang ditahan hampir selalu bergetar 1-2 piksel, dan tiap penggambaran ulang berarti
    // satu frame UI penuh yang berebut GPU dan CPU dengan game.
    val shown = remember { FloatArray(2) }
    val knobStepPx = with(density) { 2.5.dp.toPx() }

    // Hitungan arah dan lari (zona mati, titik tumpu, histeresis) ada di JoystickLogic.
    val logic = remember { JoystickLogic() }

    // Status tombol arah disimpan biasa (bukan state) supaya menggeser kenop tidak menyusun ulang.
    val keys = remember { BooleanArray(4) } // W, A, S, D
    val ctrlDown = remember { BooleanArray(1) }

    fun updateKeys(needW: Boolean, needA: Boolean, needS: Boolean, needD: Boolean) {
        if (needW != keys[0]) {
            keys[0] = needW
            CallbackBridge.sendKeyPress(LwjglGlfwKeycode.GLFW_KEY_W, needW)
        }
        if (needA != keys[1]) {
            keys[1] = needA
            CallbackBridge.sendKeyPress(LwjglGlfwKeycode.GLFW_KEY_A, needA)
        }
        if (needS != keys[2]) {
            keys[2] = needS
            CallbackBridge.sendKeyPress(LwjglGlfwKeycode.GLFW_KEY_S, needS)
        }
        if (needD != keys[3]) {
            keys[3] = needD
            CallbackBridge.sendKeyPress(LwjglGlfwKeycode.GLFW_KEY_D, needD)
        }
    }

    fun setSprint(on: Boolean) {
        if (on != ctrlDown[0]) {
            ctrlDown[0] = on
            CallbackBridge.sendKeyPress(LwjglGlfwKeycode.GLFW_KEY_LEFT_CONTROL, on)
        }
        if (sprint != on) sprint = on
    }

    fun releaseAll() {
        logic.release()
        updateKeys(false, false, false, false)
        setSprint(false)
        shown[0] = 0f
        shown[1] = 0f
        knobOffset = Offset.Zero
        isTouching = false
    }

    // Terapkan hasil JoystickLogic: gambar ulang kenop hanya bila bergeser cukup jauh, kirim tombol
    // hanya bila berubah.
    fun applyLogic() {
        val kx = logic.knobX
        val ky = logic.knobY
        val ddx = kx - shown[0]
        val ddy = ky - shown[1]
        if (ddx * ddx + ddy * ddy >= knobStepPx * knobStepPx) {
            shown[0] = kx
            shown[1] = ky
            knobOffset = Offset(kx, ky)
        }
        updateKeys(logic.w, logic.a, logic.s, logic.d)
        setSprint(logic.sprint)
    }

    DisposableEffect(button.id) {
        onDispose {
            releaseAll()
        }
    }

    Box(
        modifier = modifier
            .size(button.widthDp.dp)
            .drawBehind { drawControlJoystick(button.opacity, knobOffset, isTouching, sprint, tint = ControlLook.normalizeColor(button.color)) }
            .pointerInput(button.id) {
                awaitPointerEventScope {
                    // Jari yang sedang mengarahkan joystick (null = bebas).
                    var activeId: PointerId? = null
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            // Jari baru diterima bila joystick bebas, atau jari lama cuma menempel di tengah tanpa
                            // mengarahkan. Jari lain yang menempel tidak lagi membuat joystick mati.
                            val down = if (activeId == null || keys.none { it }) {
                                event.changes.firstFast { it.changedToDownIgnoreConsumed() }
                            } else {
                                null
                            }
                            if (down != null) {
                                releaseAll()
                                activeId = down.id
                                isTouching = true
                                logic.begin(
                                    down.position.x, down.position.y,
                                    size.width / 2f, size.height / 2f,
                                    radiusPx, maxDragDistance
                                )
                                logic.update(down.position.x, down.position.y, autoSprint)
                                applyLogic()
                                down.consume()
                                continue
                            }
                            val id = activeId ?: continue
                            val change = event.changes.firstFast { it.id == id }
                            if (change == null || !change.pressed) {
                                activeId = null
                                releaseAll()
                                continue
                            }
                            logic.update(change.position.x, change.position.y, autoSprint)
                            applyLogic()
                            change.consume()
                        }
                    } finally {
                        releaseAll()
                    }
                }
            }
    )
}
