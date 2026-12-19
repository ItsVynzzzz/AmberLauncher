package com.israadev.nuxlauncher.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.israadev.nuxlauncher.core.horizon.StarlingEngine
import com.israadev.nuxlauncher.core.horizon.RustControlSync
import com.israadev.nuxlauncher.core.horizon.RustPerformanceReport
import com.israadev.nuxlauncher.core.horizon.RustSettingsStore
import com.israadev.nuxlauncher.core.settings.SettingsManager
import com.israadev.nuxlauncher.ui.i18n.Text
import com.israadev.nuxlauncher.ui.i18n.Toast
import com.israadev.nuxlauncher.ui.theme.AmberUi
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Isi tab Rust di layar Pengaturan. Pengaturan mesin Rust berbeda dari jalur Java (Fabric, Forge, dan
 * kawan-kawan), jadi punya tab sendiri dan tidak dicampur ke tab Game. Setiap fungsi di sini mengisi satu kelompok
 * (SettingsGroup di SettingsScreen). Nilainya disimpan oleh [RustSettingsStore] ke config milik mesin sendiri dan
 * berlaku pada PLAY berikutnya.
 */

/**
 * Membaca ulang config mesin dari berkas setiap tab dibuka. Tidak menggambar apa pun. Nilai kontrol yang pemain ubah
 * dari sidebar di dalam game lebih dulu diambil ke Amber ([RustControlSync]), supaya tab ini menampilkannya.
 */
@Composable
fun RustSettingsLoader() {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            SettingsManager.syncFromDisk()
            RustControlSync.sync(context, push = false)
        }
        RustSettingsStore.reload(context)
    }
}

/** Baris keterangan: judul + keterangan di kiri, nilai teks di kanan (tidak bisa diketuk). */
@Composable
private fun RustInfoRow(title: String, desc: String?, value: String, warn: Boolean = false) {
    SettingFrame(title, desc) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SettingRowText(title = title, desc = desc, modifier = Modifier.weight(1f))
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = value,
                color = if (warn) AmberUi.Danger else AmberUi.Text,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

/** Status mesin dan sumber daya game, plus catatan bahwa pengaturan ini hanya untuk instance Rust. */
@Composable
fun RustStatusRows() {
    val context = LocalContext.current
    val availability = remember { StarlingEngine.availability(context) }
    val installed = remember { StarlingEngine.gameInstalled(context) }

    val unavailable = availability as? StarlingEngine.Availability.Unavailable
    val lowRam = (availability as? StarlingEngine.Availability.Ready)?.lowRam == true
    RustInfoRow(
        title = "Mesin Rust",
        desc = when {
            unavailable != null -> unavailable.reason
            lowRam -> StarlingEngine.LOW_RAM_WARNING
            else -> "Pengganti seluruh client Java: tanpa JVM dan tanpa mod Java."
        },
        value = if (unavailable != null) "Tidak tersedia" else "Siap",
        warn = unavailable != null
    )
    SettingDivider()
    RustInfoRow(
        title = "Sumber daya game",
        desc = "Diunduh lewat tombol UNDUH, sekitar 500 MiB.",
        value = if (installed) "Terpasang" else "Belum diunduh"
    )
    SettingDivider()
    RustInfoRow(
        title = "Versi Minecraft",
        desc = "Satu-satunya versi yang dikerjakan mesin ini.",
        value = StarlingEngine.SUPPORTED_MC_VERSION
    )
    SettingDivider()
    SettingFrame(
        "Berlaku untuk instance Rust",
        "Pilihan di tab ini dipakai instance Rust saja dan berlaku pada PLAY berikutnya. Instance Vanilla, Fabric, dan Forge tidak terpengaruh."
    ) {
        SettingRowText(
            title = "Berlaku untuk instance Rust",
            desc = "Pilihan di tab ini dipakai instance Rust saja dan berlaku pada PLAY berikutnya. Instance Vanilla, Fabric, dan Forge tidak terpengaruh.",
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp)
        )
    }
    SettingDivider()
    SettingFrame(
        "Rust memakai sebagian pilihan",
        "Mesin Rust memakai Renderer, Skala resolusi, Batas pekerja chunk, Mode performa (hanya Hemat baterai), Kurangi animasi game, Sederhanakan daun, dan Rekam performa dari tab ini. Nilai yang diubah di dalam game Rust tetap dipakai sampai pilihannya diubah lagi di sini. Log dan diagnostik setiap sesi Rust tersimpan di Pengaturan > Log game."
    ) {
        SettingRowText(
            title = "Rust memakai sebagian pilihan",
            desc = "Mesin Rust memakai Renderer, Skala resolusi, Batas pekerja chunk, Mode performa (hanya Hemat baterai), Kurangi animasi game, Sederhanakan daun, dan Rekam performa dari tab ini. Nilai yang diubah di dalam game Rust tetap dipakai sampai pilihannya diubah lagi di sini. Log dan diagnostik setiap sesi Rust tersimpan di Pengaturan > Log game.",
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp)
        )
    }
}

/** Renderer dan skala resolusi. */
@Composable
fun RustGraphicsRows() {
    val context = LocalContext.current
    val s by RustSettingsStore.settings.collectAsState()

    SettingChoiceRow(
        title = "Renderer Rust",
        desc = "Kompatibel paling aman untuk semua HP. Vulkan cepat memakai batching GPU. OpenGL ES masih eksperimental.",
        options = listOf(
            RustSettingsStore.RENDERER_COMPAT to "Vulkan kompatibel",
            "vulkan" to "Vulkan cepat",
            "open-gl" to "OpenGL ES"
        ),
        selected = s.renderer,
        onSelect = { value -> RustSettingsStore.update(context) { it.copy(renderer = value) } }
    )
    SettingDivider()
    SettingSliderRow(
        title = "Skala resolusi Rust",
        desc = "Menurunkan resolusi render membuat game lebih ringan, gambar jadi lebih buram.",
        valueText = "${s.renderScale}%",
        value = s.renderScale.toFloat(),
        valueRange = 25f..100f,
        steps = 14,
        onValueChange = { raw ->
            val percent = raw.roundToInt().coerceIn(25, 100)
            RustSettingsStore.update(context) { it.copy(renderScale = percent) }
        },
        footer = {
            Row(
                modifier = Modifier
                    .padding(top = 8.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RustSettingsStore.RENDER_SCALE_PRESETS.forEach { preset ->
                    SettingChip(
                        text = "$preset%",
                        selected = s.renderScale == preset,
                        onClick = { RustSettingsStore.update(context) { it.copy(renderScale = preset) } }
                    )
                }
            }
        }
    )
    SettingDivider()
    SettingSwitchRow(
        title = "Sederhanakan daun (eksperimental)",
        desc = "Menyederhanakan dedaunan yang rapat agar lebih ringan. Tampilan daun berubah dan fitur ini masih eksperimental. Berlaku di PLAY berikutnya.",
        checked = s.leafCulling,
        onCheckedChange = { on -> RustSettingsStore.update(context) { it.copy(leafCulling = on) } }
    )
}

/** Mode performa, animasi, laju layar, petunjuk performa, batas pekerja chunk, dan cache. */
@Composable
fun RustPerformanceRows() {
    val context = LocalContext.current
    val s by RustSettingsStore.settings.collectAsState()

    SettingChoiceRow(
        title = "Mode performa",
        desc = "Normal memakai bawaan mesin. Super hemat menurunkan jarak render, partikel, awan, dan bayangan. Hemat baterai membatasi 60 FPS dengan VSync. FPS maksimum melepas batas FPS dan mematikan VSync. Mode ini mengubah pengaturan video game saat PLAY.",
        options = listOf(
            RustSettingsStore.PERF_NORMAL to "Normal",
            RustSettingsStore.PERF_SUPER to "Super hemat",
            RustSettingsStore.PERF_BATTERY to "Hemat baterai",
            RustSettingsStore.PERF_FPS to "FPS maksimum"
        ),
        selected = s.perfMode,
        onSelect = { value -> RustSettingsStore.update(context) { it.copy(perfMode = value) } }
    )
    SettingDivider()
    SettingSwitchRow(
        title = "Kurangi animasi game",
        desc = "Mematikan tekstur beranimasi, fade chunk, goyangan kamera saat berjalan, dan blur menu. Lebih ringan di HP lemah.",
        checked = s.gameAnimationsOff,
        onCheckedChange = { on -> RustSettingsStore.update(context) { it.copy(gameAnimationsOff = on) } }
    )
    SettingDivider()
    SettingChoiceRow(
        title = "Laju layar",
        desc = "Permintaan ke Android, bukan batas FPS game. Laju yang tidak didukung layar bisa diabaikan.",
        options = RustSettingsStore.DISPLAY_RATES.map { hz -> hz to (if (hz == 0) "Bawaan sistem" else "$hz Hz") },
        selected = s.displayHz,
        onSelect = { hz -> RustSettingsStore.update(context) { it.copy(displayHz = hz) } }
    )
    SettingDivider()
    SettingSwitchRow(
        title = "Petunjuk performa",
        desc = "Memberi tahu Android bahwa game butuh performa stabil. Hanya berguna di HP yang mendukungnya.",
        checked = s.performanceHints,
        onCheckedChange = { on -> RustSettingsStore.update(context) { it.copy(performanceHints = on) } }
    )
    SettingDivider()
    SettingSliderRow(
        title = "Batas pekerja chunk",
        desc = "Batas pekerja yang membuat dan merakit chunk, bukan semua utas aplikasi. Nilai kecil mengurangi beban CPU tetapi memuat dunia lebih lambat.",
        valueText = if (s.workerLimit == 0) "Tanpa batas" else "${s.workerLimit}",
        value = s.workerLimit.toFloat(),
        valueRange = 0f..RustSettingsStore.MAX_WORKERS.toFloat(),
        steps = RustSettingsStore.MAX_WORKERS - 1,
        onValueChange = { raw ->
            val limit = raw.roundToInt().coerceIn(0, RustSettingsStore.MAX_WORKERS)
            RustSettingsStore.update(context) { it.copy(workerLimit = limit) }
        },
        // 0 tampil sebagai "Tanpa batas", jadi satuannya tidak boleh diambil dari teks itu
        editUnit = ""
    )
    SettingDivider()
    SettingSwitchRow(
        title = "Unggah chunk cepat",
        desc = "Menaikkan jatah unggah mesh chunk ke GPU menjadi 4 MiB per frame, dibuat untuk mengurangi tersendat saat bergerak dan memuat dunia. Menyala secara bawaan. Matikan bila game malah terasa patah-patah. Berlaku di PLAY berikutnya.",
        checked = s.fastChunkUpload,
        onCheckedChange = { on -> RustSettingsStore.update(context) { it.copy(fastChunkUpload = on) } }
    )
    SettingDivider()
    SettingChoiceRow(
        title = "Cache RAM",
        desc = "Suara yang sudah didekode (80%) dan buffer mesh kosong (20%), dibuat ulang dengan kualitas sama. Bukan batas total RAM atau VRAM. Nilai kecil bisa menambah kerja CPU.",
        options = RustSettingsStore.CACHE_BUDGETS.map { mib -> mib to (if (mib == 0) "Bawaan (80 MiB)" else "$mib MiB") },
        selected = s.cacheBudgetMib,
        onSelect = { mib -> RustSettingsStore.update(context) { it.copy(cacheBudgetMib = mib) } }
    )
}

/** Arah layar, rasio, mode layar penuh, dan area poni. */
@Composable
fun RustScreenRows() {
    val context = LocalContext.current
    val s by RustSettingsStore.settings.collectAsState()

    SettingChoiceRow(
        title = "Arah layar",
        desc = "Arah layar saat bermain. Bawaannya landscape.",
        options = listOf(
            "landscape" to "Landscape",
            "reverse-landscape" to "Landscape terbalik",
            "portrait" to "Portrait",
            "reverse-portrait" to "Portrait terbalik",
            "auto" to "Otomatis"
        ),
        selected = s.orientation,
        onSelect = { value -> RustSettingsStore.update(context) { it.copy(orientation = value) } }
    )
    SettingDivider()
    SettingChoiceRow(
        title = "Rasio layar",
        desc = "Membatasi tampilan game ke rasio tertentu. Asli mengikuti rasio layar HP.",
        options = listOf(
            "native" to "Asli",
            "wide" to "16:9",
            "classic" to "4:3",
            "square" to "1:1"
        ),
        selected = s.aspect,
        onSelect = { value -> RustSettingsStore.update(context) { it.copy(aspect = value) } }
    )
    SettingDivider()
    SettingSwitchRow(
        title = "Layar penuh imersif",
        desc = "Menyembunyikan bilah navigasi dan bilah status saat bermain. Mati secara bawaan: di sebagian HP bisa membuat game macet.",
        checked = s.immersive,
        onCheckedChange = { on -> RustSettingsStore.update(context) { it.copy(immersive = on) } }
    )
    SettingDivider()
    SettingSwitchRow(
        title = "Hindari poni layar",
        desc = "Menggeser tampilan game agar tidak tertutup lubang kamera atau poni.",
        checked = s.avoidCutout,
        onCheckedChange = { on -> RustSettingsStore.update(context) { it.copy(avoidCutout = on) } }
    )
}

/** Perangkat input utama mesin. */
@Composable
fun RustControlRows() {
    val context = LocalContext.current
    val s by RustSettingsStore.settings.collectAsState()
    val launcher by SettingsManager.settings.collectAsState()

    SettingSwitchRow(
        title = "Kontrol Amber",
        desc = "Posisi, ukuran, dan tombol layar mengikuti editor kontrol Amber, jadi hanya ada satu set kontrol. Matikan untuk memakai kontrol bawaan mesin. Berlaku di PLAY berikutnya.",
        checked = launcher.rustAmberControls,
        onCheckedChange = { on ->
            SettingsManager.updateSettings(context, SettingsManager.settings.value.copy(rustAmberControls = on))
        }
    )
    SettingDivider()
    SettingSwitchRow(
        title = "Menu garis tiga",
        desc = "Tombol bergaris tiga di layar game yang membuka menu cepat mesin (preset, kontrol, pengaturan). Warnanya mengikuti aksen Amber. Berlaku di PLAY berikutnya.",
        checked = launcher.rustControlHub,
        onCheckedChange = { on ->
            SettingsManager.updateSettings(context, SettingsManager.settings.value.copy(rustControlHub = on))
        }
    )
    // Nilai yang sama dengan sidebar di dalam game: diubah di sini atau di sana, keduanya ikut (RustControlSync).
    if (launcher.rustAmberControls) {
        SettingDivider()
        SettingSliderRow(
            title = "Sensitivitas kamera",
            desc = "Kecepatan kamera berputar saat jari digeser. Disamakan dengan sidebar di dalam game Rust: yang diubah di salah satunya ikut berubah di yang lain. Berlaku di PLAY berikutnya.",
            valueText = "${launcher.rustSensitivity}%",
            value = launcher.rustSensitivity.toFloat(),
            valueRange = 10f..300f,
            steps = 57,
            onValueChange = { raw ->
                val percent = raw.roundToInt().coerceIn(10, 300)
                SettingsManager.updateSettings(context, SettingsManager.settings.value.copy(rustSensitivity = percent))
            }
        )
        SettingDivider()
        SettingSliderRow(
            title = "Ukuran tombol",
            desc = "Skala semua tombol di layar Rust. Ikut berubah bila diubah dari sidebar di dalam game.",
            valueText = "${launcher.rustButtonScale}%",
            value = launcher.rustButtonScale.toFloat(),
            valueRange = 50f..200f,
            steps = 29,
            onValueChange = { raw ->
                val percent = raw.roundToInt().coerceIn(50, 200)
                SettingsManager.updateSettings(context, SettingsManager.settings.value.copy(rustButtonScale = percent))
            }
        )
        SettingDivider()
        SettingSwitchRow(
            title = "Balik sumbu Y",
            desc = "Menggeser jari ke atas menunduk, ke bawah menengadah.",
            checked = launcher.rustInvertY,
            onCheckedChange = { on ->
                SettingsManager.updateSettings(context, SettingsManager.settings.value.copy(rustInvertY = on))
            }
        )
        SettingDivider()
        SettingSwitchRow(
            title = "Mode kidal",
            desc = "Menukar sisi kiri dan kanan tombol di layar.",
            checked = launcher.rustLeftHanded,
            onCheckedChange = { on ->
                SettingsManager.updateSettings(context, SettingsManager.settings.value.copy(rustLeftHanded = on))
            }
        )
        SettingDivider()
        SettingSwitchRow(
            title = "Lompat otomatis",
            desc = "Karakter melompat sendiri saat menabrak satu blok.",
            checked = launcher.rustAutoJump,
            onCheckedChange = { on ->
                SettingsManager.updateSettings(context, SettingsManager.settings.value.copy(rustAutoJump = on))
            }
        )
        SettingDivider()
        SettingSwitchRow(
            title = "Getar",
            desc = "Getaran singkat saat tombol di layar disentuh.",
            checked = launcher.rustVibrate,
            onCheckedChange = { on ->
                SettingsManager.updateSettings(context, SettingsManager.settings.value.copy(rustVibrate = on))
            }
        )
    }
    SettingDivider()
    SettingChoiceRow(
        title = "Perangkat input",
        desc = "Otomatis memilih sendiri antara layar sentuh, keyboard dan mouse, atau gamepad sesuai yang terpasang.",
        options = listOf(
            "auto" to "Otomatis",
            "touch" to "Layar sentuh",
            "keyboard-mouse" to "Keyboard dan mouse",
            "controller" to "Gamepad"
        ),
        selected = s.inputHost,
        onSelect = { value -> RustSettingsStore.update(context) { it.copy(inputHost = value) } }
    )
}

/** Rekaman performa untuk laporan masalah: dinyalakan, dimainkan sebentar, lalu dibagikan. */
@Composable
fun RustDiagnosticRows() {
    val context = LocalContext.current
    val s by RustSettingsStore.settings.collectAsState()

    SettingSwitchRow(
        title = "Rekam performa",
        desc = "Merekam waktu frame dan pembuatan chunk saat bermain (sampai 30 menit) ke laporan di HP ini. Laporan tidak berisi akun, chat, atau nama dunia. Perekaman menambah sedikit beban, jadi matikan lagi bila tidak diperlukan. Berlaku di PLAY berikutnya.",
        checked = s.recordPerformance,
        onCheckedChange = { on -> RustSettingsStore.update(context) { it.copy(recordPerformance = on) } }
    )
    SettingDivider()
    SettingActionRow(
        title = "Bagikan laporan performa",
        desc = "Mengirim laporan rekaman terakhir lewat aplikasi pilihanmu, misalnya untuk dilampirkan saat melaporkan game yang lambat.",
        actionLabel = "Bagikan",
        onClick = { RustPerformanceReport.share(context) }
    )
}

/** Server yang langsung dimasuki saat PLAY, dan tombol setel ulang. */
@Composable
fun RustGameRows() {
    val context = LocalContext.current
    val s by RustSettingsStore.settings.collectAsState()

    // Teks isian dipegang di sini agar kursor tidak melompat; disamakan ulang bila config selesai dibaca.
    var text by remember { mutableStateOf(s.server) }
    LaunchedEffect(s.server) {
        if (RustSettingsStore.cleanServer(text) != s.server) text = s.server
    }

    SettingFrame(
        "Server otomatis",
        "Kosongkan untuk bermain di dunia sendiri. Bila diisi, PLAY langsung masuk ke server ini."
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 9.dp)
        ) {
            SettingRowText(
                title = "Server otomatis",
                desc = "Kosongkan untuk bermain di dunia sendiri. Bila diisi, PLAY langsung masuk ke server ini."
            )
            Spacer(modifier = Modifier.height(8.dp))
            NuxTextField(
                value = text,
                onValueChange = { raw ->
                    val cleaned = RustSettingsStore.cleanServer(raw)
                    text = cleaned
                    RustSettingsStore.update(context) { it.copy(server = cleaned) }
                },
                placeholder = "Contoh: mc.contoh.com:25565"
            )
        }
    }
    SettingDivider()
    SettingActionRow(
        title = "Setel ulang pengaturan Rust",
        desc = "Mengembalikan semua pilihan di tab ini ke bawaan mesin. Instance dan dunia tidak disentuh.",
        actionLabel = "Setel ulang",
        onClick = {
            RustSettingsStore.reset(context)
            text = ""
            Toast.makeText(context, "Pengaturan Rust dikembalikan ke bawaan.", Toast.LENGTH_SHORT).show()
        },
        danger = true
    )
}

/** Lirik di game: keterangan cara mod Amber Lyrics mendeteksi lagu. Tidak ada izin yang perlu diberikan. */
@Composable
fun RustLyricsRows() {
    RustInfoRow(
        title = "Cara mendeteksi lagu",
        desc = "Saat game Rust berjalan, Amber mendengarkan siaran (broadcast) dari pemutar musik. Tidak memakai Akses notifikasi dan tidak membaca notifikasi apa pun. Yang dipakai hanya judul, artis, album, dan posisi lagu.",
        value = "Tanpa izin"
    )
    SettingDivider()
    RustInfoRow(
        title = "Pemutar yang didukung",
        desc = "Spotify: hidupkan Device Broadcast Status di pengaturan aplikasi Spotify. Pemutar lain yang mengirim siaran musik standar Android (com.android.music), Samsung Music, dan Amazon Music juga bisa terdeteksi. Pemutar yang tidak mengirim siaran tidak terdeteksi. Lirik muncul setelah lagu berganti atau diputar atau dijeda, karena siaran hanya dikirim saat ada perubahan. Judul dan artis dikirim ke lrclib.net untuk mencari liriknya.",
        value = "Siaran"
    )
}
