package com.israadev.nuxlauncher.ui.screens

import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Gamepad
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Mouse
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.NearMe
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.RadioButtonChecked
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.ui.graphics.vector.ImageVector
import com.israadev.nuxlauncher.ui.theme.Amber
import com.israadev.nuxlauncher.ui.theme.AmberUi
import android.net.Uri
import com.israadev.nuxlauncher.ui.i18n.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.israadev.nuxlauncher.ui.components.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import com.israadev.nuxlauncher.ui.i18n.Text
import com.israadev.nuxlauncher.ui.i18n.Tr
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.israadev.nuxlauncher.GameActivity
import java.io.FileOutputStream
import com.israadev.nuxlauncher.core.account.AccountManager
import com.israadev.nuxlauncher.core.controls.ControlLayoutIO
import com.israadev.nuxlauncher.core.controls.ControlLayoutManager
import com.israadev.nuxlauncher.core.controls.GyroLook
import com.israadev.nuxlauncher.core.device.DeviceProfiles
import com.israadev.nuxlauncher.BuildConfig
import com.israadev.nuxlauncher.core.models.LauncherSettings
import com.israadev.nuxlauncher.core.renderer.NuxRendererRegistry
import com.israadev.nuxlauncher.core.renderer.NuxRendererPluginManager
import com.israadev.nuxlauncher.core.renderer.NuxRendererInfo
import com.israadev.nuxlauncher.core.renderer.MobileGluesConfig
import com.israadev.nuxlauncher.core.plugin.NativePluginManager
import com.israadev.nuxlauncher.core.settings.CustomResolution
import com.israadev.nuxlauncher.core.settings.SettingsManager
import com.israadev.nuxlauncher.ui.control.ButtonHaptics
import com.israadev.nuxlauncher.core.utils.NuxVersionUtils
import com.israadev.nuxlauncher.ui.components.*
import com.israadev.nuxlauncher.ui.dialogs.NuxRendererPickerDialog
import com.israadev.nuxlauncher.ui.dialogs.NuxRendererV2ConfigDialog
import com.israadev.nuxlauncher.ui.dialogs.AmberHelpDialog
import com.israadev.nuxlauncher.ui.dialogs.NuxAboutDialog
import com.israadev.nuxlauncher.ui.dialogs.NuxImportLayoutDialog
import com.israadev.nuxlauncher.ui.dialogs.NuxControlPresetsDialog
import com.israadev.nuxlauncher.ui.dialogs.NuxGamepadMapDialog
import com.israadev.nuxlauncher.ui.dialogs.StreamerManagerDialog
import com.israadev.nuxlauncher.core.streamer.StreamerImages
import com.israadev.nuxlauncher.core.streamer.StreamerLogic
import com.israadev.nuxlauncher.ui.theme.NuxColors
import com.israadev.nuxlauncher.ui.theme.NuxSizes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    onNavigateBack: () -> Unit,
    onOpenMods: () -> Unit = {},
    onOpenAccounts: () -> Unit = {},
    onOpenGuiEditor: () -> Unit = {},
    // Membuka Home dalam mode atur tata letak (hanya untuk tampilan Home "Panel").
    onEditPanelLayout: () -> Unit = {},
    onChangeBackground: () -> Unit = {},
    // Dipakai jendela Pengaturan di Mode Desktop: tanpa baris navigasi layar penuh (jendelanya punya bilah judul
    // sendiri) dan sedikit lebih rapat. Isi dan perilaku pengaturannya persis sama.
    embedded: Boolean = false,
    // Hanya berlaku bila embedded dan jendelanya sempit: kategori menjadi baris chip di atas isi, bukan kolom di kiri.
    compactNav: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentSettings by SettingsManager.settings.collectAsState()

    var showAboutDialog by remember { mutableStateOf(false) }
    var showGamepadMap by remember { mutableStateOf(false) }
    var showPhysicalMacros by remember { mutableStateOf(false) }
    var showHelpDialog by remember { mutableStateOf(false) }
    var showControlPresets by remember { mutableStateOf(false) }
    var showStreamerDialog by remember { mutableStateOf(false) }

    // Ekspor/impor layout kontrol lewat pemilih berkas sistem. Baca/tulis berkas dan penyimpanan
    // dikerjakan di thread IO; layar hanya menyimpan hasil pemeriksaan sampai pengguna menyetujui.
    var pendingImport by remember { mutableStateOf<ControlLayoutIO.ImportResult.Ok?>(null) }
    val exportLayoutLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) { ControlLayoutManager.exportTo(context, uri) }
                Toast.makeText(
                    context,
                    if (ok) "Layout kontrol disimpan ke berkas" else "Gagal menyimpan berkas",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }
    val importLayoutLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val r = withContext(Dispatchers.IO) { ControlLayoutManager.readImport(context, uri) }
                if (r is ControlLayoutIO.ImportResult.Ok) {
                    pendingImport = r
                } else if (r is ControlLayoutIO.ImportResult.Failed) {
                    val message = when (r.reason) {
                        ControlLayoutIO.Reason.TOO_LARGE -> "Berkas terlalu besar untuk layout kontrol"
                        ControlLayoutIO.Reason.NO_BUTTONS -> "Berkas tidak berisi tombol"
                        ControlLayoutIO.Reason.NOT_LAYOUT -> "Berkas ini bukan layout kontrol yang valid"
                    }
                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    // Local mutable state for instant responsive UI before saving
    var ramMb by remember(currentSettings.ramMb) { mutableIntStateOf(currentSettings.ramMb) }
    var initialHeapMb by remember(currentSettings.initialHeapMb) { mutableIntStateOf(currentSettings.initialHeapMb) }
    var customJvmArgs by remember(currentSettings.customJvmArgs) { mutableStateOf(currentSettings.customJvmArgs) }
    var defaultRuntime by remember(currentSettings.defaultJavaRuntime) { mutableStateOf(currentSettings.defaultJavaRuntime) }

    var mouseMode by remember(currentSettings.mouseControlMode) { mutableStateOf(currentSettings.mouseControlMode) }
    var cursorSensitivity by remember(currentSettings.cursorSensitivity) { mutableIntStateOf(currentSettings.cursorSensitivity) }
    var captureSensitivity by remember(currentSettings.captureSensitivity) { mutableIntStateOf(currentSettings.captureSensitivity) }
    var lookDensityNormalize by remember(currentSettings.lookDensityNormalize) { mutableStateOf(currentSettings.lookDensityNormalize) }
    var lookJitterFilter by remember(currentSettings.lookJitterFilter) { mutableStateOf(currentSettings.lookJitterFilter) }
    var touchAttack by remember(currentSettings.touchAttackEnabled) { mutableStateOf(currentSettings.touchAttackEnabled) }
    var hotbarTouch by remember(currentSettings.hotbarTouchEnabled) { mutableStateOf(currentSettings.hotbarTouchEnabled) }
    var buttonLookDrag by remember(currentSettings.buttonLookDrag) { mutableStateOf(currentSettings.buttonLookDrag) }
    var buttonSlide by remember(currentSettings.buttonSlide) { mutableStateOf(currentSettings.buttonSlide) }
    var buttonHaptics by remember(currentSettings.buttonHaptics) { mutableStateOf(currentSettings.buttonHaptics) }
    var buttonHapticMs by remember(currentSettings.buttonHapticMs) { mutableIntStateOf(currentSettings.buttonHapticMs) }
    var gyroEnabled by remember(currentSettings.gyroEnabled) { mutableStateOf(currentSettings.gyroEnabled) }
    var gyroSensitivity by remember(currentSettings.gyroSensitivity) { mutableIntStateOf(currentSettings.gyroSensitivity) }
    var gyroInvertY by remember(currentSettings.gyroInvertY) { mutableStateOf(currentSettings.gyroInvertY) }
    // -1 = otomatis (lihat LauncherSettings.gyroSmoothing); slider menampilkan nilai yang berlaku.
    var gyroSmoothing by remember(currentSettings.gyroSmoothing) { mutableIntStateOf(currentSettings.gyroSmoothing) }
    var controlOpacity by remember(currentSettings.controlOpacityPercent) { mutableIntStateOf(currentSettings.controlOpacityPercent) }
    // Jenis sumber gerakan HP ini (gyro asli, gyro software, atau tidak ada); hanya memeriksa, tanpa membaca sensor.
    val gyroKind = remember { GyroLook.detect(context) }
    var discordRpc by remember(currentSettings.discordRpcEnabled) { mutableStateOf(currentSettings.discordRpcEnabled) }
    var discordRpcLauncher by remember(currentSettings.discordRpcLauncherEnabled) { mutableStateOf(currentSettings.discordRpcLauncherEnabled) }
    var discordRpcShowServer by remember(currentSettings.discordRpcShowServer) { mutableStateOf(currentSettings.discordRpcShowServer) }
    var discordRpcShowInstance by remember(currentSettings.discordRpcShowInstance) { mutableStateOf(currentSettings.discordRpcShowInstance) }
    var discordRpcServerIcon by remember(currentSettings.discordRpcServerIcon) { mutableStateOf(currentSettings.discordRpcServerIcon) }
    var touchControllerEnabled by remember(currentSettings.touchControllerEnabled) { mutableStateOf(currentSettings.touchControllerEnabled) }
    var mouseSizeDp by remember(currentSettings.mouseSizeDp) { mutableIntStateOf(currentSettings.mouseSizeDp) }
    var menuCursorCenter by remember(currentSettings.menuCursorCenter) { mutableStateOf(currentSettings.menuCursorCenter) }
    var physicalSystemPointer by remember(currentSettings.physicalMouseSystemPointer) { mutableStateOf(currentSettings.physicalMouseSystemPointer) }
    var physicalCursorSpeed by remember(currentSettings.physicalMouseCursorSpeed) { mutableIntStateOf(currentSettings.physicalMouseCursorSpeed) }
    var physicalCameraSpeed by remember(currentSettings.physicalMouseCameraSpeed) { mutableIntStateOf(currentSettings.physicalMouseCameraSpeed) }

    var resolutionRatio by remember(currentSettings.resolutionRatio) { mutableIntStateOf(currentSettings.resolutionRatio) }
    var customResolution by remember(currentSettings.customResolution) { mutableStateOf(currentSettings.customResolution) }
    var customResW by remember(currentSettings.customResWidth) { mutableIntStateOf(currentSettings.customResWidth) }
    var customResH by remember(currentSettings.customResHeight) { mutableIntStateOf(currentSettings.customResHeight) }
    var autoOptimizeMC by remember(currentSettings.autoOptimizeMinecraft) { mutableStateOf(currentSettings.autoOptimizeMinecraft) }
    var sustainedPerf by remember(currentSettings.sustainedPerformanceMode) { mutableStateOf(currentSettings.sustainedPerformanceMode) }
    var selectedRenderer by remember(currentSettings.selectedRenderer) { mutableStateOf(currentSettings.selectedRenderer) }
    var vulkanDriver by remember(currentSettings.vulkanDriver) { mutableStateOf(currentSettings.vulkanDriver) }
    var graphicsApi by remember(currentSettings.graphicsApi) { mutableStateOf(currentSettings.graphicsApi) }
    var zinkPreferSystemDriver by remember(currentSettings.zinkPreferSystemDriver) { mutableStateOf(currentSettings.zinkPreferSystemDriver) }
    var vsyncInZink by remember(currentSettings.vsyncInZink) { mutableStateOf(currentSettings.vsyncInZink) }
    var recordQuality by remember(currentSettings.recordQuality) { mutableStateOf(currentSettings.recordQuality) }
    var recordFps by remember(currentSettings.recordFps) { mutableIntStateOf(currentSettings.recordFps) }
    var recordMic by remember(currentSettings.recordMic) { mutableStateOf(currentSettings.recordMic) }
    var recordWithControls by remember(currentSettings.recordWithControls) { mutableStateOf(currentSettings.recordWithControls) }
    var recordThermalGuard by remember(currentSettings.recordThermalGuard) { mutableStateOf(currentSettings.recordThermalGuard) }
    var showRendererDialog by remember { mutableStateOf(false) }
    var rendererListTick by remember { mutableIntStateOf(0) }
    var showRendererConfigDialog by remember { mutableStateOf(false) }
    var selectedConfigRenderer by remember { mutableStateOf<NuxRendererInfo?>(null) }
    var showAdrenoWarningDialog by remember { mutableStateOf(false) }

    // Plugin native library: daftar dari hasil pemindaian yang sudah ada (tidak memindai sendiri saat dibuka
    // kecuali hasilnya belum pernah ada atau sudah tua), dan plugin yang dimatikan pengguna.
    var nativePlugins by remember { mutableStateOf(NativePluginManager.getPlugins()) }
    var nativeScanBusy by remember { mutableStateOf(false) }
    var disabledNativePlugins by remember(currentSettings.disabledNativePlugins) { mutableStateOf(currentSettings.disabledNativePlugins) }
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            try { NuxRendererPluginManager.scanPluginsIfStale(context) } catch (_: Throwable) {}
        }
        nativePlugins = NativePluginManager.getPlugins()
    }

    var appLanguage by remember { mutableStateOf(Tr.choice) }
    var ambientOn by remember(currentSettings.homeAmbientEnabled) { mutableStateOf(currentSettings.homeAmbientEnabled) }
    var ambientIntensity by remember(currentSettings.homeAmbientIntensity) { mutableIntStateOf(currentSettings.homeAmbientIntensity) }

    val totalRamMb = remember { SettingsManager.getTotalDeviceMemoryMb(context) }
    val maxAllocatableRam = remember(totalRamMb) { (totalRamMb * 0.6f).toInt().coerceAtLeast(1024) }
    val cpuCores = remember { SettingsManager.getCpuCoreCount() }
    val showRefreshLock = remember { DeviceProfiles.supportsHighRefresh(context) }

    fun commitSettings() {
        val updated = currentSettings.copy(
            ramMb = ramMb,
            initialHeapMb = initialHeapMb,
            customJvmArgs = customJvmArgs,
            defaultJavaRuntime = defaultRuntime,
            mouseControlMode = mouseMode,
            cursorSensitivity = cursorSensitivity,
            captureSensitivity = captureSensitivity,
            lookDensityNormalize = lookDensityNormalize,
            lookJitterFilter = lookJitterFilter,
            touchAttackEnabled = touchAttack,
            hotbarTouchEnabled = hotbarTouch,
            buttonLookDrag = buttonLookDrag,
            buttonSlide = buttonSlide,
            buttonHaptics = buttonHaptics,
            buttonHapticMs = buttonHapticMs,
            gyroEnabled = gyroEnabled,
            gyroSensitivity = gyroSensitivity,
            gyroInvertY = gyroInvertY,
            gyroSmoothing = gyroSmoothing,
            controlOpacityPercent = controlOpacity,
            discordRpcEnabled = discordRpc,
            discordRpcLauncherEnabled = discordRpcLauncher,
            discordRpcShowServer = discordRpcShowServer,
            discordRpcShowInstance = discordRpcShowInstance,
            discordRpcServerIcon = discordRpcServerIcon,
            touchControllerEnabled = touchControllerEnabled,
            mouseSizeDp = mouseSizeDp,
            menuCursorCenter = menuCursorCenter,
            physicalMouseSystemPointer = physicalSystemPointer,
            physicalMouseCursorSpeed = physicalCursorSpeed,
            physicalMouseCameraSpeed = physicalCameraSpeed,
            resolutionRatio = resolutionRatio,
            customResolution = customResolution,
            customResWidth = customResW,
            customResHeight = customResH,
            autoOptimizeMinecraft = autoOptimizeMC,
            sustainedPerformanceMode = sustainedPerf,
            selectedRenderer = selectedRenderer,
            vulkanDriver = vulkanDriver,
            graphicsApi = graphicsApi,
            zinkPreferSystemDriver = zinkPreferSystemDriver,
            vsyncInZink = vsyncInZink,
            disabledNativePlugins = disabledNativePlugins,
            recordQuality = recordQuality,
            recordFps = recordFps,
            recordMic = recordMic,
            recordWithControls = recordWithControls,
            recordThermalGuard = recordThermalGuard,
            homeAmbientEnabled = ambientOn,
            homeAmbientIntensity = ambientIntensity
        )
        SettingsManager.updateSettings(context, updated)
    }

    // Pindai ulang atas permintaan pengguna (setelah memasang plugin baru), di thread latar.
    fun rescanNativePlugins() {
        if (nativeScanBusy) return
        nativeScanBusy = true
        scope.launch {
            withContext(Dispatchers.IO) {
                try { NuxRendererPluginManager.scanPlugins(context) } catch (_: Throwable) {}
            }
            nativePlugins = NativePluginManager.getPlugins()
            nativeScanBusy = false
        }
    }

    // Kategori aktif: 0 = Game, 1 = Kontrol, 2 = Tampilan, 3 = Aplikasi, 4 = Rust (urutan di sisi kiri: Game, Rust,
    // Kontrol, Tampilan, Aplikasi). Kategori yang isinya banyak dibagi lagi jadi tab; hanya halaman tab yang aktif yang
    // disusun, jadi membuka kategori juga lebih ringan daripada menyusun semua kelompoknya sekaligus.
    var section by remember { mutableIntStateOf(0) }
    var gameTab by remember { mutableIntStateOf(0) }
    var controlTab by remember { mutableIntStateOf(0) }
    var displayTab by remember { mutableIntStateOf(0) }
    var rustTab by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    val searching = query.isNotBlank()
    var showLanguageDialog by remember { mutableStateOf(false) }
    val contentScroll = rememberScrollState()
    LaunchedEffect(section, searching, gameTab, controlTab, displayTab, rustTab) { contentScroll.scrollTo(0) }

    // Tombol tab di atas isi kategori. Dibuat sekali (bukan tiap penyusunan ulang).
    val gameTabs = remember {
        listOf(
            Icons.Outlined.Speed to "Performa",
            Icons.Outlined.Layers to "Grafis",
            Icons.Outlined.Videocam to "Rekam & Streamer"
        )
    }
    val controlTabs = remember {
        listOf(
            Icons.Outlined.TouchApp to "Sentuh",
            Icons.Outlined.Keyboard to "Keyboard & controller"
        )
    }
    val rustTabs = remember {
        listOf(
            Icons.Outlined.Layers to "Game & grafis",
            Icons.Outlined.Tune to "Kontrol & lainnya"
        )
    }

    val languageOptions = listOf(
        Tr.SYSTEM to "Ikuti sistem",
        Tr.ID to "Bahasa Indonesia",
        Tr.EN to "English",
        Tr.ES to "Espa\u00f1ol",
        Tr.VI to "Ti\u1ebfng Vi\u1ec7t",
        Tr.PT to "Portugu\u00eas (Brasil)",
        Tr.TH to "\u0e20\u0e32\u0e29\u0e32\u0e44\u0e17\u0e22",
        Tr.ZH to "\u7b80\u4f53\u4e2d\u6587",
        Tr.FIL to "Filipino"
    )

    // Mesin Rust punya pengaturan sendiri yang berbeda dari jalur Java, jadi tidak digabung ke Game.
    val categories = listOf(
        Triple(0, "Game", Icons.Outlined.ViewInAr),
        Triple(4, "Rust", Icons.Outlined.Memory),
        Triple(1, "Kontrol", Icons.Outlined.SportsEsports),
        Triple(2, "Tampilan", Icons.Outlined.Image),
        Triple(3, "Aplikasi", Icons.Outlined.Info)
    )
    val chipNav = embedded && compactNav

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(
                if (embedded) {
                    PaddingValues(start = 10.dp, end = 10.dp, top = 10.dp, bottom = 8.dp)
                } else {
                    PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 10.dp)
                }
            )
    ) {
        // Baris atas: navigasi di kiri, kolom cari di kanan (di jendela Mode Desktop: kolom cari saja).
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = if (embedded) 8.dp else 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (embedded) {
                AmberSearchPill(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "Cari pengaturan...",
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                )
            } else {
                AmberNavPill(
                    active = "settings",
                    activeLabel = "Pengaturan",
                    onBack = onNavigateBack,
                    onMods = onOpenMods,
                    onAccounts = onOpenAccounts,
                    onSettings = {}
                )
                Spacer(modifier = Modifier.weight(1f))
                AmberSearchPill(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "Cari pengaturan...",
                    modifier = Modifier.width(230.dp)
                )
            }
        }

        if (chipNav) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                categories.forEach { (index, label, _) ->
                    SettingChip(
                        text = label,
                        selected = !searching && section == index,
                        onClick = {
                            section = index
                            query = ""
                        }
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(if (embedded) 10.dp else 12.dp)
        ) {
            // Kategori (sidebar)
            if (!chipNav) Column(
                modifier = Modifier
                    .width(if (embedded) 132.dp else 148.dp)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                categories.forEach { (index, label, icon) ->
                    AmberSideItem(
                        icon = icon,
                        label = label,
                        selected = !searching && section == index,
                        onClick = {
                            section = index
                            query = ""
                        }
                    )
                }
                if (!searching) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${totalRamMb / 1024} GB RAM · $cpuCores inti CPU",
                        color = AmberUi.TextDim,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                }
            }

            // Isi kategori. Tab (bila ada) tetap di atas dan tidak ikut tergulir, supaya pindah halaman tidak perlu
            // menggulir balik. Tiap kelompok berupa kartu panjang. Saat mencari, semua baris yang cocok dari semua
            // halaman tampil, masing-masing di kartunya sendiri dan menyebut letaknya (mis. Kontrol › Sentuh).
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                val activeTabs = if (searching) null else when (section) {
                    0 -> gameTabs
                    1 -> controlTabs
                    2 -> APPEARANCE_TABS
                    4 -> rustTabs
                    else -> null
                }
                if (activeTabs != null) {
                    SettingTabBar(
                        tabs = activeTabs,
                        selected = when (section) {
                            0 -> gameTab
                            1 -> controlTab
                            2 -> displayTab
                            else -> rustTab
                        },
                        onSelect = { picked ->
                            when (section) {
                                0 -> gameTab = picked
                                1 -> controlTab = picked
                                2 -> displayTab = picked
                                else -> rustTab = picked
                            }
                        },
                        showIcons = !embedded && activeTabs.size <= 3,
                        scrollable = embedded,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(contentScroll)
                ) {
                    CompositionLocalProvider(
                        LocalSettingsFilter provides (if (searching) SettingsFilter(query) else null)
                    ) {
                        // ===================== GAME =====================
                        SettingsPage("Game › Performa", searching || (section == 0 && gameTab == 0)) {
                            // Optimasi performa (mode Auto, Performa, Default): tampil di semua HP.
                            if (!searching) DeviceProfileCard()

                            SettingsGroup("Memori") {
                            val ramTooBig = ramMb > (totalRamMb * 0.5f)
                            SettingSliderRow(
                                title = "Memori game (RAM)",
                                desc = if (ramTooBig) {
                                    "Lebih dari separuh RAM HP: game bisa ditutup sendiri oleh Android."
                                } else {
                                    "Batas memori Java (-Xmx). Lebih besar tidak selalu lebih cepat."
                                },
                                valueText = "${String.format("%.1f", ramMb / 1024f)} GB",
                                value = ramMb.toFloat(),
                                valueRange = 512f..maxAllocatableRam.toFloat(),
                                steps = ((maxAllocatableRam - 512) / 128) - 1,
                                onValueChange = {
                                    ramMb = it.roundToInt().coerceIn(512, maxAllocatableRam)
                                    commitSettings()
                                },
                                warn = ramTooBig,
                                editUnit = "MB",
                                footer = {
                                    Row(
                                        modifier = Modifier
                                            .padding(top = 8.dp)
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        listOf(
                                            1024 to "1 GB",
                                            1536 to "1,5 GB",
                                            2048 to "2 GB",
                                            3072 to "3 GB",
                                            4096 to "4 GB"
                                        ).forEach { (preset, label) ->
                                            if (preset <= maxAllocatableRam) {
                                                SettingChip(
                                                    text = label,
                                                    selected = ramMb == preset,
                                                    onClick = {
                                                        ramMb = preset
                                                        commitSettings()
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            )
                            }

                            if (!searching) PowerSaverCard()

                            SettingsGroup("Resolusi dan FPS") {
                                // Skala layar = persen dari layar (slider di bawah); Kustom = lebar x tinggi piksel yang diketik.
                                SettingChoiceRow(
                                    title = "Aturan resolusi",
                                    desc = "Skala layar mengikuti ukuran layar HP. Kustom memakai ukuran piksel tetap yang kamu ketik.",
                                    options = listOf(false to "Skala layar", true to "Kustom"),
                                    selected = customResolution,
                                    onSelect = { custom ->
                                        // Pertama kali memilih Kustom: mulai dari ukuran yang sedang berlaku supaya gambar tidak berubah dulu.
                                        if (custom && (customResW <= 0 || customResH <= 0)) {
                                            val (w, h) = CustomResolution.startingSize(context, resolutionRatio)
                                            customResW = w
                                            customResH = h
                                        }
                                        customResolution = custom
                                        commitSettings()
                                    }
                                )
                                SettingDivider()
                                if (customResolution) {
                                    SettingSizeRow(
                                        title = "Ukuran resolusi",
                                        desc = if (currentSettings.powerSaverMode) {
                                            "Mode Hemat sedang menyala, jadi ukuran dikecilkan agar tidak melewati batas Mode Hemat."
                                        } else {
                                            "Ukuran gambar game dalam piksel. Rasio yang beda dari layar membuat gambar melar. " +
                                                "Sisi terpanjang selalu dipakai sebagai lebar."
                                        },
                                        width = CustomResolution.clampWidth(customResW),
                                        height = CustomResolution.clampHeight(customResH),
                                        minWidth = CustomResolution.MIN_WIDTH,
                                        maxWidth = CustomResolution.MAX_WIDTH,
                                        minHeight = CustomResolution.MIN_HEIGHT,
                                        maxHeight = CustomResolution.MAX_HEIGHT,
                                        onWidthChange = {
                                            customResW = it
                                            commitSettings()
                                        },
                                        onHeightChange = {
                                            customResH = it
                                            commitSettings()
                                        }
                                    )
                                } else {
                                    // Rentang 40-125% kelipatan 5, sama dengan slider "Resolusi render" di menu dalam game.
                                    SettingSliderRow(
                                        title = "Skala resolusi layar",
                                        desc = "Lebih kecil = FPS lebih tinggi, gambar lebih buram.",
                                        valueText = "$resolutionRatio%",
                                        value = resolutionRatio.toFloat(),
                                        valueRange = 40f..125f,
                                        steps = 16,
                                        onValueChange = {
                                            resolutionRatio = it.roundToInt()
                                            commitSettings()
                                        }
                                    )
                                }
                                // Kunci 60 Hz untuk layar 90/120 Hz.
                                if (showRefreshLock) {
                                    SettingDivider()
                                    SettingSwitchRow(
                                        title = "Kunci layar 60 Hz",
                                        desc = "Layar 90/120 Hz dikunci 60 Hz saat main supaya gerak lebih rata dan sedikit lebih hemat panas. Cocok bila game jarang mencapai 90 FPS. HUD FPS menampilkan Hz yang aktif.",
                                        checked = currentSettings.lockRefresh60,
                                        onCheckedChange = { on ->
                                            SettingsManager.updateSettings(context, SettingsManager.settings.value.copy(lockRefresh60 = on))
                                        }
                                    )
                                }
                            }

                            SettingsGroup("Tampilan game") {
                                SettingSwitchRow(
                                    title = "Optimasi otomatis options.txt",
                                    desc = "Mematikan awan dan bayangan secara otomatis supaya FPS lebih tinggi.",
                                    checked = autoOptimizeMC,
                                    onCheckedChange = {
                                        autoOptimizeMC = it
                                        commitSettings()
                                    }
                                )
                                SettingDivider()
                                SettingSwitchRow(
                                    title = "Tampilkan FPS dan RAM",
                                    desc = "Angka FPS dan pemakaian RAM di sudut layar game. Ketuk angkanya di dalam game untuk membuka menu dan mematikannya.",
                                    checked = currentSettings.showFpsHud,
                                    onCheckedChange = { on ->
                                        SettingsManager.updateSettings(context, SettingsManager.settings.value.copy(showFpsHud = on))
                                    }
                                )
                                SettingDivider()
                                SettingSwitchRow(
                                    title = "Abaikan notch",
                                    desc = "Layar game diperluas sampai ke bawah notch (poni kamera) supaya lebih penuh dan imersif. Matikan kalau sebagian layar game tertutup notch. Perubahan dari sini berlaku saat game dimulai; di menu dalam game perubahannya langsung.",
                                    checked = currentSettings.ignoreNotch,
                                    onCheckedChange = { on ->
                                        SettingsManager.updateSettings(context, SettingsManager.settings.value.copy(ignoreNotch = on))
                                    }
                                )
                            }

                            // Pengaturan untuk pengguna mahir: tidak perlu disentuh untuk bermain.
                            SettingsGroup("Java") {
                                SettingFrame("Argumen JVM tambahan", "Opsional, untuk pengguna mahir. Salah isi bisa membuat game gagal jalan.") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 9.dp)
                            ) {
                                SettingRowText(
                                    title = "Argumen JVM tambahan",
                                    desc = "Opsional, untuk pengguna mahir. Salah isi bisa membuat game gagal jalan."
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                NuxTextField(
                                    value = customJvmArgs,
                                    onValueChange = {
                                        customJvmArgs = it
                                        commitSettings()
                                    },
                                    placeholder = "Contoh: -XX:+UseG1GC"
                                )
                            }
                                }
                            }

                        }

                        SettingsPage("Game › Grafis", searching || (section == 0 && gameTab == 1)) {
                            SettingsGroup("Renderer") {
                                val activeRendererInfo = remember(selectedRenderer) {
                                    NuxRendererRegistry.findRendererById(selectedRenderer)
                                }
                                    SettingValueRow(
                                        title = "Renderer",
                                        desc = activeRendererInfo.summary,
                                        value = activeRendererInfo.displayName,
                                        onClick = { showRendererDialog = true }
                                    )
                                    if (activeRendererInfo.isConfigurable) {
                                        SettingDivider()
                                        SettingActionRow(
                                            title = "Konfigurasi renderer",
                                            desc = "Pengaturan khusus untuk renderer yang sedang dipakai.",
                                            actionLabel = "Atur",
                                            onClick = {
                                                selectedConfigRenderer = activeRendererInfo
                                                showRendererConfigDialog = true
                                            }
                                        )
                                    }
                                    if (MobileGluesConfig.isMobileGlues(activeRendererInfo.libraryName)) {
                                        SettingDivider()
                                        MobileGluesCacheRow()
                                    }
                                SettingDivider()
                                SettingSwitchRow(
                                    title = "Permukaan game TextureView",
                                    desc = "Nyalakan bila tampilan game terputar 90 derajat atau terlihat miring padahal launcher landscape (kasus yang dilaporkan di Minecraft 26.x dengan renderer Zink). Sedikit lebih berat dari bawaan. Berlaku saat game dibuka lagi.",
                                    checked = currentSettings.forceTextureView,
                                    onCheckedChange = { on ->
                                        SettingsManager.updateSettings(context, SettingsManager.settings.value.copy(forceTextureView = on))
                                    }
                                )
                            }

                            SettingsGroup("Vulkan dan Zink") {
                                SettingChoiceRow(
                                    title = "Driver Vulkan",
                                    desc = "Pilih implementasi driver Vulkan yang dipakai sistem/game.",
                                    options = listOf("auto" to "Auto", "system" to "Sistem", "turnip" to "Turnip"),
                                    selected = vulkanDriver,
                                    onSelect = {
                                        vulkanDriver = it
                                        commitSettings()
                                    }
                                )
                                SettingDivider()
                                SettingChoiceRow(
                                    title = "API grafis",
                                    desc = "Atur API grafis yang dipakai Minecraft modern 26.2+.",
                                    options = listOf("DEFAULT" to "Default", "OPENGL" to "OpenGL", "VULKAN" to "Vulkan"),
                                    selected = graphicsApi,
                                    onSelect = {
                                        graphicsApi = it
                                        commitSettings()
                                    }
                                )
                                SettingDivider()
                                SettingSwitchRow(
                                    title = "Gunakan driver Vulkan sistem",
                                    desc = "Paksa pakai driver Vulkan bawaan HP (bukan Turnip). Memengaruhi renderer Zink.",
                                    checked = zinkPreferSystemDriver,
                                    onCheckedChange = { checked ->
                                        if (checked && NuxVersionUtils.isAdrenoGPU()) {
                                            showAdrenoWarningDialog = true
                                        } else {
                                            zinkPreferSystemDriver = checked
                                            commitSettings()
                                        }
                                    }
                                )
                                SettingDivider()
                                SettingSwitchRow(
                                    title = "V-Sync Zink",
                                    desc = "Sinkronisasi vertikal untuk renderer Kopper Zink lewat antarmuka sistem.",
                                    checked = vsyncInZink,
                                    onCheckedChange = {
                                        vsyncInZink = it
                                        commitSettings()
                                    }
                                )
                            }

                            // Plugin native library (format Zalith/FCL) untuk mod yang butuh pustaka native Android,
                            // mis. Distant Horizons. Dipakai hanya saat game dijalankan; tanpa plugin tidak ada beban.
                            SettingsGroup("Plugin native library") {
                            if (nativePlugins.isEmpty()) {
                                SettingValueRow(
                                    title = "Belum ada plugin terpasang",
                                    desc = "Pasang APK plugin native library (format Zalith/FCL) yang dibutuhkan mod, misalnya Distant Horizons, lalu ketuk untuk memindai ulang.",
                                    value = if (nativeScanBusy) "Memindai..." else "Pindai",
                                    onClick = { rescanNativePlugins() }
                                )
                            } else {
                                nativePlugins.forEachIndexed { index, plugin ->
                                    if (index > 0) SettingDivider()
                                    val range = listOfNotNull(
                                        plugin.minMcVersion?.let { ">= $it" },
                                        plugin.maxMcVersion?.let { "<= $it" }
                                    ).joinToString(" ")
                                    SettingSwitchRow(
                                        title = plugin.displayName,
                                        desc = plugin.packageName + if (range.isNotEmpty()) " · Minecraft $range" else "",
                                        checked = plugin.packageName !in disabledNativePlugins,
                                        onCheckedChange = { on ->
                                            disabledNativePlugins = if (on) {
                                                disabledNativePlugins - plugin.packageName
                                            } else {
                                                (disabledNativePlugins + plugin.packageName).distinct()
                                            }
                                            commitSettings()
                                        }
                                    )
                                }
                                SettingDivider()
                                SettingValueRow(
                                    title = "Pindai ulang plugin",
                                    desc = "Gunakan setelah memasang atau menghapus plugin. Plugin juga dipindai otomatis tiap game dijalankan.",
                                    value = if (nativeScanBusy) "Memindai..." else "Pindai",
                                    onClick = { rescanNativePlugins() }
                                )
                            }
                            }
                        }

                        SettingsPage("Game › Rekam & Streamer", searching || (section == 0 && gameTab == 2)) {
                            SettingsGroup("Perekaman layar") {
                            // Rekam layar bawaan (tombol Rekam ada di menu dalam game). Bawaannya sengaja hemat.
                            SettingChoiceRow(
                                title = "Kualitas rekaman layar",
                                desc = "Makin kecil makin ringan untuk HP. Hemat 540p, Ringan 720p, Tajam 1080p.",
                                options = listOf("eco" to "Hemat", "light" to "Ringan", "high" to "Tajam"),
                                selected = recordQuality,
                                onSelect = {
                                    recordQuality = it
                                    commitSettings()
                                }
                            )
                            SettingDivider()
                            SettingChoiceRow(
                                title = "FPS rekaman",
                                desc = "30 fps jauh lebih ringan. 60 fps hanya untuk HP yang kuat.",
                                options = listOf(30 to "30 fps", 60 to "60 fps"),
                                selected = recordFps,
                                onSelect = {
                                    recordFps = it
                                    commitSettings()
                                }
                            )
                            SettingDivider()
                            SettingChoiceRow(
                                title = "Isi rekaman",
                                desc = "Game saja: tombol layar disembunyikan dari video (tetap bisa disentuh). Dengan tombol: tombol layar ikut terekam. Bisa diganti juga dari menu dalam game.",
                                options = listOf(false to "Game saja", true to "Dengan tombol"),
                                selected = recordWithControls,
                                onSelect = {
                                    recordWithControls = it
                                    commitSettings()
                                }
                            )
                            SettingDivider()
                            SettingSwitchRow(
                                title = "Rekam suara mikrofon",
                                desc = "Menambahkan suara dari mikrofon ke rekaman. Suara game belum ikut terekam.",
                                checked = recordMic,
                                onCheckedChange = {
                                    recordMic = it
                                    commitSettings()
                                }
                            )
                            SettingDivider()
                            SettingSwitchRow(
                                title = "Hentikan rekaman saat HP terlalu panas",
                                desc = "Menyimpan rekaman dan berhenti otomatis supaya game tidak ikut melambat karena panas.",
                                checked = recordThermalGuard,
                                onCheckedChange = {
                                    recordThermalGuard = it
                                    commitSettings()
                                }
                            )
                            }

                            SettingsGroup("Mode streamer") {
                                SettingSwitchRow(
                                    title = "Mode streamer",
                                    desc = "Menampilkan overlay (teks, gambar, link, timer, overlay web) di atas game. Menyalakan dan menyembunyikannya lewat menu dalam game (ikon gerigi), tanpa tombol tambahan di layar.",
                                    checked = currentSettings.streamerMode,
                                    onCheckedChange = {
                                        SettingsManager.updateSettings(context, currentSettings.copy(streamerMode = it))
                                    }
                                )
                                SettingDivider()
                                SettingValueRow(
                                    title = "Atur overlay",
                                    desc = "Teks, gambar, link dengan kode QR, dan timer yang tampil di atas game.",
                                    value = "${currentSettings.streamerItems.size}/${StreamerLogic.MAX_ITEMS}",
                                    onClick = { showStreamerDialog = true }
                                )
                            }
                        }


                        // ===================== RUST =====================
                        // Pengaturan mesin Rust (Starling). Disimpan di config mesin sendiri, tidak lewat LauncherSettings.
                        if (searching || section == 4) {
                            RustSettingsLoader()
                        }
                        SettingsPage("Rust › Game & grafis", searching || (section == 4 && rustTab == 0)) {
                            SettingsGroup("Mesin Rust") { RustStatusRows() }
                            SettingsGroup("Permainan") { RustGameRows() }
                            SettingsGroup("Layar") { RustScreenRows() }
                            SettingsGroup("Grafis") { RustGraphicsRows() }
                            SettingsGroup("Performa") { RustPerformanceRows() }
                        }

                        SettingsPage("Rust › Kontrol & lainnya", searching || (section == 4 && rustTab == 1)) {
                            SettingsGroup("Kontrol") { RustControlRows() }
                            SettingsGroup("Diagnostik") { RustDiagnosticRows() }
                            SettingsGroup("Lirik") { RustLyricsRows() }
                        }

                        // ===================== KONTROL =====================
                        SettingsPage("Kontrol › Sentuh", searching || (section == 1 && controlTab == 0)) {
                            if (!searching) SettingsGroup("Tata letak kontrol") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SettingRowText(
                                    title = "Kustomisasi kontrol virtual",
                                    desc = "Ubah tata letak tombol, ukuran, transparansi, scroll hotbar, dan pemetaan tombol Minecraft.",
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                NuxButton(
                                    onClick = onOpenGuiEditor,
                                    backgroundColor = AmberUi.Accent,
     borderColor = AmberUi.AccentEdge,
                                    cornerRadius = 20.dp,
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Edit,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Buka editor",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                }
                            }

                                SettingDivider()
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 9.dp)
                            ) {
                                SettingRowText(
                                    title = "Cadangan & bagikan layout",
                                    desc = "Simpan tata letak tombol ke berkas .json untuk dicadangkan atau dibagikan, atau muat dari berkas milik orang lain.",
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    NuxButton(
                                        onClick = {
                                            val stamp = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US)
                                                .format(java.util.Date())
                                            exportLayoutLauncher.launch("amber-controls-$stamp.json")
                                        },
                                        backgroundColor = Color.Transparent,
                                        cornerRadius = 20.dp,
                                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.FileUpload,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Ekspor",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Black
                                        )
                                    }
                                    NuxButton(
                                        onClick = { importLayoutLauncher.launch(arrayOf("*/*")) },
                                        backgroundColor = Color.Transparent,
                                        cornerRadius = 20.dp,
                                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.FileDownload,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Impor",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Black
                                        )
                                    }
                                    NuxButton(
                                        onClick = { showControlPresets = true },
                                        backgroundColor = Color.Transparent,
                                        cornerRadius = 20.dp,
                                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Bookmarks,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Preset",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Black
                                        )
                                    }
                                }
                            }

                            }

                            SettingsGroup("Kontrol sentuh") {
                            SettingSwitchRow(
                                title = "Pukul lewat layar",
                                desc = "Ketuk atau tahan di area kosong layar untuk memukul. Matikan supaya menggeser kamera tidak ikut memukul; pakai tombol pukul.",
                                checked = touchAttack,
                                onCheckedChange = {
                                    touchAttack = it
                                    commitSettings()
                                }
                            )
                            SettingDivider()
                            SettingSwitchRow(
                                title = "Hotbar sentuh",
                                desc = "Ketuk hotbar di bagian bawah layar untuk memilih slot, seperti di Minecraft Bedrock. Posisi slot mengikuti GUI scale game.",
                                checked = hotbarTouch,
                                onCheckedChange = {
                                    hotbarTouch = it
                                    commitSettings()
                                }
                            )
                            SettingDivider()
                            SettingSwitchRow(
                                title = "Geser kamera dari tombol",
                                desc = "Menahan tombol pukul, pakai, atau lompat lalu menggeser jari ikut memutar kamera. Matikan supaya pandangan tidak bergeser saat bertarung (PvP).",
                                checked = buttonLookDrag,
                                onCheckedChange = {
                                    buttonLookDrag = it
                                    commitSettings()
                                }
                            )
                            SettingDivider()
                            SettingSwitchRow(
                                title = "Geser antar tombol",
                                desc = "Menggeser jari dari satu tombol ke tombol lain (mis. dari W ke D) langsung menekan tombol yang dilewati, tanpa mengangkat jari. Tombol pukul dan pakai tidak ikut.",
                                checked = buttonSlide,
                                onCheckedChange = {
                                    buttonSlide = it
                                    commitSettings()
                                }
                            )
                            }

                            SettingsGroup("Tombol layar") {
                            SettingSwitchRow(
                                title = "Getar saat tombol ditekan",
                                desc = "HP bergetar singkat setiap kali tombol di layar ditekan. Mati secara bawaan; saat mati tidak ada beban tambahan di dalam game.",
                                checked = buttonHaptics,
                                onCheckedChange = {
                                    buttonHaptics = it
                                    commitSettings()
                                    // Getar contoh, supaya langsung terasa seperti apa.
                                    if (it) ButtonHaptics.preview(context, buttonHapticMs)
                                }
                            )
                            if (buttonHaptics) {
                                SettingDivider()
                                SettingSliderRow(
                                    title = "Lama getar",
                                    desc = "Makin besar makin terasa. Naikkan bila getarnya kurang terasa di HP kamu.",
                                    valueText = "$buttonHapticMs ms",
                                    value = buttonHapticMs.toFloat(),
                                    valueRange = ButtonHaptics.MIN_MS.toFloat()..ButtonHaptics.MAX_MS.toFloat(),
                                    steps = 10,
                                    onValueChange = {
                                        buttonHapticMs = it.roundToInt().coerceIn(ButtonHaptics.MIN_MS, ButtonHaptics.MAX_MS)
                                        commitSettings()
                                    },
                                    // Getar contoh tiap selesai mengubah angka (geser atau ketik).
                                    onValueChangeFinished = { ButtonHaptics.preview(context, buttonHapticMs) }
                                )
                            }
                            SettingDivider()
                            SettingSliderRow(
                                title = "Opasitas tombol layar",
                                desc = "Mengalikan kepekatan semua tombol layar di atas pengaturan tiap tombol di editor. Pil menu dan FPS tidak ikut. Bisa juga diatur dari menu dalam game.",
                                valueText = "${controlOpacity.coerceIn(30, 100)}%",
                                value = controlOpacity.coerceIn(30, 100).toFloat(),
                                valueRange = 30f..100f,
                                steps = 13,
                                onValueChange = {
                                    controlOpacity = it.roundToInt()
                                    commitSettings()
                                }
                            )
                            SettingDivider()
                            SettingSwitchRow(
                                title = "Dukungan TouchController",
                                desc = "Eksperimental. Bila mod TouchController terpasang dan tersambung, sentuhan saat bermain juga diteruskan ke mod. Tombol dan mouse virtual launcher tetap aktif, jadi keduanya bisa dipakai bersamaan.",
                                checked = touchControllerEnabled,
                                onCheckedChange = {
                                    touchControllerEnabled = it
                                    commitSettings()
                                }
                            )
                            SettingDivider()
                            TypingPreviewSettingRow()
                            }

                            SettingsGroup("Kamera") {
                            SettingSliderRow(
                                title = "Sensitivitas kamera",
                                desc = "Kecepatan memutar pandangan di dalam game.",
                                valueText = "$captureSensitivity%",
                                value = captureSensitivity.toFloat(),
                                valueRange = 50f..300f,
                                steps = 25,
                                onValueChange = {
                                    captureSensitivity = it.roundToInt()
                                    commitSettings()
                                }
                            )
                            SettingDivider()
                            SettingSwitchRow(
                                title = "Samakan sensitivitas antar layar",
                                desc = "Gesekan jari yang sama menggerakkan kamera sama jauh di layar HD+ maupun FHD+. Matikan bila ingin sensitivitas mentah seperti sebelumnya.",
                                checked = lookDensityNormalize,
                                onCheckedChange = {
                                    lookDensityNormalize = it
                                    commitSettings()
                                }
                            )
                            SettingDivider()
                            SettingSwitchRow(
                                title = "Redam getaran jari",
                                desc = "Menahan kamera yang bergerak sendiri saat jari diam di layar yang sangat responsif, dan saat jari lain menekan tombol pukul atau lompat.",
                                checked = lookJitterFilter,
                                onCheckedChange = {
                                    lookJitterFilter = it
                                    commitSettings()
                                }
                            )
                            }

                            SettingsGroup("Kursor di menu") {
                            SettingChoiceRow(
                                title = "Mode mouse di menu",
                                desc = if (mouseMode == "CLICK") {
                                    "Sentuh tombol atau slot menu langsung di mana jari menekan."
                                } else {
                                    "Geser jari untuk menggerakkan kursor virtual, ketuk layar untuk klik."
                                },
                                options = listOf("SLIDE" to "Slide (trackpad)", "CLICK" to "Click (langsung)"),
                                selected = mouseMode,
                                onSelect = {
                                    mouseMode = it
                                    commitSettings()
                                }
                            )
                            SettingDivider()
                            SettingSliderRow(
                                title = "Sensitivitas kursor virtual",
                                desc = "Kecepatan kursor saat berada di menu Minecraft.",
                                valueText = "$cursorSensitivity%",
                                value = cursorSensitivity.toFloat(),
                                valueRange = 50f..300f,
                                steps = 25,
                                onValueChange = {
                                    cursorSensitivity = it.roundToInt()
                                    commitSettings()
                                }
                            )
                            SettingDivider()
                            SettingSliderRow(
                                title = "Ukuran kursor virtual",
                                valueText = "${mouseSizeDp}dp",
                                value = mouseSizeDp.toFloat(),
                                valueRange = 16f..48f,
                                steps = 16,
                                onValueChange = {
                                    mouseSizeDp = it.roundToInt()
                                    commitSettings()
                                }
                            )
                            SettingDivider()
                            SettingSwitchRow(
                                title = "Kursor ke tengah saat buka menu",
                                desc = "Saat menu atau inventory game terbuka, kursor mulai dari tengah layar. Berlaku untuk kursor virtual dan mouse fisik (bukan kursor sistem Android).",
                                checked = menuCursorCenter,
                                onCheckedChange = {
                                    menuCursorCenter = it
                                    commitSettings()
                                }
                            )
                            }

                            SettingsGroup("Gyro") {
                            SettingSwitchRow(
                                title = "Kamera dengan gyro",
                                desc = if (gyroKind == GyroLook.Kind.NONE) {
                                    "HP ini tidak punya sensor gyro atau sensor gerak yang bisa dipakai, jadi fitur ini tidak tersedia."
                                } else {
                                    "Putar kamera dengan menggerakkan HP. Hanya aktif saat bermain, bukan di menu. Bisa juga dinyalakan dari menu dalam game."
                                },
                                checked = gyroEnabled && gyroKind != GyroLook.Kind.NONE,
                                onCheckedChange = {
                                    if (gyroKind != GyroLook.Kind.NONE) {
                                        gyroEnabled = it
                                        commitSettings()
                                    }
                                }
                            )
                            if (gyroKind != GyroLook.Kind.NONE) {
                                SettingDivider()
                                SettingSliderRow(
                                    title = "Sensitivitas gyro",
                                    desc = "Seberapa jauh kamera berputar untuk satu gerakan HP. 100% kira-kira searah 1:1.",
                                    valueText = "$gyroSensitivity%",
                                    value = gyroSensitivity.coerceIn(25, 400).toFloat(),
                                    valueRange = 25f..400f,
                                    steps = 74,
                                    onValueChange = {
                                        gyroSensitivity = it.roundToInt()
                                        commitSettings()
                                    }
                                )
                                SettingDivider()
                                val shownSmoothing = GyroLook.effectiveSmoothing(gyroSmoothing, gyroKind)
                                SettingSliderRow(
                                    title = "Kehalusan gyro",
                                    desc = if (gyroKind == GyroLook.Kind.HARDWARE) {
                                        "Meredam goyangan kecil. Makin tinggi makin halus tapi sedikit lebih lambat. Bawaan otomatis: mati untuk gyro asli."
                                    } else {
                                        "Meredam goyangan kecil. Makin tinggi makin halus tapi sedikit lebih lambat. HP ini memakai gyro software (dihitung dari sensor lain), jadi bawaannya dibuat lebih halus."
                                    },
                                    valueText = "$shownSmoothing%",
                                    value = shownSmoothing.toFloat(),
                                    valueRange = 0f..100f,
                                    steps = 19,
                                    onValueChange = {
                                        gyroSmoothing = it.roundToInt()
                                        commitSettings()
                                    }
                                )
                                SettingDivider()
                                SettingSwitchRow(
                                    title = "Balik atas-bawah",
                                    desc = "Condongkan HP ke atas untuk melihat ke bawah.",
                                    checked = gyroInvertY,
                                    onCheckedChange = {
                                        gyroInvertY = it
                                        commitSettings()
                                    }
                                )
                            }
                            }
                        }

                        SettingsPage("Kontrol › Keyboard & controller", searching || (section == 1 && controlTab == 1)) {
                            SettingsGroup("Mouse dan keyboard") {
                                SettingFrame(
                                    "Langsung bisa dipakai",
                                    KEYBOARD_MOUSE_DESC
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 9.dp)
                                    ) {
                                        SettingRowText(
                                            title = "Langsung bisa dipakai",
                                            desc = KEYBOARD_MOUSE_DESC
                                        )
                                    }
                                }
                            }

                            // Gambar, hotspot, dan ukuran kursor launcher (dipakai di menu game oleh jari, controller,
                            // dan mouse fisik). Gambar kustom didecode sekali dan disimpan; slider hanya menulis saat dilepas.
                            SettingsGroup("Penunjuk kursor") {
                                PointerSettingsCards(
                                    hotspots = currentSettings.pointerHotspots,
                                    onHotspotsChange = { map ->
                                        SettingsManager.updateSettings(
                                            context,
                                            SettingsManager.settings.value.copy(pointerHotspots = map)
                                        )
                                    }
                                )
                            }

                            SettingsGroup("Mouse fisik") {
                                SettingSwitchRow(
                                    title = "Pakai kursor sistem Android",
                                    desc = "Mati (bawaan): mouse menggerakkan kursor launcher di menu game, jadi gambar, ukuran, dan hotspot " +
                                        "kursor di atas berlaku. Nyalakan bila mouse lebih nyaman dengan penunjuk bawaan Android.",
                                    checked = physicalSystemPointer,
                                    onCheckedChange = {
                                        physicalSystemPointer = it
                                        commitSettings()
                                    }
                                )
                                SettingDivider()
                                SettingSliderRow(
                                    title = "Kecepatan kursor mouse",
                                    desc = "Pengali di atas sensitivitas kursor virtual, hanya untuk mouse fisik di menu game. 100% = sama.",
                                    valueText = "$physicalCursorSpeed%",
                                    value = physicalCursorSpeed.toFloat(),
                                    valueRange = 20f..300f,
                                    steps = 27,
                                    onValueChange = { physicalCursorSpeed = it.roundToInt() },
                                    onValueChangeFinished = { commitSettings() }
                                )
                                SettingDivider()
                                SettingSliderRow(
                                    title = "Kecepatan kamera mouse",
                                    desc = "Pengali di atas sensitivitas kamera, hanya untuk mouse fisik saat bermain. 100% = sama.",
                                    valueText = "$physicalCameraSpeed%",
                                    value = physicalCameraSpeed.toFloat(),
                                    valueRange = 20f..300f,
                                    steps = 27,
                                    onValueChange = { physicalCameraSpeed = it.roundToInt() },
                                    onValueChangeFinished = { commitSettings() }
                                )
                            }

                            SettingsGroup("Makro") {
                                SettingActionRow(
                                    title = "Makro mouse dan keyboard",
                                    desc = "Jalankan makro dari klik mouse atau tombol keyboard fisik, misalnya Klik cepat (CPS booster) yang aktif selama klik kiri ditahan.",
                                    actionLabel = "Atur",
                                    onClick = { showPhysicalMacros = true }
                                )
                            }

                            // Tidak ada sakelar: controller langsung bekerja begitu dipakai.
                            SettingsGroup("Controller") {
                                SettingFrame(
                                    "Langsung bisa dipakai",
                                    CONTROLLER_INPUT_DESC
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 9.dp)
                                    ) {
                                        SettingRowText(
                                            title = "Langsung bisa dipakai",
                                            desc = CONTROLLER_INPUT_DESC
                                        )
                                    }
                                }
                                SettingDivider()
                                SettingActionRow(
                                    title = "Tombol controller",
                                    desc = "Pilih tombol keyboard atau mouse untuk tiap tombol controller.",
                                    actionLabel = "Atur",
                                    onClick = { showGamepadMap = true }
                                )
                                SettingDivider()
                                SettingActionRow(
                                    title = "Kecepatan stick",
                                    desc = "Stick memakai Sensitivitas kamera dan Sensitivitas kursor virtual yang diatur di tab Sentuh.",
                                    actionLabel = "Buka Sentuh",
                                    onClick = { controlTab = 0 }
                                )
                            }
                        }


                        // ===================== TAMPILAN =====================
                        if (searching || section == 2) {
                            AppearanceSettings(
                                tab = displayTab,
                                searching = searching,
                                onEditPanelLayout = onEditPanelLayout,
                                onChangeBackground = onChangeBackground,
                                onOpenTheme = { displayTab = 1 }
                            )
                        }

                        // ===================== TENTANG =====================
                        SettingsPage("Aplikasi", searching || section == 3) {
                            SettingsGroup("Bahasa") {
                                SettingValueRow(
                                    title = "Bahasa",
                                    desc = "Bahasa teks di launcher. Berlaku langsung tanpa memulai ulang.",
                                    value = languageOptions.firstOrNull { it.first == appLanguage }?.second ?: "",
                                    onClick = { showLanguageDialog = true }
                                )
                            }

                            // Hanya ada di build yang membawa SDK Discord (dibangun dari workflow resmi dengan SDK_TOKEN).
                            if (BuildConfig.HAS_DISCORD_SDK) {
                                SettingsGroup("Discord") {
                                    SettingSwitchRow(
                                        title = "Discord Rich Presence saat bermain",
                                        desc = "Menampilkan AmberLauncher beserta versi Minecraft dan loader (atau mesin Rust) di profil Discord saat bermain. Nama instance dan akunmu tidak ikut. Butuh aplikasi Discord terpasang dan sudah login di HP ini; tidak memakai login atau token. Tidak untuk pengguna di bawah 13 tahun. Berlaku mulai game berikutnya.",
                                        checked = discordRpc,
                                        onCheckedChange = {
                                            discordRpc = it
                                            commitSettings()
                                        }
                                    )
                                    SettingDivider()
                                    SettingSwitchRow(
                                        title = "Tampilkan server yang dimainkan",
                                        desc = "Saat bermain di server multiplayer (loader Java), profil Discord menampilkan alamat servernya, misalnya Playing on mc.contoh.com. Siapa pun yang bisa melihat profilmu bisa melihat alamat itu. Alamat jaringan lokal tidak pernah ditampilkan. Alamat dibaca dari log game: setelah keluar dari server dengan sengaja, alamatnya bisa bertahan sampai kamu masuk server lain atau membuka dunia singleplayer. Dipakai bersama Discord Rich Presence saat bermain. Berlaku mulai game berikutnya.",
                                        checked = discordRpcShowServer,
                                        onCheckedChange = {
                                            discordRpcShowServer = it
                                            commitSettings()
                                        }
                                    )
                                    SettingDivider()
                                    SettingSwitchRow(
                                        title = "Tampilkan ikon server",
                                        desc = "Saat alamat server tampil, gambar besar di profil Discord memakai ikon server itu, dan logo AmberLauncher menjadi gambar kecil. Ikonnya diambil Discord dari layanan pihak ketiga mcsrvstat.us memakai alamat servernya; server tanpa ikon bisa menampilkan gambar bawaan layanan itu. Tidak berlaku untuk server jaringan lokal. Berlaku mulai game berikutnya.",
                                        checked = discordRpcServerIcon,
                                        onCheckedChange = {
                                            discordRpcServerIcon = it
                                            commitSettings()
                                        }
                                    )
                                    SettingDivider()
                                    SettingSwitchRow(
                                        title = "Tampilkan nama instance",
                                        desc = "Menampilkan nama instance yang kamu mainkan di profil Discord. Nama instance bisa berisi nama pribadi, jadi bawaannya mati. Berlaku mulai game berikutnya.",
                                        checked = discordRpcShowInstance,
                                        onCheckedChange = {
                                            discordRpcShowInstance = it
                                            commitSettings()
                                        }
                                    )
                                    SettingDivider()
                                    SettingSwitchRow(
                                        title = "Perlihatkan aktivitas di launcher",
                                        desc = "Saat launcher terbuka dan kamu belum bermain, profil Discord menampilkan AmberLauncher dengan keterangan Getting ready to play. Berlaku saat launcher dibuka lagi. Dipakai bersama aplikasi Discord yang sudah login; tidak untuk pengguna di bawah 13 tahun.",
                                        checked = discordRpcLauncher,
                                        onCheckedChange = {
                                            discordRpcLauncher = it
                                            commitSettings()
                                        }
                                    )
                                }
                            }

                            if (!searching) {
                                SettingsGroup("Pembaruan") {
                                    UpdateSettingsSection()
                                }
                                SettingsGroup("Log game") {
                                    GameLogSettingsSection()
                                }
                                SettingsGroup("Penyimpanan data") {
                                    StorageSettingsSection()
                                }
                            }
                            SettingsGroup("Bantuan & info") {
                                SettingActionRow(
                                    title = "Bantuan",
                                    desc = "Jawaban untuk masalah yang sering muncul: game tertutup, FPS rendah, unduhan gagal, login, dan lokasi data.",
                                    actionLabel = "Buka",
                                    onClick = { showHelpDialog = true }
                                )
                                SettingDivider()
                                SettingActionRow(
                                    title = "Tentang & lisensi",
                                    desc = "Informasi aplikasi, lisensi GPL-3.0, dan kredit.",
                                    actionLabel = "Buka",
                                    onClick = { showAboutDialog = true }
                                )
                                SettingDivider()
                                SettingActionRow(
                                    title = "Reset ke default",
                                    desc = "Semua pengaturan kembali ke bawaan. Perubahan lain tersimpan otomatis.",
                                    actionLabel = "Reset default",
                                    danger = true,
                                    onClick = {
                                        SettingsManager.resetToDefaults(context)
                                        // Reset menghapus daftar overlay streamer; gambarnya ikut dibersihkan.
                                        Thread { StreamerImages.sweep(context, emptySet()) }.start()
                        val reset = SettingsManager.settings.value
                        ramMb = reset.ramMb
                        initialHeapMb = reset.initialHeapMb
                        customJvmArgs = reset.customJvmArgs
                        defaultRuntime = reset.defaultJavaRuntime
                        mouseMode = reset.mouseControlMode
                        cursorSensitivity = reset.cursorSensitivity
                        captureSensitivity = reset.captureSensitivity
                        lookDensityNormalize = reset.lookDensityNormalize
                        lookJitterFilter = reset.lookJitterFilter
                        touchAttack = reset.touchAttackEnabled
                        hotbarTouch = reset.hotbarTouchEnabled
                        buttonLookDrag = reset.buttonLookDrag
                        buttonSlide = reset.buttonSlide
                        buttonHaptics = reset.buttonHaptics
                        buttonHapticMs = reset.buttonHapticMs
                        gyroEnabled = reset.gyroEnabled
                        gyroSensitivity = reset.gyroSensitivity
                        gyroInvertY = reset.gyroInvertY
                        gyroSmoothing = reset.gyroSmoothing
                        controlOpacity = reset.controlOpacityPercent
                        discordRpc = reset.discordRpcEnabled
                        discordRpcLauncher = reset.discordRpcLauncherEnabled
                        discordRpcShowServer = reset.discordRpcShowServer
                        discordRpcShowInstance = reset.discordRpcShowInstance
                        discordRpcServerIcon = reset.discordRpcServerIcon
                        touchControllerEnabled = reset.touchControllerEnabled
                        mouseSizeDp = reset.mouseSizeDp
                        menuCursorCenter = reset.menuCursorCenter
                        physicalSystemPointer = reset.physicalMouseSystemPointer
                        physicalCursorSpeed = reset.physicalMouseCursorSpeed
                        physicalCameraSpeed = reset.physicalMouseCameraSpeed
                        resolutionRatio = reset.resolutionRatio
                        customResolution = reset.customResolution
                        customResW = reset.customResWidth
                        customResH = reset.customResHeight
                        autoOptimizeMC = reset.autoOptimizeMinecraft
                        sustainedPerf = reset.sustainedPerformanceMode
                        recordQuality = reset.recordQuality
                        recordFps = reset.recordFps
                        recordMic = reset.recordMic
                        recordWithControls = reset.recordWithControls
                        recordThermalGuard = reset.recordThermalGuard
                        ambientOn = reset.homeAmbientEnabled
                        ambientIntensity = reset.homeAmbientIntensity
                        AmberUi.applySettings(reset)
                        Toast.makeText(context, "Pengaturan di-reset ke default!", Toast.LENGTH_SHORT).show()
                                    }
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }

        // Pilih bahasa
        if (showLanguageDialog) {
            AmberPickerDialog(
                title = "Bahasa",
                options = languageOptions,
                selectedId = appLanguage,
                onPick = { picked ->
                    appLanguage = picked
                    Tr.setLanguage(context, picked)
                    showLanguageDialog = false
                },
                onDismiss = { showLanguageDialog = false }
            )
        }


        // Pemilih renderer: halaman penuh bergaya Amber (lihat NuxRendererPickerDialog)
        if (showRendererDialog) {
            // Pindai plugin di thread latar; daftar langsung tampil dan diperbarui setelah selesai.
            LaunchedEffect(Unit) {
                withContext(Dispatchers.IO) {
                    try { NuxRendererPluginManager.scanPlugins(context) } catch (_: Throwable) {}
                }
                rendererListTick++
            }
            val rendererList = remember(rendererListTick) { NuxRendererRegistry.availableRenderers }
            // Pilihan yang sudah tidak ada (MobileGlues bawaan, plugin yang dicopot) dijalankan sebagai Otomatis,
            // jadi Otomatis pula yang ditandai.
            val pickedId = remember(selectedRenderer, rendererListTick) {
                NuxRendererRegistry.findRendererById(selectedRenderer).id
            }
            NuxRendererPickerDialog(
                renderers = rendererList,
                selectedId = pickedId,
                onSelect = { rendererItem ->
                    selectedRenderer = rendererItem.id
                    commitSettings()
                    showRendererDialog = false
                    Toast.makeText(context, "Renderer diubah ke: ${rendererItem.displayName}", Toast.LENGTH_SHORT).show()
                },
                onConfigure = { rendererItem ->
                    selectedConfigRenderer = rendererItem
                    showRendererDialog = false
                    showRendererConfigDialog = true
                },
                onDismiss = { showRendererDialog = false }
            )
        }
    }

    // Peringatan GPU Adreno untuk driver sistem Zink
    if (showAdrenoWarningDialog) {
        AmberAlert(
            onDismissRequest = { showAdrenoWarningDialog = false },
            title = "Peringatan driver Adreno",
            icon = "warning",
            accent = Amber.Yellow,
            actions = {
                AmberButton(
                    text = "Batal",
                    onClick = {
                        zinkPreferSystemDriver = false
                        commitSettings()
                        showAdrenoWarningDialog = false
                    },
                    style = AmberButtonStyle.Ghost
                )
                AmberButton(
                    text = "Aktifkan",
                    onClick = {
                        zinkPreferSystemDriver = true
                        commitSettings()
                        showAdrenoWarningDialog = false
                    },
                    style = AmberButtonStyle.Primary
                )
            }
        ) {
            Text(
                text = "Launcher mendeteksi perangkatmu menggunakan GPU Adreno. Mengaktifkan opsi ini dapat menyebabkan perender Zink tidak berfungsi atau crash. Apakah Anda yakin ingin mengaktifkannya?",
                color = Amber.TextDim,
                fontSize = 14.sp,
                lineHeight = 21.sp
            )
        }
    }

    // Dialog Konfigurasi Renderer V2 (persis Zalith untuk MobileGlues, NGG dll)
    if (showRendererConfigDialog && selectedConfigRenderer != null) {
        NuxRendererV2ConfigDialog(
            rendererInfo = selectedConfigRenderer,
            onDismiss = { showRendererConfigDialog = false }
        )
    }

    // Dialog Tentang & Lisensi Open Source (GPL-3.0 & Zalith Compliance)
    pendingImport?.let { pending ->
        NuxImportLayoutDialog(
            buttonCount = pending.buttons.size,
            macroCommands = pending.macroCommands,
            sourceName = pending.source,
            skipped = pending.skipped,
            onConfirm = {
                pendingImport = null
                scope.launch {
                    val count = withContext(Dispatchers.IO) {
                        ControlLayoutManager.importLayout(context, pending.buttons).size
                    }
                    Toast.makeText(context, "Layout kontrol diimpor ($count tombol)", Toast.LENGTH_SHORT).show()
                }
            },
            onDismiss = { pendingImport = null }
        )
    }

    if (showControlPresets) {
        NuxControlPresetsDialog(
            onDismiss = { showControlPresets = false },
            onOpenEditor = onOpenGuiEditor
        )
    }

    if (showStreamerDialog) {
        StreamerManagerDialog(onDismiss = { showStreamerDialog = false })
    }

    if (showHelpDialog) {
        AmberHelpDialog(onDismiss = { showHelpDialog = false })
    }

    if (showGamepadMap) {
        NuxGamepadMapDialog(onDismiss = { showGamepadMap = false })
    }

    if (showPhysicalMacros) {
        PhysicalMacroDialog(onDismiss = { showPhysicalMacros = false })
    }

    if (showAboutDialog) {
        NuxAboutDialog(
            onDismissRequest = { showAboutDialog = false }
        )
    }
}

/** Keterangan baris info mouse dan keyboard fisik. Konstanta supaya judul kartu dan teks pencarian selalu sama. */
private const val KEYBOARD_MOUSE_DESC =
    "Tidak perlu dinyalakan atau diatur. Mouse dan keyboard fisik langsung bisa dipakai. " +
        "Tombol layar tersembunyi sendiri saat mouse dipakai."

/** Keterangan baris info controller. Konstanta supaya judul kartu dan teks pencarian selalu sama. */
private const val CONTROLLER_INPUT_DESC =
    "Tidak perlu dinyalakan atau diatur. Colok controller (gamepad) lalu main: stick kiri jalan, stick kanan kamera, " +
        "A lompat, RT pukul, LT pasang, Y inventaris, Start = Esc. Di menu stick menggerakkan kursor. " +
        "Tombol layar tersembunyi sendiri saat controller dipakai. " +
        "Bila mod controller (mis. Controlify) terdeteksi, controller langsung diserahkan ke mod."

/** Lambang dan penjelasan tiap kelompok, gayanya sama dengan menu Tampilan. */
private val GROUP_STYLE: Map<String, Pair<ImageVector, String>> = mapOf(
    "Memori" to (Icons.Outlined.Memory to "Jatah RAM untuk game"),
    "Resolusi dan FPS" to (Icons.Outlined.AspectRatio to "Ketajaman gambar dan layar"),
    "Tampilan game" to (Icons.Outlined.Speed to "Optimasi dan info di layar"),
    "Java" to (Icons.Outlined.Code to "Untuk pengguna mahir"),
    "Renderer" to (Icons.Outlined.Layers to "Cara game digambar"),
    "Vulkan dan Zink" to (Icons.Outlined.Tune to "Driver grafis lanjutan"),
    "Plugin native library" to (Icons.Outlined.Extension to "Tambahan untuk mod tertentu"),
    "Perekaman layar" to (Icons.Outlined.Videocam to "Kualitas dan suara rekaman"),
    "Mode streamer" to (Icons.Outlined.LiveTv to "Sembunyikan info saat siaran"),
    "Mesin Rust" to (Icons.Outlined.Settings to "Status mesin dan versi game"),
    "Permainan" to (Icons.Outlined.SportsEsports to "Server dan setelan ulang"),
    "Layar" to (Icons.Outlined.PhoneAndroid to "Arah dan rasio layar"),
    "Grafis" to (Icons.Outlined.Palette to "Renderer dan detail gambar"),
    "Performa" to (Icons.Outlined.Bolt to "Kelancaran mesin Rust"),
    "Kontrol" to (Icons.Outlined.Gamepad to "Tombol dan perangkat input"),
    "Diagnostik" to (Icons.Outlined.Timeline to "Rekam dan bagikan laporan"),
    "Lirik" to (Icons.Outlined.MusicNote to "Deteksi lagu yang diputar"),
    "Tata letak kontrol" to (Icons.Outlined.Dashboard to "Susun dan bagikan tombol layar"),
    "Kontrol sentuh" to (Icons.Outlined.TouchApp to "Cara jarimu mengendalikan game"),
    "Tombol layar" to (Icons.Outlined.RadioButtonChecked to "Getar dan transparansi tombol"),
    "Kamera" to (Icons.Outlined.CenterFocusStrong to "Gerak pandangan"),
    "Kursor di menu" to (Icons.Outlined.NearMe to "Kursor saat membuka menu game"),
    "Gyro" to (Icons.Outlined.ScreenRotation to "Gerakkan HP untuk melihat"),
    "Mouse dan keyboard" to (Icons.Outlined.Keyboard to "Sambungkan lalu pakai"),
    "Penunjuk kursor" to (Icons.Outlined.Mouse to "Bentuk kursor"),
    "Mouse fisik" to (Icons.Outlined.Mouse to "Kecepatan mouse"),
    "Makro" to (Icons.Outlined.Bolt to "Satu tekan, banyak aksi"),
    "Controller" to (Icons.Outlined.SportsEsports to "Gamepad dan pemetaan tombol"),
    "Bahasa" to (Icons.Outlined.Language to "Bahasa teks launcher"),
    "Discord" to (Icons.Outlined.Forum to "Status bermain di profilmu"),
    "Pembaruan" to (Icons.Outlined.SystemUpdate to "Versi dan channel update"),
    "Log game" to (Icons.Outlined.Description to "Catatan saat game bermasalah"),
    "Penyimpanan data" to (Icons.Outlined.Storage to "Lokasi dan ruang data"),
    "Bantuan & info" to (Icons.Outlined.Info to "Bantuan, lisensi, dan reset")
)

@Composable
private fun SettingsGroup(label: String, content: @Composable ColumnScope.() -> Unit) {
    val (icon, hint) = GROUP_STYLE.getValue(label)
    AppearanceGroup(icon, label, hint, content)
}

/**
 * Satu halaman pengaturan (satu tab). Hanya disusun bila [show]. Saat mencari, semua halaman ikut tampil dan [path]
 * (mis. "Kontrol › Sentuh") diteruskan ke baris-barisnya lewat [LocalSettingsPath], supaya hasil pencarian menyebut
 * di mana pengaturan itu berada. Di luar pencarian tidak ada yang dibaca, jadi tidak ada beban tambahan.
 */
@Composable
internal fun SettingsPage(path: String, show: Boolean, content: @Composable () -> Unit) {
    if (!show) return
    if (LocalSettingsFilter.current != null) {
        CompositionLocalProvider(LocalSettingsPath provides path, content = content)
    } else {
        content()
    }
}
