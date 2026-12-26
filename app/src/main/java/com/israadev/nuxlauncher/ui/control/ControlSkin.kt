package com.israadev.nuxlauncher.ui.control

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.DrawStyle
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.israadev.nuxlauncher.core.controls.ControlLook
import com.israadev.nuxlauncher.core.controls.models.ControlCorners
import com.israadev.nuxlauncher.core.controls.models.CustomControlButton
import com.israadev.nuxlauncher.core.controls.models.HiddenUi
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Tampilan semua tombol layar: kaca sangat tipis dengan garis halus, berubah kuning lembut saat
 * ditekan. Tombol sistem (menu, keyboard, sembunyikan GUI) tanpa garis sama sekali: hanya ikon di
 * atas bulatan gelap tipis. Dipakai bersama oleh game dan editor tata letak supaya yang terlihat
 * di editor sama persis dengan di dalam game.
 *
 * Semua digambar langsung di kanvas (tanpa lapisan transparansi per tombol, tanpa gambar atau
 * font tambahan) dan status tekan dibaca hanya saat menggambar, jadi menekan tombol tidak
 * menyusun ulang apa pun.
 */
object ControlSkin {
    val Ink = Color(0xFF111111)
    val Yellow = Color(0xFFFFD60A)
    val YellowSoft = Color(0xFFFFE566)
}

/**
 * Ringkasan satu tombol untuk digambar. [tint] = warna sendiri (ARGB, 0 = tampilan bawaan; tombol sistem selalu 0).
 * [fade] = 0..1, seberapa terlihat tombol di bawah kepekatan terendah lama ([ControlLook.fade]); 0 = tidak digambar
 * sama sekali. [guide] hanya dinyalakan editor: tombol yang pudar diberi garis putus-putus tipis supaya tetap bisa
 * ditemukan dan disentuh; di dalam game tidak pernah menyala. [cornerMask] = sudut yang dibulatkan (lihat
 * [ControlCorners]; bawaan semua). [textBox] = kotak teks: tulisannya selalu terlihat walau latarnya dipudarkan.
 */
@Immutable
class SkinSpec(
    val label: String,
    val icon: String,
    val primary: Boolean,
    val system: Boolean,
    val opacity: Float,
    val cornerDp: Float,
    val slash: Boolean = false,
    val tint: Int = 0,
    val fade: Float = 1f,
    val guide: Boolean = false,
    val cornerMask: Int = ControlCorners.ALL,
    val textBox: Boolean = false,
    // Khusus pil menu saat UI disembunyikan ([slash] menyala): lihat [HiddenUi] dan kolom hidden* di tombol.
    val hiddenLook: String = HiddenUi.GLASS,
    val hiddenTint: String = HiddenUi.WHITE,
    val hiddenOpacity: Float = HiddenUi.DEFAULT_OPACITY,
    val hiddenGear: Boolean = true,
    val hiddenSlash: Boolean = true
)

/** Nama "ikon" khusus untuk pil menu (gerigi + mata); digambar oleh [drawControlPill], bukan [drawControlIcon]. */
const val PILL_ICON = "pill"

/**
 * Tombol sistem "MENU" (nama lama "CLOSE") ditampilkan sebagai satu pil: gerigi di kiri membuka menu, mata di kanan
 * menyembunyikan atau memunculkan lagi UI. Tombol sistem "HIDE_GUI" lama tidak digambar lagi di game Java dan
 * Starling selama ada pil ini (fungsinya sudah ada di pil), tapi tetap disimpan di tata letak untuk mesin lain.
 */
fun CustomControlButton.isMenuPill(): Boolean =
    isSystem && (systemAction == "MENU" || systemAction == "CLOSE")

/** Tombol sistem "HIDE_GUI" (mata sendiri). */
fun CustomControlButton.isHideGuiButton(): Boolean = isSystem && systemAction == "HIDE_GUI"

/**
 * Lebar tombol yang digambar dan disentuh (dp). Pil menu minimal dua kali tingginya (dua bulatan berdampingan),
 * berapa pun lebar yang tersimpan di tata letak lama; tombol lain memakai lebarnya sendiri.
 */
fun CustomControlButton.shownWidthDp(): Int =
    if (isMenuPill()) maxOf(widthDp, heightDp * 2) else widthDp

fun skinSpecFor(
    b: CustomControlButton,
    iconOverride: String? = null,
    slash: Boolean = false,
    guide: Boolean = false
): SkinSpec {
    val icon = iconOverride ?: when {
        // Tombol menu = pil dua bagian: gerigi (buka menu) di kiri, mata (sembunyikan UI) di kanan.
        b.isMenuPill() -> PILL_ICON
        // Nama ikon yang tidak dikenal (mis. dari layout orang lain) jatuh ke nama tombol, bukan kosong.
        b.icon in ControlLook.ICONS_ALL -> b.icon
        b.isSystem -> when (b.systemAction) {
            "KEYBOARD" -> "keyboard"
            "HIDE_GUI" -> "eye"
            // "CLOSE" adalah nama lama tombol keluar; sekarang tombol ini hanya membuka menu.
            "CLOSE", "MENU" -> "gear"
            else -> ""
        }
        else -> ""
    }
    return SkinSpec(
        label = b.name,
        icon = icon,
        primary = !b.isSystem && b.heightDp >= 56,
        system = b.isSystem,
        opacity = b.opacity.coerceIn(0.1f, 1f),
        cornerDp = b.cornerRadiusDp.toFloat(),
        slash = slash,
        // Tombol sistem (menu, FPS, keyboard) tidak ikut warna dan pudar: harus selalu terlihat.
        tint = if (b.isSystem) 0 else ControlLook.normalizeColor(b.color),
        fade = ControlLook.fade(b.opacity, b.isSystem),
        guide = guide && !b.isSystem,
        cornerMask = if (b.isSystem) ControlCorners.ALL else ControlCorners.clean(b.cornerMask),
        textBox = b.isLabel && !b.isSystem,
        hiddenLook = if (HiddenUi.isValidLook(b.hiddenLook)) b.hiddenLook else HiddenUi.GLASS,
        hiddenTint = if (HiddenUi.isValidTint(b.hiddenTint)) b.hiddenTint else HiddenUi.WHITE,
        hiddenOpacity = b.hiddenOpacity.coerceIn(HiddenUi.MIN_OPACITY, 1f),
        hiddenGear = b.hiddenGear,
        hiddenSlash = b.hiddenSlash
    )
}

private fun Color.faded(f: Float): Color = if (f >= 1f) this else copy(alpha = alpha * f)

/** Warna ikon/nama saat tombol ditekan: gelap di atas isian terang (kuning bawaan, warna sendiri yang terang), putih di atas yang gelap. */
private fun SkinSpec.pressedGlyph(): Color =
    if (tint != 0 && !ControlLook.isLight(tint)) Color.White else ControlSkin.Ink

/** Warna ikon/nama saat diam; di atas isian berwarna dibuat sedikit lebih tegas supaya tetap terbaca. */
private fun SkinSpec.idleGlyph(): Color =
    if (textBox) Color.White.copy(alpha = 0.92f)
    else Color.White.copy(alpha = if (tint != 0) 0.60f + 0.35f * opacity else 0.45f + 0.40f * opacity)

/**
 * Warna ikon setelah dipudarkan. Di editor ([SkinSpec.guide]) ikon tombol yang sangat pudar tetap sedikit tampak, supaya
 * tahu tombol mana itu; di game ikon ikut hilang bersama tombolnya.
 */
private fun SkinSpec.shownGlyph(c: Color): Color {
    if (system || textBox || fade >= 1f) return c
    val hint = if (guide) 0.40f * (1f - fade) else 0f
    return c.copy(alpha = max(c.alpha * fade, hint))
}

// Huruf bobot sedang dengan jarak antarhuruf sedikit renggang: lebih tenang daripada huruf tebal.
private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    textAlign = Paint.Align.CENTER
    letterSpacing = 0.06f
}

/** Tombol biasa: isian kaca, garis putih; ditekan atau aktif = kuning penuh. */
fun DrawScope.drawControlButton(
    spec: SkinSpec,
    pressed: Boolean,
    selected: Boolean = false,
    pressedSide: Int = 0,
    fadeMul: Float = 1f
) {
    if (spec.icon == PILL_ICON) {
        drawControlPill(spec, pressedSide, selected, fadeMul)
        return
    }
    drawButtonBase(spec, pressed, selected)

    val w = size.width
    val h = size.height
    val k = spec.opacity
    val glyph = spec.shownGlyph(
        when {
            spec.system -> if (pressed) ControlSkin.Yellow else Color.White.copy(alpha = 0.58f + 0.32f * k)
            pressed -> spec.pressedGlyph()
            else -> spec.idleGlyph()
        }
    )
    if (glyph.alpha <= 0f) return
    if (spec.icon.isNotEmpty()) {
        val s = min(w, h) * (if (spec.primary) 0.52f else if (spec.system) 0.56f else 0.58f)
        drawControlIcon(spec.icon, w / 2f, h / 2f, s, glyph, spec.slash)
    } else {
        drawControlLabel(spec.label, w / 2f, h / 2f, w * 0.86f, h, glyph)
    }
}

/**
 * Pil menu: kapsul kaca gelap tipis berisi dua ikon yang dipisah garis halus. Kiri = gerigi (buka menu), kanan = mata
 * (sembunyikan atau munculkan UI). [pressedSide]: 0 = tidak ada, 1 = gerigi, 2 = mata; bagian yang ditekan jadi kuning.
 * Saat UI disembunyikan ([SkinSpec.slash]) tampilannya mengikuti pilihan pemain di editor kontrol ([HiddenUi]): kapsul
 * kaca redup, ikon saja, atau tidak digambar; ikon putih (atau abu/kuning), gerigi boleh disembunyikan, dan mata boleh
 * dicoret. Bawaannya putih polos tanpa kuning supaya layar tetap bersih (mis. saat siaran) tapi pil tetap bisa disentuh.
 * [fadeMul] = pengali kepekatan tambahan (0..1) untuk pudar sendiri. Satu gambar kanvas, tanpa lapisan tambahan.
 */
fun DrawScope.drawControlPill(spec: SkinSpec, pressedSide: Int, selected: Boolean = false, fadeMul: Float = 1f) {
    val w = size.width
    val h = size.height
    val k = spec.opacity
    val hidden = spec.slash
    val look = if (hidden) spec.hiddenLook else HiddenUi.GLASS
    // Kepekatan seluruh pil: saat UI disembunyikan memakai pilihan pemain, selain itu penuh.
    val dim = (if (hidden) spec.hiddenOpacity else 1f) * fadeMul.coerceIn(0f, 1f)
    val showGear = !hidden || spec.hiddenGear
    val radius = min(spec.cornerDp.dp.toPx(), min(w, h) / 2f)
    val corner = CornerRadius(radius)

    if (look != HiddenUi.INVISIBLE) {
        // Kapsul: seluruh pil, atau hanya separuh kanan (mata) bila gerigi disembunyikan.
        val left = if (showGear) 0f else w / 2f
        val bodyW = w - left
        val bodyRadius = min(radius, min(bodyW, h) / 2f)
        val bodyCorner = CornerRadius(bodyRadius)
        if (look == HiddenUi.GLASS) {
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.30f * (0.4f + 0.6f * k) * dim),
                topLeft = Offset(left, 0f),
                size = Size(bodyW, h),
                cornerRadius = bodyCorner
            )
            val sw = 1f.dp.toPx()
            drawRoundRect(
                color = Color.White.copy(alpha = 0.14f * dim),
                topLeft = Offset(left + sw / 2f, sw / 2f),
                size = Size(bodyW - sw, h - sw),
                cornerRadius = CornerRadius(max(bodyRadius - sw / 2f, 0f)),
                style = Stroke(width = sw)
            )
        }

        // Bagian yang ditekan: isian seluas separuh pil, dipotong mengikuti lengkung kapsul. Kuning saat UI tampil;
        // saat disembunyikan putih tipis (kecuali pemain memilih ikon kuning).
        val pressFill = if (hidden && spec.hiddenTint != HiddenUi.YELLOW) Color.White.copy(alpha = 0.18f)
        else ControlSkin.Yellow.copy(alpha = 0.26f)
        if (pressedSide == 2 || (pressedSide == 1 && showGear)) {
            if (look == HiddenUi.PLAIN) {
                drawCircle(
                    color = pressFill,
                    radius = min(w / 2f, h) / 2f,
                    center = Offset(if (pressedSide == 1) w * 0.25f else w * 0.75f, h / 2f)
                )
            } else if (!showGear) {
                drawRoundRect(color = pressFill, topLeft = Offset(left, 0f), size = Size(bodyW, h), cornerRadius = bodyCorner)
            } else if (pressedSide == 1) {
                clipRect(left = 0f, top = 0f, right = w / 2f, bottom = h) {
                    drawRoundRect(color = pressFill, cornerRadius = corner)
                }
            } else {
                clipRect(left = w / 2f, top = 0f, right = w, bottom = h) {
                    drawRoundRect(color = pressFill, cornerRadius = corner)
                }
            }
        }

        // Garis pemisah tipis di tengah (hanya kapsul dua bagian).
        if (look == HiddenUi.GLASS && showGear) {
            drawLine(
                color = Color.White.copy(alpha = 0.16f * dim),
                start = Offset(w / 2f, h * 0.28f),
                end = Offset(w / 2f, h * 0.72f),
                strokeWidth = 1f.dp.toPx()
            )
        }

        val base = when {
            !hidden -> Color.White
            spec.hiddenTint == HiddenUi.GREY -> Color(0xFFBDBDBD)
            spec.hiddenTint == HiddenUi.YELLOW -> ControlSkin.YellowSoft
            else -> Color.White
        }
        // Tanpa kapsul, ikon diberi bayangan tipis supaya tetap terbaca di atas dunia game yang terang.
        val shadow = look == HiddenUi.PLAIN
        val rest = if (hidden) base.copy(alpha = base.alpha * dim) else base.copy(alpha = (0.58f + 0.32f * k) * dim)
        val pressedColor = if (hidden && spec.hiddenTint != HiddenUi.YELLOW) Color.White.copy(alpha = 0.95f * fadeMul.coerceIn(0f, 1f))
        else ControlSkin.Yellow
        val s = min(w / 2f, h) * 0.56f
        val shift = 0.8f.dp.toPx()
        fun icon(name: String, cx: Float, color: Color, slash: Boolean) {
            if (shadow) drawControlIcon(name, cx + shift, h / 2f + shift, s, Color.Black.copy(alpha = 0.35f * dim), slash)
            drawControlIcon(name, cx, h / 2f, s, color, slash)
        }
        if (showGear) icon("gear", w * 0.25f, if (pressedSide == 1) pressedColor else rest, false)
        icon("eye", w * 0.75f, if (pressedSide == 2) pressedColor else rest, hidden && spec.hiddenSlash)
    }

    if (selected) {
        val ow = 1.6f.dp.toPx()
        drawRoundRect(
            color = ControlSkin.Yellow,
            topLeft = Offset(ow / 2f, ow / 2f),
            size = Size(w - ow, h - ow),
            cornerRadius = CornerRadius(max(radius - ow / 2f, 0f)),
            style = Stroke(width = ow)
        )
    }
}

/** Widget gulir hotbar: dua panah dan nama kecil di tengah. */
fun DrawScope.drawControlScroll(spec: SkinSpec, pressed: Boolean, selected: Boolean = false) {
    drawButtonBase(spec, pressed, selected)

    val w = size.width
    val h = size.height
    val glyph = spec.shownGlyph(if (pressed) spec.pressedGlyph() else spec.idleGlyph())
    if (glyph.alpha <= 0f) return
    val s = min(w * 0.56f, h * 0.24f)
    drawControlIcon("chev_up", w / 2f, h * 0.22f, s, glyph)
    drawControlIcon("chev_down", w / 2f, h * 0.78f, s, glyph)
    if (spec.label.isNotEmpty()) {
        drawControlLabel(spec.label.take(6), w / 2f, h / 2f, w * 0.80f, h * 0.5f, glyph.copy(alpha = glyph.alpha * 0.75f))
    }
}

private fun DrawScope.drawButtonBase(spec: SkinSpec, pressed: Boolean, selected: Boolean) {
    val w = size.width
    val h = size.height
    val k = spec.opacity
    val radius = min(spec.cornerDp.dp.toPx(), min(w, h) / 2f)

    if (spec.system) {
        // Tombol sistem: bulatan gelap tipis tanpa garis; saat ditekan atau aktif jadi tint kuning.
        val ghost = when {
            pressed -> ControlSkin.Yellow.copy(alpha = 0.26f)
            selected -> ControlSkin.Yellow.copy(alpha = 0.16f)
            else -> Color.Black.copy(alpha = 0.20f * (0.4f + 0.6f * k))
        }
        drawRoundRect(color = ghost, cornerRadius = CornerRadius(radius))
        if (selected) {
            val ow = 1.6f.dp.toPx()
            drawRoundRect(
                color = ControlSkin.Yellow,
                topLeft = Offset(ow / 2f, ow / 2f),
                size = Size(w - ow, h - ow),
                cornerRadius = CornerRadius(max(radius - ow / 2f, 0f)),
                style = Stroke(width = ow)
            )
        }
        return
    }

    // Tombol yang dipudarkan sampai 0% tidak digambar sama sekali (juga saat ditekan); tetap bisa disentuh.
    // Tanda pilihan editor tidak ikut pudar, supaya tombol yang sedang diatur selalu terlihat.
    val f = spec.fade
    if (f <= 0f && !selected) {
        if (spec.guide) drawGuideOutline(radius, 0.55f)
        return
    }
    val tinted = spec.tint != 0
    val tone = Color(spec.tint)
    val fill = when {
        pressed -> (if (tinted) tone.copy(alpha = 0.50f + 0.35f * k) else ControlSkin.Yellow.copy(alpha = 0.34f + 0.30f * k)).faded(f)
        selected && !tinted -> ControlSkin.Yellow.copy(alpha = 0.18f)
        tinted -> tone.copy(alpha = (if (spec.primary) 0.44f else 0.36f) * (0.4f + 0.6f * k)).faded(f)
        else -> Color.Black.copy(alpha = (if (spec.primary) 0.30f else 0.22f) * (0.4f + 0.6f * k)).faded(f)
    }
    val edge = when {
        pressed -> (
            if (tinted) Color(ControlLook.lighten(spec.tint, 0.55f)).copy(alpha = 0.90f) else ControlSkin.YellowSoft.copy(alpha = 0.85f)
            ).faded(f)
        selected -> ControlSkin.Yellow
        tinted -> tone.copy(alpha = 0.60f + 0.30f * k).faded(f)
        else -> Color.White.copy(alpha = (if (spec.primary) 0.22f else 0.16f) + 0.14f * k).faded(f)
    }
    val sw = (if (selected) 2.2f else if (spec.primary) 1.3f else 1.2f).dp.toPx()

    if (spec.cornerMask == ControlCorners.ALL) {
        drawRoundRect(color = fill, cornerRadius = CornerRadius(radius))
        drawRoundRect(
            color = edge,
            topLeft = Offset(sw / 2f, sw / 2f),
            size = Size(w - sw, h - sw),
            cornerRadius = CornerRadius(max(radius - sw / 2f, 0f)),
            style = Stroke(width = sw)
        )
    } else {
        // Hanya sebagian sudut yang bulat (mis. tombol di tepi layar dari layout Zalith 2).
        drawMaskedRect(fill, radius, spec.cornerMask, 0f, Fill)
        drawMaskedRect(edge, radius, spec.cornerMask, sw / 2f, Stroke(width = sw))
    }
    if (spec.guide && !selected && f < 1f) drawGuideOutline(radius, 0.55f * (1f - f))
}

/** Persegi dengan hanya sudut yang ada di [mask] yang dibulatkan, dimasukkan [inset] dari tepi (untuk garis tepi). */
private fun DrawScope.drawMaskedRect(color: Color, radius: Float, mask: Int, inset: Float, style: DrawStyle) {
    val r = max(radius - inset, 0f)
    fun corner(bit: Int) = if (mask and bit != 0) CornerRadius(r) else CornerRadius.Zero
    val path = Path().apply {
        addRoundRect(
            RoundRect(
                left = inset, top = inset, right = size.width - inset, bottom = size.height - inset,
                topLeftCornerRadius = corner(ControlCorners.TOP_LEFT),
                topRightCornerRadius = corner(ControlCorners.TOP_RIGHT),
                bottomRightCornerRadius = corner(ControlCorners.BOTTOM_RIGHT),
                bottomLeftCornerRadius = corner(ControlCorners.BOTTOM_LEFT)
            )
        )
    }
    drawPath(path, color, style = style)
}

/** Garis putus-putus tipis di tepi tombol yang pudar (hanya di editor, lihat [SkinSpec.guide]). */
private fun DrawScope.drawGuideOutline(radius: Float, alpha: Float) {
    val sw = 1.2f.dp.toPx()
    drawRoundRect(
        color = Color.White.copy(alpha = alpha),
        topLeft = Offset(sw / 2f, sw / 2f),
        size = Size(size.width - sw, size.height - sw),
        cornerRadius = CornerRadius(max(radius - sw / 2f, 0f)),
        style = Stroke(width = sw, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())))
    )
}

private fun DrawScope.drawControlLabel(
    text: String,
    cx: Float,
    cy: Float,
    maxW: Float,
    maxH: Float,
    color: Color
) {
    val shown = text.take(9)
    val len = max(shown.length, 1)
    val size = min(maxH * 0.36f, maxW / (len * 0.74f)).coerceIn(8.dp.toPx(), 13.dp.toPx())
    labelPaint.textSize = size
    labelPaint.color = color.toArgb()
    val fm = labelPaint.fontMetrics
    val baseline = cy - (fm.ascent + fm.descent) / 2f
    drawIntoCanvas { it.nativeCanvas.drawText(shown, cx, baseline, labelPaint) }
}

/**
 * Ikon garis sederhana dalam kotak [s] berpusat di ([cx], [cy]). Nama: jump, sneak, attack, use,
 * inventory, chat, pause, keyboard, eye, close, gear, sliders, terminal, power, coffee, external,
 * trash, warning, download, copy, share, record, stop, chev_up, chev_down, chev_left, chev_right,
 * plus, minus, star, heart, home, bolt, target. Daftar yang sama ada di [ControlLook.ICONS_ALL].
 */
fun DrawScope.drawControlIcon(name: String, cx: Float, cy: Float, s: Float, color: Color, slash: Boolean = false) {
    val x0 = cx - s / 2f
    val y0 = cy - s / 2f
    val sw = s * 0.078f
    val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)

    fun p(u: Float, v: Float) = Offset(x0 + u * s, y0 + v * s)
    fun line(a: Offset, b: Offset, width: Float = sw) =
        drawLine(color, a, b, strokeWidth = width, cap = StrokeCap.Round)
    // Titik diberikan sebagai pasangan u, v (0..1) dalam FloatArray; Offset tidak boleh jadi vararg.
    fun poly(closed: Boolean, uv: FloatArray) {
        val path = Path()
        path.moveTo(x0 + uv[0] * s, y0 + uv[1] * s)
        for (i in 1 until uv.size / 2) path.lineTo(x0 + uv[2 * i] * s, y0 + uv[2 * i + 1] * s)
        if (closed) path.close()
        drawPath(path, color, style = stroke)
    }

    when (name) {
        "jump" -> {
            line(p(0.5f, 0.82f), p(0.5f, 0.26f))
            poly(false, floatArrayOf(0.26f, 0.50f, 0.5f, 0.26f, 0.74f, 0.50f))
        }
        "sneak" -> {
            line(p(0.5f, 0.18f), p(0.5f, 0.74f))
            poly(false, floatArrayOf(0.26f, 0.50f, 0.5f, 0.74f, 0.74f, 0.50f))
        }
        "attack" -> {
            line(p(0.30f, 0.70f), p(0.80f, 0.20f), sw * 1.35f)
            line(p(0.26f, 0.54f), p(0.46f, 0.74f))
            line(p(0.30f, 0.70f), p(0.20f, 0.80f))
        }
        "use" -> {
            poly(
                true,
                floatArrayOf(0.50f, 0.20f, 0.76f, 0.35f, 0.76f, 0.65f, 0.50f, 0.80f, 0.24f, 0.65f, 0.24f, 0.35f))
            poly(false, floatArrayOf(0.24f, 0.35f, 0.50f, 0.50f, 0.76f, 0.35f))
            line(p(0.50f, 0.50f), p(0.50f, 0.80f))
        }
        "inventory" -> {
            val q = Size(0.24f * s, 0.24f * s)
            val cr = CornerRadius(0.05f * s)
            drawRoundRect(color, p(0.22f, 0.22f), q, cr, stroke)
            drawRoundRect(color, p(0.54f, 0.22f), q, cr, stroke)
            drawRoundRect(color, p(0.22f, 0.54f), q, cr, stroke)
            drawRoundRect(color, p(0.54f, 0.54f), q, cr, stroke)
        }
        "chat" -> {
            drawRoundRect(color, p(0.18f, 0.22f), Size(0.64f * s, 0.42f * s), CornerRadius(0.09f * s), stroke)
            poly(false, floatArrayOf(0.34f, 0.64f, 0.32f, 0.80f, 0.52f, 0.64f))
        }
        "pause" -> {
            val bar = Size(0.14f * s, 0.52f * s)
            val cr = CornerRadius(0.04f * s)
            drawRoundRect(color, p(0.30f, 0.24f), bar, cr)
            drawRoundRect(color, p(0.56f, 0.24f), bar, cr)
        }
        "keyboard" -> {
            drawRoundRect(color, p(0.14f, 0.30f), Size(0.72f * s, 0.40f * s), CornerRadius(0.07f * s), stroke)
            for (u in floatArrayOf(0.28f, 0.41f, 0.54f, 0.67f)) {
                drawCircle(color, 0.032f * s, p(u, 0.43f))
            }
            line(p(0.32f, 0.58f), p(0.68f, 0.58f))
        }
        "eye" -> {
            drawOval(color, p(0.12f, 0.32f), Size(0.76f * s, 0.36f * s), style = stroke)
            drawCircle(color, 0.10f * s, p(0.5f, 0.5f))
            if (slash) line(p(0.22f, 0.80f), p(0.78f, 0.20f))
        }
        "close" -> {
            line(p(0.28f, 0.28f), p(0.72f, 0.72f))
            line(p(0.72f, 0.28f), p(0.28f, 0.72f))
        }
        "gear" -> {
            // Cincin, lubang tengah, dan delapan gigi pendek di sekelilingnya.
            val c = p(0.5f, 0.5f)
            drawCircle(color, 0.23f * s, c, style = stroke)
            drawCircle(color, 0.08f * s, c, style = stroke)
            for (i in 0 until 8) {
                val a = i * (Math.PI / 4.0)
                val ca = cos(a).toFloat()
                val sa = sin(a).toFloat()
                line(
                    Offset(c.x + ca * 0.32f * s, c.y + sa * 0.32f * s),
                    Offset(c.x + ca * 0.42f * s, c.y + sa * 0.42f * s),
                    sw * 1.7f
                )
            }
        }
        "sliders" -> {
            line(p(0.18f, 0.28f), p(0.82f, 0.28f))
            line(p(0.18f, 0.50f), p(0.82f, 0.50f))
            line(p(0.18f, 0.72f), p(0.82f, 0.72f))
            drawCircle(color, 0.08f * s, p(0.36f, 0.28f))
            drawCircle(color, 0.08f * s, p(0.64f, 0.50f))
            drawCircle(color, 0.08f * s, p(0.44f, 0.72f))
        }
        "terminal" -> {
            poly(false, floatArrayOf(0.26f, 0.34f, 0.44f, 0.50f, 0.26f, 0.66f))
            line(p(0.52f, 0.68f), p(0.76f, 0.68f))
        }
        "power" -> {
            drawArc(color, -60f, 300f, false, p(0.22f, 0.26f), Size(0.56f * s, 0.56f * s), style = stroke)
            line(p(0.5f, 0.14f), p(0.5f, 0.46f))
        }
        "coffee" -> {
            // Cangkir (badan bersudut miring di bawah), pegangan, alas, dan dua uap.
            poly(
                true,
                floatArrayOf(0.20f, 0.44f, 0.66f, 0.44f, 0.66f, 0.62f, 0.56f, 0.76f, 0.30f, 0.76f, 0.20f, 0.62f))
            drawArc(color, -90f, 180f, false, p(0.50f, 0.48f), Size(0.30f * s, 0.20f * s), style = stroke)
            line(p(0.14f, 0.86f), p(0.72f, 0.86f))
            line(p(0.34f, 0.18f), p(0.34f, 0.32f))
            line(p(0.52f, 0.18f), p(0.52f, 0.32f))
        }
        "external" -> {
            // Kotak terbuka di kanan-atas dengan panah keluar.
            poly(false, floatArrayOf(0.44f, 0.24f, 0.22f, 0.24f, 0.22f, 0.78f, 0.76f, 0.78f, 0.76f, 0.56f))
            line(p(0.50f, 0.50f), p(0.80f, 0.20f))
            poly(false, floatArrayOf(0.58f, 0.20f, 0.80f, 0.20f, 0.80f, 0.42f))
        }
        "trash" -> {
            line(p(0.20f, 0.30f), p(0.80f, 0.30f))
            poly(false, floatArrayOf(0.40f, 0.30f, 0.40f, 0.20f, 0.60f, 0.20f, 0.60f, 0.30f))
            poly(false, floatArrayOf(0.28f, 0.30f, 0.32f, 0.80f, 0.68f, 0.80f, 0.72f, 0.30f))
            line(p(0.43f, 0.46f), p(0.43f, 0.66f))
            line(p(0.57f, 0.46f), p(0.57f, 0.66f))
        }
        "warning" -> {
            poly(true, floatArrayOf(0.50f, 0.20f, 0.82f, 0.76f, 0.18f, 0.76f))
            line(p(0.50f, 0.42f), p(0.50f, 0.58f))
            drawCircle(color, 0.035f * s, p(0.50f, 0.67f))
        }
        "download" -> {
            line(p(0.50f, 0.20f), p(0.50f, 0.60f))
            poly(false, floatArrayOf(0.32f, 0.44f, 0.50f, 0.62f, 0.68f, 0.44f))
            poly(false, floatArrayOf(0.24f, 0.72f, 0.24f, 0.82f, 0.76f, 0.82f, 0.76f, 0.72f))
        }
        "copy" -> {
            // Dua lembar bertumpuk: lembar depan utuh, lembar belakang hanya sisi yang tidak tertutup.
            drawRoundRect(color, p(0.38f, 0.34f), Size(0.42f * s, 0.46f * s), CornerRadius(0.06f * s), stroke)
            poly(false, floatArrayOf(0.38f, 0.66f, 0.20f, 0.66f, 0.20f, 0.20f, 0.62f, 0.20f, 0.62f, 0.34f))
        }
        "share" -> {
            // Tiga titik terhubung: satu di kiri, dua di kanan.
            line(p(0.28f, 0.50f), p(0.70f, 0.26f))
            line(p(0.28f, 0.50f), p(0.70f, 0.74f))
            drawCircle(color, 0.09f * s, p(0.28f, 0.50f))
            drawCircle(color, 0.09f * s, p(0.70f, 0.26f))
            drawCircle(color, 0.09f * s, p(0.70f, 0.74f))
        }
        "record" -> {
            // Cincin dengan titik penuh di tengah.
            drawCircle(color, 0.32f * s, p(0.5f, 0.5f), style = stroke)
            drawCircle(color, 0.15f * s, p(0.5f, 0.5f))
        }
        "stop" -> drawRoundRect(color, p(0.28f, 0.28f), Size(0.44f * s, 0.44f * s), CornerRadius(0.07f * s))
        "chev_right" -> poly(false, floatArrayOf(0.38f, 0.22f, 0.66f, 0.50f, 0.38f, 0.78f))
        "chev_left" -> poly(false, floatArrayOf(0.62f, 0.22f, 0.34f, 0.50f, 0.62f, 0.78f))
        "chev_up" -> poly(false, floatArrayOf(0.22f, 0.62f, 0.5f, 0.34f, 0.78f, 0.62f))
        "chev_down" -> poly(false, floatArrayOf(0.22f, 0.38f, 0.5f, 0.66f, 0.78f, 0.38f))
        "plus" -> {
            line(p(0.5f, 0.24f), p(0.5f, 0.76f))
            line(p(0.24f, 0.5f), p(0.76f, 0.5f))
        }
        "minus" -> line(p(0.24f, 0.5f), p(0.76f, 0.5f))
        "star" -> {
            // Bintang lima sudut: sepuluh titik bergantian di lingkar luar dan dalam, mulai dari ujung atas.
            val pts = FloatArray(20)
            for (i in 0 until 10) {
                val a = -Math.PI / 2.0 + i * (Math.PI / 5.0)
                val r = if (i % 2 == 0) 0.36f else 0.15f
                pts[2 * i] = 0.5f + cos(a).toFloat() * r
                pts[2 * i + 1] = 0.54f + sin(a).toFloat() * r
            }
            poly(true, pts)
        }
        "heart" -> {
            val path = Path()
            path.moveTo(x0 + 0.50f * s, y0 + 0.82f * s)
            path.cubicTo(x0 + 0.12f * s, y0 + 0.58f * s, x0 + 0.14f * s, y0 + 0.24f * s, x0 + 0.33f * s, y0 + 0.24f * s)
            path.cubicTo(x0 + 0.43f * s, y0 + 0.24f * s, x0 + 0.49f * s, y0 + 0.31f * s, x0 + 0.50f * s, y0 + 0.38f * s)
            path.cubicTo(x0 + 0.51f * s, y0 + 0.31f * s, x0 + 0.57f * s, y0 + 0.24f * s, x0 + 0.67f * s, y0 + 0.24f * s)
            path.cubicTo(x0 + 0.86f * s, y0 + 0.24f * s, x0 + 0.88f * s, y0 + 0.58f * s, x0 + 0.50f * s, y0 + 0.82f * s)
            path.close()
            drawPath(path, color, style = stroke)
        }
        "home" -> {
            poly(false, floatArrayOf(0.16f, 0.50f, 0.50f, 0.22f, 0.84f, 0.50f))
            poly(false, floatArrayOf(0.27f, 0.44f, 0.27f, 0.78f, 0.73f, 0.78f, 0.73f, 0.44f))
            poly(false, floatArrayOf(0.43f, 0.78f, 0.43f, 0.60f, 0.57f, 0.60f, 0.57f, 0.78f))
        }
        "bolt" -> poly(true, floatArrayOf(0.56f, 0.16f, 0.30f, 0.54f, 0.48f, 0.54f, 0.42f, 0.84f, 0.70f, 0.44f, 0.52f, 0.44f))
        "target" -> {
            // Bidik: cincin, titik tengah, dan empat garis pendek yang menembus cincin.
            drawCircle(color, 0.24f * s, p(0.5f, 0.5f), style = stroke)
            drawCircle(color, 0.04f * s, p(0.5f, 0.5f))
            line(p(0.5f, 0.12f), p(0.5f, 0.30f))
            line(p(0.5f, 0.70f), p(0.5f, 0.88f))
            line(p(0.12f, 0.5f), p(0.30f, 0.5f))
            line(p(0.70f, 0.5f), p(0.88f, 0.5f))
        }
    }
}

/**
 * Joystick: alas kaca bulat, empat tanda arah, dan kenop. Saat disentuh kenop jadi kuning; saat
 * kunci lari aktif (didorong sampai tepi) cincin luar kuning dan kenop berisi dua panah naik.
 * [tint] = warna sendiri (ARGB, 0 = bawaan). Kepekatan di bawah batas lama memudarkan seluruh joystick sampai tidak
 * digambar sama sekali di 0% ([ControlLook.fade]); [guide] (hanya editor) memberi garis putus-putus pada yang pudar.
 */
fun DrawScope.drawControlJoystick(
    opacity: Float,
    knob: Offset,
    touching: Boolean,
    sprint: Boolean,
    selected: Boolean = false,
    tint: Int = 0,
    guide: Boolean = false
) {
    val f = ControlLook.fade(opacity)
    val c = Offset(size.width / 2f, size.height / 2f)
    val r = min(size.width, size.height) / 2f
    if (f <= 0f && !selected) {
        if (guide) drawJoystickGuide(c, r, 0.55f)
        return
    }
    val k = opacity.coerceIn(0.1f, 1f)
    val sw = (if (sprint || selected) 2.2f else 1.2f).dp.toPx()
    val tinted = tint != 0
    val tone = Color(tint)
    val light = if (tinted) Color(ControlLook.lighten(tint, 0.55f)) else ControlSkin.YellowSoft
    // Isian kenop yang ditekan: kuning bawaan, atau warna sendiri yang sedikit dicerahkan.
    val knobHot = if (tinted) ControlLook.lighten(tint, 0.20f) else 0xFFFFD60A.toInt()

    drawCircle(
        color = (if (tinted) tone.copy(alpha = 0.30f * (0.4f + 0.6f * k)) else Color.Black.copy(alpha = 0.20f * (0.4f + 0.6f * k))).faded(f),
        radius = r,
        center = c
    )
    drawCircle(
        color = when {
            selected -> ControlSkin.Yellow
            sprint -> ControlSkin.Yellow.faded(f)
            touching -> (if (tinted) light.copy(alpha = 0.70f) else Color.White.copy(alpha = 0.34f)).faded(f)
            tinted -> tone.copy(alpha = 0.60f + 0.30f * k).faded(f)
            else -> Color.White.copy(alpha = 0.16f + 0.12f * k).faded(f)
        },
        radius = r - sw / 2f,
        center = c,
        style = Stroke(width = sw)
    )

    // Empat tanda arah kecil di dekat tepi
    val tick = (
        if (tinted) light.copy(alpha = 0.45f + 0.35f * k) else Color.White.copy(alpha = 0.16f + 0.22f * k)
        ).faded(f)
    val tr = r * 0.80f
    val ts = r * 0.07f
    val tw = 1.3f.dp.toPx()
    fun chevron(dx: Float, dy: Float) {
        val m = Offset(c.x + dx * tr, c.y + dy * tr)
        val px = -dy
        val py = dx
        val a = Offset(m.x - dx * ts + px * ts * 1.3f, m.y - dy * ts + py * ts * 1.3f)
        val b = Offset(m.x - dx * ts - px * ts * 1.3f, m.y - dy * ts - py * ts * 1.3f)
        drawLine(tick, a, m, strokeWidth = tw, cap = StrokeCap.Round)
        drawLine(tick, b, m, strokeWidth = tw, cap = StrokeCap.Round)
    }
    chevron(0f, -1f)
    chevron(1f, 0f)
    chevron(0f, 1f)
    chevron(-1f, 0f)

    val kr = r * 0.36f
    val kc = c + knob
    drawCircle(
        color = when {
            touching -> Color(knobHot).copy(alpha = 0.40f + 0.30f * k)
            tinted -> tone.copy(alpha = 0.28f + 0.20f * k)
            else -> Color.White.copy(alpha = 0.12f + 0.08f * k)
        }.faded(f),
        radius = kr,
        center = kc
    )
    drawCircle(
        color = when {
            touching -> light.copy(alpha = 0.85f)
            tinted -> tone.copy(alpha = 0.70f + 0.25f * k)
            else -> Color.White.copy(alpha = 0.34f + 0.30f * k)
        }.faded(f),
        radius = kr - 0.75f.dp.toPx(),
        center = kc,
        style = Stroke(width = 1.5f.dp.toPx())
    )

    // Kunci lari aktif: dua panah naik di dalam kenop (digambar setelah kenop supaya tidak tertutup)
    if (sprint) {
        val s = kr * 1.15f
        val ink = (if (ControlLook.isLight(knobHot)) ControlSkin.Ink else Color.White).faded(f)
        drawControlIcon("chev_up", kc.x, kc.y - s * 0.16f, s, ink)
        drawControlIcon("chev_up", kc.x, kc.y + s * 0.16f, s, ink)
    }
    if (guide && !selected && f < 1f) drawJoystickGuide(c, r, 0.55f * (1f - f))
}

/** Lingkaran putus-putus tipis di tepi joystick yang pudar (hanya di editor). */
private fun DrawScope.drawJoystickGuide(c: Offset, r: Float, alpha: Float) {
    val sw = 1.2f.dp.toPx()
    drawCircle(
        color = Color.White.copy(alpha = alpha),
        radius = r - sw / 2f,
        center = c,
        style = Stroke(width = sw, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())))
    )
}
