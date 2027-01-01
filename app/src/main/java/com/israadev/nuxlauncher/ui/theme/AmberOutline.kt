package com.israadev.nuxlauncher.ui.theme

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Gaya garis tepi panel, kartu, dan tombol. */
enum class OutlineStyle(val id: String, val label: String) {
    LINE("line", "Garis tipis"),
    GLASS("glass", "Kaca"),
    GRADIENT("gradient", "Gradasi"),
    GLOW("glow", "Neon"),
    DOUBLE("double", "Ganda"),
    DASHED("dashed", "Putus-putus");

    companion object {
        fun fromId(id: String?): OutlineStyle = entries.firstOrNull { it.id == id } ?: LINE
    }
}

/**
 * Pengganti `.border(1.dp, AmberUi.Outline, shape)` yang mengikuti gaya, tebal, warna, dan kekuatan tepi
 * pilihan pengguna. Bila tepi dimatikan, warnanya transparan dan tidak ada yang digambar.
 * [style] hanya diisi untuk pratinjau di Pengaturan.
 */
fun Modifier.amberOutline(
    shape: Shape,
    strong: Boolean = false,
    base: Color? = null,
    width: Dp = 1.dp,
    style: OutlineStyle? = null
): Modifier = drawWithCache {
    val color = base ?: if (strong) AmberUi.OutlineStrong else AmberUi.Outline
    if (color.alpha == 0f || size.minDimension <= 0f) {
        return@drawWithCache onDrawWithContent { drawContent() }
    }
    val look = style ?: AmberUi.outlineStyle
    val strength = AmberUi.outlineStrength.coerceAtMost(1f)
    val thin = width.toPx() * AmberUi.outlineWidth
    val stroke = thin * when (look) {
        OutlineStyle.GLASS -> 1.4f
        OutlineStyle.GRADIENT -> 1.5f
        OutlineStyle.GLOW -> 1.3f
        else -> 1f
    }
    val tint = AmberUi.outlineTint ?: AmberUi.AccentSoft
    val brush: Brush = when (look) {
        OutlineStyle.GLASS -> {
            val lit = color.copy(alpha = (color.alpha * 2.8f).coerceAtMost(0.95f))
            val faint = color.copy(alpha = color.alpha * 0.3f)
            Brush.linearGradient(
                0f to lit,
                0.35f to faint,
                0.7f to faint,
                1f to color.copy(alpha = (color.alpha * 1.8f).coerceAtMost(0.8f)),
                start = Offset.Zero,
                end = Offset(size.width, size.height)
            )
        }
        OutlineStyle.GRADIENT -> Brush.linearGradient(listOf(tint, AmberUi.AccentEnd))
        OutlineStyle.GLOW -> SolidColor(tint)
        else -> SolidColor(color)
    }
    val alpha = if (look == OutlineStyle.GRADIENT || look == OutlineStyle.GLOW) 0.95f * strength else 1f
    val scope = this
    fun ring(inset: Float) = shape.createOutline(
        Size((size.width - inset * 2).coerceAtLeast(0f), (size.height - inset * 2).coerceAtLeast(0f)),
        layoutDirection,
        scope
    )
    val half = stroke / 2f
    val main = ring(half)
    val dash = if (look == OutlineStyle.DASHED) {
        PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))
    } else null
    val edge = if (look == OutlineStyle.GLOW) ring(0f) else null
    val clip = edge?.let { Path().apply { addOutline(it) } }
    val gap = stroke + 2.5.dp.toPx()
    val inner = if (look == OutlineStyle.DOUBLE && size.minDimension > gap * 4) ring(gap) else null
    onDrawWithContent {
        drawContent()
        if (edge != null && clip != null) {
            // Pendar ke arah dalam, supaya tidak terpotong oleh bentuk panel.
            clipPath(clip) {
                drawOutline(edge, brush, alpha = 0.16f * strength, style = Stroke(thin * 5f))
                drawOutline(edge, brush, alpha = 0.09f * strength, style = Stroke(thin * 10f))
                drawOutline(edge, brush, alpha = 0.05f * strength, style = Stroke(thin * 16f))
            }
        }
        translate(half, half) {
            drawOutline(main, brush, alpha = alpha, style = Stroke(stroke, pathEffect = dash))
        }
        if (inner != null) {
            translate(gap, gap) { drawOutline(inner, brush, alpha = 0.6f, style = Stroke(stroke)) }
        }
    }
}
