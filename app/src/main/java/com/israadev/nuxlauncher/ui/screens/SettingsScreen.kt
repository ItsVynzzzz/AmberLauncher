package com.israadev.nuxlauncher.ui.screens

import com.israadev.nuxlauncher.ui.theme.AmberUi
import com.israadev.nuxlauncher.ui.theme.AmberStyle
import com.israadev.nuxlauncher.ui.theme.AMBER_ACCENTS
import com.israadev.nuxlauncher.ui.theme.AMBER_QUICK_GRADIENT_IDS
import com.israadev.nuxlauncher.ui.theme.AMBER_QUICK_SOLID_IDS
import com.israadev.nuxlauncher.ui.theme.amberAccentFromId
import com.israadev.nuxlauncher.core.background.HomeVideo
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.ImageBitmap
import android.graphics.BitmapFactory
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import com.israadev.nuxlauncher.ui.i18n.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import com.israadev.nuxlauncher.ui.components.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.israadev.nuxlauncher.R
import com.israadev.nuxlauncher.GameActivity
import java.io.File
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
import com.israadev.nuxlauncher.core.utils.NuxVersionUtils
import com.israadev.nuxlauncher.ui.components.*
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
    var touchAttack by remember(currentSettings.touchAttackEnabled) { mutableStateOf(currentSettings.touchAttackEnabled) }
    var hotbarTouch by remember(currentSettings.hotbarTouchEnabled) { mutableStateOf(currentSettings.hotbarTouchEnabled) }
    var buttonLookDrag by remember(currentSettings.buttonLookDrag) { mutableStateOf(currentSettings.buttonLookDrag) }
    var buttonSlide by remember(currentSettings.buttonSlide) { mutableStateOf(currentSettings.buttonSlide) }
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
    var bgAnimate by remember(currentSettings.homeBgAnimate) { mutableStateOf(currentSettings.homeBgAnimate) }
    var accentId by remember(currentSettings.accentColor) { mutableStateOf(currentSettings.accentColor) }
    var uiStyleId by remember(currentSettings.uiStyle) { mutableStateOf(currentSettings.uiStyle) }
    var simpleHue by remember(currentSettings.simpleHue) { mutableIntStateOf(currentSettings.simpleHue) }
    var simpleTone by remember(currentSettings.simpleTone) { mutableIntStateOf(currentSettings.simpleTone) }
    var uiTintOn by remember(currentSettings.uiTintOn) { mutableStateOf(currentSettings.uiTintOn) }
    var outlineOn by remember(currentSettings.outlineOn) { mutableStateOf(currentSettings.outlineOn) }
    var outlineStrength by remember(currentSettings.outlineStrength) { mutableIntStateOf(currentSettings.outlineStrength) }
    var outlineFollowAccent by remember(currentSettings.outlineFollowAccent) { mutableStateOf(currentSettings.outlineFollowAccent) }
    var panelOpacityPct by remember(currentSettings.panelOpacityPct) { mutableIntStateOf(currentSettings.panelOpacityPct) }
    var bgDim by remember(currentSettings.bgDim) { mutableIntStateOf(currentSettings.bgDim) }
    var snowOn by remember(currentSettings.snowEnabled) { mutableStateOf(currentSettings.snowEnabled) }
    var uiAnim by remember(currentSettings.uiAnimations) { mutableStateOf(currentSettings.uiAnimations) }
    var homeEffect by remember(currentSettings.homeEffect) { mutableStateOf(normalizeHomeEffect(currentSettings.homeEffect)) }
    var snowAmount by remember(currentSettings.snowAmount) { mutableIntStateOf(currentSettings.snowAmount.coerceIn(10, 100)) }
    var homeSkinOn by remember(currentSettings.homeSkinPreview) { mutableStateOf(currentSettings.homeSkinPreview) }
    var desktopOn by remember(currentSettings.desktopMode) { mutableStateOf(currentSettings.desktopMode) }
    // Dua ukuran terpisah. Nilai sementara selama menggeser; baru disimpan saat jari diangkat, supaya
    // seluruh layar tidak berubah ukuran di bawah jari yang sedang menggeser penggeser UI.
    var uiScalePct by remember(currentSettings.uiScalePercent) { mutableIntStateOf(currentSettings.uiScalePercent.coerceIn(70, 130)) }
    var homeSkinScale by remember(currentSettings.homeSkinScalePercent) { mutableIntStateOf(currentSettings.homeSkinScalePercent.coerceIn(50, 130)) }
    var bgPauseOnPowerSave by remember(currentSettings.homeBgPauseOnPowerSave) { mutableStateOf(currentSettings.homeBgPauseOnPowerSave) }
    var bgSound by remember(currentSettings.homeBgSound) { mutableStateOf(currentSettings.homeBgSound) }
    var bgVolume by remember(currentSettings.homeBgVolume) { mutableIntStateOf(currentSettings.homeBgVolume) }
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
            touchAttackEnabled = touchAttack,
            hotbarTouchEnabled = hotbarTouch,
            buttonLookDrag = buttonLookDrag,
            buttonSlide = buttonSlide,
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
            homeBgAnimate = bgAnimate,
            homeBgPauseOnPowerSave = bgPauseOnPowerSave,
            homeBgSound = bgSound,
            homeBgVolume = bgVolume,
            homeAmbientEnabled = ambientOn,
            homeAmbientIntensity = ambientIntensity,
            accentColor = accentId,
            uiStyle = uiStyleId,
            simpleHue = simpleHue,
            simpleTone = simpleTone,
            uiTintOn = uiTintOn,
            outlineOn = outlineOn,
            outlineStrength = outlineStrength,
            outlineFollowAccent = outlineFollowAccent,
            panelOpacityPct = panelOpacityPct,
            bgDim = bgDim,
            snowEnabled = snowOn,
            uiAnimations = uiAnim,
            homeEffect = homeEffect,
            snowAmount = snowAmount,
            homeSkinPreview = homeSkinOn,
            desktopMode = desktopOn,
            uiScalePercent = uiScalePct,
            homeSkinScalePercent = homeSkinScale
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

    // Kategori aktif: 0 = Game, 1 = Kontrol, 2 = Tampilan, 3 = Tentang, 4 = Rust (urutan di sisi kiri: Game, Rust,
    // Kontrol, Tampilan, Tentang). Kategori yang isinya banyak dibagi lagi jadi tab; hanya halaman tab yang aktif yang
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
            Icons.Outlined.Videocam to "Rekam & Streamer",
            Icons.Outlined.Tune to "Lanjutan"
        )
    }
    val controlTabs = remember {
        listOf(
            Icons.Outlined.TouchApp to "Sentuh",
            Icons.Outlined.Keyboard to "Keyboard & mouse",
            Icons.Outlined.Gamepad to "Controller"
        )
    }
    val displayTabs = remember {
        listOf(
            Icons.Outlined.Settings to "Umum",
            Icons.Outlined.Palette to "Warna & gaya",
            Icons.Outlined.Image to "Latar & efek"
        )
    }
    val rustTabs = remember {
        listOf(
            Icons.Outlined.Memory to "Umum",
            Icons.Outlined.Layers to "Grafis & performa",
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
        Triple(3, "Tentang", Icons.Outlined.Info)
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
                    2 -> displayTabs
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
                            // Profil khusus perangkat: hanya muncul di HP yang terdaftar, di HP lain tidak menggambar apa pun.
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
                                SettingDivider()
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

                        SettingsPage("Game › Lanjutan", searching || (section == 0 && gameTab == 3)) {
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

                        // ===================== RUST =====================
                        // Pengaturan mesin Rust (Starling). Disimpan di config mesin sendiri, tidak lewat LauncherSettings.
                        if (searching || section == 4) {
                            RustSettingsLoader()
                        }
                        SettingsPage("Rust › Umum", searching || (section == 4 && rustTab == 0)) {
                            SettingsGroup("Mesin Rust") { RustStatusRows() }
                            SettingsGroup("Permainan") { RustGameRows() }
                            SettingsGroup("Layar") { RustScreenRows() }
                        }

                        SettingsPage("Rust › Grafis & performa", searching || (section == 4 && rustTab == 1)) {
                            SettingsGroup("Grafis") { RustGraphicsRows() }
                            SettingsGroup("Performa") { RustPerformanceRows() }
                        }

                        SettingsPage("Rust › Kontrol & lainnya", searching || (section == 4 && rustTab == 2)) {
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

                            SettingsGroup("Kamera dan kursor") {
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

                        SettingsPage("Kontrol › Keyboard & mouse", searching || (section == 1 && controlTab == 1)) {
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
                        }

                        SettingsPage("Kontrol › Controller", searching || (section == 1 && controlTab == 2)) {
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
                        SettingsPage("Tampilan › Umum", searching || (section == 2 && displayTab == 0)) {
                            SettingsGroup("Bahasa") {
                                SettingValueRow(
                                    title = "Bahasa",
                                    desc = "Bahasa teks di launcher. Berlaku langsung tanpa memulai ulang.",
                                    value = languageOptions.firstOrNull { it.first == appLanguage }?.second ?: "",
                                    onClick = { showLanguageDialog = true }
                                )
                            }

                            SettingsGroup("Mode Desktop") {
                                SettingSwitchRow(
                                    title = "Mode Desktop",
                                    desc = "Ganti Home dengan tampilan seperti PC: ikon instance di desktop (klik 2x untuk main, klik kanan untuk menu) dan taskbar di bawah. Cocok untuk mouse dan keyboard fisik, juga layar besar seperti tablet. Bawaan mati.",
                                    checked = desktopOn,
                                    onCheckedChange = {
                                        desktopOn = it
                                        commitSettings()
                                    }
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
                        }

                        SettingsPage("Tampilan › Warna & gaya", searching || (section == 2 && displayTab == 1)) {
                            SettingsGroup("Tema") {
                                SettingFrame("Aksen warna", "Warna tombol dan penanda terpilih di seluruh launcher. Ketuk + untuk memilih warna sendiri.") {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 10.dp)
                                    ) {
                                        SettingRowText(
                                            title = "Aksen warna",
                                            desc = "Warna tombol dan penanda terpilih di seluruh launcher. Ketuk + untuk memilih warna sendiri."
                                        )
                                        Spacer(modifier = Modifier.height(12.dp))
                                        AccentSwatchRow(
                                            accents = AMBER_ACCENTS.filter { it.id in AMBER_QUICK_SOLID_IDS },
                                            selectedId = accentId,
                                            gradient = false,
                                            onPick = { id ->
                                                accentId = id
                                                AmberUi.setAccent(id)
                                                commitSettings()
                                            }
                                        )
                                        Text(
                                            text = "Gradient halus",
                                            color = AmberUi.TextDim,
                                            fontSize = 12.sp,
                                            modifier = Modifier.padding(top = 4.dp, bottom = 10.dp)
                                        )
                                        AccentSwatchRow(
                                            accents = AMBER_ACCENTS.filter { it.id in AMBER_QUICK_GRADIENT_IDS },
                                            selectedId = accentId,
                                            gradient = true,
                                            onPick = { id ->
                                                accentId = id
                                                AmberUi.setAccent(id)
                                                commitSettings()
                                            }
                                        )
                                        Text(
                                            text = amberAccentFromId(accentId).label,
                                            color = AmberUi.TextDim,
                                            fontSize = 12.sp,
                                            modifier = Modifier.padding(top = 6.dp)
                                        )
                                    }
                                }
                                SettingDivider()
                                SettingChoiceRow(
                                    title = "Gaya tampilan",
                                    desc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                        "Default memakai tema AmberLauncher sendiri. Liquid Glass memburamkan latar di belakang panel dan tombol."
                                    } else {
                                        "Liquid Glass butuh Android 12 ke atas, di HP ini otomatis memakai Default."
                                    },
                                    options = AmberStyle.entries.map { it.id to it.label },
                                    selected = AmberStyle.fromId(uiStyleId).id,
                                    onSelect = {
                                        uiStyleId = it
                                        AmberUi.setStyle(it)
                                        commitSettings()
                                    }
                                )
                                SettingDivider()
                                SettingFrame("Warna UI", "Warna panel, tepi, dan kartu. Hitam adalah tampilan bawaan; ketuk + untuk memilih warna sendiri.") {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 10.dp)
                                    ) {
                                        SettingRowText(
                                            title = "Warna UI",
                                            desc = "Warna panel, tepi, dan kartu. Hitam adalah tampilan bawaan; ketuk + untuk memilih warna sendiri."
                                        )
                                        Spacer(modifier = Modifier.height(12.dp))
                                        UiTintSwatchRow(
                                            presets = UI_TINT_PRESETS,
                                            tintOn = uiTintOn,
                                            hue = simpleHue,
                                            tone = simpleTone,
                                            onBlack = {
                                                uiTintOn = false
                                                AmberUi.setTint(false, simpleHue, simpleTone)
                                                commitSettings()
                                            },
                                            onPick = { h, t ->
                                                uiTintOn = true
                                                simpleHue = h
                                                simpleTone = t
                                                AmberUi.setTint(true, h, t)
                                                commitSettings()
                                            }
                                        )
                                        Text(
                                            text = uiTintLabel(UI_TINT_PRESETS, uiTintOn, simpleHue, simpleTone),
                                            color = AmberUi.TextDim,
                                            fontSize = 12.sp,
                                            modifier = Modifier.padding(top = 6.dp)
                                        )
                                    }
                                }
                                if (uiTintOn) {
                                    SettingDivider()
                                    SettingSliderRow(
                                        title = "Kepekatan warna",
                                        desc = "Geser ke kiri untuk abu-abu netral, ke kanan untuk warna yang lebih kuat.",
                                        valueText = "$simpleTone%",
                                        value = simpleTone.toFloat(),
                                        valueRange = 0f..100f,
                                        steps = 19,
                                        onValueChange = { simpleTone = it.roundToInt().coerceIn(0, 100) },
                                        onValueChangeFinished = {
                                            AmberUi.setTint(uiTintOn, simpleHue, simpleTone)
                                            commitSettings()
                                        }
                                    )
                                }
                            }

                            SettingsGroup("Tepi dan panel") {
                                SettingSwitchRow(
                                    title = "Tepi panel",
                                    desc = "Garis tipis di sekeliling panel, kartu, dan tombol. Matikan untuk tampilan yang lebih polos.",
                                    checked = outlineOn,
                                    onCheckedChange = {
                                        outlineOn = it
                                        AmberUi.setOutline(outlineOn, outlineStrength, outlineFollowAccent)
                                        commitSettings()
                                    }
                                )
                                if (outlineOn) {
                                    SettingDivider()
                                    SettingSliderRow(
                                        title = "Kekuatan tepi",
                                        desc = "Seberapa jelas garis tepi terlihat. 100% adalah bawaan.",
                                        valueText = "$outlineStrength%",
                                        value = outlineStrength.toFloat(),
                                        valueRange = 30f..200f,
                                        steps = 16,
                                        onValueChange = { outlineStrength = it.roundToInt().coerceIn(30, 200) },
                                        onValueChangeFinished = {
                                            AmberUi.setOutline(outlineOn, outlineStrength, outlineFollowAccent)
                                            commitSettings()
                                        }
                                    )
                                    SettingDivider()
                                    SettingSwitchRow(
                                        title = "Tepi ikut warna aksen",
                                        desc = "Garis tepi memakai warna aksen, bukan putih tipis.",
                                        checked = outlineFollowAccent,
                                        onCheckedChange = {
                                            outlineFollowAccent = it
                                            AmberUi.setOutline(outlineOn, outlineStrength, outlineFollowAccent)
                                            commitSettings()
                                        }
                                    )
                                }
                                SettingDivider()
                                SettingSliderRow(
                                    title = "Kepekatan panel",
                                    desc = "Seberapa pekat latar panel dan kartu. 100% adalah bawaan; turunkan agar wallpaper lebih terlihat.",
                                    valueText = "$panelOpacityPct%",
                                    value = panelOpacityPct.toFloat(),
                                    valueRange = 60f..140f,
                                    steps = 7,
                                    onValueChange = { panelOpacityPct = it.roundToInt().coerceIn(60, 140) },
                                    onValueChangeFinished = {
                                        AmberUi.setPanelOpacity(panelOpacityPct)
                                        commitSettings()
                                    }
                                )
                            }

                            SettingsGroup("Ukuran") {
                                SettingSliderRow(
                                    title = "Ukuran UI",
                                    desc = "Perbesar atau perkecil seluruh tampilan launcher (menu, tombol, dan teks). Bawaan 100%. Di layar sempit batas atasnya turun sendiri supaya tombol tidak terpotong.",
                                    valueText = "$uiScalePct%",
                                    value = uiScalePct.toFloat(),
                                    valueRange = 70f..130f,
                                    steps = 11,
                                    onValueChange = { uiScalePct = it.roundToInt().coerceIn(70, 130) },
                                    onValueChangeFinished = { commitSettings() }
                                )
                            }
                        }

                        SettingsPage("Tampilan › Latar & efek", searching || (section == 2 && displayTab == 2)) {
                            SettingsGroup("Latar") {
                                SettingBackgroundRow(onChange = onChangeBackground)
                                SettingDivider()
                                SettingSliderRow(
                                    title = "Redupkan latar",
                                    desc = "Seberapa gelap latar di layar selain Home.",
                                    valueText = "$bgDim%",
                                    value = bgDim.toFloat(),
                                    valueRange = 0f..100f,
                                    steps = 19,
                                    onValueChange = {
                                        bgDim = it.roundToInt().coerceIn(0, 100)
                                        commitSettings()
                                    }
                                )
                                SettingDivider()
                            SettingSwitchRow(
                                title = "Gerakkan GIF dan video",
                                desc = "Matikan untuk menampilkan gambar diam saja. Paling hemat baterai dan RAM.",
                                checked = bgAnimate,
                                onCheckedChange = {
                                    bgAnimate = it
                                    commitSettings()
                                }
                            )
                            SettingDivider()
                            SettingSwitchRow(
                                title = "Jeda saat Hemat Baterai",
                                desc = "GIF dan video berhenti otomatis selama mode Hemat Baterai HP menyala.",
                                checked = bgPauseOnPowerSave,
                                onCheckedChange = {
                                    bgPauseOnPowerSave = it
                                    commitSettings()
                                }
                            )
                            SettingDivider()
                            SettingSwitchRow(
                                title = "Suara video",
                                desc = "Bawaan mati. Otomatis bisu bila aplikasi lain sedang memutar musik.",
                                checked = bgSound,
                                onCheckedChange = {
                                    bgSound = it
                                    commitSettings()
                                }
                            )
                            if (bgSound) {
                                SettingDivider()
                                SettingSliderRow(
                                    title = "Volume video",
                                    valueText = "$bgVolume%",
                                    value = bgVolume.toFloat(),
                                    valueRange = 0f..100f,
                                    steps = 19,
                                    onValueChange = {
                                        bgVolume = it.roundToInt().coerceIn(0, 100)
                                        commitSettings()
                                    }
                                )
                            }
                            }

                            SettingsGroup("Efek") {
                                SettingSwitchRow(
                                    title = "Pratinjau skin di Home",
                                    desc = "Figur skin diam di kanan Home. Geser kiri-kanan untuk memutarnya. Matikan bila HP terasa berat.",
                                    checked = homeSkinOn,
                                    onCheckedChange = {
                                        homeSkinOn = it
                                        commitSettings()
                                    }
                                )
                                if (homeSkinOn) {
                                    SettingDivider()
                                    SettingSliderRow(
                                        title = "Ukuran skin di Home",
                                        desc = "Besar figur skin di Home saja, terpisah dari Ukuran UI. Bawaan 100%.",
                                        valueText = "$homeSkinScale%",
                                        value = homeSkinScale.toFloat(),
                                        valueRange = 50f..130f,
                                        steps = 15,
                                        onValueChange = { homeSkinScale = it.roundToInt().coerceIn(50, 130) },
                                        onValueChangeFinished = { commitSettings() }
                                    )
                                }
                                SettingDivider()
                                SettingSwitchRow(
                                    title = "Efek di beranda",
                                    desc = "Partikel yang turun atau melayang di Beranda dan layar lain: salju, sakura, daun, hujan, dan lainnya. Bawaan mati.",
                                    checked = snowOn,
                                    onCheckedChange = {
                                        snowOn = it
                                        commitSettings()
                                    }
                                )
                                SettingDivider()
                                SettingSwitchRow(
                                    title = "Animasi antarmuka",
                                    desc = "Gerak halus saat pindah layar, membuka dialog, dan menekan tombol. Matiin kalo kamu merasa lag atau patah-patah.",
                                    checked = uiAnim,
                                    onCheckedChange = {
                                        uiAnim = it
                                        commitSettings()
                                    }
                                )
                                if (snowOn) {
                                    SettingDivider()
                                    SettingChoiceRow(
                                        title = "Jenis efek",
                                        desc = "Pilih yang cocok dengan wallpaper-mu. Sakura dan daun cocok untuk pemandangan, kunang-kunang dan kilau bintang untuk wallpaper gelap, hujan dan gelembung untuk suasana sejuk.",
                                        options = HomeEffectChoices,
                                        selected = homeEffect,
                                        onSelect = {
                                            homeEffect = it
                                            commitSettings()
                                        }
                                    )
                                    if (homeEffect == HOME_EFFECT_SNOW) {
                                        // Tanpa tombol saklar baru: hiasan Natal ikut efek Salju. Tombol "Putar ulang" hanya untuk
                                        // melihat lagi sambutan Natal (suara + animasi tema baru).
                                        SettingDivider()
                                        SettingActionRow(
                                            title = "Hiasan Natal",
                                            desc = "Di bulan Desember, efek Salju dilengkapi salju yang menumpuk di tepi UI, pohon Natal mini, dan rangkaian lampu berkelip.",
                                            actionLabel = "Putar ulang",
                                            onClick = { ChristmasWelcomeState.replay() }
                                        )
                                    }
                                    SettingDivider()
                                    SettingSliderRow(
                                        title = "Jumlah efek",
                                        valueText = "$snowAmount%",
                                        value = snowAmount.toFloat(),
                                        valueRange = 10f..100f,
                                        steps = 8,
                                        onValueChange = {
                                            snowAmount = it.roundToInt().coerceIn(10, 100)
                                            commitSettings()
                                        }
                                    )
                                }
                            }
                        }

                        // ===================== TENTANG =====================
                        SettingsPage("Tentang", searching || section == 3) {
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
                            SettingsGroup("Aplikasi") {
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
                        touchAttack = reset.touchAttackEnabled
                        hotbarTouch = reset.hotbarTouchEnabled
                        buttonLookDrag = reset.buttonLookDrag
                        buttonSlide = reset.buttonSlide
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
                        bgAnimate = reset.homeBgAnimate
                        bgPauseOnPowerSave = reset.homeBgPauseOnPowerSave
                        bgSound = reset.homeBgSound
                        bgVolume = reset.homeBgVolume
                        ambientOn = reset.homeAmbientEnabled
                        ambientIntensity = reset.homeAmbientIntensity
                        accentId = reset.accentColor
                        uiStyleId = reset.uiStyle
                        simpleHue = reset.simpleHue
                        simpleTone = reset.simpleTone
                        uiTintOn = reset.uiTintOn
                        outlineOn = reset.outlineOn
                        outlineStrength = reset.outlineStrength
                        outlineFollowAccent = reset.outlineFollowAccent
                        panelOpacityPct = reset.panelOpacityPct
                        bgDim = reset.bgDim
                        snowOn = reset.snowEnabled
                        uiAnim = reset.uiAnimations
                        homeEffect = normalizeHomeEffect(reset.homeEffect)
                        snowAmount = reset.snowAmount
                        homeSkinOn = reset.homeSkinPreview
                        desktopOn = reset.desktopMode
                        uiScalePct = reset.uiScalePercent
                        homeSkinScale = reset.homeSkinScalePercent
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


        // Renderer Selection Dialog (Landscape Optimized with NuxDialog)
        if (showRendererDialog) {
            // Pindai plugin di thread latar; daftar langsung tampil dan diperbarui setelah selesai.
            LaunchedEffect(Unit) {
                withContext(Dispatchers.IO) {
                    try { NuxRendererPluginManager.scanPlugins(context) } catch (_: Throwable) {}
                }
                rendererListTick++
            }
            val rendererList = remember(rendererListTick) { NuxRendererRegistry.availableRenderers }
            NuxDialog(
                onDismissRequest = { showRendererDialog = false },
                modifier = Modifier.fillMaxWidth(0.72f),
                fillMaxHeight = true
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.Layers,
                                contentDescription = null,
                                tint = NuxColors.SageGreen,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "PILIH RENDERER GRAFIK",
                                    fontWeight = FontWeight.Black,
                                    fontSize = 13.sp,
                                    color = NuxColors.DarkGray
                                )
                                Text(
                                    text = "Sesuaikan backend grafis dengan Minecraft & GPU perangkat",
                                    fontSize = 9.5.sp,
                                    color = NuxColors.GrayNeutral
                                )
                            }
                        }
                        IconButton(
                            onClick = { showRendererDialog = false },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Tutup",
                                tint = NuxColors.DarkGray,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Scrollable Renderer List
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(rendererList) { rendererItem ->
                            val isSelected = selectedRenderer.equals(rendererItem.id, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(
                                        if (isSelected) NuxColors.YellowPale else NuxColors.SurfaceInput
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = if (isSelected) NuxColors.MintGreen else NuxColors.CardBorder,
                                        shape = RoundedCornerShape(6.dp)
                                    )
                                    .clickable {
                                        selectedRenderer = rendererItem.id
                                        commitSettings()
                                        showRendererDialog = false
                                        Toast.makeText(context, "Renderer diubah ke: ${rendererItem.displayName}", Toast.LENGTH_SHORT).show()
                                    }
                                    .padding(8.dp)
                            ) {
                                Column {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            RadioButton(
                                                selected = isSelected,
                                                onClick = {
                                                    selectedRenderer = rendererItem.id
                                                    commitSettings()
                                                    showRendererDialog = false
                                                    Toast.makeText(context, "Renderer diubah ke: ${rendererItem.displayName}", Toast.LENGTH_SHORT).show()
                                                },
                                                colors = RadioButtonDefaults.colors(
                                                    selectedColor = NuxColors.ForestGreen,
                                                    unselectedColor = NuxColors.GrayNeutral
                                                ),
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = rendererItem.displayName,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.sp,
                                                color = if (isSelected) NuxColors.SageGreen else NuxColors.DarkGray
                                            )
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            if (rendererItem.isConfigurable) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(22.dp)
                                                        .clip(RoundedCornerShape(4.dp))
                                                        .background(NuxColors.SurfaceElevated)
                                                        .border(1.dp, NuxColors.CardBorder, RoundedCornerShape(4.dp))
                                                        .clickable {
                                                            selectedConfigRenderer = rendererItem
                                                            showRendererDialog = false
                                                            showRendererConfigDialog = true
                                                        },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Settings,
                                                        contentDescription = Tr.t("Konfigurasi ${rendererItem.displayName}"),
                                                        tint = NuxColors.SageGreen,
                                                        modifier = Modifier.size(13.dp)
                                                    )
                                                }
                                                Spacer(modifier = Modifier.width(6.dp))
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .background(
                                                        if (isSelected) NuxColors.ForestGreen else NuxColors.SurfaceElevated,
                                                        RoundedCornerShape(4.dp)
                                                    )
                                                    .border(NuxSizes.BorderWidth, NuxColors.CardBorder, RoundedCornerShape(4.dp))
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = rendererItem.badge,
                                                    fontSize = 8.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isSelected) NuxColors.Ink else NuxColors.GrayNeutral
                                                )
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = rendererItem.summary,
                                        fontSize = 9.5.sp,
                                        color = NuxColors.GrayNeutral,
                                        lineHeight = 12.sp,
                                        modifier = Modifier.padding(start = 24.dp)
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "Kesesuaian: ${rendererItem.compatibility}",
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = NuxColors.SageGreen,
                                        modifier = Modifier.padding(start = 24.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        NuxButton(
                            onClick = { showRendererDialog = false },
                            modifier = Modifier.height(30.dp),
                            backgroundColor = NuxColors.SurfaceInput,
                            contentColor = NuxColors.DarkGray,
                            cornerRadius = 6.dp
                        ) {
                            Text("TUTUP", fontWeight = FontWeight.Bold, fontSize = 10.sp)
                        }
                    }
                }
            }
        }
    }

    // Adreno GPU Warning Dialog (Persis seperti Zalith)
    if (showAdrenoWarningDialog) {
        androidx.compose.ui.window.Dialog(onDismissRequest = { showAdrenoWarningDialog = false }) {
            GamepadWindowHook()
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.75f))
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                NuxCard(
                    modifier = Modifier
                        .width(420.dp)
                        .wrapContentHeight(),
                    backgroundColor = NuxColors.SurfaceElevated,
                    borderColor = NuxColors.DarkGray.copy(alpha = 0.40f),
                    cornerRadius = NuxSizes.CornerRadiusLarge,
                    fillMaxHeight = false
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("⚠️", fontSize = 16.sp)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "PERINGATAN DRIVER ADRENO",
                                color = NuxColors.AmberDark,
                                fontWeight = FontWeight.Black,
                                fontSize = 13.sp
                            )
                        }
                        Text(
                            text = "Launcher mendeteksi perangkatmu menggunakan GPU Adreno. Mengaktifkan opsi ini dapat menyebabkan perender Zink tidak berfungsi atau crash. Apakah Anda yakin ingin mengaktifkannya?",
                            color = NuxColors.GrayNeutral,
                            fontSize = 11.sp,
                            lineHeight = 16.sp
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                NuxButton(
                                    onClick = {
                                        zinkPreferSystemDriver = false
                                        commitSettings()
                                        showAdrenoWarningDialog = false
                                    },
                                    backgroundColor = NuxColors.SurfaceInput,
                                    contentColor = NuxColors.DarkGray,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        "BATAL",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                            Box(modifier = Modifier.weight(1f)) {
                                NuxButton(
                                    onClick = {
                                        zinkPreferSystemDriver = true
                                        commitSettings()
                                        showAdrenoWarningDialog = false
                                    },
                                    backgroundColor = NuxColors.Amber,
                                    contentColor = Color.Black,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        "AKTIFKAN",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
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

/** Satu kelompok pengaturan: judul kecil + kartu panjang. Saat mencari, baris tampil sendiri-sendiri. */
@Composable
private fun SettingsGroup(label: String, content: @Composable ColumnScope.() -> Unit) {
    if (LocalSettingsFilter.current != null) {
        Column(content = content)
    } else {
        AmberSectionLabel(label)
        AmberCard(content = content)
    }
}

/**
 * Satu halaman pengaturan (satu tab). Hanya disusun bila [show]. Saat mencari, semua halaman ikut tampil dan [path]
 * (mis. "Kontrol › Sentuh") diteruskan ke baris-barisnya lewat [LocalSettingsPath], supaya hasil pencarian menyebut
 * di mana pengaturan itu berada. Di luar pencarian tidak ada yang dibaca, jadi tidak ada beban tambahan.
 */
@Composable
private fun SettingsPage(path: String, show: Boolean, content: @Composable () -> Unit) {
    if (!show) return
    if (LocalSettingsFilter.current != null) {
        CompositionLocalProvider(LocalSettingsPath provides path, content = content)
    } else {
        content()
    }
}

/** Baris latar: pratinjau kecil latar saat ini, keterangan, dan tombol Ganti latar. */
@Composable
private fun SettingBackgroundRow(onChange: () -> Unit) {
    val context = LocalContext.current
    val thumbState = produceState<ImageBitmap?>(initialValue = null) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val video = HomeVideo.file(context)
                val still = File(context.filesDir, "home_bg")
                val bmp: Bitmap? = if (video.exists() && video.length() > 0) {
                    val retriever = MediaMetadataRetriever()
                    try {
                        retriever.setDataSource(video.absolutePath)
                        retriever.getFrameAtTime(0)
                    } finally {
                        retriever.release()
                    }
                } else if (still.exists() && still.length() > 0) {
                    BitmapFactory.decodeFile(still.absolutePath, BitmapFactory.Options().apply { inSampleSize = 4 })
                } else null
                bmp?.asImageBitmap()
            }.getOrNull()
        }
    }
    val thumb = thumbState.value
    val shape = RoundedCornerShape(14.dp)
    SettingFrame("Latar", "Foto, GIF, atau video") {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(132.dp)
                    .height(80.dp)
                    .clip(shape)
                    .border(1.dp, AmberUi.OutlineStrong, shape)
            ) {
                if (thumb != null) {
                    Image(
                        bitmap = thumb,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Image(
                        painter = painterResource(id = com.israadev.nuxlauncher.R.drawable.mc_hero_bg),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Latar",
                    color = AmberUi.Text,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
                Text(
                    text = "Foto, GIF, atau video",
                    color = AmberUi.TextDim,
                    fontSize = 13.sp
                )
                Spacer(modifier = Modifier.height(8.dp))
                AmberPillButton(
                    text = "Ganti latar",
                    icon = Icons.Outlined.Image,
                    filled = false,
                    onClick = onChange
                )
            }
        }
    }
}
