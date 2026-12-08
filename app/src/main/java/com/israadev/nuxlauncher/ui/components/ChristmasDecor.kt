package com.israadev.nuxlauncher.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import androidx.compose.ui.graphics.Canvas as GfxCanvas

// =============================================================================
// HIASAN NATAL (pohon dan rangkaian lampu)
//
// Menempel di saklar Efek di beranda > Salju, jadi tidak ada tombol baru: tampil hanya bila efek Salju menyala dan
// sedang musim Natal (lihat ChristmasSeason). Dipasang DashboardScreen di atas semua tampilan (Default, Liquid Glass,
// dan Mode Desktop) lewat dua lapisan:
//  - ChristmasTreeLayer   : pohon Natal di belakang UI (hanya di Home), supaya tidak menutupi tombol.
//  - ChristmasGarlandLayer: rangkaian lampu tipis di tepi atas, di atas UI. Tidak menangkap sentuhan.
//
// Hemat tenaga, sama seperti salju: pohon digambar SEKALI ke satu bitmap (jalur, gradasi, hiasan) lalu hanya bitmap itu
// yang digambar tiap frame; cahaya lampu memakai beberapa gambar cahaya kecil yang dibuat sekali dan dipakai ulang
// (tidak ada Brush atau objek baru per frame). Kedipan dihitung dari satu nilai waktu yang diperbarui ~20 kali per
// detik (cukup untuk kedipan pelan), digambar hanya di fase draw pada lapisan GPU sendiri (UI di bawahnya tidak ikut
// digambar ulang), dan berhenti sendiri saat layar tidak tampil.
// =============================================================================

private const val FRAME_NS = 50_000_000L // ~20 fps

/** Satu penghitung waktu (detik) untuk kedipan lampu. */
@Composable
private fun rememberLightClock(): FloatState {
    val time = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var startNs = -1L
        var lastNs = 0L
        while (true) {
            withFrameNanos { now ->
                if (startNs < 0L) {
                    startNs = now
                    lastNs = now - FRAME_NS
                }
                if (now - lastNs >= FRAME_NS) {
                    lastNs = now
                    time.floatValue = (now - startNs) / 1_000_000_000f
                }
            }
        }
    }
    return time
}

// ----- Cahaya lampu (dibuat sekali untuk seluruh proses) -----

/** Warna lampu: merah, emas, hijau mint, biru es, merah muda. Pohon memakai empat yang pertama. */
internal val LightColors = arrayOf(
    Color(0xFFFF5A5F),
    Color(0xFFFFD166),
    Color(0xFF7BE0AD),
    Color(0xFF6EC1FF),
    Color(0xFFFFB3C1)
)

internal object LightGlows {
    val images: Array<ImageBitmap> by lazy { Array(LightColors.size) { lightGlowSprite(LightColors[it]) } }
}

private fun lightGlowSprite(color: Color): ImageBitmap {
    val side = 48
    val bitmap = ImageBitmap(side, side)
    val canvas = GfxCanvas(bitmap)
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, canvas, Size(side.toFloat(), side.toFloat())) {
        val c = Offset(side / 2f, side / 2f)
        val r = side / 2f
        drawCircle(
            brush = Brush.radialGradient(
                0f to color.copy(alpha = 0.95f),
                0.35f to color.copy(alpha = 0.45f),
                1f to Color.Transparent,
                center = c,
                radius = r
            ),
            radius = r,
            center = c
        )
    }
    return bitmap
}

// ----- Pohon -----
// Digambar di kotak satuan 100 x 150, lalu diskalakan ke ukuran layar.

private class Tier(val ya: Float, val yb: Float, val hw: Float)

/** Dari tingkat paling bawah ke paling atas (digambar berurutan, yang atas menimpa yang bawah). */
private val Tiers = arrayOf(
    Tier(84f, 132f, 46f),
    Tier(60f, 108f, 38f),
    Tier(36f, 80f, 29f),
    Tier(14f, 50f, 20f)
)

private class Bauble(val x: Float, val y: Float, val color: Color)

private val Baubles = arrayOf(
    Bauble(38f, 128f, Color(0xFFE63946)), Bauble(62f, 126f, Color(0xFFF2C14E)), Bauble(50f, 118f, Color(0xFF4EA8DE)),
    Bauble(24f, 121f, Color(0xFFF2C14E)), Bauble(76f, 120f, Color(0xFFE63946)),
    Bauble(44f, 98f, Color(0xFFF2C14E)), Bauble(58f, 100f, Color(0xFFE63946)), Bauble(33f, 102f, Color(0xFF4EA8DE)),
    Bauble(68f, 103f, Color(0xFFFFB3C1)),
    Bauble(48f, 72f, Color(0xFFE63946)), Bauble(40f, 66f, Color(0xFFF2C14E)), Bauble(58f, 70f, Color(0xFF4EA8DE)),
    Bauble(50f, 44f, Color(0xFFF2C14E)), Bauble(44f, 38f, Color(0xFFE63946)), Bauble(55f, 42f, Color(0xFFFFB3C1))
)

private val TreeLightX = floatArrayOf(18f, 30f, 45f, 58f, 72f, 84f, 26f, 40f, 52f, 64f, 75f, 36f, 50f, 62f, 42f, 58f, 50f)
private val TreeLightY = floatArrayOf(124f, 130f, 131f, 131f, 129f, 124f, 100f, 106f, 106f, 106f, 100f, 76f, 79f, 76f, 48f, 48f, 30f)

/** Badan satu tingkat: segitiga dengan tepi bawah berlekuk (tiga lengkung). */
private fun tierPath(t: Tier): Path = Path().apply {
    moveTo(50f, t.ya)
    lineTo(50f + t.hw, t.yb)
    quadraticTo(50f + t.hw * 0.67f, t.yb + 7f, 50f + t.hw / 3f, t.yb)
    quadraticTo(50f, t.yb + 7f, 50f - t.hw / 3f, t.yb)
    quadraticTo(50f - t.hw * 0.67f, t.yb + 7f, 50f - t.hw, t.yb)
    close()
}

/** Hanya tepi bawah berlekuk satu tingkat (garis salju). */
private fun fringePath(t: Tier): Path = Path().apply {
    moveTo(50f + t.hw, t.yb)
    quadraticTo(50f + t.hw * 0.67f, t.yb + 7f, 50f + t.hw / 3f, t.yb)
    quadraticTo(50f, t.yb + 7f, 50f - t.hw / 3f, t.yb)
    quadraticTo(50f - t.hw * 0.67f, t.yb + 7f, 50f - t.hw, t.yb)
}

private fun starPath(cx: Float, cy: Float, outer: Float, inner: Float): Path {
    val path = Path()
    val pi = PI.toFloat()
    for (i in 0 until 10) {
        val a = -pi / 2f + i * pi / 5f
        val r = if (i % 2 == 0) outer else inner
        val x = cx + r * cos(a)
        val y = cy + r * sin(a)
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}

private fun DrawScope.drawGift(x: Float, y: Float, w: Float, h: Float, body: Color, ribbon: Color) {
    drawRect(body, Offset(x, y), Size(w, h))
    drawRect(Color.Black.copy(alpha = 0.16f), Offset(x, y + h * 0.62f), Size(w, h * 0.38f))
    drawRect(ribbon, Offset(x + w / 2f - 1.3f, y), Size(2.6f, h))
    drawRect(ribbon, Offset(x, y + h * 0.32f), Size(w, 2.4f))
    drawCircle(ribbon, 2.4f, Offset(x + w / 2f - 2.4f, y - 1.2f))
    drawCircle(ribbon, 2.4f, Offset(x + w / 2f + 2.4f, y - 1.2f))
}

/** Seluruh bagian pohon yang tidak bergerak, dalam kotak satuan 100 x 150. */
private fun DrawScope.drawTreeUnits() {
    // Gundukan salju di kaki pohon.
    drawOval(
        brush = Brush.radialGradient(
            0f to Color.White.copy(alpha = 0.55f),
            1f to Color.Transparent,
            center = Offset(50f, 141f),
            radius = 44f
        ),
        topLeft = Offset(4f, 135f),
        size = Size(92f, 14f)
    )
    // Batang.
    drawRect(
        brush = Brush.verticalGradient(
            0f to Color(0xFF6B4423),
            1f to Color(0xFF3E2714),
            startY = 128f,
            endY = 140f
        ),
        topLeft = Offset(44f, 128f),
        size = Size(12f, 12f)
    )
    // Tingkat daun: gradasi hijau, bayangan di kedua sisi, dan garis salju di tepi bawah.
    val snowEdge = Stroke(width = 2.4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    for (t in Tiers) {
        val body = tierPath(t)
        drawPath(
            path = body,
            brush = Brush.verticalGradient(
                0f to Color(0xFF2F9461),
                0.55f to Color(0xFF1B7048),
                1f to Color(0xFF0E4A31),
                startY = t.ya,
                endY = t.yb + 7f
            )
        )
        drawPath(
            path = body,
            brush = Brush.horizontalGradient(
                0f to Color.Black.copy(alpha = 0.20f),
                0.45f to Color.Black.copy(alpha = 0f),
                1f to Color.Black.copy(alpha = 0.28f),
                startX = 50f - t.hw,
                endX = 50f + t.hw
            )
        )
        drawPath(path = fringePath(t), color = Color.White.copy(alpha = 0.88f), style = snowEdge)
    }
    // Untaian manik emas di tiga tingkat bawah.
    val beads = Stroke(
        width = 1.7f,
        cap = StrokeCap.Round,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(0.1f, 3.6f))
    )
    for (k in 0..2) {
        val t = Tiers[k]
        val d = 0.58f
        val y = t.ya + d * (t.yb - t.ya)
        val swag = Path().apply {
            moveTo(50f - t.hw * d, y)
            quadraticTo(50f, y + 13f, 50f + t.hw * d, y)
        }
        drawPath(path = swag, color = Color(0xFFF2C14E).copy(alpha = 0.95f), style = beads)
    }
    // Bola hias dengan kilap kecil.
    for (b in Baubles) {
        drawCircle(b.color, 3.3f, Offset(b.x, b.y))
        drawCircle(Color.White.copy(alpha = 0.65f), 0.95f, Offset(b.x - 1f, b.y - 1.1f))
    }
    // Kado di kaki pohon.
    drawGift(10f, 129f, 20f, 13f, Color(0xFFC62F3B), Color(0xFFF2C14E))
    drawGift(70f, 132f, 18f, 10f, Color(0xFF2F6DB5), Color(0xFFF4F1E8))
    drawGift(31f, 135f, 11f, 7f, Color(0xFF2E8B57), Color(0xFFF2C14E))
    // Bintang di puncak (cahayanya digambar terpisah karena berdenyut).
    drawPath(
        path = starPath(50f, 9f, 9f, 4.1f),
        brush = Brush.verticalGradient(
            0f to Color(0xFFFFE08A),
            1f to Color(0xFFF2B134),
            startY = 0f,
            endY = 18f
        )
    )
}

private fun renderTree(widthPx: Int, heightPx: Int): ImageBitmap {
    val bitmap = ImageBitmap(widthPx, heightPx)
    val canvas = GfxCanvas(bitmap)
    CanvasDrawScope().draw(
        Density(1f),
        LayoutDirection.Ltr,
        canvas,
        Size(widthPx.toFloat(), heightPx.toFloat())
    ) {
        scale(scaleX = widthPx / 100f, scaleY = heightPx / 150f, pivot = Offset.Zero) { drawTreeUnits() }
    }
    return bitmap
}

internal fun DrawScope.glow(image: ImageBitmap, cx: Float, cy: Float, diameter: Float, alpha: Float) {
    val side = diameter.roundToInt()
    if (side < 2 || alpha < 0.01f) return
    drawImage(
        image = image,
        dstOffset = IntOffset((cx - side / 2f).roundToInt(), (cy - side / 2f).roundToInt()),
        dstSize = IntSize(side, side),
        alpha = alpha.coerceAtMost(1f)
    )
}

/**
 * Pohon Natal di belakang UI. [endPadding] dan [bottomPadding] = jarak kaki pohon dari sudut kanan bawah layar (supaya
 * pohon berdiri di ruang kosong, bukan di belakang tombol). Tingginya mengikuti layar dan disembunyikan bila ruangnya
 * terlalu sempit.
 */
@Composable
fun ChristmasTreeLayer(
    endPadding: Dp,
    bottomPadding: Dp,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    var screen by remember { mutableStateOf(IntSize.Zero) }
    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { screen = it }
    ) {
        if (screen.height > 0) {
            val d = density.density
            val screenDp = screen.height / d
            val heightDp = min(min(screenDp * 0.44f, 220f), screenDp - bottomPadding.value - 24f)
            if (heightDp >= 90f) {
                val heightPx = (heightDp * d).roundToInt()
                val widthPx = (heightPx * 100f / 150f).roundToInt()
                val image = remember(heightPx) { renderTree(widthPx, heightPx) }
                val glows = LightGlows.images
                val time = rememberLightClock()
                Canvas(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = endPadding, bottom = bottomPadding)
                        .size(width = (widthPx / d).dp, height = heightDp.dp)
                        .graphicsLayer { }
                ) {
                    drawImage(image)
                    val t = time.floatValue
                    val s = size.height / 150f
                    // Cahaya bintang berdenyut pelan.
                    glow(glows[1], 50f * s, 9f * s, 34f * s, 0.30f + 0.22f * sin(t * 1.3f))
                    // Lampu di dahan: tiap lampu berkedip dengan fasenya sendiri.
                    for (i in TreeLightX.indices) {
                        val x = TreeLightX[i] * s
                        val y = TreeLightY[i] * s
                        val a = 0.55f + 0.45f * sin(t * 2.1f + i * 1.9f)
                        glow(glows[i % 4], x, y, 13f * s, a * 0.55f)
                        val core = 0.55f + 0.45f * a
                        drawCircle(Color.White, radius = 1.25f * s, center = Offset(x, y), alpha = core)
                        drawCircle(LightColors[i % 4], radius = 0.9f * s, center = Offset(x, y), alpha = core)
                    }
                }
            }
        }
    }
}

// ----- Rangkaian lampu di tepi atas -----

private const val GARLAND_SEGMENT_DP = 150f
private const val BULBS_PER_SEGMENT = 6
private val GarlandWire = Color(0xFF78A078)

/**
 * Rangkaian lampu tipis di tepi atas layar. [compact] = lebih tipis dan lebih redup (layar selain Home dan Mode
 * Desktop, tempat tepi atasnya lebih ramai). Tidak menangkap sentuhan.
 */
@Composable
fun ChristmasGarlandLayer(
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    val time = rememberLightClock()
    val glows = LightGlows.images
    val strength = if (compact) 0.7f else 1f
    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { }
            .drawWithCache {
                val d = density
                val w = size.width
                val segW = GARLAND_SEGMENT_DP * d
                val sag = (if (compact) 9f else 16f) * d
                val top = -2f * d
                val n = ceil(w / segW).toInt().coerceAtLeast(1)
                val count = n * BULBS_PER_SEGMENT
                val bx = FloatArray(count)
                val by = FloatArray(count)
                val wire = Path()
                for (i in 0 until n) {
                    val x0 = i * segW
                    val x1 = min(w, (i + 1) * segW)
                    wire.moveTo(x0, top)
                    wire.quadraticTo((x0 + x1) / 2f, sag * 2f, x1, top)
                    for (b in 0 until BULBS_PER_SEGMENT) {
                        val u = (b + 1f) / (BULBS_PER_SEGMENT + 1f)
                        val k = i * BULBS_PER_SEGMENT + b
                        bx[k] = x0 + (x1 - x0) * u
                        by[k] = 2f * u * (1f - u) * (sag * 2f) + top * ((1f - u) * (1f - u) + u * u)
                    }
                }
                val wireStroke = Stroke(width = 1.1f * d, cap = StrokeCap.Round)
                onDrawBehind {
                    drawPath(wire, GarlandWire.copy(alpha = 0.55f * strength), style = wireStroke)
                    val t = time.floatValue
                    for (k in 0 until count) {
                        val ci = k % LightColors.size
                        val a = 0.5f + 0.5f * sin(t * 1.8f + k * 1.3f)
                        val x = bx[k]
                        val y = by[k]
                        glow(glows[ci], x, y + 4f * d, 18f * d, (0.28f + 0.5f * a) * strength)
                        val bulbAlpha = (0.7f + 0.3f * a) * strength
                        drawOval(
                            color = LightColors[ci],
                            topLeft = Offset(x - 2.1f * d, y + 1.2f * d),
                            size = Size(4.2f * d, 6f * d),
                            alpha = bulbAlpha
                        )
                        drawRect(
                            color = GarlandWire.copy(alpha = 0.8f * strength),
                            topLeft = Offset(x - d, y),
                            size = Size(2f * d, 1.6f * d)
                        )
                    }
                }
            }
    )
}
