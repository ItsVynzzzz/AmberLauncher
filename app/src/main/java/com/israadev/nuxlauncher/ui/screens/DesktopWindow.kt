package com.israadev.nuxlauncher.ui.screens

import com.israadev.nuxlauncher.ui.theme.amberOutline
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.israadev.nuxlauncher.ui.components.clickable
import com.israadev.nuxlauncher.ui.components.snowCap
import com.israadev.nuxlauncher.ui.i18n.Text
import com.israadev.nuxlauncher.ui.i18n.Tr
import com.israadev.nuxlauncher.ui.theme.AmberGlassKind
import com.israadev.nuxlauncher.ui.theme.AmberStyle
import com.israadev.nuxlauncher.ui.theme.AmberUi
import com.israadev.nuxlauncher.ui.theme.amberGlass
import kotlin.math.max
import kotlin.math.roundToInt

/*
 * Bahan bersama jendela melayang di Mode Desktop (Pengelola Tugas dan Pengaturan): penempatan yang dijepit ke layar,
 * urutan tumpukan (jendela yang terakhir disentuh ada di atas), bingkai, dan bilah judul.
 *
 * Soal gaya: bingkai, bilah judul, tombol, dan garis hanya memakai warna dari AmberUi (Warna UI, tepi panel, kepekatan
 * panel, aksen, dan gaya Liquid Glass di Pengaturan > Tampilan), jadi jendela ikut tampilan yang dipilih pengguna.
 * Tata letaknya sendiri tetap tata letak jendela PC, tidak mengikuti tata letak layar HP.
 */

internal val WindowTitleHeight = 38.dp

/**
 * Tempat satu jendela melayang. Ukuran dikecilkan bila layar tidak muat, dan posisi dijepit supaya jendela selalu
 * berada di atas taskbar dan di dalam layar. Posisi disimpan di [pos] milik pemanggil, jadi saat jendela dibuka lagi ia
 * muncul di tempat terakhirnya.
 *
 * @param z urutan tumpukan di antara jendela lain; yang lebih besar ada di atas.
 * @param onFocus dipanggil saat jendela disentuh (untuk menaikkan urutannya).
 * @param shift geseran awal dari tengah supaya dua jendela yang baru dibuka tidak menumpuk persis.
 */
@Composable
internal fun FloatingWindow(
    wantedWidth: Dp,
    wantedHeight: Dp,
    screenWidthPx: Float,
    areaHeightPx: Float,
    pos: MutableState<Offset?>,
    z: Float,
    onFocus: () -> Unit,
    shift: Dp = 0.dp,
    content: @Composable (width: Dp, height: Dp, onDrag: (Offset) -> Unit) -> Unit
) {
    val density = LocalDensity.current
    val winW = maxOf(0.dp, minOf(wantedWidth, with(density) { screenWidthPx.toDp() } - 16.dp))
    val winH = maxOf(0.dp, minOf(wantedHeight, with(density) { areaHeightPx.toDp() } - 16.dp))
    val winWPx = with(density) { winW.toPx() }
    val winHPx = with(density) { winH.toPx() }
    val maxX = max(0f, screenWidthPx - winWPx)
    val maxY = max(0f, areaHeightPx - winHPx)
    val shiftPx = with(density) { shift.toPx() }
    val start = pos.value ?: Offset(maxX / 2f + shiftPx, maxY / 2f + shiftPx)
    val px = start.x.coerceIn(0f, maxX)
    val py = start.y.coerceIn(0f, maxY)
    PopIn(
        origin = TransformOrigin.Center,
        modifier = Modifier
            .offset { IntOffset(px.roundToInt(), py.roundToInt()) }
            .zIndex(z)
            .onWindowPress(onFocus)
    ) {
        content(winW, winH) { delta ->
            // Dibaca dari state langsung (bukan dari px/py di atas) supaya beberapa gerakan sebelum
            // komposisi berikutnya tidak saling menimpa.
            val cur = pos.value ?: Offset(px, py)
            pos.value = Offset((cur.x + delta.x).coerceIn(0f, maxX), (cur.y + delta.y).coerceIn(0f, maxY))
        }
    }
}

/** Memberi tahu saat ada sentuhan di jendela tanpa menyerapnya, supaya tombol di dalamnya tetap bekerja normal. */
internal fun Modifier.onWindowPress(onPress: () -> Unit): Modifier = composed {
    val latest by rememberUpdatedState(onPress)
    pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            latest()
        }
    }
}

/**
 * Bingkai jendela. Gaya Liquid Glass memakai kaca yang tembus ke wallpaper; gaya lain memakai kartu pekat yang mengikuti
 * Warna UI dan kepekatan panel. Tepinya mengikuti saklar, kekuatan, dan warna tepi.
 */
@Composable
internal fun WindowFrame(
    width: Dp,
    height: Dp,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(14.dp)
    val liquid = AmberUi.style == AmberStyle.LIQUID
    Column(
        modifier = modifier
            .width(width)
            .height(height)
            .snowCap(cornerRadius = 14.dp, depth = 7.dp, seed = 3)
            .clip(shape)
            .then(
                if (liquid) {
                    Modifier.amberGlass(shape, AmberGlassKind.Panel)
                } else {
                    Modifier
                        .background(AmberUi.MenuCard, shape)
                        .amberOutline(shape)
                }
            )
            .blockPointer(),
        content = content
    )
}

/**
 * Bilah judul yang bisa diseret. [actions] tampil di kanan judul, tepat sebelum tombol tutup.
 */
@Composable
internal fun WindowTitleBar(
    icon: ImageVector,
    title: String,
    onClose: () -> Unit,
    onDrag: (Offset) -> Unit,
    actions: @Composable () -> Unit = {}
) {
    val moveBy by rememberUpdatedState(onDrag)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(WindowTitleHeight)
            .background(AmberUi.SurfaceRaised)
            .drawBehind {
                drawLine(
                    AmberUi.Border,
                    Offset(0f, size.height - 0.5f),
                    Offset(size.width, size.height - 0.5f),
                    1.dp.toPx()
                )
            }
            .pointerInput(Unit) {
                detectDragGestures { change, delta ->
                    change.consume()
                    moveBy(delta)
                }
            }
            .padding(start = 12.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = AmberUi.AccentSoft, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            text = title,
            color = AmberUi.Text,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.weight(1f)
        )
        actions()
        WindowControlButton(Icons.Outlined.Close, "Tutup", danger = true, onClick = onClose)
    }
}

/** Tombol kecil di bilah judul (layar penuh, tutup). Yang berbahaya (tutup) menyala merah saat disorot. */
@Composable
internal fun WindowControlButton(icon: ImageVector, description: String, danger: Boolean, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val shape = RoundedCornerShape(8.dp)
    val label = Tr.t(description)
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(shape)
            .background(
                when {
                    !hovered -> Color.Transparent
                    danger -> AmberUi.Danger.copy(alpha = 0.85f)
                    else -> AmberUi.SurfaceRaised
                },
                shape
            )
            .hoverable(interaction)
            .clickable(interactionSource = interaction, indication = null, onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon,
            contentDescription = label,
            tint = if (hovered && danger) Color.White else AmberUi.Text,
            modifier = Modifier.size(16.dp)
        )
    }
}
