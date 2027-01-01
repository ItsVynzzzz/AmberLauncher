package com.israadev.nuxlauncher.ui.screens

import com.israadev.nuxlauncher.ui.theme.amberOutline
import android.graphics.BitmapFactory
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.israadev.nuxlauncher.R
import com.israadev.nuxlauncher.core.models.LauncherSettings
import com.israadev.nuxlauncher.core.settings.SettingsManager
import com.israadev.nuxlauncher.ui.components.AccentSwatchRow
import com.israadev.nuxlauncher.ui.components.ChristmasWelcomeState
import com.israadev.nuxlauncher.ui.components.HOME_EFFECT_SNOW
import com.israadev.nuxlauncher.ui.components.HomeEffectChoices
import com.israadev.nuxlauncher.ui.components.LocalSettingsFilter
import com.israadev.nuxlauncher.ui.components.SettingActionRow
import com.israadev.nuxlauncher.ui.components.SettingDivider
import com.israadev.nuxlauncher.ui.components.SettingFrame
import com.israadev.nuxlauncher.ui.components.SettingRowText
import com.israadev.nuxlauncher.ui.components.SettingSliderRow
import com.israadev.nuxlauncher.ui.components.SettingSwitchRow
import com.israadev.nuxlauncher.ui.components.UI_TINT_PRESETS
import com.israadev.nuxlauncher.ui.components.UiTintSwatchRow
import com.israadev.nuxlauncher.ui.components.clickable
import com.israadev.nuxlauncher.ui.components.normalizeHomeEffect
import com.israadev.nuxlauncher.ui.components.uiTintLabel
import com.israadev.nuxlauncher.ui.i18n.Text
import com.israadev.nuxlauncher.ui.theme.AMBER_ACCENTS
import com.israadev.nuxlauncher.ui.theme.AMBER_QUICK_GRADIENT_IDS
import com.israadev.nuxlauncher.ui.theme.AMBER_QUICK_SOLID_IDS
import com.israadev.nuxlauncher.ui.theme.AmberStyle
import com.israadev.nuxlauncher.ui.theme.AmberUi
import com.israadev.nuxlauncher.ui.theme.amberAccentFromId
import com.israadev.nuxlauncher.ui.theme.amberScrimBrush
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

/*
 * Kategori "Tampilan" di Pengaturan. Susunannya mengikuti satu aturan supaya mudah dihafal:
 *
 *   Home          : apa yang terlihat di layar utama (gaya Home dan karakternya)
 *   Tema          : rupa seluruh launcher (ukuran, gerak, bentuk, dan warna)
 *   Latar & efek  : apa yang ada di belakang semua layar
 *
 * Bahasa dan Discord ada di kategori Aplikasi, bukan di sini.
 *
 * Tiap kelompok punya lambang, judul, dan satu baris penjelasan. Pilihan yang menyangkut rupa ditampilkan sebagai
 * gambar, bukan hanya nama. Semua gambar pratinjau diam (digambar sekali), jadi tidak membebani HP.
 */

/** Tab kategori Tampilan, urut sesuai [AppearanceSettings]. */
internal val APPEARANCE_TABS: List<Pair<ImageVector, String>> = listOf(
    Icons.Outlined.Home to "Home",
    Icons.Outlined.Palette to "Tema",
    Icons.Outlined.Image to "Latar & efek"
)

/** Dinaikkan setiap latar diganti atau dikembalikan, supaya pratinjau latar di Pengaturan dimuat ulang. */
internal object WallpaperStamp {
    var value by mutableIntStateOf(0)
}

/**
 * Isi kategori Tampilan. [tab] = halaman yang dibuka; saat [searching] semua halaman disusun dan baris yang cocok
 * menyebut letaknya. Nilai dibaca langsung dari [SettingsManager] dan disimpan begitu diubah.
 */
@Composable
internal fun AppearanceSettings(
    tab: Int,
    searching: Boolean,
    onEditPanelLayout: () -> Unit,
    onChangeBackground: () -> Unit,
    onOpenTheme: () -> Unit
) {
    val context = LocalContext.current
    val settings by SettingsManager.settings.collectAsState()
    // Selalu menyalin dari nilai terbaru, bukan dari nilai saat layar terakhir disusun.
    fun update(change: (LauncherSettings) -> LauncherSettings) {
        SettingsManager.updateSettings(context, change(SettingsManager.settings.value))
    }

    SettingsPage("Tampilan › Home", searching || tab == 0) {
        HomePage(settings, searching, ::update, onEditPanelLayout, onOpenTheme)
    }
    SettingsPage("Tampilan › Tema", searching || tab == 1) {
        SizeGroup(settings, ::update)
        StylePage(settings, searching, ::update)
        FontGroup(settings, ::update)
    }
    SettingsPage("Tampilan › Latar & efek", searching || tab == 2) {
        BackgroundPage(settings, ::update, onChangeBackground)
    }
}

/** Satu kelompok: lambang berwarna aksen, judul, satu baris penjelasan, lalu kartunya. */
@Composable
internal fun AppearanceGroup(
    icon: ImageVector,
    title: String,
    hint: String,
    content: @Composable ColumnScope.() -> Unit
) {
    // Saat mencari, baris tampil sendiri-sendiri di kartunya masing-masing.
    if (LocalSettingsFilter.current != null) {
        Column(content = content)
        return
    }
    Row(
        modifier = Modifier.padding(start = 4.dp, top = 14.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(AmberUi.AccentBrush),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(19.dp))
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column {
            Text(text = title, color = AmberUi.Text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(text = hint, color = AmberUi.TextDim, fontSize = 12.sp, lineHeight = 15.sp)
        }
    }
    AmberCard(content = content)
}

// ---------------------------------------------------------------------------------------------------------------
// Home
// ---------------------------------------------------------------------------------------------------------------

/** Satu gaya Home: [id] yang dipakai di layar ini, nama, dan penjelasan singkat di bawah pilihan. */
private class HomeStyle(val id: String, val label: String, val desc: String)

private val HOME_STYLES = listOf(
    HomeStyle("default", "Default", "Tampilan bawaan: tombol main besar di bawah, karakter di kanan."),
    HomeStyle(
        "desktop",
        "Desktop",
        "Seperti PC: ikon instance dan taskbar. Klik 2x untuk main, klik kanan untuk menu. Cocok untuk mouse atau tablet."
    ),
    HomeStyle("panel", "Panel", "Karakter skinmu di kiri, ubin menu di kanan. Tata letaknya bisa kamu atur sendiri.")
)

/** Teks yang dicocokkan saat mencari; menyebut ketiga gaya. */
private const val HOME_STYLE_SEARCH_DESC =
    "Default: tampilan bawaan. Desktop: seperti PC, ikon instance (klik 2x untuk main, klik kanan untuk menu) dan " +
        "taskbar, cocok untuk mouse atau tablet. Panel: karakter skinmu di kiri dan ubin menu di kanan."

@Composable
private fun HomePage(
    s: LauncherSettings,
    searching: Boolean,
    update: ((LauncherSettings) -> LauncherSettings) -> Unit,
    onEditPanelLayout: () -> Unit,
    onOpenTheme: () -> Unit
) {
    val selected = if (s.desktopMode) "desktop" else if (s.panelHome) "panel" else "default"

    AppearanceGroup(Icons.Outlined.Home, "Gaya Home", "Pilih susunan layar utama") {
        SettingFrame("Tampilan Home", HOME_STYLE_SEARCH_DESC) {
            HomeStylePicker(selected) { id ->
                update { it.copy(desktopMode = id == "desktop", panelHome = id == "panel") }
            }
        }
        if (selected == "panel") {
            SettingDivider()
            SettingActionRow(
                title = "Atur tata letak Panel",
                desc = "Geser dan ubah ukuran karakter serta tombol di Home Panel. Bisa dikembalikan ke bawaan kapan saja.",
                actionLabel = "Atur",
                onClick = onEditPanelLayout
            )
        }
    }

    AppearanceGroup(Icons.Outlined.Person, "Karakter di Home", "Figur skin akunmu: tampil, nama, dan besarnya") {
        if (selected == "desktop" && !searching) {
            Text(
                text = "Gaya Desktop tidak menampilkan karakter. Pilih Default atau Panel untuk mengaturnya.",
                color = AmberUi.TextDim,
                fontSize = 13.sp,
                lineHeight = 17.sp,
                modifier = Modifier.padding(vertical = 12.dp)
            )
        } else {
            SettingSwitchRow(
                title = "Pratinjau skin di Home",
                desc = "Figur skin akunmu di Home. Geser kiri-kanan untuk memutarnya. Matikan bila HP terasa berat.",
                checked = s.homeSkinPreview,
                onCheckedChange = { on -> update { it.copy(homeSkinPreview = on) } }
            )
            if (s.homeSkinPreview) {
                SettingDivider()
                SettingSwitchRow(
                    title = "Nama pemain di atas skin",
                    desc = "Label nama akun aktif di atas kepala karakter di Home, seperti di dalam game. Bawaan nyala.",
                    checked = s.homeNametag,
                    onCheckedChange = { on -> update { it.copy(homeNametag = on) } }
                )
                SettingDivider()
                // Nilai sementara selama menggeser; baru disimpan saat jari diangkat.
                var skinScale by remember(s.homeSkinScalePercent) {
                    mutableIntStateOf(s.homeSkinScalePercent.coerceIn(50, 130))
                }
                SettingSliderRow(
                    title = "Ukuran skin di Home",
                    desc = "Besar figur skin di Home saja, terpisah dari Ukuran UI. Bawaan 100%.",
                    valueText = "$skinScale%",
                    value = skinScale.toFloat(),
                    valueRange = 50f..130f,
                    steps = 15,
                    onValueChange = { skinScale = it.roundToInt().coerceIn(50, 130) },
                    onValueChangeFinished = { update { it.copy(homeSkinScalePercent = skinScale) } }
                )
            }
        }
    }

    // Gaya label nama pemain: hanya bila label benar-benar tampil (karakter tampil dan nama menyala)
    if (searching || (selected != "desktop" && s.homeSkinPreview && s.homeNametag)) {
        NametagStyleGroups(s, searching, update)
    }

    // Penunjuk jalan untuk yang mencari ukuran launcher di sini.
    if (!searching) {
        Spacer(modifier = Modifier.height(10.dp))
        AmberCard {
            SettingActionRow(
                title = "Ukuran seluruh launcher",
                desc = "Menu, tombol, dan teks diatur di tab Tema. Ukuran skin di atas hanya untuk karakter.",
                actionLabel = "Buka Tema",
                onClick = onOpenTheme
            )
        }
    }
}

/** Tiga kartu bergambar berdampingan; di layar sempit bisa digeser. */
@Composable
private fun HomeStylePicker(selected: String, onSelect: (String) -> Unit) {
    val thumb = rememberWallpaperThumb()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val narrow = maxWidth < 420.dp
            val rowModifier = if (narrow) {
                Modifier.horizontalScroll(rememberScrollState())
            } else {
                Modifier.fillMaxWidth()
            }
            Row(modifier = rowModifier, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HOME_STYLES.forEach { style ->
                    val isSelected = style.id == selected
                    PreviewTile(
                        label = style.label,
                        selected = isSelected,
                        onClick = { onSelect(style.id) },
                        modifier = if (narrow) Modifier.width(168.dp) else Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(12.dp))
                        ) {
                            WallpaperImage(thumb, Modifier.fillMaxSize())
                            HomeMiniature(style.id, Modifier.fillMaxSize())
                        }
                    }
                }
            }
        }
        Text(
            text = (HOME_STYLES.firstOrNull { it.id == selected } ?: HOME_STYLES.first()).desc,
            color = AmberUi.TextDim,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            modifier = Modifier.padding(top = 8.dp, start = 2.dp)
        )
    }
}

/** Bingkai pilihan bergambar: gambar di atas, penanda terpilih dan nama di bawah. */
@Composable
private fun PreviewTile(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    picture: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(if (selected) AmberUi.Accent.copy(alpha = 0.22f) else AmberUi.GhostFill, shape)
            .border(
                if (selected) 2.dp else 1.dp,
                if (selected) AmberUi.AccentEdge else AmberUi.OutlineStrong,
                shape
            )
            .clickable { onClick() }
            .padding(6.dp)
    ) {
        picture()
        Row(
            modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val dot = Modifier.size(18.dp).clip(CircleShape)
            Box(
                modifier = if (selected) {
                    dot.background(AmberUi.AccentBrush, CircleShape)
                } else {
                    dot.border(1.5.dp, AmberUi.BorderStrong, CircleShape)
                },
                contentAlignment = Alignment.Center
            ) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Outlined.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                color = AmberUi.Text,
                fontSize = 14.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

/** Denah kecil sebuah gaya Home. Semua letak berupa pecahan lebar dan tinggi kartu. */
@Composable
private fun HomeMiniature(style: String, modifier: Modifier) {
    val accent = AmberUi.AccentBrush
    Canvas(modifier = modifier) {
        drawRect(Color.Black.copy(alpha = 0.30f))
        val light = Color.White.copy(alpha = 0.90f)
        val faint = Color.White.copy(alpha = 0.50f)
        when (style) {
            "desktop" -> {
                for (column in 0..1) {
                    for (row in 0..2) {
                        val x = 0.06f + column * 0.12f
                        val y = 0.09f + row * 0.23f
                        if ((column + row) % 2 == 0) block(x, y, 0.075f, 0.12f, accent, 0.03f)
                        else pane(x, y, 0.075f, 0.12f, 0.03f)
                        block(x, y + 0.14f, 0.075f, 0.03f, faint, 0.015f)
                    }
                }
                // Widget di kanan atas
                pane(0.66f, 0.09f, 0.28f, 0.27f, 0.06f)
                block(0.70f, 0.15f, 0.16f, 0.06f, light, 0.03f)
                block(0.70f, 0.25f, 0.20f, 0.035f, faint, 0.015f)
                // Taskbar
                block(0f, 0.85f, 1f, 0.15f, Color(0xF2121217), 0f)
                block(0.025f, 0.88f, 0.055f, 0.09f, accent, 0.025f)
                for (i in 0..2) block(0.11f + i * 0.075f, 0.88f, 0.055f, 0.09f, faint, 0.025f)
                block(0.85f, 0.905f, 0.11f, 0.04f, light, 0.02f)
            }
            "panel" -> {
                // Pengaturan dan Tentang (kiri atas), status (kanan atas)
                paneDot(0.075f, 0.13f, 0.058f)
                paneDot(0.160f, 0.13f, 0.058f)
                pane(0.70f, 0.07f, 0.25f, 0.11f, 0.055f)
                figure(0.25f, 0.20f, 0.60f)
                // Akun aktif (kiri bawah)
                pane(0.04f, 0.84f, 0.23f, 0.11f, 0.055f)
                // Kartu main, Akun, Mod, dan strip
                block(0.52f, 0.23f, 0.43f, 0.26f, accent, 0.07f)
                playMark(0.60f, 0.36f, 0.12f)
                block(0.68f, 0.335f, 0.19f, 0.05f, light, 0.025f)
                pane(0.52f, 0.52f, 0.175f, 0.18f, 0.055f)
                pane(0.715f, 0.52f, 0.235f, 0.18f, 0.055f)
                pane(0.58f, 0.75f, 0.37f, 0.11f, 0.055f)
            }
            else -> {
                // Pil pemain dan Tentang
                pane(0.05f, 0.07f, 0.27f, 0.13f, 0.065f)
                dot(0.090f, 0.135f, 0.042f, light)
                block(0.135f, 0.115f, 0.14f, 0.04f, light, 0.02f)
                paneDot(0.918f, 0.135f, 0.066f)
                figure(0.785f, 0.22f, 0.50f)
                // Nama instance dan versi
                block(0.055f, 0.56f, 0.24f, 0.055f, light, 0.025f)
                block(0.055f, 0.65f, 0.17f, 0.04f, faint, 0.02f)
                // Baris bawah: navigasi dan tombol main
                pane(0.05f, 0.76f, 0.51f, 0.17f, 0.085f)
                for (i in 0..3) block(0.09f + i * 0.12f, 0.815f, 0.07f, 0.06f, faint, 0.03f)
                block(0.62f, 0.75f, 0.33f, 0.19f, accent, 0.095f)
                playMark(0.68f, 0.845f, 0.09f)
                block(0.745f, 0.825f, 0.14f, 0.045f, light, 0.022f)
            }
        }
    }
}

/** Panel gelap bergaris tepi terang, meniru panel launcher; tepinya membuatnya terlihat di atas wallpaper gelap. */
private fun DrawScope.pane(x: Float, y: Float, w: Float, h: Float, radius: Float) {
    val topLeft = Offset(x * size.width, y * size.height)
    val paneSize = Size(w * size.width, h * size.height)
    val corner = CornerRadius(radius * size.height)
    drawRoundRect(color = PaneFill, topLeft = topLeft, size = paneSize, cornerRadius = corner)
    drawRoundRect(color = PaneEdge, topLeft = topLeft, size = paneSize, cornerRadius = corner, style = Stroke(1.dp.toPx()))
}

private fun DrawScope.paneDot(x: Float, y: Float, radius: Float) {
    val center = Offset(x * size.width, y * size.height)
    drawCircle(PaneFill, radius = radius * size.height, center = center)
    drawCircle(PaneEdge, radius = radius * size.height, center = center, style = Stroke(1.dp.toPx()))
}

private val PaneFill = Color(0xD9262130)
private val PaneEdge = Color(0x73FFFFFF)

/** Persegi membulat; [x], [y], [w], [h] pecahan ukuran gambar, [radius] pecahan tingginya. */
private fun DrawScope.block(x: Float, y: Float, w: Float, h: Float, color: Color, radius: Float) {
    drawRoundRect(
        color = color,
        topLeft = Offset(x * size.width, y * size.height),
        size = Size(w * size.width, h * size.height),
        cornerRadius = CornerRadius(radius * size.height)
    )
}

private fun DrawScope.block(x: Float, y: Float, w: Float, h: Float, brush: Brush, radius: Float) {
    drawRoundRect(
        brush = brush,
        topLeft = Offset(x * size.width, y * size.height),
        size = Size(w * size.width, h * size.height),
        cornerRadius = CornerRadius(radius * size.height)
    )
}

private fun DrawScope.dot(x: Float, y: Float, radius: Float, color: Color) {
    drawCircle(color, radius = radius * size.height, center = Offset(x * size.width, y * size.height))
}

/** Segitiga "main" putih dengan titik tengah ([x], [y]) setinggi [h]. */
private fun DrawScope.playMark(x: Float, y: Float, h: Float) {
    val half = h * size.height / 2f
    val cx = x * size.width
    val cy = y * size.height
    val path = Path().apply {
        moveTo(cx - half * 0.7f, cy - half)
        lineTo(cx + half, cy)
        lineTo(cx - half * 0.7f, cy + half)
        close()
    }
    drawPath(path, Color.White)
}

/**
 * Figur pemain sederhana dari kotak-kotak (kepala, badan, tangan, kaki) dalam satu warna. [center] = tengahnya,
 * [top] = puncaknya, [height] = tingginya, semuanya pecahan ukuran gambar.
 */
private fun DrawScope.figure(center: Float, top: Float, height: Float) {
    val unit = height * size.height / 32f
    val x = center * size.width
    val y = top * size.height
    fun part(dx: Float, dy: Float, w: Float, h: Float, alpha: Float) {
        drawRect(
            color = Color.White.copy(alpha = alpha),
            topLeft = Offset(x + dx * unit, y + dy * unit),
            size = Size(w * unit, h * unit)
        )
    }
    part(-4f, 0f, 8f, 8f, 0.95f)
    part(-4f, 8.6f, 8f, 11.4f, 0.85f)
    part(-8.4f, 8.6f, 3.8f, 11.4f, 0.65f)
    part(4.6f, 8.6f, 3.8f, 11.4f, 0.65f)
    part(-4f, 20.6f, 3.8f, 11.4f, 0.75f)
    part(0.2f, 20.6f, 3.8f, 11.4f, 0.75f)
}

// ---------------------------------------------------------------------------------------------------------------
// Tema
// ---------------------------------------------------------------------------------------------------------------

/** Yang berlaku untuk seluruh launcher, ditaruh paling atas karena paling sering dicari. */
@Composable
private fun SizeGroup(
    s: LauncherSettings,
    update: ((LauncherSettings) -> LauncherSettings) -> Unit
) {
    AppearanceGroup(Icons.Outlined.AspectRatio, "Ukuran dan gerak", "Berlaku untuk seluruh launcher") {
        // Nilai sementara selama menggeser; baru disimpan saat jari diangkat, supaya seluruh layar tidak berubah
        // ukuran di bawah jari yang sedang menggeser.
        var uiScale by remember(s.uiScalePercent) { mutableIntStateOf(s.uiScalePercent.coerceIn(70, 130)) }
        SettingSliderRow(
            title = "Ukuran UI",
            desc = "Perbesar atau perkecil seluruh tampilan launcher (menu, tombol, dan teks). Bawaan 100%. Di layar sempit batas atasnya turun sendiri supaya tombol tidak terpotong.",
            valueText = "$uiScale%",
            value = uiScale.toFloat(),
            valueRange = 70f..130f,
            steps = 11,
            onValueChange = { uiScale = it.roundToInt().coerceIn(70, 130) },
            onValueChangeFinished = { update { it.copy(uiScalePercent = uiScale) } }
        )
        SettingDivider()
        SettingSwitchRow(
            title = "Animasi antarmuka",
            desc = "Gerak halus saat pindah layar, membuka dialog, dan menekan tombol. Matiin kalo kamu merasa lag atau patah-patah.",
            checked = s.uiAnimations,
            onCheckedChange = { on -> update { it.copy(uiAnimations = on) } }
        )
    }
}

private const val ACCENT_DESC =
    "Warna tombol dan penanda terpilih di seluruh launcher. Ketuk + untuk memilih warna sendiri."
private const val TINT_DESC =
    "Warna panel, tepi, dan kartu. Hitam adalah tampilan bawaan; ketuk + untuk memilih warna sendiri."

@Composable
private fun StylePage(
    s: LauncherSettings,
    searching: Boolean,
    update: ((LauncherSettings) -> LauncherSettings) -> Unit
) {
    if (!searching) {
        Spacer(modifier = Modifier.height(6.dp))
        AmberCard { ThemePreview() }
    }

    AppearanceGroup(Icons.Outlined.Layers, "Gaya panel", "Bentuk dasar panel dan tombol") {
        val styleDesc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            "Default memakai tema AmberLauncher sendiri. Liquid Glass memburamkan latar di belakang panel dan tombol."
        } else {
            "Liquid Glass butuh Android 12 ke atas, di HP ini otomatis memakai Default."
        }
        SettingFrame("Gaya tampilan", styleDesc) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val selected = AmberStyle.fromId(s.uiStyle)
                    AmberStyle.entries.forEach { style ->
                        PreviewTile(
                            label = style.label,
                            selected = style == selected,
                            onClick = {
                                AmberUi.setStyle(style.id)
                                update { it.copy(uiStyle = style.id) }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            StyleMiniature(style)
                        }
                    }
                }
                Text(
                    text = styleDesc,
                    color = AmberUi.TextDim,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(top = 8.dp, start = 2.dp)
                )
            }
        }
    }

    AppearanceGroup(Icons.Outlined.Palette, "Warna", "Warna tombol dan warna panel") {
        SettingFrame("Aksen warna", ACCENT_DESC) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp)
            ) {
                SettingRowText(title = "Aksen warna", desc = ACCENT_DESC)
                Spacer(modifier = Modifier.height(12.dp))
                val pick: (String) -> Unit = { id ->
                    AmberUi.setAccent(id)
                    update { it.copy(accentColor = id) }
                }
                AccentSwatchRow(
                    accents = AMBER_ACCENTS.filter { it.id in AMBER_QUICK_SOLID_IDS },
                    selectedId = s.accentColor,
                    gradient = false,
                    onPick = pick
                )
                Text(
                    text = "Gradient halus",
                    color = AmberUi.TextDim,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 4.dp, bottom = 10.dp)
                )
                AccentSwatchRow(
                    accents = AMBER_ACCENTS.filter { it.id in AMBER_QUICK_GRADIENT_IDS },
                    selectedId = s.accentColor,
                    gradient = true,
                    onPick = pick
                )
                Text(
                    text = amberAccentFromId(s.accentColor).label,
                    color = AmberUi.TextDim,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        }
        SettingDivider()
        SettingFrame("Warna UI", TINT_DESC) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp)
            ) {
                SettingRowText(title = "Warna UI", desc = TINT_DESC)
                Spacer(modifier = Modifier.height(12.dp))
                UiTintSwatchRow(
                    presets = UI_TINT_PRESETS,
                    tintOn = s.uiTintOn,
                    hue = s.simpleHue,
                    tone = s.simpleTone,
                    onBlack = {
                        AmberUi.setTint(false, s.simpleHue, s.simpleTone)
                        update { it.copy(uiTintOn = false) }
                    },
                    onPick = { h, t ->
                        AmberUi.setTint(true, h, t)
                        update { it.copy(uiTintOn = true, simpleHue = h, simpleTone = t) }
                    }
                )
                Text(
                    text = uiTintLabel(UI_TINT_PRESETS, s.uiTintOn, s.simpleHue, s.simpleTone),
                    color = AmberUi.TextDim,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        }
        if (s.uiTintOn) {
            SettingDivider()
            var tone by remember(s.simpleTone) { mutableIntStateOf(s.simpleTone) }
            SettingSliderRow(
                title = "Kepekatan warna",
                desc = "Geser ke kiri untuk abu-abu netral, ke kanan untuk warna yang lebih kuat.",
                valueText = "$tone%",
                value = tone.toFloat(),
                valueRange = 0f..100f,
                steps = 19,
                onValueChange = { tone = it.roundToInt().coerceIn(0, 100) },
                onValueChangeFinished = {
                    AmberUi.setTint(true, s.simpleHue, tone)
                    update { it.copy(simpleTone = tone) }
                }
            )
        }
    }

    AppearanceGroup(Icons.Outlined.CropSquare, "Tepi dan panel", "Garis tepi dan kepekatan panel") {
        SettingSwitchRow(
            title = "Tepi panel",
            desc = "Garis tipis di sekeliling panel, kartu, dan tombol. Matikan untuk tampilan yang lebih polos.",
            checked = s.outlineOn,
            onCheckedChange = { on ->
                AmberUi.setOutline(on, s.outlineStrength, s.outlineFollowAccent)
                update { it.copy(outlineOn = on) }
            }
        )
        if (s.outlineOn) {
            SettingDivider()
            OutlineLookSettings(s, update)
            SettingDivider()
            var strength by remember(s.outlineStrength) { mutableIntStateOf(s.outlineStrength) }
            SettingSliderRow(
                title = "Kekuatan tepi",
                desc = "Seberapa jelas garis tepi terlihat. 100% adalah bawaan.",
                valueText = "$strength%",
                value = strength.toFloat(),
                valueRange = 30f..200f,
                steps = 16,
                onValueChange = { strength = it.roundToInt().coerceIn(30, 200) },
                onValueChangeFinished = {
                    AmberUi.setOutline(true, strength, s.outlineFollowAccent)
                    update { it.copy(outlineStrength = strength) }
                }
            )
            SettingDivider()
            SettingSwitchRow(
                title = "Tepi ikut warna aksen",
                desc = "Garis tepi memakai warna aksen, bukan putih tipis.",
                checked = s.outlineFollowAccent,
                onCheckedChange = { on ->
                    AmberUi.setOutline(true, s.outlineStrength, on)
                    update { it.copy(outlineFollowAccent = on) }
                }
            )
        }
        SettingDivider()
        var opacity by remember(s.panelOpacityPct) { mutableIntStateOf(s.panelOpacityPct) }
        SettingSliderRow(
            title = "Kepekatan panel",
            desc = "Seberapa pekat latar panel dan kartu. 100% adalah bawaan; turunkan agar wallpaper lebih terlihat.",
            valueText = "$opacity%",
            value = opacity.toFloat(),
            valueRange = 60f..140f,
            steps = 7,
            onValueChange = { opacity = it.roundToInt().coerceIn(60, 140) },
            onValueChangeFinished = {
                AmberUi.setPanelOpacity(opacity)
                update { it.copy(panelOpacityPct = opacity) }
            }
        )
    }
}

/** Contoh tombol, saklar, dan penggeser yang langsung berubah mengikuti pilihan warna dan tepi di bawahnya. */
@Composable
private fun ThemePreview() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp)
    ) {
        Text(text = "Contoh tampilan", color = AmberUi.TextDim, fontSize = 12.sp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Gambar saja, bukan tombol sungguhan: tidak bisa diketuk dan tidak jadi perhentian fokus gamepad.
            Row(
                modifier = Modifier
                    .height(36.dp)
                    .clip(CircleShape)
                    .background(AmberUi.AccentBrush, CircleShape)
                    .border(1.dp, AmberUi.AccentEdge, CircleShape)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = "Main", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .height(36.dp)
                    .clip(CircleShape)
                    .background(AmberUi.GhostFill, CircleShape)
                    .amberOutline(CircleShape, strong = true)
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(text = "Tombol", color = AmberUi.Text, fontSize = 13.sp, maxLines = 1)
            }
            Spacer(modifier = Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .size(width = 44.dp, height = 24.dp)
                    .clip(CircleShape)
                    .background(AmberUi.Accent, CircleShape)
                    .padding(3.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Box(modifier = Modifier.size(18.dp).clip(CircleShape).background(Color.White))
            }
        }
        Box(
            modifier = Modifier
                .padding(top = 12.dp)
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape)
                .background(AmberUi.BorderStrong)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.6f)
                    .height(6.dp)
                    .background(AmberUi.AccentSoft)
            )
        }
    }
}

/** Beda dua gaya panel: Default gelap rata, Liquid Glass bening dengan kilau di tepi atas. */
@Composable
private fun StyleMiniature(style: AmberStyle) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(70.dp)
            .clip(RoundedCornerShape(12.dp))
    ) {
        drawRect(Brush.linearGradient(listOf(Color(0xFF35507A), Color(0xFF4F7A52), Color(0xFFA8763C))))
        dot(0.20f, 0.30f, 0.26f, Color(0xFFFFD27A))
        dot(0.80f, 0.80f, 0.34f, Color(0xFF7FB6FF))
        val topLeft = Offset(size.width * 0.14f, size.height * 0.20f)
        val panel = Size(size.width * 0.72f, size.height * 0.60f)
        val corner = CornerRadius(size.height * 0.16f)
        if (style == AmberStyle.LIQUID) {
            drawRoundRect(
                brush = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.48f), Color.White.copy(alpha = 0.18f)),
                    startY = topLeft.y,
                    endY = topLeft.y + panel.height
                ),
                topLeft = topLeft,
                size = panel,
                cornerRadius = corner
            )
            drawRoundRect(
                color = Color.White.copy(alpha = 0.75f),
                topLeft = topLeft,
                size = panel,
                cornerRadius = corner,
                style = Stroke(width = 1.dp.toPx())
            )
        } else {
            drawRoundRect(color = Color(0xD9141218), topLeft = topLeft, size = panel, cornerRadius = corner)
        }
        block(0.22f, 0.34f, 0.36f, 0.09f, Color.White.copy(alpha = 0.92f), 0.045f)
        block(0.22f, 0.52f, 0.52f, 0.07f, Color.White.copy(alpha = 0.55f), 0.035f)
    }
}

// ---------------------------------------------------------------------------------------------------------------
// Latar & efek
// ---------------------------------------------------------------------------------------------------------------

@Composable
private fun BackgroundPage(
    s: LauncherSettings,
    update: ((LauncherSettings) -> LauncherSettings) -> Unit,
    onChangeBackground: () -> Unit
) {
    AppearanceGroup(Icons.Outlined.Wallpaper, "Wallpaper", "Gambar di belakang semua layar") {
        SettingFrame("Latar", "Foto, GIF, atau video") {
            WallpaperPreview(dimPercent = s.bgDim, onChange = onChangeBackground)
        }
        SettingDivider()
        SettingSliderRow(
            title = "Redupkan latar",
            desc = "Seberapa gelap latar di layar selain Home.",
            valueText = "${s.bgDim}%",
            value = s.bgDim.toFloat(),
            valueRange = 0f..100f,
            steps = 19,
            onValueChange = { v -> update { it.copy(bgDim = v.roundToInt().coerceIn(0, 100)) } }
        )
    }

    AppearanceGroup(Icons.Outlined.Movie, "Latar bergerak", "Khusus latar GIF atau video") {
        SettingSwitchRow(
            title = "Gerakkan GIF dan video",
            desc = "Matikan untuk menampilkan gambar diam saja. Paling hemat baterai dan RAM.",
            checked = s.homeBgAnimate,
            onCheckedChange = { on -> update { it.copy(homeBgAnimate = on) } }
        )
        SettingDivider()
        SettingSwitchRow(
            title = "Jeda saat Hemat Baterai",
            desc = "GIF dan video berhenti otomatis selama mode Hemat Baterai HP menyala.",
            checked = s.homeBgPauseOnPowerSave,
            onCheckedChange = { on -> update { it.copy(homeBgPauseOnPowerSave = on) } }
        )
        SettingDivider()
        SettingSwitchRow(
            title = "Suara video",
            desc = "Bawaan mati. Otomatis bisu bila aplikasi lain sedang memutar musik.",
            checked = s.homeBgSound,
            onCheckedChange = { on -> update { it.copy(homeBgSound = on) } }
        )
        if (s.homeBgSound) {
            SettingDivider()
            SettingSliderRow(
                title = "Volume video",
                valueText = "${s.homeBgVolume}%",
                value = s.homeBgVolume.toFloat(),
                valueRange = 0f..100f,
                steps = 19,
                onValueChange = { v -> update { it.copy(homeBgVolume = v.roundToInt().coerceIn(0, 100)) } }
            )
        }
    }

    AppearanceGroup(Icons.Outlined.AutoAwesome, "Efek partikel", "Salju, sakura, hujan, dan lainnya") {
        SettingSwitchRow(
            title = "Efek di beranda",
            desc = "Partikel yang turun atau melayang di Beranda dan layar lain: salju, sakura, daun, hujan, dan lainnya. Bawaan mati.",
            checked = s.snowEnabled,
            onCheckedChange = { on -> update { it.copy(snowEnabled = on) } }
        )
        if (s.snowEnabled) {
            val effect = normalizeHomeEffect(s.homeEffect)
            SettingDivider()
            val effectDesc = "Pilih yang cocok dengan wallpaper-mu. Sakura dan daun cocok untuk pemandangan, kunang-kunang dan kilau bintang untuk wallpaper gelap, hujan dan gelembung untuk suasana sejuk."
            SettingFrame("Jenis efek", effectDesc) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp)
                ) {
                    SettingRowText(title = "Jenis efek", desc = effectDesc)
                    Spacer(modifier = Modifier.height(10.dp))
                    EffectTiles(effect) { id -> update { it.copy(homeEffect = id) } }
                }
            }
            if (effect == HOME_EFFECT_SNOW) {
                // Tanpa tombol saklar baru: hiasan Natal ikut efek Salju. Tombol "Putar ulang" hanya untuk melihat
                // lagi sambutan Natal (suara + animasi tema baru).
                SettingDivider()
                SettingActionRow(
                    title = "Hiasan Natal",
                    desc = "Di bulan Desember, efek Salju dilengkapi salju yang menumpuk di tepi UI, pohon Natal mini, dan rangkaian lampu berkelip.",
                    actionLabel = "Putar ulang",
                    onClick = { ChristmasWelcomeState.replay() }
                )
            }
            SettingDivider()
            val amount = s.snowAmount.coerceIn(10, 100)
            SettingSliderRow(
                title = "Jumlah efek",
                valueText = "$amount%",
                value = amount.toFloat(),
                valueRange = 10f..100f,
                steps = 8,
                onValueChange = { v -> update { it.copy(snowAmount = v.roundToInt().coerceIn(10, 100)) } }
            )
        }
    }
}

/** Pratinjau besar latar (dengan peredupan yang sedang dipakai) dan tombol ganti; di tempat sempit ditumpuk. */
@Composable
private fun WallpaperPreview(dimPercent: Int, onChange: () -> Unit) {
    val thumb = rememberWallpaperThumb()
    val shape = RoundedCornerShape(16.dp)
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp)
    ) {
        val stacked = maxWidth < 440.dp
        val previewWidth = if (stacked) minOf(maxWidth, 320.dp) else minOf(maxWidth * 0.56f, 280.dp)
        val picture: @Composable () -> Unit = {
            Box(
                modifier = Modifier
                    .width(previewWidth)
                    .aspectRatio(16f / 9f)
                    .clip(shape)
                    .amberOutline(shape, strong = true)
            ) {
                WallpaperImage(thumb, Modifier.fillMaxSize())
                Box(modifier = Modifier.fillMaxSize().background(amberScrimBrush(dimPercent / 100f)))
                // Panel contoh, supaya terlihat apakah tulisan masih terbaca di atas latar ini.
                Canvas(modifier = Modifier.fillMaxSize()) {
                    block(0.16f, 0.26f, 0.68f, 0.48f, AmberUi.Surface, 0.09f)
                    block(0.23f, 0.39f, 0.34f, 0.07f, AmberUi.Text, 0.035f)
                    block(0.23f, 0.54f, 0.50f, 0.055f, AmberUi.TextDim, 0.028f)
                }
            }
        }
        val info: @Composable () -> Unit = {
            Column {
                Text(text = "Latar", color = AmberUi.Text, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text(text = "Foto, GIF, atau video", color = AmberUi.TextDim, fontSize = 12.sp, lineHeight = 16.sp)
                Spacer(modifier = Modifier.height(8.dp))
                AmberPillButton(
                    text = "Ganti latar",
                    icon = Icons.Outlined.Image,
                    filled = false,
                    onClick = onChange
                )
            }
        }
        if (stacked) {
            Column {
                picture()
                Spacer(modifier = Modifier.height(10.dp))
                info()
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                picture()
                Spacer(modifier = Modifier.width(14.dp))
                info()
            }
        }
    }
}

/** Latar pilihan pengguna (bingkai diam), atau latar bawaan bila belum diganti. */
@Composable
private fun WallpaperImage(thumb: ImageBitmap?, modifier: Modifier) {
    if (thumb != null) {
        Image(bitmap = thumb, contentDescription = null, contentScale = ContentScale.Crop, modifier = modifier)
    } else {
        Image(
            painter = painterResource(id = R.drawable.mc_hero_bg),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    }
}

/** Salinan kecil latar pilihan, dibaca di thread latar. Latar video menyimpan posternya di berkas yang sama. */
@Composable
private fun rememberWallpaperThumb(): ImageBitmap? {
    val context = LocalContext.current
    val stamp = WallpaperStamp.value
    val thumb = produceState<ImageBitmap?>(initialValue = null, stamp) {
        value = withContext(Dispatchers.IO) { loadWallpaperThumb(File(context.filesDir, "home_bg")) }
    }
    return thumb.value
}

private fun loadWallpaperThumb(file: File): ImageBitmap? = runCatching {
    if (!file.exists() || file.length() == 0L) return@runCatching null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    var sample = 1
    while (bounds.outWidth / (sample * 2) >= 480) sample *= 2
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    BitmapFactory.decodeFile(file.absolutePath, options)?.asImageBitmap()
}.getOrNull()

private fun effectIcon(id: String): ImageVector = when (id) {
    "sakura" -> Icons.Outlined.LocalFlorist
    "leaves" -> Icons.Outlined.Eco
    "rain" -> Icons.Outlined.WaterDrop
    "fireflies" -> Icons.Outlined.Lightbulb
    "sparkle" -> Icons.Outlined.AutoAwesome
    "embers" -> Icons.Outlined.LocalFireDepartment
    "bubbles" -> Icons.Outlined.BubbleChart
    else -> Icons.Outlined.AcUnit
}

/** Jenis efek sebagai ubin berlambang, empat per baris, jadi semua pilihan terlihat sekaligus. */
@Composable
private fun EffectTiles(selected: String, onSelect: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HomeEffectChoices.chunked(4).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                row.forEach { (id, label) ->
                    val isSelected = id == selected
                    val shape = RoundedCornerShape(16.dp)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .height(68.dp)
                            .clip(shape)
                            .background(
                                if (isSelected) AmberUi.Accent.copy(alpha = 0.30f) else AmberUi.GhostFill,
                                shape
                            )
                            .border(
                                if (isSelected) 2.dp else 1.dp,
                                if (isSelected) AmberUi.AccentEdge else AmberUi.OutlineStrong,
                                shape
                            )
                            .clickable { onSelect(id) }
                            .padding(horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = effectIcon(id),
                            contentDescription = null,
                            tint = if (isSelected) Color.White else AmberUi.AccentSoft,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = label,
                            color = AmberUi.Text,
                            fontSize = 12.sp,
                            lineHeight = 14.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
                repeat(4 - row.size) { Spacer(modifier = Modifier.weight(1f)) }
            }
        }
    }
}
