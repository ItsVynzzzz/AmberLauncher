package com.israadev.nuxlauncher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import com.israadev.nuxlauncher.ui.i18n.Text
import com.israadev.nuxlauncher.ui.theme.AmberAccent
import com.israadev.nuxlauncher.ui.theme.AmberUi
import com.israadev.nuxlauncher.ui.theme.amberAccentFromId
import com.israadev.nuxlauncher.ui.theme.customAccentId
import com.israadev.nuxlauncher.ui.theme.customGradientId

private val RainbowBrush = Brush.sweepGradient(
    listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)
)

private fun hexOfColor(color: Color): String = "%06X".format(color.toArgb() and 0xFFFFFF)

private fun hsvOfColor(color: Color): FloatArray =
    FloatArray(3).also { android.graphics.Color.colorToHSV(color.toArgb(), it) }

/**
 * Satu baris pilihan aksen: beberapa pilihan cepat, lalu tombol + untuk memilih warna sendiri.
 * [gradient] = false untuk aksen polos (satu warna), true untuk gradient halus (dua warna).
 * Bila aksen yang sedang dipakai bukan salah satu pilihan cepat (warna sendiri, atau pilihan lama yang sudah
 * tidak ditampilkan), tombol + berubah menjadi lingkaran berwarna itu dan ditandai terpilih.
 */
@Composable
fun AccentSwatchRow(
    accents: List<AmberAccent>,
    selectedId: String,
    gradient: Boolean,
    onPick: (String) -> Unit
) {
    var picking by remember { mutableStateOf(false) }
    val current = amberAccentFromId(selectedId)
    val customSelected = (current.end != null) == gradient && accents.none { it.id == selectedId }

    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(bottom = 10.dp)
    ) {
        accents.forEach { accent ->
            SwatchCircle(
                brush = accent.brush,
                selected = accent.id == selectedId,
                label = accent.label,
                onClick = { onPick(accent.id) }
            )
        }
        SwatchCircle(
            brush = if (customSelected) current.brush else RainbowBrush,
            selected = customSelected,
            showPlus = !customSelected,
            label = if (gradient) "Gradient sendiri" else "Warna sendiri",
            onClick = { picking = true }
        )
    }

    if (picking) {
        val start: List<Color> = when {
            gradient && current.end != null -> listOf(current.base, current.end)
            gradient -> {
                val first = accents.firstOrNull()
                listOf(first?.base ?: current.base, first?.end ?: current.soft)
            }
            current.end == null -> listOf(current.base)
            else -> listOf(accents.firstOrNull()?.base ?: current.base)
        }
        AmberColorPickerDialog(
            title = if (gradient) "Gradient sendiri" else "Warna sendiri",
            initial = start,
            onDismiss = { picking = false },
            onConfirm = { picked ->
                picking = false
                if (gradient && picked.size >= 2) {
                    onPick(customGradientId(picked[0], picked[1]))
                } else if (picked.isNotEmpty()) {
                    onPick(customAccentId(picked[0]))
                }
            }
        )
    }
}

@Composable
private fun SwatchCircle(
    brush: Brush,
    selected: Boolean,
    label: String,
    showPlus: Boolean = false,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(brush, CircleShape)
            .border(
                if (selected) 2.5.dp else 1.dp,
                if (selected) Color.White else AmberUi.BorderStrong,
                CircleShape
            )
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Outlined.Check,
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier.size(22.dp)
            )
        } else if (showPlus) {
            Icon(
                imageVector = Icons.Outlined.Add,
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

/** Pilihan cepat Warna UI: rona 0 - 359 dan kepekatan 0 - 100 (0 = abu-abu netral). */
data class UiTintPreset(val name: String, val hue: Int, val tone: Int)

/** Hitam bukan salah satu di sini: itu tampilan bawaan (Warna UI mati) dan selalu jadi pilihan pertama. */
val UI_TINT_PRESETS = listOf(
    UiTintPreset("Abu-abu", 0, 0),
    UiTintPreset("Biru", 215, 55),
    UiTintPreset("Hijau", 150, 55),
    UiTintPreset("Ungu", 275, 55)
)

/** Abu-abu dikenali dari kepekatan 0; pilihan berwarna dikenali dari ronanya (kepekatan boleh diubah slider). */
fun UiTintPreset.isSelected(tintOn: Boolean, hue: Int, tone: Int): Boolean =
    tintOn && if (this.tone == 0) tone == 0 else tone > 0 && this.hue == hue

fun uiTintLabel(presets: List<UiTintPreset>, tintOn: Boolean, hue: Int, tone: Int): String =
    if (!tintOn) "Hitam" else presets.firstOrNull { it.isSelected(true, hue, tone) }?.name ?: "Warna sendiri"

/** Warna contoh untuk lingkaran: panelnya sendiri sangat gelap, jadi dibuat sedikit lebih terang agar rona terlihat. */
private fun tintPreview(hue: Int, tone: Int): Color =
    Color.hsv(hue.coerceIn(0, 359).toFloat(), 0.80f * tone.coerceIn(0, 100) / 100f, 0.34f)

/**
 * Baris pilihan Warna UI: Hitam (tampilan bawaan sekarang), beberapa warna cepat, lalu tombol + untuk
 * warna sendiri. Warna yang dipilih lewat pemilih diubah jadi rona dan kepekatan; kecerahan panel tetap gelap.
 */
@Composable
fun UiTintSwatchRow(
    presets: List<UiTintPreset>,
    tintOn: Boolean,
    hue: Int,
    tone: Int,
    onBlack: () -> Unit,
    onPick: (hue: Int, tone: Int) -> Unit
) {
    var picking by remember { mutableStateOf(false) }
    val customSelected = tintOn && presets.none { it.isSelected(true, hue, tone) }

    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(bottom = 10.dp)
    ) {
        SwatchCircle(
            brush = SolidColor(Color.Black),
            selected = !tintOn,
            label = "Hitam",
            onClick = onBlack
        )
        presets.forEach { preset ->
            SwatchCircle(
                brush = SolidColor(tintPreview(preset.hue, preset.tone)),
                selected = preset.isSelected(tintOn, hue, tone),
                label = preset.name,
                onClick = { onPick(preset.hue, preset.tone) }
            )
        }
        SwatchCircle(
            brush = if (customSelected) SolidColor(tintPreview(hue, tone)) else RainbowBrush,
            selected = customSelected,
            showPlus = !customSelected,
            label = "Warna sendiri",
            onClick = { picking = true }
        )
    }

    if (picking) {
        val start = if (tintOn) {
            Color.hsv(hue.coerceIn(0, 359).toFloat(), (tone / 100f).coerceIn(0f, 1f), 0.9f)
        } else {
            Color.hsv(215f, 0.55f, 0.9f)
        }
        AmberColorPickerDialog(
            title = "Warna sendiri",
            initial = listOf(start),
            onDismiss = { picking = false },
            onConfirm = { picked ->
                picking = false
                picked.firstOrNull()?.let { color ->
                    val hsv = hsvOfColor(color)
                    onPick(
                        hsv[0].roundToInt().coerceIn(0, 359),
                        (hsv[1] * 100f).roundToInt().coerceIn(0, 100)
                    )
                }
            }
        )
    }
}

/**
 * Dialog pemilih warna. [initial] berisi satu warna (polos) atau dua warna (gradient kiri ke kanan).
 * Kotak besar memilih kepekatan dan kecerahan, batang di bawahnya memilih rona, dan kolom di kanan menerima
 * kode warna enam angka (RRGGBB). Untuk gradient, ketuk lingkaran Awal atau Akhir untuk memilih warna yang diubah.
 */
@Composable
fun AmberColorPickerDialog(
    title: String,
    initial: List<Color>,
    onDismiss: () -> Unit,
    onConfirm: (List<Color>) -> Unit
) {
    val gradient = initial.size >= 2
    var colors by remember { mutableStateOf(if (gradient) initial.take(2) else initial.take(1)) }
    var active by remember { mutableIntStateOf(0) }
    val startHsv = remember { hsvOfColor(colors.first()) }
    var hue by remember { mutableFloatStateOf(startHsv[0]) }
    var sat by remember { mutableFloatStateOf(startHsv[1]) }
    var value by remember { mutableFloatStateOf(startHsv[2]) }
    var hexText by remember { mutableStateOf(hexOfColor(colors.first())) }

    fun setActive(color: Color) {
        colors = colors.toMutableList().also { it[active] = color }
    }

    fun applyHsv() {
        val color = Color.hsv(hue.coerceIn(0f, 359.9f), sat.coerceIn(0f, 1f), value.coerceIn(0f, 1f))
        setActive(color)
        hexText = hexOfColor(color)
    }

    fun select(index: Int) {
        active = index
        val hsv = hsvOfColor(colors[index])
        hue = hsv[0]
        sat = hsv[1]
        value = hsv[2]
        hexText = hexOfColor(colors[index])
    }

    val preview: Brush = if (colors.size >= 2) {
        Brush.horizontalGradient(colors)
    } else {
        SolidColor(colors.first())
    }

    NuxDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.fillMaxWidth(0.72f),
        compact = true
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            Text(
                text = title,
                fontWeight = FontWeight.Black,
                fontSize = 16.sp,
                color = AmberUi.Text
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(modifier = Modifier.weight(1.3f)) {
                    SaturationValueBox(
                        hue = hue,
                        sat = sat,
                        value = value,
                        onChange = { s, v ->
                            sat = s
                            value = v
                            applyHsv()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(130.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    PickerHueBar(
                        hue = hue,
                        onChange = {
                            hue = it
                            applyHsv()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(28.dp)
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(preview, RoundedCornerShape(20.dp))
                            .border(1.dp, AmberUi.BorderStrong, RoundedCornerShape(20.dp))
                    )
                    if (gradient) {
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            listOf("Awal", "Akhir").forEachIndexed { index, name ->
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(colors[index], CircleShape)
                                            .border(
                                                if (active == index) 2.5.dp else 1.dp,
                                                if (active == index) Color.White else AmberUi.BorderStrong,
                                                CircleShape
                                            )
                                            .clickable { select(index) }
                                    )
                                    Text(
                                        text = name,
                                        color = AmberUi.TextDim,
                                        fontSize = 11.sp,
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                    AmberField(
                        value = hexText,
                        onValueChange = { typed ->
                            val clean = typed
                                .removePrefix("#")
                                .uppercase()
                                .filter { it in "0123456789ABCDEF" }
                                .take(6)
                            hexText = clean
                            if (clean.length == 6) {
                                val rgb = clean.toLong(16).toInt()
                                val color = Color(0xFF000000.toInt() or rgb)
                                setActive(color)
                                val hsv = hsvOfColor(color)
                                hue = hsv[0]
                                sat = hsv[1]
                                value = hsv[2]
                            }
                        },
                        placeholder = "RRGGBB"
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)
            ) {
                AmberActionButton(text = "Batal", onClick = onDismiss, filled = false)
                AmberActionButton(text = "Pilih", onClick = { onConfirm(colors) })
            }
        }
    }
}

/** Kotak kepekatan (kiri ke kanan) dan kecerahan (bawah ke atas) untuk satu rona. */
@Composable
private fun SaturationValueBox(
    hue: Float,
    sat: Float,
    value: Float,
    onChange: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val change by rememberUpdatedState(onChange)
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .onSizeChanged { boxSize = it }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val pointer = awaitPointerEvent().changes.firstOrNull() ?: continue
                        if (pointer.pressed && boxSize.width > 0 && boxSize.height > 0) {
                            val s = (pointer.position.x / boxSize.width).coerceIn(0f, 1f)
                            val v = 1f - (pointer.position.y / boxSize.height).coerceIn(0f, 1f)
                            change(s, v)
                            pointer.consume()
                        }
                    }
                }
            }
            .drawBehind {
                drawRect(
                    Brush.horizontalGradient(
                        listOf(Color.White, Color.hsv(hue.coerceIn(0f, 359.9f), 1f, 1f))
                    )
                )
                drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                val center = Offset(sat * size.width, (1f - value) * size.height)
                drawCircle(Color.White, radius = 9.dp.toPx(), center = center, style = Stroke(2.dp.toPx()))
                drawCircle(
                    Color.Black.copy(alpha = 0.35f),
                    radius = 10.5.dp.toPx(),
                    center = center,
                    style = Stroke(1.dp.toPx())
                )
            }
    )
}

/** Batang rona (0 - 359) dengan penanda bulat. */
@Composable
private fun PickerHueBar(hue: Float, onChange: (Float) -> Unit, modifier: Modifier = Modifier) {
    val rainbow = remember {
        Brush.horizontalGradient(List(7) { i -> Color.hsv((i * 60f).coerceAtMost(359.9f), 1f, 1f) })
    }
    val change by rememberUpdatedState(onChange)
    var barWidth by remember { mutableIntStateOf(0) }
    Box(
        modifier = modifier
            .clip(CircleShape)
            .onSizeChanged { barWidth = it.width }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val pointer = awaitPointerEvent().changes.firstOrNull() ?: continue
                        if (pointer.pressed && barWidth > 0) {
                            change((pointer.position.x / barWidth).coerceIn(0f, 1f) * 359.9f)
                            pointer.consume()
                        }
                    }
                }
            }
            .drawBehind {
                drawRect(rainbow)
                val r = size.height / 2f
                val x = r + (hue.coerceIn(0f, 359.9f) / 359.9f) * (size.width - 2f * r)
                drawCircle(Color.White, radius = r - 1.dp.toPx(), center = Offset(x, r))
                drawCircle(
                    Color.hsv(hue.coerceIn(0f, 359.9f), 1f, 1f),
                    radius = r - 5.dp.toPx(),
                    center = Offset(x, r)
                )
            }
    )
}
