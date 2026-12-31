package com.israadev.nuxlauncher.ui.components

import android.os.Build
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.israadev.nuxlauncher.core.models.LauncherSettings
import com.israadev.nuxlauncher.ui.theme.AmberUi
import kotlin.math.roundToInt
import android.graphics.Typeface as AndroidTypeface

// Semua ukuran nametag dihitung dari "unit" figur: berapa piksel layar untuk satu piksel skin. Label ikut membesar di
// monitor besar dan mengecil di HP kecil, selalu sebanding dengan karakternya (ukuran tetap dalam dp tidak bisa begitu).
// Semua gaya digambar dengan bentuk sederhana, tanpa blur, tanpa animasi, dan hanya sekali saat disusun.

/** Ruang di atas topi, dalam unit figur pada ukuran label 100%: tinggi label (gaya tertinggi) ditambah celah ke topi. */
internal const val NAMETAG_RESERVE_UNITS = 3.0f

/** Tinggi huruf label pada ukuran 100%, dalam unit figur. */
private const val NAMETAG_FONT_UNITS = 1.35f

/** Celah antara dasar label dan puncak topi pada ukuran 100%, dalam unit figur. */
private const val NAMETAG_GAP_UNITS = 0.4f

/** Ukuran huruf acuan saat label disusun; hasilnya lalu diperbesar atau diperkecil ke ukuran akhir. */
private const val NAMETAG_BASE_SP = 14f

/**
 * Semua pilihan gaya label nama pemain. [scale] = pengali ukuran (1 = bawaan), [weight] 300 - 900, [shadow] 0 - 3,
 * [spacing] 0 - 2, [bgAlpha] = pengali kepekatan latar (1 = bawaan gaya). Nilai teks yang tidak dikenal dianggap bawaan.
 */
data class NametagStyle(
    val scale: Float = 1f,
    val font: String = "standar",
    val weight: Int = 500,
    val italic: Boolean = false,
    val shadow: Int = 0,
    val spacing: Int = 1,
    val color: String = "auto",
    val bg: String = "kaca",
    val bgAlpha: Float = 1f
)

/** Gaya label dari setelan pengguna; semua angka dibatasi ke rentangnya. */
fun nametagStyleOf(s: LauncherSettings): NametagStyle = NametagStyle(
    scale = s.homeNametagScalePercent.coerceIn(50, 200) / 100f,
    font = s.homeNametagFont,
    weight = s.homeNametagWeight.coerceIn(300, 900),
    italic = s.homeNametagItalic,
    shadow = s.homeNametagShadow.coerceIn(0, 3),
    spacing = s.homeNametagSpacing.coerceIn(0, 2),
    color = s.homeNametagColor,
    bg = s.homeNametagBg,
    bgAlpha = s.homeNametagBgAlphaPercent.coerceIn(0, 200) / 100f
)

// Pilihan untuk Pengaturan: (nilai tersimpan, nama di layar)
val NametagFontOptions = listOf(
    "standar" to "Standar",
    "ringkas" to "Ringkas",
    "serif" to "Serif",
    "mono" to "Mono",
    "tulisan" to "Tulisan tangan"
)
val NametagWeightOptions = listOf(
    300 to "Tipis",
    400 to "Normal",
    500 to "Sedang",
    700 to "Tebal",
    900 to "Sangat tebal"
)
val NametagShadowOptions = listOf(0 to "Mati", 1 to "Lembut", 2 to "Sedang", 3 to "Tegas")
val NametagSpacingOptions = listOf(0 to "Rapat", 1 to "Normal", 2 to "Renggang")
val NametagColorOptions = listOf(
    "auto" to "Otomatis",
    "putih" to "Putih",
    "aksen" to "Aksen",
    "emas" to "Emas",
    "langit" to "Langit",
    "mint" to "Mint",
    "mawar" to "Mawar",
    "hitam" to "Hitam"
)
val NametagBgOptions = listOf(
    "kaca" to "Kaca",
    "game" to "Game",
    "pil" to "Pil",
    "aksen" to "Aksen",
    "garis" to "Garis",
    "piksel" to "Piksel",
    "neon" to "Neon",
    "gradien" to "Gradien",
    "polos" to "Tanpa latar"
)

/**
 * Letak figur di kanvasnya: [hatTop] = sumbu y puncak topi, [unit] = piksel layar per piksel skin (sudah termasuk
 * skala figur). Dihitung dengan rumus yang sama dengan penggambar figurnya.
 */
internal class FigureAnchor(val hatTop: Float, val unit: Float)

/** Keluarga huruf "Ringkas" (sans-serif condensed bawaan Android). Ketebalan dan miring harus ikut dibuat di sini. */
private fun condensedFamily(weight: Int, italic: Boolean): FontFamily {
    val base = AndroidTypeface.create("sans-serif-condensed", AndroidTypeface.NORMAL)
    val typeface = if (Build.VERSION.SDK_INT >= 28) {
        AndroidTypeface.create(base, weight, italic)
    } else {
        val bold = weight >= 600
        AndroidTypeface.create(
            base,
            when {
                bold && italic -> AndroidTypeface.BOLD_ITALIC
                bold -> AndroidTypeface.BOLD
                italic -> AndroidTypeface.ITALIC
                else -> AndroidTypeface.NORMAL
            }
        )
    }
    return FontFamily(androidx.compose.ui.text.font.Typeface(typeface))
}

private fun fontFamilyOf(font: String, weight: Int, italic: Boolean): FontFamily = when (font) {
    "ringkas" -> condensedFamily(weight, italic)
    "serif" -> FontFamily.Serif
    "mono" -> FontFamily.Monospace
    "tulisan" -> FontFamily.Cursive
    else -> FontFamily.Default
}

private fun textColorOf(style: NametagStyle, accent: Color): Color = when (style.color) {
    "putih" -> Color.White
    "aksen" -> accent
    "emas" -> Color(0xFFFFC83D)
    "langit" -> Color(0xFF7DD3FC)
    "mint" -> Color(0xFF86EFAC)
    "mawar" -> Color(0xFFFDA4AF)
    "hitam" -> Color(0xFF111111)
    // Otomatis: putih, kecuali latar berisi penuh warna aksen (gaya Aksen) yang butuh huruf gelap bila aksennya terang
    else -> if (style.bg == "aksen" && accent.luminance() > 0.5f) Color(0xFF14110A) else Color.White
}

private fun shadowOf(level: Int, d: Float): Shadow? = when (level) {
    1 -> Shadow(Color.Black.copy(alpha = 0.55f), Offset(0f, 1.5f * d), 3f * d)
    2 -> Shadow(Color.Black.copy(alpha = 0.8f), Offset(1.5f * d, 1.5f * d), 4f * d)
    // Tegas: bayangan keras tanpa blur, seperti huruf di dalam game
    3 -> Shadow(Color.Black, Offset(2f * d, 2f * d), 0f)
    else -> null
}

/** Jarak dalam dp antara tepi label dan hurufnya, per gaya: (kiri-kanan, atas-bawah). */
private fun paddingOf(bg: String): Pair<Dp, Dp> = when (bg) {
    "pil" -> 13.dp to 3.dp
    "piksel" -> 10.dp to 4.dp
    "neon" -> 11.dp to 4.dp
    "garis" -> 8.dp to 3.dp
    "gradien" -> 11.dp to 3.dp
    "polos" -> 4.dp to 2.dp
    else -> 9.dp to 3.dp
}

/** Menggambar latar label sesuai gaya. Hanya bentuk sederhana (kotak, garis, gradasi), tanpa blur. */
private fun Modifier.nametagBackground(bg: String, accent: Color, alpha: Float, d: Float): Modifier = drawBehind {
    fun a(base: Float) = (base * alpha).coerceIn(0f, 1f)
    val w = size.width
    val h = size.height
    when (bg) {
        "game" -> drawRect(Color.Black.copy(alpha = a(0.40f)))
        "pil" -> {
            val r = CornerRadius(h / 2f)
            drawRoundRect(Color.Black.copy(alpha = a(0.45f)), cornerRadius = r)
            drawRoundRect(Color.White.copy(alpha = 0.16f), cornerRadius = r, style = Stroke(1f * d))
        }
        "aksen" -> drawRoundRect(accent.copy(alpha = a(0.95f)), cornerRadius = CornerRadius(5f * d))
        "garis" -> {
            drawRoundRect(Color.Black.copy(alpha = a(0.30f)), cornerRadius = CornerRadius(3f * d))
            val pad = 6f * d
            drawLine(
                color = accent,
                start = Offset(pad, h - 1.5f * d),
                end = Offset(w - pad, h - 1.5f * d),
                strokeWidth = 2.5f * d,
                cap = StrokeCap.Round
            )
        }
        "piksel" -> {
            // Bayangan keras bergeser ke kanan bawah, isian gelap, dan bingkai aksen tebal: gaya retro
            drawRect(Color.Black.copy(alpha = a(0.55f)), topLeft = Offset(3f * d, 3f * d), size = size)
            drawRect(Color.Black.copy(alpha = a(0.75f)))
            drawRect(
                accent,
                topLeft = Offset(1f * d, 1f * d),
                size = Size(w - 2f * d, h - 2f * d),
                style = Stroke(2f * d)
            )
        }
        "neon" -> {
            val r = CornerRadius(6f * d)
            drawRoundRect(Color.Black.copy(alpha = a(0.55f)), cornerRadius = r)
            // Pendar dari dua garis lebar yang makin pudar di luar bingkai (bukan blur)
            drawRoundRect(accent.copy(alpha = 0.10f), cornerRadius = r, style = Stroke(8f * d))
            drawRoundRect(accent.copy(alpha = 0.20f), cornerRadius = r, style = Stroke(5f * d))
            drawRoundRect(accent, cornerRadius = r, style = Stroke(1.5f * d))
        }
        "gradien" -> {
            drawRect(
                Brush.horizontalGradient(
                    listOf(Color.Black.copy(alpha = a(0.60f)), Color.Black.copy(alpha = 0f))
                )
            )
            drawRect(accent, size = Size(3f * d, h))
        }
        "polos" -> Unit
        // Kaca (bawaan): gelap transparan dengan garis tepi putih tipis
        else -> drawGlass(a(0.45f), d)
    }
}

private fun DrawScope.drawGlass(fillAlpha: Float, d: Float) {
    val r = CornerRadius(4f * d)
    drawRoundRect(Color.Black.copy(alpha = fillAlpha), cornerRadius = r)
    drawRoundRect(Color.White.copy(alpha = 0.14f), cornerRadius = r, style = Stroke(1f * d))
}

/**
 * Label nama pemain seperti di dalam game, dengan gaya huruf dan latar dari [style]. Nama pemain tampil apa adanya
 * (tidak diterjemahkan), satu baris, dan dipotong dengan "..." bila lebih lebar dari ruangnya. Disusun pada ukuran
 * acuan; [NametagAboveHead] yang menyesuaikan ukuran akhirnya.
 */
@Composable
fun PlayerNametag(name: String, style: NametagStyle = NametagStyle(), modifier: Modifier = Modifier) {
    val d = LocalDensity.current.density
    val accent = AmberUi.Accent
    val family = remember(style.font, style.weight, style.italic) { fontFamilyOf(style.font, style.weight, style.italic) }
    val (padH, padV) = paddingOf(style.bg)
    Text(
        text = name,
        color = textColorOf(style, accent),
        fontSize = NAMETAG_BASE_SP.sp,
        fontWeight = FontWeight(style.weight),
        fontStyle = if (style.italic) FontStyle.Italic else FontStyle.Normal,
        fontFamily = family,
        letterSpacing = when (style.spacing) {
            0 -> (-0.3).sp
            2 -> 1.5.sp
            else -> 0.2.sp
        },
        style = TextStyle(shadow = shadowOf(style.shadow, d)),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .nametagBackground(style.bg, accent, style.bgAlpha, d)
            .padding(horizontal = padH, vertical = padV)
    )
}

/**
 * Menaruh [PlayerNametag] rata tengah tepat di atas puncak kepala figur. [anchor] menerima lebar dan tinggi area
 * gambar figur (piksel, di luar [inset] atas dan bawah) dan mengembalikan [FigureAnchor]-nya. Ukuran akhir label =
 * ukuran huruf bawaan dikali [NametagStyle.scale]. Lapisan ini memenuhi ukuran induknya, tetapi tidak menangani
 * sentuhan dan hanya menaruh satu label, jadi geser dan ketuk pada figur di belakangnya tetap jalan.
 */
@Composable
internal fun NametagAboveHead(
    name: String,
    style: NametagStyle,
    inset: Dp,
    anchor: (width: Float, height: Float) -> FigureAnchor,
    modifier: Modifier = Modifier
) {
    Layout(
        content = { PlayerNametag(name, style) },
        modifier = modifier.fillMaxSize()
    ) { measurables, constraints ->
        val width = if (constraints.hasBoundedWidth) constraints.maxWidth else constraints.minWidth
        val height = if (constraints.hasBoundedHeight) constraints.maxHeight else constraints.minHeight
        val pad = inset.roundToPx()
        val fig = anchor(width.toFloat(), (height - 2 * pad).coerceAtLeast(0).toFloat())
        if (fig.unit <= 0f) return@Layout layout(width, height) {}
        val userScale = style.scale.coerceIn(0.25f, 4f)
        // Faktor dari ukuran acuan ke ukuran akhir: huruf = NAMETAG_FONT_UNITS unit figur dikali pengali pengguna
        val factor = (NAMETAG_FONT_UNITS * fig.unit * userScale / NAMETAG_BASE_SP.sp.toPx()).coerceIn(0.4f, 8f)
        // Lebar diukur pada ukuran acuan, jadi batasnya dibagi faktor supaya hasil akhirnya tetap muat di area
        val tag = measurables.first().measure(Constraints(maxWidth = (width / factor).toInt().coerceAtLeast(0)))
        val gap = NAMETAG_GAP_UNITS * fig.unit * userScale
        val x = (width - tag.width) / 2
        val y = (pad + fig.hatTop - gap - tag.height).roundToInt()
        layout(width, height) {
            // Diskalakan dari tengah dasar label, jadi dasarnya tetap menempel di atas topi
            tag.placeWithLayer(x, y) {
                scaleX = factor
                scaleY = factor
                transformOrigin = TransformOrigin(0.5f, 1f)
            }
        }
    }
}
