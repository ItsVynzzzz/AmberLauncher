package com.israadev.nuxlauncher.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.israadev.nuxlauncher.core.panel.PanelItem
import com.israadev.nuxlauncher.core.panel.PanelRect
import com.israadev.nuxlauncher.ui.components.clickable
import com.israadev.nuxlauncher.ui.i18n.Text
import com.israadev.nuxlauncher.ui.theme.AmberUi
import com.israadev.nuxlauncher.ui.theme.NuxColors

/** Elemen yang bisa dipegang di mode atur tata letak, beserta kotaknya sekarang (dp). */
internal class PanelHandle(val item: PanelItem, val rect: PanelRect)

/**
 * Lapisan mode "Atur tata letak" di atas Home Panel: menahan semua sentuhan (tombol di bawahnya tidak ikut terpencet),
 * memberi bingkai yang bisa digeser pada tiap elemen, dan bilah kecil untuk ukuran, grid, miring, reset, dan selesai.
 */
@Composable
internal fun PanelEditor(
    handles: List<PanelHandle>,
    selected: PanelItem?,
    onSelect: (PanelItem?) -> Unit,
    scalePercent: Int?,
    tilt: Boolean,
    grid: Boolean,
    screenHeight: Float,
    onMove: (item: PanelItem, size: PanelRect, centerX: Float, centerY: Float) -> Unit,
    onMoveEnd: () -> Unit,
    onResize: (steps: Int) -> Unit,
    onToggleTilt: () -> Unit,
    onToggleGrid: () -> Unit,
    onReset: () -> Unit,
    onDone: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NuxColors.Ink.copy(alpha = 0.30f))
            .pointerInput(Unit) { detectTapGestures { onSelect(null) } }
    ) {
        if (grid) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val step = PANEL_GRID_DP.dp.toPx()
                val line = Color.White.copy(alpha = 0.10f)
                var x = step
                while (x < size.width) {
                    drawLine(line, Offset(x, 0f), Offset(x, size.height))
                    x += step
                }
                var y = step
                while (y < size.height) {
                    drawLine(line, Offset(0f, y), Offset(size.width, y))
                    y += step
                }
            }
        }

        for (handle in handles) {
            key(handle.item) {
                val rect by rememberUpdatedState(handle.rect)
                val move by rememberUpdatedState(onMove)
                val moveEnd by rememberUpdatedState(onMoveEnd)
                val select by rememberUpdatedState(onSelect)
                // Posisi jari tanpa tempelan grid, supaya geseran kecil tidak hilang dibulatkan
                val drag = remember { FloatArray(2) }
                val active = selected == handle.item
                val shape = RoundedCornerShape(14.dp)
                Box(
                    modifier = Modifier
                        .panelPlace(handle.rect)
                        .clip(shape)
                        .background(Color.White.copy(alpha = if (active) 0.12f else 0f))
                        .border(
                            if (active) 2.5.dp else 1.dp,
                            if (active) AmberUi.AccentSoft else Color.White.copy(alpha = 0.55f),
                            shape
                        )
                        .pointerInput(Unit) { detectTapGestures { select(handle.item) } }
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = {
                                    select(handle.item)
                                    drag[0] = rect.centerX
                                    drag[1] = rect.centerY
                                },
                                onDragEnd = { moveEnd() },
                                onDragCancel = { moveEnd() }
                            ) { change, amount ->
                                change.consume()
                                drag[0] += amount.x.toDp().value
                                drag[1] += amount.y.toDp().value
                                move(handle.item, rect, drag[0], drag[1])
                            }
                        }
                )
            }
        }

        // Bilah pindah ke bawah bila elemen terpilih ada di atas, supaya tidak menutupi yang sedang diatur
        var barAtBottom by remember { mutableStateOf(false) }
        handles.firstOrNull { it.item == selected }?.let {
            if (it.rect.centerY < screenHeight * 0.42f) barAtBottom = true
            else if (it.rect.centerY > screenHeight * 0.58f) barAtBottom = false
        }
        var confirmReset by remember(selected) { mutableStateOf(false) }
        Row(
            modifier = Modifier
                .align(if (barAtBottom) Alignment.BottomCenter else Alignment.TopCenter)
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .height(48.dp)
                .clip(CircleShape)
                .background(NuxColors.Ink.copy(alpha = 0.92f))
                .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                // Sentuhan di bilah tidak diteruskan ke lapisan di bawahnya
                .pointerInput(Unit) { detectTapGestures { } }
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = selected?.label ?: "Geser untuk memindahkan",
                color = AmberUi.Text,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 8.dp).widthIn(max = 180.dp)
            )
            if (scalePercent != null) {
                BarButton("−", onClick = { onResize(-1) })
                Text(text = "$scalePercent%", color = AmberUi.Text, fontSize = 13.sp, maxLines = 1)
                BarButton("+", onClick = { onResize(1) })
            }
            BarButton("Grid", on = grid, onClick = onToggleGrid)
            BarButton(if (tilt) "Miring" else "Lurus", on = tilt, onClick = onToggleTilt)
            // Dua ketukan, supaya susunan yang sudah dibuat tidak hilang karena salah pencet
            BarButton(if (confirmReset) "Yakin reset?" else "Reset") {
                if (confirmReset) onReset()
                confirmReset = !confirmReset
            }
            BarButton("Selesai", on = true, onClick = onDone)
        }
    }
}

@Composable
private fun BarButton(label: String, on: Boolean = false, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .height(34.dp)
            .widthIn(min = 34.dp)
            .clip(CircleShape)
            .background(if (on) AmberUi.Accent else Color.White.copy(alpha = 0.10f))
            .clickable { onClick() }
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}
