package com.israadev.nuxlauncher.ui.screens

import com.israadev.nuxlauncher.ui.theme.amberOutline
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.israadev.nuxlauncher.core.horizon.RustCompile
import com.israadev.nuxlauncher.core.horizon.RustCompileClient
import com.israadev.nuxlauncher.core.horizon.StarlingEngine
import com.israadev.nuxlauncher.ui.components.AmberButton
import com.israadev.nuxlauncher.ui.components.AmberButtonStyle
import com.israadev.nuxlauncher.ui.i18n.Text
import com.israadev.nuxlauncher.ui.i18n.Tr
import com.israadev.nuxlauncher.ui.theme.AmberUi

/**
 * Kartu "Compile mod Rust" di layar Mod untuk instance Rust: mod `.hnmod` yang diimpor dikompilasi ke dalam mesin lewat
 * layanan GitHub (compile-service/README.md). Tidak tampil bila alamat layanan belum diisi di aplikasi.
 *
 * [refreshKey] berubah tiap daftar Terpasang dimuat ulang (mod diimpor atau dihapus); [onChanged] dipanggil setelah
 * Compile selesai atau mesin hasil compile dibuang, supaya daftar dimuat ulang.
 */
@Composable
fun RustCompileCard(refreshKey: Any?, onChanged: () -> Unit) {
    val context = LocalContext.current
    if (!remember { RustCompile.available(context) }) return
    val state by RustCompile.state.collectAsState()
    val home = remember { StarlingEngine.engineHome(context) }
    // Diperbarui saat daftar dimuat ulang atau status compile berubah.
    val files = remember(refreshKey, state) { RustCompile.nativeFiles(home) }
    val active = remember(refreshKey, state) { RustCompile.active(home) }

    LaunchedEffect(state) {
        if (state is RustCompile.State.Done) onChanged()
    }

    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
            .clip(shape)
            .background(AmberUi.Surface, shape)
            .amberOutline(shape)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Text(
            text = "Compile mod Rust",
            color = AmberUi.Text,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(4.dp))
        when (val s = state) {
            is RustCompile.State.Working -> {
                Body(stepText(s.step))
                Spacer(modifier = Modifier.height(10.dp))
                AmberButton(text = "Berhenti menunggu", onClick = { RustCompile.cancel() }, style = AmberButtonStyle.Ghost)
            }
            is RustCompile.State.Done -> {
                Body("Selesai. Mesin baru dipakai saat game dibuka lagi. Hidupkan modnya di daftar Terpasang.")
                Spacer(modifier = Modifier.height(10.dp))
                AmberButton(text = "Oke", onClick = { RustCompile.dismiss() })
            }
            is RustCompile.State.Failed -> {
                Text(text = s.message, color = AmberUi.Danger, fontSize = 12.sp, lineHeight = 17.sp)
                Spacer(modifier = Modifier.height(10.dp))
                AmberButton(text = "Oke", onClick = { RustCompile.dismiss() }, style = AmberButtonStyle.Ghost)
            }
            RustCompile.State.Idle -> {
                if (files.isEmpty()) {
                    Body(
                        "Mod native (.hnmod) ikut dikompilasi ke dalam mesin, jadi tidak bisa langsung dipasang di HP. " +
                            "Impor mod .hnmod di atas, lalu kompilasi di sini."
                    )
                } else {
                    Body(
                        Tr.t("Mod yang akan dikompilasi: {0}").replace("{0}", files.joinToString(", ") { it.name.removeSuffix(".hnmod") })
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Body(
                        "Dibangun gratis di GitHub, bisa 30 menit sampai 2 jam, dan boleh ditinggal. " +
                            "Mod beserta lognya publik di GitHub, jadi kirim hanya mod yang kamu percaya: kodenya berjalan di dalam game."
                    )
                }
                if (active != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Body(Tr.t("Mesin hasil compile aktif ({0} mod di dalamnya).").replace("{0}", active.mods.size.toString()))
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (files.isNotEmpty()) {
                        AmberButton(
                            text = if (active != null) "Compile ulang" else "Compile",
                            onClick = { RustCompile.start(context) }
                        )
                    }
                    if (active != null) {
                        AmberButton(
                            text = "Pakai mesin bawaan",
                            onClick = {
                                RustCompile.clear(context)
                                StarlingEngine.compiledNativeModsChanged()
                                onChanged()
                            },
                            style = AmberButtonStyle.Ghost
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Body(text: String) {
    Text(text = text, color = AmberUi.TextDim, fontSize = 12.sp, lineHeight = 17.sp)
}

private fun stepText(step: RustCompileClient.Step): String = when (step) {
    RustCompileClient.Step.Upload -> Tr.t("Mengunggah mod...")
    RustCompileClient.Step.Queued -> Tr.t("Menunggu giliran di GitHub...")
    is RustCompileClient.Step.Building -> Tr.t("Membangun mesin dan mod di GitHub... {0} menit berjalan. Boleh ditinggal.")
        .replace("{0}", step.minutes.toString())
    is RustCompileClient.Step.Download -> Tr.t("Mengunduh mesin hasil compile... {0}%").replace("{0}", step.percent.toString())
    RustCompileClient.Step.Install -> Tr.t("Memasang...")
}
