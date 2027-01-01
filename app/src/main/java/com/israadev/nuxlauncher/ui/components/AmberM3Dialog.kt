package com.israadev.nuxlauncher.ui.components

import com.israadev.nuxlauncher.ui.theme.withFont
import com.israadev.nuxlauncher.ui.theme.AmberFonts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.israadev.nuxlauncher.ui.i18n.Text
import com.israadev.nuxlauncher.ui.screens.ControlDialogScheme
import com.israadev.nuxlauncher.ui.theme.LocalNuxScaled
import com.israadev.nuxlauncher.ui.theme.NuxReadable

/**
 * True selama komposisi berada di dalam [AmberM3Dialog]. [AmberButton] dan [AmberInfoBox] membacanya
 * untuk tampil bergaya Material 3 di dalam dialog, tanpa mengubah tampilannya di layar lain.
 */
internal val LocalAmberM3Dialog = staticCompositionLocalOf { false }

/**
 * Skala huruf dialog Material 3 AmberLauncher. Sedikit lebih besar daripada tema dialog kontrol karena
 * dialog ini memuat teks bacaan (judul, penjelasan, tombol) dan bukan kontrol padat.
 */
internal val AmberDialogTypography = Typography(
    titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.1.sp),
    titleSmall = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.1.sp),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.1.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.2.sp),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.1.sp),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.3.sp),
    labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.3.sp)
)

/**
 * Kerangka dialog Material 3 untuk semua popup di tengah layar. Dirancang supaya tidak pernah
 * terpotong di layar pendek (HP landscape, jendela kecil, papan ketik terbuka):
 * - tinggi dibatasi sampai sisa layar yang aman (area sistem dan lekuk kamera dihindari);
 * - [header] dan [actions] tetap di tempatnya, hanya [content] di tengah yang bisa digulir;
 * - garis tipis di tepi isi muncul hanya bila masih ada yang tersembunyi di atas atau bawahnya;
 * - tombol di [actions] bergaya M3, rata kanan, dan pindah ke baris berikutnya bila tidak muat.
 *
 * Gambar dan gerakan sengaja minimal (tanpa blur, tanpa bayangan, tanpa animasi) demi performa.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AmberM3Dialog(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    maxWidth: Dp = 520.dp,
    header: (@Composable () -> Unit)? = null,
    actions: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        GamepadWindowHook()
        NuxReadable(scale = if (LocalNuxScaled.current) 1f else 0.9f) {
            MaterialTheme(colorScheme = ControlDialogScheme, typography = AmberDialogTypography.withFont(AmberFonts.family)) {
                CompositionLocalProvider(
                    LocalContentColor provides ControlDialogScheme.onSurface,
                    LocalAmberM3Dialog provides true
                ) {
                    val cs = MaterialTheme.colorScheme
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxSize()
                            .launcherPointer()
                            .background(Color.Black.copy(alpha = 0.62f))
                            .windowInsetsPadding(
                                WindowInsets.displayCutout
                                    .union(WindowInsets.ime)
                                    .union(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
                            )
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        // Layar pendek (landscape): rapatkan jarak supaya isi punya lebih banyak ruang.
                        val tight = maxHeight < 360.dp
                        val sidePad = if (tight) 20.dp else 24.dp
                        val topPad = if (tight) 14.dp else 22.dp
                        val bottomPad = if (tight) 10.dp else 16.dp
                        val scroll = rememberScrollState()
                        val divider = cs.outlineVariant

                        Surface(
                            modifier = modifier
                                .widthIn(max = maxWidth)
                                .fillMaxWidth(),
                            shape = RoundedCornerShape(28.dp),
                            color = cs.surfaceContainerHigh,
                            contentColor = cs.onSurface,
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f))
                        ) {
                            Column {
                                if (header != null) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = sidePad, end = sidePad, top = topPad, bottom = 8.dp)
                                    ) {
                                        header()
                                    }
                                }
                                Column(
                                    modifier = Modifier
                                        .weight(1f, fill = false)
                                        .drawWithContent {
                                            drawContent()
                                            val line = 1.dp.toPx()
                                            if (scroll.canScrollBackward) {
                                                drawLine(divider, Offset(0f, line / 2f), Offset(size.width, line / 2f), line)
                                            }
                                            if (scroll.canScrollForward) {
                                                drawLine(divider, Offset(0f, size.height - line / 2f), Offset(size.width, size.height - line / 2f), line)
                                            }
                                        }
                                        .verticalScroll(scroll)
                                        .padding(
                                            start = sidePad,
                                            end = sidePad,
                                            top = if (header != null) 6.dp else topPad,
                                            bottom = if (actions != null) 6.dp else bottomPad + 4.dp
                                        ),
                                    content = content
                                )
                                if (actions != null) {
                                    FlowRow(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPad),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        actions()
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Tombol Material 3 untuk dialog: utama = isian amber, bahaya = isian merah lembut, kaca = tombol teks.
 * Bingkai putih tipis muncul saat disorot D-pad/controller (digambar di fase gambar saja).
 */
@Composable
internal fun AmberM3Button(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier,
    style: AmberButtonStyle,
    icon: String?,
    enabled: Boolean
) {
    val cs = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val focused = interaction.collectIsFocusedAsState()
    val framed = modifier.drawWithContent {
        drawContent()
        if (focused.value) {
            val stroke = 2.dp.toPx()
            drawRoundRect(
                color = Color.White.copy(alpha = 0.92f),
                topLeft = Offset(stroke / 2f, stroke / 2f),
                size = Size(size.width - stroke, size.height - stroke),
                cornerRadius = CornerRadius(size.height / 2f),
                style = Stroke(width = stroke)
            )
        }
    }
    val label: @Composable RowScope.() -> Unit = {
        if (icon != null) {
            AmberIcon(icon, 18.dp, LocalContentColor.current)
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(text = text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    when (style) {
        AmberButtonStyle.Primary -> Button(
            onClick = onClick,
            modifier = framed,
            enabled = enabled,
            interactionSource = interaction,
            content = label
        )
        AmberButtonStyle.Danger -> Button(
            onClick = onClick,
            modifier = framed,
            enabled = enabled,
            colors = ButtonDefaults.buttonColors(containerColor = cs.error, contentColor = cs.onError),
            interactionSource = interaction,
            content = label
        )
        AmberButtonStyle.Ghost -> TextButton(
            onClick = onClick,
            modifier = framed,
            enabled = enabled,
            interactionSource = interaction,
            content = label
        )
    }
}
