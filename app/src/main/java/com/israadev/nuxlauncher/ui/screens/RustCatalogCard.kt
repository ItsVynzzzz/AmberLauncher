package com.israadev.nuxlauncher.ui.screens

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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.israadev.nuxlauncher.core.horizon.StarlingEngine
import com.israadev.nuxlauncher.ui.components.AmberButton
import com.israadev.nuxlauncher.ui.components.AmberButtonStyle
import com.israadev.nuxlauncher.ui.i18n.Text
import com.israadev.nuxlauncher.ui.theme.AmberUi

/**
 * Kartu "Katalog mod Sunrise" di layar Mod untuk instance Rust. Mod `.smod` yang sudah ada di registry Sunrise (Jade,
 * JEI, Armor HUD, Minimap, Zoom, dan lainnya) dicari dan dipasang lewat layar Discover milik mesin, lengkap dengan
 * pemeriksaan tanda tangan dan mod yang dibutuhkan. Kartu ini hanya mengatur agar PLAY berikutnya membuka layar itu
 * satu kali ([StarlingEngine.setOpenCatalogNext]); mod hasilnya muncul di daftar Terpasang di atas.
 */
@Composable
fun RustCatalogCard() {
    val context = LocalContext.current
    var armed by remember { mutableStateOf(StarlingEngine.openCatalogNext(context)) }
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
            .clip(shape)
            .background(AmberUi.Surface, shape)
            .border(1.dp, AmberUi.Outline, shape)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Text(
            text = "Katalog mod Sunrise",
            color = AmberUi.Text,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = if (armed) {
                "Siap. Tekan PLAY: mesin membuka layar Discover Starling satu kali. Pasang mod di sana, lalu tekan Play di layar itu."
            } else {
                "Cari dan pasang mod .smod dari registry resmi Sunrise. Tombol ini membuat PLAY berikutnya membuka katalog " +
                    "mesin satu kali, bukan langsung ke game."
            },
            color = AmberUi.TextDim,
            fontSize = 12.sp,
            lineHeight = 17.sp
        )
        Spacer(modifier = Modifier.height(10.dp))
        AmberButton(
            text = if (armed) "Batal" else "Buka katalog di PLAY berikutnya",
            onClick = {
                armed = !armed
                StarlingEngine.setOpenCatalogNext(context, armed)
            },
            style = if (armed) AmberButtonStyle.Ghost else AmberButtonStyle.Primary
        )
    }
}
