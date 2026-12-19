package com.israadev.nuxlauncher.ui.components

import com.israadev.nuxlauncher.ui.theme.AmberUi
import com.israadev.nuxlauncher.ui.screens.AmberPillButton
import com.israadev.nuxlauncher.ui.screens.AmberCard
import com.israadev.nuxlauncher.ui.i18n.Tr
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import com.israadev.nuxlauncher.ui.components.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.ui.focus.focusProperties
import com.israadev.nuxlauncher.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import com.israadev.nuxlauncher.ui.theme.NuxColors
import com.israadev.nuxlauncher.ui.theme.NuxSizes

/**
 * Bahan penyusun layar Pengaturan gaya baru: baris lega dengan judul + keterangan di kiri dan
 * kontrol di kanan, pemisah tipis, chip pilihan setinggi 38dp, dan tab samping.
 * Semua target sentuh minimal 44-48dp dan huruf terkecil 12sp supaya enak dipakai di HP.
 */

/**
 * Penyaring pencarian pengaturan. Null = tidak sedang mencari (baris tampil di dalam kartu
 * kelompoknya). Ada = tiap baris yang cocok tampil sendiri di dalam satu kartu panjang.
 */
class SettingsFilter(val query: String)

val LocalSettingsFilter = compositionLocalOf<SettingsFilter?> { null }

/**
 * Letak sebuah halaman pengaturan, ditulis dari sumber bahasa Indonesia dan dipisah " › " (mis. "Kontrol › Sentuh").
 * Hanya dibaca saat mencari: hasil pencarian tidak punya judul kelompok, jadi tiap baris yang cocok menampilkan
 * letaknya supaya pengguna tahu di mana pengaturan itu berada. Di luar pencarian tidak ada yang membacanya.
 */
val LocalSettingsPath = compositionLocalOf<String?> { null }

private fun matchesFilter(filter: SettingsFilter, vararg texts: String?): Boolean {
    val q = filter.query.trim()
    if (q.isEmpty()) return false
    return texts.any { t -> t != null && (t.contains(q, ignoreCase = true) || Tr.t(t).contains(q, ignoreCase = true)) }
}

/** Pembungkus baris: ikut penyaringan pencarian bila aktif. */
@Composable
fun SettingFrame(title: String, desc: String?, content: @Composable () -> Unit) {
    val filter = LocalSettingsFilter.current
    if (filter == null) {
        content()
    } else if (matchesFilter(filter, title, desc)) {
        // Letak dibaca hanya di sini (baris yang cocok saat mencari), jadi layar biasa tidak ikut berlangganan.
        val path = LocalSettingsPath.current
        AmberCard {
            if (path != null) {
                // Tiap bagian letak lewat Text pembungkus, jadi ikut berganti bahasa tanpa menunggu penyusunan ulang.
                Row(
                    modifier = Modifier.padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    path.split(" › ").forEachIndexed { index, part ->
                        if (index > 0) {
                            androidx.compose.material3.Text(
                                text = " › ",
                                color = AmberUi.TextDim,
                                fontSize = 11.sp,
                                maxLines = 1
                            )
                        }
                        Text(
                            text = part,
                            color = AmberUi.TextDim,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }
            content()
        }
    }
}

/** Garis pemisah tipis antar baris dalam satu kartu (tidak tampil saat mencari). */
@Composable
fun SettingDivider() {
    if (LocalSettingsFilter.current != null) return
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(AmberUi.Border)
    )
}

/** Judul baris + keterangan kecil di bawahnya. */
@Composable
fun SettingRowText(
    title: String,
    desc: String?,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = title,
            color = AmberUi.Text,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold
        )
        if (!desc.isNullOrBlank()) {
            Text(
                text = desc,
                color = AmberUi.TextDim,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}

/** Chip pilihan berbentuk pil. Terpilih = isian aksen dengan tepi terang. */
@Composable
fun SettingChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(17.dp)
    Box(
        modifier = modifier
            .height(34.dp)
            .clip(shape)
            .background(if (selected) AmberUi.AccentBrush else SolidColor(AmberUi.GhostFill), shape)
            .border(
                1.dp,
                if (selected) AmberUi.AccentEdge else AmberUi.OutlineStrong,
                shape
            )
            .clickable { onClick() }
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = AmberUi.Text,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

/**
 * Deretan tombol tab besar sama lebar di atas isi satu kategori pengaturan (mis. Kontrol: Sentuh, Keyboard & mouse,
 * Controller). Dipakai supaya satu kategori yang isinya banyak terbagi jadi beberapa halaman pendek, dan pengguna
 * cukup mengetuk tab, bukan menggulir panjang. Hanya tab yang aktif yang disusun, jadi layar juga lebih ringan dibuka.
 * [showIcons] dimatikan di jendela sempit supaya nama tab tidak terpotong.
 */
@Composable
fun SettingTabBar(
    tabs: List<Pair<ImageVector, String>>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    showIcons: Boolean = true,
    scrollable: Boolean = false
) {
    // Jendela sempit (Mode Desktop): tombol selebar isinya dan barisnya bisa digeser, supaya nama tab tidak terpotong.
    val scroll = rememberScrollState()
    Row(
        modifier = if (scrollable) {
            modifier.fillMaxWidth().horizontalScroll(scroll)
        } else {
            modifier.fillMaxWidth()
        },
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        tabs.forEachIndexed { index, tab ->
            SettingTabButton(
                icon = tab.first,
                label = tab.second,
                selected = index == selected,
                showIcon = showIcons,
                onClick = { onSelect(index) },
                modifier = if (scrollable) Modifier else Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun SettingTabButton(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    showIcon: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(21.dp)
    Row(
        modifier = modifier
            .height(42.dp)
            .clip(shape)
            .background(if (selected) AmberUi.AccentBrush else SolidColor(AmberUi.GhostFill), shape)
            .border(
                1.dp,
                if (selected) AmberUi.AccentEdge else AmberUi.OutlineStrong,
                shape
            )
            .clickable { onClick() }
            .padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showIcon) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) Color.White else AmberUi.AccentSoft,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = label,
            color = AmberUi.Text,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Baris saklar: ketuk di mana saja pada baris untuk mengubah. */
@Composable
fun SettingSwitchRow(
    title: String,
    desc: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    SettingFrame(title, desc) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onCheckedChange(!checked) }
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SettingRowText(title = title, desc = desc, modifier = Modifier.weight(1f))
            Spacer(modifier = Modifier.width(16.dp))
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                // Barisnya sudah bisa disorot dan dipilih; saklar tidak perlu jadi perhentian fokus kedua.
                modifier = Modifier.focusProperties { canFocus = false },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = AmberUi.Accent,
                    checkedBorderColor = AmberUi.AccentEdge,
                    uncheckedThumbColor = AmberUi.TextDim,
                    uncheckedTrackColor = AmberUi.SurfaceRaised,
                    uncheckedBorderColor = AmberUi.BorderStrong
                )
            )
        }
    }
}

/** Baris pilihan: judul + keterangan, lalu deretan chip (bisa digeser bila kepanjangan). */
@Composable
fun <T> SettingChoiceRow(
    title: String,
    desc: String?,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit
) {
    SettingFrame(title, desc) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp)
        ) {
            SettingRowText(title = title, desc = desc)
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                options.forEach { (value, label) ->
                    SettingChip(
                        text = label,
                        selected = value == selected,
                        onClick = { onSelect(value) }
                    )
                }
            }
        }
    }
}

/** Baris slider: judul di kiri, nilai di kanan (merah bila berlebihan), slider di bawah. */
@Composable
fun SettingSliderRow(
    title: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    onValueChange: (Float) -> Unit,
    desc: String? = null,
    warn: Boolean = false,
    // Dipanggil saat jari diangkat. Dipakai pengaturan yang ditulis ke berkas hanya sekali per geser.
    onValueChangeFinished: (() -> Unit)? = null,
    footer: (@Composable () -> Unit)? = null,
    // Angka di kanan bisa diketuk untuk mengetik nilai pas (lihat NumberEditDialog). Nilai diketik memakai satuan
    // slider ([value] dan [valueRange]). [editUnit] = satuan di dialog; null = bagian setelah angka di [valueText]
    // ("75%" -> "%"). [editable] = false bila nilai slider bukan angka biasa.
    editUnit: String? = null,
    editable: Boolean = true
) {
    val lo = valueRange.start.roundToInt()
    val hi = valueRange.endInclusive.roundToInt()
    SettingFrame(title, desc) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SettingRowText(title = title, desc = desc, modifier = Modifier.weight(1f))
                Spacer(modifier = Modifier.width(12.dp))
                if (editable && hi > lo) {
                    EditableValue(
                        text = valueText,
                        title = title,
                        value = value.roundToInt().coerceIn(lo, hi),
                        min = lo,
                        max = hi,
                        unit = editUnit ?: valueText.dropWhile { it.isDigit() || it == '.' || it == ',' }.trim(),
                        onSet = { n ->
                            onValueChange(n.toFloat())
                            onValueChangeFinished?.invoke()
                        },
                        color = if (warn) AmberUi.Danger else AmberUi.Text,
                        fontSize = 15.sp
                    )
                } else {
                    Text(
                        text = valueText,
                        color = if (warn) AmberUi.Danger else AmberUi.Text,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Slider(
                value = value,
                onValueChange = onValueChange,
                onValueChangeFinished = onValueChangeFinished,
                valueRange = valueRange,
                steps = steps,
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = AmberUi.AccentSoft,
                    inactiveTrackColor = AmberUi.BorderStrong,
                    activeTickColor = Color.Transparent,
                    inactiveTickColor = Color.Transparent
                )
            )
            if (footer != null) {
                footer()
            }
        }
    }
}

/**
 * Baris ukuran piksel: dua kotak angka "Lebar" dan "Tinggi" berdampingan, masing-masing diketuk untuk mengetik
 * nilainya (lihat [NumberEditDialog]). Dipakai mode resolusi Kustom; tidak ada penggeser karena rentangnya lebar
 * dan angka pasnya biasanya sudah diketahui pemain (mis. 1280 x 720).
 */
@Composable
fun SettingSizeRow(
    title: String,
    desc: String?,
    width: Int,
    height: Int,
    minWidth: Int,
    maxWidth: Int,
    minHeight: Int,
    maxHeight: Int,
    onWidthChange: (Int) -> Unit,
    onHeightChange: (Int) -> Unit
) {
    SettingFrame(title, desc) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp)
        ) {
            SettingRowText(title = title, desc = desc)
            Spacer(modifier = Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "Lebar", color = AmberUi.TextDim, fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    EditableValue(
                        text = "$width px",
                        title = "Lebar",
                        value = width,
                        min = minWidth,
                        max = maxWidth,
                        unit = "px",
                        onSet = onWidthChange,
                        modifier = Modifier.fillMaxWidth(),
                        fontSize = 15.sp
                    )
                }
                Text(
                    text = "×",
                    color = AmberUi.TextDim,
                    fontSize = 16.sp,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "Tinggi", color = AmberUi.TextDim, fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    EditableValue(
                        text = "$height px",
                        title = "Tinggi",
                        value = height,
                        min = minHeight,
                        max = maxHeight,
                        unit = "px",
                        onSet = onHeightChange,
                        modifier = Modifier.fillMaxWidth(),
                        fontSize = 15.sp
                    )
                }
            }
        }
    }
}

/**
 * Baris pemilih warna: batang berwarna pelangi, ketuk atau geser untuk memilih rona (0 - 359).
 * [onChange] dipanggil terus selama menggeser (hanya menggerakkan penanda), [onFinish] sekali saat jari diangkat
 * (di situlah warna launcher benar-benar diganti, supaya seluruh layar tidak digambar ulang tiap geseran).
 */
@Composable
fun SettingHueRow(
    title: String,
    desc: String?,
    hue: Int,
    onChange: (Int) -> Unit,
    onFinish: () -> Unit
) {
    SettingFrame(title, desc) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp)
        ) {
            SettingRowText(title = title, desc = desc)
            Spacer(modifier = Modifier.height(14.dp))
            HueBar(hue = hue, onChange = onChange, onFinish = onFinish)
        }
    }
}

/** Rona (0 - 359) dari posisi jari [x] pada batang selebar [width] dan setinggi [height]; ujung batang adalah setengah lingkaran penanda. */
private fun hueAt(x: Float, width: Int, height: Int): Int {
    val r = height / 2f
    val span = (width - 2f * r).coerceAtLeast(1f)
    return (((x - r) / span).coerceIn(0f, 1f) * 359f).roundToInt()
}

@Composable
private fun HueBar(hue: Int, onChange: (Int) -> Unit, onFinish: () -> Unit) {
    val rainbow = remember {
        Brush.horizontalGradient(List(7) { i -> Color.hsv((i * 60f).coerceAtMost(359f), 0.85f, 0.95f) })
    }
    val change by rememberUpdatedState(onChange)
    val finish by rememberUpdatedState(onFinish)
    val shownHue = hue.coerceIn(0, 359)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(36.dp)
            .pointerInput(Unit) {
                detectTapGestures {
                    change(hueAt(it.x, size.width, size.height))
                    finish()
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { change(hueAt(it.x, size.width, size.height)) },
                    onDragEnd = { finish() },
                    onDragCancel = { finish() },
                    onHorizontalDrag = { pointer, _ ->
                        pointer.consume()
                        change(hueAt(pointer.position.x, size.width, size.height))
                    }
                )
            }
            .drawBehind {
                val r = size.height / 2f
                drawRoundRect(rainbow, cornerRadius = CornerRadius(r))
                val x = r + (shownHue / 359f) * (size.width - 2f * r)
                drawCircle(Color.White, radius = r - 1.dp.toPx(), center = Offset(x, r))
                drawCircle(Color.hsv(shownHue.toFloat(), 0.85f, 0.95f), radius = r - 5.dp.toPx(), center = Offset(x, r))
            }
    )
}

/** Baris aksi: judul + keterangan di kiri, tombol pil di kanan. */
@Composable
fun SettingActionRow(
    title: String,
    desc: String?,
    actionLabel: String,
    onClick: () -> Unit,
    filled: Boolean = false,
    danger: Boolean = false
) {
    SettingFrame(title, desc) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SettingRowText(title = title, desc = desc, modifier = Modifier.weight(1f))
            Spacer(modifier = Modifier.width(12.dp))
            AmberPillButton(text = actionLabel, onClick = onClick, filled = filled, danger = danger)
        }
    }
}

/** Baris nilai: judul di kiri, nilai saat ini dan panah di kanan; ketuk untuk memilih. */
@Composable
fun SettingValueRow(
    title: String,
    desc: String?,
    value: String,
    onClick: () -> Unit
) {
    SettingFrame(title, desc) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onClick() }
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SettingRowText(title = title, desc = desc, modifier = Modifier.weight(1f))
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = value,
                color = AmberUi.Text,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = null,
                tint = AmberUi.TextDim,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/** Tab samping (ikon + nama). Terpilih = tint kuning dengan tepi kuning tipis. */
@Composable
fun SettingTab(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
            .clip(shape)
            .background(if (selected) NuxColors.YellowPale else Color.Transparent, shape)
            .border(
                NuxSizes.GlassBorder,
                if (selected) NuxColors.Yellow.copy(alpha = 0.45f) else Color.Transparent,
                shape
            )
            .clickable { onClick() }
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) NuxColors.Yellow else NuxColors.GrayNeutral,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            color = if (selected) NuxColors.Yellow else NuxColors.DarkGray,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.Black else FontWeight.Bold,
            maxLines = 1
        )
    }
}

/** Tombol ikon bulat 44dp (tutup, hapus, dll). ring = lingkaran kaca di belakang ikon. */
@Composable
fun NuxIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = NuxColors.GrayNeutral,
    ring: Boolean = true,
    enabled: Boolean = true
) {
    Box(
        modifier = modifier
            .size(40.dp)
            .clip(CircleShape)
            .then(
                if (ring) {
                    Modifier
                        .background(NuxColors.SurfaceElevated, CircleShape)
                        .border(NuxSizes.GlassBorder, NuxColors.CardBorder, CircleShape)
                } else {
                    Modifier
                }
            )
            .clickable(enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
    }
}

/** Baris pilihan satu-dari-banyak dalam dialog (daftar versi, loader). Terpilih = tint kuning + centang. */
@Composable
fun NuxPickRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 42.dp)
            .clip(shape)
            .background(if (selected) NuxColors.YellowPale else NuxColors.SurfaceWhite, shape)
            .border(
                NuxSizes.GlassBorder,
                if (selected) NuxColors.Yellow.copy(alpha = 0.55f) else NuxColors.CardBorder,
                shape
            )
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = if (selected) NuxColors.Yellow else NuxColors.DarkGray,
            fontWeight = if (selected) FontWeight.Black else FontWeight.Bold,
            fontSize = 13.sp,
            maxLines = 2,
            modifier = Modifier.weight(1f)
        )
        if (trailing != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailing()
        }
        if (selected) {
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Outlined.Check,
                contentDescription = null,
                tint = NuxColors.Yellow,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
