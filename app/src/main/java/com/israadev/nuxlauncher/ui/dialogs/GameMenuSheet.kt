package com.israadev.nuxlauncher.ui.dialogs

import android.os.Build
import android.os.SystemClock
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import com.israadev.nuxlauncher.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.israadev.nuxlauncher.FpsMode
import com.israadev.nuxlauncher.core.models.LauncherSettings
import com.israadev.nuxlauncher.core.record.ScreenRecorder
import com.israadev.nuxlauncher.ui.components.AmberIcon
import com.israadev.nuxlauncher.ui.components.FpsReadout
import com.israadev.nuxlauncher.ui.components.GamepadWindowHook
import com.israadev.nuxlauncher.ui.components.amberTap
import com.israadev.nuxlauncher.ui.control.MouseControlMode
import com.israadev.nuxlauncher.ui.theme.AmberUi
import com.movtery.inputmap.keycodes.LwjglGlfwKeycode
import kotlinx.coroutines.delay

/**
 * Halaman di sidebar menu dalam game. Hanya halaman yang sedang dibuka yang disusun (dibuat); halaman
 * lain tidak memakai memori maupun waktu penyusunan sama sekali, jadi menu boleh punya banyak isi
 * tanpa menjadi berat di HP low end.
 */
private enum class MenuPage(val label: String, val icon: String) {
    HOME("Utama", "home"),
    DISPLAY("Tampilan", "eye"),
    CONTROLS("Kontrol", "sliders"),
    GYRO("Gyro", "target"),
    RECORD("Rekam", "record")
}

private class MenuKey(val label: String, val desc: String, val code: Int)

private val MenuKeys = listOf(
    MenuKey("ESC", "Jeda", LwjglGlfwKeycode.GLFW_KEY_ESCAPE),
    MenuKey("T", "Chat", LwjglGlfwKeycode.GLFW_KEY_T),
    MenuKey("/", "Perintah", LwjglGlfwKeycode.GLFW_KEY_SLASH),
    MenuKey("TAB", "Pemain", LwjglGlfwKeycode.GLFW_KEY_TAB),
    MenuKey("E", "Inventaris", LwjglGlfwKeycode.GLFW_KEY_E),
    MenuKey("F1", "Sembunyi HUD", LwjglGlfwKeycode.GLFW_KEY_F1),
    MenuKey("F2", "Tangkapan", LwjglGlfwKeycode.GLFW_KEY_F2),
    MenuKey("F3", "Debug", LwjglGlfwKeycode.GLFW_KEY_F3),
    MenuKey("F5", "Kamera", LwjglGlfwKeycode.GLFW_KEY_F5)
)

/**
 * Menu dalam game: sidebar di sisi kanan yang membiarkan game tetap terlihat di kiri. Bahasa desainnya
 * Material 3 (peran warna, bentuk, dan anatomi komponen M3), dengan ciri Amber yang sekarang: aksen
 * pilihan pengguna (bukan kuning lama) hanya dipakai di beberapa tempat, sedangkan permukaan panel
 * netral gelap dan opak (tidak ikut transparansi panel).
 *
 * Susunan: kepala (judul, FPS, tutup), rel halaman di kiri (Utama, Tampilan, Kontrol, Gyro, Rekam),
 * isi halaman yang bergulir, dan tombol keluar yang selalu terlihat di dasar. Semua yang biasa
 * diatur pemain ada di sini supaya tidak perlu keluar dari game.
 *
 * Tetap ringan selagi game berjalan di belakangnya: tanpa blur, tanpa peredup layar penuh, tanpa
 * animasi masuk/ganti halaman, tanpa ripple, panel opak (tidak perlu memadukan warna dengan game),
 * hanya satu halaman yang disusun, dan angka FPS hanya dibaca oleh lencana kecil di kepala panel.
 * Mengetuk area game di luar panel menutup menu.
 *
 * [settings] dan [onUpdateSettings] membuka pengaturan tambahan (ukuran kursor, preview ketikan, mouse
 * fisik, kualitas rekaman); tanpa [settings] (mis. menu di atas mesin Starling) bagian itu tidak tampil.
 */
@Composable
fun GameMenuSheet(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    fps: () -> Int,
    instanceName: String,
    mcVersion: String,
    currentResolutionRatio: Int,
    onResolutionChange: (Int) -> Unit,
    fpsMode: FpsMode,
    onFpsModeChange: (FpsMode) -> Unit,
    showFpsHud: Boolean = true,
    onShowFpsHudChange: (Boolean) -> Unit = {},
    ignoreNotch: Boolean = true,
    onIgnoreNotchChange: (Boolean) -> Unit = {},
    onOpenConsoleLog: () -> Unit,
    cursorSensitivity: Int,
    onCursorSensitivityChange: (Int) -> Unit,
    captureSensitivity: Int,
    onCaptureSensitivityChange: (Int) -> Unit,
    mouseControlMode: MouseControlMode,
    onMouseControlModeChange: (MouseControlMode) -> Unit,
    buttonLookDrag: Boolean = false,
    onButtonLookDragChange: (Boolean) -> Unit = {},
    buttonSlide: Boolean = true,
    onButtonSlideChange: (Boolean) -> Unit = {},
    // Gyro dan pengaturan tombol layar: hanya game Java yang menyambungkannya. Tanpa [showGyro] / [showScreenControls]
    // (mis. menu di atas mesin Starling) bagiannya tidak tampil sama sekali.
    showGyro: Boolean = false,
    gyroSupported: Boolean = true,
    gyroEnabled: Boolean = false,
    onGyroEnabledChange: (Boolean) -> Unit = {},
    gyroSensitivity: Int = 100,
    onGyroSensitivityChange: (Int) -> Unit = {},
    gyroInvertY: Boolean = false,
    onGyroInvertYChange: (Boolean) -> Unit = {},
    gyroSmoothing: Int = 0,
    onGyroSmoothingChange: (Int) -> Unit = {},
    gyroSoftware: Boolean = false,
    showScreenControls: Boolean = false,
    controlOpacityPercent: Int = 100,
    onControlOpacityChange: (Int) -> Unit = {},
    touchAttack: Boolean = false,
    onTouchAttackChange: (Boolean) -> Unit = {},
    hotbarTouch: Boolean = true,
    onHotbarTouchChange: (Boolean) -> Unit = {},
    isControlVisible: Boolean,
    onToggleControlVisibility: () -> Unit,
    onRequestKeyboard: () -> Unit,
    onSendKeycode: (Int) -> Unit,
    onExitRequest: () -> Unit,
    onOpenCustomGui: () -> Unit,
    onToggleRecord: () -> Unit = {},
    recordWithControls: Boolean = false,
    onRecordWithControlsChange: (Boolean) -> Unit = {},
    settings: LauncherSettings? = null,
    onUpdateSettings: ((LauncherSettings) -> LauncherSettings) -> Unit = {},
    leftPanel: (@Composable BoxScope.() -> Unit)? = null
) {
    // Halaman terakhir diingat selama menu ada di komposisi, jadi membuka lagi untuk menggeser
    // slider yang sama berkali-kali tidak mulai dari halaman pertama.
    var page by remember { mutableStateOf(MenuPage.HOME) }

    // Selama menu terbuka rekaman dijeda: menunya (dan geseran masuk/keluarnya) tidak perlu ikut
    // terekam. Dilepas sedikit terlambat supaya animasi menutup tidak masuk video.
    DisposableEffect(visible) {
        if (visible) ScreenRecorder.hold(ScreenRecorder.Hold.MENU)
        onDispose {
            if (visible) ScreenRecorder.release(ScreenRecorder.Hold.MENU, delayMs = 350L)
        }
    }
    if (!visible) return

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        GamepadWindowHook()
        val dialogView = LocalView.current
        SideEffect {
            val win = (dialogView.parent as? DialogWindowProvider)?.window
            if (win != null) {
                // Tanpa peredup dan tanpa blur latar: game tetap terlihat jelas dan menu tidak perlu
                // menggambar satu isian gelap seluas layar tiap kali berubah. Tanpa animasi jendela
                // (memudar/membesar) saat muncul dan hilang. Perubahan jendela hanya dikirim ke sistem
                // bila memang ada yang berbeda, jadi menyusun ulang menu tidak memicu panggilan lagi.
                val attrs = win.attributes
                var changed = false
                if (attrs.flags and WindowManager.LayoutParams.FLAG_DIM_BEHIND != 0) {
                    attrs.flags = attrs.flags and WindowManager.LayoutParams.FLAG_DIM_BEHIND.inv()
                    changed = true
                }
                if (attrs.windowAnimations != 0) {
                    attrs.windowAnimations = 0
                    changed = true
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
                    attrs.layoutInDisplayCutoutMode !=
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                ) {
                    attrs.layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    changed = true
                }
                if (changed) win.attributes = attrs
            }
        }

        val c = rememberMenuPalette()
        val dismiss by rememberUpdatedState(onDismissRequest)
        val panelShape = RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp)
        val pages = remember(showGyro) { MenuPage.entries.filter { showGyro || it != MenuPage.GYRO } }
        val current = if (page in pages) page else MenuPage.HOME
        // Panel kiri (mis. pengaturan overlay streamer) tampil bersama panel kanan; panel kanan bisa
        // disembunyikan supaya panel kiri dan game lebih lega. Keadaan ini hilang saat menu ditutup.
        val hasLeft = leftPanel != null
        var rightHidden by remember { mutableStateOf(false) }
        val showRight = !(hasLeft && rightHidden)

        // Wadah penuh layar hanya menangkap ketukan di luar panel (menutup menu); tidak menggambar apa pun.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) { detectTapGestures { dismiss() } },
            contentAlignment = Alignment.CenterEnd
        ) {
            if (showRight) Column(
                modifier = Modifier
                    .fillMaxHeight()
                    // fractionWidthCapped: pecahan lebar layar tetapi paling lebar 420dp (lihat penjelasannya).
                    .fractionWidthCapped(0.6f, 420.dp)
                    .clip(panelShape)
                    // Opak: tidak ikut slider transparansi panel, dan tidak perlu memadukan warna dengan game.
                    .background(c.surface)
                    .border(1.dp, AmberUi.Outline, panelShape)
                    // Menelan ketukan di area kosong supaya tidak menutup menu.
                    // Hanya menghindari poni layar; bar sistem sudah disembunyikan (ImmersiveWindowHook),
                    // jadi menu menempel penuh ke tepi tanpa mengalah.
                    .pointerInput(Unit) { detectTapGestures { } }
                    .windowInsetsPadding(
                        WindowInsets.displayCutout.only(WindowInsetsSides.End + WindowInsetsSides.Vertical)
                    )
                    .padding(start = 8.dp, end = 12.dp, top = 8.dp, bottom = 8.dp)
            ) {
                // Kepala: judul, FPS, tutup
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Menu",
                            color = c.onSurface,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "$instanceName  \u00B7  $mcVersion",
                            color = c.onSurfaceVariant,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(c.containerHigh)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        FpsReadout(fps)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    if (hasLeft) {
                        // Sembunyikan panel kanan (panah ke kanan); gagang di tepi kanan memunculkannya lagi.
                        HeaderIconButton(icon = "chev_right", onClick = { rightHidden = true })
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    HeaderIconButton(icon = "close", onClick = onDismissRequest)
                }

                // Badan: rel halaman di kiri, isi halaman di kanan.
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                ) {
                    MenuRail(pages = pages, selected = current, onSelect = { page = it })
                    Spacer(modifier = Modifier.width(8.dp))
                    // key: pindah halaman mengosongkan susunan lama dan mulai gulir dari atas.
                    key(current) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState())
                        ) {
                            when (current) {
                                MenuPage.HOME -> {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        ActionTile(
                                            modifier = Modifier.weight(1f),
                                            icon = "keyboard",
                                            label = "Keyboard",
                                            onClick = {
                                                onDismissRequest()
                                                onRequestKeyboard()
                                            }
                                        )
                                        ActionTile(
                                            modifier = Modifier.weight(1f),
                                            icon = "eye",
                                            label = "Tombol",
                                            active = isControlVisible,
                                            slash = !isControlVisible,
                                            onClick = onToggleControlVisibility
                                        )
                                        ActionTile(
                                            modifier = Modifier.weight(1f),
                                            icon = "sliders",
                                            label = "Atur tombol",
                                            onClick = {
                                                onDismissRequest()
                                                onOpenCustomGui()
                                            }
                                        )
                                        ActionTile(
                                            modifier = Modifier.weight(1f),
                                            icon = "terminal",
                                            label = "Log",
                                            onClick = {
                                                onDismissRequest()
                                                onOpenConsoleLog()
                                            }
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    RecordBar(onClick = {
                                        onDismissRequest()
                                        onToggleRecord()
                                    })
                                    SectionGap()
                                    MenuSubheader("Pintasan tombol")
                                    KeyGrid(onSend = onSendKeycode)
                                }

                                MenuPage.DISPLAY -> {
                                    MenuSubheader("Resolusi")
                                    MenuGroup {
                                        MenuSliderRow(
                                            label = "Resolusi render",
                                            value = currentResolutionRatio,
                                            min = 40,
                                            max = 125,
                                            step = 5,
                                            onCommit = onResolutionChange
                                        )
                                        MenuSegmented(
                                            options = listOf("Hemat 50%", "Seimbang 75%", "Penuh 100%"),
                                            selected = when (currentResolutionRatio) {
                                                50 -> 0
                                                75 -> 1
                                                100 -> 2
                                                else -> -1
                                            },
                                            onSelect = { index -> onResolutionChange(intArrayOf(50, 75, 100)[index]) }
                                        )
                                        Spacer(modifier = Modifier.height(10.dp))
                                    }
                                    MenuHint(
                                        text = "Turunkan resolusi bila FPS rendah atau HP terasa panas.",
                                        modifier = Modifier.padding(start = 6.dp, top = 6.dp, end = 6.dp)
                                    )
                                    SectionGap()
                                    MenuSubheader("Di layar")
                                    MenuGroup {
                                        MenuToggleRow(
                                            title = "Tampilkan FPS dan RAM",
                                            subtitle = "Angka FPS dan pemakaian RAM di sudut layar game",
                                            checked = showFpsHud,
                                            onChange = onShowFpsHudChange
                                        )
                                        MenuDivider()
                                        MenuToggleRow(
                                            title = "Pin FPS di layar",
                                            subtitle = "Tetap tampil saat tombol layar disembunyikan",
                                            checked = fpsMode == FpsMode.PINNED,
                                            onChange = { on -> onFpsModeChange(if (on) FpsMode.PINNED else FpsMode.NORMAL) }
                                        )
                                        MenuDivider()
                                        MenuToggleRow(
                                            title = "Abaikan notch",
                                            subtitle = "Layar game diperluas sampai ke bawah notch. Matikan kalau sebagian game tertutup notch.",
                                            checked = ignoreNotch,
                                            onChange = onIgnoreNotchChange
                                        )
                                    }
                                }

                                MenuPage.CONTROLS -> {
                                    MenuSubheader("Kamera dan kursor")
                                    MenuGroup {
                                        MenuSliderRow(
                                            label = "Kecepatan kamera",
                                            value = captureSensitivity,
                                            min = 25,
                                            max = 250,
                                            step = 5,
                                            onCommit = onCaptureSensitivityChange
                                        )
                                        MenuDivider()
                                        MenuSliderRow(
                                            label = "Kecepatan kursor",
                                            value = cursorSensitivity,
                                            min = 25,
                                            max = 250,
                                            step = 5,
                                            onCommit = onCursorSensitivityChange
                                        )
                                        settings?.let { s ->
                                            MenuDivider()
                                            MenuSliderRow(
                                                label = "Ukuran kursor virtual",
                                                value = s.mouseSizeDp.coerceIn(16, 48),
                                                min = 16,
                                                max = 48,
                                                step = 2,
                                                suffix = "dp",
                                                onCommit = { v -> onUpdateSettings { it.copy(mouseSizeDp = v) } }
                                            )
                                        }
                                        MenuDivider()
                                        MenuChoiceRow(
                                            title = "Mode sentuh",
                                            options = listOf("Geser", "Ketuk"),
                                            selected = if (mouseControlMode == MouseControlMode.SLIDE) 0 else 1,
                                            onSelect = { index ->
                                                onMouseControlModeChange(
                                                    if (index == 0) MouseControlMode.SLIDE else MouseControlMode.CLICK
                                                )
                                            },
                                            hint = "Geser: layar jadi trackpad. Ketuk: jari langsung jadi kursor."
                                        )
                                    }
                                    SectionGap()
                                    MenuSubheader("Gestur tombol")
                                    MenuGroup {
                                        MenuToggleRow(
                                            title = "Geser kamera dari tombol",
                                            subtitle = "Tahan tombol pukul atau lompat lalu geser jari untuk memutar kamera. Matikan untuk PvP.",
                                            checked = buttonLookDrag,
                                            onChange = onButtonLookDragChange
                                        )
                                        MenuDivider()
                                        MenuToggleRow(
                                            title = "Geser antar tombol",
                                            subtitle = "Geser jari dari W ke D untuk menekan tombol yang dilewati tanpa mengangkat jari.",
                                            checked = buttonSlide,
                                            onChange = onButtonSlideChange
                                        )
                                    }
                                    if (showScreenControls) {
                                        SectionGap()
                                        MenuSubheader("Tombol layar")
                                        MenuGroup {
                                            MenuSliderRow(
                                                label = "Opasitas tombol",
                                                value = controlOpacityPercent.coerceIn(30, 100),
                                                min = 30,
                                                max = 100,
                                                step = 5,
                                                onCommit = onControlOpacityChange
                                            )
                                            MenuDivider()
                                            MenuToggleRow(
                                                title = "Pukul lewat layar",
                                                subtitle = "Ketuk atau tahan area kosong layar untuk memukul. Matikan supaya menggeser kamera tidak ikut memukul.",
                                                checked = touchAttack,
                                                onChange = onTouchAttackChange
                                            )
                                            MenuDivider()
                                            MenuToggleRow(
                                                title = "Hotbar sentuh",
                                                subtitle = "Ketuk hotbar di bagian bawah layar untuk memilih slot.",
                                                checked = hotbarTouch,
                                                onChange = onHotbarTouchChange
                                            )
                                            settings?.let { s ->
                                                MenuDivider()
                                                MenuToggleRow(
                                                    title = "Preview ketikan",
                                                    subtitle = "Huruf yang kamu ketik tampil di bar kecil di atas keyboard layar supaya bisa diperiksa sebelum dikirim.",
                                                    checked = s.typingPreview,
                                                    onChange = { on -> onUpdateSettings { it.copy(typingPreview = on) } }
                                                )
                                            }
                                        }
                                    }
                                    settings?.let { s ->
                                        SectionGap()
                                        MenuSubheader("Mouse fisik")
                                        MenuGroup {
                                            MenuSliderRow(
                                                label = "Kecepatan kursor mouse",
                                                value = s.physicalMouseCursorSpeed.coerceIn(20, 300),
                                                min = 20,
                                                max = 300,
                                                step = 10,
                                                onCommit = { v -> onUpdateSettings { it.copy(physicalMouseCursorSpeed = v) } }
                                            )
                                            MenuDivider()
                                            MenuSliderRow(
                                                label = "Kecepatan kamera mouse",
                                                value = s.physicalMouseCameraSpeed.coerceIn(20, 300),
                                                min = 20,
                                                max = 300,
                                                step = 10,
                                                onCommit = { v -> onUpdateSettings { it.copy(physicalMouseCameraSpeed = v) } }
                                            )
                                        }
                                        MenuHint(
                                            text = "Hanya untuk mouse yang disambungkan ke HP. 100% = sama dengan kecepatan di atas.",
                                            modifier = Modifier.padding(start = 6.dp, top = 6.dp, end = 6.dp)
                                        )
                                    }
                                }

                                MenuPage.GYRO -> {
                                    MenuSubheader("Kamera dengan gyro")
                                    if (!gyroSupported) {
                                        MenuGroup {
                                            MenuHint(
                                                text = "HP ini tidak punya sensor gyro, jadi fitur ini tidak bisa dipakai.",
                                                modifier = Modifier.padding(vertical = 12.dp)
                                            )
                                        }
                                    } else {
                                        MenuGroup {
                                            MenuToggleRow(
                                                title = "Kamera dengan gyro",
                                                subtitle = "Putar kamera dengan menggerakkan HP. Hanya aktif saat bermain, bukan di menu.",
                                                checked = gyroEnabled,
                                                onChange = onGyroEnabledChange
                                            )
                                            if (gyroEnabled) {
                                                MenuDivider()
                                                MenuSliderRow(
                                                    label = "Sensitivitas gyro",
                                                    value = gyroSensitivity.coerceIn(25, 400),
                                                    min = 25,
                                                    max = 400,
                                                    step = 5,
                                                    onCommit = onGyroSensitivityChange
                                                )
                                                MenuDivider()
                                                MenuSliderRow(
                                                    label = "Kehalusan gyro",
                                                    value = gyroSmoothing.coerceIn(0, 100),
                                                    min = 0,
                                                    max = 100,
                                                    step = 5,
                                                    onCommit = onGyroSmoothingChange
                                                )
                                                if (gyroSoftware) {
                                                    MenuHint(
                                                        text = "HP ini tidak punya gyro asli, jadi gerakannya dihitung dari sensor lain dan bisa terasa sedikit tertunda. Kehalusan tinggi meredam goyangan; turunkan bila terasa berat.",
                                                        modifier = Modifier.padding(bottom = 8.dp)
                                                    )
                                                }
                                                MenuDivider()
                                                MenuToggleRow(
                                                    title = "Balik atas-bawah",
                                                    subtitle = "Condongkan HP ke atas untuk melihat ke bawah.",
                                                    checked = gyroInvertY,
                                                    onChange = onGyroInvertYChange
                                                )
                                            }
                                        }
                                    }
                                }

                                MenuPage.RECORD -> {
                                    RecordBar(onClick = {
                                        onDismissRequest()
                                        onToggleRecord()
                                    })
                                    SectionGap()
                                    MenuSubheader("Rekaman")
                                    MenuGroup {
                                        RecordModeRow(
                                            withControls = recordWithControls,
                                            onWithControlsChange = onRecordWithControlsChange
                                        )
                                    }
                                    settings?.let { s ->
                                        SectionGap()
                                        MenuSubheader("Kualitas")
                                        MenuGroup {
                                            MenuChoiceRow(
                                                title = "Kualitas rekaman layar",
                                                options = listOf("Hemat", "Ringan", "Tajam"),
                                                selected = when (s.recordQuality) {
                                                    "eco" -> 0
                                                    "high" -> 2
                                                    else -> 1
                                                },
                                                onSelect = { index ->
                                                    val quality = arrayOf("eco", "light", "high")[index]
                                                    onUpdateSettings { it.copy(recordQuality = quality) }
                                                },
                                                hint = "Hemat 540p, Ringan 720p, Tajam 1080p. Makin kecil makin ringan untuk HP."
                                            )
                                            MenuDivider()
                                            MenuChoiceRow(
                                                title = "FPS rekaman",
                                                options = listOf("30 fps", "60 fps"),
                                                selected = if (s.recordFps >= 60) 1 else 0,
                                                onSelect = { index ->
                                                    val rate = if (index == 1) 60 else 30
                                                    onUpdateSettings { it.copy(recordFps = rate) }
                                                },
                                                hint = "30 fps jauh lebih ringan. 60 fps hanya untuk HP yang kuat."
                                            )
                                        }
                                        MenuHint(
                                            text = "Perubahan berlaku di rekaman berikutnya.",
                                            modifier = Modifier.padding(start = 6.dp, top = 6.dp, end = 6.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                    }
                }

                // Satu-satunya jalan keluar dari game: tombol yang selalu terlihat di dasar panel.
                Spacer(modifier = Modifier.height(6.dp))
                ExitButton(
                    onClick = {
                        onDismissRequest()
                        onExitRequest()
                    }
                )
            }
            if (!showRight) RightPanelHandle(onShow = { rightHidden = false })
            leftPanel?.invoke(this)
        }
    }
}

/**
 * Gagang kecil di tepi kanan saat panel kanan disembunyikan; ketuk untuk memunculkannya lagi.
 * Daerah sentuhnya sedikit lebih lebar dari gambarnya supaya mudah kena jari.
 */
@Composable
private fun RightPanelHandle(onShow: () -> Unit) {
    val c = rememberMenuPalette()
    val currentOnShow by rememberUpdatedState(onShow)
    val shape = RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp)
    Box(
        modifier = Modifier
            .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.End))
            .size(width = 34.dp, height = 96.dp)
            .pointerInput(Unit) { detectTapGestures { currentOnShow() } },
        contentAlignment = Alignment.CenterEnd
    ) {
        Box(
            modifier = Modifier
                .size(width = 20.dp, height = 60.dp)
                .clip(shape)
                .background(c.surface)
                .border(1.dp, AmberUi.Outline, shape),
            contentAlignment = Alignment.Center
        ) {
            AmberIcon(
                "chev_right",
                12.dp,
                c.onSurfaceVariant,
                modifier = Modifier.graphicsLayer { rotationZ = 180f }
            )
        }
    }
}

@Composable
private fun SectionGap() {
    Spacer(modifier = Modifier.height(12.dp))
}

/** Tombol bulat kecil di kepala panel (tutup, sembunyikan panel). */
@Composable
private fun HeaderIconButton(icon: String, onClick: () -> Unit) {
    val c = rememberMenuPalette()
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(c.containerHigh)
            .amberTap(onClick),
        contentAlignment = Alignment.Center
    ) {
        AmberIcon(icon, 14.dp, c.onSurface)
    }
}

/**
 * Rel halaman gaya M3 NavigationRail: ikon dengan penanda pil di belakang halaman terpilih (berwarna
 * aksen pengguna) dan label di bawahnya. Bisa digulir bila layar terlalu pendek untuk semua halaman.
 */
@Composable
private fun MenuRail(
    pages: List<MenuPage>,
    selected: MenuPage,
    onSelect: (MenuPage) -> Unit
) {
    val c = rememberMenuPalette()
    Column(
        modifier = Modifier
            .width(62.dp)
            .fillMaxHeight()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        pages.forEach { p ->
            val on = p == selected
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .amberTap { onSelect(p) }
                    .padding(vertical = 3.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 48.dp, height = 28.dp)
                        .background(if (on) c.primaryContainer else Color.Transparent, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    AmberIcon(p.icon, 18.dp, if (on) c.onPrimaryContainer else c.onSurfaceVariant)
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = p.label,
                    color = if (on) c.onSurface else c.onSurfaceVariant,
                    fontSize = 10.5.sp,
                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** Ubin aksi cepat: ikon di atas label; aktif = berisi warna aksen pengguna. */
@Composable
private fun ActionTile(
    modifier: Modifier,
    icon: String,
    label: String,
    active: Boolean = false,
    slash: Boolean = false,
    onClick: () -> Unit
) {
    val c = rememberMenuPalette()
    Column(
        modifier = modifier
            .height(62.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (active) c.primaryContainer else c.containerHigh)
            .amberTap(onClick)
            .padding(horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        AmberIcon(icon, 20.dp, if (active) c.onPrimaryContainer else c.onSurface, slash = slash)
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            color = if (active) c.onSurface else c.onSurfaceVariant,
            fontSize = 10.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Pintasan tombol keyboard, tiga kolom. Mengirim satu ketukan tombol ke game. */
@Composable
private fun KeyGrid(onSend: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        MenuKeys.chunked(3).forEach { rowKeys ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                rowKeys.forEach { k ->
                    KeyChip(Modifier.weight(1f), k.label, k.desc) { onSend(k.code) }
                }
                repeat(3 - rowKeys.size) { Spacer(modifier = Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun KeyChip(
    modifier: Modifier,
    label: String,
    desc: String,
    onClick: () -> Unit
) {
    val c = rememberMenuPalette()
    Column(
        modifier = modifier
            .height(42.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(c.containerHigh)
            .amberTap(onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = label,
            color = c.onSurface,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
        Text(
            text = desc,
            color = c.onSurfaceVariant,
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Tombol rekam layar. Waktu berjalan dihitung hanya selama menu terbuka dan tidak menghitung
 * waktu jeda; saat menu tertutup tidak ada pekerjaan UI sama sekali dari fitur rekam.
 */
@Composable
private fun RecordBar(onClick: () -> Unit) {
    val c = rememberMenuPalette()
    val st by ScreenRecorder.state.collectAsState()
    var seconds by remember { mutableLongStateOf(0L) }
    LaunchedEffect(st) {
        val s = st
        while (s.recording) {
            seconds = s.elapsedMs(SystemClock.elapsedRealtime()) / 1000L
            if (s.paused) break // waktu berhenti selama dijeda; tidak perlu dihitung ulang
            delay(1000L)
        }
    }
    val rec = st.recording
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp)
            .clip(CircleShape)
            .background(if (rec) c.errorContainer else c.containerHigh)
            .amberTap(onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AmberIcon(if (rec) "stop" else "record", 16.dp, if (rec) c.onErrorContainer else c.onSurface)
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = if (rec) "Berhenti merekam" else "Rekam layar",
            color = if (rec) c.onErrorContainer else c.onSurface,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = if (rec) "%02d:%02d".format(seconds / 60L, seconds % 60L) else "Ketuk untuk mulai",
            color = if (rec) c.onErrorContainer else c.onSurfaceVariant,
            fontSize = 11.5.sp,
            maxLines = 1
        )
    }
}

/** Pilihan isi rekaman: game saja, atau game beserta tombol layarnya. Berlaku juga saat sedang merekam. */
@Composable
private fun RecordModeRow(
    withControls: Boolean,
    onWithControlsChange: (Boolean) -> Unit
) {
    val st by ScreenRecorder.state.collectAsState()
    MenuChoiceRow(
        title = "Isi rekaman",
        options = listOf("Game saja", "Dengan tombol"),
        selected = if (withControls) 1 else 0,
        onSelect = { onWithControlsChange(it == 1) },
        hint = when {
            st.recording -> "Rekaman dijeda selama menu terbuka dan lanjut otomatis saat menu ditutup."
            withControls -> "Tombol layar ikut terekam di video."
            else -> "Tombol layar disembunyikan dari video (tetap bisa disentuh)."
        }
    )
}

/** Tombol keluar: pil errorContainer (merah tua tipis) dengan teks merah muda, bukan blok merah penuh. */
@Composable
private fun ExitButton(onClick: () -> Unit) {
    val c = rememberMenuPalette()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
            .clip(CircleShape)
            .background(c.errorContainer)
            .amberTap(onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        AmberIcon("power", 16.dp, c.onErrorContainer)
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "Keluar dari game",
            color = c.onErrorContainer,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
