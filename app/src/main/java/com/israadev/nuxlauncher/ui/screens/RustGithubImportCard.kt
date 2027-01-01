package com.israadev.nuxlauncher.ui.screens

import com.israadev.nuxlauncher.ui.theme.amberOutline
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.israadev.nuxlauncher.core.mods.NuxModManager
import com.israadev.nuxlauncher.core.models.Instance
import com.israadev.nuxlauncher.ui.components.AmberButton
import com.israadev.nuxlauncher.ui.components.NuxTextField
import com.israadev.nuxlauncher.ui.i18n.Text
import com.israadev.nuxlauncher.ui.i18n.Tr
import com.israadev.nuxlauncher.ui.theme.AmberUi
import kotlinx.coroutines.launch

/**
 * Kartu "Impor dari GitHub" di layar Mod untuk instance Rust: tempel link repo, rilis, cabang, atau commit GitHub yang
 * berisi mod Rust. Rilis dengan `.hnmod` dipasang apa adanya; kalau tidak, sumbernya dibungkus jadi `.hnmod`
 * (NativeModImport). Hanya repo publik, tanpa akun atau token.
 *
 * [onChanged] dipanggil setelah mod terpasang, supaya daftar Terpasang dimuat ulang.
 */
@Composable
fun RustGithubImportCard(instance: Instance?, onChanged: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var link by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var installed by remember { mutableStateOf<String?>(null) }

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
            text = "Impor dari GitHub",
            color = AmberUi.Text,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Tempel link repo, rilis, cabang, atau commit GitHub yang berisi mod Rust (hanya repo publik). " +
                "Kode mod berjalan di dalam game, jadi pasang hanya dari sumber yang kamu percaya.",
            color = AmberUi.TextDim,
            fontSize = 12.sp,
            lineHeight = 17.sp
        )
        Spacer(modifier = Modifier.height(8.dp))
        NuxTextField(
            value = link,
            onValueChange = {
                link = it
                error = null
                installed = null
            },
            placeholder = "https://github.com/pemilik/repo"
        )
        val shown = error
        if (busy) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = status, color = AmberUi.TextDim, fontSize = 12.sp, lineHeight = 17.sp)
        } else if (shown != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = shown, color = AmberUi.Danger, fontSize = 12.sp, lineHeight = 17.sp)
        } else if (installed != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = Tr.t("Terpasang: {0}").replace("{0}", installed.orEmpty()),
                color = AmberUi.TextDim,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        AmberButton(
            text = if (busy) "Mengimpor..." else "Impor",
            enabled = !busy && instance != null && link.isNotBlank(),
            onClick = {
                val target = instance
                if (target != null && !busy) {
                    busy = true
                    error = null
                    installed = null
                    status = Tr.t("Memulai...")
                    scope.launch {
                        val result = NuxModManager.importGithubMod(context, target, link, onStatus = { status = Tr.t(it) })
                        busy = false
                        val names = result.getOrNull()
                        if (names != null) {
                            installed = names
                            link = ""
                            onChanged()
                        } else {
                            error = result.exceptionOrNull()?.message ?: "Gagal mengimpor mod dari GitHub."
                        }
                    }
                }
            }
        )
    }
}
