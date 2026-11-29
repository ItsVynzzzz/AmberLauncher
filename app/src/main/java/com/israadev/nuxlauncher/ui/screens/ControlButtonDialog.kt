package com.israadev.nuxlauncher.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import com.israadev.nuxlauncher.core.controls.KeycodeCatalog
import com.israadev.nuxlauncher.core.controls.models.ControlShowMode
import com.israadev.nuxlauncher.core.controls.models.CustomControlButton
import com.israadev.nuxlauncher.ui.components.NuxDialog
import com.israadev.nuxlauncher.ui.control.isMenuPill
import com.israadev.nuxlauncher.ui.i18n.Text
import com.movtery.inputmap.keycodes.LwjglGlfwKeycode
import kotlin.math.roundToInt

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

    NuxDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier
            .imePadding()
            .widthIn(max = 620.dp)
            .heightIn(max = 440.dp),
        fillMaxHeight = true
    ) {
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
        SectionTitle("Label Teks Tombol:")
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
                    Text("Label tombol...", color = Color(0xFF8C8774), fontSize = 13.sp)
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
            SectionTitle("Tombol / Aksi Input:")
            Text(systemActionText(button.systemAction), color = GoldSoft, fontWeight = FontWeight.Bold, fontSize = 11.sp)
            Note("🔒 Tombol sistem tidak dapat dihapus")
        }
    } else {
        // Kapan tombol tampil: selalu / saat main / saat menu (tombol sistem selalu tampil).
        SettingCard {
            val current = if (ControlShowMode.isValid(button.showMode)) button.showMode else ControlShowMode.ALWAYS
            SectionTitle("Tampil saat:")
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
            Note("Menu = inventori, chat, dan layar lain di dalam game.")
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
                label = "Ukuran Joystick (Diameter):",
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
                    label = "Lebar (Width):",
                    valueText = "${button.widthDp} dp",
                    value = button.widthDp.toFloat(),
                    range = ControlLimits.MIN_SIZE_DP.toFloat()..ControlLimits.MAX_WIDTH_DP.toFloat(),
                    step = 1f
                ) { v -> onUpdate { it.copy(widthDp = v.roundToInt()) } }
            }
            StepSlider(
                label = if (button.isMenuPill()) "Ukuran pil (tinggi):" else "Tinggi (Height):",
                valueText = "${button.heightDp} dp",
                value = button.heightDp.toFloat(),
                range = ControlLimits.MIN_SIZE_DP.toFloat()..ControlLimits.MAX_HEIGHT_DP.toFloat(),
                step = 1f
            ) { v -> onUpdate { it.copy(heightDp = v.roundToInt()) } }
        }
    }

    SettingCard {
        PositionSlider("Posisi horizontal (X):", button.xPercent, xRange) { x -> onUpdate { it.copy(xPercent = x) } }
        PositionSlider("Posisi vertikal (Y):", button.yPercent, yRange) { y -> onUpdate { it.copy(yPercent = y) } }
    }
}

@Composable
private fun PositionSlider(
    label: String,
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
        onChange = onChange
    )
}

@Composable
private fun StyleTab(button: CustomControlButton, onUpdate: ButtonUpdate) {
    SettingCard {
        StepSlider(
            label = "Transparansi (Opacity):",
            valueText = "${(button.opacity * 100).roundToInt()}%",
            value = button.opacity,
            range = 0.15f..1.0f,
            step = 0.05f
        ) { v -> onUpdate { it.copy(opacity = (v * 100).roundToInt() / 100f) } }

        // Joystick selalu bulat.
        if (!button.isJoystick) {
            StepSlider(
                label = "Kebulatan Sudut:",
                valueText = "${button.cornerRadiusDp} dp",
                value = button.cornerRadiusDp.toFloat(),
                range = 0f..ControlLimits.MAX_CORNER_DP.toFloat(),
                step = 1f
            ) { v -> onUpdate { it.copy(cornerRadiusDp = v.roundToInt()) } }
        }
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
            SectionTitle("Tipe Kontrol:")
            Text("🕹 Virtual Analog Joystick (WASD)", color = GoldSoft, fontWeight = FontWeight.Black, fontSize = 11.sp)
            Note("Analog 8-arah halus menggerakkan karakter menggantikan tombol W, A, S, D.")
        }
        SettingCard {
            SwitchRow(
                title = "Lari otomatis:",
                note = "Dorong sampai tepi lingkaran untuk berlari. Matikan bila ingin berlari lewat tombol CTRL sendiri.",
                checked = button.autoSprint
            ) { on -> onUpdate { it.copy(autoSprint = on) } }
        }
    } else {
        SettingCard {
            SectionTitle("Tombol / Aksi Input:")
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
                Text("Ubah >", color = GoldSoft, fontWeight = FontWeight.Black, fontSize = 11.sp)
            }
        }
        SettingCard {
            SwitchRow(
                title = "Mode Toggle:",
                note = "Sekali tap untuk kunci",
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
                    Text("⚡ FITUR MAKRO", fontSize = 11.sp, fontWeight = FontWeight.Black, color = if (button.isMacro) GoldSoft else Color.White)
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
                Note("Jadikan tombol ini sebagai makro otomatis")
            }
            Spacer(modifier = Modifier.width(8.dp))
            GoldSwitch(button.isMacro) { on -> onUpdate { it.copy(isMacro = on) } }
        }
    }

    if (!button.isMacro) return

    SettingCard {
        SectionTitle("Pilih Mode Makro:")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MacroTypeChip("⌨ Chat/Perintah", button.macroType == "COMMAND", { onUpdate { it.copy(macroType = "COMMAND") } }, Modifier.weight(1f))
            MacroTypeChip("🔗 Kombinasi", button.macroType == "COMBO", { onUpdate { it.copy(macroType = "COMBO") } }, Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MacroTypeChip("⚡ Turbo Click", button.macroType == "TURBO", { onUpdate { it.copy(macroType = "TURBO") } }, Modifier.weight(1f))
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
    }

    when (button.macroType) {
        "COMMAND" -> SettingCard { CommandMacro(button, onUpdate) }
        "COMBO" -> SettingCard { ComboMacro(button, onUpdate, onPickKey) }
        "TURBO" -> SettingCard { TurboMacro(button, onUpdate) }
        "SEQUENCE" -> SettingCard {
            Note("Beberapa key, klik, jeda, dan ketik dalam satu tombol.")
            MacroSequenceSummary(button = button, onOpen = onOpenMacroBuilder)
        }
    }
}

/** Makro "Chat/Perintah": teks yang diketik otomatis. */
@Composable
private fun CommandMacro(button: CustomControlButton, onUpdate: ButtonUpdate) {
    SectionTitle("Teks / Perintah yang diketik otomatis:")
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
                    text = "Misal: /gamemode creative atau /home",
                    color = Color(0xFF8C8774),
                    fontSize = 11.sp
                )
            }
            innerTextField()
        }
    )

    Note("Template Cepat:")
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        listOf("/gamemode c", "/gamemode s", "/spawn", "/home").forEach { sample ->
            QuickChip(sample) { onUpdate { it.copy(macroCommand = sample) } }
        }
    }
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
        SectionTitle("Urutan Key Kombinasi:")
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
                text = "Belum ada key kombinasi. Tambahkan key di bawah.",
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
            Text("Tambah Key ke Kombinasi", fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold)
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
    Note("Dieksekusi berurutan dari atas (#1) ke bawah saat ditekan.")
}

/** Makro "Turbo Click": tekan-lepas berulang selama ditahan. */
@Composable
private fun TurboMacro(button: CustomControlButton, onUpdate: ButtonUpdate) {
    val cps = (1000f / button.macroTurboIntervalMs.coerceAtLeast(1L)).roundToInt()
    StepSlider(
        label = "Interval Auto-Click:",
        valueText = "${button.macroTurboIntervalMs} ms (~$cps CPS)",
        value = button.macroTurboIntervalMs.toFloat(),
        range = 40f..500f,
        step = 5f
    ) { v -> onUpdate { it.copy(macroTurboIntervalMs = v.toLong()) } }
    MacroJitterSlider(button.macroJitterPercent) { percent ->
        onUpdate { it.copy(macroJitterPercent = percent) }
    }
    Note("Tombol akan menekan & melepas berulang-ulang sangat cepat secara otomatis saat ditekan.")
}

// =============================================================================
// BAGIAN KECIL
// =============================================================================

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
                fontSize = 9.sp,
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
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = text,
            color = tint,
            fontSize = 11.sp,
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
    Text(text, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Cream)
}

@Composable
private fun Note(text: String) {
    Text(text, fontSize = 9.sp, color = Cream)
}

/** Slider dengan tombol - dan + di kiri-kanan untuk mengatur sedikit demi sedikit. */
@Composable
private fun StepSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    step: Float,
    enabled: Boolean = true,
    onChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SectionTitle(label)
            Text(valueText, fontSize = 11.sp, fontWeight = FontWeight.Black, color = GoldSoft)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StepButton(Icons.Outlined.Remove, enabled && value > range.start) {
                onChange((value - step).coerceIn(range.start, range.endInclusive))
            }
            Slider(
                value = value.coerceIn(range.start, range.endInclusive),
                onValueChange = onChange,
                valueRange = range,
                enabled = enabled,
                modifier = Modifier.weight(1f),
                colors = SliderDefaults.colors(
                    thumbColor = Gold,
                    activeTrackColor = Gold,
                    inactiveTrackColor = Color(0xFF2E2E2E)
                )
            )
            StepButton(Icons.Outlined.Add, enabled && value < range.endInclusive) {
                onChange((value + step).coerceIn(range.start, range.endInclusive))
            }
        }
    }
}

@Composable
private fun StepButton(icon: ImageVector, enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .alpha(if (enabled) 1f else 0.35f)
            .size(32.dp)
            .clip(FieldShape)
            .background(FieldDark, FieldShape)
            .border(1.dp, LineDark, FieldShape)
            .clickable(enabled = enabled) { onClick() },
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
            Text(title, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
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
    "FPS" -> "Indikator FPS In-Game"
    "KEYBOARD" -> "Toggle Keyboard Layar"
    "HIDE_GUI" -> "Sembunyikan/Tampilkan GUI"
    "MENU", "CLOSE" -> "Pil menu: gerigi membuka menu, mata menyembunyikan/menampilkan UI"
    else -> "Aksi Sistem Launcher"
}

/** Nama fungsi yang terpasang pada tombol biasa. */
private fun mappedKeyName(b: CustomControlButton): String = when {
    b.isScroll -> "Scroll Wheel (Slide Naik/Turun)"
    b.isMouseButton -> when (b.mouseButton) {
        LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_LEFT -> "Mouse Kiri (Attack)"
        LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_RIGHT -> "Mouse Kanan (Use)"
        LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_MIDDLE -> "Mouse Tengah (Pick)"
        else -> "Mouse Btn ${b.mouseButton}"
    }
    else -> KeycodeCatalog.ALL_KEYS.firstOrNull { it.keyCode == b.keyCode }?.displayName
        ?: "Key Code ${b.keyCode}"
}
