package com.israadev.nuxlauncher.ui.screens

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.israadev.nuxlauncher.core.controls.KeyOption
import com.israadev.nuxlauncher.core.controls.KeycodeCatalog
import com.israadev.nuxlauncher.core.controls.MacroScript
import com.israadev.nuxlauncher.core.controls.PhysicalMacro
import com.israadev.nuxlauncher.core.controls.PhysicalMacroStore
import com.israadev.nuxlauncher.core.controls.PhysicalTrigger
import com.israadev.nuxlauncher.core.controls.models.CustomControlButton
import com.israadev.nuxlauncher.ui.components.NuxDialog
import com.israadev.nuxlauncher.ui.components.NuxIconButton
import com.israadev.nuxlauncher.ui.components.clickable
import com.israadev.nuxlauncher.ui.dialogs.NuxKeyPickerDialog
import com.israadev.nuxlauncher.ui.i18n.Text
import com.israadev.nuxlauncher.ui.i18n.Tr
import com.israadev.nuxlauncher.ui.theme.NuxColors
import com.movtery.inputmap.keycodes.LwjglGlfwKeycode
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

// Warna kartu, sama dengan editor tombol (ControlButtonDialog) supaya isi makro terlihat seragam.
private val Gold = Color(0xFFFFD60A)
private val GoldSoft = Color(0xFFFFE566)
private val Ink = Color(0xFF111111)
private val CardDark = Color(0xFF1B1B1B)
private val FieldDark = Color(0xFF242424)
private val LineDark = Color(0xFF313131)
private val NoteColor = Color(0xFFC4BEA6)
private val WarnText = Color(0xFFFFB74D)

private val CardShape = RoundedCornerShape(10.dp)
private val FieldShape = RoundedCornerShape(8.dp)

/** Perubahan disimpan setelah jeda ini sejak perubahan terakhir, jadi menggeser slider tidak menulis berkas terus-menerus. */
private const val SAVE_DELAY_MS = 400L

/** Pilihan klik mouse untuk pemicu: hanya klik kiri, kanan, dan tengah yang diteruskan launcher ke game. */
private val TRIGGER_MOUSE_OPTIONS: List<KeyOption> = KeycodeCatalog.ALL_KEYS.filter {
    it.isMouseButton && it.mouseButton <= LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_MIDDLE
}

/** Pilihan klik mouse untuk "yang diklik": semua tombol mouse, tanpa scroll (tidak bisa diulang sebagai klik). */
private val OUTPUT_MOUSE_OPTIONS: List<KeyOption> = KeycodeCatalog.ALL_KEYS.filter { it.isMouseButton }

/**
 * Daftar makro yang bisa dijalankan dari mouse atau keyboard fisik, dibuka dari Pengaturan > Kontrol.
 *
 * Makro ini terpisah dari tombol sentuh: tombol di layar disembunyikan begitu mouse atau keyboard dipakai, jadi
 * makro sentuh tidak bisa dipakai di sana. Tiap makro punya satu pemicu (klik kiri, kanan, tengah, atau satu tombol
 * keyboard) dan isi yang sama dengan makro sentuh: Klik cepat (CPS booster), Kombinasi, Urutan Aksi, atau Ketik chat.
 *
 * Perubahan disimpan otomatis (lihat [MacroEdits]) dan berlaku saat game berikutnya dibuka.
 */
@Composable
fun PhysicalMacroDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val edits = remember { MacroEdits(context) }
    LaunchedEffect(Unit) { edits.load() }
    val list = edits.list
    LaunchedEffect(list) {
        if (edits.pending) {
            delay(SAVE_DELAY_MS)
            edits.flush()
        }
    }
    DisposableEffect(Unit) { onDispose { edits.flush() } }

    var editingId by remember { mutableStateOf<String?>(null) }
    // Pemilih tombol yang sedang dibuka: "TRIGGER", "MAIN", "COMBO", atau "STEP_<jenis>".
    var pickerMode by remember { mutableStateOf<String?>(null) }
    var builderOpen by remember { mutableStateOf(false) }

    val current = list?.firstOrNull { it.macro.id == editingId }

    fun change(id: String, transform: (PhysicalMacro) -> PhysicalMacro) {
        val now = edits.list ?: return
        edits.update(now.map { if (it.macro.id == id) transform(it) else it })
    }

    NuxDialog(
        onDismissRequest = { if (current != null) editingId = null else onDismiss() },
        modifier = Modifier.widthIn(max = 820.dp),
        fillMaxHeight = true,
        compact = true
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (current != null) {
                    NuxIconButton(
                        icon = Icons.AutoMirrored.Outlined.ArrowBack,
                        description = "Kembali",
                        onClick = { editingId = null }
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (current != null) "Ubah makro" else "Makro mouse dan keyboard",
                        color = NuxColors.DarkGray,
                        fontWeight = FontWeight.Black,
                        fontSize = 16.sp,
                        letterSpacing = (-0.2).sp
                    )
                    Text(
                        text = if (current != null) {
                            "Pilih pemicunya, lalu atur isi makronya"
                        } else {
                            "Dijalankan dari mouse atau keyboard fisik"
                        },
                        color = NuxColors.GrayNeutral,
                        fontSize = 11.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                if (current == null && list != null) {
                    AmberPillButton(
                        text = "Tambah",
                        onClick = {
                            val fresh = PhysicalMacro()
                            edits.update(list + fresh)
                            editingId = fresh.macro.id
                        },
                        enabled = list.size < PhysicalMacroStore.MAX_MACROS
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                NuxIconButton(
                    icon = Icons.Outlined.Close,
                    description = "Tutup",
                    onClick = onDismiss
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (list == null) {
                    // Daftar sedang dibaca dari berkas (sekejap).
                } else if (current == null) {
                    MacroListPage(
                        list = list,
                        onOpen = { editingId = it },
                        onToggle = { id, on -> change(id) { it.copy(enabled = on) } },
                        onDelete = { id -> edits.update(list.filter { it.macro.id != id }) }
                    )
                } else {
                    MacroEditPage(
                        entry = current,
                        onTriggerPick = { pickerMode = "TRIGGER" },
                        onTriggerClear = { change(current.macro.id) { it.copy(trigger = PhysicalTrigger.NONE) } },
                        onUpdate = { f -> change(current.macro.id) { it.copy(macro = f(it.macro)) } },
                        onPickKey = { pickerMode = it },
                        onOpenBuilder = { builderOpen = true }
                    )
                }
            }
        }
    }

    // Pembuat Makro layar penuh untuk "Urutan Aksi". Dipasang sebelum pemilih tombol supaya pemilih (jendela yang
    // dibuat belakangan) tampil di atasnya.
    if (builderOpen && current != null) {
        MacroBuilderDialog(
            button = current.macro,
            onChange = { updated -> change(current.macro.id) { it.copy(macro = updated) } },
            onPickKey = { kind -> pickerMode = "STEP_$kind" },
            onDismiss = { builderOpen = false }
        )
    }

    val mode = pickerMode
    if (mode != null && current != null) {
        val isTrigger = mode == "TRIGGER"
        val isCombo = mode == "COMBO"
        val isStep = mode.startsWith("STEP_")
        val button = current.macro
        NuxKeyPickerDialog(
            comboMode = isCombo,
            title = if (isTrigger) "Pemicu makro (Escape tidak bisa dipakai)" else null,
            mouseOptions = when {
                isTrigger -> TRIGGER_MOUSE_OPTIONS
                !isCombo && !isStep -> OUTPUT_MOUSE_OPTIONS
                else -> null
            },
            onDismiss = { pickerMode = null },
            isCurrent = { k ->
                when {
                    isTrigger -> PhysicalTrigger.matches(k, current.trigger)
                    isCombo || isStep -> false
                    button.isMouseButton -> k.isMouseButton && k.mouseButton == button.mouseButton
                    else -> !k.isScroll && !k.isMouseButton && k.keyCode == button.keyCode
                }
            },
            onPick = { option ->
                val id = button.id
                when {
                    isTrigger -> {
                        val code = PhysicalTrigger.fromPick(option)
                        // Pilihan yang tidak bisa jadi pemicu (scroll, Escape, tombol samping mouse): pemilih tetap terbuka.
                        if (code == PhysicalTrigger.NONE) return@NuxKeyPickerDialog
                        change(id) { it.copy(trigger = code) }
                    }

                    isStep -> {
                        val token = MacroScript.stepFromPick(mode.removePrefix("STEP_"), option)
                        if (token != null) {
                            change(id) { entry ->
                                val steps = entry.macro.macroSteps
                                if (steps.size < MacroScript.MAX_STEPS) {
                                    entry.copy(macro = entry.macro.copy(macroSteps = steps + token))
                                } else entry
                            }
                        }
                    }

                    isCombo -> change(id) { entry ->
                        val b = entry.macro
                        val existing = b.macroComboKeys.ifEmpty {
                            if (b.macroComboKey != 0) listOf(b.macroComboKey) else emptyList()
                        }
                        val updated = existing + option.keyCode
                        entry.copy(macro = b.copy(macroComboKeys = updated, macroComboKey = updated.firstOrNull() ?: 0))
                    }

                    else -> change(id) { entry ->
                        entry.copy(
                            macro = entry.macro.copy(
                                keyCode = option.keyCode,
                                isMouseButton = option.isMouseButton,
                                mouseButton = option.mouseButton,
                                isScroll = option.isScroll
                            )
                        )
                    }
                }
                pickerMode = null
            }
        )
    }
}

/**
 * Daftar yang sedang diubah, dipegang di memori dan ditulis ke berkas dengan jeda ([flush]). Dipisah dari
 * [PhysicalMacroStore] supaya setiap geseran slider tidak langsung menjadi penulisan berkas.
 */
@Stable
private class MacroEdits(private val context: Context) {
    /** null = belum selesai dibaca. */
    var list by mutableStateOf<List<PhysicalMacro>?>(null)
        private set

    /** Ada perubahan yang belum ditulis ke berkas. */
    var pending = false
        private set

    fun load() {
        PhysicalMacroStore.load(context)
        list = PhysicalMacroStore.macros.value
    }

    fun update(next: List<PhysicalMacro>) {
        list = next
        pending = true
    }

    fun flush() {
        val now = list
        if (pending && now != null) {
            pending = false
            PhysicalMacroStore.save(context, now)
        }
    }
}

@Composable
private fun MacroListPage(
    list: List<PhysicalMacro>,
    onOpen: (String) -> Unit,
    onToggle: (String, Boolean) -> Unit,
    onDelete: (String) -> Unit
) {
    InfoCard(
        "Satu makro dijalankan dengan menekan pemicunya, misalnya Klik cepat (CPS booster) yang aktif selama klik kiri " +
            "ditahan. Hanya bekerja saat bermain, tidak di menu, inventori, atau chat. Klik atau tombol yang menjadi " +
            "pemicu tidak diteruskan ke game."
    )
    if (list.isEmpty()) {
        Text(
            text = "Belum ada makro. Ketuk Tambah untuk membuat yang pertama.",
            color = NuxColors.GrayNeutral,
            fontSize = 12.sp,
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 2.dp)
        )
        return
    }
    for (entry in list) {
        val noTrigger = entry.trigger == PhysicalTrigger.NONE
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(CardDark, CardShape)
                .border(1.dp, LineDark, CardShape)
                .clickable { onOpen(entry.macro.id) }
                .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = PhysicalTrigger.nameOf(entry.trigger)?.let { Tr.t(it) } ?: Tr.t("Pemicu belum dipilih"),
                    color = if (noTrigger) WarnText else Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = macroSummary(entry.macro),
                    color = NoteColor,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            GoldSwitch(entry.enabled) { onToggle(entry.macro.id, it) }
            Spacer(modifier = Modifier.width(4.dp))
            NuxIconButton(
                icon = Icons.Outlined.DeleteOutline,
                description = "Hapus",
                onClick = { onDelete(entry.macro.id) }
            )
        }
    }
}

@Composable
private fun MacroEditPage(
    entry: PhysicalMacro,
    onTriggerPick: () -> Unit,
    onTriggerClear: () -> Unit,
    onUpdate: (((CustomControlButton) -> CustomControlButton)) -> Unit,
    onPickKey: (String) -> Unit,
    onOpenBuilder: () -> Unit
) {
    val triggerName = PhysicalTrigger.nameOf(entry.trigger)?.let { Tr.t(it) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(CardDark, CardShape)
            .border(1.dp, if (triggerName == null) WarnText else LineDark, CardShape)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text("Pemicu:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFFE9E4CC))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .background(FieldDark, FieldShape)
                    .border(1.dp, LineDark, FieldShape)
                    .clickable(onClick = onTriggerPick)
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = triggerName ?: Tr.t("Belum dipilih"),
                    color = if (triggerName == null) WarnText else Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Ganti >", color = GoldSoft, fontWeight = FontWeight.Black, fontSize = 11.sp)
            }
            if (triggerName != null) {
                NuxIconButton(
                    icon = Icons.Outlined.Close,
                    description = "Kosongkan",
                    onClick = onTriggerClear
                )
            }
        }
        Text(
            text = if (triggerName == null) {
                "Pilih klik kiri, kanan, atau tengah mouse, atau satu tombol keyboard. Tanpa pemicu makro ini tidak jalan."
            } else {
                "Selama dipakai sebagai pemicu, tombol ini tidak lagi diteruskan ke game. Pilih tombol yang jarang dipakai kecuali memang itu maksudnya."
            },
            fontSize = 10.sp,
            lineHeight = 13.sp,
            color = NoteColor
        )
    }

    MacroBody(entry.macro, onUpdate, onPickKey, onOpenBuilder)
    PhysicalMacroOutput(entry.macro, onUpdate, onPickKey)
}

@Composable
private fun InfoCard(text: String) {
    Text(
        text = text,
        color = NoteColor,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        modifier = Modifier
            .fillMaxWidth()
            .background(CardDark, CardShape)
            .border(1.dp, LineDark, CardShape)
            .padding(10.dp)
    )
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

/** Satu baris ringkasan isi makro untuk daftar, sudah diterjemahkan per bagian. */
private fun macroSummary(b: CustomControlButton): String = when (b.macroType) {
    "TURBO" -> {
        val cps = (1000f / b.macroTurboIntervalMs.coerceAtLeast(1L)).roundToInt()
        "${Tr.t("Klik cepat")} · ${outputName(b)} · ~$cps ${Tr.t("klik/detik")}"
    }

    "COMBO" -> {
        val keys = if (b.macroComboKeys.isNotEmpty()) b.macroComboKeys.size else if (b.macroComboKey != 0) 1 else 0
        "${Tr.t("Kombinasi")} · $keys ${Tr.t("tombol")}"
    }

    "SEQUENCE" -> "${Tr.t("Urutan Aksi")} · ${MacroScript.parseAll(b.macroSteps).size} ${Tr.t("aksi")}"

    else -> {
        val text = b.macroCommand.trim()
        if (text.isEmpty()) Tr.t("Ketik chat") else "${Tr.t("Ketik chat")} · ${text.take(28)}"
    }
}

/** Nama pendek apa yang diklik atau ditekan makro. */
private fun outputName(b: CustomControlButton): String = when {
    b.isMouseButton -> when (b.mouseButton) {
        LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_LEFT -> Tr.t("Klik kiri")
        LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_RIGHT -> Tr.t("Klik kanan")
        LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_MIDDLE -> Tr.t("Klik tengah")
        else -> "Mouse ${b.mouseButton + 1}"
    }

    b.keyCode == 0 -> Tr.t("Tidak ada")
    else -> Tr.t(KeycodeCatalog.getKeyName(b.keyCode))
}
