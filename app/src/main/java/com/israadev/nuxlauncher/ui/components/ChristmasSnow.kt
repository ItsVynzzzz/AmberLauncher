package com.israadev.nuxlauncher.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.israadev.nuxlauncher.core.seasonal.SnowDrift
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

// =============================================================================
// Suasana Natal di atas UI: salju yang menumpuk di tepi atas permukaan (tombol PLAY, bar navigasi, jendela, taskbar,
// menu Mulai) dan pohon Natal mini yang berdiri di atas tombol. Tidak ada tombol baru: menyala bersama efek Salju
// di musim Natal (DashboardScreen menyediakan [LocalChristmasDecor]); bila mati, semuanya tidak digambar sama sekali.
//
// Hemat tenaga: bentuk tumpukan dihitung sekali per ukuran (drawWithCache), lalu hanya digambar ulang bersama
// permukaannya; tidak ada animasi berjalan. Pohon mini memakai satu penghitung waktu ~20 fps, digambar di fase draw
// pada lapisan sendiri.
// =============================================================================

/** Benar bila hiasan Natal sedang aktif (efek Salju menyala di musim Natal). Disediakan oleh DashboardScreen. */
val LocalChristmasDecor = staticCompositionLocalOf { false }

private val SnowWhite = Color(0xFFF5F9FF)
private val SnowShade = Color(0xFFCADCF1)

/**
 * Salju menumpuk di tepi atas permukaan ini. [cornerRadius] = jari-jari sudut atas permukaan (pil: setengah tinggi),
 * [depth] = tebal tumpukan paling tebal, [seed] membuat gundukan tiap permukaan berbeda. Digambar DI ATAS isi dan boleh
 * melewati tepi atas, jadi pasang SEBELUM `clip` pada rangkaian modifier. Muncul pelan sekali saat permukaan tampil.
 * Tidak berpengaruh bila hiasan Natal mati.
 */
@Composable
fun Modifier.snowCap(cornerRadius: Dp = 0.dp, depth: Dp = 7.dp, seed: Int = 0): Modifier {
    if (!LocalChristmasDecor.current) return this
    val fade = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        fade.animateTo(1f, tween(durationMillis = 1200, delayMillis = 250 + (seed and 3) * 150))
    }
    return this.drawWithCache {
        val unit = density
        val w = size.width
        val r = min(cornerRadius.toPx(), min(size.width, size.height) / 2f)
        val d = depth.toPx()
        val n = SnowDrift.sampleCount(w, unit)
        val step = w / (n - 1)
        val overlap = SnowDrift.OVERLAP_DP * unit

        // Tumpukan putih, lalu pita bayangan kebiruan di sisi bawahnya supaya terlihat tebal.
        val snow = Path()
        val shade = Path()
        val tops = FloatArray(n)
        val bottoms = FloatArray(n)
        val thick = FloatArray(n)
        for (i in 0 until n) {
            val x = i * step
            val c = SnowDrift.contourY(x, w, r)
            val t = SnowDrift.thickness(x, w, r, d, unit, seed)
            thick[i] = t
            tops[i] = c - t
            bottoms[i] = c + overlap * SnowDrift.taper(x, w, r, unit)
        }
        snow.moveTo(0f, tops[0])
        for (i in 1 until n) snow.lineTo(i * step, tops[i])
        for (i in n - 1 downTo 0) snow.lineTo(i * step, bottoms[i])
        snow.close()
        shade.moveTo(0f, bottoms[0] - thick[0] * 0.34f)
        for (i in 1 until n) shade.lineTo(i * step, bottoms[i] - thick[i] * 0.34f)
        for (i in n - 1 downTo 0) shade.lineTo(i * step, bottoms[i])
        shade.close()

        onDrawWithContent {
            drawContent()
            val a = fade.value
            if (a > 0.01f) {
                drawPath(snow, SnowWhite, alpha = a)
                drawPath(shade, SnowShade, alpha = a * 0.85f)
            }
        }
    }
}

// ----- Pohon mini -----
// Digambar di kotak satuan 60 x 80, lalu diskalakan ke tinggi yang diminta.

private fun starPath(cx: Float, cy: Float, outer: Float, inner: Float): Path {
    val path = Path()
    for (i in 0 until 10) {
        val radius = if (i % 2 == 0) outer else inner
        val angle = (-PI / 2 + i * PI / 5).toFloat()
        val x = cx + cos(angle) * radius
        val y = cy + sin(angle) * radius
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}

private class MiniTier(val apexY: Float, val baseY: Float, val halfWidth: Float, val color: Color)

// Dari tingkat paling bawah ke paling atas (yang atas menimpa yang bawah).
private val MiniTiers = arrayOf(
    MiniTier(30f, 66f, 27f, Color(0xFF1F7A4C)),
    MiniTier(18f, 50f, 20f, Color(0xFF2A9560)),
    MiniTier(7f, 34f, 14f, Color(0xFF36AD72))
)
private val MiniLightX = floatArrayOf(26f, 33f, 24f, 37f, 21f, 40f)
private val MiniLightY = floatArrayOf(28f, 40f, 47f, 55f, 62f, 63f)
private val MiniBaubleX = floatArrayOf(23f, 38f, 22f, 34f)
private val MiniBaubleY = floatArrayOf(42f, 58f, 60f, 26f)
private val MiniBaubleR = floatArrayOf(2.1f, 2.3f, 2f, 1.8f)
private val MiniBaubleColor = arrayOf(Color(0xFFFF5A5F), Color(0xFFFFD166), Color(0xFF6EC1FF), Color(0xFFFFB3C1))

/**
 * Pohon Natal mini (kira-kira setinggi tombol) dengan salju di dahan dan lampu berkelip. Tidak menangkap sentuhan.
 * Letakkan di atas tombol; kaki pohon ada di tepi bawah kotaknya. Tidak digambar bila hiasan Natal mati.
 */
@Composable
fun ChristmasMiniTree(modifier: Modifier = Modifier, height: Dp = 34.dp) {
    if (!LocalChristmasDecor.current) return
    val time = rememberLightClock()
    val glows = LightGlows.images
    Spacer(
        modifier = modifier
            .size(width = height * 0.75f, height = height)
            .graphicsLayer { }
            .drawWithCache {
                val s = size.height / 80f
                val cx = 30f * s
                val tierPaths = Array(MiniTiers.size) { i ->
                    val t = MiniTiers[i]
                    Path().apply {
                        moveTo(cx, t.apexY * s)
                        lineTo(cx + t.halfWidth * s, t.baseY * s)
                        lineTo(cx - t.halfWidth * s, t.baseY * s)
                        close()
                    }
                }
                // Salju di ujung atas tiap tingkat: segitiga kecil dengan tiga tetesan bundar di bawahnya.
                val capPaths = Array(MiniTiers.size) { i ->
                    val t = MiniTiers[i]
                    val f = 0.42f
                    val y = (t.apexY + f * (t.baseY - t.apexY)) * s
                    val half = t.halfWidth * f * s
                    Path().apply {
                        moveTo(cx, t.apexY * s)
                        lineTo(cx + half, y)
                        lineTo(cx - half, y)
                        close()
                    }
                }
                val star = starPath(cx, 5.5f * s, 6.5f * s, 2.8f * s)
                val trunk = Color(0xFF7A4B2A)
                val gold = Color(0xFFFFD166)

                onDrawBehind {
                    drawRect(trunk, Offset(26f * s, 66f * s), Size(8f * s, 10f * s))
                    for (i in MiniTiers.indices) {
                        val t = MiniTiers[i]
                        drawPath(tierPaths[i], t.color)
                        drawPath(tierPaths[i], t.color, style = Stroke(width = 3f * s, join = StrokeJoin.Round))
                        drawPath(capPaths[i], SnowWhite)
                        val f = 0.42f
                        val y = (t.apexY + f * (t.baseY - t.apexY)) * s
                        val half = t.halfWidth * f * s
                        val dr = half / 3f
                        for (k in -1..1) drawCircle(SnowWhite, radius = dr, center = Offset(cx + k * (half * 2f / 3f), y))
                    }
                    for (i in MiniBaubleX.indices) {
                        drawCircle(MiniBaubleColor[i], radius = MiniBaubleR[i] * s, center = Offset(MiniBaubleX[i] * s, MiniBaubleY[i] * s))
                    }
                    val tm = time.floatValue
                    glow(glows[1], cx, 5.5f * s, 22f * s, 0.30f + 0.20f * sin(tm * 1.3f))
                    drawPath(star, gold)
                    for (i in MiniLightX.indices) {
                        val x = MiniLightX[i] * s
                        val y = MiniLightY[i] * s
                        val a = 0.55f + 0.45f * sin(tm * 2.1f + i * 1.9f)
                        glow(glows[i % 4], x, y, 12f * s, a * 0.6f)
                        drawCircle(Color.White, radius = 1.1f * s, center = Offset(x, y), alpha = 0.55f + 0.45f * a)
                    }
                }
            }
    )
}
