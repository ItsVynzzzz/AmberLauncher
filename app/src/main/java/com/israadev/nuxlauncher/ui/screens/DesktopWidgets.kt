package com.israadev.nuxlauncher.ui.screens

import android.app.ActivityManager
import android.content.Context
import android.view.KeyEvent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text as RawText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.israadev.nuxlauncher.core.desktop.DesktopWidgetItem
import com.israadev.nuxlauncher.core.desktop.NowPlaying
import com.israadev.nuxlauncher.core.desktop.WidgetKind
import com.israadev.nuxlauncher.ui.components.clickable
import com.israadev.nuxlauncher.ui.components.rememberIsResumed
import com.israadev.nuxlauncher.ui.i18n.Tr
import com.israadev.nuxlauncher.ui.theme.AmberGlassKind
import com.israadev.nuxlauncher.ui.theme.AmberUi
import com.israadev.nuxlauncher.ui.theme.amberGlass
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.min
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

/*
 * Widget Mode Desktop: tanggal, jam, lagu yang diputar, dan info sistem. Semuanya digambar di dalam aplikasi sendiri,
 * tanpa izin dan tanpa animasi yang berjalan terus. Jam/tanggal berganti paling sering semenit sekali, RAM dan baterai
 * ikut jadwal taskbar, dan semuanya berhenti saat launcher tidak di depan. Widget hanya menggambar isinya; memindahkan,
 * mengganti latar, dan menghapusnya diatur DesktopScreen.
 */

/** Jumlah gaya latar widget. */
internal const val WidgetStyleCount = 6

private fun normStyle(style: Int): Int = ((style % WidgetStyleCount) + WidgetStyleCount) % WidgetStyleCount

private const val STYLE_GLASS = 3
private const val STYLE_PLAIN = 5

internal fun widgetStyleName(style: Int): String = when (normStyle(style)) {
    0 -> "Senja"
    1 -> "Aurora"
    2 -> "Malam"
    3 -> "Kaca"
    4 -> "Aksen"
    else -> "Polos"
}

internal fun widgetTypeName(type: String): String = when (type) {
    WidgetKind.DATE -> "Tanggal"
    WidgetKind.CLOCK -> "Jam"
    WidgetKind.MUSIC -> "Lagu diputar"
    else -> "Info sistem"
}

internal fun widgetTypeIcon(type: String): ImageVector = when (type) {
    WidgetKind.DATE -> Icons.Outlined.CalendarToday
    WidgetKind.CLOCK -> Icons.Outlined.Schedule
    WidgetKind.MUSIC -> Icons.Outlined.MusicNote
    else -> Icons.Outlined.Speed
}

// ---------------------------------------------------------------------------------------------------------------------
// Gerakan: klik, klik kanan, tahan, dan geser
// ---------------------------------------------------------------------------------------------------------------------

/**
 * Gerakan dasar benda di desktop (ikon dan widget), dipakai bersama:
 *  - lepas tanpa bergeser = [onTap] (waktu lepas dikirim supaya pemanggil bisa mengenali klik ganda),
 *  - klik kanan mouse, atau tahan jari lalu lepas tanpa bergeser = [onContext],
 *  - bergeser (mouse langsung, jari langsung atau sesudah tahan) = [onDragStart], lalu [onDrag] dengan selisih tiap gerak,
 *    lalu [onDragEnd] (true bila dibatalkan sistem).
 * [requireUnconsumed] true untuk widget: tombol di dalam widget (misalnya tombol lagu) yang sudah memakai sentuhan
 * itu tidak ikut memicu geser atau menu.
 */
@Composable
internal fun Modifier.desktopPress(
    requireUnconsumed: Boolean,
    onTap: (releaseUptimeMs: Long) -> Unit,
    onContext: (Offset) -> Unit,
    onDragStart: () -> Unit,
    onDrag: (Offset) -> Unit,
    onDragEnd: (cancelled: Boolean) -> Unit
): Modifier {
    val tap by rememberUpdatedState(onTap)
    val context by rememberUpdatedState(onContext)
    val dragStart by rememberUpdatedState(onDragStart)
    val dragMove by rememberUpdatedState(onDrag)
    val dragEnd by rememberUpdatedState(onDragEnd)
    val haptic = LocalHapticFeedback.current
    return pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = requireUnconsumed)
            val isMouse = down.type == PointerType.Mouse
            val secondary = isMouse && currentEvent.buttons.isSecondaryPressed
            down.consume()
            if (secondary) {
                waitForUpOrCancellation()
                context(down.position)
                return@awaitEachGesture
            }
            var over = Offset.Zero
            var moved: PointerInputChange? = null
            var longPressed = false
            if (isMouse) {
                moved = awaitTouchSlopOrCancellation(down.id) { change, amount ->
                    change.consume()
                    over = amount
                }
            } else {
                val finished = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                    moved = awaitTouchSlopOrCancellation(down.id) { change, amount ->
                        change.consume()
                        over = amount
                    }
                    true
                }
                longPressed = finished == null
                if (longPressed) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    moved = awaitTouchSlopOrCancellation(down.id) { change, amount ->
                        change.consume()
                        over = amount
                    }
                }
            }
            val start = moved
            if (start != null) {
                dragStart()
                dragMove(over)
                val completed = drag(start.id) { change ->
                    change.consume()
                    dragMove(change.positionChange())
                }
                dragEnd(!completed)
                return@awaitEachGesture
            }
            val last = currentEvent.changes.firstOrNull { it.id == down.id }
            val released = last != null && !last.pressed
            if (!released) return@awaitEachGesture
            if (longPressed) context(down.position) else tap(last!!.uptimeMillis)
        }
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// Latar dan bingkai widget
// ---------------------------------------------------------------------------------------------------------------------

private val WidgetShape = RoundedCornerShape(20.dp)

@Composable
private fun Modifier.widgetSurface(style: Int, shape: Shape): Modifier {
    val edge = Color.White.copy(alpha = 0.14f)
    return when (normStyle(style)) {
        0 -> this.clip(shape).background(
            Brush.verticalGradient(
                0f to Color(0xFF2B2A5C),
                0.55f to Color(0xFFB4457A),
                1f to Color(0xFFF2A65A)
            )
        ).border(1.dp, edge, shape)

        1 -> this.clip(shape).background(
            Brush.verticalGradient(
                0f to Color(0xFF0B2A3A),
                0.55f to Color(0xFF127C75),
                1f to Color(0xFF6FD3A8)
            )
        ).border(1.dp, edge, shape)

        2 -> this.clip(shape).background(
            Brush.verticalGradient(
                0f to Color(0xFF080C1F),
                0.6f to Color(0xFF1B2A5C),
                1f to Color(0xFF3F3F94)
            )
        ).border(1.dp, edge, shape)

        STYLE_GLASS -> this.amberGlass(shape, AmberGlassKind.Home)

        4 -> this.clip(shape).background(
            Brush.linearGradient(listOf(AmberUi.AccentDeep, AmberUi.Accent))
        ).border(1.dp, edge, shape)

        else -> this
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// Widget
// ---------------------------------------------------------------------------------------------------------------------

/** Isi satu widget; ukurannya ditentukan pemanggil lewat [modifier]. Isi menyesuaikan diri bila ukurannya lebih kecil. */
@Composable
internal fun DesktopWidget(item: DesktopWidgetItem, modifier: Modifier = Modifier) {
    val style = normStyle(item.style)
    val shadow: Shadow? = if (style == STYLE_GLASS || style == STYLE_PLAIN) LabelShadow else null
    BoxWithConstraints(modifier.widgetSurface(style, WidgetShape)) {
        val baseW = if (item.type == WidgetKind.SYSTEM) 168.dp else 256.dp
        val baseH = if (item.type == WidgetKind.MUSIC) 188.dp else 90.dp
        val k = min(maxWidth / baseW, maxHeight / baseH).coerceIn(0.55f, 1.3f)
        when (item.type) {
            WidgetKind.DATE -> DateWidget(k, shadow)
            WidgetKind.CLOCK -> ClockWidget(k, shadow)
            WidgetKind.MUSIC -> MusicWidget(k, shadow)
            else -> SystemWidget(k, shadow)
        }
    }
}

@Composable
private fun WText(
    text: String,
    size: TextUnit,
    weight: FontWeight,
    alpha: Float,
    spacing: TextUnit,
    shadow: Shadow?,
    modifier: Modifier = Modifier,
    align: TextAlign = TextAlign.Center,
    maxLines: Int = 1
) {
    RawText(
        text = text,
        modifier = modifier,
        color = Color.White.copy(alpha = alpha),
        fontSize = size,
        fontWeight = weight,
        letterSpacing = spacing,
        textAlign = align,
        maxLines = maxLines,
        softWrap = maxLines > 1,
        overflow = if (maxLines > 1) TextOverflow.Ellipsis else TextOverflow.Clip,
        style = LocalTextStyle.current.copy(shadow = shadow)
    )
}

/** Huruf latin (termasuk yang beraksen) enak diberi jarak antarhuruf; aksara lain (Thai, Mandarin) tidak. */
private fun isLatin(text: String): Boolean = text.all { it.code < 0x0250 }

private fun weekdayText(ms: Long, locale: Locale): String =
    SimpleDateFormat("EEEE", locale).format(Date(ms)).uppercase(locale)

private fun dateLine(ms: Long, locale: Locale): String {
    val text = if (locale.language == "en") SimpleDateFormat("d MMMM, yyyy", locale).format(Date(ms))
    else DateFormat.getDateInstance(DateFormat.LONG, locale).format(Date(ms))
    return text.uppercase(locale)
}

@Composable
private fun DateWidget(k: Float, shadow: Shadow?) {
    val now = rememberNowMinute()
    val locale = appLocale()
    val weekday = remember(now, locale) { weekdayText(now, locale) }
    val line = remember(now, locale) { dateLine(now, locale) }
    // Nama hari yang panjang diperkecil supaya tetap satu baris.
    val latin = isLatin(weekday)
    val len = weekday.length
    val size = when {
        len <= 8 -> 28f
        len <= 10 -> 23f
        else -> 18f
    }
    val gap = if (!latin) 0f else when {
        len <= 8 -> 8f
        len <= 10 -> 5f
        else -> 3f
    }
    Column(
        Modifier.fillMaxSize().padding(horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        WText(weekday, (size * k).sp, FontWeight.Light, 0.96f, (gap * k).sp, shadow)
        Spacer(Modifier.height((6 * k).dp))
        WText(line, (11 * k).sp, FontWeight.Medium, 0.85f, if (latin) (2 * k).sp else 0.sp, shadow)
    }
}

@Composable
private fun ClockWidget(k: Float, shadow: Shadow?) {
    val context = LocalContext.current
    val now = rememberNowMinute()
    val locale = appLocale()
    val time = remember(now, locale) { timeText(context, now) }
    val sub = remember(now, locale) {
        SimpleDateFormat("EEE d MMM", locale).format(Date(now)).uppercase(locale)
    }
    Column(
        Modifier.fillMaxSize().padding(horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        WText(time, (44 * k).sp, FontWeight.Light, 0.97f, (1 * k).sp, shadow)
        WText(sub, (11 * k).sp, FontWeight.Medium, 0.85f, if (isLatin(sub)) (2 * k).sp else 0.sp, shadow)
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// Lagu yang diputar
// ---------------------------------------------------------------------------------------------------------------------

private enum class MediaGlyph { Prev, Play, Pause, Next }

private fun DrawScope.drawGlyph(glyph: MediaGlyph, color: Color) {
    val w = size.width
    val h = size.height
    when (glyph) {
        MediaGlyph.Play -> {
            val p = Path().apply {
                moveTo(w * 0.16f, 0f)
                lineTo(w, h * 0.5f)
                lineTo(w * 0.16f, h)
                close()
            }
            drawPath(p, color)
        }

        MediaGlyph.Pause -> {
            drawRoundRect(color, Offset(w * 0.10f, 0f), Size(w * 0.30f, h), CornerRadius(w * 0.08f))
            drawRoundRect(color, Offset(w * 0.60f, 0f), Size(w * 0.30f, h), CornerRadius(w * 0.08f))
        }

        MediaGlyph.Next -> {
            val p = Path().apply {
                moveTo(0f, 0f)
                lineTo(w * 0.76f, h * 0.5f)
                lineTo(0f, h)
                close()
            }
            drawPath(p, color)
            drawRoundRect(color, Offset(w * 0.84f, 0f), Size(w * 0.16f, h), CornerRadius(w * 0.05f))
        }

        MediaGlyph.Prev -> {
            val p = Path().apply {
                moveTo(w, 0f)
                lineTo(w * 0.24f, h * 0.5f)
                lineTo(w, h)
                close()
            }
            drawPath(p, color)
            drawRoundRect(color, Offset(0f, 0f), Size(w * 0.16f, h), CornerRadius(w * 0.05f))
        }
    }
}

@Composable
private fun MediaButton(glyph: MediaGlyph, size: Dp, filled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .then(if (filled) Modifier.background(Color.White.copy(alpha = 0.92f)) else Modifier)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        val tint = if (filled) Color(0xFF16161B) else Color.White
        Canvas(Modifier.size(size * 0.40f)) { drawGlyph(glyph, tint) }
    }
}

@Composable
private fun MusicWidget(k: Float, shadow: Shadow?) {
    val context = LocalContext.current
    val resumed = rememberIsResumed()
    // Penerima siaran musik hanya aktif selama widget ini ada di desktop.
    DisposableEffect(Unit) {
        NowPlaying.acquire(context)
        onDispose { NowPlaying.release() }
    }
    LaunchedEffect(resumed) {
        if (!resumed) return@LaunchedEffect
        while (true) {
            NowPlaying.poll()
            delay(3000L)
        }
    }
    val np by NowPlaying.state.collectAsState()
    val locale = appLocale()

    val header = when {
        np.playing -> Tr.t("Sedang diputar")
        np.hasTrack -> Tr.t("Dijeda")
        else -> Tr.t("Pemutar musik")
    }.uppercase(locale)
    val title: String
    val sub: String
    when {
        np.hasTrack -> {
            title = np.title
            sub = np.artist.ifBlank { np.album }
        }

        np.audioActive -> {
            title = Tr.t("Ada audio diputar")
            sub = Tr.t("Pemutar ini tidak membagikan judul lagu")
        }

        else -> {
            title = Tr.t("Tidak ada lagu")
            sub = Tr.t("Putar lagu di pemutar musik")
        }
    }
    val showPause = np.playing || (!np.hasTrack && np.audioActive)

    Column(
        Modifier.fillMaxSize().padding(horizontal = (16 * k).dp, vertical = (14 * k).dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Outlined.MusicNote,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.8f),
                modifier = Modifier.size((14 * k).dp)
            )
            Spacer(Modifier.width((6 * k).dp))
            WText(header, (10 * k).sp, FontWeight.Medium, 0.75f, (1.5f * k).sp, shadow, align = TextAlign.Start)
        }
        Column(Modifier.fillMaxWidth()) {
            WText(title, (18 * k).sp, FontWeight.SemiBold, 0.97f, 0.sp, shadow, align = TextAlign.Start, maxLines = 2)
            if (sub.isNotBlank()) {
                Spacer(Modifier.height((2 * k).dp))
                WText(sub, (13 * k).sp, FontWeight.Normal, 0.78f, 0.sp, shadow, align = TextAlign.Start)
            }
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            MediaButton(MediaGlyph.Prev, (38 * k).dp, false) {
                NowPlaying.sendKey(context, KeyEvent.KEYCODE_MEDIA_PREVIOUS)
                NowPlaying.pollSoon()
            }
            MediaButton(if (showPause) MediaGlyph.Pause else MediaGlyph.Play, (46 * k).dp, true) {
                NowPlaying.sendKey(context, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                NowPlaying.pollSoon()
            }
            MediaButton(MediaGlyph.Next, (38 * k).dp, false) {
                NowPlaying.sendKey(context, KeyEvent.KEYCODE_MEDIA_NEXT)
                NowPlaying.pollSoon()
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// Info sistem
// ---------------------------------------------------------------------------------------------------------------------

private fun totalRamMb(context: Context): Int = try {
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    val info = ActivityManager.MemoryInfo()
    am.getMemoryInfo(info)
    (info.totalMem / (1024L * 1024L)).toInt()
} catch (_: Throwable) {
    0
}

@Composable
private fun MeterRow(label: String, value: String, fraction: Float, k: Float, shadow: Shadow?) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            WText(
                label, (10 * k).sp, FontWeight.Medium, 0.75f, (1 * k).sp, shadow,
                modifier = Modifier.weight(1f), align = TextAlign.Start
            )
            WText(value, (12 * k).sp, FontWeight.SemiBold, 0.95f, 0.sp, shadow, align = TextAlign.End)
        }
        Spacer(Modifier.height((4 * k).dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height((4 * k).dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.22f))
        ) {
            Box(
                Modifier
                    .fillMaxWidth(fraction.coerceIn(0.02f, 1f))
                    .height((4 * k).dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.9f))
            )
        }
    }
}

@Composable
private fun SystemWidget(k: Float, shadow: Shadow?) {
    val context = LocalContext.current.applicationContext
    val freeMb = rememberDesktopFreeRamMb()
    val battery = rememberBattery()
    val totalMb = remember { totalRamMb(context) }
    val freeFraction = if (totalMb > 0) freeMb.coerceIn(0, totalMb).toFloat() / totalMb else 0.5f
    val batteryText = if (battery.percent >= 0) {
        (if (battery.charging) "+ " else "") + battery.percent + "%"
    } else "-"
    Column(
        Modifier.fillMaxSize().padding(horizontal = (14 * k).dp, vertical = (10 * k).dp),
        verticalArrangement = Arrangement.SpaceEvenly
    ) {
        MeterRow(Tr.t("RAM bebas").uppercase(appLocale()), gbText(freeMb), freeFraction, k, shadow)
        MeterRow(
            Tr.t("Baterai").uppercase(appLocale()),
            batteryText,
            if (battery.percent >= 0) battery.percent / 100f else 0f,
            k,
            shadow
        )
    }
}
