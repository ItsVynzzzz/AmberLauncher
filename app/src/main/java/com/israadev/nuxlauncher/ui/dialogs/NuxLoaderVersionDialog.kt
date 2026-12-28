package com.israadev.nuxlauncher.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.israadev.nuxlauncher.core.forge.ForgeFlavor
import com.israadev.nuxlauncher.core.loader.LoaderVersionOption
import com.israadev.nuxlauncher.core.loader.LoaderVersions
import com.israadev.nuxlauncher.core.models.Instance
import com.israadev.nuxlauncher.ui.components.AmberActionPill
import com.israadev.nuxlauncher.ui.components.AmberPage
import com.israadev.nuxlauncher.ui.components.AmberPageLabel
import com.israadev.nuxlauncher.ui.components.AmberSpinner
import com.israadev.nuxlauncher.ui.components.clickable
import com.israadev.nuxlauncher.ui.i18n.Text
import com.israadev.nuxlauncher.ui.theme.AmberUi
import com.israadev.nuxlauncher.ui.theme.amberGlass
import androidx.compose.material3.Icon

/**
 * Halaman "Versi loader": mengganti versi Fabric/Forge/NeoForge pada instance yang sudah ada, tanpa membuat instance
 * baru. Berguna saat mod meminta loader yang lebih baru, atau saat versi loader baru malah bermasalah dan perlu mundur.
 *
 * Halaman ini hanya memilih. Setelah pengguna mengonfirmasi, [onApply] dipanggil dengan versi baru; pemanggil yang
 * menyimpannya ke instance dan menjalankan alur UNDUH (hanya loader baru yang diunduh; game, mod, world, dan
 * pengaturan instance tidak disentuh).
 */
@Composable
fun NuxLoaderVersionDialog(
    instance: Instance,
    onDismiss: () -> Unit,
    onApply: (String) -> Unit
) {
    val loaderName = ForgeFlavor.label(instance.loader)
    val current = instance.loaderVersion

    var options by remember { mutableStateOf<List<LoaderVersionOption>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    // Versi yang diketuk dan menunggu konfirmasi
    var pending by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(instance.id, instance.mcVersion, reload) {
        options = null
        error = null
        LoaderVersions.list(instance)
            .onSuccess { options = it }
            .onFailure { error = it.localizedMessage ?: it.javaClass.simpleName }
    }

    AmberPage(
        onDismiss = onDismiss,
        title = "Versi loader",
        icon = Icons.Outlined.SwapHoriz,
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
                item(key = "current") {
                    val loaded = options
                    val newer = if (loaded != null) LoaderVersions.newerThan(current, loaded) else null
                    LoaderPageCard {
                        AmberPageLabel("TERPASANG")
                        Text(
                            text = if (current.isBlank()) "Otomatis" else current,
                            color = AmberUi.Text,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = loaderName,
                            color = AmberUi.TextDim,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                        if (loaded != null) {
                            Spacer(modifier = Modifier.height(12.dp))
                            if (newer != null) {
                                AmberActionPill(
                                    icon = Icons.Outlined.SwapHoriz,
                                    label = "Perbarui ke versi terbaru",
                                    trailing = newer,
                                    onClick = { pending = newer }
                                )
                            } else {
                                Text(
                                    text = "Sudah versi terbaru.",
                                    color = AmberUi.TextDim,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }

                val target = pending
                if (target != null) {
                    item(key = "confirm") {
                        LoaderPageConfirm(
                            title = "Ganti versi $loaderName?",
                            message = "Dari ${current.ifBlank { "-" }} ke $target. " +
                                "Mod, world, dan pengaturan instance tidak diubah. " +
                                "Launcher akan mengunduh loader baru sekarang.",
                            confirmText = "Ganti & unduh",
                            onCancel = { pending = null },
                            onConfirm = { onApply(target) }
                        )
                    }
                }

                val loaded = options
                val failure = error
                when {
                    failure != null -> item(key = "error") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            LoaderPageNote(
                                title = "Daftar versi tidak bisa dimuat",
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
                                text = "Memuat daftar versi...",
                                color = AmberUi.TextDim,
                                fontSize = 13.sp
                            )
                        }
                    }
                    else -> {
                        item(key = "label") { AmberPageLabel("SEMUA VERSI") }
                        items(loaded, key = { it.version }) { option ->
                            LoaderVersionRow(
                                option = option,
                                isCurrent = option.version == current,
                                onClick = { pending = option.version }
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Satu baris versi: nama, lencana, dan panah. Versi yang sedang dipakai ditandai dan tidak bisa diketuk. */
@Composable
private fun LoaderVersionRow(
    option: LoaderVersionOption,
    isCurrent: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .then(
                if (isCurrent) {
                    Modifier
                        .background(AmberUi.AccentSoft.copy(alpha = 0.14f), shape)
                        .border(1.dp, AmberUi.AccentEdge, shape)
                } else {
                    Modifier.amberGlass(shape)
                }
            )
            .clickable(enabled = !isCurrent) { onClick() }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = option.version,
            color = AmberUi.Text,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        if (isCurrent) {
            Spacer(modifier = Modifier.width(8.dp))
            LoaderPageBadge("Terpasang")
        }
        if (option.recommended) {
            Spacer(modifier = Modifier.width(6.dp))
            LoaderPageBadge("Direkomendasikan")
        } else if (option.latest) {
            Spacer(modifier = Modifier.width(6.dp))
            LoaderPageBadge("Terbaru")
        }
        if (option.unstable) {
            Spacer(modifier = Modifier.width(6.dp))
            LoaderPageBadge("Uji coba", AmberUi.Danger)
        }
        Spacer(modifier = Modifier.weight(1f))
        if (!isCurrent) {
            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = null,
                tint = AmberUi.TextDim,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
