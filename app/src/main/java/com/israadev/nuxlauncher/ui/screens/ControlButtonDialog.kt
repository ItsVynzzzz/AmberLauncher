package com.israadev.nuxlauncher.ui.screens

import com.israadev.nuxlauncher.ui.theme.AmberFonts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import com.israadev.nuxlauncher.core.controls.models.HiddenUi
import com.israadev.nuxlauncher.ui.control.drawControlButton
import com.israadev.nuxlauncher.ui.control.skinSpecFor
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
import com.israadev.nuxlauncher.ui.control.shownWidthDp
import com.israadev.nuxlauncher.ui.i18n.Text
import com.movtery.inputmap.keycodes.LwjglGlfwKeycode
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

// Warna dialog: diambil dari skema Material 3 di ControlDialogTheme.kt (amber lembut di atas gelap hangat).
private val Accent = ControlDialogScheme.primary
private val AccentText = ControlDialogScheme.primary
private val OnPanel = ControlDialogScheme.onSurface
private val OnAccent = ControlDialogScheme.onPrimary
private val RailBg = ControlDialogScheme.surface
private val CardBg = ControlDialogScheme.surfaceContainerHigh
private val FieldBg = ControlDialogScheme.surfaceContainerHighest
private val Hairline = ControlDialogScheme.outlineVariant
private val DangerBg = ControlDialogScheme.errorContainer
private val Danger = ControlDialogScheme.error

private val Ty = ControlDialogTypography
private val FieldShape = RoundedCornerShape(12.dp)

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
        containerColor = ControlDialogScheme.surfaceContainerLow,
        containerEdge = SolidColor(ControlDialogScheme.outlineVariant.copy(alpha = 0.7f)),
        containerCorner = 28.dp,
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
        ControlDialogTheme {
            CompositionLocalProvider(LocalAdjustTracker provides tracker) {
                Row(modifier = Modifier.fillMaxSize()) {
                    // Rail tab ala Material 3: ikon dengan indikator kapsul di belakang yang terpilih.
                    Column(
                        modifier = Modifier
                            .width(84.dp)
                            .fillMaxHeight()
                            .background(RailBg)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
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

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        // Judul dan isi tab; tiap tab mulai dari atas.
                        key(active) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            ) {
                                DialogHeader(active, introFor(active, button), button)
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .verticalScroll(rememberScrollState())
                                        .padding(horizontal = 16.dp, vertical = 4.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    when (active) {
                                        ControlButtonTab.INFO -> InfoTab(button, onUpdate, onShowModeChange)
                                        ControlButtonTab.SIZE -> SizeTab(button, xRange, yRange, onUpdate)
                                        ControlButtonTab.STYLE -> StyleTab(button, onUpdate)
                                        ControlButtonTab.ACTION -> ActionTab(button, onUpdate, onPickKey)
                                        ControlButtonTab.MACRO -> MacroTab(button, onUpdate, onPickKey, onOpenMacroBuilder)
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                }
                            }
                        }

                        Divider()

                        // Baris aksi: selalu terlihat di tab mana pun.
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ActionButton(
                                text = "Pratinjau",
                                icon = Icons.Outlined.Visibility,
                                onClick = onPreview,
                                modifier = Modifier.weight(1f),
                                kind = ActionKind.Tonal
                            )
                            if (!button.isSystem) {
                                ActionButton(
                                    text = "Hapus",
                                    icon = Icons.Outlined.Delete,
                                    onClick = onDelete,
                                    modifier = Modifier.weight(1f),
                                    kind = ActionKind.Danger
                                )
                                ActionButton(
                                    text = "Duplikat",
                                    icon = Icons.Outlined.ContentCopy,
                                    onClick = onDuplicate,
                                    modifier = Modifier.weight(1f),
                                    kind = ActionKind.Tonal
                                )
                            }
                            ActionButton(
                                text = "Tutup",
                                icon = Icons.Outlined.Check,
                                onClick = onDismiss,
                                modifier = Modifier.weight(1f),
                                kind = ActionKind.Primary
                            )
                        }
                    }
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
                    .background(FieldBg, FieldShape)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(button.name, style = Ty.titleSmall, color = OnPanel)
                Text("🔒 Tetap", style = Ty.labelMedium, color = AccentText)
            }
        } else {
            OutlinedTextField(
                value = button.name,
                onValueChange = { name -> onUpdate { it.copy(name = name) } },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                textStyle = Ty.bodyLarge.copy(color = OnPanel, fontWeight = FontWeight.SemiBold),
                placeholder = {
                    Text("Ketik nama, misalnya Lompat", style = Ty.bodyMedium, color = ControlDialogScheme.outline)
                },
                shape = FieldShape,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Accent,
                    unfocusedBorderColor = ControlDialogScheme.outline,
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedTextColor = OnPanel,
                    unfocusedTextColor = OnPanel,
                    cursorColor = Accent
                )
            )
        }
    }

    if (button.isSystem) {
        // Tombol sistem: fungsinya tetap, hanya dijelaskan.
        SettingCard {
            SectionTitle("Fungsi tombol:")
            Text(systemActionText(button.systemAction), style = Ty.bodyMedium, color = AccentText)
            Note("🔒 Tombol bawaan launcher: fungsinya tetap dan tidak bisa dihapus.")
            if (button.isMenuPill()) Note("Atur tampilan tombol saat UI disembunyikan di tab Gaya.")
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
    // Pil menu: tampilannya saat UI disembunyikan (putih polos, tanpa kapsul, gerigi disembunyikan, dan lain-lain).
    if (button.isMenuPill()) MenuHiddenUiCards(button, onUpdate)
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
                Text(ControlLook.hex(current), fontSize = 11.sp, fontWeight = FontWeight.Black, color = AccentText)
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
                            .border(if (picked) 2.dp else 1.dp, if (picked) Accent else Hairline, FieldShape)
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
                                tint = if (ControlLook.isLight(argb)) OnAccent else Color.White,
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

/**
 * Pengaturan pil menu saat UI disembunyikan lewat ikon mata (lihat [HiddenUi]): pratinjau dua keadaan, bentuk (kapsul,
 * ikon saja, tak terlihat), warna ikon, kejelasan, gerigi, coretan pada mata, dan pudar sendiri. Semuanya disimpan di
 * tombol menu pada tata letak, jadi ikut tersimpan dan ikut diekspor bersama tata letaknya.
 */
@Composable
private fun MenuHiddenUiCards(button: CustomControlButton, onUpdate: ButtonUpdate) {
    val look = if (HiddenUi.isValidLook(button.hiddenLook)) button.hiddenLook else HiddenUi.GLASS
    val tint = if (HiddenUi.isValidTint(button.hiddenTint)) button.hiddenTint else HiddenUi.WHITE
    val invisible = look == HiddenUi.INVISIBLE

    SettingCard {
        SectionTitle("Saat UI disembunyikan")
        Note("Tampilan tombol menu setelah ikon mata ditekan dan semua tombol layar disembunyikan.")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MenuPillPreview(button, uiHidden = false, label = "UI tampil", modifier = Modifier.weight(1f))
            MenuPillPreview(button, uiHidden = true, label = "UI disembunyikan", modifier = Modifier.weight(1f))
        }
    }

    SettingCard {
        SectionTitle("Tampilan tombol:")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(
                HiddenUi.GLASS to "Kapsul",
                HiddenUi.PLAIN to "Ikon saja",
                HiddenUi.INVISIBLE to "Tak terlihat"
            ).forEach { (value, label) ->
                ControlChoiceChip(
                    label = label,
                    selected = look == value,
                    onClick = { onUpdate { it.copy(hiddenLook = value) } },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Note(
            when (look) {
                HiddenUi.PLAIN -> "Hanya ikon tanpa kapsul. Paling bersih untuk layar Minecraft tanpa tombol."
                HiddenUi.INVISIBLE ->
                    "Tidak digambar sama sekali, tapi tetap bisa disentuh. Ketuk tempat tombol ini untuk memunculkan UI lagi."
                else -> "Kapsul kaca tipis seperti biasa, tapi lebih redup."
            }
        )
        if (!invisible) {
            SectionTitle("Warna ikon:")
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    HiddenUi.WHITE to "Putih",
                    HiddenUi.GREY to "Abu-abu",
                    HiddenUi.YELLOW to "Kuning"
                ).forEach { (value, label) ->
                    ControlChoiceChip(
                        label = label,
                        selected = tint == value,
                        onClick = { onUpdate { it.copy(hiddenTint = value) } },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    if (!invisible) {
        SettingCard {
            StepSlider(
                label = "Kejelasan saat disembunyikan:",
                valueText = "${(button.hiddenOpacity * 100).roundToInt()}%",
                value = button.hiddenOpacity.coerceIn(HiddenUi.MIN_OPACITY, 1f),
                range = HiddenUi.MIN_OPACITY..1f,
                step = 0.05f,
                startLabel = "Samar",
                endLabel = "Jelas",
                hint = "Makin kecil, tombol makin samar di layar yang bersih. Batas terendah 10%.",
                // Perubahannya tidak terlihat di tombol asli (editor menampilkan keadaan UI tampil), jadi dialog tidak memudar.
                seeThrough = false,
                editScale = 100f
            ) { v ->
                val pct = ((v * 100).roundToInt() / 100f).coerceIn(HiddenUi.MIN_OPACITY, 1f)
                onUpdate { it.copy(hiddenOpacity = pct) }
            }
        }
    }

    SettingCard {
        SwitchRow(
            title = "Tampilkan gerigi:",
            note = "Matikan supaya hanya ikon mata yang terlihat. Selama UI disembunyikan, menu tidak bisa dibuka dari tombol ini.",
            checked = button.hiddenGear
        ) { on -> onUpdate { it.copy(hiddenGear = on) } }
        if (!invisible) {
            Divider()
            SwitchRow(
                title = "Coret ikon mata:",
                note = "Beri garis miring pada ikon mata sebagai penanda UI sedang disembunyikan.",
                checked = button.hiddenSlash
            ) { on -> onUpdate { it.copy(hiddenSlash = on) } }
            Divider()
            SwitchRow(
                title = "Pudar sendiri:",
                note = "Setelah 3 detik tidak disentuh, tombol memudar hampir hilang. Sentuh lagi untuk menerangkannya.",
                checked = button.hiddenAutoFade
            ) { on -> onUpdate { it.copy(hiddenAutoFade = on) } }
        }
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        TextButton(
            onClick = {
                onUpdate {
                    it.copy(
                        hiddenLook = HiddenUi.GLASS,
                        hiddenTint = HiddenUi.WHITE,
                        hiddenOpacity = HiddenUi.DEFAULT_OPACITY,
                        hiddenGear = true,
                        hiddenSlash = true,
                        hiddenAutoFade = false
                    )
                }
            }
        ) {
            Text("Kembalikan ke bawaan", style = Ty.labelLarge)
        }
    }
}

/**
 * Contoh pil menu di atas latar langit dan rumput: [uiHidden] = false memperlihatkan keadaan biasa, true keadaan setelah
 * UI disembunyikan memakai pilihan pemain. Digambar dengan kode yang sama dengan di dalam game ([drawControlButton]).
 * Pil yang terlalu besar dikecilkan supaya muat; "tak terlihat" digambar samar dengan garis putus-putus agar tetap tampak.
 */
@Composable
private fun MenuPillPreview(button: CustomControlButton, uiHidden: Boolean, label: String, modifier: Modifier) {
    val ghost = uiHidden && button.hiddenLook == HiddenUi.INVISIBLE
    val h = minOf(button.heightDp, 56).coerceAtLeast(ControlLimits.MIN_SIZE_DP)
    val w = (button.shownWidthDp().toFloat() * h / button.heightDp.coerceAtLeast(1)).roundToInt()
        .coerceIn(h * 2, maxOf(h * 2, 150))
    val shown = remember(button, ghost, h, w) {
        button.copy(heightDp = h, widthDp = w, hiddenLook = if (ghost) HiddenUi.GLASS else button.hiddenLook)
    }
    val spec = remember(shown, uiHidden) { skinSpecFor(shown, slash = uiHidden) }
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(78.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF7DB4E8), Color(0xFF9CC873), Color(0xFF6E9C4A))
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(width = w.dp, height = h.dp)) {
                drawControlButton(spec, false, fadeMul = if (ghost) 0.4f else 1f)
                if (ghost) {
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.75f),
                        cornerRadius = CornerRadius(size.height / 2f),
                        style = Stroke(width = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)))
                    )
                }
            }
        }
        Text(label, style = Ty.labelMedium, color = ControlDialogScheme.onSurfaceVariant, maxLines = 1)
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
    val cs = ControlDialogScheme
    val tone = if (selected) cs.onPrimaryContainer else cs.onSurfaceVariant
    Box(
        modifier = modifier
            .height(40.dp)
            .clip(FieldShape)
            .background(if (selected) cs.primaryContainer else FieldBg, FieldShape)
            .then(if (selected) Modifier.border(1.5.dp, cs.primary, FieldShape) else Modifier)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        if (name.isEmpty()) {
            Text("Aa", style = Ty.labelLarge, color = tone)
        } else {
            Canvas(modifier = Modifier.size(26.dp)) {
                drawControlIcon(name, size.width / 2f, size.height / 2f, size.width, tone)
            }
        }
    }
}

/** Pilihan kecil bergaya chip M3 (terpilih = isian tonal dan centang). */
@Composable
private fun StyleChoiceChip(label: String, selected: Boolean, onClick: () -> Unit) {
    ControlChoiceChip(label = label, selected = selected, onClick = onClick)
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
            Text("🕹 Joystick untuk berjalan", color = AccentText, fontWeight = FontWeight.Black, fontSize = 11.sp)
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
                    .background(FieldBg, FieldShape)
                    .border(1.dp, Hairline, FieldShape)
                    .clickable { onPickKey("MAIN") }
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(mappedName, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, modifier = Modifier.weight(1f, fill = false))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Ganti >", color = AccentText, fontWeight = FontWeight.Black, fontSize = 11.sp)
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
    SettingCard(edge = if (button.isMacro) Accent else Hairline) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("⚡ Mode Makro", fontSize = 11.sp, fontWeight = FontWeight.Black, color = if (button.isMacro) AccentText else Color.White)
                    if (button.isMacro) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .background(ControlDialogScheme.primaryContainer, RoundedCornerShape(4.dp))
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                        ) {
                            Text("AKTIF", fontSize = 8.sp, fontWeight = FontWeight.Black, color = AccentText)
                        }
                    }
                }
                Note("Satu ketukan menjalankan beberapa langkah otomatis. Fitur lanjutan.")
            }
            Spacer(modifier = Modifier.width(8.dp))
            AccentSwitch(button.isMacro) { on -> onUpdate { it.copy(isMacro = on) } }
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
                .background(FieldBg, FieldShape)
                .border(1.dp, Hairline, FieldShape)
                .clickable { onPickKey("MAIN") }
                .padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(mappedName, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, modifier = Modifier.weight(1f, fill = false))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Ganti >", color = AccentText, fontWeight = FontWeight.Black, fontSize = 11.sp)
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
        textStyle = TextStyle(fontFamily = AmberFonts.family, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
        cursorBrush = SolidColor(AccentText),
        modifier = Modifier
            .fillMaxWidth()
            .background(RailBg, FieldShape)
            .border(1.dp, Hairline, FieldShape)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        decorationBox = { innerTextField ->
            if (button.macroCommand.isEmpty()) {
                Text(
                    text = "Contoh: /home atau Halo semua!",
                    color = ControlDialogScheme.outline,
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
                color = Danger,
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
                .background(RailBg, FieldShape)
                .border(1.dp, Hairline, FieldShape)
                .padding(vertical = 10.dp, horizontal = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Belum ada tombol. Tambahkan lewat tombol di bawah.",
                color = AccentText,
                fontSize = 10.sp
            )
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            keys.forEachIndexed { index, keyCode ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(RailBg, FieldShape)
                        .border(1.dp, Hairline, FieldShape)
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .background(ControlDialogScheme.primaryContainer, RoundedCornerShape(4.dp))
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                        ) {
                            Text("#${index + 1}", fontSize = 9.sp, fontWeight = FontWeight.Black, color = AccentText)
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
                            .background(DangerBg, CircleShape)
                            .clickable { setKeys(keys.toMutableList().apply { removeAt(index) }) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("✕", fontSize = 10.sp, color = Danger, fontWeight = FontWeight.Black)
                    }
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(FieldBg, FieldShape)
            .border(1.dp, Hairline, FieldShape)
            .clickable { onPickKey("COMBO") }
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("+", fontSize = 12.sp, color = AccentText, fontWeight = FontWeight.Black)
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
private fun introFor(tab: ControlButtonTab, button: CustomControlButton): String = when {
    tab == ControlButtonTab.STYLE && button.isMenuPill() ->
        "Atur seberapa jelas tombol menu, bentuk sudutnya, dan tampilannya saat UI disembunyikan."
    else -> introFor(tab)
}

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

/** Petunjuk bahwa dialog memudar sendiri saat slider digeser. */
@Composable
private fun SeeThroughTip() {
    Note("💡 Tips: saat kamu menggeser, jendela ini otomatis memudar supaya perubahan di tombol terlihat jelas.")
}

/** Judul tab (besar) dengan satu kalimat penjelasnya, dan nama tombol yang sedang diatur di kanan. */
@Composable
private fun DialogHeader(tab: ControlButtonTab, intro: String, button: CustomControlButton) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 16.dp, top = 14.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(tab.label, style = Ty.titleLarge, color = OnPanel, maxLines = 1)
            Text(intro, style = Ty.bodySmall, color = ControlDialogScheme.onSurfaceVariant, maxLines = 2)
        }
        Spacer(modifier = Modifier.width(10.dp))
        NameBadge(button)
    }
}

/** Kapsul kecil berisi nama tombol (dengan gembok bila tombol bawaan launcher). */
@Composable
private fun NameBadge(button: CustomControlButton) {
    Surface(
        shape = CircleShape,
        color = FieldBg,
        contentColor = ControlDialogScheme.onSurfaceVariant
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (button.isSystem) {
                Icon(imageVector = Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(14.dp))
            }
            Text(
                text = button.name.ifBlank { "Tanpa nama" },
                style = Ty.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 110.dp)
            )
        }
    }
}

/** Kapsul kecil berisi nama dan nilai yang sedang diatur, tetap jelas saat dialog memudar. */
@Composable
private fun AdjustHud(label: String, value: String) {
    Surface(
        shape = CircleShape,
        color = ControlDialogScheme.surfaceContainerHighest.copy(alpha = 0.96f),
        contentColor = OnPanel,
        shadowElevation = 6.dp,
        border = BorderStroke(1.dp, Hairline)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = Ty.labelMedium, color = ControlDialogScheme.onSurfaceVariant, maxLines = 1)
            Text(value, style = Ty.labelLarge, color = Accent, maxLines = 1)
        }
    }
}

/** Satu item rail ala Material 3: ikon di dalam indikator kapsul (terisi bila terpilih) dengan nama di bawahnya. */
@Composable
private fun RailTab(
    tab: ControlButtonTab,
    selected: Boolean,
    marked: Boolean,
    onClick: () -> Unit
) {
    val cs = ControlDialogScheme
    val indicator by animateColorAsState(
        targetValue = if (selected) cs.secondaryContainer else Color.Transparent,
        animationSpec = tween(durationMillis = 180),
        label = "railIndicator"
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(width = 52.dp, height = 30.dp)
                .background(indicator, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = tab.icon,
                contentDescription = null,
                tint = if (selected) cs.onSecondaryContainer else cs.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            // Titik kecil: makro tombol ini sedang aktif.
            if (marked) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 3.dp, end = 8.dp)
                        .size(7.dp)
                        .background(cs.primary, CircleShape)
                )
            }
        }
        Text(
            text = tab.label,
            style = Ty.labelMedium,
            color = if (selected) cs.onSurface else cs.onSurfaceVariant,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private enum class ActionKind { Primary, Tonal, Danger }

/** Tombol aksi di bawah dialog: M3 Button berbentuk kapsul (utama = amber, tonal = netral, bahaya = merah tonal). */
@Composable
private fun ActionButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: ActionKind = ActionKind.Tonal
) {
    val cs = ControlDialogScheme
    val container = when (kind) {
        ActionKind.Primary -> cs.primary
        ActionKind.Tonal -> cs.secondaryContainer
        ActionKind.Danger -> cs.errorContainer
    }
    val content = when (kind) {
        ActionKind.Primary -> cs.onPrimary
        ActionKind.Tonal -> cs.onSecondaryContainer
        ActionKind.Danger -> cs.onErrorContainer
    }
    Button(
        onClick = onClick,
        modifier = modifier.height(40.dp),
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(containerColor = container, contentColor = content),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
    ) {
        Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(text = text, style = Ty.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Kartu tonal M3 untuk satu kelompok pengaturan. [edge] selain bawaan = bingkai tipis berwarna (mis. makro aktif). */
@Composable
private fun SettingCard(
    edge: Color = Hairline,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = CardBg,
        contentColor = OnPanel,
        border = if (edge != Hairline) BorderStroke(1.dp, edge) else null
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content
        )
    }
}

@Composable
private fun Divider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(Hairline.copy(alpha = 0.6f))
    )
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = Ty.titleSmall, color = OnPanel)
}

@Composable
private fun Note(text: String) {
    Text(text, style = Ty.bodySmall, color = ControlDialogScheme.onSurfaceVariant)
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
                    color = AccentText,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Black
                )
            } else {
                Text(valueText, fontSize = 12.5.sp, fontWeight = FontWeight.Black, color = AccentText)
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
                    thumbColor = Accent,
                    activeTrackColor = Accent,
                    inactiveTrackColor = ControlDialogScheme.surfaceContainerHighest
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
                    .padding(horizontal = 40.dp),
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
    val cs = ControlDialogScheme
    val source = remember { MutableInteractionSource() }
    val held by source.collectIsPressedAsState()
    LaunchedEffect(held, enabled) { onHold(held && enabled) }
    Box(
        modifier = Modifier
            .alpha(if (enabled) 1f else 0.38f)
            .size(32.dp)
            .clip(CircleShape)
            .background(if (held) cs.primaryContainer else cs.secondaryContainer, CircleShape)
            .clickable(interactionSource = source, indication = LocalIndication.current, enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = cs.onSecondaryContainer, modifier = Modifier.size(18.dp))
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
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = Ty.labelLarge, color = OnPanel)
            Note(note)
        }
        Spacer(modifier = Modifier.width(12.dp))
        AccentSwitch(checked, onChange)
    }
}

/** Saklar M3 dengan tanda centang di dalam bulatannya saat menyala. */
@Composable
private fun AccentSwitch(checked: Boolean, onChange: (Boolean) -> Unit) {
    val cs = ControlDialogScheme
    Switch(
        checked = checked,
        onCheckedChange = onChange,
        thumbContent = if (checked) {
            { Icon(imageVector = Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(SwitchDefaults.IconSize)) }
        } else {
            null
        },
        colors = SwitchDefaults.colors(
            checkedThumbColor = cs.onPrimary,
            checkedTrackColor = cs.primary,
            checkedBorderColor = cs.primary,
            checkedIconColor = cs.primary,
            uncheckedThumbColor = cs.outline,
            uncheckedTrackColor = cs.surfaceContainerHighest,
            uncheckedBorderColor = cs.outline
        )
    )
}

/** Usulan kecil yang bisa diketuk (mis. perintah cepat, tombol cepat): chip dengan garis tepi. */
@Composable
private fun QuickChip(label: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = Color.Transparent,
        contentColor = ControlDialogScheme.onSurfaceVariant,
        border = BorderStroke(1.dp, Hairline)
    ) {
        Text(
            text = label,
            style = Ty.labelMedium,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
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
