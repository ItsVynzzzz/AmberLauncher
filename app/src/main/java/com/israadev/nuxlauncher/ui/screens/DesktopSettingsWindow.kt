package com.israadev.nuxlauncher.ui.screens

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/*
 * Jendela Pengaturan untuk Mode Desktop: Pengaturan yang sama dengan layar penuh (kategori, pencarian, semua baris),
 * tetapi muncul melayang di atas desktop seperti jendela di PC. Jadi mengubah RAM, resolusi, renderer, warna, atau
 * tepi panel tidak perlu meninggalkan desktop, dan hasilnya langsung terlihat di jendela dan taskbar.
 *
 * Bingkai dan bilah judulnya dari DesktopWindow.kt, jadi warna, tepi, kepekatan, dan gaya Liquid Glass-nya mengikuti
 * Pengaturan > Tampilan. Tombol di bilah judul membuka Pengaturan layar penuh yang biasa bila diperlukan.
 */

internal val SettingsWindowWidth = 700.dp
internal val SettingsWindowHeight = 520.dp

/** Lebar di bawah ini membuat kategori jadi baris chip di atas isi (kolom di kiri terlalu memakan tempat). */
private val SettingsNarrowWidth = 520.dp

@Composable
internal fun SettingsWindow(
    width: Dp,
    height: Dp,
    onClose: () -> Unit,
    onDrag: (Offset) -> Unit,
    onFullScreen: () -> Unit,
    onOpenGuiEditor: () -> Unit,
    onChangeBackground: () -> Unit,
    modifier: Modifier = Modifier
) {
    WindowFrame(width = width, height = height, modifier = modifier) {
        WindowTitleBar(
            icon = Icons.Outlined.Settings,
            title = "Pengaturan",
            onClose = onClose,
            onDrag = onDrag,
            actions = {
                WindowControlButton(Icons.Outlined.OpenInFull, "Layar penuh", danger = false, onClick = onFullScreen)
            }
        )
        SettingsScreen(
            onNavigateBack = {},
            onOpenGuiEditor = onOpenGuiEditor,
            onChangeBackground = onChangeBackground,
            embedded = true,
            compactNav = width < SettingsNarrowWidth,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        )
    }
}
