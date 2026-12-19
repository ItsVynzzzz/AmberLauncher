package com.israadev.nuxlauncher.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.israadev.nuxlauncher.ui.components.EditableValue
import com.israadev.nuxlauncher.ui.components.amberTap
import com.israadev.nuxlauncher.ui.components.drawGamepadFocusRing
import com.israadev.nuxlauncher.ui.i18n.Text
import com.israadev.nuxlauncher.ui.theme.AmberUi
import kotlin.math.roundToInt

/*
 * Komponen menu dalam game (GameMenuSheet) dengan bahasa desain Material 3: peran warna (surface,
 * surfaceContainer, primaryContainer, dst.), skala bentuk (kartu 20dp, tombol pil), dan anatomi
 * komponen (saklar, penggeser, tombol segmen) mengikuti M3.
 *
 * Sengaja TIDAK memakai komponen Material 3 bawaan (Switch, Slider, ripple, indikator animasi):
 * semuanya digambar langsung di kanvas tanpa animasi dan tanpa ripple, dan status tekan/geser
 * hanya dibaca saat menggambar, supaya menyentuh menu tidak membebani game yang berjalan di
 * belakangnya di HP low end. Warna aksen pilihan pengguna hanya dipakai di beberapa tempat
 * (penanda halaman terpilih, saklar nyala, isi penggeser, segmen terpilih); permukaan panel
 * netral gelap dan OPAK, hanya diberi semu tipis warna aksen, dan tidak ikut slider transparansi.
 */

/**
 * Peran warna M3 untuk menu dalam game, diturunkan dari aksen pilihan pengguna. Permukaan dibuat dari
 * abu-abu gelap yang hanya disemui sedikit aksen (opak, tidak ikut transparansi panel di Pengaturan).
 * Dibuat sekali per pergantian aksen lewat [rememberMenuPalette].
 */
@Stable
internal class MenuPalette(accent: Color, accentSoft: Color) {
    val surface: Color = lerp(Color(0xFF111116), accent, 0.06f)
    val container: Color = lerp(Color(0xFF1A1A21), accent, 0.08f)
    val containerHigh: Color = lerp(Color(0xFF24242D), accent, 0.10f)
    val onSurface: Color = AmberUi.Text
    val onSurfaceVariant: Color = AmberUi.TextDim
    val outline: Color = Color(0x3DFFFFFF)
    val outlineVariant: Color = Color(0x1FFFFFFF)

    /** Isian saklar nyala; sedikit lebih terang dari aksen supaya terlihat di atas permukaan gelap. */
    val primary: Color = lerp(accent, accentSoft, 0.2f)
    val onPrimary: Color = Color.White
    val primaryContainer: Color = lerp(containerHigh, accent, 0.55f)
    val onPrimaryContainer: Color = accentSoft

    /** Warna terang untuk bagian terisi penggeser dan angka nilainya. */
    val accentSoft: Color = accentSoft

    val errorContainer: Color = Color(0xFF3B1F22)
    val onErrorContainer: Color = Color(0xFFFFB4B6)
}

@Composable
internal fun rememberMenuPalette(): MenuPalette {
    val accent = AmberUi.Accent
    val soft = AmberUi.AccentSoft
    return remember(accent, soft) { MenuPalette(accent, soft) }
}

private val GroupShape = RoundedCornerShape(20.dp)

/**
 * Lebar = [fraction] dari lebar yang tersedia, tetapi tidak lebih dari [maxWidth].
 *
 * Rangkaian `fillMaxWidth(fraction).widthIn(max = ...)` TIDAK membatasi: fillMaxWidth mengunci lebar
 * lebih dulu, jadi widthIn sesudahnya tidak bisa menyempitkannya. Akibatnya panel melebar sebesar
 * pecahan layar, bukan paling lebar [maxWidth].
 */
internal fun Modifier.fractionWidthCapped(fraction: Float, maxWidth: Dp): Modifier =
    layout { measurable, constraints ->
        val cap = maxWidth.roundToPx()
        val byFraction = if (constraints.hasBoundedWidth) (constraints.maxWidth * fraction).roundToInt() else cap
        var w = minOf(byFraction, cap)
        if (constraints.hasBoundedWidth) w = w.coerceAtMost(constraints.maxWidth)
        w = w.coerceAtLeast(constraints.minWidth)
        val placeable = measurable.measure(constraints.copy(minWidth = w, maxWidth = w))
        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }

/** Judul kecil di atas sebuah kelompok (gaya M3 "list subheader"): huruf biasa, bukan kapital semua. */
@Composable
internal fun MenuSubheader(text: String) {
    val c = rememberMenuPalette()
    Text(
        text = text,
        color = c.onSurfaceVariant,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(start = 6.dp, top = 2.dp, bottom = 6.dp)
    )
}

/** Keterangan kecil di bawah baris atau kelompok. */
@Composable
internal fun MenuHint(text: String, modifier: Modifier = Modifier) {
    val c = rememberMenuPalette()
    Text(
        text = text,
        color = c.onSurfaceVariant,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        modifier = modifier
    )
}

/** Kelompok pengaturan: satu kartu (surfaceContainer, sudut 20dp); isinya dipisah dengan [MenuDivider]. */
@Composable
internal fun MenuGroup(content: @Composable ColumnScope.() -> Unit) {
    val c = rememberMenuPalette()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(GroupShape)
            .background(c.container)
            .padding(horizontal = 14.dp),
        content = content
    )
}

/** Garis halus antar baris dalam satu [MenuGroup]. */
@Composable
internal fun MenuDivider() {
    val c = rememberMenuPalette()
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(c.outlineVariant)
    )
}

/** Baris judul + keterangan dengan saklar di kanan. Seluruh baris bisa diketuk (dan disorot controller). */
@Composable
internal fun MenuToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit
) {
    val c = rememberMenuPalette()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .amberTap { onChange(!checked) }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = c.onSurface,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                color = c.onSurfaceVariant,
                fontSize = 11.sp,
                lineHeight = 15.sp
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        MenuSwitch(checked)
    }
}

/**
 * Saklar gaya M3 (lintasan pil, bulatan kecil saat mati dan bulatan besar saat nyala), diperkecil
 * sedikit dari 52x32 supaya muat di panel sempit. Tidak bisa diketuk sendiri; barisnya yang menangani ketukan.
 */
@Composable
internal fun MenuSwitch(checked: Boolean) {
    val c = rememberMenuPalette()
    Box(
        modifier = Modifier
            .size(width = 44.dp, height = 26.dp)
            .drawBehind {
                val r = size.height / 2f
                if (checked) {
                    drawRoundRect(color = c.primary, cornerRadius = CornerRadius(r))
                    drawCircle(
                        color = c.onPrimary,
                        radius = r - 4.dp.toPx(),
                        center = Offset(size.width - r, r)
                    )
                } else {
                    val sw = 2.dp.toPx()
                    drawRoundRect(color = c.containerHigh, cornerRadius = CornerRadius(r))
                    drawRoundRect(
                        color = c.outline,
                        topLeft = Offset(sw / 2f, sw / 2f),
                        size = Size(size.width - sw, size.height - sw),
                        cornerRadius = CornerRadius(r - sw / 2f),
                        style = Stroke(width = sw)
                    )
                    drawCircle(color = c.onSurfaceVariant, radius = 5.dp.toPx(), center = Offset(r, r))
                }
            }
    )
}

/**
 * Satu baris penggeser. Nilai sementara disimpan di sini supaya menggeser tidak menyusun ulang menu.
 * [suffix] adalah satuan di belakang angka ("%" bawaan).
 */
@Composable
internal fun MenuSliderRow(
    label: String,
    value: Int,
    min: Int,
    max: Int,
    step: Int,
    onCommit: (Int) -> Unit,
    /** Dipanggil tiap nilai berganti saat digeser (mis. editor overlay yang ingin hasilnya terlihat langsung). */
    onLive: ((Int) -> Unit)? = null,
    suffix: String = "%"
) {
    val c = rememberMenuPalette()
    var live by remember(value) { mutableFloatStateOf(value.toFloat()) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = c.onSurface,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            // Ketuk angkanya untuk mengetik nilai pas dengan keyboard (tanpa menggeser pelan-pelan).
            EditableValue(
                text = "${live.roundToInt()}$suffix",
                title = label,
                value = live.roundToInt(),
                min = min,
                max = max,
                unit = suffix,
                onSet = { n ->
                    live = n.toFloat()
                    onLive?.invoke(n)
                    onCommit(n)
                },
                color = c.accentSoft,
                fontSize = 12.5.sp
            )
        }
        MenuSlider(
            value = { live },
            range = min.toFloat()..max.toFloat(),
            step = step.toFloat(),
            onChange = {
                live = it
                onLive?.invoke(it.roundToInt())
            },
            onFinished = { onCommit(live.roundToInt()) }
        )
    }
}

/**
 * Penggeser tipis satu simpul gambar (gaya M3: lintasan 4dp, bagian terisi berwarna aksen terang, bulatan
 * penanda). [value] dibaca saat menggambar, jadi menggeser hanya menggambar ulang penggeser ini.
 */
@Composable
private fun MenuSlider(
    value: () -> Float,
    range: ClosedFloatingPointRange<Float>,
    step: Float,
    onChange: (Float) -> Unit,
    onFinished: () -> Unit
) {
    val c = rememberMenuPalette()
    val change by rememberUpdatedState(onChange)
    val finish by rememberUpdatedState(onFinished)
    val read by rememberUpdatedState(value)
    val interaction = remember { MutableInteractionSource() }
    val focused = interaction.collectIsFocusedAsState()
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(30.dp)
            // D-pad kiri/kanan menggeser satu langkah saat penggeser disorot.
            .onKeyEvent { event ->
                val dir = when (event.key) {
                    Key.DirectionLeft -> -1f
                    Key.DirectionRight -> 1f
                    else -> 0f
                }
                if (dir == 0f) {
                    false
                } else {
                    if (event.type == KeyEventType.KeyDown) {
                        val unit = if (step > 0f) step else (range.endInclusive - range.start) / 20f
                        change((read() + dir * unit).coerceIn(range.start, range.endInclusive))
                        finish()
                    }
                    true
                }
            }
            .focusable(interactionSource = interaction)
            .drawBehind {
                val pad = 10.dp.toPx()
                val y = size.height / 2f
                val span = size.width - 2f * pad
                val frac = ((read() - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f)
                val sw = 4.dp.toPx()
                drawLine(c.outline, Offset(pad, y), Offset(pad + span, y), sw, StrokeCap.Round)
                if (frac > 0f) {
                    drawLine(c.accentSoft, Offset(pad, y), Offset(pad + span * frac, y), sw, StrokeCap.Round)
                }
                val center = Offset(pad + span * frac, y)
                drawCircle(c.accentSoft.copy(alpha = 0.20f), 12.dp.toPx(), center)
                drawCircle(c.accentSoft, 8.dp.toPx(), center)
                if (focused.value) drawGamepadFocusRing()
            }
            .pointerInput(range, step) {
                val pad = 10.dp.toPx()
                fun toValue(x: Float): Float {
                    val span = size.width - 2f * pad
                    val f = if (span <= 0f) 0f else ((x - pad) / span).coerceIn(0f, 1f)
                    val raw = range.start + f * (range.endInclusive - range.start)
                    return if (step > 0f) {
                        ((raw / step).roundToInt() * step).coerceIn(range.start, range.endInclusive)
                    } else {
                        raw
                    }
                }
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    change(toValue(down.position.x))
                    while (true) {
                        val event = awaitPointerEvent()
                        val ch = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!ch.pressed) break
                        ch.consume()
                        change(toValue(ch.position.x))
                    }
                    finish()
                }
            }
    )
}

/**
 * Tombol segmen gaya M3 (2-3 pilihan): satu pil bergaris tepi, segmen terpilih berisi warna
 * primaryContainer (aksen pengguna), antar segmen dipisah garis tegak.
 */
@Composable
internal fun MenuSegmented(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = rememberMenuPalette()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp)
            .clip(CircleShape)
            .border(1.dp, c.outline, CircleShape)
    ) {
        options.forEachIndexed { index, label ->
            val on = index == selected
            if (index > 0) {
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(c.outline)
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(if (on) c.primaryContainer else Color.Transparent)
                    .amberTap { onSelect(index) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    color = if (on) c.onPrimaryContainer else c.onSurface,
                    fontSize = 11.5.sp,
                    fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1
                )
            }
        }
    }
}

/** Baris judul + tombol segmen + keterangan opsional, untuk pilihan yang tidak cocok dengan saklar. */
@Composable
internal fun MenuChoiceRow(
    title: String,
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    hint: String? = null
) {
    val c = rememberMenuPalette()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp)
    ) {
        Text(
            text = title,
            color = c.onSurface,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Medium
        )
        Spacer(modifier = Modifier.height(8.dp))
        MenuSegmented(options = options, selected = selected, onSelect = onSelect)
        if (hint != null) {
            MenuHint(text = hint, modifier = Modifier.padding(top = 6.dp, start = 2.dp, end = 2.dp))
        }
    }
}
