package com.israadev.nuxlauncher.ui.screens

import android.graphics.Bitmap
import android.graphics.LightingColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.israadev.nuxlauncher.core.models.UserAccount
import com.israadev.nuxlauncher.core.skin.SkinActor
import com.israadev.nuxlauncher.core.skin.SkinMove
import com.israadev.nuxlauncher.core.skin.SkinQuad
import com.israadev.nuxlauncher.core.skin.SkinRig
import com.israadev.nuxlauncher.core.skin.SkinTouch
import com.israadev.nuxlauncher.ui.components.LocalAmberMotion
import com.israadev.nuxlauncher.ui.components.FigureAnchor
import com.israadev.nuxlauncher.ui.components.NAMETAG_RESERVE_UNITS
import com.israadev.nuxlauncher.ui.components.NametagAboveHead
import com.israadev.nuxlauncher.ui.components.NametagStyle
import com.israadev.nuxlauncher.ui.components.rememberIsResumed
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

/** Letak figur di kanvas: piksel layar per piksel skin, tengah, garis tanah, dan tinggi kepala. */
private class Stage(width: Float, height: Float, tagUnits: Float = 0f) {
    // [tagUnits] = ruang di atas kepala untuk nametag, dalam unit figur (piksel skin); 0 = figur memakai seluruh tinggi
    val unit = minOf(width / 17.2f, height / (33.2f + tagUnits))
    val centerX = width / 2f
    val ground = (height + tagUnits * unit + 32f * unit) / 2f
    val headY = ground - 28f * unit
    /** Puncak topi (topi menggembung 0,5 piksel di atas kepala). */
    val hatTop = ground - 32.5f * unit
}

/**
 * Karakter hidup di Home Panel: skin akun aktif yang bergerak sendiri ([SkinActor]), digambar langsung di Canvas.
 * Ketuk kepala, badan, atau kaki untuk reaksi (tiga ketukan cepat = berputar), geser untuk memutar, dan kepalanya
 * mengikuti [finger] (posisi jari di root). Bersorak saat [cheering], mengangguk saat [instanceKey] berganti.
 * Hemat daya: 30 fps hanya menggambar ulang lapisan ini, berhenti saat aplikasi di belakang, dan tidak bergerak
 * sendiri bila gerak antarmuka dimatikan atau Penghemat Baterai menyala.
 * Bila [nametag] berisi nama, labelnya berdiri diam di atas kepala (figur disisakan ruang di atas untuk itu).
 */
@Composable
internal fun LivingSkin(
    account: UserAccount,
    finger: State<Offset?>,
    cheering: Boolean,
    instanceKey: String?,
    modifier: Modifier = Modifier,
    nametag: String? = null,
    nametagStyle: NametagStyle = NametagStyle()
) {
    val textures = rememberSkinTextures(account, forHome = true)
    val skin = textures.skin
    if (skin == null) {
        Box(modifier = modifier)
        return
    }

    val motion = LocalAmberMotion.current
    val resumed = rememberIsResumed()
    val actor = remember(account.id) { SkinActor(restYaw = 0.12f) }
    val pokes = remember(actor) { Channel<Unit>(Channel.CONFLATED) }
    // Dibaca hanya saat menggambar: tiap frame cukup gambar ulang, tanpa komposisi ulang
    val frame = remember { mutableIntStateOf(0) }
    var position by remember { mutableStateOf(Offset.Zero) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var shownInstance by remember(actor) { mutableStateOf(instanceKey) }
    val tagName = nametag?.takeIf { it.isNotBlank() }
    val tagUnitsNow = if (tagName != null) NAMETAG_RESERVE_UNITS * nametagStyle.scale else 0f
    // Dibaca di dalam lambda sentuhan dan gambar, jadi menyalakan atau mematikan label langsung berlaku
    val tagUnits = rememberUpdatedState(tagUnitsNow)

    LaunchedEffect(actor, motion, resumed) {
        if (!resumed) return@LaunchedEffect
        var last = SystemClock.uptimeMillis()
        var busy = true
        while (true) {
            // Tanpa gerak diam, tunggu sentuhan berikutnya begitu reaksinya selesai
            if (!motion && !busy) {
                pokes.receive()
                last = SystemClock.uptimeMillis()
            }
            // Tertidur: napasnya sangat pelan, jadi sekitar 7 frame per detik sudah mulus dan GPU HP lemah tidak terbebani
            delay(if (actor.sleeping) 140L else 33L)
            val now = SystemClock.uptimeMillis()
            busy = actor.update(((now - last) / 1000f).coerceAtMost(0.1f), idle = motion)
            last = now
            frame.intValue++
        }
    }

    // Menyapa saat Home tampil
    LaunchedEffect(actor) {
        if (motion) {
            delay(600L)
            actor.play(SkinMove.WAVE)
            pokes.trySend(Unit)
        }
    }
    LaunchedEffect(actor, cheering) {
        if (cheering) {
            actor.play(SkinMove.CHEER)
            pokes.trySend(Unit)
        }
    }
    LaunchedEffect(actor, instanceKey) {
        if (instanceKey != shownInstance) {
            shownInstance = instanceKey
            actor.play(SkinMove.NOD)
            pokes.trySend(Unit)
        }
    }
    LaunchedEffect(actor) {
        snapshotFlow { finger.value }.collect { point ->
            val stage = Stage(canvasSize.width.toFloat(), canvasSize.height.toFloat(), tagUnits.value)
            if (point != null && stage.unit > 0f) {
                actor.lookAt(
                    (point.x - position.x - stage.centerX) / stage.unit,
                    (point.y - position.y - stage.headY) / stage.unit
                )
            } else {
                actor.stopLooking()
            }
            pokes.trySend(Unit)
        }
    }

    val bitmap = remember(skin) { skin.asAndroidBitmap() }
    val cape = remember(textures.cape) { textures.cape?.asAndroidBitmap() }
    val painter = remember { QuadPainter() }

    Box(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 6.dp)
                .onGloballyPositioned {
                    position = it.positionInRoot()
                    canvasSize = it.size
                }
                .pointerInput(actor) {
                    detectTapGestures(onTap = { at ->
                        val stage = Stage(size.width.toFloat(), size.height.toFloat(), tagUnits.value)
                        val x = (at.x - stage.centerX) / stage.unit
                        val y = (stage.ground - at.y) / stage.unit
                        // Ketukan di ruang kosong sekitar figur diabaikan
                        if (abs(x) <= 10f && y in 0f..35f) {
                            actor.tap(
                                when {
                                    y >= 24f -> SkinTouch.HEAD
                                    y >= 12f -> SkinTouch.BODY
                                    else -> SkinTouch.LEGS
                                }
                            )
                            pokes.trySend(Unit)
                        }
                    })
                }
                .pointerInput(actor) {
                    detectHorizontalDragGestures { _, dragX ->
                        actor.drag(dragX * 0.012f)
                        pokes.trySend(Unit)
                    }
                }
                .graphicsLayer()
        ) {
            // Membaca penghitung frame di sini membuat kanvas digambar ulang tiap frame
            if (frame.intValue < 0) return@Canvas
            val stage = Stage(size.width, size.height, tagUnits.value)
            if (stage.unit <= 0f) return@Canvas
            val pose = actor.pose

            // Bayangan di bawah kaki, mengecil saat melompat
            val half = 6f * stage.unit * (1f - pose.bob * 0.06f)
            drawOval(
                color = Color.Black.copy(alpha = 0.32f),
                topLeft = Offset(stage.centerX - half, stage.ground - stage.unit * 0.3f),
                size = Size(half * 2f, stage.unit * 1.3f)
            )

            val legacy = bitmap.height * 2 <= bitmap.width
            val quads = SkinRig.build(pose, textures.slim, legacy, cape != null)
            drawIntoCanvas { painter.draw(it.nativeCanvas, bitmap, cape, quads, stage) }
        }
        if (tagName != null) {
            NametagAboveHead(
                name = tagName,
                style = nametagStyle,
                inset = 6.dp,
                anchor = { w, h ->
                    val stage = Stage(w, h, tagUnits.value)
                    FigureAnchor(stage.hatTop, stage.unit)
                }
            )
        }
    }
}

/** Menggambar tiap sisi dengan matriks afin; objek gambarnya dipakai ulang antar frame. */
private class QuadPainter {
    private val matrix = Matrix()
    private val values = FloatArray(9).also { it[8] = 1f }
    private val source = Rect()
    private val target = RectF()
    private val shades = arrayOfNulls<LightingColorFilter>(33)
    private val paint = Paint().apply {
        isFilterBitmap = false
        isAntiAlias = false
    }

    fun draw(canvas: android.graphics.Canvas, skin: Bitmap, cape: Bitmap?, quads: List<SkinQuad>, stage: Stage) {
        for (q in quads) {
            val image = if (q.cape) cape ?: continue else skin
            // Tekstur HD diskalakan; 22x17 adalah format jubah lama
            val scale = (if (q.cape && image.width < 64) image.width / 22 else image.width / 64).coerceAtLeast(1)
            source.set(q.u * scale, q.v * scale, (q.u + q.w) * scale, (q.v + q.h) * scale)
            if (source.right > image.width || source.bottom > image.height) continue

            val width = source.width().toFloat()
            val height = source.height().toFloat()
            values[0] = q.ux * stage.unit / width
            values[1] = q.vx * stage.unit / height
            values[2] = stage.centerX + q.x * stage.unit
            values[3] = -q.uy * stage.unit / width
            values[4] = -q.vy * stage.unit / height
            values[5] = stage.ground - q.y * stage.unit
            matrix.setValues(values)

            // Dilebihkan sedikit supaya tidak muncul garis celah di antara sisi
            val bleedX = width * 0.6f / max(1f, hypot(q.ux, q.uy) * stage.unit)
            val bleedY = height * 0.6f / max(1f, hypot(q.vx, q.vy) * stage.unit)
            target.set(0f, 0f, width + bleedX, height + bleedY)

            val level = (q.shade * 32f).roundToInt().coerceIn(0, 32)
            paint.colorFilter = shades[level] ?: LightingColorFilter(
                android.graphics.Color.rgb(level * 255 / 32, level * 255 / 32, level * 255 / 32), 0
            ).also { shades[level] = it }

            val saved = canvas.save()
            canvas.concat(matrix)
            canvas.drawBitmap(image, source, target, paint)
            canvas.restoreToCount(saved)
        }
    }
}
