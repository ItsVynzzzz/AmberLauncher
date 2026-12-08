package com.israadev.nuxlauncher.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.israadev.nuxlauncher.core.models.LauncherSettings
import com.israadev.nuxlauncher.core.seasonal.ChristmasChime
import com.israadev.nuxlauncher.core.seasonal.ChristmasSeason
import com.israadev.nuxlauncher.core.settings.SettingsManager
import com.israadev.nuxlauncher.ui.i18n.Text
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext

// =============================================================================
// Sambutan Natal saat masuk launcher: (1) "Merry Christmas" dengan suara lonceng dan salju turun, lalu
// (2) animasi "tema baru terbuka" (gembok terbuka) dengan tombol Aktifkan / Nanti. Tampil sekali per musim Natal.
//
// Ringan: seluruh animasi hanya memakai satu penghitung waktu yang dibaca di fase draw (graphicsLayer dan Canvas),
// jadi tidak ada penyusunan ulang per frame; hanya berjalan ~5 detik, lalu seluruh lapisan dilepas. Cahaya memakai
// gambar cahaya kecil yang sudah dibuat sekali ([LightGlows]).
// =============================================================================

/** Status sambutan Natal: kapan harus tampil dan permintaan putar ulang dari Pengaturan. */
object ChristmasWelcomeState {
    /** Naik satu tiap permintaan "Putar ulang" dari Pengaturan. */
    val replayTick = MutableStateFlow(0)

    fun replay() {
        replayTick.value = replayTick.value + 1
    }

    /** Benar bila sedang musim Natal dan sambutan musim ini belum pernah ditampilkan. */
    fun pending(settings: LauncherSettings, today: LocalDate = LocalDate.now()): Boolean =
        ChristmasSeason.isActive(today.monthValue, today.dayOfMonth) &&
            settings.christmasUnlockYear != ChristmasSeason.seasonYear(today.year, today.monthValue)
}

// ----- Jadwal animasi (detik sejak suara mulai; selaras dengan ChristmasChimeSynth) -----
private const val T_GREET_IN = 0.30f
private const val T_GREET_IN_END = 0.95f
private const val T_GREET_OUT = 2.90f
private const val T_GREET_OUT_END = 3.40f
private const val T_BADGE_IN = 3.20f
private const val T_BADGE_IN_END = 3.70f
private const val T_LOCK_OPEN = 3.75f
private const val T_LOCK_OPEN_END = 4.25f
private const val T_BURST = 4.00f
private const val T_TEXT_IN = 4.10f
private const val T_TEXT_IN_END = 4.60f
private const val T_BUTTONS = 4.60f
private const val T_AUTO_CLOSE = 7.00f // hanya bila hiasan sudah aktif (tidak ada tombol yang perlu ditunggu)
private const val EXIT_S = 0.40f

private val Gold = Color(0xFFFFD166)
private val GoldDeep = Color(0xFFE0A93B)

private fun ramp(t: Float, a: Float, b: Float): Float = ((t - a) / (b - a)).coerceIn(0f, 1f)
private fun smooth(x: Float): Float = x * x * (3f - 2f * x)
private fun easeOut(x: Float): Float = 1f - (1f - x) * (1f - x)
private fun backOut(x: Float): Float {
    val c1 = 1.70158f
    val c3 = c1 + 1f
    val p = x - 1f
    return 1f + c3 * p * p * p + c1 * p * p
}

/** Posisi acak yang tetap (dibuat sekali): salju turun, kilau di sekitar sapaan, dan ledakan saat gembok terbuka. */
private class WelcomeParticles {
    private val rnd = Random(2026)
    private val twoPi = (2.0 * PI).toFloat()

    val flakeCount = 44
    val flakeX = FloatArray(flakeCount) { rnd.nextFloat() }
    val flakeSpeed = FloatArray(flakeCount) { 0.05f + rnd.nextFloat() * 0.09f } // tinggi layar per detik
    val flakePhase = FloatArray(flakeCount) { rnd.nextFloat() }
    val flakeSize = FloatArray(flakeCount) { 1.2f + rnd.nextFloat() * 2.2f } // dp

    val sparkCount = 26
    val sparkAngle = FloatArray(sparkCount) { rnd.nextFloat() * twoPi }
    val sparkRadius = FloatArray(sparkCount) { 0.35f + rnd.nextFloat() * 0.65f }
    val sparkPhase = FloatArray(sparkCount) { rnd.nextFloat() * twoPi }
    val sparkSize = FloatArray(sparkCount) { 10f + rnd.nextFloat() * 16f } // dp

    val burstCount = 24
    val burstAngle = FloatArray(burstCount) { (it / burstCount.toFloat()) * twoPi + (rnd.nextFloat() - 0.5f) * 0.25f }
    val burstSpeed = FloatArray(burstCount) { 0.55f + rnd.nextFloat() * 0.45f }
}

/**
 * Pasang di atas seluruh UI. [enabled] = layar pembuka (izin penyimpanan, pemindahan data) sudah selesai.
 * [onFinished] dipanggil saat sambutan selesai atau memang tidak perlu tampil (dialog lain menunggu sampai itu).
 */
@Composable
fun ChristmasWelcome(enabled: Boolean, onFinished: () -> Unit) {
    val context = LocalContext.current
    val currentOnFinished by rememberUpdatedState(onFinished)
    val tick by ChristmasWelcomeState.replayTick.collectAsState()
    var handledTick by remember { mutableIntStateOf(tick) }
    var checked by remember { mutableStateOf(false) }
    var active by remember { mutableStateOf(false) }

    LaunchedEffect(enabled, tick) {
        if (!enabled || active) return@LaunchedEffect
        if (tick != handledTick) {
            // Putar ulang dari Pengaturan: tampil kapan pun, tanpa mengubah catatan musim.
            handledTick = tick
            active = true
            return@LaunchedEffect
        }
        if (!checked) {
            checked = true
            val settings = SettingsManager.settings.value
            if (ChristmasWelcomeState.pending(settings)) {
                val today = LocalDate.now()
                // Dicatat sejak mulai, jadi hanya sekali per musim meski aplikasi ditutup di tengah animasi.
                SettingsManager.updateSettings(
                    context,
                    settings.copy(christmasUnlockYear = ChristmasSeason.seasonYear(today.year, today.monthValue))
                )
                active = true
            } else {
                currentOnFinished()
            }
        }
    }

    if (active) {
        WelcomeOverlay(onClosed = {
            active = false
            currentOnFinished()
        })
    }
}

@Composable
private fun WelcomeOverlay(onClosed: () -> Unit) {
    val context = LocalContext.current
    val currentOnClosed by rememberUpdatedState(onClosed)
    val decorOn = remember {
        val s = SettingsManager.settings.value
        s.snowEnabled && normalizeHomeEffect(s.homeEffect) == HOME_EFFECT_SNOW
    }
    val time = remember { mutableFloatStateOf(0f) }
    val exitAt = remember { mutableFloatStateOf(-1f) }
    val particles = remember { WelcomeParticles() }
    val glows = LightGlows.images
    val buttonsVisible by remember { derivedStateOf { time.floatValue >= T_BUTTONS } }

    fun close() {
        if (exitAt.floatValue < 0f) exitAt.floatValue = time.floatValue
    }

    BackHandler(enabled = true) { close() }

    LaunchedEffect(Unit) {
        // Suara disiapkan dulu di thread latar, lalu suara dan animasi mulai bersamaan.
        val chime = withContext(Dispatchers.Default) { ChristmasChime.prepare(context) }
        chime?.play()
        var start = -1L
        var done = false
        while (!done) {
            withFrameNanos { now ->
                if (start < 0L) start = now
                val t = (now - start) / 1_000_000_000f
                time.floatValue = t
                if (exitAt.floatValue < 0f && decorOn && t >= T_AUTO_CLOSE) exitAt.floatValue = t
                if (exitAt.floatValue >= 0f && t - exitAt.floatValue >= EXIT_S) done = true
            }
        }
        currentOnClosed()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                compositingStrategy = CompositingStrategy.ModulateAlpha
                val e = exitAt.floatValue
                alpha = if (e < 0f) 1f else 1f - smooth(ramp(time.floatValue, e, e + EXIT_S))
            }
            // Menelan sentuhan supaya UI di bawahnya tidak ikut tersentuh selama sambutan.
            .pointerInput(Unit) { detectTapGestures { } }
    ) {
        // Latar gelap, salju turun, dan kilau di sekitar sapaan.
        Canvas(Modifier.fillMaxSize()) {
            val t = time.floatValue
            drawBackdrop(t, particles, glows)
        }

        // 1) Sapaan.
        Text(
            text = "Merry Christmas",
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 24.dp)
                .graphicsLayer {
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                    val t = time.floatValue
                    val inP = ramp(t, T_GREET_IN, T_GREET_IN_END)
                    val outP = smooth(ramp(t, T_GREET_OUT, T_GREET_OUT_END))
                    alpha = smooth(inP) * (1f - outP)
                    val s = 0.82f + 0.18f * backOut(inP)
                    scaleX = s
                    scaleY = s
                    translationY = -outP * 28.dp.toPx()
                },
            color = Color(0xFFFFF1C9),
            fontSize = 44.sp,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center,
            letterSpacing = 1.sp,
            maxLines = 2,
            style = TextStyle(shadow = Shadow(color = Color(0xCCFFB347), offset = Offset.Zero, blurRadius = 28f))
        )

        // 2) Tema baru terbuka.
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 24.dp)
                .widthIn(max = 320.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Canvas(
                modifier = Modifier
                    .size(104.dp)
                    .graphicsLayer {
                        compositingStrategy = CompositingStrategy.ModulateAlpha
                        val p = ramp(time.floatValue, T_BADGE_IN, T_BADGE_IN_END)
                        alpha = smooth(p)
                        val s = 0.7f + 0.3f * backOut(p)
                        scaleX = s
                        scaleY = s
                    }
            ) {
                drawUnlockBadge(time.floatValue, glows, particles)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Tema baru terbuka",
                modifier = Modifier.graphicsLayer {
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                    alpha = smooth(ramp(time.floatValue, T_TEXT_IN, T_TEXT_IN_END))
                },
                color = Gold,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.5.sp,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
            Text(
                text = "Tema Natal",
                modifier = Modifier.graphicsLayer {
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                    val p = ramp(time.floatValue, T_TEXT_IN, T_TEXT_IN_END)
                    alpha = smooth(p)
                    translationY = (1f - smooth(p)) * 10.dp.toPx()
                },
                color = Color(0xFFFFF6E0),
                fontSize = 30.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Salju, pohon Natal, dan lampu berkelip di semua tampilan.",
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        compositingStrategy = CompositingStrategy.ModulateAlpha
                        alpha = smooth(ramp(time.floatValue, T_TEXT_IN, T_TEXT_IN_END))
                    },
                color = Color(0xFFB9C0D4),
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                maxLines = 2
            )
            Spacer(Modifier.height(16.dp))
            // Ruang tombol dipesan dari awal supaya tata letak tidak bergeser saat tombol muncul.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp),
                contentAlignment = Alignment.Center
            ) {
                if (buttonsVisible) {
                    val fadeIn = Modifier.graphicsLayer {
                        compositingStrategy = CompositingStrategy.ModulateAlpha
                        alpha = smooth(ramp(time.floatValue, T_BUTTONS, T_BUTTONS + 0.35f))
                    }
                    if (decorOn) {
                        Text(
                            text = "Sudah aktif",
                            modifier = fadeIn,
                            color = Gold,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    } else {
                        Row(
                            modifier = fadeIn.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AmberButton(
                                text = "Aktifkan",
                                onClick = {
                                    val s = SettingsManager.settings.value
                                    // Memakai saklar yang sudah ada (Efek layar Home > Salju); tanpa pengaturan baru.
                                    SettingsManager.updateSettings(
                                        context,
                                        s.copy(snowEnabled = true, homeEffect = HOME_EFFECT_SNOW)
                                    )
                                    close()
                                },
                                modifier = Modifier.weight(1f),
                                style = AmberButtonStyle.Primary
                            )
                            AmberButton(
                                text = "Nanti",
                                onClick = { close() },
                                modifier = Modifier.weight(1f),
                                style = AmberButtonStyle.Ghost
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Latar gelap yang muncul perlahan, cahaya emas di belakang sapaan, salju turun, dan kilau berkedip di sekitar sapaan. */
private fun DrawScope.drawBackdrop(t: Float, p: WelcomeParticles, glows: Array<ImageBitmap>) {
    val w = size.width
    val h = size.height
    val u = density
    drawRect(Color(0xFF060A16), alpha = 0.9f * smooth(ramp(t, 0f, 0.5f)))

    val greet = smooth(ramp(t, T_GREET_IN, T_GREET_IN_END)) * (1f - smooth(ramp(t, T_GREET_OUT, T_GREET_OUT_END)))
    if (greet > 0.01f) {
        glow(glows[1], w / 2f, h / 2f, min(w, h) * 1.1f, 0.30f * greet)
        val rx = min(w * 0.42f, 220f * u)
        val ry = 56f * u
        for (i in 0 until p.sparkCount) {
            val tw = 0.5f + 0.5f * sin(t * 2.6f + p.sparkPhase[i])
            val x = w / 2f + cos(p.sparkAngle[i]) * rx * p.sparkRadius[i]
            val y = h / 2f + sin(p.sparkAngle[i]) * ry * p.sparkRadius[i]
            val a = greet * tw
            glow(glows[i % glows.size], x, y, p.sparkSize[i] * u * (0.6f + 0.4f * tw), a)
            drawCircle(Color.White, radius = 1.2f * u, center = Offset(x, y), alpha = a)
        }
    }

    // Salju turun pelan sepanjang sambutan.
    val fade = smooth(ramp(t, 0.1f, 0.8f))
    for (i in 0 until p.flakeCount) {
        val fall = (t * p.flakeSpeed[i] + p.flakePhase[i]) % 1f
        val y = fall * (h + 24f * u) - 12f * u
        val x = p.flakeX[i] * w + sin(t * 0.8f + p.flakePhase[i] * 6.28f) * 12f * u
        drawCircle(Color.White, radius = p.flakeSize[i] * u, center = Offset(x, y), alpha = (0.35f + 0.4f * p.flakePhase[i]) * fade)
    }
}

/** Gembok di lingkaran bercahaya: gelang gembok terangkat dan terayun terbuka, lalu cincin dan kilau meledak keluar. */
private fun DrawScope.drawUnlockBadge(t: Float, glows: Array<ImageBitmap>, p: WelcomeParticles) {
    val u = density
    val cx = size.width / 2f
    val cy = size.height / 2f
    val center = Offset(cx, cy)

    val burst = ramp(t, T_BURST, T_BURST + 1.0f)
    val halo = 0.30f * (0.6f + 0.4f * sin(t * 2f)) + 0.35f * (1f - burst) * (if (t >= T_BURST) 1f else 0f)
    glow(glows[1], cx, cy, 190f * u, halo.coerceIn(0f, 1f))

    drawCircle(Color(0xFF101830), radius = 46f * u, center = center)
    drawCircle(Gold, radius = 46f * u, center = center, style = Stroke(2.5f * u), alpha = 0.9f)

    // Gembok.
    val bodyW = 36f * u
    val bodyH = 28f * u
    val bodyTop = cy + 2f * u
    val legX = 10.5f * u
    val legH = 9f * u
    val open = backOut(ramp(t, T_LOCK_OPEN, T_LOCK_OPEN_END))
    val shackle = Path().apply {
        moveTo(cx - legX, bodyTop + 4f * u)
        lineTo(cx - legX, bodyTop - legH)
        arcTo(Rect(cx - legX, bodyTop - legH - legX, cx + legX, bodyTop - legH + legX), 180f, 180f, false)
        lineTo(cx + legX, bodyTop + 4f * u)
    }
    translate(top = -6f * u * open) {
        rotate(degrees = 28f * open, pivot = Offset(cx + legX, bodyTop)) {
            drawPath(
                path = shackle,
                color = Color(0xFFE6E9F2),
                style = Stroke(width = 5f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
    }
    val corner = CornerRadius(6f * u)
    drawRoundRect(Gold, topLeft = Offset(cx - bodyW / 2f, bodyTop), size = Size(bodyW, bodyH), cornerRadius = corner)
    drawRoundRect(
        GoldDeep,
        topLeft = Offset(cx - bodyW / 2f, bodyTop + bodyH * 0.55f),
        size = Size(bodyW, bodyH * 0.45f),
        cornerRadius = corner
    )
    val hole = Color(0xFF3A2A0B)
    drawCircle(hole, radius = 3.4f * u, center = Offset(cx, bodyTop + bodyH * 0.42f))
    drawRect(hole, topLeft = Offset(cx - 1.4f * u, bodyTop + bodyH * 0.42f), size = Size(2.8f * u, 8f * u))

    // Ledakan saat terbuka.
    if (burst > 0f && burst < 1f) {
        val e = easeOut(burst)
        val fade = 1f - burst
        drawCircle(Gold, radius = (46f + 60f * e) * u, center = center, style = Stroke(2.2f * u), alpha = 0.7f * fade)
        for (i in 0 until p.burstCount) {
            val r = (20f + (50f + 75f * p.burstSpeed[i]) * e) * u
            val x = cx + cos(p.burstAngle[i]) * r
            val y = cy + sin(p.burstAngle[i]) * r
            glow(glows[i % glows.size], x, y, (10f + 8f * fade) * 1.8f * u, fade)
            drawCircle(Color.White, radius = 1.4f * u * (fade + 0.3f), center = Offset(x, y), alpha = fade)
        }
    }
}
