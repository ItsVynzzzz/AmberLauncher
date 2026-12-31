package com.israadev.nuxlauncher.ui.components

import com.israadev.nuxlauncher.ui.theme.AmberUi
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material3.Icon
import com.israadev.nuxlauncher.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.israadev.nuxlauncher.core.device.DeviceProfiles
import com.israadev.nuxlauncher.core.settings.SettingsManager
import com.israadev.nuxlauncher.ui.theme.NuxColors

/**
 * Kartu "Optimasi performa" di Pengaturan > Game > Performa: pilihan mode Auto, Performa, atau Default
 * untuk cara kerja pembersih memori Java (GC). Tampil di semua HP, bukan hanya HP RAM kecil, dan tidak
 * ada lagi kartu khusus satu model HP.
 */
@Composable
fun DeviceProfileCard() {
    val context = LocalContext.current
    val settings by SettingsManager.settings.collectAsState()
    val totalRamMb = remember { SettingsManager.getTotalDeviceMemoryMb(context) }
    val gcMode = DeviceProfiles.normalizeGeneralGcMode(settings.generalGcMode)

    NuxCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        cornerRadius = 24.dp,
        backgroundColor = AmberUi.Surface,
        borderColor = AmberUi.Border
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Memory,
                    contentDescription = null,
                    tint = AmberUi.AccentSoft,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Optimasi performa",
                        fontWeight = FontWeight.Black,
                        fontSize = 14.sp,
                        color = NuxColors.DarkGray
                    )
                    Text(
                        text = "RAM HP ini ${totalRamMb} MB. Atur cara kerja pembersih memori Java supaya game lebih lancar.",
                        fontSize = 11.sp,
                        color = NuxColors.GrayNeutral,
                        lineHeight = 15.sp
                    )
                }
            }
            SettingChoiceRow(
                title = "Mode optimasi",
                desc = when (gcMode) {
                    DeviceProfiles.GC_SERIAL ->
                        "Performa: paling ringan untuk prosesor saat bermain. Pembersihan memori memakai semua inti supaya jedanya pendek."
                    DeviceProfiles.GC_DEFAULT ->
                        "Default: tanpa penyetelan dari launcher, Java memakai pengaturan bawaannya."
                    else ->
                        "Auto: launcher memilihkan setelan yang seimbang untuk HP ini. Coba ini dulu."
                },
                options = listOf(
                    DeviceProfiles.GC_AUTO to "Auto",
                    DeviceProfiles.GC_SERIAL to "Performa",
                    DeviceProfiles.GC_DEFAULT to "Default"
                ),
                selected = gcMode,
                onSelect = { modeId ->
                    SettingsManager.updateSettings(context, SettingsManager.settings.value.copy(generalGcMode = modeId))
                }
            )
            SettingDivider()
            SettingSwitchRow(
                title = "Mod optimasi otomatis",
                desc = "Memasang Sodium, Lithium, FerriteCore, ImmediatelyFast, dan Entity Culling dari Modrinth ke instance Fabric, Quilt, NeoForge, atau Forge saat game dibuka. Entity di balik tembok tidak digambar (nama pemain tetap terlihat). Mod yang sudah ada atau kamu matikan tidak disentuh; mematikan saklar ini menghapus mod yang dipasangnya.",
                checked = settings.autoOptimizationMods,
                onCheckedChange = { on ->
                    SettingsManager.updateSettings(context, SettingsManager.settings.value.copy(autoOptimizationMods = on))
                }
            )
            SettingDivider()
            SettingSwitchRow(
                title = "Uji mesin murni (tanpa sistem tambahan Amber)",
                desc = "Mematikan pemantau kinerja, Discord, penyesuaian suhu, salinan log ke layar, dan tampilan FPS saat bermain, untuk membandingkan FPS dengan dan tanpa sistem tambahan Amber. Bandingkan lewat FPS bawaan Minecraft (F3) di tempat yang sama. Matikan lagi setelah selesai menguji.",
                checked = settings.bareEngineTest,
                onCheckedChange = { on ->
                    SettingsManager.updateSettings(context, SettingsManager.settings.value.copy(bareEngineTest = on))
                }
            )
            Text(
                text = "Berlaku saat game dijalankan berikutnya. Untuk membandingkan, lihat baris [Kinerja] di log game.",
                fontSize = 11.sp,
                color = NuxColors.GrayNeutral,
                lineHeight = 15.sp,
                modifier = Modifier.padding(top = 2.dp, bottom = 2.dp)
            )
        }
    }
}
