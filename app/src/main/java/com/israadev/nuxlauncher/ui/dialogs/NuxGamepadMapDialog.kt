package com.israadev.nuxlauncher.ui.dialogs

import androidx.compose.foundation.background
import com.israadev.nuxlauncher.ui.components.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import com.israadev.nuxlauncher.ui.i18n.Text
import com.israadev.nuxlauncher.ui.i18n.Tr
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.israadev.nuxlauncher.core.controls.GamepadMapping
import com.israadev.nuxlauncher.core.controls.KeyOption
import com.israadev.nuxlauncher.core.controls.KeyboardLayout
import com.israadev.nuxlauncher.core.controls.KeycodeCatalog
import com.israadev.nuxlauncher.core.controls.Pad
import com.israadev.nuxlauncher.core.controls.PadInput
import com.israadev.nuxlauncher.core.settings.SettingsManager
import com.israadev.nuxlauncher.ui.components.NuxDialog
import com.israadev.nuxlauncher.ui.components.NuxIconButton
import com.israadev.nuxlauncher.ui.components.SettingChip
import com.israadev.nuxlauncher.ui.screens.AmberPillButton
import com.israadev.nuxlauncher.ui.theme.NuxColors
import com.movtery.inputmap.keycodes.LwjglGlfwKeycode as K

private val ROW_SHAPE = RoundedCornerShape(10.dp)

/** Nama tombol controller, urutannya sama dengan [Pad]. Tidak diterjemahkan. */
private val PAD_NAMES = arrayOf(
    "A", "B", "X", "Y", "L1 / LB", "R1 / RB", "L2 / LT", "R2 / RT",
    "L3", "R3", "Start", "Select", "D-pad ↑", "D-pad ↓", "D-pad ←", "D-pad →"
)

// Dua kolom mengikuti letak di controller: sisi kiri di kiri, sisi kanan di kanan.
private val LEFT_PADS = listOf(Pad.L2, Pad.L1, Pad.L3, Pad.UP, Pad.DOWN, Pad.LEFT, Pad.RIGHT, Pad.SELECT)
private val RIGHT_PADS = listOf(Pad.R2, Pad.R1, Pad.R3, Pad.Y, Pad.X, Pad.B, Pad.A, Pad.START)

private val MOUSE_OPTIONS = listOf(
    mouseOption("Klik kiri", K.GLFW_MOUSE_BUTTON_LEFT),
    mouseOption("Klik kanan", K.GLFW_MOUSE_BUTTON_RIGHT),
    mouseOption("Klik tengah", K.GLFW_MOUSE_BUTTON_MIDDLE),
    KeyOption("Scroll naik", PadInput.SCROLL_UP, isScroll = true),
    KeyOption("Scroll turun", PadInput.SCROLL_DOWN, isScroll = true),
    mouseOption("Mouse Tombol 4", K.GLFW_MOUSE_BUTTON_4),
    mouseOption("Mouse Tombol 5", K.GLFW_MOUSE_BUTTON_5)
)

/** Nama pendek tombol keyboard seperti di pemilih tombol. */
private val KEY_NAMES: Map<Int, String> by lazy {
    val names = HashMap<Int, String>()
    for (row in KeyboardLayout.MAIN + KeyboardLayout.NAV) {
        for (cap in row) cap.option?.let { names[it.keyCode] = it.displayName }
    }
    // Di keyboard tulisannya sama dengan sisi kiri, jadi sisi kanan diberi awalan supaya terbedakan.
    names[K.GLFW_KEY_RIGHT_SHIFT] = "R-SHIFT"
    names[K.GLFW_KEY_RIGHT_CONTROL] = "R-CTRL"
    names[K.GLFW_KEY_RIGHT_ALT] = "R-ALT"
    names[K.GLFW_KEY_RIGHT_SUPER] = "R-WIN"
    names
}

private fun mouseOption(name: String, button: Int) =
    KeyOption(name, 0, isMouseButton = true, mouseButton = button)

private fun KeyOption.toInput(): Int = when {
    isScroll -> PadInput.scroll(keyCode)
    isMouseButton -> PadInput.mouse(mouseButton)
    else -> PadInput.key(keyCode)
}

private fun inputName(input: Int): String {
    val code = PadInput.code(input)
    if (PadInput.kind(input) == PadInput.KEY) return KEY_NAMES[code] ?: KeycodeCatalog.getKeyName(code)
    val option = MOUSE_OPTIONS.firstOrNull { it.toInput() == input }
    return if (option != null) Tr.t(option.displayName) else "Mouse ${code + 1}"
}

private fun actionName(action: IntArray): String =
    if (action.isEmpty()) Tr.t("Tidak ada") else action.joinToString(" + ") { inputName(it) }

/** Tombol controller yang sedang dipilihkan isinya; [append] = ditambahkan ke kombinasi. */
private data class PadEdit(val pad: Int, val append: Boolean)

/**
 * Mengatur isi tiap tombol controller (keyboard, mouse, scroll, atau kombinasinya), terpisah untuk saat
 * bermain dan di menu. Setiap perubahan langsung disimpan; dipakai saat game berikutnya dibuka.
 */
@Composable
fun NuxGamepadMapDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val settings by SettingsManager.settings.collectAsState()
    var menu by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<PadEdit?>(null) }
    val overrides = if (menu) settings.gamepadMenuMap else settings.gamepadGameMap

    fun save(map: Map<String, String>) {
        val current = SettingsManager.settings.value
        val next = if (menu) current.copy(gamepadMenuMap = map) else current.copy(gamepadGameMap = map)
        SettingsManager.updateSettings(context, next)
    }

    fun assign(pad: Int, action: IntArray) = save(GamepadMapping.withAction(overrides, pad, menu, action))

    @Composable
    fun Rows(pads: List<Int>, modifier: Modifier) {
        Column(modifier = modifier) {
            for (pad in pads) {
                val action = GamepadMapping.actionFor(pad, menu, overrides)
                PadRow(
                    name = PAD_NAMES[pad],
                    action = action,
                    changed = overrides.containsKey(GamepadMapping.id(pad)),
                    onReplace = { editing = PadEdit(pad, append = false) },
                    onAdd = { editing = PadEdit(pad, append = true) },
                    onClear = { assign(pad, IntArray(0)) }
                )
            }
        }
    }

    NuxDialog(
        onDismissRequest = onDismiss,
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Tombol controller",
                        color = NuxColors.DarkGray,
                        fontWeight = FontWeight.Black,
                        fontSize = 16.sp,
                        letterSpacing = (-0.2).sp
                    )
                    Text(
                        text = "Ketuk untuk mengganti, + untuk kombinasi",
                        color = NuxColors.GrayNeutral,
                        fontSize = 11.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                AmberPillButton(
                    text = "Reset",
                    onClick = { save(emptyMap()) },
                    filled = false,
                    enabled = overrides.isNotEmpty()
                )
                Spacer(modifier = Modifier.width(8.dp))
                NuxIconButton(
                    icon = Icons.Outlined.Close,
                    description = "Tutup",
                    onClick = onDismiss
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SettingChip(text = "Saat bermain", selected = !menu, onClick = { menu = false })
                SettingChip(text = "Di menu", selected = menu, onClick = { menu = true })
            }

            Spacer(modifier = Modifier.height(8.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    if (maxWidth >= 540.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Rows(LEFT_PADS, Modifier.weight(1f))
                            Rows(RIGHT_PADS, Modifier.weight(1f))
                        }
                    } else {
                        Rows(PAD_NAMES.indices.toList(), Modifier.fillMaxWidth())
                    }
                }
                Text(
                    text = if (menu) {
                        "Stick tetap menggerakkan kursor."
                    } else {
                        "Stick tetap: kiri untuk jalan (W A S D), kanan untuk kamera."
                    },
                    color = NuxColors.GrayNeutral,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(top = 8.dp)
                )
                Text(
                    text = "Tidak berlaku bila controller dipakai langsung oleh mod seperti Controlify.",
                    color = NuxColors.GrayNeutral,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
    }

    editing?.let { edit ->
        val current = GamepadMapping.actionFor(edit.pad, menu, overrides)
        val name = PAD_NAMES[edit.pad]
        NuxKeyPickerDialog(
            comboMode = false,
            title = if (edit.append) "Tombol tambahan untuk $name" else "Tombol untuk $name",
            mouseOptions = MOUSE_OPTIONS,
            isCurrent = { it.toInput() in current },
            onPick = { option ->
                val input = option.toInput()
                val next = when {
                    !edit.append -> intArrayOf(input)
                    input in current -> current
                    else -> current + input
                }
                assign(edit.pad, next)
                editing = null
            },
            onDismiss = { editing = null }
        )
    }
}

/** Satu baris: nama tombol controller dan isinya (ketuk untuk mengganti), tambah kombinasi, dan kosongkan. */
@Composable
private fun PadRow(
    name: String,
    action: IntArray,
    changed: Boolean,
    onReplace: () -> Unit,
    onAdd: () -> Unit,
    onClear: () -> Unit
) {
    val canAdd = action.isNotEmpty() && action.size < GamepadMapping.MAX_COMBO
    val canClear = action.isNotEmpty()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(vertical = 3.dp)
                .clip(ROW_SHAPE)
                .background(NuxColors.SurfaceElevated)
                .clickable(onClick = onReplace)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            androidx.compose.material3.Text(
                text = name,
                color = NuxColors.GrayNeutral,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                modifier = Modifier.width(64.dp)
            )
            // Sudah diterjemahkan per bagian di actionName.
            androidx.compose.material3.Text(
                text = actionName(action),
                color = if (changed) NuxColors.Yellow else NuxColors.DarkGray,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
        NuxIconButton(
            icon = Icons.Outlined.Add,
            description = "Tambah tombol",
            onClick = onAdd,
            enabled = canAdd,
            modifier = Modifier.alpha(if (canAdd) 1f else 0.3f)
        )
        Spacer(modifier = Modifier.width(4.dp))
        NuxIconButton(
            icon = Icons.Outlined.Close,
            description = "Kosongkan",
            onClick = onClear,
            enabled = canClear,
            modifier = Modifier.alpha(if (canClear) 1f else 0.3f)
        )
    }
}
