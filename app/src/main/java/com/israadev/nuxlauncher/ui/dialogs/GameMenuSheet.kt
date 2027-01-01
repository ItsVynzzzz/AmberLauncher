package com.israadev.nuxlauncher.ui.dialogs

import com.israadev.nuxlauncher.ui.theme.amberOutline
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

/**
 * Satu pilihan layout kontrol di menu dalam game. [id] null = layout global (Pengaturan), selain itu id preset.
 * [buttonCount] 0 = jumlah tombol tidak ditampilkan.
 */
class GameLayoutChoice(val id: String?, val name: String, val buttonCount: Int = 0)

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
 * Susunan: kepala (judul + FPS di kiri; di kanan satu pil berisi tombol Keluar game dan tombol tutup),
 * isi halaman yang bergulir di tengah, dan tab halaman di dasar panel (Utama, Tampilan, Kontrol, Gyro,
 * Rekam). Dibuat tipis dan tenang: isian netral, sudut sedang, huruf tidak tebal, dan warna aksen hanya
 * pada tab terpilih, saklar nyala, isi penggeser, dan segmen terpilih. Semua yang biasa diatur pemain
 * ada di sini supaya tidak perlu keluar dari game.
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
    // Ganti layout tombol layar tanpa keluar dari game (hanya game Java, bersama [showScreenControls]). Selama
    // [layoutChoices] null (daftar belum selesai dimuat, atau menu di atas mesin lain) pemilihnya tidak tampil.
    layoutChoices: List<GameLayoutChoice>? = null,
    activeLayoutId: String? = null,
    onSwitchLayout: (GameLayoutChoice) -> Unit = {},
    settings: LauncherSettings? = null,
    onUpdateSettings: ((LauncherSettings) -> LauncherSettings) -> Unit = {},
    // Ukuran (lebar, tinggi) piksel bila mode resolusi "Kustom" sedang aktif; null = skala persen biasa.
    customResolutionSize: Pair<Int, Int>? = null,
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
        val panelShape = RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp)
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
                    // fractionWidthCapped: pecahan lebar layar tetapi paling lebar 380dp (lihat penjelasannya).
                    .fractionWidthCapped(0.56f, 380.dp)
                    .clip(panelShape)
                    // Opak: tidak ikut slider transparansi panel, dan tidak perlu memadukan warna dengan game.
                    .background(c.surface)
                    .amberOutline(panelShape)
                    // Menelan ketukan di area kosong supaya tidak menutup menu.
                    // Hanya menghindari poni layar; bar sistem sudah disembunyikan (ImmersiveWindowHook),
                    // jadi menu menempel penuh ke tepi tanpa mengalah.
                    .pointerInput(Unit) { detectTapGestures { } }
                    .windowInsetsPadding(
                        WindowInsets.displayCutout.only(WindowInsetsSides.End + WindowInsetsSides.Vertical)
                    )
                    .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 10.dp)
            ) {
                // Kepala: judul dan status di kiri; di kanan satu pil berisi dua tombol terpisah
                // (Keluar game, tutup). Tidak ada lagi lencana FPS bertombol besar: FPS cukup teks kecil.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Menu",
                            color = c.onSurface,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "$instanceName  \u00B7  $mcVersion",
                                color = c.onSurfaceVariant,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            FpsReadout(fps)
                        }
                    }
                    if (hasLeft) {
                        // Sembunyikan panel kanan (panah ke kanan); gagang di tepi kanan memunculkannya lagi.
                        HeaderIconButton(icon = "chev_right", onClick = { rightHidden = true })
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    HeaderPill(
                        onExit = {
                            onDismissRequest()
                            onExitRequest()
                        },
                        onClose = onDismissRequest
                    )
                }

                // Isi halaman yang sedang dibuka; pindah halaman lewat tab di dasar panel.
                // key: pindah halaman mengosongkan susunan lama dan mulai gulir dari atas.
                key(current) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(top = 8.dp)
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
                                if (showScreenControls && layoutChoices != null) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    LayoutSwitcher(
                                        choices = layoutChoices,
                                        activeId = activeLayoutId,
                                        onSwitch = onSwitchLayout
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
                                        selected = if (customResolutionSize != null) {
                                            -1
                                        } else {
                                            when (currentResolutionRatio) {
                                                50 -> 0
                                                75 -> 1
                                                100 -> 2
                                                else -> -1
                                            }
                                        },
                                        onSelect = { index -> onResolutionChange(intArrayOf(50, 75, 100)[index]) }
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                }
                                MenuHint(
                                    text = if (customResolutionSize != null) {
                                        "Ukuran kustom ${customResolutionSize.first}×${customResolutionSize.second} sedang dipakai. " +
                                            "Geser slider atau pilih preset untuk kembali ke skala persen."
                                    } else {
                                        "Turunkan resolusi bila FPS rendah atau HP terasa panas."
                                    },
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
                                        MenuDivider()
                                        MenuToggleRow(
                                            title = "Kursor ke tengah saat buka menu",
                                            subtitle = "Kursor mulai dari tengah layar saat menu atau inventory game terbuka.",
                                            checked = s.menuCursorCenter,
                                            onChange = { on -> onUpdateSettings { it.copy(menuCursorCenter = on) } }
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

                // Tab halaman di dasar panel (pengganti rel samping): ikon dengan label kecil di bawahnya.
                Spacer(modifier = Modifier.height(6.dp))
                MenuTabBar(pages = pages, selected = current, onSelect = { page = it })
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
                .amberOutline(shape),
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
    Spacer(modifier = Modifier.height(10.dp))
}

/** Tombol bulat kecil di kepala panel (sembunyikan panel kanan saat ada panel kiri). */
@Composable
private fun HeaderIconButton(icon: String, onClick: () -> Unit) {
    val c = rememberMenuPalette()
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(c.containerHigh)
            .amberTap(onClick),
        contentAlignment = Alignment.Center
    ) {
        AmberIcon(icon, 12.dp, c.onSurface)
    }
}

/**
 * Tab halaman di dasar panel, gaya M3 NavigationBar yang dipipihkan: satu bilah bersudut bundar, ikon kecil
 * dengan penanda pil (warna aksen pengguna) di halaman terpilih, dan label 10sp di bawahnya. Setiap tab
 * sama lebar, jadi 4 atau 5 halaman sama-sama muat tanpa digulir.
 */
@Composable
private fun MenuTabBar(
    pages: List<MenuPage>,
    selected: MenuPage,
    onSelect: (MenuPage) -> Unit
) {
    val c = rememberMenuPalette()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(c.container)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        pages.forEach { p ->
            val on = p == selected
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .amberTap { onSelect(p) }
                    .padding(vertical = 3.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 40.dp, height = 22.dp)
                        .background(if (on) c.primaryContainer else Color.Transparent, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    AmberIcon(p.icon, 16.dp, if (on) c.onPrimaryContainer else c.onSurfaceVariant)
                }
                Text(
                    text = p.label,
                    color = if (on) c.onSurface else c.onSurfaceVariant,
                    fontSize = 10.sp,
                    fontWeight = if (on) FontWeight.Medium else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Pil di kanan atas: satu wadah berisi dua tombol yang tetap terpisah, Keluar game (di kiri, teks merah
 * lembut tanpa isian merah penuh) dan tutup menu (di kanan), dipisah garis tipis. Keluar game tetap
 * lewat dialog konfirmasi, karena tombolnya bersebelahan dengan tombol tutup yang sering diketuk.
 */
@Composable
private fun HeaderPill(onExit: () -> Unit, onClose: () -> Unit) {
    val c = rememberMenuPalette()
    Row(
        modifier = Modifier
            .height(32.dp)
            .clip(CircleShape)
            .background(c.containerHigh),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .fillMaxHeight()
                .amberTap(onExit)
                .padding(start = 12.dp, end = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AmberIcon("power", 13.dp, c.onErrorContainer)
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Keluar game",
                color = c.onErrorContainer,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
        }
        Box(
            modifier = Modifier
                .width(1.dp)
                .height(14.dp)
                .background(c.outline)
        )
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(38.dp)
                .amberTap(onClose),
            contentAlignment = Alignment.Center
        ) {
            AmberIcon("close", 13.dp, c.onSurface)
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
            .height(46.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (active) c.primaryContainer else c.container)
            .amberTap(onClick)
            .padding(horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        AmberIcon(icon, 17.dp, if (active) c.onPrimaryContainer else c.onSurface, slash = slash)
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            color = if (active) c.onSurface else c.onSurfaceVariant,
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Pemilih layout kontrol: satu baris berisi nama layout yang sedang dipakai; diketuk untuk membuka daftar layout
 * lain (layout global dan semua preset), ketuk salah satunya untuk berganti saat itu juga. Daftar hanya disusun saat
 * dibuka (tanpa animasi). Tanpa preset, yang tampil hanya petunjuk cara membuatnya.
 */
@Composable
private fun LayoutSwitcher(
    choices: List<GameLayoutChoice>,
    activeId: String?,
    onSwitch: (GameLayoutChoice) -> Unit
) {
    val c = rememberMenuPalette()
    if (choices.size < 2) {
        MenuHint(
            text = "Belum ada preset kontrol. Buat di Pengaturan > Kontrol > Preset, lalu ganti layout langsung dari sini.",
            modifier = Modifier.padding(horizontal = 6.dp)
        )
        return
    }
    var expanded by remember { mutableStateOf(false) }
    val active = choices.firstOrNull { it.id == activeId } ?: choices.first()
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(c.container)
                .amberTap { expanded = !expanded }
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Layout kontrol",
                    color = c.onSurfaceVariant,
                    fontSize = 10.sp,
                    maxLines = 1
                )
                Text(
                    text = active.name,
                    color = c.onSurface,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            AmberIcon(if (expanded) "chev_up" else "chev_down", 14.dp, c.onSurfaceVariant)
        }
        if (expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(c.container)
                    .padding(4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                choices.forEach { choice ->
                    val isActive = choice.id == active.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (isActive) c.primaryContainer else Color.Transparent)
                            .amberTap {
                                expanded = false
                                if (!isActive) onSwitch(choice)
                            }
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = choice.name,
                                color = c.onSurface,
                                fontSize = 12.5.sp,
                                fontWeight = if (isActive) FontWeight.Medium else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (choice.buttonCount > 0) {
                                Text(
                                    text = "Berisi ${choice.buttonCount} tombol",
                                    color = if (isActive) c.onPrimaryContainer else c.onSurfaceVariant,
                                    fontSize = 10.sp,
                                    maxLines = 1
                                )
                            }
                        }
                        if (isActive) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(c.onPrimaryContainer)
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Pintasan tombol keyboard, tiga kolom. Mengirim satu ketukan tombol ke game. */
@Composable
private fun KeyGrid(onSend: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        MenuKeys.chunked(3).forEach { rowKeys ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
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
            .height(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(c.container)
            .amberTap(onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = label,
            color = c.onSurface,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
        Text(
            text = desc,
            color = c.onSurfaceVariant,
            fontSize = 9.5.sp,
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
            .height(36.dp)
            .clip(CircleShape)
            .background(if (rec) c.errorContainer else c.container)
            .amberTap(onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AmberIcon(if (rec) "stop" else "record", 16.dp, if (rec) c.onErrorContainer else c.onSurface)
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = if (rec) "Berhenti merekam" else "Rekam layar",
            color = if (rec) c.onErrorContainer else c.onSurface,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = if (rec) "%02d:%02d".format(seconds / 60L, seconds % 60L) else "Ketuk untuk mulai",
            color = if (rec) c.onErrorContainer else c.onSurfaceVariant,
            fontSize = 11.sp,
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
