package com.israadev.nuxlauncher.core.models

import com.israadev.nuxlauncher.core.desktop.DesktopIconPos
import com.israadev.nuxlauncher.core.desktop.DesktopWidgetItem
import com.israadev.nuxlauncher.core.panel.PanelPlacement
import com.israadev.nuxlauncher.core.panel.PanelPreset
import com.israadev.nuxlauncher.core.streamer.StreamerItem

/**
 * Global Configuration for NUX Launcher (Java, RAM, Controls, Graphics)
 */
data class LauncherSettings(
    // JVM & RAM Memory
    val ramMb: Int = 1536,
    val initialHeapMb: Int = 256,
    val customJvmArgs: String = "",
    val defaultJavaRuntime: String = "auto",

    // In-game Mouse & Touch Controls (Moved from in-game HUD to Settings)
    val mouseControlMode: String = "SLIDE", // "SLIDE" (Trackpad) or "CLICK" (Direct Touch)
    val cursorSensitivity: Int = 100, // 50% - 300%
    val captureSensitivity: Int = 125, // 50% - 300% (Camera look speed)
    // Sensitivitas kamera disamakan antar layar: gesekan yang sama menggerakkan kamera sama jauh di layar HD+ maupun
    // FHD+ (lihat LookTuning). Bawaan nyala.
    val lookDensityNormalize: Boolean = true,
    // Meredam getaran jari yang diam dan loncatan kamera saat jari lain menekan tombol (lihat LookJitterFilter). Bawaan nyala.
    val lookJitterFilter: Boolean = true,
    // Pukul/hancurkan lewat ketukan atau tahan di layar kosong saat bermain. Bawaan mati supaya
    // menggeser kamera tidak ikut memukul; pukul lewat tombol kontrol tetap bekerja.
    val touchAttackEnabled: Boolean = false,
    // Hotbar sentuh gaya Bedrock: ketuk hotbar game untuk memilih slot saat bermain.
    val hotbarTouchEnabled: Boolean = true,
    // Bar kecil di atas keyboard layar yang menampilkan huruf yang sedang diketik (keyboard menutupi kotak chat game).
    val typingPreview: Boolean = true,
    // Menggeser jari dari tombol serang/pakai/lompat ikut memutar kamera. Bawaan mati: jari yang
    // sedikit bergeser saat menahan tombol (PvP) tidak boleh menggeser pandangan.
    val buttonLookDrag: Boolean = false,
    // Geser antar tombol: menggeser jari dari satu tombol keyboard ke tombol lain (mis. W ke D) langsung menekan
    // tombol yang dilewati tanpa mengangkat jari. Bawaan nyala. Nilai ini juga dipakai pengguna lama: tanpa kolom
    // ini di berkas pengaturan tersimpan, bawaan di sini yang berlaku.
    val buttonSlide: Boolean = true,
    // Getar singkat tiap tombol layar ditekan. Bawaan MATI; saat mati tidak ada pekerjaan tambahan di dalam game.
    // Lama getar dalam milidetik (5 - 60).
    val buttonHaptics: Boolean = false,
    val buttonHapticMs: Int = 20,
    // Kamera dengan gyro: memutar kamera dengan menggerakkan HP (sensor gyroscope). Bawaan MATI dan sensor baru
    // dihidupkan saat dinyalakan, jadi tidak membebani HP yang tidak memakainya. Sensitivitas 100 = gerak HP dan gerak
    // kamera kira-kira searah 1:1 pada sensitivitas Minecraft bawaan; dinaikkan bila ingin cukup memiringkan sedikit.
    // Balik Y: condongkan HP ke atas untuk melihat ke bawah. Diatur dari menu dalam game.
    val gyroEnabled: Boolean = false,
    val gyroSensitivity: Int = 100, // 25 - 400
    val gyroInvertY: Boolean = false,
    // Kehalusan gyro (persen, 0 = tanpa penyaring). -1 = otomatis: gyro asli 0, gyro software (HP tanpa gyroscope asli)
    // 60 supaya tidak bergoyang. Menjadi nilai pilihan pengguna begitu slider disentuh. Lihat GyroLook.
    val gyroSmoothing: Int = -1, // -1 atau 0 - 100
    // Pengali kepekatan semua tombol layar (persen) di atas kepekatan tiap tombol di editor. 100 = sesuai editor.
    // Tombol sistem (pil menu, FPS) tidak ikut, supaya menunya selalu terlihat. Diatur dari menu dalam game.
    val controlOpacityPercent: Int = 100, // 30 - 100
    // Discord Rich Presence ("Bermain AmberLauncher" di profil Discord). Bawaan MATI: pemain memilih sendiri.
    // Hanya berarti pada build yang membawa SDK Discord (BuildConfig.HAS_DISCORD_SDK).
    val discordRpcEnabled: Boolean = false,
    // Presence juga saat launcher terbuka dan belum bermain ("Getting ready to play"). Bawaan MATI, terpisah dari yang di atas.
    val discordRpcLauncherEnabled: Boolean = false,
    // Alamat server multiplayer yang sedang dimainkan ikut tampil di Discord (loader Java). Bawaan MATI.
    val discordRpcShowServer: Boolean = false,
    // Nama instance ikut tampil di Discord (bisa berisi nama pribadi, jadi bawaan MATI).
    val discordRpcShowInstance: Boolean = false,
    // Bila alamat server tampil: ikon server jadi gambar besar di profil Discord. Bawaan NYALA (tak berpengaruh bila server tak tampil).
    val discordRpcServerIcon: Boolean = true,
    // Eksperimental, bawaan mati. Bila modnya terpasang dan tersambung, sentuhan juga diteruskan ke mod
    // sementara tombol dan mouse virtual launcher tetap aktif. Namanya sengaja baru supaya nilai "aktif"
    // dari versi sebelumnya tidak terbawa.
    val touchControllerEnabled: Boolean = false,
    val mouseSizeDp: Int = 24, // 16 - 48 dp
    // Mesin Rust: tombol layar mengikuti tata letak kontrol Amber (bukan kontrol bawaan mesin). Bawaan mati. Diterapkan saat PLAY.
    val rustAmberControls: Boolean = false,
    // Mesin Rust: tombol bergaris tiga di layar game yang membuka menu cepat mesin. Bawaan nyala. Diterapkan saat PLAY.
    val rustControlHub: Boolean = true,
    // Mesin Rust: nilai kontrol yang juga diatur dari sidebar di dalam game. Disimpan di Amber dan disamakan dua arah
    // dengan horizon-touch.json milik mesin (RustControlSync). Bawaannya sama dengan bawaan mesin.
    val rustSensitivity: Int = 100, // 10 - 300 (persen; mesin 0,10 - 3,0)
    val rustButtonScale: Int = 100, // 50 - 200 (persen; mesin 0,5 - 2,0)
    val rustInvertY: Boolean = false,
    val rustLeftHanded: Boolean = false,
    val rustAutoJump: Boolean = false,
    val rustVibrate: Boolean = true,
    val hideMouseInClickMode: Boolean = true,
    // Kursor mulai di tengah layar setiap kali game berpindah dari bermain ke menu atau UI (menu jeda, inventory,
    // dan sebagainya). Berlaku untuk kursor virtual dan mouse fisik yang ditangkap launcher. Bawaan nyala.
    val menuCursorCenter: Boolean = true,

    // Mouse fisik. false (bawaan) = mouse fisik menggerakkan kursor launcher di menu (pointer capture, jalur yang
    // sama dengan saat bermain), jadi gambar, ukuran, dan hotspot kursor bisa diatur. true = kursor sistem Android.
    val physicalMouseSystemPointer: Boolean = false,
    // Pengali (persen) di atas sensitivitas kursor / kamera di atas, khusus mouse fisik. 100 = sama persis.
    val physicalMouseCursorSpeed: Int = 100, // 20 - 300
    val physicalMouseCameraSpeed: Int = 100, // 20 - 300
    // Hotspot kursor per bentuk, dalam persen kotak kursor: "arrow.x", "arrow.y", "hand.x", dst. Kosong = bawaan.
    val pointerHotspots: Map<String, Int> = emptyMap(),

    // Graphics & Performance
    val resolutionRatio: Int = 100, // 40% - 125%, kelipatan 5 (slider di Pengaturan dan menu dalam game)
    // true = ukuran gambar game dipatok dalam piksel (lebar x tinggi) dan [resolutionRatio] diabaikan; false (bawaan)
    // = skala persen dari layar. Berkas lama tidak punya ketiganya, jadi 0 dibaca sebagai "belum diisi"
    // (lihat CustomResolution di core/settings).
    val customResolution: Boolean = false,
    val customResWidth: Int = 0, // 320 - 4096
    val customResHeight: Int = 0, // 240 - 4096
    val autoOptimizeMinecraft: Boolean = true,
    val sustainedPerformanceMode: Boolean = false,
    // true = layar game diperluas sampai ke bawah notch (poni kamera); false = game dibatasi di luar notch.
    val ignoreNotch: Boolean = true,
    val selectedRenderer: String = "auto", // "auto", "krypton", "ltw", "gl4es", "zink", "freedreno", atau "plugin_<paket>"
    val vulkanDriver: String = "auto", // "auto", "system", "turnip", etc.
    val graphicsApi: String = "DEFAULT", // "DEFAULT", "OPENGL", "VULKAN"
    val zinkPreferSystemDriver: Boolean = false,
    val vsyncInZink: Boolean = false,

    // Rekam layar bawaan (encoder perangkat keras). Bawaan sengaja hemat: 720p, 30 fps, tanpa mikrofon.
    val recordQuality: String = "light", // "eco" (540p), "light" (720p), "high" (1080p)
    val recordFps: Int = 30, // 30 atau 60
    val recordMic: Boolean = false, // rekam suara mikrofon (butuh izin)
    val recordThermalGuard: Boolean = true, // hentikan rekaman otomatis bila HP sangat panas
    val recordWithControls: Boolean = false, // false = layar game saja (tombol disembunyikan saat merekam), true = ikut merekam tombol kontrol

    // Plugin native library (APK format Zalith/FCL, mis. untuk Distant Horizons) yang DIMATIKAN pengguna,
    // berupa nama paket. Daftar kosong = semua plugin terpasang dipakai. Menyimpan yang dimatikan (bukan yang
    // dinyalakan) membuat plugin baru langsung aktif tanpa langkah tambahan.
    val disabledNativePlugins: List<String> = emptyList(),

    // Kunci layar 90/120 Hz ke 60 Hz selama game berjalan (bawaan mati).
    val lockRefresh60: Boolean = false,
    // Permukaan game selalu TextureView (bukan SurfaceView). Perbaikan bila tampilan game terputar 90 derajat
    // di HP yang layar alaminya portrait; TextureView sedikit lebih berat (bawaan mati).
    val forceTextureView: Boolean = false,
    // Tampilan angka FPS dan RAM di layar game. Dimatikan di sini atau lewat menu dalam game (ketuk angkanya).
    val showFpsHud: Boolean = true,
    // Mode optimasi JVM di semua HP: "auto" (tampil: Auto, bawaan launcher), "serial" (tampil: Performa),
    // atau "default" (tampil: Default, tanpa flag GC tambahan dari launcher).
    val generalGcMode: String = "auto",
    // Uji mesin murni: mematikan sistem tambahan Amber selama bermain (pemantau kinerja, Discord, penyesuaian suhu,
    // salinan log ke layar, HUD FPS) untuk membandingkan FPS dengan dan tanpa sistem itu. Harus mati bawaan.
    val bareEngineTest: Boolean = false,

    // Paket mod optimasi otomatis (Sodium, Lithium, FerriteCore, ImmediatelyFast, Entity Culling) untuk instance
    // bermod loader; lihat core/mods/OptimizationPack. Mati bawaan: menambah mod tanpa diminta bisa mengganggu.
    // Mematikannya menghapus mod yang dipasang paket. Nama kolom sengaja baru: nilai "menyala" yang sempat
    // tersimpan dari versi sebelumnya (optimizationMods) tidak ikut terbawa.
    val autoOptimizationMods: Boolean = false,

    // MobileGlues: launcher memberi folder config sendiri (MG_DIR_PATH) supaya MobileGlues membaca config.json
    // dan cache terjemahan shader menyala. Mati = MobileGlues memakai bawaan paksanya (tanpa cache).
    val mobileGluesConfig: Boolean = true,

    // Mode Hemat: preset sekali ketuk (mode performa stabil sistem, V-Sync Zink, resolusi maks 80%).
    // Nilai sebelum dinyalakan disimpan supaya bisa dikembalikan saat dimatikan.
    val powerSaverMode: Boolean = false,
    val powerSaverPrevResolution: Int = 100,
    val powerSaverPrevSustained: Boolean = false,
    val powerSaverPrevVsync: Boolean = false,

    // Latar Beranda (foto / GIF / video). Bawaan mati supaya Beranda diam dan tidak memakai CPU/GPU
    // di HP kelas bawah; bisa dinyalakan di Pengaturan > Tampilan.
    val homeBgAnimate: Boolean = false, // false = GIF dan video tampil diam (paling hemat)
    val homeBgPauseOnPowerSave: Boolean = true, // jeda GIF/video saat mode Hemat Baterai HP menyala
    val homeBgSound: Boolean = false, // suara video, bawaan mati
    val homeBgVolume: Int = 50, // 0 - 100
    val homeAmbientEnabled: Boolean = false, // cahaya di sekitar kartu Beranda (hanya GIF/video)
    val homeAmbientIntensity: Int = 60, // 20 - 100

    // Kunci API CurseForge milik pengguna (diisi dari layar Mod). Kosong = pakai kunci bawaan build bila ada.
    val curseForgeApiKey: String = "",

    // Perbarui mod otomatis saat Manajemen Mod (tab Mod) dibuka, paling sering sekali per 6 jam per instance.
    // Bawaan mati: mod yang berubah sendiri bisa memutus dunia atau modpack yang sedang dimainkan.
    val autoUpdateMods: Boolean = false,

    // Pembaruan aplikasi
    val autoCheckUpdates: Boolean = true, // cek rilis baru di GitHub setiap launcher dibuka

    // Tampilan: warna aksen (id pilihan seperti "navy", atau warna sendiri "c:RRGGBB" / "g:RRGGBB:RRGGBB"),
    // gaya ("default" atau "liquid"; "simple" dari versi lama dipindah ke Default oleh SettingsManager),
    // dan seberapa gelap latar di layar selain Home (0 - 100)
    val accentColor: String = "navy",
    val uiStyle: String = "default",
    val bgDim: Int = 50,
    // Warna UI (pengganti gaya Simple): bila uiTintOn nyala, panel, tepi, dan kartu diwarnai tipis dari satu warna,
    // yaitu rona 0 - 359 (simpleHue) dan kepekatan 0 - 100 (simpleTone, 0 = abu-abu netral). Nama kolom lama
    // dipertahankan supaya pengaturan pengguna lama tetap terbaca.
    val uiTintOn: Boolean = false,
    val simpleHue: Int = 215,
    val simpleTone: Int = 55,
    // Tepi (outline) panel, kartu, dan tombol: nyala/mati, kekuatan 30 - 200 (100 = bawaan), dan apakah warnanya
    // ikut aksen. Kepekatan panel dan kartu 60 - 140 (100 = bawaan).
    val outlineOn: Boolean = true,
    val outlineStrength: Int = 100,
    val outlineFollowAccent: Boolean = false,
    val panelOpacityPct: Int = 100,
    // Gaya tepi (line, glass, gradient, glow, double, dashed), tebal 50 - 300, dan warna "RRGGBB" (kosong = otomatis).
    val outlineStyle: String = "line",
    val outlineWidthPct: Int = 100,
    val outlineColor: String = "",
    // Huruf: id di AMBER_FONTS atau "custom" (berkas di filesDir/fonts), ukuran 85 - 120, dan jam bergaya titik.
    val uiFont: String = "system",
    val uiCustomFont: String = "",
    val uiCustomFontName: String = "",
    val uiTextScalePct: Int = 100,
    val clockDotFont: Boolean = false,

    // Efek salju (suasana Natal): bawaan mati. Di Beranda lebat; di layar lain lebih sedikit dan redup
    // seperti di dalam ruangan. Bisa dinyalakan di Pengaturan > Tampilan.
    val snowEnabled: Boolean = false,
    val snowAmount: Int = 60, // 10 - 100 (jumlah untuk semua efek beranda, bukan hanya salju)
    // Jenis efek beranda: snow, sakura, leaves, rain, fireflies, sparkle, embers, bubbles. snowEnabled = saklar utamanya.
    val homeEffect: String = "snow",
    // Tahun musim Natal yang sambutannya (Merry Christmas + animasi tema baru) sudah ditampilkan; 0 = belum pernah.
    val christmasUnlockYear: Int = 0,
    // Gerak halus antarmuka (masuk layar, dialog muncul, tombol mengecil saat ditekan). Lihat ui/components/AmberMotion.kt.
    val uiAnimations: Boolean = true,

    // Pratinjau skin akun aktif di Home (figur diam di kanan atas tombol PLAY, geser untuk memutar).
    // Digambar di kanvas tanpa animasi, tapi bisa dimatikan untuk HP yang sangat lemah.
    val homeSkinPreview: Boolean = true,
    // Label nama pemain di atas kepala figur skin di Home (hanya tampil bila homeSkinPreview menyala).
    val homeNametag: Boolean = true,
    // Gaya label nama pemain (lihat NametagStyle). Ukuran 50 - 200 (%), kepekatan latar 0 - 200 (% dari bawaan gaya).
    // Huruf: homeNametagFont standar|ringkas|serif|mono|tulisan, ketebalan 300 - 900, bayangan 0 - 3, jarak huruf 0 - 2.
    // Latar: homeNametagBg kaca|game|pil|aksen|garis|piksel|neon|gradien|polos. Nilai yang tidak dikenal jatuh ke bawaan.
    val homeNametagScalePercent: Int = 100,
    val homeNametagFont: String = "standar",
    val homeNametagWeight: Int = 500,
    val homeNametagItalic: Boolean = false,
    val homeNametagShadow: Int = 0,
    val homeNametagSpacing: Int = 1,
    val homeNametagColor: String = "auto",
    val homeNametagBg: String = "kaca",
    val homeNametagBgAlphaPercent: Int = 100,

    // Penyesuaian ukuran, dua pengaturan terpisah. 100 = ukuran bawaan (tidak mengubah apa pun).
    // uiScalePercent: seluruh UI launcher (70 - 130). homeSkinScalePercent: hanya figur skin di Home (50 - 130).
    val uiScalePercent: Int = 100,
    val homeSkinScalePercent: Int = 100,

    // Mode Desktop: Home diganti layar bergaya PC (ikon instance di desktop, klik 2x untuk main, klik kanan untuk
    // menu, taskbar di bawah). Hanya dinyalakan manual di Pengaturan > Tampilan; bawaan mati dan tidak pernah
    // aktif sendiri, jadi pengguna yang tidak memakainya tidak terpengaruh sama sekali.
    val desktopMode: Boolean = false,

    // Home gaya Panel: karakter skin di kiri, ubin menu miring di kanan. Pilihan ketiga di Pengaturan > Tampilan >
    // Tampilan Home. Bawaan mati; desktopMode menang bila keduanya menyala.
    val panelHome: Boolean = false,
    // Tata letak Home Panel yang diatur pengguna (kosong = bawaan), kartu miring atau lurus, dan grid saat mengatur.
    val panelLayout: List<PanelPlacement> = emptyList(),
    val panelTilt: Boolean = true,
    val panelGrid: Boolean = false,
    val panelPresets: List<PanelPreset> = emptyList(),

    // Tata letak Mode Desktop. Posisi ikon dan widget disimpan sebagai nomor kolom/baris (bukan piksel) supaya tetap
    // pas di layar yang ukurannya lain. Kosong = ikon mengalir seperti bawaan dan tidak ada widget.
    // desktopHiddenIcons: id instance yang disembunyikan dari desktop (instance-nya sendiri tidak dihapus).
    val desktopIcons: List<DesktopIconPos> = emptyList(),
    val desktopHiddenIcons: List<String> = emptyList(),
    val desktopWidgets: List<DesktopWidgetItem> = emptyList(),

    // Taskbar Mode Desktop (diubah dari panel Personalisasi di taskbar). Tinggi dalam dp (40..64, kelipatan 4).
    // desktopBarCenter: tombol Mulai dan pintasan di tengah taskbar (hanya di layar lebar). desktopBarFloating: taskbar
    // jadi pil melayang dengan jarak ke tepi layar. Tiga yang terakhir menampilkan atau menyembunyikan isi baki kanan.
    val desktopBarHeight: Int = 48,
    val desktopBarCenter: Boolean = false,
    val desktopBarFloating: Boolean = false,
    val desktopShowRam: Boolean = true,
    val desktopShowBattery: Boolean = true,
    val desktopShowClock: Boolean = true,

    // Mode streamer: overlay (teks, gambar, link dengan kode QR, timer, overlay web) di atas game, dinyalakan dan
    // dimatikan lewat panel kiri di menu dalam game. Bawaan mati. Daftar overlay diatur di Pengaturan > Game > Rekam & Streamer.
    val streamerMode: Boolean = false,
    val streamerItems: List<StreamerItem> = emptyList(),

    // Gelombang penyederhanaan bawaan yang sudah diterapkan ke berkas pengaturan ini (0 = belum
    // pernah). Dipakai SettingsManager supaya perubahan bawaan hanya diterapkan sekali.
    val perfRev: Int = 0,

    // Ubahan tombol controller (mode terjemahan ke keyboard/mouse) untuk saat bermain dan di menu:
    // nama tombol -> isi, lihat GamepadMapping. Hanya yang diubah yang disimpan; kosong = bawaan semua.
    val gamepadGameMap: Map<String, String> = emptyMap(),
    val gamepadMenuMap: Map<String, String> = emptyMap()
)
