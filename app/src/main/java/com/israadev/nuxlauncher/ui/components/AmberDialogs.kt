package com.israadev.nuxlauncher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import com.israadev.nuxlauncher.ui.i18n.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.israadev.nuxlauncher.ui.theme.Amber

/** Gaya tombol AmberLauncher: utama (kuning), bahaya (merah), dan kaca (hanya garis tepi). */
enum class AmberButtonStyle { Primary, Danger, Ghost }

/**
 * Tombol datar AmberLauncher. Tanpa bayangan, tanpa animasi pegas; umpan balik tekan hanya
 * lapisan putih tipis yang digambar di fase gambar (lihat [amberTap]).
 */
@Composable
fun AmberButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: AmberButtonStyle = AmberButtonStyle.Primary,
    icon: String? = null,
    enabled: Boolean = true,
    height: Dp = 44.dp
) {
    // Di dalam dialog Material 3 tombol ikut gaya M3 (tinggi mengikuti standar M3, bukan [height]).
    if (LocalAmberM3Dialog.current) {
        AmberM3Button(text, onClick, modifier, style, icon, enabled)
        return
    }
    val shape = RoundedCornerShape(12.dp)
    val fill = when (style) {
        AmberButtonStyle.Primary -> Amber.Yellow
        AmberButtonStyle.Danger -> Amber.Danger
        AmberButtonStyle.Ghost -> Color.Transparent
    }
    val ink = when {
        !enabled -> Amber.TextFaint
        style == AmberButtonStyle.Ghost -> Amber.Text
        else -> Amber.Ink
    }
    val base = modifier
        .height(height)
        .clip(shape)
        .background(if (enabled) fill else Amber.Fill)
    val framed = if (style == AmberButtonStyle.Ghost || !enabled) {
        base.border(1.dp, Amber.LineStrong, shape)
    } else {
        base
    }
    val tappable = if (enabled) framed.amberTap(onClick) else framed

    Row(
        modifier = tappable.padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            AmberIcon(icon, 18.dp, ink)
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = text,
            color = ink,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

/**
 * Kerangka dialog kecil (konfirmasi, peringatan, proses) bergaya Material 3: ikon berwarna + judul
 * di atas, isi di tengah yang bisa digulir, lalu baris tombol di bawah (boleh kosong untuk dialog
 * proses). Judul dan tombol selalu terlihat walau layarnya pendek; lihat [AmberM3Dialog].
 */
@Composable
fun AmberAlert(
    onDismissRequest: () -> Unit,
    title: String,
    icon: String,
    accent: Color,
    modifier: Modifier = Modifier,
    actions: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    AmberM3Dialog(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        maxWidth = 480.dp,
        header = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    AmberIcon(icon, 22.dp, accent)
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        },
        actions = actions,
        content = content
    )
}

/** Kotak info kecil di dalam dialog (nama instance, dsb.): isian kaca + tepi tipis. */
@Composable
fun AmberInfoBox(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    if (LocalAmberM3Dialog.current) {
        // Di dalam dialog M3: kotak tonal (satu tingkat lebih terang dari dialognya), tanpa garis tepi.
        Column(
            modifier = modifier
                .fillMaxWidth()
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .padding(12.dp),
            content = content
        )
        return
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Amber.Fill)
            .border(1.dp, Amber.Line, shape)
            .padding(12.dp),
        content = content
    )
}
