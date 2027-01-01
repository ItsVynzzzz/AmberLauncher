package com.israadev.nuxlauncher.ui.components

import com.israadev.nuxlauncher.ui.theme.AmberFonts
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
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
import com.israadev.nuxlauncher.ui.i18n.Tr
import java.text.BreakIterator
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext

// =============================================================================
// Sambutan Natal saat masuk launcher: (1) "Merry Christmas" huruf demi huruf di bawah rangkaian lampu dan bola gantung,
// dengan suara lonceng dan salju turun, lalu (2) animasi "tema baru terbuka": hadiah berpita bergoyang, tutupnya
// terlempar, bintang naik, dan konfeti Natal berhamburan, dengan tombol Aktifkan / Nanti. Tampil sekali per musim.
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
private const val T_LETTER_START = 0.30f // huruf pertama sapaan mulai muncul; tiap huruf menyusul berurutan
private const val T_LETTER_ANIM = 0.50f
private const val T_GLINT = 2.05f // kilau menyapu sapaan, sesaat sebelum akor penutup
private const val T_GLINT_END = 2.65f
private const val T_CHORD = 2.65f // akor penutup melodi: sapaan berdenyut dan cahaya berkilat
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

    // Bokeh: lingkaran cahaya besar yang kabur dan jatuh pelan di belakang salju, memberi kesan kedalaman.
    val bokehCount = 9
    val bokehX = FloatArray(bokehCount) { rnd.nextFloat() }
    val bokehSpeed = FloatArray(bokehCount) { 0.018f + rnd.nextFloat() * 0.03f }
    val bokehPhase = FloatArray(bokehCount) { rnd.nextFloat() }
    val bokehSize = FloatArray(bokehCount) { 38f + rnd.nextFloat() * 40f } // dp

    // Konfeti Natal saat hadiah terbuka: kipas ke atas, lalu jatuh.
    val confCount = 30
    val confAngle = FloatArray(confCount) { -PI.toFloat() * (0.10f + rnd.nextFloat() * 0.80f) }
    val confSpeed = FloatArray(confCount) { 110f + rnd.nextFloat() * 150f } // dp per detik
    val confSpin = FloatArray(confCount) { (rnd.nextFloat() - 0.5f) * 800f } // derajat per detik
    val confColor = IntArray(confCount) { rnd.nextInt(LightColors.size) }
    val confSize = FloatArray(confCount) { 3.2f + rnd.nextFloat() * 3f } // dp

    // Bentuk satuan (radius 1) yang dibuat sekali: bintang lima sudut dan satu sinar tipis, diskalakan saat digambar.
    val starPath = Path().apply {
        for (i in 0 until 10) {
            val r = if (i % 2 == 0) 1f else 0.45f
            val a = (-PI / 2.0 + i * PI / 5.0)
            val x = (cos(a) * r).toFloat()
            val y = (sin(a) * r).toFloat()
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }
    val rayPath = Path().apply {
        moveTo(0f, 0f)
        lineTo(1f, -0.035f)
        lineTo(1f, 0.035f)
        close()
    }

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

        // 1) Sapaan, huruf demi huruf.
        GreetingLockup(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 24.dp),
            time = { time.floatValue }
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

/** Memecah teks menjadi huruf yang terlihat (gugus karakter utuh), supaya aksara bertanda baca gabungan seperti Thai tidak rusak. */
private fun splitGraphemes(text: String): List<String> {
    val it = BreakIterator.getCharacterInstance()
    it.setText(text)
    val out = ArrayList<String>()
    var start = it.first()
    var end = it.next()
    while (end != BreakIterator.DONE) {
        out.add(text.substring(start, end))
        start = end
        end = it.next()
    }
    return out
}

/**
 * Sapaan huruf demi huruf: tiap huruf naik dan membesar dengan sedikit memantul, berurutan dari kiri ke kanan, warnanya
 * bergradasi dari krem ke emas. Bila sapaannya (sudah diterjemahkan) dua kata, kata pertama dibuat lebih kecil di atas.
 * Saat akor penutup berbunyi seluruh sapaan berdenyut, lalu naik dan menghilang. Semua gerak dibaca saat menggambar.
 */
@Composable
private fun GreetingLockup(modifier: Modifier, time: () -> Float) {
    // Membaca versi bahasa supaya sapaan ikut berganti bila bahasa diganti
    Tr.version.intValue
    val greeting = Tr.t("Merry Christmas")
    val words = remember(greeting) {
        greeting.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.map { splitGraphemes(it) }
    }
    val total = words.sumOf { it.size }.coerceAtLeast(1)
    val longest = words.maxOfOrNull { it.size } ?: 1
    // Perkiraan lebar ~0,62 x ukuran huruf: dijaga muat di layar sempit
    val bigSp = min(54f, 480f / longest)
    val step = min(0.12f, 1.3f / total)
    var index = 0
    Column(
        modifier = modifier.graphicsLayer {
            compositingStrategy = CompositingStrategy.ModulateAlpha
            val t = time()
            val outP = smooth(ramp(t, T_GREET_OUT, T_GREET_OUT_END))
            alpha = 1f - outP
            val pulse = 1f + 0.05f * sin(PI.toFloat() * ramp(t, T_CHORD, T_CHORD + 0.3f))
            scaleX = pulse
            scaleY = pulse
            translationY = -outP * 28.dp.toPx()
        },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        words.forEachIndexed { wordIndex, letters ->
            val sp = if (words.size == 2 && wordIndex == 0) bigSp * 0.62f else bigSp
            Row {
                letters.forEach { letter ->
                    val i = index++
                    val begin = T_LETTER_START + i * step
                    androidx.compose.material3.Text(
                        text = letter,
                        modifier = Modifier.graphicsLayer {
                            compositingStrategy = CompositingStrategy.ModulateAlpha
                            val p = ramp(time(), begin, begin + T_LETTER_ANIM)
                            val b = backOut(p)
                            alpha = smooth(p)
                            translationY = (1f - b) * 26.dp.toPx()
                            val sc = 0.55f + 0.45f * b
                            scaleX = sc
                            scaleY = sc
                        },
                        color = lerp(Color(0xFFFFF1C9), Gold, if (total > 1) i / (total - 1f) else 0f),
                        fontSize = sp.sp,
                        fontWeight = FontWeight.ExtraBold,
                        style = TextStyle(fontFamily = AmberFonts.family, shadow = Shadow(color = Color(0xCCFFB347), offset = Offset.Zero, blurRadius = 24f))
                    )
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

    // Kilat hangat saat akor penutup berbunyi.
    if (t >= T_CHORD && t < T_CHORD + 0.6f) {
        glow(glows[1], w / 2f, h / 2f, min(w, h) * 1.5f, 0.38f * (1f - (t - T_CHORD) / 0.6f))
    }
    drawGlint(t, glows)

    // Bokeh besar yang kabur di belakang salju.
    val bokehFade = smooth(ramp(t, 0.2f, 1.2f))
    for (i in 0 until p.bokehCount) {
        val fall = (t * p.bokehSpeed[i] + p.bokehPhase[i]) % 1f
        val size = p.bokehSize[i] * u
        val y = fall * (h + size * 2f) - size
        val x = p.bokehX[i] * w + sin(t * 0.3f + p.bokehPhase[i] * 6.28f) * 18f * u
        glow(glows[3], x, y, size, 0.13f * bokehFade)
    }

    // Salju turun pelan sepanjang sambutan.
    val fade = smooth(ramp(t, 0.1f, 0.8f))
    for (i in 0 until p.flakeCount) {
        val fall = (t * p.flakeSpeed[i] + p.flakePhase[i]) % 1f
        val y = fall * (h + 24f * u) - 12f * u
        val x = p.flakeX[i] * w + sin(t * 0.8f + p.flakePhase[i] * 6.28f) * 12f * u
        drawCircle(Color.White, radius = p.flakeSize[i] * u, center = Offset(x, y), alpha = (0.35f + 0.4f * p.flakePhase[i]) * fade)
    }

    drawGarland(t, glows)
    drawBaubles(t)
}

private val GarlandWire = Color(0xFF78A078)

/** Rangkaian lampu berkelip di tepi atas: jatuh masuk dari atas dengan sedikit memantul, lalu berkedip bergantian. */
private fun DrawScope.drawGarland(t: Float, glows: Array<ImageBitmap>) {
    val appear = ramp(t, 0.15f, 0.85f)
    if (appear <= 0f) return
    val u = density
    val w = size.width
    val sag = 24f * u
    val top = -2f * u - (1f - backOut(appear)) * 50f * u
    val swags = 2
    val perSwag = 7
    val wire = Path()
    for (sw in 0 until swags) {
        val x0 = w * sw / swags
        val x1 = w * (sw + 1) / swags
        wire.moveTo(x0, top)
        wire.quadraticTo((x0 + x1) / 2f, top + sag * 2f, x1, top)
    }
    drawPath(wire, GarlandWire.copy(alpha = 0.65f * smooth(appear)), style = Stroke(1.5f * u, cap = StrokeCap.Round))
    val glows5 = glows
    for (sw in 0 until swags) {
        val x0 = w * sw / swags
        val x1 = w * (sw + 1) / swags
        for (b in 0 until perSwag) {
            val q = (b + 1f) / (perSwag + 1f)
            val x = x0 + (x1 - x0) * q
            val y = 2f * q * (1f - q) * (sag * 2f) + top * ((1f - q) * (1f - q) + q * q)
            val k = sw * perSwag + b
            val ci = k % LightColors.size
            val twinkle = 0.5f + 0.5f * sin(t * 2.6f + k * 1.3f)
            glow(glows5[ci], x, y + 6f * u, 30f * u, (0.35f + 0.55f * twinkle) * appear)
            drawOval(
                color = LightColors[ci],
                topLeft = Offset(x - 2.6f * u, y + 1.5f * u),
                size = Size(5.2f * u, 7.5f * u),
                alpha = (0.75f + 0.25f * twinkle) * appear
            )
            drawRect(GarlandWire, topLeft = Offset(x - 1.2f * u, y), size = Size(2.4f * u, 2f * u), alpha = appear)
        }
    }
}

private val BaubleColors = arrayOf(Color(0xFFE63946), Color(0xFFFFD166), Color(0xFF6EC1FF), Color(0xFFE63946))

/** Empat bola Natal yang menjuntai dari atas dan berayun pelan: ayunan awalnya besar lalu mereda menjadi goyangan kecil. */
private fun DrawScope.drawBaubles(t: Float) {
    val appear = ramp(t, 0.25f, 0.95f)
    if (appear <= 0f) return
    val u = density
    val w = size.width
    val xs = floatArrayOf(0.10f, 0.27f, 0.73f, 0.90f)
    val lengths = floatArrayOf(58f, 92f, 78f, 108f)
    val radius = 12.5f * u
    val topY = -(1f - backOut(appear)) * 90f * u
    val settle = (t - 0.45f).coerceAtLeast(0f)
    for (i in xs.indices) {
        val px = xs[i] * w
        val swing = (13f * exp(-settle * 0.5f) + 3.5f) * sin(t * 1.7f + i * 1.1f)
        val len = lengths[i] * u
        val color = BaubleColors[i]
        rotate(degrees = swing, pivot = Offset(px, topY)) {
            drawLine(GarlandWire, Offset(px, topY), Offset(px, topY + len), strokeWidth = 1.2f * u, alpha = appear)
            drawRect(GoldDeep, topLeft = Offset(px - 3.2f * u, topY + len - 2f * u), size = Size(6.4f * u, 5f * u), alpha = appear)
            val c = Offset(px, topY + len + radius * 0.8f)
            drawCircle(color, radius = radius, center = c, alpha = appear)
            // Sisi bawah lebih gelap, sorot di kiri atas, dan pita emas di tengah
            drawCircle(Color.Black, radius = radius, center = Offset(c.x + 1.5f * u, c.y + 2.5f * u), alpha = 0.18f * appear)
            drawCircle(color, radius = radius * 0.92f, center = c, alpha = appear)
            drawLine(Gold, Offset(c.x - radius * 0.95f, c.y + 1f * u), Offset(c.x + radius * 0.95f, c.y + 1f * u), strokeWidth = 2.2f * u, alpha = 0.85f * appear)
            drawCircle(Color.White, radius = radius * 0.22f, center = Offset(c.x - radius * 0.38f, c.y - radius * 0.42f), alpha = 0.7f * appear)
        }
    }
}

/** Kilau empat sudut yang menyapu sapaan dari kiri ke kanan sebelum akor penutup. */
private fun DrawScope.drawGlint(t: Float, glows: Array<ImageBitmap>) {
    val p = ramp(t, T_GLINT, T_GLINT_END)
    if (p <= 0f || p >= 1f) return
    val u = density
    val w = size.width
    val h = size.height
    val rx = min(w * 0.42f, 210f * u)
    val x = w / 2f - rx + 2f * rx * smooth(p)
    val y = h / 2f + 12f * u
    val a = sin(PI.toFloat() * p)
    glow(glows[1], x, y, 130f * u, 0.55f * a)
    drawLine(Color.White, Offset(x - 38f * u, y), Offset(x + 38f * u, y), strokeWidth = 1.6f * u, cap = StrokeCap.Round, alpha = a)
    drawLine(Color.White, Offset(x, y - 24f * u), Offset(x, y + 24f * u), strokeWidth = 1.6f * u, cap = StrokeCap.Round, alpha = a)
}

/**
 * Hadiah berpita di lingkaran bercahaya: bergoyang sebentar, lalu tutupnya terlempar dan berputar, bintang emas naik
 * dari dalam kotak, sinar berputar menyala di belakang, dan cincin, kilau, serta konfeti Natal berhamburan.
 */
private fun DrawScope.drawUnlockBadge(t: Float, glows: Array<ImageBitmap>, p: WelcomeParticles) {
    val u = density
    val cx = size.width / 2f
    val cy = size.height / 2f
    val center = Offset(cx, cy)

    val burst = ramp(t, T_BURST, T_BURST + 1.0f)
    val halo = 0.30f * (0.6f + 0.4f * sin(t * 2f)) + 0.35f * (1f - burst) * (if (t >= T_BURST) 1f else 0f)
    glow(glows[1], cx, cy, 190f * u, halo.coerceIn(0f, 1f))

    // Sinar berputar di belakang lingkaran: tipis sebelum dibuka, menyala saat dibuka, lalu mereda.
    val env = if (t >= T_BURST) exp(-(t - T_BURST) * 0.9f) else 0f
    val rayAlpha = 0.06f + 0.20f * env
    translate(left = cx, top = cy) {
        val spin = t * 14f
        for (i in 0 until 12) {
            rotate(degrees = spin + i * 30f, pivot = Offset.Zero) {
                scale(scaleX = 150f * u, scaleY = 150f * u, pivot = Offset.Zero) {
                    drawPath(p.rayPath, Gold, alpha = rayAlpha)
                }
            }
        }
    }

    drawCircle(Color(0xFF101830), radius = 46f * u, center = center)
    drawCircle(Gold, radius = 46f * u, center = center, style = Stroke(2.5f * u), alpha = 0.9f)

    // Hadiah.
    val red = Color(0xFFD62839)
    val redDeep = Color(0xFFA81E2B)
    val redLid = Color(0xFFE63946)
    val bodyW = 38f * u
    val bodyH = 24f * u
    val bodyTop = cy + 4f * u
    val bodyLeft = cx - bodyW / 2f
    val lidW = 44f * u
    val lidH = 10f * u
    val lidTop = bodyTop - lidH + 2f * u
    val corner = CornerRadius(3f * u)

    // Bergoyang sebentar sebelum dibuka, lalu tutupnya terlempar.
    val shakeP = ramp(t, T_LOCK_OPEN - 0.05f, T_BURST)
    val shake = if (shakeP > 0f && shakeP < 1f) 7f * sin(shakeP * 6f * PI.toFloat()) * (1f - 0.3f * shakeP) else 0f
    val pop = ramp(t, T_BURST - 0.02f, T_BURST + 0.45f)
    val popE = easeOut(pop)
    val lidFade = 1f - smooth(ramp(pop, 0.55f, 1f))

    rotate(degrees = shake, pivot = Offset(cx, bodyTop + bodyH)) {
        drawRoundRect(red, topLeft = Offset(bodyLeft, bodyTop), size = Size(bodyW, bodyH), cornerRadius = corner)
        drawRoundRect(
            redDeep,
            topLeft = Offset(bodyLeft, bodyTop + bodyH * 0.62f),
            size = Size(bodyW, bodyH * 0.38f),
            cornerRadius = corner
        )
        drawRect(Gold, topLeft = Offset(cx - 3.5f * u, bodyTop), size = Size(7f * u, bodyH))
        if (pop > 0f) {
            // Mulut kotak yang terbuka dan cahaya yang tumpah dari dalamnya
            drawOval(Color(0xFF3A0B12), topLeft = Offset(bodyLeft + 2f * u, bodyTop - 3f * u), size = Size(bodyW - 4f * u, 7f * u), alpha = popE)
            glow(glows[1], cx, bodyTop, (70f + 50f * popE) * u, 0.85f * popE * (0.5f + 0.5f * env))
        }
        if (lidFade > 0f) {
            translate(top = -42f * u * popE) {
                rotate(degrees = -22f * popE, pivot = Offset(cx, lidTop + lidH / 2f)) {
                    drawRoundRect(redLid, topLeft = Offset(cx - lidW / 2f, lidTop), size = Size(lidW, lidH), cornerRadius = corner, alpha = lidFade)
                    drawRect(Gold, topLeft = Offset(cx - 3.5f * u, lidTop), size = Size(7f * u, lidH), alpha = lidFade)
                    // Pita: dua gelung dan simpul
                    val bowY = lidTop - 2.5f * u
                    for (side in intArrayOf(-1, 1)) {
                        val loopX = cx + side * 6f * u
                        rotate(degrees = -side * 25f, pivot = Offset(loopX, bowY)) {
                            drawOval(Gold, topLeft = Offset(loopX - 6.5f * u, bowY - 4f * u), size = Size(13f * u, 8f * u), alpha = lidFade)
                            drawOval(GoldDeep, topLeft = Offset(loopX - 3.8f * u, bowY - 2.2f * u), size = Size(7.6f * u, 4.4f * u), alpha = lidFade)
                        }
                    }
                    drawCircle(GoldDeep, radius = 3.2f * u, center = Offset(cx, bowY), alpha = lidFade)
                }
            }
        }
    }

    // Bintang emas naik dari dalam kotak lalu berdenyut pelan.
    val starP = ramp(t, T_BURST + 0.05f, T_BURST + 0.65f)
    if (starP > 0f) {
        val e = easeOut(starP)
        val from = bodyTop + 2f * u
        val to = cy - 28f * u
        val sy = from + (to - from) * e + (if (starP >= 1f) sin(t * 3f) * 1.2f * u else 0f)
        val sc = (6f + 6f * backOut(starP)) * u * (1f + 0.07f * sin(t * 5f))
        glow(glows[1], cx, sy, 64f * u, 0.9f * smooth(starP))
        translate(left = cx, top = sy) {
            rotate(degrees = (t - T_BURST) * 35f, pivot = Offset.Zero) {
                scale(scaleX = sc, scaleY = sc, pivot = Offset.Zero) { drawPath(p.starPath, Gold) }
                scale(scaleX = sc * 0.55f, scaleY = sc * 0.55f, pivot = Offset.Zero) { drawPath(p.starPath, Color(0xFFFFF6D8)) }
            }
        }
    }

    // Ledakan saat terbuka: cincin dan kilau.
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

    // Konfeti Natal: menyembur ke atas, melambat, lalu jatuh sambil berputar.
    val tau = t - (T_BURST + 0.03f)
    if (tau > 0f && tau < 1.8f) {
        val fade = 1f - smooth(ramp(tau, 1.1f, 1.8f))
        for (i in 0 until p.confCount) {
            val a = p.confAngle[i]
            val dist = p.confSpeed[i] * (1f - exp(-2.2f * tau)) / 2.2f * u
            val x = cx + cos(a) * dist
            val y = cy + sin(a) * dist + 0.5f * 240f * tau * tau * u
            val sz = p.confSize[i] * u
            rotate(degrees = p.confSpin[i] * tau, pivot = Offset(x, y)) {
                drawRect(
                    LightColors[p.confColor[i]],
                    topLeft = Offset(x - sz / 2f, y - sz * 0.85f),
                    size = Size(sz, sz * 1.7f),
                    alpha = fade
                )
            }
        }
    }
}
