package com.israadev.nuxlauncher.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.israadev.nuxlauncher.core.panel.PanelItem
import com.israadev.nuxlauncher.core.panel.PanelLayout
import com.israadev.nuxlauncher.core.panel.PanelPlacement
import com.israadev.nuxlauncher.core.panel.PanelPreset
import com.israadev.nuxlauncher.core.panel.PanelPresets
import com.israadev.nuxlauncher.core.panel.PanelRect
import com.israadev.nuxlauncher.ui.components.NuxTextField
import com.israadev.nuxlauncher.ui.components.clickable
import com.israadev.nuxlauncher.ui.i18n.Text
import com.israadev.nuxlauncher.ui.i18n.Tr
import com.israadev.nuxlauncher.ui.theme.AmberUi
import com.israadev.nuxlauncher.ui.theme.NuxColors
import kotlin.math.roundToInt

/** Elemen yang bisa dipegang di mode atur tata letak, beserta kotaknya sekarang (dp). */
internal class PanelHandle(val item: PanelItem, val rect: PanelRect)

/** Satu pilihan di daftar tambah: fungsi, instance, atau elemen bawaan yang sedang disembunyikan. */
internal class PanelAddable(val id: String, val label: String, val instance: Boolean = false, val hidden: Boolean = false)

private enum class Sheet { NONE, PROPERTIES, ADD, PRESETS }

/**
 * Lapisan mode "Atur tata letak" di atas Home Panel: menahan semua sentuhan (tombol di bawahnya tidak ikut terpencet),
 * memberi bingkai yang bisa digeser pada tiap elemen, bilah kecil, lembar pengaturan elemen, dan daftar tombol tambahan.
 */
@Composable
internal fun PanelEditor(
    handles: List<PanelHandle>,
    selected: PanelItem?,
    look: PanelPlacement?,
    layout: List<PanelPlacement>,
    addable: List<PanelAddable>,
    onSelect: (PanelItem?) -> Unit,
    tilt: Boolean,
    grid: Boolean,
    screenWidth: Float,
    screenHeight: Float,
    onMove: (item: PanelItem, size: PanelRect, centerX: Float, centerY: Float) -> Unit,
    onMoveEnd: () -> Unit,
    onChange: ((PanelPlacement) -> PanelPlacement) -> Unit,
    onRemove: () -> Unit,
    onResetItem: () -> Unit,
    onAdd: (PanelAddable) -> Unit,
    onToggleTilt: () -> Unit,
    onToggleGrid: () -> Unit,
    presets: List<PanelPreset>,
    onPresetsChange: (List<PanelPreset>) -> Unit,
    onUsePreset: (PanelPreset) -> Unit,
    onReset: () -> Unit,
    onDone: () -> Unit
) {
    var sheet by remember { mutableStateOf(Sheet.NONE) }
    val selectedRect = handles.firstOrNull { it.item == selected }?.rect

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NuxColors.Ink.copy(alpha = 0.30f))
            .pointerInput(Unit) {
                detectTapGestures {
                    onSelect(null)
                    sheet = Sheet.NONE
                }
            }
    ) {
        if (grid) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val step = PANEL_GRID_DP.dp.toPx()
                val line = Color.White.copy(alpha = 0.10f)
                var x = step
                while (x < size.width) {
                    drawLine(line, Offset(x, 0f), Offset(x, size.height))
                    x += step
                }
                var y = step
                while (y < size.height) {
                    drawLine(line, Offset(0f, y), Offset(size.width, y))
                    y += step
                }
            }
        }

        for (handle in handles) {
            key(handle.item.id) {
                val current by rememberUpdatedState(handle)
                val move by rememberUpdatedState(onMove)
                val moveEnd by rememberUpdatedState(onMoveEnd)
                val select by rememberUpdatedState(onSelect)
                // Posisi jari tanpa tempelan grid, supaya geseran kecil tidak hilang dibulatkan
                val drag = remember { FloatArray(2) }
                val active = selected?.id == handle.item.id
                val shape = RoundedCornerShape(14.dp)
                Box(
                    modifier = Modifier
                        .panelPlace(handle.rect)
                        .clip(shape)
                        .background(Color.White.copy(alpha = if (active) 0.12f else 0f))
                        .border(
                            if (active) 2.5.dp else 1.dp,
                            if (active) AmberUi.AccentSoft else Color.White.copy(alpha = 0.55f),
                            shape
                        )
                        .pointerInput(Unit) { detectTapGestures { select(current.item) } }
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = {
                                    select(current.item)
                                    drag[0] = current.rect.centerX
                                    drag[1] = current.rect.centerY
                                },
                                onDragEnd = { moveEnd() },
                                onDragCancel = { moveEnd() }
                            ) { change, amount ->
                                change.consume()
                                drag[0] += amount.x.toDp().value
                                drag[1] += amount.y.toDp().value
                                move(current.item, current.rect, drag[0], drag[1])
                            }
                        }
                )
            }
        }

        // Bilah pindah ke bawah bila elemen terpilih ada di atas, lembar pindah ke sisi seberang elemen terpilih
        var barAtBottom by remember { mutableStateOf(false) }
        var sheetAtStart by remember { mutableStateOf(true) }
        // Dibekukan selama lembar terbuka, supaya tidak melompat saat elemen diperbesar
        if (selectedRect != null && sheet == Sheet.NONE) {
            if (selectedRect.centerY < screenHeight * 0.42f) barAtBottom = true
            else if (selectedRect.centerY > screenHeight * 0.58f) barAtBottom = false
            sheetAtStart = selectedRect.centerX > screenWidth / 2f
        }
        var confirmReset by remember(selected) { mutableStateOf(false) }

        if (sheet == Sheet.ADD || sheet == Sheet.PRESETS ||
            (sheet == Sheet.PROPERTIES && selected != null && look != null)
        ) {
            Column(
                modifier = Modifier
                    .align(if (sheetAtStart) Alignment.CenterStart else Alignment.CenterEnd)
                    .padding(12.dp)
                    .width(290.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(20.dp))
                    .background(NuxColors.Ink.copy(alpha = 0.95f))
                    .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(20.dp))
                    .pointerInput(Unit) { detectTapGestures { } }
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = when (sheet) {
                            Sheet.ADD -> "Tambah tombol"
                            Sheet.PRESETS -> "Simpan / Muat"
                            else -> selected?.label.orEmpty()
                        },
                        color = AmberUi.Text,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier.weight(1f)
                    )
                    BarButton("✕") { sheet = Sheet.NONE }
                }
                if (sheet == Sheet.ADD) {
                    for (entry in addable) {
                        AddRow(entry) {
                            onAdd(entry)
                            sheet = Sheet.NONE
                        }
                    }
                } else if (sheet == Sheet.PRESETS) {
                    Presets(
                        presets = presets,
                        layout = layout,
                        tilt = tilt,
                        onChange = onPresetsChange,
                        onUse = {
                            sheet = Sheet.NONE
                            onUsePreset(it)
                        }
                    )
                } else if (selected != null && look != null) {
                    Properties(selected, look, layout, onChange, onRemove = {
                        sheet = Sheet.NONE
                        onRemove()
                    }, onResetItem = onResetItem)
                }
            }
        }

        Row(
            modifier = Modifier
                .align(if (barAtBottom) Alignment.BottomCenter else Alignment.TopCenter)
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .height(48.dp)
                .clip(CircleShape)
                .background(NuxColors.Ink.copy(alpha = 0.92f))
                .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                // Sentuhan di bilah tidak diteruskan ke lapisan di bawahnya
                .pointerInput(Unit) { detectTapGestures { } }
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selected == null) {
                Text(
                    text = "Geser untuk memindahkan",
                    color = AmberUi.Text,
                    fontSize = 13.sp,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            } else {
                Text(
                    text = selected.label,
                    color = AmberUi.Text,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 8.dp).widthIn(max = 120.dp)
                )
                BarButton("Atur", on = sheet == Sheet.PROPERTIES) {
                    sheet = if (sheet == Sheet.PROPERTIES) Sheet.NONE else Sheet.PROPERTIES
                }
            }
            BarButton("+ Tombol", on = sheet == Sheet.ADD) {
                sheet = if (sheet == Sheet.ADD) Sheet.NONE else Sheet.ADD
            }
            BarButton("Simpan / Muat", on = sheet == Sheet.PRESETS) {
                sheet = if (sheet == Sheet.PRESETS) Sheet.NONE else Sheet.PRESETS
            }
            BarButton("Grid", on = grid, onClick = onToggleGrid)
            BarButton(if (tilt) "Miring" else "Lurus", on = tilt, onClick = onToggleTilt)
            // Dua ketukan, supaya susunan yang sudah dibuat tidak hilang karena salah pencet
            BarButton(if (confirmReset) "Yakin reset?" else "Reset") {
                if (confirmReset) {
                    sheet = Sheet.NONE
                    onReset()
                }
                confirmReset = !confirmReset
            }
            BarButton("Selesai", on = true, onClick = onDone)
        }
    }
}

@Composable
private fun Properties(
    item: PanelItem,
    look: PanelPlacement,
    layout: List<PanelPlacement>,
    onChange: ((PanelPlacement) -> PanelPlacement) -> Unit,
    onRemove: () -> Unit,
    onResetItem: () -> Unit
) {
    if (item.canStyle) {
        // Isi kolom dipegang di sini: menyimpan tiap huruf tidak boleh membuat kursor melompat
        var name by remember(item.id) { mutableStateOf(look.label) }
        Caption("Nama")
        NuxTextField(
            value = name,
            onValueChange = { typed ->
                name = typed.take(24)
                val saved = name.trim()
                onChange { it.copy(label = saved) }
            },
            placeholder = Tr.t(item.label)
        )
    }
    val scale = PanelLayout.scaleOf(layout, item)
    Stepper("Ukuran", scale) { steps ->
        onChange { it.copy(scale = PanelLayout.step(scale, steps, item.minScale, item.maxScale)) }
    }
    if (item.canStretch) {
        val wide = PanelLayout.wideOf(layout, item)
        val tall = PanelLayout.tallOf(layout, item)
        Stepper("Lebar", wide) { steps ->
            onChange {
                it.copy(wide = PanelLayout.step(wide, steps, PanelLayout.MIN_STRETCH, PanelLayout.MAX_STRETCH))
            }
        }
        Stepper("Tinggi", tall) { steps ->
            onChange {
                it.copy(tall = PanelLayout.step(tall, steps, PanelLayout.MIN_STRETCH, PanelLayout.MAX_STRETCH))
            }
        }
    }
    val alpha = PanelLayout.alphaOf(layout, item)
    Stepper("Kejelasan", alpha) { steps ->
        onChange { it.copy(alpha = PanelLayout.step(alpha, steps, PanelLayout.MIN_ALPHA, 1f)) }
    }
    if (item.canStyle) {
        Choices(
            "Gaya", look.style,
            listOf("" to "Bawaan", "glass" to "Kaca", "accent" to "Aksen", "dark" to "Gelap", "clear" to "Polos")
        ) { key -> onChange { it.copy(style = key) } }
        Choices(
            "Bentuk", look.shape,
            listOf("" to "Bawaan", "round" to "Membulat", "square" to "Kotak", "pill" to "Pil")
        ) { key -> onChange { it.copy(shape = key) } }
        Choices(
            "Isi", look.content,
            listOf("" to "Bawaan", "both" to "Ikon + teks", "icon" to "Ikon", "text" to "Teks")
        ) { key -> onChange { it.copy(content = key) } }
    }
    if (item.canColor) {
        Caption("Warna")
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Swatch(AmberUi.Accent, "A", look.color.isEmpty()) { onChange { it.copy(color = "") } }
            for ((key, color) in PANEL_COLORS) {
                Swatch(color, "", look.color == key) { onChange { it.copy(color = key) } }
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (item.canHide) BarButton(if (item.isAdded) "Hapus tombol" else "Sembunyikan", onClick = onRemove)
        BarButton("Reset elemen", onClick = onResetItem)
    }
}

/** Simpan susunan sekarang dengan nama, lalu pakai, timpa, atau hapus yang tersimpan. */
@Composable
private fun Presets(
    presets: List<PanelPreset>,
    layout: List<PanelPlacement>,
    tilt: Boolean,
    onChange: (List<PanelPreset>) -> Unit,
    onUse: (PanelPreset) -> Unit
) {
    var name by remember { mutableStateOf("") }
    // Aksi yang menunggu ketukan kedua, misalnya "hapus:Nama"
    var armed by remember { mutableStateOf("") }
    val suggested = PanelPresets.nextName(presets, Tr.t("Tata letak"))
    val target = name.trim().ifEmpty { suggested }

    Caption("Nama")
    NuxTextField(
        value = name,
        onValueChange = {
            name = it.take(PanelPresets.NAME_MAX)
            armed = ""
        },
        placeholder = suggested
    )
    if (PanelPresets.canSave(presets, target)) {
        // Nama yang sudah dipakai berarti menimpa, jadi perlu dua ketukan
        val replaces = PanelPresets.find(presets, target) != null
        BarButton(if (armed == "simpan") "Yakin timpa?" else "Simpan susunan ini", on = true) {
            if (replaces && armed != "simpan") {
                armed = "simpan"
            } else {
                onChange(PanelPresets.save(presets, target, layout, tilt))
                name = ""
                armed = ""
            }
        }
    } else {
        Note("Slot penuh. Hapus atau timpa salah satu.")
    }

    if (presets.isEmpty()) Note("Belum ada susunan tersimpan.")
    for (preset in presets) {
        key(preset.name) {
            val active = PanelPresets.matches(preset, layout, tilt)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.09f))
                    .border(1.dp, if (active) AmberUi.AccentSoft else Color.Transparent, RoundedCornerShape(14.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Nama buatan pengguna tidak diterjemahkan
                androidx.compose.material3.Text(
                    text = preset.name,
                    color = AmberUi.Text,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
                if (active) Text(text = "Sedang dipakai", color = AmberUi.AccentSoft, fontSize = 12.sp, maxLines = 1)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val use = "pakai:${preset.name}"
                    val replace = "timpa:${preset.name}"
                    val delete = "hapus:${preset.name}"
                    if (!active) {
                        BarButton(if (armed == use) "Yakin pakai?" else "Pakai") {
                            // Susunan yang belum disimpan akan hilang, jadi ditanya dulu
                            if (armed != use && PanelPresets.unsaved(presets, layout, tilt)) {
                                armed = use
                            } else {
                                armed = ""
                                onUse(preset)
                            }
                        }
                        BarButton(if (armed == replace) "Yakin timpa?" else "Timpa") {
                            if (armed != replace) {
                                armed = replace
                            } else {
                                armed = ""
                                onChange(PanelPresets.save(presets, preset.name, layout, tilt))
                            }
                        }
                    }
                    BarButton(if (armed == delete) "Hapus ini?" else "Hapus") {
                        if (armed != delete) {
                            armed = delete
                        } else {
                            armed = ""
                            onChange(PanelPresets.remove(presets, preset.name))
                        }
                    }
                }
            }
        }
    }
}

/** Keterangan yang boleh lebih dari satu baris. */
@Composable
private fun Note(text: String) {
    Text(text = text, color = AmberUi.TextDim, fontSize = 12.sp)
}

@Composable
private fun Caption(text: String) {
    Text(text = text, color = AmberUi.TextDim, fontSize = 12.sp, maxLines = 1)
}

@Composable
private fun Stepper(label: String, value: Float, onStep: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(text = label, color = AmberUi.Text, fontSize = 13.sp, maxLines = 1, modifier = Modifier.weight(1f))
        BarButton("−") { onStep(-1) }
        Text(
            text = "${(value * 100f).roundToInt()}%",
            color = AmberUi.Text,
            fontSize = 13.sp,
            maxLines = 1,
            modifier = Modifier.width(42.dp)
        )
        BarButton("+") { onStep(1) }
    }
}

@Composable
private fun Choices(label: String, selected: String, options: List<Pair<String, String>>, onPick: (String) -> Unit) {
    Caption(label)
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        for ((key, text) in options) {
            BarButton(text, on = selected == key) { onPick(key) }
        }
    }
}

@Composable
private fun Swatch(color: Color, mark: String, on: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(color)
            .border(if (on) 3.dp else 1.dp, Color.White.copy(alpha = if (on) 1f else 0.35f), CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        if (mark.isNotEmpty()) Text(text = mark, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun AddRow(entry: PanelAddable, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.09f))
            .clickable { onClick() }
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Nama instance buatan pengguna tidak diterjemahkan
        androidx.compose.material3.Text(
            text = if (entry.instance) entry.label else Tr.t(entry.label),
            color = AmberUi.Text,
            fontSize = 14.sp,
            maxLines = 1,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = when {
                entry.hidden -> "Tampilkan"
                entry.instance -> "Main langsung"
                else -> "Tambah"
            },
            color = AmberUi.AccentSoft,
            fontSize = 12.sp,
            maxLines = 1
        )
    }
}

@Composable
private fun BarButton(label: String, on: Boolean = false, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .height(34.dp)
            .widthIn(min = 34.dp)
            .clip(CircleShape)
            .background(if (on) AmberUi.Accent else Color.White.copy(alpha = 0.10f))
            .clickable { onClick() }
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}
