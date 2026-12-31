package com.israadev.nuxlauncher.ui.screens

import com.israadev.nuxlauncher.ui.components.amberPress
import com.israadev.nuxlauncher.ui.components.amberEnter
import androidx.compose.runtime.key
import com.israadev.nuxlauncher.ui.theme.AmberGlassKind
import com.israadev.nuxlauncher.ui.theme.amberGlass
import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.widget.ImageView
import com.israadev.nuxlauncher.ui.i18n.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.offset
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import com.israadev.nuxlauncher.ui.theme.AmberUi
import com.israadev.nuxlauncher.ui.theme.LocalNuxScale
import androidx.compose.animation.slideInVertically
import androidx.compose.material.icons.filled.KeyboardArrowUp
import com.israadev.nuxlauncher.ui.theme.rememberCameraSideInsets
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalDensity
import com.israadev.nuxlauncher.ui.theme.AmberStyle
import com.israadev.nuxlauncher.ui.theme.LocalGlassBackdrop
import com.israadev.nuxlauncher.ui.theme.amberScrimBrush
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable as scrimClickable
import com.israadev.nuxlauncher.ui.components.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import com.israadev.nuxlauncher.ui.i18n.Text
import com.israadev.nuxlauncher.ui.i18n.Tr
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import com.israadev.nuxlauncher.core.download.InstallSession
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.israadev.nuxlauncher.R
import com.israadev.nuxlauncher.core.account.AccountManager
import com.israadev.nuxlauncher.core.background.BgImportResult
import com.israadev.nuxlauncher.core.background.HomeVideo
import com.israadev.nuxlauncher.core.crash.CrashManager
import com.israadev.nuxlauncher.core.download.MinecraftDownloader
import com.israadev.nuxlauncher.core.horizon.StarlingEngine
import com.israadev.nuxlauncher.core.horizon.StarlingFiles
import com.israadev.nuxlauncher.core.instance.InstanceManager
import com.israadev.nuxlauncher.core.launch.GameLauncher
import com.israadev.nuxlauncher.core.modpack.ModpackStaging
import com.israadev.nuxlauncher.core.mods.NuxAddonImportManager
import com.israadev.nuxlauncher.core.mods.NuxModManager
import com.israadev.nuxlauncher.core.models.Instance
import com.israadev.nuxlauncher.core.models.UserAccount
import com.israadev.nuxlauncher.core.renderer.NuxRendererInfo
import com.israadev.nuxlauncher.core.renderer.NuxRendererRegistry
import com.israadev.nuxlauncher.core.runtime.JavaRuntimeManager
import com.israadev.nuxlauncher.core.settings.SettingsManager
import com.israadev.nuxlauncher.ui.components.AmbientGlow
import com.israadev.nuxlauncher.ui.components.AmbientSampler
import com.israadev.nuxlauncher.ui.components.AmbientState
import com.israadev.nuxlauncher.ui.components.HomeInfo
import com.israadev.nuxlauncher.ui.components.NametagStyle
import com.israadev.nuxlauncher.ui.components.nametagStyleOf
import com.israadev.nuxlauncher.ui.components.HomeVideoLayer
import com.israadev.nuxlauncher.core.seasonal.ChristmasSeason
import com.israadev.nuxlauncher.ui.components.ChristmasGarlandLayer
import com.israadev.nuxlauncher.ui.components.LocalChristmasDecor
import com.israadev.nuxlauncher.ui.components.ChristmasMiniTree
import com.israadev.nuxlauncher.ui.components.snowCap
import com.israadev.nuxlauncher.ui.components.HOME_EFFECT_SNOW
import com.israadev.nuxlauncher.ui.components.HomeEffectBackLayer
import com.israadev.nuxlauncher.ui.components.HomeEffectFrontLayer
import com.israadev.nuxlauncher.ui.components.normalizeHomeEffect
import com.israadev.nuxlauncher.ui.components.NuxButton
import com.israadev.nuxlauncher.ui.components.AmberAlert
import com.israadev.nuxlauncher.ui.components.AmberButton
import com.israadev.nuxlauncher.ui.components.AmberButtonStyle
import com.israadev.nuxlauncher.ui.components.NuxDialog
import com.israadev.nuxlauncher.ui.theme.Amber
import com.israadev.nuxlauncher.ui.components.NUX_NAV_ITEMS
import com.israadev.nuxlauncher.ui.components.rememberIsResumed
import com.israadev.nuxlauncher.ui.components.rememberPowerSaveMode
import com.israadev.nuxlauncher.ui.dialogs.AmberErrorDialog
import com.israadev.nuxlauncher.ui.dialogs.NuxAboutDialog
import com.israadev.nuxlauncher.ui.dialogs.NuxAddonImportDialog
import com.israadev.nuxlauncher.ui.dialogs.NuxCrashDialog
import com.israadev.nuxlauncher.ui.dialogs.NuxDeleteInstanceDialog
import com.israadev.nuxlauncher.ui.dialogs.NuxDownloadProgressDialog
import com.israadev.nuxlauncher.ui.dialogs.NuxEditInstanceDialog
import com.israadev.nuxlauncher.ui.dialogs.NuxInstancePickerDialog
import com.israadev.nuxlauncher.ui.dialogs.NuxRendererWarningDialog
import com.israadev.nuxlauncher.ui.theme.NuxColors
import com.israadev.nuxlauncher.ui.theme.NuxReadable
import com.israadev.nuxlauncher.ui.theme.NuxSizes
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun DashboardScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var currentTab by remember { mutableStateOf("home") }
    // Jenis addon yang dibuka di halaman Mod dan tab tujuan tombol kembali
    // (dari Home = Home, dari layar kelola konten = layar kelola konten).
    var modsInitialType by remember { mutableStateOf("mods") }
    var modsBackTab by remember { mutableStateOf("home") }
    // Home Panel sedang diatur tata letaknya (dibuka dari Pengaturan > Tampilan); batal bila pindah ke layar lain.
    var editPanelLayout by remember { mutableStateOf(false) }
    var guiBackTab by remember { mutableStateOf("settings") }
    LaunchedEffect(currentTab) { if (currentTab != "home") editPanelLayout = false }

    // Tombol Back sistem, gestur Back, dan tombol B gamepad: dari layar mana pun kembali ke layar asalnya
    // (sama dengan panah kembali di tiap layar), bukan menutup launcher. Di Home Back tetap keluar seperti biasa.
    BackHandler(enabled = currentTab != "home") {
        currentTab = when (currentTab) {
            "gui_editor" -> guiBackTab
            "mods" -> modsBackTab
            else -> "home"
        }
    }

    // Controller: LB/RB berpindah antar tab (Home, Akun, Mod, Pengaturan).
    DisposableEffect(Unit) {
        val ids = NUX_NAV_ITEMS.map { it.id }
        val listener: (Int) -> Unit = { step ->
            val index = ids.indexOf(currentTab)
            if (index >= 0) currentTab = ids[(index + step + ids.size) % ids.size]
        }
        com.israadev.nuxlauncher.core.controls.GamepadNav.bumperListener = listener
        onDispose {
            if (com.israadev.nuxlauncher.core.controls.GamepadNav.bumperListener === listener) {
                com.israadev.nuxlauncher.core.controls.GamepadNav.bumperListener = null
            }
        }
    }

    val activeCrash by CrashManager.activeCrash.collectAsState()

    val instances by InstanceManager.instances.collectAsState()
    val selectedInstance by InstanceManager.selectedInstance.collectAsState()
    val currentAccount by AccountManager.currentAccount.collectAsState()
    val launcherSettings by SettingsManager.settings.collectAsState()

    var showEditInstanceDialog by remember { mutableStateOf(false) }
    var showInstancePicker by remember { mutableStateOf(false) }
    var instanceToDelete by remember { mutableStateOf<Instance?>(null) }
    var pendingLaunchInstance by remember { mutableStateOf<Instance?>(null) }
    var unsupportedRendererInfo by remember { mutableStateOf<NuxRendererInfo?>(null) }
    var showAboutDialog by remember { mutableStateOf(false) }
    val pendingImport by NuxAddonImportManager.pendingImport.collectAsState()

    // Status pemasangan dipegang InstallSession (hidup selama proses), bukan layar ini, supaya unduhan yang sedang
    // berjalan tidak ikut batal bila Beranda keluar dari komposisi atau Activity dibuat ulang. Layar hanya mengamatinya.
    val isDownloading = InstallSession.active
    // Kemajuan dibaca hanya oleh dialog unduhan, sehingga tiap kemajuan tidak menggambar ulang seluruh layar Home.
    val dl = InstallSession.progress

    // Latar belakang Home yang bisa diganti (foto, GIF, atau video dari galeri). Untuk video,
    // bgFile berisi satu bingkai diam (poster) dan videonya disimpan terpisah di bgVideoFile.
    val bgFile = remember { File(context.filesDir, BG_FILE_NAME) }
    val bgVideoFile = remember { HomeVideo.file(context) }
    var hasCustomBg by remember { mutableStateOf(bgFile.exists()) }
    var hasVideoBg by remember { mutableStateOf(bgFile.exists() && bgVideoFile.exists()) }
    var bgVersion by remember { mutableIntStateOf(0) }
    var showBgDialog by remember { mutableStateOf(false) }

    // Animasi latar (GIF/video) boleh jalan atau tidak, plus suara video dan cahaya ambient.
    val powerSave = rememberPowerSaveMode()
    val animateBackground = launcherSettings.homeBgAnimate &&
        !(launcherSettings.homeBgPauseOnPowerSave && powerSave)
    val videoVolume = if (launcherSettings.homeBgSound) {
        val p = launcherSettings.homeBgVolume.coerceIn(0, 100) / 100f
        p * p
    } else {
        0f
    }

    val pickBackground = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            Toast.makeText(context, "Memproses berkas...", Toast.LENGTH_SHORT).show()
            scope.launch {
                val result = withContext(Dispatchers.IO) { importMedia(context, uri, bgFile, bgVideoFile) }
                when (result) {
                    BgImportResult.IMAGE, BgImportResult.VIDEO -> {
                        hasCustomBg = bgFile.exists()
                        hasVideoBg = bgVideoFile.exists()
                        bgVersion++
                        WallpaperStamp.value++
                        val msg = if (result == BgImportResult.VIDEO) {
                            "Video dipasang sebagai latar. Suara dan ambient diatur di Pengaturan > Tampilan > Latar & efek"
                        } else {
                            "Latar belakang diganti"
                        }
                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    }
                    BgImportResult.TOO_BIG -> Toast.makeText(
                        context,
                        "Terlalu besar: foto atau GIF maksimal 30 MB",
                        Toast.LENGTH_LONG
                    ).show()
                    BgImportResult.NO_SPACE -> Toast.makeText(
                        context,
                        "Ruang penyimpanan HP tidak cukup untuk video ini",
                        Toast.LENGTH_LONG
                    ).show()
                    BgImportResult.UNSUPPORTED -> Toast.makeText(
                        context,
                        "Berkas tidak bisa dipakai. HP ini tidak bisa membaca atau memutar berkas itu (codec atau format belum didukung perangkat)",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    // Status unduhan instance terpilih: dihitung ulang hanya saat instance berganti
    // atau saat proses unduh selesai (hindari cek file di tiap recomposition).
    val isInstanceReady = remember(selectedInstance, isDownloading) {
        selectedInstance?.let { isInstanceReadyToPlay(context, it) } ?: false
    }

    // Pasang instance: siapkan Java, lalu unduh client, library, dan aset game. Dipakai tombol UNDUH
    // dan dipanggil otomatis begitu instance baru dibuat, supaya mod tidak lagi ditaruh sebelum
    // instance terpasang. Dialog unduhan memblokir layar sampai selesai atau dibatalkan.
    //
    // Instance dari modpack (layar Buat Instance): [packFile] adalah modpack yang baru dipilih. Berkasnya
    // disimpan dulu di folder instance sebagai penanda "isi modpack belum terpasang"; setelah game dan loader
    // terpasang, isinya dipasang, lalu penanda dihapus. Bila terputus atau dibatalkan, tombol UNDUH melanjutkan
    // dari penanda itu dengan [packFile] kosong.
    fun installInstance(inst: Instance, packFile: File? = null, packName: String = "") {
        val targetRuntime = JavaRuntimeManager.getRecommendedRuntime(inst.mcVersion)
        val runtimeMessage = "Menyiapkan OpenJDK (${JavaRuntimeManager.getRuntimeDisplayName(targetRuntime)})..."
        // Context aplikasi: pemasangan berjalan di luar layar ini dan tidak boleh menahan Activity di memori.
        val appContext = context.applicationContext
        InstallSession.start(appContext, inst.name, runtimeMessage) {
            if (packFile != null) {
                dl.message = "Menyimpan modpack..."
                val saved = withContext(Dispatchers.IO) {
                    runCatching { ModpackStaging.stage(InstanceManager.getInstanceDir(appContext, inst), packFile, packName) }
                }
                if (!isActive) return@start
                if (saved.isFailure) {
                    // Tanpa penanda modpack-nya akan hilang diam-diam: batalkan instance ini seluruhnya
                    InstanceManager.deleteInstance(appContext, inst.id)
                    Toast.makeText(
                        appContext,
                        "Gagal menyimpan modpack: ${saved.exceptionOrNull()?.localizedMessage}. Instance dibatalkan.",
                        Toast.LENGTH_LONG
                    ).show()
                    return@start
                }
                dl.message = runtimeMessage
            }

            JavaRuntimeManager.extractRuntime(appContext, targetRuntime) { p, msg ->
                dl.progress = p
                dl.message = msg
            }
            // Dibatalkan lewat tombol Batal: layar sudah dikembalikan oleh pemanggil, jangan disentuh lagi.
            if (!isActive) return@start

            val res = MinecraftDownloader(appContext).downloadInstance(inst) { p, msg ->
                dl.progress = p
                dl.message = msg
            }
            if (!isActive) return@start
            // Salin LWJGL di latar sekarang (sekali per versi) supaya PLAY pertama tidak menunggu salinan puluhan MB
            if (res.isSuccess) GameLauncher.prewarm(appContext, inst)

            // Game dan loader sudah terpasang; bila ada modpack yang menunggu, pasang isinya sekarang
            val instDir = InstanceManager.getInstanceDir(appContext, inst)
            val waiting = if (res.isSuccess) ModpackStaging.pending(instDir) else null
            val packRes = if (waiting != null) {
                dl.progress = 0f
                dl.message = "Memasang modpack..."
                NuxModManager.installStagedModpack(appContext, inst, waiting) { text, cur, total ->
                    dl.message = text
                    if (total > 0) dl.progress = (cur.toFloat() / total).coerceIn(0f, 1f)
                }
            } else {
                null
            }
            if (!isActive) return@start

            val packReport = packRes?.getOrNull()
            // Penanda dihapus hanya bila semuanya terpasang; kalau tidak, UNDUH mengulang dan melengkapi
            if (packReport != null && packReport.failed == 0) ModpackStaging.clear(instDir)

            when {
                !res.isSuccess -> InstallSession.reportFailure(
                    "Gagal memasang ${inst.name}", res.exceptionOrNull(), retryInstanceId = inst.id
                )
                packRes == null -> Toast.makeText(
                    appContext, "Instalasi selesai! Tekan PLAY untuk bermain.", Toast.LENGTH_SHORT
                ).show()
                packRes.isFailure -> Toast.makeText(
                    appContext,
                    "Game terpasang, tapi modpack gagal: ${packRes.exceptionOrNull()?.localizedMessage}. Tekan UNDUH untuk mencoba lagi.",
                    Toast.LENGTH_LONG
                ).show()
                packReport != null && packReport.failed > 0 -> Toast.makeText(
                    appContext,
                    "${packReport.failed} berkas modpack gagal diunduh. Periksa koneksi lalu tekan UNDUH untuk melengkapi.",
                    Toast.LENGTH_LONG
                ).show()
                else -> Toast.makeText(
                    appContext, "Instalasi selesai! Modpack terpasang. Tekan PLAY untuk bermain.", Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    // Starling: berkas resmi Minecraft (client, server, library, aset; ±500 MiB) diunduh launcher dengan dialog yang
    // sama seperti instance Java, bukan oleh layar penyiapan Starling. Setelah selesai, PLAY membuka Starling, yang
    // hanya menyiapkan game di HP (sekali saja). Tidak langsung dibuka: pemain perlu tahu penyiapan itu menyusul.
    fun downloadStarlingFiles(inst: Instance) {
        if (isDownloading) return
        val appContext = context.applicationContext
        // Lewat InstallSession yang sama dengan instance Java: ikut hidup bila layar dibuat ulang, dan Batal menghentikannya.
        InstallSession.start(appContext, inst.name, "Menyiapkan daftar berkas Rust...") {
            val res = StarlingFiles.download(appContext) { p ->
                dl.progress = p.fraction
                dl.message = starlingProgressMessage(p)
            }
            // Dibatalkan lewat tombol Batal: layar sudah dikembalikan oleh pemanggil, jangan disentuh lagi.
            if (!isActive) return@start

            if (res.isSuccess) {
                Toast.makeText(
                    appContext,
                    "Unduhan Rust selesai. Tekan PLAY; pertama kali, Rust menyiapkan game di HP sekali saja.",
                    Toast.LENGTH_LONG
                ).show()
            } else {
                Toast.makeText(
                    appContext, "Gagal mengunduh: ${res.exceptionOrNull()?.localizedMessage}", Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    // Tombol Batal di dialog unduhan. Berkas yang sudah selesai tetap dipakai; tekan UNDUH untuk melanjutkan.
    fun cancelInstall() {
        if (InstallSession.cancel()) {
            Toast.makeText(context, "Unduhan dibatalkan. Tekan UNDUH untuk melanjutkan.", Toast.LENGTH_SHORT).show()
        }
    }

    // Tombol PLAY / UNDUH: unduh dulu bila belum lengkap, siapkan Java bila belum ada, lalu luncurkan.
    fun startInstance(inst: Instance) {
        val account = currentAccount
        if (account == null) {
            Toast.makeText(context, "Silakan buat atau pilih akun terlebih dahulu!", Toast.LENGTH_SHORT).show()
            currentTab = "accounts"
            return
        }

        // Mesin Rust (Starling): tanpa JVM. Berkas resmi game diunduh launcher dulu (dialog Amber); sesudahnya
        // Starling dibuka dan menyiapkan game di HP.
        if (StarlingEngine.isEngine(inst.loader)) {
            if (StarlingFiles.needsDownload(context)) {
                downloadStarlingFiles(inst)
            } else {
                StarlingEngine.launch(context, inst, account)
            }
            return
        }

        val isFullyDownloaded = inst.isDownloaded && InstanceManager.isInstanceDownloaded(context, inst)
        if (!isFullyDownloaded) {
            installInstance(inst)
        } else {
            val targetRuntime = JavaRuntimeManager.getRecommendedRuntime(inst.mcVersion)
            if (!JavaRuntimeManager.isRuntimeInstalled(context, targetRuntime)) {
                val appContext = context.applicationContext
                // Pekerjaan singkat (tanpa unduhan besar): tidak perlu penjaga proses. Lewat sesi yang sama, jadi tombol
                // Batal benar-benar menghentikannya (dulu hanya menutup dialog dan game tetap diluncurkan).
                InstallSession.start(
                    appContext, inst.name,
                    "Menyiapkan OpenJDK (${JavaRuntimeManager.getRuntimeDisplayName(targetRuntime)})...",
                    keepAlive = false
                ) {
                    val extRes = JavaRuntimeManager.extractRuntime(appContext, targetRuntime) { p, msg ->
                        dl.progress = p
                        dl.message = msg
                    }
                    if (!isActive) return@start
                    if (extRes.isSuccess) {
                        Toast.makeText(appContext, "Meluncurkan ${inst.name}...", Toast.LENGTH_SHORT).show()
                        GameLauncher.launch(appContext, inst, account)
                    } else {
                        InstallSession.reportFailure("Gagal menyiapkan Java", extRes.exceptionOrNull())
                    }
                }
                return
            }

            // Instance bisa punya renderer sendiri; bila tidak, ikut Pengaturan.
            val currentRendererInfo = NuxRendererRegistry.findRendererById(inst.overrideRenderer?.takeIf { it.isNotBlank() } ?: launcherSettings.selectedRenderer)
            val isSupported = NuxRendererRegistry.isSupportedForVersion(currentRendererInfo, inst.mcVersion)
            if (!isSupported) {
                unsupportedRendererInfo = currentRendererInfo
                pendingLaunchInstance = inst
            } else {
                Toast.makeText(context, "Meluncurkan ${inst.name}...", Toast.LENGTH_SHORT).show()
                GameLauncher.launch(context, inst, account)
            }
        }
    }

    if (currentTab == "gui_editor") {
        CustomGuiEditorScreen(
            onNavigateBack = { currentTab = guiBackTab },
            modifier = Modifier.fillMaxSize()
        )
    } else {
        // Semua layar utama memakai layar penuh dengan latar pilihan pengguna di belakangnya.
        // Jarak kiri/kanan hanya selebar kamera (plus sedikit celah); navigasi sistem tidak dihitung.
        val (leftInset, rightInset) = rememberCameraSideInsets()

        // Hiasan Natal (pohon dan rangkaian lampu) ikut saklar Efek di beranda > Salju, tanpa tombol baru: tampil hanya
        // bila efek Salju yang menyala dan sedang musim Natal. Berlaku di semua tampilan (Default, Liquid Glass, Desktop).
        val inChristmasSeason = remember {
            val today = java.time.LocalDate.now()
            ChristmasSeason.isActive(today.monthValue, today.dayOfMonth)
        }
        val christmasDecor = inChristmasSeason && launcherSettings.snowEnabled &&
            normalizeHomeEffect(launcherSettings.homeEffect) == HOME_EFFECT_SNOW

        // Latar pilihan pengguna (foto/GIF/video, atau gambar bawaan) dan lapisan gelap tipisnya dipakai
        // di semua layar. Untuk gaya Liquid Glass, latar direkam lalu diburamkan sekali di sini dan
        // dipakai semua permukaan kaca (Android 12 ke atas; di bawah itu otomatis kembali ke Default).
        val liquid = AmberUi.style == AmberStyle.LIQUID && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        val rawBackdrop = rememberGraphicsLayer()
        val blurBackdrop = rememberGraphicsLayer()
        val blurPx = with(LocalDensity.current) { 26.dp.toPx() }
        // Redupkan latar: di Liquid Glass lapisan gelapnya dikurangi supaya wallpaper tetap terlihat.
        val scrim = remember(launcherSettings.bgDim, liquid) {
            amberScrimBrush(launcherSettings.bgDim / 100f * (if (liquid) 0.7f else 1f))
        }
        SideEffect {
            AmberUi.applyDim(launcherSettings.bgDim / 100f)
            if (liquid) {
                // Latar yang diburamkan dibuat lebih hidup warnanya supaya kaca terasa menyatu dengan wallpaper.
                blurBackdrop.renderEffect = BlurEffect(blurPx, blurPx, TileMode.Clamp)
                blurBackdrop.colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(1.5f) })
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(NuxColors.Ink)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithContent {
                        rawBackdrop.record { this@drawWithContent.drawContent() }
                        drawLayer(rawBackdrop)
                        // Yang direkam hanya wallpaper (tanpa lapisan gelap), jadi kaca menampilkan warna aslinya.
                        if (liquid) blurBackdrop.record { drawLayer(rawBackdrop) }
                    }
            ) {
                HomeBackground(
                    customFile = if (hasCustomBg) bgFile else null,
                    version = bgVersion,
                    videoFile = if (hasVideoBg && hasCustomBg) bgVideoFile else null,
                    animate = animateBackground,
                    videoVolume = videoVolume,
                    ambient = null,
                    modifier = Modifier.fillMaxSize()
                )
            }
            if (currentTab != "home") {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(scrim)
                )
            }

            // Efek pilihan (salju, sakura, daun, dan lainnya) di belakang semua UI: banyak di Home, sedikit dan redup di
            // layar lain (seperti di dalam ruangan).
            if (launcherSettings.snowEnabled) {
                HomeEffectBackLayer(
                    effect = launcherSettings.homeEffect,
                    amount = launcherSettings.snowAmount,
                    indoor = currentTab != "home"
                )
            }

            CompositionLocalProvider(
                LocalGlassBackdrop provides (if (liquid) blurBackdrop else null),
                // Salju di tepi UI dan pohon mini: menyala bersama efek Salju di musim Natal, di semua tampilan.
                LocalChristmasDecor provides christmasDecor
            ) {
            when (currentTab) {
                // Home: layar penuh tanpa sidebar dan kartu; navigasinya ada di bar bawah.
                "home" -> NuxReadable {
                    if (launcherSettings.desktopMode) {
                        // Mode Desktop (dinyalakan manual di Pengaturan > Tampilan): layar bergaya PC sebagai ganti Home.
                        // Semua aksinya memakai dialog dan alur yang sama dengan Home biasa.
                        DesktopScreen(
                            instances = instances,
                            account = currentAccount,
                            startInset = leftInset,
                            endInset = rightInset,
                            onPlay = { inst -> startInstance(inst) },
                            onEdit = { inst ->
                                InstanceManager.selectInstance(inst)
                                showEditInstanceDialog = true
                            },
                            onManageContent = { inst ->
                                InstanceManager.selectInstance(inst)
                                currentTab = "instance_content"
                            },
                            onOpenFolder = { inst ->
                                Toast.makeText(context, "Membuka folder instance...", Toast.LENGTH_SHORT).show()
                                InstanceManager.openInstanceFolder(context, inst)
                            },
                            onDelete = { inst -> instanceToDelete = inst },
                            onCreateInstance = { currentTab = "create_instance" },
                            onChangeWallpaper = { showBgDialog = true },
                            onNavigate = { tab ->
                                if (tab == "mods") {
                                    modsInitialType = "mods"
                                    modsBackTab = "home"
                                }
                                currentTab = tab
                            },
                            onOpenAbout = { showAboutDialog = true },
                            onExitDesktop = {
                                SettingsManager.updateSettings(
                                    context,
                                    SettingsManager.settings.value.copy(desktopMode = false)
                                )
                                Toast.makeText(
                                    context,
                                    "Mode Desktop dimatikan. Nyalakan lagi di Pengaturan > Tampilan.",
                                    Toast.LENGTH_LONG
                                ).show()
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        val effectiveRenderer = selectedInstance?.overrideRenderer?.takeIf { it.isNotBlank() } ?: launcherSettings.selectedRenderer
                        val rendererLabel = remember(effectiveRenderer) {
                            val info = NuxRendererRegistry.findRendererById(effectiveRenderer)
                            HomeInfo.rendererLabel(info.id, info.displayName)
                        }
                        // Gaya label nama pemain: dihitung ulang hanya saat setelannya berubah
                        val nametagStyle = remember(launcherSettings) { nametagStyleOf(launcherSettings) }
                        if (launcherSettings.panelHome) {
                            PanelHome(
                                instance = selectedInstance,
                                isReady = isInstanceReady,
                                account = currentAccount,
                                showSkin = launcherSettings.homeSkinPreview,
                                showNametag = launcherSettings.homeNametag,
                                nametagStyle = nametagStyle,
                                skinScale = launcherSettings.homeSkinScalePercent.coerceIn(50, 130) / 100f,
                                rendererLabel = rendererLabel,
                                onOpenAbout = { showAboutDialog = true },
                                onPickInstance = { showInstancePicker = true },
                                onPlay = { selectedInstance?.let { startInstance(it) } },
                                onCreateInstance = { currentTab = "create_instance" },
                                onEditInstance = { showEditInstanceDialog = true },
                                onNavigate = { tab ->
                                    if (tab == "gui_editor") guiBackTab = "home"
                                    if (tab == "mods") {
                                        modsInitialType = "mods"
                                        modsBackTab = "home"
                                    }
                                    currentTab = tab
                                },
                                startInset = leftInset,
                                endInset = rightInset,
                                editing = editPanelLayout,
                                onEditingDone = { editPanelLayout = false },
                                onStartEditing = { editPanelLayout = true },
                                onPlayInstance = { inst ->
                                    InstanceManager.selectInstance(inst)
                                    startInstance(inst)
                                },
                                onBrowse = { type ->
                                    modsInitialType = type
                                    modsBackTab = "home"
                                    currentTab = "mods"
                                },
                                onChangeWallpaper = { showBgDialog = true },
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            HomeScene(
                                instance = selectedInstance,
                                isReady = isInstanceReady,
                                account = currentAccount,
                                showSkin = launcherSettings.homeSkinPreview,
                                showNametag = launcherSettings.homeNametag,
                                nametagStyle = nametagStyle,
                                skinScale = launcherSettings.homeSkinScalePercent.coerceIn(50, 130) / 100f,
                                rendererLabel = rendererLabel,
                                onOpenAbout = { showAboutDialog = true },
                                onPickInstance = { showInstancePicker = true },
                                onPlay = { selectedInstance?.let { startInstance(it) } },
                                onCreateInstance = { currentTab = "create_instance" },
                                onEditInstance = { showEditInstanceDialog = true },
                                onNavigate = { tab ->
                                    if (tab == "mods") {
                                        modsInitialType = "mods"
                                        modsBackTab = "home"
                                    }
                                    currentTab = tab
                                },
                                startInset = leftInset,
                                endInset = rightInset,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }

                // Mod, kelola konten, Buat Instance, Akun, dan Pengaturan: layar penuh dengan pil navigasi yang sama
                // di kiri atas (kembali, Mod, Akun, Pengaturan).
                // key(currentTab): tiap pindah layar, layar baru masuk pelan (transparan ke penuh sambil naik sedikit)
                else -> key(currentTab) { Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = leftInset, end = rightInset)
                        .amberEnter(riseDp = 12.dp)
                ) {
                    NuxReadable {
                        val openMods = {
                            modsInitialType = "mods"
                            modsBackTab = "home"
                            currentTab = "mods"
                        }
                        when (currentTab) {
                            "mods" -> ModsScreen(
                                onNavigateBack = { currentTab = modsBackTab },
                                onOpenAccounts = { currentTab = "accounts" },
                                onOpenSettings = { currentTab = "settings" },
                                initialType = modsInitialType,
                                modifier = Modifier.fillMaxSize()
                            )
                            "instance_content" -> ModsScreen(
                                mode = ModsMode.MANAGE,
                                onNavigateBack = { currentTab = "home" },
                                onOpenAccounts = { currentTab = "accounts" },
                                onOpenSettings = { currentTab = "settings" },
                                onOpenBrowse = { type ->
                                    modsInitialType = type
                                    modsBackTab = "instance_content"
                                    currentTab = "mods"
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                            "create_instance" -> CreateInstanceScreen(
                                onNavigateBack = { currentTab = "home" },
                                onInstanceCreated = { newInst ->
                                    InstanceManager.createInstance(context, newInst)
                                    currentTab = "home"
                                    if (StarlingEngine.isEngine(newInst.loader) && StarlingFiles.needsDownload(context)) {
                                        // Starling: berkas resmi game diunduh launcher, langsung setelah instance dibuat
                                        Toast.makeText(context, "Instance ${newInst.name} dibuat. Mengunduh game...", Toast.LENGTH_SHORT).show()
                                        downloadStarlingFiles(newInst)
                                    } else if (newInst.isDownloaded) {
                                        // Mesin Horizon (Rust) tidak butuh unduhan lewat launcher
                                        Toast.makeText(context, "Instance ${newInst.name} berhasil dibuat!", Toast.LENGTH_SHORT).show()
                                    } else {
                                        // Langsung unduh supaya mod tidak ditambahkan sebelum instance terpasang
                                        Toast.makeText(context, "Instance ${newInst.name} dibuat. Mengunduh game...", Toast.LENGTH_SHORT).show()
                                        installInstance(newInst)
                                    }
                                },
                                onModpackImport = { newInst, packFile, archiveName ->
                                    InstanceManager.createInstance(context, newInst)
                                    currentTab = "home"
                                    Toast.makeText(
                                        context,
                                        "Instance ${newInst.name} dibuat. Mengunduh game dan modpack...",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    installInstance(newInst, packFile, archiveName)
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                            "accounts" -> AccountsScreen(
                                onNavigateBack = { currentTab = "home" },
                                onOpenMods = openMods,
                                onOpenSettings = { currentTab = "settings" },
                                modifier = Modifier.fillMaxSize()
                            )
                            else -> SettingsScreen(
                                onNavigateBack = { currentTab = "home" },
                                onOpenMods = openMods,
                                onOpenAccounts = { currentTab = "accounts" },
                                onOpenGuiEditor = {
                                    guiBackTab = "settings"
                                    currentTab = "gui_editor"
                                },
                                onEditPanelLayout = {
                                    editPanelLayout = true
                                    currentTab = "home"
                                },
                                onChangeBackground = { showBgDialog = true },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                } }
            }
            }

            // Beberapa partikel efek di atas UI supaya suasananya terasa (tidak menghalangi sentuhan).
            if (launcherSettings.snowEnabled) {
                HomeEffectFrontLayer(
                    effect = launcherSettings.homeEffect,
                    amount = launcherSettings.snowAmount,
                    indoor = currentTab != "home"
                )
            }

            // Rangkaian lampu tipis di tepi atas (di atas UI, tidak menangkap sentuhan). Lebih tipis di layar selain Home
            // dan di Mode Desktop, tempat tepi atasnya lebih ramai.
            if (christmasDecor) {
                ChristmasGarlandLayer(compact = currentTab != "home" || launcherSettings.desktopMode || launcherSettings.panelHome)
            }
        }

        // Dialog ganti latar belakang
        if (showBgDialog) {
            BackgroundDialog(
                hasCustom = hasCustomBg,
                onPick = {
                    showBgDialog = false
                    pickBackground.launch(arrayOf("image/*", "video/*"))
                },
                onReset = {
                    showBgDialog = false
                    bgFile.delete()
                    bgVideoFile.delete()
                    hasCustomBg = false
                    hasVideoBg = false
                    bgVersion++
                    WallpaperStamp.value++
                    Toast.makeText(context, "Latar belakang dikembalikan ke bawaan", Toast.LENGTH_SHORT).show()
                },
                onDismiss = { showBgDialog = false }
            )
        }

        // Pemilih instance (ganti, tambah, ubah, hapus, buka folder)
        if (showInstancePicker) {
            NuxInstancePickerDialog(
                instances = instances,
                selectedId = selectedInstance?.id,
                onSelect = { inst ->
                    InstanceManager.selectInstance(inst)
                    showInstancePicker = false
                },
                onOpenFolder = { inst ->
                    showInstancePicker = false
                    Toast.makeText(context, "Membuka folder instance...", Toast.LENGTH_SHORT).show()
                    InstanceManager.openInstanceFolder(context, inst)
                },
                onEdit = { inst ->
                    showInstancePicker = false
                    InstanceManager.selectInstance(inst)
                    showEditInstanceDialog = true
                },
                onDelete = { inst ->
                    showInstancePicker = false
                    instanceToDelete = inst
                },
                onAdd = {
                    showInstancePicker = false
                    currentTab = "create_instance"
                },
                onDismiss = { showInstancePicker = false },
                onTogglePin = { inst -> InstanceManager.setPinned(context, inst.id, !inst.pinned) }
            )
        }

        // Edit Instance Dialog
        if (showEditInstanceDialog) {
            selectedInstance?.let { inst ->
                NuxEditInstanceDialog(
                    instance = inst,
                    onDismiss = { showEditInstanceDialog = false },
                    onInstanceUpdated = { updated ->
                        InstanceManager.updateInstance(context, updated)
                    },
                    onOpenContent = {
                        showEditInstanceDialog = false
                        currentTab = "instance_content"
                    },
                    // Mesin Rust tidak memakai berkas game dari launcher: tidak ada yang perlu diverifikasi
                    onRepair = if (StarlingEngine.isEngine(inst.loader)) null else {
                        {
                            showEditInstanceDialog = false
                            // Tandai belum lengkap lalu jalankan alur UNDUH: hanya berkas yang hilang atau salah ukuran
                            // yang diunduh ulang, sisanya dipakai apa adanya.
                            val marked = inst.copy(isDownloaded = false)
                            InstanceManager.updateInstance(context, marked)
                            installInstance(marked)
                        }
                    },
                    // Ganti versi loader: simpan versi baru lalu jalankan alur UNDUH. Game, mod, world, dan pengaturan
                    // instance tetap; hanya loader baru yang diunduh (berkas yang sudah ada dipakai apa adanya).
                    onChangeLoader = if (StarlingEngine.isEngine(inst.loader)) null else {
                        { newVersion ->
                            showEditInstanceDialog = false
                            val switched = inst.copy(loaderVersion = newVersion, isDownloaded = false)
                            InstanceManager.updateInstance(context, switched)
                            installInstance(switched)
                        }
                    },
                    onInstanceDeleted = { toDelete ->
                        InstanceManager.deleteInstance(context, toDelete.id)
                        Toast.makeText(context, "Instance ${toDelete.name} berhasil dihapus!", Toast.LENGTH_SHORT).show()
                    }
                )
            }
        }

        // Delete Instance Confirmation Dialog
        instanceToDelete?.let { inst ->
            NuxDeleteInstanceDialog(
                instance = inst,
                onConfirm = {
                    instanceToDelete = null
                    InstanceManager.deleteInstance(context, inst.id)
                    Toast.makeText(context, "Instance ${inst.name} berhasil dihapus!", Toast.LENGTH_SHORT).show()
                },
                onDismiss = { instanceToDelete = null }
            )
        }

        // Download Progress Dialog
        if (isDownloading) {
            DownloadDialogHost(name = InstallSession.targetName, state = dl, onCancel = { cancelInstall() })
        }

        // Pemasangan gagal: dialog yang menetap (bisa disalin), bukan Toast yang hilang dalam beberapa detik
        InstallSession.failure?.let { failed ->
            val retryId = failed.retryInstanceId
            val retry: (() -> Unit)? = if (retryId == null) {
                null
            } else {
                {
                    val target = InstanceManager.instances.value.firstOrNull { it.id == retryId }
                    InstallSession.dismissFailure()
                    if (target != null) installInstance(target)
                }
            }
            AmberErrorDialog(
                title = failed.title,
                message = failed.message,
                detail = failed.detail,
                onDismiss = { InstallSession.dismissFailure() },
                onRetry = retry
            )
        }

        // Unsupported Renderer Warning Dialog (Persis seperti Zalith)
        val warnRenderer = unsupportedRendererInfo
        val launchInst = pendingLaunchInstance
        if (warnRenderer != null && launchInst != null) {
            NuxRendererWarningDialog(
                renderer = warnRenderer,
                mcVersion = launchInst.mcVersion,
                onConfirm = {
                    val toLaunch = pendingLaunchInstance
                    val account = currentAccount
                    unsupportedRendererInfo = null
                    pendingLaunchInstance = null
                    if (toLaunch != null && account != null) {
                        Toast.makeText(context, "Meluncurkan ${toLaunch.name}...", Toast.LENGTH_SHORT).show()
                        GameLauncher.launch(context, toLaunch, account)
                    }
                },
                onDismiss = {
                    unsupportedRendererInfo = null
                    pendingLaunchInstance = null
                }
            )
        }

        // Game Crash Popup Dialog
        activeCrash?.let { crash ->
            NuxCrashDialog(
                crashInfo = crash,
                onDismiss = {
                    CrashManager.dismissCrash(context)
                }
            )
        }

        // External Addon Import Dialog (Open With from File Manager)
        pendingImport?.let { importItem ->
            NuxAddonImportDialog(
                pendingImport = importItem,
                onDismiss = {
                    NuxAddonImportManager.clearPendingImport()
                }
            )
        }

        // About & Open Source Licenses Dialog (GPL-3.0 & Zalith Compliance)
        if (showAboutDialog) {
            NuxAboutDialog(
                onDismissRequest = { showAboutDialog = false }
            )
        }
    }
}

/**
 * Layar Home. Latar (foto/GIF/video) digambar DashboardScreen di belakang semua layar.
 * Kiri atas pil pemain (ketuk = menu akun cepat), kanan atas satu tombol bulat Tentang & Lisensi.
 * Di kiri bawah nama instance aktif beserta info versi, lalu bar navigasi (Home, Mod, Akun,
 * Pengaturan) dan tombol PLAY di kanan bawah. Semua tombol berkaca hitam tembus pandang seperti
 * layar Pengaturan. Tanpa animasi masuk, supaya ringan di HP kelas bawah.
 * Bila [showSkin] menyala, figur skin akun aktif berdiri diam di kanan, di atas tombol PLAY. Figurnya hanya
 * diputar jari (geser kiri-kanan), tidak pernah berputar sendiri, dan digambar di kanvas biasa tanpa WebView.
 */
@Composable
private fun HomeScene(
    instance: Instance?,
    isReady: Boolean,
    account: UserAccount?,
    showSkin: Boolean,
    showNametag: Boolean,
    nametagStyle: NametagStyle,
    skinScale: Float,
    rendererLabel: String,
    onOpenAbout: () -> Unit,
    onPickInstance: () -> Unit,
    onPlay: () -> Unit,
    onCreateInstance: () -> Unit,
    onEditInstance: () -> Unit,
    onNavigate: (String) -> Unit,
    startInset: Dp,
    endInset: Dp,
    modifier: Modifier = Modifier
) {
    val freeRamMb = rememberFreeRamMb()
    // PLAY sedang diproses (persiapan berkas di thread latar): tombol menampilkan status dan tidak menerima ketukan lagi
    val launching by GameLauncher.busy.collectAsState()
    val config = LocalConfiguration.current
    // Ambang dihitung dari ukuran rancangan (ukuran layar dibagi skala UI), bukan dp mentah. Skala UI sudah menyamakan
    // tinggi rancangan di semua HP, jadi judul dan tata letak punya proporsi yang sama di HP 360 dp maupun 392 dp.
    val uiScale = LocalNuxScale.current.scaleFactor
    val designWidthDp = config.screenWidthDp / uiScale
    val designHeightDp = config.screenHeightDp / uiScale
    val compact = designWidthDp < 760f
    val nameSize = if (designHeightDp < 372f) 40.sp else 48.sp
    val skinShown = showSkin && account != null
    val textShadow = remember { Shadow(NuxColors.Ink.copy(alpha = 0.40f), Offset(0f, 2f), 12f) }

    // Menu akun cepat di bawah pil pemain: ganti, hapus, dan tambah akun tanpa membuka tab Akun
    val context = LocalContext.current
    val accounts by AccountManager.accounts.collectAsState()
    var accountMenuOpen by remember { mutableStateOf(false) }
    var showAddAccount by remember { mutableStateOf(false) }
    var accountToDelete by remember { mutableStateOf<UserAccount?>(null) }

    // Back saat menu akun terbuka: tutup menunya saja. Tanpa ini Back di Home langsung keluar dari launcher.
    BackHandler(enabled = accountMenuOpen) { accountMenuOpen = false }

    Box(modifier = modifier) {
        // Gradien bawah dan kiri: teks putih terbaca di latar terang
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to NuxColors.Ink.copy(alpha = 0.18f),
                        0.24f to Color.Transparent,
                        0.58f to NuxColors.Ink.copy(alpha = 0.18f),
                        1f to NuxColors.Ink.copy(alpha = 0.78f)
                    )
                )
                .background(
                    Brush.horizontalGradient(
                        0f to NuxColors.Ink.copy(alpha = 0.40f),
                        0.55f to Color.Transparent
                    )
                )
        )

        // Figur skin: di kolom yang sama dengan tombol PLAY (lebarnya mengikuti tombol itu), mengisi ruang dari bawah
        // tombol (i) sampai tepat di atas PLAY. Digambar di belakang kolom UI, jadi tidak menghalangi ketukan.
        if (skinShown && account != null) {
            val rowWidthDp = designWidthDp - startInset.value - endInset.value - 32f
            val skinFit = ((rowWidthDp - HOME_MIN_GAP_DP) /
                (HOME_NAV_ITEM_DP * 4 + HOME_NAV_CHROME_DP + HOME_MAIN_BUTTON_DP).toFloat()).coerceIn(0.7f, 1f)
            AccountSkinPreview(
                account = account,
                forHome = true,
                scale = skinScale,
                nametag = if (showNametag) account.username else null,
                nametagStyle = nametagStyle,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(
                        end = endInset + 16.dp,
                        top = 16.dp + 43.dp + 8.dp,
                        bottom = 16.dp + HOME_MAIN_BUTTON_HEIGHT_DP.dp + 10.dp
                    )
                    .fillMaxHeight()
                    .width((HOME_MAIN_BUTTON_DP * skinFit).dp)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = startInset + 16.dp,
                    end = endInset + 16.dp,
                    top = 16.dp,
                    bottom = 16.dp
                )
        ) {
            // ---- BARIS ATAS: pil pemain di kiri, satu tombol bulat Tentang di kanan ----
            Row(
                modifier = Modifier.fillMaxWidth().amberEnter(riseDp = (-10).dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Pil pemain (ketuk = menu akun cepat)
                Row(
                    modifier = Modifier
                        .height(42.dp)
                        .amberPress()
                        .clip(CircleShape)
                        .amberGlass(CircleShape)
                        .clickable {
                            // Belum ada akun: langsung buka dialog tambah akun
                            if (accounts.isEmpty()) showAddAccount = true
                            else accountMenuOpen = !accountMenuOpen
                        }
                        .padding(start = 6.dp, end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (account != null) {
                        NuxAccountAvatar(
                            account = account,
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .background(AmberUi.AccentBrush, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                tint = AmberUi.Text,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = account?.username ?: "Tambah akun",
                        color = AmberUi.Text,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 150.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = if (accountMenuOpen) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = Tr.t("Ganti akun"),
                        tint = AmberUi.Text.copy(alpha = 0.8f),
                        modifier = Modifier.size(18.dp)
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                // Tentang & Lisensi (memuat pemberitahuan versi modifikasi tidak resmi dan lisensi GPL-3.0)
                Box(
                    modifier = Modifier
                        .size(43.dp)
                        .amberPress()
                        .clip(CircleShape)
                        .amberGlass(CircleShape)
                        .clickable { onOpenAbout() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = Tr.t("Tentang & Lisensi"),
                        tint = AmberUi.Text,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // ---- KIRI BAWAH: instance aktif, lalu navigasi + PLAY ----
            Column(modifier = Modifier.fillMaxWidth().amberEnter(delayMs = 60, riseDp = 14.dp)) {
                if (instance != null) {
                    val javaLabel = remember(instance.id, instance.mcVersion, instance.javaRuntime, instance.loader) {
                        if (StarlingEngine.isEngine(instance.loader)) {
                            "Tanpa Java"
                        } else {
                            val rt = if (instance.javaRuntime != "auto") instance.javaRuntime
                            else JavaRuntimeManager.getRecommendedRuntime(instance.mcVersion)
                            rt.replace("jre-", "Java ")
                        }
                    }
                    val textStyle = LocalTextStyle.current.copy(shadow = textShadow)

                    Text(
                        text = "INSTANCE AKTIF",
                        color = Color.White.copy(alpha = 0.85f),
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        letterSpacing = 2.6.sp,
                        maxLines = 1,
                        style = textStyle
                    )

                    // Nama besar + dropdown (ganti instance) + pensil (ubah instance)
                    Row(
                        modifier = Modifier
                            .padding(top = 4.dp)
                            // Dengan figur skin di kanan, nama panjang tidak boleh menjalar ke bawah figur itu
                            .fillMaxWidth(if (!compact) 0.7f else if (skinShown) 0.64f else 1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = instance.name,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = nameSize,
                            lineHeight = nameSize * 1.1f,
                            letterSpacing = (-1.5).sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = textStyle,
                            // Mengetuk nama instance langsung membuka "Pilih instance" (sama seperti tombol panah di sebelahnya).
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .clickable(onClick = onPickInstance)
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        HomeInstanceButton(
                            icon = Icons.Default.KeyboardArrowDown,
                            description = "Ganti instance",
                            onClick = onPickInstance
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        HomeInstanceButton(
                            icon = Icons.Outlined.Edit,
                            description = "Ubah instance",
                            onClick = onEditInstance
                        )
                    }

                    // Versi | loader (biru muda) | Java
                    Row(
                        modifier = Modifier.padding(top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = instance.mcVersion,
                            color = Color.White.copy(alpha = 0.92f),
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp,
                            maxLines = 1,
                            style = textStyle
                        )
                        HomeMetaDivider()
                        Text(
                            text = com.israadev.nuxlauncher.core.forge.ForgeFlavor.label(instance.loader),
                            color = AmberUi.AccentSoft,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            maxLines = 1
                        )
                        HomeMetaDivider()
                        Text(
                            text = javaLabel,
                            color = Color.White.copy(alpha = 0.92f),
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp,
                            maxLines = 1,
                            style = textStyle
                        )
                    }

                    // Status RAM dan renderer
                    val ramColor = when (HomeInfo.ramLevel(freeRamMb)) {
                        2 -> AmberUi.AccentSoft
                        1 -> NuxColors.Amber
                        else -> NuxColors.ErrorRed
                    }
                    Row(
                        modifier = Modifier.padding(top = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .background(ramColor, CircleShape)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = HomeInfo.ramText(freeRamMb),
                            color = Color.White.copy(alpha = 0.85f),
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp,
                            maxLines = 1,
                            style = textStyle
                        )
                        if (!compact) {
                            Spacer(modifier = Modifier.width(18.dp))
                            Text(
                                text = "Renderer $rendererLabel",
                                color = Color.White.copy(alpha = 0.85f),
                                fontWeight = FontWeight.Medium,
                                fontSize = 13.sp,
                                maxLines = 1,
                                style = textStyle
                            )
                        }
                    }
                } else {
                    // Belum ada instance
                    val textStyle = LocalTextStyle.current.copy(shadow = textShadow)
                    Text(
                        text = "Belum ada instance",
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = nameSize,
                        lineHeight = nameSize * 1.1f,
                        letterSpacing = (-1.5).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = textStyle
                    )
                    Text(
                        text = "Buat instance Minecraft pertamamu untuk mulai bermain.",
                        color = Color.White.copy(alpha = 0.88f),
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp,
                        maxLines = 2,
                        style = textStyle,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }

                // Bar navigasi + tombol utama. Ukuran keduanya tetap: bar pil pendek di kiri, tombol utama di kanan, dan
                // ruang kosong di antaranya (bukan bar yang melebar mengisi sisa ruang). Hanya bila ruangnya benar-benar
                // kurang, keduanya mengecil bersama dengan perbandingan yang sama, paling kecil 70%.
                BoxWithConstraints(
                    modifier = Modifier
                        .padding(top = 16.dp)
                        .fillMaxWidth()
                ) {
                    val ideal = (HOME_NAV_ITEM_DP * 4 + HOME_NAV_CHROME_DP + HOME_MAIN_BUTTON_DP).toFloat()
                    val fit = ((maxWidth.value - HOME_MIN_GAP_DP) / ideal).coerceIn(0.7f, 1f)
                    val navItemWidth = (HOME_NAV_ITEM_DP * fit).dp
                    val mainWidth = (HOME_MAIN_BUTTON_DP * fit).dp
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HomeNavBar(
                            selected = "home",
                            onSelect = onNavigate,
                            itemWidth = navItemWidth
                        )
                        if (instance != null) {
                            HomeMainButton(
                                text = if (launching) "MEMUAT" else if (isReady) "PLAY" else "UNDUH",
                                icon = if (isReady) Icons.Default.PlayArrow else Icons.Default.Download,
                                onClick = onPlay,
                                enabled = !launching,
                                modifier = Modifier.width(mainWidth)
                            )
                        } else {
                            HomeMainButton(
                                text = "TAMBAH",
                                icon = Icons.Default.Add,
                                onClick = onCreateInstance,
                                modifier = Modifier.width(mainWidth)
                            )
                        }
                    }
                }
            }
        }

        // Ketuk di luar menu = tutup
        if (accountMenuOpen) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    // Tabir penutup seluruh layar: tanpa penunjuk tangan (clickable biasa dari foundation).
                    .scrimClickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { accountMenuOpen = false }
            )
            HomeAccountMenu(
                accounts = accounts,
                currentAccountId = account?.id,
                onSelect = { picked ->
                    AccountManager.selectAccount(picked)
                    accountMenuOpen = false
                },
                onDelete = { accountToDelete = it },
                onAdd = {
                    accountMenuOpen = false
                    showAddAccount = true
                },
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = startInset + 16.dp, top = 16.dp + 42.dp + 8.dp)
                    .width(280.dp)
            )
        }
    }

    if (showAddAccount) {
        AddAccountModal(
            onDismiss = { showAddAccount = false },
            onAccountAdded = { newAcc ->
                AccountManager.addAccount(context, newAcc)
                Toast.makeText(context, "Akun ${newAcc.username} berhasil ditambahkan!", Toast.LENGTH_SHORT).show()
                showAddAccount = false
            }
        )
    }
    accountToDelete?.let { target ->
        DeleteAccountDialog(
            target = target,
            onDismiss = { accountToDelete = null }
        )
    }
}

/** Garis tegak tipis pemisah versi | loader | Java. */
@Composable
private fun HomeMetaDivider() {
    Box(
        modifier = Modifier
            .padding(horizontal = 12.dp)
            .width(1.dp)
            .height(14.dp)
            .background(Color.White.copy(alpha = 0.40f))
    )
}

/** Tombol bulat kecil di samping nama instance (dropdown dan pensil). */
@Composable
private fun HomeInstanceButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .amberPress()
            .clip(CircleShape)
            .amberGlass(CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = Color.White,
            modifier = Modifier.size(18.dp)
        )
    }
}

private val HOME_NAV_ITEMS = listOf(
    Triple("home", "Home", Icons.Outlined.Home),
    Triple("mods", "Mod", Icons.Outlined.FileDownload),
    Triple("accounts", "Akun", Icons.Outlined.Person),
    Triple("settings", "Pengaturan", Icons.Outlined.Tune)
)

// Ukuran tetap baris bawah Home (dp pada skala UI). Bar = 4 item + jarak dan isi pil; tombol utama di kanannya.
private const val HOME_NAV_ITEM_DP = 100
private const val HOME_NAV_CHROME_DP = 16
private const val HOME_MAIN_BUTTON_DP = 216
private const val HOME_MAIN_BUTTON_HEIGHT_DP = 64
private const val HOME_MIN_GAP_DP = 16f

/**
 * Bar navigasi berbentuk pil di kiri bawah: Home, Mod, Akun, Pengaturan (ikon di atas label). Lebarnya mengikuti isi
 * ([itemWidth] per item), tidak melebar mengikuti ruang yang ada.
 */
@Composable
private fun HomeNavBar(
    selected: String,
    onSelect: (String) -> Unit,
    itemWidth: Dp,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(61.dp)
            .snowCap(cornerRadius = 30.dp, depth = 7.dp, seed = 1)
            .clip(CircleShape)
            .amberGlass(CircleShape)
            .padding(5.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        HOME_NAV_ITEMS.forEach { (id, label, icon) ->
            val isSelected = id == selected
            Column(
                modifier = Modifier
                    .width(itemWidth)
                    .fillMaxHeight()
                    .amberPress()
                    .clip(CircleShape)
                    .background(if (isSelected) AmberUi.SurfaceRaised else Color.Transparent, CircleShape)
                    .border(
                        1.dp,
                        if (isSelected) AmberUi.BorderStrong else Color.Transparent,
                        CircleShape
                    )
                    .clickable { if (!isSelected) onSelect(id) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isSelected) Color.White else Color.White.copy(alpha = 0.78f),
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = label,
                    color = if (isSelected) Color.White else Color.White.copy(alpha = 0.78f),
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    maxLines = 1
                )
            }
        }
    }
}

/** Tombol utama biru (PLAY / UNDUH / TAMBAH) dengan bayangan keras di bawah; menekan = turun. */
@Composable
private fun HomeMainButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val lift by animateDpAsState(if (pressed && enabled) 0.dp else 4.dp, label = "homeMainLift")
    Box(
        modifier = modifier
            .height(64.dp)
            .alpha(if (enabled) 1f else 0.65f)
            .clickable(enabled = enabled, interactionSource = interaction, indication = null) { onClick() }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .align(Alignment.BottomCenter)
                .background(AmberUi.AccentDeep, CircleShape)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .align(Alignment.TopCenter)
                .offset(y = 4.dp - lift)
                .snowCap(cornerRadius = 30.dp, depth = 8.dp, seed = 2)
                .clip(CircleShape)
                .background(AmberUi.AccentBrush, CircleShape)
                .border(1.5.dp, AmberUi.AccentEdge, CircleShape),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(26.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = text,
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                fontSize = 20.sp,
                letterSpacing = 3.sp,
                maxLines = 1
            )
        }
        // Pohon Natal mini berdiri di atas tombol (di sisi kanan, jauh dari figur skin di tengah kolom).
        ChristmasMiniTree(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = (-44).dp, y = (-31).dp),
            height = 34.dp
        )
    }
}

/** Angka RAM bebas terakhir yang terbaca (sudah dibulatkan); -1 sebelum ada pembacaan. */
@Volatile
private var lastFreeRamBucket = -1

/**
 * Membaca sisa RAM lewat ActivityManager. Ini panggilan ke proses sistem (binder) yang bisa tertahan beberapa detik
 * saat HP sedang sesak, jadi jangan dipanggil berulang dari thread utama.
 */
internal fun readFreeRamBucket(context: Context): Int =
    HomeInfo.ramBucket(SettingsManager.getAvailableDeviceMemoryMb(context)).also { lastFreeRamBucket = it }

/** Angka terakhir bila sudah pernah dibaca, kalau belum satu pembacaan awal (hanya sekali seumur proses). */
internal fun firstFreeRamBucket(context: Context): Int =
    lastFreeRamBucket.takeIf { it >= 0 } ?: readFreeRamBucket(context)

/**
 * Sisa RAM HP (dibulatkan 100 MB), diperbarui tiap 5 detik selama Home tampil di depan. Pembacaannya dikerjakan di
 * thread latar supaya layar tidak ikut macet bila sistem lambat menjawab, dan berhenti saat aplikasi di belakang.
 */
@Composable
internal fun rememberFreeRamMb(): Int {
    val context = LocalContext.current.applicationContext
    val resumed = rememberIsResumed()
    val initial = remember { firstFreeRamBucket(context) }
    val state = produceState(initialValue = initial, key1 = resumed) {
        if (!resumed) return@produceState
        while (true) {
            value = withContext(Dispatchers.Default) { readFreeRamBucket(context) }
            delay(5000L)
        }
    }
    return state.value
}

private const val BG_FILE_NAME = "home_bg"
private const val BG_MAX_BYTES = 30L * 1024 * 1024
private const val BG_MAX_SIDE = 1600
private const val BG_ANIM_SIDE = 1280   // GIF/WebP bergerak: sisi terpanjang pas dengan lebar panel Home (tidak diperbesar kasar)

/**
 * Siap dimainkan? Instance Java: unduhan game lengkap. Starling: berkas resminya sudah diunduh (status ini dibaca
 * dari berkas di disk, bukan dari penanda tersimpan di instance, karena semua instance Starling memakai berkas yang sama).
 */
private fun isInstanceReadyToPlay(context: Context, inst: Instance): Boolean =
    if (StarlingEngine.isEngine(inst.loader)) {
        StarlingFiles.ready(context)
    } else {
        inst.isDownloaded && InstanceManager.isInstanceDownloaded(context, inst)
    }

/** Teks dialog unduhan Starling: jumlah MB yang sudah diunduh, total, dan kecepatan bila sudah terukur. */
private fun starlingProgressMessage(p: StarlingFiles.Progress): String {
    if (p.preparing || p.bytesTotal <= 0L) return "Menyiapkan daftar berkas Rust..."
    if (p.filesDone >= p.filesTotal && p.bytesDone >= p.bytesTotal) return "Menyelesaikan unduhan Rust..."
    val mb = 1024L * 1024L
    val done = p.bytesDone / mb
    val total = p.bytesTotal / mb
    val perSecondMb = p.bytesPerSecond.toDouble() / mb
    return if (p.bytesPerSecond > 0L) {
        "Mengunduh sumber daya Rust: $done dari $total MB (${"%.1f".format(java.util.Locale.US, perSecondMb)} MB/dtk)"
    } else {
        "Mengunduh sumber daya Rust: $done dari $total MB"
    }
}

@Composable
private fun DownloadDialogHost(name: String, state: InstallSession.Progress, onCancel: () -> Unit) {
    NuxDownloadProgressDialog(
        instanceName = name,
        progress = state.progress,
        message = state.message,
        onCancel = onCancel
    )
}

/** Hasil muat latar: drawable null berarti gagal. */
private class BgState(val drawable: Drawable?)

/**
 * Decode foto/GIF/WebP jadi Drawable. Foto dikecilkan (sisi terpanjang <= 1600 px) supaya hemat RAM.
 * GIF/WebP animasi menjadi AnimatedImageDrawable (Android 9 ke atas) dan diubah ukurannya saat
 * decode ke sisi terpanjang 1280 px, kira-kira selebar panel Home. Kalau lebih kecil dari itu ikut
 * diperhalus saat decode, bukan diperbesar kasar oleh ImageView (itu yang tampak kotak-kotak).
 */
private fun decodeBackground(file: File): Drawable? = try {
    if (Build.VERSION.SDK_INT >= 28) {
        ImageDecoder.decodeDrawable(ImageDecoder.createSource(file)) { decoder, info, _ ->
            val w = info.size.width
            val h = info.size.height
            val longSide = maxOf(w, h)
            val mime = info.mimeType
            val maybeAnimated = mime.equals("image/gif", ignoreCase = true) ||
                mime.equals("image/webp", ignoreCase = true)
            val target = if (maybeAnimated) BG_ANIM_SIDE else BG_MAX_SIDE
            // Foto: hanya dikecilkan. GIF/WebP: dibawa ke ukuran target (naik atau turun).
            val needsResize = if (maybeAnimated) longSide != target else longSide > target
            if (needsResize) {
                val scale = target.toFloat() / longSide
                decoder.setTargetSize(maxOf(1, (w * scale).toInt()), maxOf(1, (h * scale).toInt()))
            }
        }
    } else {
        val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
        BitmapFactory.decodeFile(file.absolutePath, opts)?.let {
            BitmapDrawable(android.content.res.Resources.getSystem(), it)
        }
    }
} catch (e: Throwable) {
    null
}

/** Salin gambar pilihan ke penyimpanan aplikasi, uji decode, lalu pasang sebagai latar. */
private fun importBackground(context: Context, uri: Uri, target: File): Boolean {
    val tmp = File(target.parentFile, "$BG_FILE_NAME.tmp")
    return try {
        val input = context.contentResolver.openInputStream(uri) ?: return false
        input.use { ins ->
            tmp.outputStream().use { out ->
                val buf = ByteArray(64 * 1024)
                var total = 0L
                while (true) {
                    val n = ins.read(buf)
                    if (n < 0) break
                    total += n
                    if (total > BG_MAX_BYTES) throw java.io.IOException("terlalu besar")
                    out.write(buf, 0, n)
                }
            }
        }
        if (decodeBackground(tmp) == null) {
            tmp.delete()
            return false
        }
        if (target.exists()) target.delete()
        tmp.renameTo(target)
    } catch (e: Throwable) {
        tmp.delete()
        false
    }
}

/**
 * Memasang berkas pilihan sebagai latar. Video disimpan bersama poster-nya; foto/GIF menghapus
 * video lama supaya tidak ada dua latar sekaligus.
 */
private fun importMedia(context: Context, uri: Uri, imageTarget: File, videoTarget: File): BgImportResult {
    val mime = try {
        context.contentResolver.getType(uri)
    } catch (_: Throwable) {
        null
    }
    if (mime != null && mime.startsWith("video/")) {
        return HomeVideo.importVideo(context, uri, videoTarget, imageTarget)
    }
    if (importBackground(context, uri, imageTarget)) {
        videoTarget.delete()
        return BgImportResult.IMAGE
    }
    // Jenis berkas tidak dikenali oleh pemilih file: coba sebagai video sebelum menyerah.
    if (mime == null || mime == "application/octet-stream") {
        val result = HomeVideo.importVideo(context, uri, videoTarget, imageTarget)
        if (result != BgImportResult.UNSUPPORTED) return result
    }
    return BgImportResult.UNSUPPORTED
}

/**
 * Latar Home: gambar bawaan, foto/GIF pilihan pengguna, atau video. Video diputar di bawah dan
 * posternya (satu bingkai diam) menutupinya sampai bingkai pertama tampil; bila video gagal diputar
 * atau animasi dimatikan, poster itu tetap jadi latarnya.
 */
@Composable
private fun HomeBackground(
    customFile: File?,
    version: Int,
    videoFile: File?,
    animate: Boolean,
    videoVolume: Float,
    ambient: AmbientState?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var videoFailed by remember(videoFile, version) { mutableStateOf(false) }
    var videoReady by remember(videoFile, version) { mutableStateOf(false) }
    LaunchedEffect(videoFailed) {
        if (videoFailed) {
            Toast.makeText(
                context,
                "Video tidak bisa diputar di HP ini, latar memakai gambar diam",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    if (videoFile != null && animate && !videoFailed) {
        Box(modifier = modifier) {
            HomeVideoLayer(
                file = videoFile,
                volume = videoVolume,
                playing = true,
                ambient = ambient,
                onFrameReady = { videoReady = it },
                onFailed = { videoFailed = true },
                modifier = Modifier.fillMaxSize()
            )
            // Poster diam menutupi video sampai bingkai pertama tampil, lalu hilang seketika (tanpa pudar).
            if (!videoReady) {
                HomeStillBackground(
                    customFile = customFile,
                    version = version,
                    animate = false,
                    ambient = null,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    } else {
        HomeStillBackground(
            customFile = customFile,
            version = version,
            animate = animate,
            ambient = ambient,
            modifier = modifier
        )
    }
}

/** Gambar bawaan, atau foto/GIF pilihan pengguna bila ada (GIF bergerak bila [animate]). */
@Composable
private fun HomeStillBackground(
    customFile: File?,
    version: Int,
    animate: Boolean,
    ambient: AmbientState?,
    modifier: Modifier = Modifier
) {
    if (customFile == null) {
        Image(
            painter = painterResource(id = R.drawable.mc_hero_bg),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
        return
    }

    val state by produceState<BgState?>(initialValue = null, customFile, version) {
        value = BgState(withContext(Dispatchers.IO) { decodeBackground(customFile) })
    }
    val st = state
    val drawable = st?.drawable
    when {
        st == null -> Box(modifier = modifier.background(NuxColors.Ink))
        drawable == null -> Image(
            painter = painterResource(id = R.drawable.mc_hero_bg),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
        else -> {
            // GIF: berhenti otomatis saat keluar dari layar Home
            DisposableEffect(drawable) {
                onDispose {
                    if (Build.VERSION.SDK_INT >= 28 && drawable is AnimatedImageDrawable) drawable.stop()
                }
            }

            // Cahaya ambient dari GIF: ambil warna bingkai yang sedang tampil beberapa kali per detik.
            val resumed = rememberIsResumed()
            if (ambient != null && animate && resumed && Build.VERSION.SDK_INT >= 28 && drawable is AnimatedImageDrawable) {
                val sampleBitmap = remember(drawable) { AmbientSampler.newBitmap() }
                val samplePixels = remember(drawable) { AmbientSampler.newPixels() }
                LaunchedEffect(drawable, ambient) {
                    delay(400)
                    while (true) {
                        try {
                            AmbientSampler.fromDrawable(drawable, sampleBitmap, samplePixels, ambient.aspect)
                                ?.let { ambient.colors = it }
                        } catch (_: Throwable) {
                        }
                        delay(AmbientSampler.INTERVAL_MS)
                    }
                }
            }

            AndroidView(
                factory = { ctx -> ImageView(ctx).apply { scaleType = ImageView.ScaleType.CENTER_CROP } },
                update = { iv ->
                    iv.setImageDrawable(drawable)
                    if (Build.VERSION.SDK_INT >= 28 && drawable is AnimatedImageDrawable) {
                        drawable.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
                        if (animate) drawable.start() else drawable.stop()
                    }
                },
                modifier = modifier
            )
        }
    }
}

/** Dialog kecil: pilih foto, GIF, atau video dari galeri, atau kembali ke latar bawaan. */
@Composable
private fun BackgroundDialog(
    hasCustom: Boolean,
    onPick: () -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    AmberAlert(
        onDismissRequest = onDismiss,
        title = "Latar belakang",
        icon = "sliders",
        accent = Amber.Yellow,
        actions = {
            AmberButton(
                text = "Tutup",
                onClick = onDismiss,
                style = AmberButtonStyle.Ghost
            )
            if (hasCustom) {
                AmberButton(
                    text = "Kembali ke bawaan",
                    onClick = onReset,
                    style = AmberButtonStyle.Ghost
                )
            }
            AmberButton(
                text = "Pilih foto / GIF / video",
                onClick = onPick,
                style = AmberButtonStyle.Primary
            )
        }
    ) {
        Text(
            text = "Foto paling ringan. GIF bergerak dengan ringan. Video paling halus dan bisa HD, bahkan 4K, " +
                "selama HP bisa memutarnya (format apa pun yang didukung perangkat), tapi memakai baterai lebih banyak. " +
                "Suara video, ambient, dan hemat baterai diatur di Pengaturan > Tampilan > Latar & efek.",
            color = Amber.TextDim,
            fontSize = 14.sp,
            lineHeight = 21.sp
        )
    }
}

/** Tombol ikon bulat 40dp (target sentuh nyaman) untuk dialog pemilih instance. */
@Composable
private fun PickerIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    tint: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
    }
}
