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
// HIASAN NATAL: rangkaian lampu, cahaya lampu, dan penghitung waktu kedipan yang dipakai bersama
//
// Menempel di saklar Efek di beranda > Salju, jadi tidak ada tombol baru: tampil hanya bila efek Salju menyala dan
// sedang musim Natal (lihat ChristmasSeason). Dipasang DashboardScreen di atas semua tampilan (Default, Liquid Glass,
// dan Mode Desktop). Berkas ini memuat rangkaian lampu di tepi atas (ChristmasGarlandLayer, di atas UI, tidak menangkap
// sentuhan); salju yang menumpuk di tepi UI dan pohon mini ada di ChristmasSnow.kt.
//
// Hemat tenaga, sama seperti salju: cahaya lampu memakai beberapa gambar cahaya kecil yang dibuat sekali dan dipakai
// ulang (tidak ada Brush atau objek baru per frame). Kedipan dihitung dari satu nilai waktu yang diperbarui ~20 kali per
// detik (cukup untuk kedipan pelan), digambar hanya di fase draw pada lapisan GPU sendiri (UI di bawahnya tidak ikut
// digambar ulang), dan berhenti sendiri saat layar tidak tampil.
// =============================================================================

private const val FRAME_NS = 50_000_000L // ~20 fps

/** Satu penghitung waktu (detik) untuk kedipan lampu. */
@Composable
internal fun rememberLightClock(): FloatState {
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
