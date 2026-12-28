package com.israadev.nuxlauncher.ui.dialogs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.israadev.nuxlauncher.core.forge.ForgeFlavor
import com.israadev.nuxlauncher.core.models.Instance
import com.israadev.nuxlauncher.core.optifine.InstalledOptiFine
import com.israadev.nuxlauncher.core.optifine.OptiFineCompat
import com.israadev.nuxlauncher.core.optifine.OptiFineService
import com.israadev.nuxlauncher.core.optifine.OptiFineVersion
import com.israadev.nuxlauncher.ui.components.AmberActionPill
import com.israadev.nuxlauncher.ui.components.AmberChoicePill
import com.israadev.nuxlauncher.ui.components.AmberPage
import com.israadev.nuxlauncher.ui.components.AmberPageLabel
import com.israadev.nuxlauncher.ui.components.AmberSpinner
import com.israadev.nuxlauncher.ui.i18n.Text
import com.israadev.nuxlauncher.ui.i18n.Toast
import com.israadev.nuxlauncher.ui.screens.AmberPillButton
import com.israadev.nuxlauncher.ui.theme.AmberUi
import com.israadev.nuxlauncher.ui.theme.amberGlass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Halaman "OptiFine": memilih rilis OptiFine yang cocok dengan Minecraft instance lalu memasangnya sebagai mod
 * (berkas jar di folder mods). Hanya instance Forge (dan NeoForge untuk rilis yang mendukungnya) yang bisa memuatnya;
 * di loader lain halaman ini hanya menjelaskan alasannya.
 *
 * Pemasangan mengganti OptiFine lain yang sudah ada, jadi memperbarui atau mundur versi cukup memilih rilis lain.
 * [onOpenLoader] membuka halaman "Versi loader" (mis. saat OptiFine butuh Forge yang lebih baru); null = tidak ditampilkan.
 */
@Composable
fun NuxOptiFineDialog(
    instance: Instance,
    onDismiss: () -> Unit,
    onOpenLoader: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val loaderName = ForgeFlavor.label(instance.loader)
    val supported = instance.loader.equals("forge", ignoreCase = true) ||
        instance.loader.equals("neoforge", ignoreCase = true)

    var versions by remember { mutableStateOf<List<OptiFineVersion>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var installed by remember { mutableStateOf<List<InstalledOptiFine>>(emptyList()) }
    var showPreview by remember { mutableStateOf(false) }
    // Nama berkas rilis yang sedang diunduh (null = tidak ada) dan kemajuannya 0..1
    var busyFile by remember { mutableStateOf<String?>(null) }
    var progress by remember { mutableFloatStateOf(0f) }
    var confirmRemove by remember { mutableStateOf(false) }

    LaunchedEffect(instance.id) {
        installed = withContext(Dispatchers.IO) { OptiFineService.findInstalled(context, instance) }
    }

    LaunchedEffect(instance.id, instance.mcVersion, reload) {
        if (!supported) return@LaunchedEffect
        versions = null
        error = null
        OptiFineService.versionsFor(instance.mcVersion, forceRefresh = reload > 0)
            .onSuccess { versions = it }
            .onFailure { error = it.localizedMessage ?: it.javaClass.simpleName }
    }

    val install: (OptiFineVersion) -> Unit = { version ->
        if (busyFile == null) {
            busyFile = version.fileName
            progress = 0f
            scope.launch {
                val result = OptiFineService.install(context, instance, version) { progress = it }
                busyFile = null
                installed = withContext(Dispatchers.IO) { OptiFineService.findInstalled(context, instance) }
                result.onSuccess {
                    Toast.makeText(context, "OptiFine ${version.label} terpasang di folder mods", Toast.LENGTH_SHORT).show()
                }.onFailure {
                    Toast.makeText(
                        context,
                        "Gagal memasang OptiFine: ${it.localizedMessage ?: it.javaClass.simpleName}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    AmberPage(
        onDismiss = onDismiss,
        title = "OptiFine",
        icon = Icons.Outlined.Bolt,
        subtitle = "$loaderName \u00b7 MC ${instance.mcVersion}"
    ) { _ ->
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Yang sudah terpasang
                item(key = "installed") {
                    LoaderPageCard {
                        AmberPageLabel("TERPASANG")
                        if (installed.isEmpty()) {
                            Text(
                                text = "Belum ada OptiFine di folder mods instance ini.",
                                color = AmberUi.TextDim,
                                fontSize = 13.sp
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                installed.forEach { entry ->
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = entry.label,
                                            color = AmberUi.Text,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 15.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        if (entry.enabled) {
                                            LoaderPageBadge("Aktif")
                                        } else {
                                            LoaderPageBadge("Nonaktif", AmberUi.TextDim)
                                        }
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            if (!confirmRemove) {
                                AmberActionPill(
                                    icon = Icons.Outlined.DeleteOutline,
                                    label = "Hapus OptiFine",
                                    danger = true,
                                    onClick = { confirmRemove = true }
                                )
                            } else {
                                LoaderPageConfirm(
                                    title = "Hapus OptiFine dari instance ini?",
                                    message = "Berkas OptiFine di folder mods dihapus. Mod, world, dan pengaturan lain tidak disentuh.",
                                    confirmText = "Ya, hapus",
                                    danger = true,
                                    onCancel = { confirmRemove = false },
                                    onConfirm = {
                                        confirmRemove = false
                                        scope.launch {
                                            val removed = OptiFineService.uninstall(context, instance)
                                            installed = withContext(Dispatchers.IO) {
                                                OptiFineService.findInstalled(context, instance)
                                            }
                                            Toast.makeText(
                                                context,
                                                if (removed > 0) "OptiFine dihapus" else "Tidak ada OptiFine yang bisa dihapus",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                )
                            }
                        }
                        if (supported && onOpenLoader != null) {
                            Spacer(modifier = Modifier.height(12.dp))
                            AmberActionPill(
                                icon = Icons.Outlined.SwapHoriz,
                                label = "Ganti versi loader",
                                trailing = instance.loaderVersion.ifBlank { null },
                                showChevron = true,
                                onClick = onOpenLoader
                            )
                        }
                    }
                }

                val loaded = versions
                val failure = error
                when {
                    !supported -> item(key = "unsupported") {
                        LoaderPageNote(
                            title = "OptiFine butuh Forge",
                            message = "Di launcher ini OptiFine dipasang sebagai mod, jadi hanya bisa dipakai di instance Forge " +
                                "(dan NeoForge untuk beberapa versi baru). Instance ini memakai $loaderName. " +
                                "Buat instance Forge dengan Minecraft ${instance.mcVersion} untuk memakai OptiFine. " +
                                "Di Fabric, Sodium dan Iris menggantikan OptiFine."
                        )
                    }
                    failure != null -> item(key = "error") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            LoaderPageNote(
                                title = "Daftar OptiFine tidak bisa dimuat",
                                message = failure,
                                danger = true
                            )
                            AmberActionPill(
                                icon = Icons.Outlined.Refresh,
                                label = "Coba lagi",
                                onClick = { reload++ }
                            )
                        }
                    }
                    loaded == null -> item(key = "loading") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 18.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AmberSpinner(color = AmberUi.AccentSoft)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "Memuat daftar OptiFine...",
                                color = AmberUi.TextDim,
                                fontSize = 13.sp
                            )
                        }
                    }
                    loaded.isEmpty() -> item(key = "none") {
                        LoaderPageNote(
                            title = "Tidak ada rilis untuk versi ini",
                            message = "OptiFine belum punya rilis untuk Minecraft ${instance.mcVersion}."
                        )
                    }
                    else -> {
                        val hasPreview = loaded.any { it.preview }
                        val shown = if (showPreview) loaded else loaded.filter { !it.preview }
                        item(key = "label") {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) { AmberPageLabel("RILIS OPTIFINE") }
                                if (hasPreview) {
                                    AmberChoicePill(
                                        text = if (showPreview) "Sembunyikan preview" else "Tampilkan preview",
                                        selected = showPreview,
                                        onClick = { showPreview = !showPreview }
                                    )
                                }
                            }
                        }
                        if (shown.isEmpty()) {
                            item(key = "only-preview") {
                                Text(
                                    text = "Untuk versi ini hanya ada rilis preview.",
                                    color = AmberUi.TextDim,
                                    fontSize = 13.sp
                                )
                            }
                        }
                        items(shown, key = { it.fileName }) { version ->
                            OptiFineRow(
                                version = version,
                                instance = instance,
                                loaderName = loaderName,
                                isInstalled = installed.any {
                                    it.file.name.removeSuffix(".disabled").equals(version.fileName, ignoreCase = true)
                                },
                                busy = busyFile == version.fileName,
                                anyBusy = busyFile != null,
                                progress = progress,
                                onInstall = { install(version) }
                            )
                        }
                        item(key = "source") {
                            Text(
                                text = "Diunduh dari BMCLAPI (cadangan: optifine.net). OptiFine milik pengembangnya; " +
                                    "launcher tidak menyimpan berkasnya dan hanya mengunduh atas permintaanmu.",
                                color = AmberUi.TextDim,
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Satu rilis OptiFine: nama, lencana, syarat Forge, peringatan kecocokan, dan tombol pasang. */
@Composable
private fun OptiFineRow(
    version: OptiFineVersion,
    instance: Instance,
    loaderName: String,
    isInstalled: Boolean,
    busy: Boolean,
    anyBusy: Boolean,
    progress: Float,
    onInstall: () -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    val compat = OptiFineService.compatibility(version, instance.loader, instance.loaderVersion)
    val requirement = version.requirement?.takeIf { it.isNotBlank() && !it.contains("N/A", ignoreCase = true) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .amberGlass(shape)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = version.label,
                        color = AmberUi.Text,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (version.preview) {
                        Spacer(modifier = Modifier.width(8.dp))
                        LoaderPageBadge("Preview", AmberUi.Danger)
                    }
                    if (isInstalled) {
                        Spacer(modifier = Modifier.width(6.dp))
                        LoaderPageBadge("Terpasang")
                    }
                }
                if (requirement != null) {
                    Text(
                        text = "Syarat: $requirement",
                        color = AmberUi.TextDim,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            AmberPillButton(
                text = if (isInstalled) "Pasang ulang" else "Pasang",
                onClick = onInstall,
                filled = !isInstalled,
                enabled = !anyBusy
            )
        }
        val warning: String? = when (compat) {
            is OptiFineCompat.WrongLoader ->
                "Rilis ini untuk ${compat.needs}, sedangkan instance memakai $loaderName."
            is OptiFineCompat.LoaderTooOld -> {
                val needs = if (compat.needs.contains('.')) compat.needs else "#${compat.needs}"
                "Butuh ${compat.flavor} $needs atau lebih baru; instance memakai ${instance.loaderVersion}. Ganti versi loader dulu."
            }
            OptiFineCompat.Ok -> null
        }
        if (warning != null) {
            Text(
                text = warning,
                color = AmberUi.Danger,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
        if (busy) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .padding(top = 10.dp)
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = AmberUi.AccentSoft,
                trackColor = Color.White.copy(alpha = 0.12f)
            )
        }
    }
}
