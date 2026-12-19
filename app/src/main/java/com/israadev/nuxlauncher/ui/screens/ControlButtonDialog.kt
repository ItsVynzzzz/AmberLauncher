package com.israadev.nuxlauncher.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import com.israadev.nuxlauncher.ui.components.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.israadev.nuxlauncher.core.controls.ControlLimits
import com.israadev.nuxlauncher.core.controls.ControlLook
import com.israadev.nuxlauncher.core.controls.KeycodeCatalog
import com.israadev.nuxlauncher.core.controls.models.ControlShowMode
import com.israadev.nuxlauncher.core.controls.models.CustomControlButton
import com.israadev.nuxlauncher.ui.components.EditableValue
import com.israadev.nuxlauncher.ui.components.NuxDialog
import com.israadev.nuxlauncher.ui.control.drawControlIcon
import com.israadev.nuxlauncher.ui.control.isMenuPill
import com.israadev.nuxlauncher.ui.i18n.Text
import com.movtery.inputmap.keycodes.LwjglGlfwKeycode
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

// Warna editor tombol (gaya gelap-kuning, sama dengan bar atas editor dan bagian makro).
private val Gold = Color(0xFFFFD60A)
private val GoldSoft = Color(0xFFFFE566)
private val Cream = Color(0xFFE9E4CC)
private val Ink = Color(0xFF111111)
private val RailDark = Color(0xFF121212)
private val CardDark = Color(0xFF1B1B1B)
private val FieldDark = Color(0xFF242424)
private val LineDark = Color(0xFF313131)
private val DangerDark = Color(0xFF3E181B)
private val DangerText = Color(0xFFFF8A80)

private val CardShape = RoundedCornerShape(10.dp)
private val FieldShape = RoundedCornerShape(8.dp)

/** Dialog memudar sampai segini saat slider disentuh; latar gelap di belakangnya hilang seluruhnya. */
private const val FADED_CARD_ALPHA = 0.10f

/** Seluruh dialog (huruf dan ukuran) sedikit dikecilkan supaya tidak menutupi layar HP yang kecil. */
private const val DIALOG_DENSITY_SCALE = 0.88f

/** Sama dengan gelap bawaan NuxDialog. */
private const val DIALOG_SCRIM_ALPHA = 0.62f

/** Setelah jari lepas, dialog menunggu sebentar sebelum muncul lagi (supaya hasilnya sempat dilihat). */
private const val REVEAL_DELAY_MS = 450L

/**
 * Mencatat slider atau tombol -/+ yang sedang disentuh. Selama ada yang disentuh, dialog memudar dan
 * kapsul kecil menampilkan nama serta nilainya, jadi perubahan pada tombol di kanvas tidak tertutup dialog.
 */
@Stable
private class AdjustTracker {
    var touching by mutableIntStateOf(0)
    var label by mutableStateOf("")
    var value by mutableStateOf("")
    val active: Boolean get() = touching > 0
}

private val LocalAdjustTracker = compositionLocalOf<AdjustTracker?> { null }

/** Tab di dialog pengaturan satu tombol kontrol. */
internal enum class ControlButtonTab(val label: String, val icon: ImageVector) {
    INFO("Umum", Icons.Outlined.Info),
    SIZE("Ukuran", Icons.Outlined.OpenInFull),
    STYLE("Gaya", Icons.Outlined.Palette),
    ACTION("Aksi", Icons.Outlined.TouchApp),
    MACRO("Makro", Icons.Outlined.Bolt)
}

/** Tombol sistem tidak punya tab Aksi dan Makro; joystick dan scroll tidak punya tab Makro. */
private fun tabsFor(b: CustomControlButton): List<ControlButtonTab> = ControlButtonTab.entries.filter {
    when (it) {
        ControlButtonTab.ACTION -> !b.isSystem
        ControlButtonTab.MACRO -> !b.isSystem && !b.isScroll && !b.isJoystick
        else -> true
    }
}

/** Mengubah tombol yang sedang diatur berdasarkan isinya yang terbaru. */
private typealias ButtonUpdate = ((CustomControlButton) -> CustomControlButton) -> Unit

/**
 * Dialog pengaturan satu tombol: daftar tab di kiri, isi tab di kanan, dan baris aksi di bawah.
 * Semua perubahan langsung diterapkan ke tombolnya (disimpan permanen lewat SIMPAN / SELESAI di editor).
 *
 * [xRange] dan [yRange] = batas posisi pusat tombol (persen layar) supaya tombol tetap utuh di layar.
 * [onPickKey] membuka pemilih tombol: "MAIN" untuk fungsi tombol, "COMBO" untuk menambah ke kombinasi.
 * [tab] dipegang pemanggil, jadi tombol berikutnya dibuka di tab yang sama.
 */
@Composable
internal fun ControlButtonDialog(
    button: CustomControlButton,
    tab: ControlButtonTab,
    onTabChange: (ControlButtonTab) -> Unit,
    xRange: ClosedFloatingPointRange<Float>,
    yRange: ClosedFloatingPointRange<Float>,
    onUpdate: ((CustomControlButton) -> CustomControlButton) -> Unit,
    onShowModeChange: (String) -> Unit,
    onPickKey: (String) -> Unit,
    onOpenMacroBuilder: () -> Unit,
    onPreview: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val tabs = tabsFor(button)
    val active = if (tab in tabs) tab else ControlButtonTab.INFO

    // Saat slider atau tombol -/+ disentuh, dialog memudar supaya perubahan di tombol terlihat.
    val tracker = remember { AdjustTracker() }
    var seeThrough by remember { mutableStateOf(false) }
    LaunchedEffect(tracker.active) {
        if (tracker.active) {
            seeThrough = true
        } else if (seeThrough) {
            delay(REVEAL_DELAY_MS)
            seeThrough = false
        }
    }
    val fadeCard = animateFloatAsState(
        targetValue = if (seeThrough) FADED_CARD_ALPHA else 1f,
        animationSpec = tween(durationMillis = if (seeThrough) 90 else 220),
        label = "dialogFade"
    )
    val fadeScrim = animateFloatAsState(
        targetValue = if (seeThrough) 0f else DIALOG_SCRIM_ALPHA,
        animationSpec = tween(durationMillis = if (seeThrough) 90 else 220),
        label = "dialogScrim"
    )

    NuxDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier
            .imePadding()
            .widthIn(max = 580.dp)
            .heightIn(max = 400.dp),
        fillMaxHeight = true,
        densityScale = DIALOG_DENSITY_SCALE,
        scrimAlpha = { fadeScrim.value },
        cardAlpha = { fadeCard.value },
        overlay = {
            // Nama dan nilai yang sedang diatur; di sisi layar yang jauh dari tombolnya.
            AnimatedVisibility(
                visible = seeThrough,
                modifier = Modifier
                    .align(if (button.yPercent >= 50f) Alignment.TopCenter else Alignment.BottomCenter)
                    .padding(vertical = 2.dp),
                enter = fadeIn(tween(90)),
                exit = fadeOut(tween(200))
            ) {
                AdjustHud(tracker.label, tracker.value)
            }
        }
    ) {
        CompositionLocalProvider(LocalAdjustTracker provides tracker) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    // Daftar tab
                    Column(
                        modifier = Modifier
                            .width(80.dp)
                            .fillMaxHeight()
                            .background(RailDark)
                            .verticalScroll(rememberScrollState())
                            .padding(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        tabs.forEach { item ->
                            RailTab(
                                tab = item,
                                selected = item == active,
                                marked = item == ControlButtonTab.MACRO && button.isMacro,
                                onClick = { onTabChange(item) }
                            )
                        }
                    }

                    // Isi tab; tiap tab mulai dari atas.
                    key(active) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState())
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TabIntro(introFor(active))
                            when (active) {
                                ControlButtonTab.INFO -> InfoTab(button, onUpdate, onShowModeChange)
                                ControlButtonTab.SIZE -> SizeTab(button, xRange, yRange, onUpdate)
                                ControlButtonTab.STYLE -> StyleTab(button, onUpdate)
                                ControlButtonTab.ACTION -> ActionTab(button, onUpdate, onPickKey)
                                ControlButtonTab.MACRO -> MacroTab(button, onUpdate, onPickKey, onOpenMacroBuilder)
                            }
                        }
                    }
                }

                Divider()

                // Baris aksi: selalu terlihat di tab mana pun.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BarButton(
                        text = "Pratinjau",
                        icon = Icons.Outlined.Visibility,
                        onClick = onPreview,
                        modifier = Modifier.weight(1f)
                    )
                    if (!button.isSystem) {
                        BarButton(
                            text = "Hapus",
                            icon = Icons.Outlined.Delete,
                            onClick = onDelete,
                            modifier = Modifier.weight(1f),
                            fill = DangerDark,
                            edge = DangerDark,
                            tint = DangerText
                        )
                        BarButton(
                            text = "Duplikat",
                            icon = Icons.Outlined.ContentCopy,
                            onClick = onDuplicate,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    BarButton(
                        text = "Tutup",
                        icon = Icons.Outlined.Check,
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        fill = Gold,
                        edge = GoldSoft,
                        tint = Ink
                    )
                }
            }
        }
    }
}

// =============================================================================
// ISI TAB
// =============================================================================

@Composable
private fun InfoTab(
    button: CustomControlButton,
    onUpdate: ButtonUpdate,
    onShowModeChange: (String) -> Unit
) {
    SettingCard {
        SectionTitle("Nama di tombol:")
        if (button.isSystem) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(FieldDark.copy(alpha = 0.6f), FieldShape)
                    .border(1.dp, LineDark, FieldShape)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(button.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text("🔒 Tetap", color = GoldSoft, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(FieldDark, FieldShape)
                    .border(1.dp, LineDark, FieldShape)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                if (button.name.isEmpty()) {
                    Text("Ketik nama, misalnya Lompat", color = Color(0xFF8C8774), fontSize = 13.sp)
                }
                BasicTextField(
                    value = button.name,
                    onValueChange = { name -> onUpdate { it.copy(name = name) } },
                    textStyle = TextStyle(color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold),
                    cursorBrush = SolidColor(Gold),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    if (button.isSystem) {
        // Tombol sistem: fungsinya tetap, hanya dijelaskan.
        SettingCard {
            SectionTitle("Fungsi tombol:")
            Text(systemActionText(button.systemAction), color = GoldSoft, fontWeight = FontWeight.Bold, fontSize = 11.sp)
            Note("🔒 Tombol bawaan launcher: fungsinya tetap dan tidak bisa dihapus.")
        }
    } else {
        // Kapan tombol tampil: selalu / saat main / saat menu (tombol sistem selalu tampil).
        SettingCard {
            val current = if (ControlShowMode.isValid(button.showMode)) button.showMode else ControlShowMode.ALWAYS
            SectionTitle("Kapan tombol ini muncul?")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    ControlShowMode.ALWAYS to "Selalu",
                    ControlShowMode.GAME to "Saat main",
                    ControlShowMode.MENU to "Saat menu"
                ).forEach { (mode, label) ->
                    MacroTypeChip(
                        label = label,
                        chosen = current == mode,
                        onClick = { onShowModeChange(mode) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Note(
                when (current) {
                    ControlShowMode.GAME -> "Hanya terlihat saat bermain. Tombol hilang ketika inventori, chat, atau menu game terbuka."
                    ControlShowMode.MENU -> "Hanya terlihat saat inventori, chat, atau menu game terbuka."
                    else -> "Selalu terlihat, baik saat bermain maupun saat inventori atau chat terbuka."
                }
            )
        }
    }
}

@Composable
private fun SizeTab(
    button: CustomControlButton,
    xRange: ClosedFloatingPointRange<Float>,
    yRange: ClosedFloatingPointRange<Float>,
    onUpdate: ButtonUpdate
) {
    SettingCard {
        if (button.isJoystick) {
            StepSlider(
                label = "Ukuran joystick:",
                startLabel = "Kecil",
                endLabel = "Besar",
                valueText = "${button.widthDp} dp",
                value = button.widthDp.toFloat(),
                range = ControlLimits.MIN_JOYSTICK_DP.toFloat()..ControlLimits.MAX_JOYSTICK_DP.toFloat(),
                step = 1f
            ) { v ->
                val d = v.roundToInt()
                onUpdate { it.copy(widthDp = d, heightDp = d, cornerRadiusDp = d / 2) }
            }
        } else {
            // Pil menu: lebarnya selalu dua kali tinggi, jadi cukup satu slider ukuran.
            if (!button.isMenuPill()) {
                StepSlider(
                    label = "Lebar tombol:",
                    startLabel = "Kecil",
                    endLabel = "Besar",
                    valueText = "${button.widthDp} dp",
                    value = button.widthDp.toFloat(),
                    range = ControlLimits.MIN_SIZE_DP.toFloat()..ControlLimits.MAX_WIDTH_DP.toFloat(),
                    step = 1f
                ) { v -> onUpdate { it.copy(widthDp = v.roundToInt()) } }
            }
            StepSlider(
                label = if (button.isMenuPill()) "Ukuran tombol menu:" else "Tinggi tombol:",
                startLabel = "Kecil",
                endLabel = "Besar",
                valueText = "${button.heightDp} dp",
                value = button.heightDp.toFloat(),
                range = ControlLimits.MIN_SIZE_DP.toFloat()..ControlLimits.MAX_HEIGHT_DP.toFloat(),
                step = 1f
            ) { v -> onUpdate { it.copy(heightDp = v.roundToInt()) } }
        }
    }

    SettingCard {
        PositionSlider("Posisi kiri-kanan:", "Kiri", "Kanan", button.xPercent, xRange) { x -> onUpdate { it.copy(xPercent = x) } }
        PositionSlider("Posisi atas-bawah:", "Atas", "Bawah", button.yPercent, yRange) { y -> onUpdate { it.copy(yPercent = y) } }
    }
    SeeThroughTip()
}

@Composable
private fun PositionSlider(
    label: String,
    startLabel: String,
    endLabel: String,
    percent: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    // Tombol selebar layar atau lebih tidak bisa digeser pada sumbu itu.
    val movable = range.start < range.endInclusive
    StepSlider(
        label = label,
        valueText = "${percent.roundToInt()}%",
        value = percent,
        range = if (movable) range else 0f..100f,
        step = 1f,
        enabled = movable,
        startLabel = startLabel,
        endLabel = endLabel,
        hint = if (movable) null else "Tidak bisa digeser ke arah ini karena tombol sudah memenuhi layar.",
        onChange = onChange
    )
}

@Composable
private fun StyleTab(button: CustomControlButton, onUpdate: ButtonUpdate) {
    SettingCard {
        StepSlider(
            label = "Kejelasan tombol:",
            valueText = "${(button.opacity * 100).roundToInt()}%",
            value = button.opacity,
            // Tombol sistem (menu, FPS, keyboard) tidak boleh hilang, jadi batas bawahnya tetap 15%.
            range = (if (button.isSystem) 0.15f else ControlLimits.MIN_OPACITY)..1.0f,
            step = 0.05f,
            startLabel = if (button.isSystem) "Samar" else "Hilang",
            endLabel = "Jelas",
            hint = if (button.isSystem) {
                "Makin kecil, tombol makin tembus pandang. 100% = terlihat penuh."
            } else {
                "Makin kecil, tombol makin tembus pandang. 0% = tidak terlihat sama sekali, tapi tetap bisa disentuh " +
                    "(di editor tampil sebagai garis putus-putus)."
            },
            editScale = 100f
        ) { v -> onUpdate { it.copy(opacity = (v * 100).roundToInt() / 100f) } }

        // Joystick selalu bulat.
        if (!button.isJoystick) {
            StepSlider(
                label = "Bentuk sudut:",
                valueText = "${button.cornerRadiusDp} dp",
                value = button.cornerRadiusDp.toFloat(),
                range = 0f..ControlLimits.MAX_CORNER_DP.toFloat(),
                step = 1f,
                startLabel = "Kotak",
                endLabel = "Bulat",
                hint = "Geser ke kiri untuk sudut tajam, ke kanan untuk sudut membulat."
            ) { v -> onUpdate { it.copy(cornerRadiusDp = v.roundToInt()) } }
        } else {
            Note("Joystick selalu berbentuk bulat.")
        }
    }
    // Tombol sistem punya tampilan tetap (selalu terlihat); warna dan ikon hanya untuk tombol biasa.
    if (!button.isSystem) {
        ColorCard(button, onUpdate)
        if (!button.isJoystick && !button.isScroll) IconCard(button, onUpdate)
    }
    SeeThroughTip()
}

/** Kartu pilihan warna: tampilan bawaan, deretan warna cepat, lalu penggeser nuansa dan terang untuk warna sendiri. */
@Composable
private fun ColorCard(button: CustomControlButton, onUpdate: ButtonUpdate) {
    // Nuansa, kepekatan, dan terang dipegang di sini (bukan dihitung ulang dari warna tersimpan) supaya penggeser
    // tidak bergeser sendiri akibat pembulatan warna.
    val seed = remember(button.id) {
        ControlLook.toHsv(if (button.color != ControlLook.NO_COLOR) button.color else ControlLook.PALETTE[2])
    }
    var hue by remember(button.id) { mutableFloatStateOf(seed[0]) }
    var sat by remember(button.id) { mutableFloatStateOf(seed[1]) }
    var bright by remember(button.id) { mutableFloatStateOf(seed[2].coerceAtLeast(MIN_BRIGHT)) }
    val current = ControlLook.normalizeColor(button.color)

    fun pushColor() {
        val argb = ControlLook.fromHsv(hue, sat, bright)
        onUpdate { it.copy(color = argb) }
    }

    SettingCard {
        SectionTitle("Warna tombol:")
        Note("Mewarnai isian dan garis tepi tombol. Pilih \"Bawaan\" untuk kembali ke tampilan semula.")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StyleChoiceChip("Bawaan", current == ControlLook.NO_COLOR) { onUpdate { it.copy(color = ControlLook.NO_COLOR) } }
            if (current != ControlLook.NO_COLOR) {
                Text(ControlLook.hex(current), fontSize = 11.sp, fontWeight = FontWeight.Black, color = GoldSoft)
            }
        }
        ControlLook.PALETTE.chunked(5).forEach { row ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { argb ->
                    val picked = current == argb
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(30.dp)
                            .clip(FieldShape)
                            .background(Color(argb), FieldShape)
                            .border(if (picked) 2.dp else 1.dp, if (picked) Gold else LineDark, FieldShape)
                            .clickable {
                                val hsv = ControlLook.toHsv(argb)
                                hue = hsv[0]
                                sat = hsv[1]
                                bright = hsv[2].coerceAtLeast(MIN_BRIGHT)
                                onUpdate { it.copy(color = argb) }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (picked) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = null,
                                tint = if (ControlLook.isLight(argb)) Ink else Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }
        if (current != ControlLook.NO_COLOR) {
            StepSlider(
                label = "Nuansa:",
                valueText = "${hue.roundToInt()}°",
                value = hue,
                range = 0f..360f,
                step = 5f
            ) { v ->
                hue = v
                // Abu-abu dan putih tidak punya nuansa: beri warna dulu supaya geseran terlihat.
                if (sat < 0.05f) sat = 0.75f
                pushColor()
            }
            StepSlider(
                label = "Terang:",
                valueText = "${(bright * 100).roundToInt()}%",
                value = bright,
                range = MIN_BRIGHT..1f,
                step = 0.05f,
                editScale = 100f
            ) { v ->
                bright = v
                pushColor()
            }
        }
    }
}

/** Batas gelap penggeser "Terang": warna hampir hitam hilang di balik layar game dan nuansanya tidak terbaca. */
private const val MIN_BRIGHT = 0.25f

/** Jumlah kotak ikon per baris di pemilih ikon. */
private const val ICONS_PER_ROW = 6

/** Kartu pilihan ikon: "Aa" memakai nama tombol sebagai tulisan, sisanya gambar. */
@Composable
private fun IconCard(button: CustomControlButton, onUpdate: ButtonUpdate) {
    SettingCard {
        SectionTitle("Ikon tombol:")
        Note("Pilih gambar untuk tombol ini, atau \"Aa\" untuk menampilkan nama tombol sebagai tulisan.")
        // Nama ikon yang tidak dikenal digambar sebagai nama tombol (lihat skinSpecFor), jadi dianggap "Aa".
        val shownAsText = button.icon !in ControlLook.ICONS_ALL
        (listOf("") + ControlLook.ICONS_PICKABLE).chunked(ICONS_PER_ROW).forEach { row ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { name ->
                    IconTile(
                        name = name,
                        selected = if (name.isEmpty()) shownAsText else button.icon == name,
                        modifier = Modifier.weight(1f)
                    ) { onUpdate { it.copy(icon = name) } }
                }
                repeat(ICONS_PER_ROW - row.size) { Spacer(modifier = Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun IconTile(name: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val tone = if (selected) Gold else Cream
    Box(
        modifier = modifier
            .height(38.dp)
            .clip(FieldShape)
            .background(if (selected) Color(0x33FFD60A) else FieldDark, FieldShape)
            .border(if (selected) 2.dp else 1.dp, if (selected) Gold else LineDark, FieldShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        if (name.isEmpty()) {
            Text("Aa", fontSize = 13.sp, fontWeight = FontWeight.Black, color = tone)
        } else {
            Canvas(modifier = Modifier.size(26.dp)) {
                drawControlIcon(name, size.width / 2f, size.height / 2f, size.width, tone)
            }
        }
    }
}

/** Pilihan kecil berbentuk kapsul dengan tanda terpilih (bingkai kuning). */
@Composable
private fun StyleChoiceChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .background(if (selected) Color(0x33FFD60A) else FieldDark, RoundedCornerShape(6.dp))
            .border(if (selected) 2.dp else 1.dp, if (selected) Gold else LineDark, RoundedCornerShape(6.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(label, fontSize = 11.sp, color = if (selected) Gold else GoldSoft, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun ActionTab(
    button: CustomControlButton,
    onUpdate: ButtonUpdate,
    onPickKey: (String) -> Unit
) {
    if (button.isJoystick) {
        SettingCard {
            SectionTitle("Jenis tombol:")
            Text("🕹 Joystick untuk berjalan", color = GoldSoft, fontWeight = FontWeight.Black, fontSize = 11.sp)
            Note("Geser ke segala arah untuk berjalan. Menggantikan tombol W, A, S, D.")
        }
        SettingCard {
            SwitchRow(
                title = "Otomatis berlari:",
                note = "Dorong joystick sampai ke tepi lingkaran untuk berlari. Matikan jika ingin berlari memakai tombol CTRL sendiri.",
                checked = button.autoSprint
            ) { on -> onUpdate { it.copy(autoSprint = on) } }
        }
    } else {
        SettingCard {
            SectionTitle("Fungsi tombol:")
            val mappedName = remember(button) { mappedKeyName(button) }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(FieldDark, FieldShape)
                    .border(1.dp, LineDark, FieldShape)
                    .clickable { onPickKey("MAIN") }
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(mappedName, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, modifier = Modifier.weight(1f, fill = false))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Ganti >", color = GoldSoft, fontWeight = FontWeight.Black, fontSize = 11.sp)
            }
            Note("Ketuk kotak di atas untuk memilih tombol keyboard atau klik mouse.")
        }
        SettingCard {
            SwitchRow(
                title = "Tahan otomatis:",
                note = "Nyala: ketuk sekali, tombol tetap tertahan sampai diketuk lagi. Mati: tombol hanya aktif selama jarimu menekannya.",
                checked = button.isToggle
            ) { on -> onUpdate { it.copy(isToggle = on) } }
        }
    }
}

@Composable
private fun MacroTab(
    button: CustomControlButton,
    onUpdate: ButtonUpdate,
    onPickKey: (String) -> Unit,
    onOpenMacroBuilder: () -> Unit
) {
    SettingCard(edge = if (button.isMacro) Gold else LineDark) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("⚡ Mode Makro", fontSize = 11.sp, fontWeight = FontWeight.Black, color = if (button.isMacro) GoldSoft else Color.White)
                    if (button.isMacro) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .background(Color(0x33FFD60A), RoundedCornerShape(4.dp))
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                        ) {
                            Text("AKTIF", fontSize = 8.sp, fontWeight = FontWeight.Black, color = GoldSoft)
                        }
                    }
                }
                Note("Satu ketukan menjalankan beberapa langkah otomatis. Fitur lanjutan.")
            }
            Spacer(modifier = Modifier.width(8.dp))
            GoldSwitch(button.isMacro) { on -> onUpdate { it.copy(isMacro = on) } }
        }
    }

    if (!button.isMacro) return

    MacroBody(button, onUpdate, onPickKey, onOpenMacroBuilder)
}

/**
 * Pilihan jenis makro dan pengaturan jenis yang dipilih. Dipakai tab Makro tombol sentuh dan editor makro
 * mouse/keyboard fisik (Pengaturan > Kontrol), jadi keduanya selalu punya pilihan dan batas yang sama.
 */
@Composable
internal fun MacroBody(
    button: CustomControlButton,
    onUpdate: (((CustomControlButton) -> CustomControlButton)) -> Unit,
    onPickKey: (String) -> Unit,
    onOpenMacroBuilder: () -> Unit
) {
    SettingCard {
        SectionTitle("Pilih jenis makro:")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MacroTypeChip("⌨ Ketik chat", button.macroType == "COMMAND", { onUpdate { it.copy(macroType = "COMMAND") } }, Modifier.weight(1f))
            MacroTypeChip("🔗 Kombinasi", button.macroType == "COMBO", { onUpdate { it.copy(macroType = "COMBO") } }, Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MacroTypeChip("⚡ Klik cepat", button.macroType == "TURBO", { onUpdate { it.copy(macroType = "TURBO") } }, Modifier.weight(1f))
            // Urutan Aksi: beberapa key/klik/jeda/ketik dalam satu tombol.
            MacroTypeChip(
                label = "🎬 Urutan Aksi",
                chosen = button.macroType == "SEQUENCE",
                onClick = {
                    onUpdate { it.copy(macroType = "SEQUENCE") }
                    // Belum ada aksi: langsung buka Pembuat Makro supaya tidak bingung mulai dari mana.
                    if (button.macroSteps.isEmpty()) onOpenMacroBuilder()
                },
                modifier = Modifier.weight(1f)
            )
        }
        macroTypeSummary(button.macroType).takeIf { it.isNotEmpty() }?.let { Note(it) }
    }

    when (button.macroType) {
        "COMMAND" -> SettingCard { CommandMacro(button, onUpdate) }
        "COMBO" -> SettingCard { ComboMacro(button, onUpdate, onPickKey) }
        "TURBO" -> SettingCard { TurboMacro(button, onUpdate) }
        "SEQUENCE" -> SettingCard {
            MacroSequenceSummary(button = button, onOpen = onOpenMacroBuilder)
        }
    }
}

/**
 * Untuk makro mouse/keyboard fisik jenis Klik cepat dan Kombinasi: apa yang diklik atau ditekan, dan apakah
 * makro nyala terus setelah pemicunya ditekan sekali. Untuk jenis lain tidak ada yang ditampilkan: Ketik chat
 * dan Urutan Aksi sudah memuat semuanya sendiri.
 */
@Composable
internal fun PhysicalMacroOutput(
    button: CustomControlButton,
    onUpdate: (((CustomControlButton) -> CustomControlButton)) -> Unit,
    onPickKey: (String) -> Unit
) {
    val turbo = button.macroType == "TURBO"
    if (!turbo && button.macroType != "COMBO") return
    SettingCard {
        SectionTitle(if (turbo) "Yang diklik:" else "Ditekan setelah kombinasi:")
        val mappedName = remember(button) { mappedKeyName(button) }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(FieldDark, FieldShape)
                .border(1.dp, LineDark, FieldShape)
                .clickable { onPickKey("MAIN") }
                .padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(mappedName, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, modifier = Modifier.weight(1f, fill = false))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Ganti >", color = GoldSoft, fontWeight = FontWeight.Black, fontSize = 11.sp)
        }
        Note(
            if (turbo) "Klik atau tombol yang dikirim berulang-ulang ke game. Klik kiri untuk menyerang atau menghancurkan, klik kanan untuk memakai atau memasang."
            else "Tombol atau klik yang ditekan setelah semua tombol di kombinasi."
        )
    }
    SettingCard {
        SwitchRow(
            title = "Nyala terus:",
            note = "Nyala: tekan pemicu sekali untuk memulai, tekan lagi untuk berhenti. Mati: makro hanya jalan selama pemicunya ditahan.",
            checked = button.isToggle
        ) { on -> onUpdate { it.copy(isToggle = on) } }
    }
}

/** Makro "Chat/Perintah": teks yang diketik otomatis. */
@Composable
private fun CommandMacro(button: CustomControlButton, onUpdate: ButtonUpdate) {
    SectionTitle("Teks yang akan diketik:")
    BasicTextField(
        value = button.macroCommand,
        onValueChange = { command -> onUpdate { it.copy(macroCommand = command) } },
        textStyle = TextStyle(color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
        cursorBrush = SolidColor(GoldSoft),
        modifier = Modifier
            .fillMaxWidth()
            .background(RailDark, FieldShape)
            .border(1.dp, LineDark, FieldShape)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        decorationBox = { innerTextField ->
            if (button.macroCommand.isEmpty()) {
                Text(
                    text = "Contoh: /home atau Halo semua!",
                    color = Color(0xFF8C8774),
                    fontSize = 11.sp
                )
            }
            innerTextField()
        }
    )

    Note("Pilih cepat:")
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        listOf("/gamemode c", "/gamemode s", "/spawn", "/home").forEach { sample ->
            QuickChip(sample) { onUpdate { it.copy(macroCommand = sample) } }
        }
    }
    Note("Diawali / untuk perintah game. Teks biasa dikirim sebagai pesan chat.")
}

/** Makro "Kombinasi": beberapa key yang dijalankan berurutan dari atas ke bawah. */
@Composable
private fun ComboMacro(
    button: CustomControlButton,
    onUpdate: ButtonUpdate,
    onPickKey: (String) -> Unit
) {
    // Layout lama hanya menyimpan satu key (macroComboKey).
    val keys = remember(button.macroComboKeys, button.macroComboKey) {
        if (button.macroComboKeys.isNotEmpty()) {
            button.macroComboKeys
        } else if (button.macroComboKey != 0) {
            listOf(button.macroComboKey)
        } else {
            emptyList()
        }
    }

    fun setKeys(updated: List<Int>) {
        onUpdate { it.copy(macroComboKeys = updated, macroComboKey = updated.firstOrNull() ?: 0) }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        SectionTitle("Tombol yang ditekan (berurutan):")
        if (keys.isNotEmpty()) {
            Text(
                text = "Hapus Semua",
                fontSize = 10.sp,
                color = DangerText,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clickable { setKeys(emptyList()) }
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
        }
    }

    if (keys.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(RailDark, FieldShape)
                .border(1.dp, LineDark, FieldShape)
                .padding(vertical = 10.dp, horizontal = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Belum ada tombol. Tambahkan lewat tombol di bawah.",
                color = GoldSoft,
                fontSize = 10.sp
            )
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            keys.forEachIndexed { index, keyCode ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(RailDark, FieldShape)
                        .border(1.dp, LineDark, FieldShape)
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .background(Color(0x33FFD60A), RoundedCornerShape(4.dp))
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                        ) {
                            Text("#${index + 1}", fontSize = 9.sp, fontWeight = FontWeight.Black, color = GoldSoft)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = KeycodeCatalog.getKeyName(keyCode),
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            maxLines = 1
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(DangerDark, CircleShape)
                            .clickable { setKeys(keys.toMutableList().apply { removeAt(index) }) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("✕", fontSize = 10.sp, color = DangerText, fontWeight = FontWeight.Black)
                    }
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(FieldDark, FieldShape)
            .border(1.dp, LineDark, FieldShape)
            .clickable { onPickKey("COMBO") }
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("+", fontSize = 12.sp, color = GoldSoft, fontWeight = FontWeight.Black)
            Spacer(modifier = Modifier.width(4.dp))
            Text("Tambah tombol", fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold)
        }
    }

    Note("Tambah Cepat:")
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        listOf(
            "F3" to LwjglGlfwKeycode.GLFW_KEY_F3,
            "B" to LwjglGlfwKeycode.GLFW_KEY_B,
            "SHIFT" to LwjglGlfwKeycode.GLFW_KEY_LEFT_SHIFT,
            "CTRL" to LwjglGlfwKeycode.GLFW_KEY_LEFT_CONTROL,
            "ALT" to LwjglGlfwKeycode.GLFW_KEY_LEFT_ALT,
            "Q" to LwjglGlfwKeycode.GLFW_KEY_Q
        ).forEach { (label, code) ->
            QuickChip("+ $label") { setKeys(keys + code) }
        }
    }
    Note("Dijalankan berurutan dari atas (#1) ke bawah setiap kali tombol ini ditekan.")
}

/** Makro "Klik cepat": tekan-lepas berulang selama ditahan. */
@Composable
private fun TurboMacro(button: CustomControlButton, onUpdate: ButtonUpdate) {
    val cps = (1000f / button.macroTurboIntervalMs.coerceAtLeast(1L)).roundToInt()
    StepSlider(
        label = "Jeda antar klik:",
        valueText = "${button.macroTurboIntervalMs} ms (~$cps klik/detik)",
        value = button.macroTurboIntervalMs.toFloat(),
        range = 40f..500f,
        step = 5f,
        startLabel = "Cepat",
        endLabel = "Lambat",
        hint = "Makin kecil angkanya, klik makin cepat.",
        seeThrough = false
    ) { v -> onUpdate { it.copy(macroTurboIntervalMs = v.toLong()) } }
    MacroJitterSlider(button.macroJitterPercent) { percent ->
        onUpdate { it.copy(macroJitterPercent = percent) }
    }
}

// =============================================================================
// BAGIAN KECIL
// =============================================================================

/** Satu kalimat pembuka di atas isi tiap tab, supaya pengguna baru langsung paham fungsinya. */
private fun introFor(tab: ControlButtonTab): String = when (tab) {
    ControlButtonTab.INFO -> "Nama tombol dan kapan tombol ini muncul di layar."
    ControlButtonTab.SIZE -> "Atur seberapa besar tombol dan di mana letaknya di layar."
    ControlButtonTab.STYLE -> "Atur tampilan tombol: seberapa jelas terlihat, warna, ikon, dan seberapa bulat sudutnya."
    ControlButtonTab.ACTION -> "Tentukan apa yang terjadi saat tombol ini ditekan."
    ControlButtonTab.MACRO -> "Satu tombol bisa menjalankan beberapa langkah sekaligus. Fitur lanjutan, boleh dilewati."
}

/** Penjelasan singkat jenis makro yang sedang dipilih. */
private fun macroTypeSummary(type: String): String = when (type) {
    "COMMAND" -> "Membuka chat game, mengetik teks di bawah, lalu mengirimnya."
    "COMBO" -> "Menekan beberapa tombol keyboard satu per satu, berurutan."
    "TURBO" -> "Mengklik terus-menerus dengan sangat cepat selama tombol ditahan."
    "SEQUENCE" -> "Susun sendiri langkahnya: tekan tombol, klik, tunggu, atau ketik teks."
    else -> ""
}

@Composable
private fun TabIntro(text: String) {
    Text(
        text = text,
        fontSize = 11.5.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
        color = GoldSoft,
        modifier = Modifier.padding(horizontal = 2.dp)
    )
}

/** Petunjuk bahwa dialog memudar sendiri saat slider digeser. */
@Composable
private fun SeeThroughTip() {
    Note("💡 Tips: saat kamu menggeser, jendela ini otomatis memudar supaya perubahan di tombol terlihat jelas.")
}

/** Kapsul kecil berisi nama dan nilai yang sedang diatur, tetap jelas saat dialog memudar. */
@Composable
private fun AdjustHud(label: String, value: String) {
    val shape = RoundedCornerShape(50)
    Row(
        modifier = Modifier
            .background(Color(0xCC121212), shape)
            .border(1.dp, Gold, shape)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Cream, maxLines = 1)
        Text(value, fontSize = 12.sp, fontWeight = FontWeight.Black, color = Gold, maxLines = 1)
    }
}

@Composable
private fun RailTab(
    tab: ControlButtonTab,
    selected: Boolean,
    marked: Boolean,
    onClick: () -> Unit
) {
    val tint = if (selected) Ink else Cream
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(if (selected) Gold else Color.Transparent, CardShape)
            .clickable { onClick() }
            .padding(vertical = 6.dp, horizontal = 2.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Icon(imageVector = tab.icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
            Text(
                text = tab.label,
                color = tint,
                fontSize = 10.5.sp,
                fontWeight = if (selected) FontWeight.Black else FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        // Titik kecil: makro tombol ini sedang aktif.
        if (marked) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 8.dp)
                    .size(6.dp)
                    .background(if (selected) Ink else Gold, CircleShape)
            )
        }
    }
}

@Composable
private fun BarButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fill: Color = FieldDark,
    edge: Color = LineDark,
    tint: Color = Color.White
) {
    Row(
        modifier = modifier
            .height(38.dp)
            .clip(FieldShape)
            .background(fill, FieldShape)
            .border(1.dp, edge, FieldShape)
            .clickable { onClick() }
            .padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = text,
            color = tint,
            fontSize = 12.sp,
            fontWeight = FontWeight.Black,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SettingCard(
    edge: Color = LineDark,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(CardDark, CardShape)
            .border(1.dp, edge, CardShape)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        content = content
    )
}

@Composable
private fun Divider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(LineDark)
    )
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = Cream)
}

@Composable
private fun Note(text: String) {
    Text(text, fontSize = 11.sp, lineHeight = 14.sp, color = Color(0xFFC4BEA6))
}

/**
 * Slider dengan tombol - dan + di kiri-kanan untuk mengatur sedikit demi sedikit.
 * [startLabel] dan [endLabel] = arti ujung kiri dan kanan slider, [hint] = penjelasan singkat di bawahnya.
 * Selama disentuh dialog memudar (lihat [AdjustTracker]), kecuali [seeThrough] = false untuk pengaturan
 * yang tidak mengubah tampilan tombol.
 */
@Composable
private fun StepSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    step: Float,
    enabled: Boolean = true,
    startLabel: String? = null,
    endLabel: String? = null,
    hint: String? = null,
    seeThrough: Boolean = true,
    // Angka di kanan bisa diketuk untuk mengetik nilai pas. [editScale] = pengali dari nilai slider ke angka yang
    // tampil (nilai 0..1 yang tampil sebagai persen = 100f). Satuan di dialog diambil dari [valueText] ("dp", "%").
    editScale: Float = 1f,
    onChange: (Float) -> Unit
) {
    val tracker = LocalAdjustTracker.current
    val sliderSource = remember { MutableInteractionSource() }
    val dragging by sliderSource.collectIsDraggedAsState()
    val pressing by sliderSource.collectIsPressedAsState()
    var stepHeld by remember { mutableStateOf(false) }
    val touching = seeThrough && enabled && (dragging || pressing || stepHeld)
    if (tracker != null) {
        DisposableEffect(touching) {
            if (touching) tracker.touching += 1
            onDispose { if (touching) tracker.touching -= 1 }
        }
        if (touching) {
            SideEffect {
                tracker.label = label
                tracker.value = valueText
            }
        }
    }

    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SectionTitle(label)
            val editLo = kotlin.math.ceil(range.start * editScale - 0.001f).toInt()
            val editHi = kotlin.math.floor(range.endInclusive * editScale + 0.001f).toInt()
            if (enabled && editScale > 0f && editHi > editLo) {
                EditableValue(
                    text = valueText,
                    title = label.trimEnd(':'),
                    value = (value * editScale).roundToInt().coerceIn(editLo, editHi),
                    min = editLo,
                    max = editHi,
                    unit = valueText.dropWhile { it.isDigit() || it == '.' || it == ',' }.trim().substringBefore(' '),
                    onSet = { n -> onChange((n / editScale).coerceIn(range.start, range.endInclusive)) },
                    color = GoldSoft,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Black
                )
            } else {
                Text(valueText, fontSize = 12.5.sp, fontWeight = FontWeight.Black, color = GoldSoft)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StepButton(
                icon = Icons.Outlined.Remove,
                enabled = enabled && value > range.start,
                onHold = { stepHeld = it }
            ) {
                onChange((value - step).coerceIn(range.start, range.endInclusive))
            }
            Slider(
                value = value.coerceIn(range.start, range.endInclusive),
                onValueChange = onChange,
                valueRange = range,
                enabled = enabled,
                interactionSource = sliderSource,
                modifier = Modifier.weight(1f),
                colors = SliderDefaults.colors(
                    thumbColor = Gold,
                    activeTrackColor = Gold,
                    inactiveTrackColor = Color(0xFF2E2E2E)
                )
            )
            StepButton(
                icon = Icons.Outlined.Add,
                enabled = enabled && value < range.endInclusive,
                onHold = { stepHeld = it }
            ) {
                onChange((value + step).coerceIn(range.start, range.endInclusive))
            }
        }
        if (startLabel != null && endLabel != null) {
            // Sejajar dengan slider: lebar tombol (34 dp) + jarak (8 dp) di kiri dan kanan.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 42.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Note(startLabel)
                Note(endLabel)
            }
        }
        if (hint != null) {
            Note(hint)
        }
    }
}

@Composable
private fun StepButton(
    icon: ImageVector,
    enabled: Boolean,
    onHold: (Boolean) -> Unit = {},
    onClick: () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val held by source.collectIsPressedAsState()
    LaunchedEffect(held, enabled) { onHold(held && enabled) }
    Box(
        modifier = Modifier
            .alpha(if (enabled) 1f else 0.35f)
            .size(34.dp)
            .clip(FieldShape)
            .background(if (held) Color(0xFF343434) else FieldDark, FieldShape)
            .border(1.dp, LineDark, FieldShape)
            .clickable(interactionSource = source, indication = LocalIndication.current, enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = GoldSoft, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun SwitchRow(
    title: String,
    note: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Note(note)
        }
        Spacer(modifier = Modifier.width(8.dp))
        GoldSwitch(checked, onChange)
    }
}

@Composable
private fun GoldSwitch(checked: Boolean, onChange: (Boolean) -> Unit) {
    Switch(
        checked = checked,
        onCheckedChange = onChange,
        colors = SwitchDefaults.colors(
            checkedThumbColor = Ink,
            checkedTrackColor = Gold,
            uncheckedThumbColor = Color(0xFF757575),
            uncheckedTrackColor = Color(0xFF2E2E2E)
        )
    )
}

@Composable
private fun QuickChip(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .background(FieldDark, RoundedCornerShape(6.dp))
            .border(1.dp, LineDark, RoundedCornerShape(6.dp))
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Text(label, fontSize = 10.sp, color = GoldSoft, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

private fun systemActionText(action: String): String = when (action) {
    "FPS" -> "Tampilkan atau sembunyikan angka FPS (ukuran kelancaran game)"
    "KEYBOARD" -> "Buka atau tutup keyboard layar"
    "HIDE_GUI" -> "Sembunyikan atau tampilkan semua tombol layar"
    "MENU", "CLOSE" -> "Tombol menu: ikon gerigi membuka menu, ikon mata menyembunyikan atau menampilkan tombol layar"
    else -> "Aksi bawaan launcher"
}

/** Nama fungsi yang terpasang pada tombol biasa. */
private fun mappedKeyName(b: CustomControlButton): String = when {
    b.isScroll -> "Scroll mouse (geser naik/turun untuk ganti item)"
    b.isMouseButton -> when (b.mouseButton) {
        LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_LEFT -> "Klik kiri mouse (serang/hancurkan)"
        LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_RIGHT -> "Klik kanan mouse (pakai/pasang)"
        LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_MIDDLE -> "Klik tengah mouse (ambil blok)"
        else -> "Mouse Btn ${b.mouseButton}"
    }
    else -> KeycodeCatalog.ALL_KEYS.firstOrNull { it.keyCode == b.keyCode }?.displayName
        ?: "Key Code ${b.keyCode}"
}
