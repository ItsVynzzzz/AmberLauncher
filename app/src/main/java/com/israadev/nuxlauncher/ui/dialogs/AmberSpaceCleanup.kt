package com.israadev.nuxlauncher.ui.dialogs

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.israadev.nuxlauncher.core.storage.SpaceCleaner
import com.israadev.nuxlauncher.core.storage.SpaceScanner
import com.israadev.nuxlauncher.core.storage.StorageMigration
import com.israadev.nuxlauncher.ui.components.AmberAlert
import com.israadev.nuxlauncher.ui.components.AmberButton
import com.israadev.nuxlauncher.ui.components.AmberButtonStyle
import com.israadev.nuxlauncher.ui.components.AmberInfoBox
import com.israadev.nuxlauncher.ui.components.AmberWaitBar
import com.israadev.nuxlauncher.ui.i18n.Text
import com.israadev.nuxlauncher.ui.i18n.Toast
import com.israadev.nuxlauncher.ui.theme.Amber
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Pengaturan > Tentang > Penyimpanan data > Kelola ruang: memindai folder data, menampilkan ukurannya, dan menghapus
 * sisa yang tidak terpakai per kelompok, dengan konfirmasi. Aturan apa yang boleh dihapus ada di [SpaceCleaner].
 */
@Composable
fun AmberSpaceCleanup(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var refresh by remember { mutableIntStateOf(0) }
    var report by remember { mutableStateOf<SpaceCleaner.Report?>(null) }
    var failed by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf<SpaceCleaner.Item?>(null) }
    var working by remember { mutableStateOf(false) }
    val maxBody = maxOf(160f, LocalConfiguration.current.screenHeightDp * 0.6f).dp

    LaunchedEffect(refresh) {
        report = null
        failed = false
        val scanned = withContext(Dispatchers.IO) { SpaceScanner.scan(context) }
        report = scanned
        failed = scanned == null
    }

    val delete: (SpaceCleaner.Item) -> Unit = { item ->
        working = true
        scope.launch {
            val out = withContext(Dispatchers.IO) { SpaceScanner.delete(context, item) }
            working = false
            val freed = StorageMigration.formatSize(out.freedBytes)
            val message = when {
                out.refused && out.freedBytes == 0L -> "Tidak bisa dihapus sekarang. Tutup game dulu lalu coba lagi."
                out.failedPaths > 0 || out.refused -> "Sebagian tidak bisa dihapus. Ruang dibebaskan: $freed"
                else -> "Ruang dibebaskan: $freed"
            }
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            refresh++
        }
    }

    AmberAlert(
        onDismissRequest = { if (!working) onDismiss() },
        title = "Kelola ruang",
        icon = "trash",
        accent = Amber.Yellow,
        actions = {
            AmberButton(
                text = "Tutup",
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
                style = AmberButtonStyle.Ghost,
                enabled = !working
            )
        }
    ) {
        Column(
            modifier = Modifier
                .heightIn(max = maxBody)
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                text = "Data aplikasi yang tidak lagi dipakai. Dunia, mod, akun, dan pengaturanmu tidak pernah ada di daftar hapus.",
                color = Amber.TextDim,
                fontSize = 13.sp,
                lineHeight = 19.sp
            )
            val current = report
            when {
                failed -> Text(
                    text = "Ukuran data tidak bisa dihitung sekarang. Coba lagi nanti.",
                    color = Amber.DangerSoft,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(top = 12.dp)
                )
                current == null || working -> {
                    Text(
                        text = "Menghitung ukuran data...",
                        color = Amber.Text,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                    AmberWaitBar(
                        modifier = Modifier
                            .padding(top = 10.dp)
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = Amber.Yellow,
                        trackColor = Color.White.copy(alpha = 0.12f)
                    )
                }
                else -> ReportBody(current, onDelete = { confirm = it })
            }
        }
    }

    val pending = confirm
    if (pending != null) {
        ConfirmDelete(
            item = pending,
            onCancel = { confirm = null },
            onConfirm = {
                confirm = null
                delete(pending)
            }
        )
    }
}

@Composable
private fun ReportBody(report: SpaceCleaner.Report, onDelete: (SpaceCleaner.Item) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Total data aplikasi",
            color = Amber.Text,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = StorageMigration.formatSize(report.totalBytes),
            color = Amber.Yellow,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )
    }

    if (report.busy) {
        AmberInfoBox(modifier = Modifier.padding(top = 10.dp)) {
            Text(
                text = SpaceCleaner.BUSY_REASON,
                color = Amber.DangerSoft,
                fontSize = 13.sp,
                lineHeight = 18.sp
            )
        }
    }

    if (report.items.isEmpty()) {
        Text(
            text = "Tidak ada sisa yang bisa dibersihkan. Datamu sudah rapi.",
            color = Amber.TextDim,
            fontSize = 13.sp,
            lineHeight = 19.sp,
            modifier = Modifier.padding(top = 12.dp)
        )
    }

    val groups = listOf(
        SpaceCleaner.Group.RUST to "Mesin Rust",
        SpaceCleaner.Group.JAVA to "Game Java",
        SpaceCleaner.Group.CACHE to "Cache"
    )
    for ((group, label) in groups) {
        val items = report.items.filter { it.group == group }
        if (items.isEmpty()) continue
        SectionTitle(label)
        for (item in items) ItemCard(item, onDelete)
    }

    if (report.rust.isNotEmpty() || report.data.isNotEmpty() || report.app.isNotEmpty()) {
        SectionTitle("Rincian isi folder (hanya untuk dilihat)", topPadding = 20)
        FolderList("Data mesin Rust", report.rust)
        FolderList("Data Amber", report.data)
        FolderList("Folder aplikasi", report.app)
    }
}

@Composable
private fun SectionTitle(text: String, topPadding: Int = 16) {
    Text(
        text = text,
        color = Amber.Yellow,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = topPadding.dp)
    )
}

@Composable
private fun ItemCard(item: SpaceCleaner.Item, onDelete: (SpaceCleaner.Item) -> Unit) {
    val reason = item.blocked
    AmberInfoBox(modifier = Modifier.padding(top = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = item.title,
                color = Amber.Text,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = StorageMigration.formatSize(item.bytes),
                color = Amber.Yellow,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 8.dp)
            )
        }
        Text(
            text = item.desc,
            color = Amber.TextDim,
            fontSize = 12.sp,
            lineHeight = 17.sp,
            modifier = Modifier.padding(top = 4.dp)
        )
        if (reason != null) {
            Text(
                text = reason,
                color = Amber.DangerSoft,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
        AmberButton(
            text = "Hapus",
            onClick = { onDelete(item) },
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp),
            style = AmberButtonStyle.Danger,
            enabled = reason == null,
            height = 38.dp
        )
    }
}

@Composable
private fun FolderList(title: String, folders: List<SpaceCleaner.Folder>) {
    if (folders.isEmpty()) return
    Text(
        text = title,
        color = Amber.Text,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 12.dp)
    )
    for (folder in folders) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = folder.label ?: folder.name,
                    color = Amber.TextDim,
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )
                if (folder.label != null) {
                    Text(
                        text = folder.name,
                        color = Amber.TextFaint,
                        fontSize = 10.sp
                    )
                }
            }
            Text(
                text = StorageMigration.formatSize(folder.bytes),
                color = Amber.TextDim,
                fontSize = 12.sp,
                modifier = Modifier.padding(start = 8.dp)
            )
        }
    }
}

@Composable
private fun ConfirmDelete(item: SpaceCleaner.Item, onCancel: () -> Unit, onConfirm: () -> Unit) {
    val maxBody = maxOf(140f, LocalConfiguration.current.screenHeightDp * 0.5f).dp
    AmberAlert(
        onDismissRequest = onCancel,
        title = "Hapus data ini?",
        icon = "trash",
        accent = Amber.Danger,
        actions = {
            AmberButton(
                text = "Batal",
                onClick = onCancel,
                modifier = Modifier.weight(1f),
                style = AmberButtonStyle.Ghost
            )
            AmberButton(
                text = "Hapus",
                onClick = onConfirm,
                modifier = Modifier.weight(1f),
                style = AmberButtonStyle.Danger
            )
        }
    ) {
        Column(
            modifier = Modifier
                .heightIn(max = maxBody)
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                text = item.title,
                color = Amber.Text,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            Row(modifier = Modifier.padding(top = 6.dp)) {
                Text(
                    text = "Ruang yang akan kosong",
                    color = Amber.TextDim,
                    fontSize = 13.sp,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = StorageMigration.formatSize(item.bytes),
                    color = Amber.Yellow,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = item.desc,
                color = Amber.TextDim,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                modifier = Modifier.padding(top = 10.dp)
            )
            if (item.names.isNotEmpty()) {
                Text(
                    text = "Yang ikut terhapus",
                    color = Amber.Text,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 10.dp)
                )
                Text(
                    text = item.names.joinToString(", ") + if (item.names.size >= SpaceCleaner.MAX_NAMES) ", ..." else "",
                    color = Amber.TextDim,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            Text(
                text = "Penghapusan tidak bisa dibatalkan. Dunia, mod, dan akun tidak ikut terhapus.",
                color = Amber.TextFaint,
                fontSize = 11.sp,
                lineHeight = 15.sp,
                modifier = Modifier.padding(top = 12.dp)
            )
        }
    }
}
