package com.israadev.nuxlauncher.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.israadev.nuxlauncher.core.renderer.NuxRendererInfo
import com.israadev.nuxlauncher.core.renderer.NuxRendererRegistry
import com.israadev.nuxlauncher.ui.components.AmberPage
import com.israadev.nuxlauncher.ui.components.AmberPageLabel
import com.israadev.nuxlauncher.ui.components.AmberTag
import com.israadev.nuxlauncher.ui.components.clickable
import com.israadev.nuxlauncher.ui.i18n.Text
import com.israadev.nuxlauncher.ui.i18n.Tr
import com.israadev.nuxlauncher.ui.theme.AmberUi
import com.israadev.nuxlauncher.ui.theme.amberGlass

private val RowShape = RoundedCornerShape(16.dp)

/**
 * Halaman pemilih renderer grafis, bergaya sama dengan pemilih instance: satu renderer satu baris kaca dengan
 * lingkaran pilihan, nama, label singkat, keterangan, dan batas versi Minecraft. Yang aktif diberi isian aksen.
 * Renderer yang punya pengaturan sendiri mendapat tombol roda gigi di ujung kanan baris.
 *
 * Daftar dikelompokkan: Otomatis (disarankan), bawaan launcher, lalu plugin dari APK terpasang. Bila belum ada
 * plugin MobileGlues, ada catatan singkat cara memasangnya. Ketuk area gelap di luar daftar untuk menutup.
 *
 * @param selectedId id renderer yang sedang dipilih (id yang tidak dikenal sudah dianggap Otomatis oleh pemanggil).
 */
@Composable
fun NuxRendererPickerDialog(
    renderers: List<NuxRendererInfo>,
    selectedId: String,
    onSelect: (NuxRendererInfo) -> Unit,
    onConfigure: (NuxRendererInfo) -> Unit,
    onDismiss: () -> Unit
) {
    val autoId = NuxRendererRegistry.RENDERER_AUTO.id
    val recommended = remember(renderers) { renderers.filter { it.id == autoId } }
    val bundled = remember(renderers) { renderers.filter { !it.isPlugin && it.id != autoId } }
    val plugins = remember(renderers) { renderers.filter { it.isPlugin } }
    val hasMobileGlues = remember(plugins) { plugins.any { NuxRendererRegistry.isMobileGluesPlugin(it) } }

    AmberPage(
        onDismiss = onDismiss,
        title = "PILIH RENDERER GRAFIK",
        icon = Icons.Outlined.Layers,
        subtitle = "Sesuaikan backend grafis dengan Minecraft & GPU perangkat",
        dismissOnScrimTap = true,
        scrimAlpha = 0.74f
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth()
                    // Celah di antara baris tidak ikut menutup dialog
                    .pointerInput(Unit) { detectTapGestures { } },
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (recommended.isNotEmpty()) {
                    item(key = "__label_recommended__") { AmberPageLabel("DISARANKAN") }
                    items(recommended, key = { it.id }) { info ->
                        RendererRow(info, info.id == selectedId, onSelect, onConfigure)
                    }
                }
                if (bundled.isNotEmpty()) {
                    item(key = "__label_bundled__") { AmberPageLabel("BAWAAN LAUNCHER") }
                    items(bundled, key = { it.id }) { info ->
                        RendererRow(info, info.id == selectedId, onSelect, onConfigure)
                    }
                }
                if (plugins.isNotEmpty()) {
                    item(key = "__label_plugins__") { AmberPageLabel("DARI APLIKASI PLUGIN") }
                    items(plugins, key = { it.id }) { info ->
                        RendererRow(info, info.id == selectedId, onSelect, onConfigure)
                    }
                }
                if (!hasMobileGlues) {
                    item(key = "__hint_mobileglues__") {
                        Text(
                            text = "Belum ada plugin MobileGlues. Pasang aplikasinya, lalu buka daftar ini lagi; Otomatis akan langsung memakainya.",
                            color = AmberUi.TextDim,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

/** Satu baris renderer. Teks dibiarkan turun ke baris berikutnya (tidak dipotong) supaya penjelasannya terbaca utuh. */
@Composable
private fun RendererRow(
    info: NuxRendererInfo,
    selected: Boolean,
    onSelect: (NuxRendererInfo) -> Unit,
    onConfigure: (NuxRendererInfo) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .clip(RowShape)
            .then(
                if (selected) {
                    Modifier
                        .background(AmberUi.Accent.copy(alpha = 0.40f), RowShape)
                        .border(1.dp, AmberUi.AccentEdge, RowShape)
                } else {
                    Modifier.amberGlass(RowShape)
                }
            )
            .clickable { onSelect(info) }
            .padding(start = 16.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioDot(selected)
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = info.displayName,
                color = AmberUi.Text,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (info.badge.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                AmberTag(text = info.badge)
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = info.summary,
                color = AmberUi.TextDim,
                fontSize = 12.5.sp,
                lineHeight = 17.sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Kesesuaian: ${info.compatibility}",
                color = AmberUi.AccentSoft,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 15.sp
            )
        }
        if (info.isConfigurable) {
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.10f), CircleShape)
                    .clickable { onConfigure(info) },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Settings,
                    contentDescription = Tr.t("Konfigurasi ${info.displayName}"),
                    tint = AmberUi.Text,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

/** Lingkaran pilihan: cincin tipis, terisi titik bila renderer ini yang aktif. */
@Composable
private fun RadioDot(selected: Boolean) {
    Box(
        modifier = Modifier
            .size(22.dp)
            .border(2.dp, if (selected) AmberUi.Text else AmberUi.BorderStrong, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .background(AmberUi.Text, CircleShape)
            )
        }
    }
}
