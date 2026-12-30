package com.israadev.nuxlauncher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/** Ruang di atas kepala figur (dp) yang disisakan untuk nametag: tinggi label ditambah celah ke topi. */
internal const val NAMETAG_RESERVE_DP = 24f

private const val NAMETAG_GAP_DP = 3f
private val NametagFill = Color.Black.copy(alpha = 0.45f)
private val NametagLine = Color.White.copy(alpha = 0.14f)

/**
 * Label nama pemain seperti di dalam game: kotak gelap transparan berisi nama putih. Nama pemain tampil apa adanya
 * (tidak diterjemahkan), satu baris, dan dipotong dengan "..." bila lebih lebar dari ruangnya.
 */
@Composable
internal fun PlayerNametag(name: String, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(4.dp)
    Text(
        text = name,
        color = Color.White,
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.2.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .background(NametagFill, shape)
            .border(1.dp, NametagLine, shape)
            .padding(horizontal = 7.dp, vertical = 2.dp)
    )
}

/**
 * Menaruh [PlayerNametag] rata tengah tepat di atas puncak kepala figur. [headTop] menerima lebar dan tinggi area
 * gambar figur (piksel, di luar [inset] atas dan bawah) dan mengembalikan sumbu y puncak topi di area itu; rumusnya
 * harus sama dengan yang dipakai penggambar figur. Lapisan ini memenuhi ukuran induknya, tetapi tidak menangani
 * sentuhan dan hanya menaruh satu label, jadi geser dan ketuk pada figur di belakangnya tetap jalan.
 */
@Composable
internal fun NametagAboveHead(
    name: String,
    inset: Dp,
    headTop: (width: Float, height: Float) -> Float,
    modifier: Modifier = Modifier
) {
    Layout(
        content = { PlayerNametag(name) },
        modifier = modifier.fillMaxSize()
    ) { measurables, constraints ->
        val width = if (constraints.hasBoundedWidth) constraints.maxWidth else constraints.minWidth
        val height = if (constraints.hasBoundedHeight) constraints.maxHeight else constraints.minHeight
        val tag = measurables.first().measure(Constraints(maxWidth = width.coerceAtLeast(0)))
        val pad = inset.roundToPx()
        val gap = NAMETAG_GAP_DP.dp.roundToPx()
        val top = pad + headTop(width.toFloat(), (height - 2 * pad).coerceAtLeast(0).toFloat())
        val y = (top - gap - tag.height).roundToInt()
        layout(width, height) {
            tag.place((width - tag.width) / 2, y)
        }
    }
}
