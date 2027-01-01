package com.israadev.nuxlauncher.ui.screens

import com.israadev.nuxlauncher.ui.theme.amberOutline
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.israadev.nuxlauncher.core.account.AccountManager
import com.israadev.nuxlauncher.core.models.LauncherSettings
import com.israadev.nuxlauncher.ui.components.NametagBgOptions
import com.israadev.nuxlauncher.ui.components.NametagColorOptions
import com.israadev.nuxlauncher.ui.components.NametagFontOptions
import com.israadev.nuxlauncher.ui.components.NametagShadowOptions
import com.israadev.nuxlauncher.ui.components.NametagSpacingOptions
import com.israadev.nuxlauncher.ui.components.NametagStyle
import com.israadev.nuxlauncher.ui.components.NametagWeightOptions
import com.israadev.nuxlauncher.ui.components.PlayerNametag
import com.israadev.nuxlauncher.ui.components.SettingActionRow
import com.israadev.nuxlauncher.ui.components.SettingChoiceRow
import com.israadev.nuxlauncher.ui.components.SettingDivider
import com.israadev.nuxlauncher.ui.components.SettingSliderRow
import com.israadev.nuxlauncher.ui.components.SettingSwitchRow
import com.israadev.nuxlauncher.ui.components.nametagStyleOf
import com.israadev.nuxlauncher.ui.theme.AmberUi
import kotlin.math.roundToInt

/**
 * Dua kelompok di tab Tampilan > Home, tepat di bawah "Karakter di Home": "Label nama pemain" (ukuran dan latar)
 * dan "Huruf label nama" (jenis, ketebalan, miring, bayangan, jarak, warna). Keduanya memuat pratinjau langsung
 * dengan nama akun aktif, jadi hasilnya terlihat tanpa keluar dari Pengaturan.
 *
 * [update] menyalin dari nilai terbaru lalu menyimpan. Penggeser memakai nilai sementara selama digeser dan baru
 * menyimpan saat jari diangkat. Saat [searching], semua baris ikut dicari dan pratinjau tidak ditampilkan.
 */
@Composable
internal fun NametagStyleGroups(
    s: LauncherSettings,
    searching: Boolean,
    update: ((LauncherSettings) -> LauncherSettings) -> Unit
) {
    val account by AccountManager.currentAccount.collectAsState()
    var tagScale by remember(s.homeNametagScalePercent) { mutableIntStateOf(s.homeNametagScalePercent.coerceIn(50, 200)) }
    var tagBgAlpha by remember(s.homeNametagBgAlphaPercent) { mutableIntStateOf(s.homeNametagBgAlphaPercent.coerceIn(0, 200)) }

    // Pratinjau memakai gaya yang tersimpan, tetapi ukuran dan kepekatan mengikuti penggeser yang sedang digeser
    val style = remember(s, tagScale, tagBgAlpha) {
        nametagStyleOf(s).copy(scale = tagScale / 100f, bgAlpha = tagBgAlpha / 100f)
    }
    val previewName = account?.username?.takeIf { it.isNotBlank() } ?: "Steve"

    AppearanceGroup(Icons.Outlined.AccountCircle, "Label nama pemain", "Ukuran dan latar di belakang nama") {
        if (!searching) NametagPreview(previewName, style)
        SettingSliderRow(
            title = "Ukuran label nama",
            desc = "Ikut ukuran karakter, jadi pas di layar kecil maupun monitor besar. Bawaan 100%.",
            valueText = "$tagScale%",
            value = tagScale.toFloat(),
            valueRange = 50f..200f,
            steps = 14,
            onValueChange = { tagScale = it.roundToInt().coerceIn(50, 200) },
            onValueChangeFinished = { update { it.copy(homeNametagScalePercent = tagScale) } }
        )
        SettingDivider()
        SettingChoiceRow(
            title = "Gaya latar",
            desc = "Bentuk latar di belakang nama. Semuanya gambar sederhana tanpa blur, jadi tetap ringan.",
            options = NametagBgOptions,
            selected = s.homeNametagBg,
            onSelect = { id -> update { it.copy(homeNametagBg = id) } }
        )
        if (s.homeNametagBg != "polos" || searching) {
            SettingDivider()
            SettingSliderRow(
                title = "Kepekatan latar",
                desc = "Seberapa pekat latar label. 100% = bawaan gaya yang dipilih.",
                valueText = "$tagBgAlpha%",
                value = tagBgAlpha.toFloat(),
                valueRange = 0f..200f,
                steps = 19,
                onValueChange = { tagBgAlpha = it.roundToInt().coerceIn(0, 200) },
                onValueChangeFinished = { update { it.copy(homeNametagBgAlphaPercent = tagBgAlpha) } }
            )
        }
    }

    AppearanceGroup(Icons.Outlined.Edit, "Huruf label nama", "Jenis, ketebalan, miring, bayangan, dan warna") {
        if (!searching) NametagPreview(previewName, style)
        SettingChoiceRow(
            title = "Jenis huruf",
            desc = "Memakai huruf bawaan Android, jadi ukuran aplikasi tidak bertambah. Rupanya bisa sedikit beda di tiap HP.",
            options = NametagFontOptions,
            selected = s.homeNametagFont,
            onSelect = { id -> update { it.copy(homeNametagFont = id) } }
        )
        SettingDivider()
        SettingChoiceRow(
            title = "Ketebalan huruf",
            desc = null,
            options = NametagWeightOptions,
            selected = s.homeNametagWeight,
            onSelect = { w -> update { it.copy(homeNametagWeight = w) } }
        )
        SettingDivider()
        SettingSwitchRow(
            title = "Huruf miring",
            desc = null,
            checked = s.homeNametagItalic,
            onCheckedChange = { on -> update { it.copy(homeNametagItalic = on) } }
        )
        SettingDivider()
        SettingChoiceRow(
            title = "Bayangan huruf",
            desc = "Bayangan di belakang huruf supaya nama tetap jelas di latar yang ramai. Tegas = gaya huruf di dalam game.",
            options = NametagShadowOptions,
            selected = s.homeNametagShadow,
            onSelect = { v -> update { it.copy(homeNametagShadow = v) } }
        )
        SettingDivider()
        SettingChoiceRow(
            title = "Jarak antar huruf",
            desc = null,
            options = NametagSpacingOptions,
            selected = s.homeNametagSpacing,
            onSelect = { v -> update { it.copy(homeNametagSpacing = v) } }
        )
        SettingDivider()
        SettingChoiceRow(
            title = "Warna huruf",
            desc = "Otomatis = putih, atau gelap bila latar Aksen terlalu terang untuk huruf putih.",
            options = NametagColorOptions,
            selected = s.homeNametagColor,
            onSelect = { id -> update { it.copy(homeNametagColor = id) } }
        )
        SettingDivider()
        SettingActionRow(
            title = "Atur ulang gaya label",
            desc = "Kembalikan ukuran, latar, dan huruf label ke bawaan. Saklar nama pemain tidak berubah.",
            actionLabel = "Reset default",
            onClick = {
                val d = LauncherSettings()
                update {
                    it.copy(
                        homeNametagScalePercent = d.homeNametagScalePercent,
                        homeNametagFont = d.homeNametagFont,
                        homeNametagWeight = d.homeNametagWeight,
                        homeNametagItalic = d.homeNametagItalic,
                        homeNametagShadow = d.homeNametagShadow,
                        homeNametagSpacing = d.homeNametagSpacing,
                        homeNametagColor = d.homeNametagColor,
                        homeNametagBg = d.homeNametagBg,
                        homeNametagBgAlphaPercent = d.homeNametagBgAlphaPercent
                    )
                }
            }
        )
    }
}

/**
 * Pratinjau label nama di atas latar gelap bergradasi (seperti Home). Disusun pada ukuran huruf acuan lalu
 * diperbesar atau diperkecil sebesar pengali ukuran, dan lebarnya dibatasi supaya nama panjang tidak keluar kotak.
 */
@Composable
private fun NametagPreview(name: String, style: NametagStyle) {
    val shape = RoundedCornerShape(14.dp)
    BoxWithConstraints(
        modifier = Modifier
            .padding(top = 10.dp, bottom = 4.dp)
            .fillMaxWidth()
            .height(92.dp)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xFF273444), Color(0xFF0B0F14))), shape)
            .amberOutline(shape, strong = true),
        contentAlignment = Alignment.Center
    ) {
        val sc = style.scale.coerceIn(0.5f, 2f)
        PlayerNametag(
            name = name,
            style = style,
            modifier = Modifier
                .widthIn(max = maxOf(0.dp, (maxWidth - 16.dp) / sc))
                .graphicsLayer {
                    scaleX = sc
                    scaleY = sc
                }
        )
    }
}
