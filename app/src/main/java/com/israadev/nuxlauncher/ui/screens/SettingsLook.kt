package com.israadev.nuxlauncher.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.israadev.nuxlauncher.core.models.LauncherSettings
import com.israadev.nuxlauncher.ui.components.AmberColorPickerDialog
import com.israadev.nuxlauncher.ui.components.SettingActionRow
import com.israadev.nuxlauncher.ui.components.SettingDivider
import com.israadev.nuxlauncher.ui.components.SettingFrame
import com.israadev.nuxlauncher.ui.components.SettingRowText
import com.israadev.nuxlauncher.ui.components.SettingSliderRow
import com.israadev.nuxlauncher.ui.components.SettingSwitchRow
import com.israadev.nuxlauncher.ui.components.clickable
import com.israadev.nuxlauncher.ui.i18n.Text
import com.israadev.nuxlauncher.ui.i18n.Toast
import com.israadev.nuxlauncher.ui.theme.AMBER_FONTS
import com.israadev.nuxlauncher.ui.theme.AmberFonts
import com.israadev.nuxlauncher.ui.theme.AmberUi
import com.israadev.nuxlauncher.ui.theme.FONT_CUSTOM
import com.israadev.nuxlauncher.ui.theme.OutlineStyle
import com.israadev.nuxlauncher.ui.theme.amberOutline
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private typealias UpdateSettings = ((LauncherSettings) -> LauncherSettings) -> Unit

private const val FONT_DESC = "Huruf seluruh launcher. Aksara yang tidak ada di font pilihan memakai font HP."
private const val STYLE_DESC = "Bentuk garis tepi panel, widget, dan tombol."

/** Deretan pilihan yang bisa digeser; dipakai untuk gaya tepi (juga di panel Personalisasi Desktop). */
@Composable
internal fun OutlineStyleRow(selected: String, onPick: (OutlineStyle) -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlineStyle.entries.forEach { style ->
            val isSelected = OutlineStyle.fromId(selected) == style
            Box(
                modifier = Modifier
                    .width(96.dp)
                    .height(60.dp)
                    .clip(shape)
                    .background(if (isSelected) AmberUi.Accent.copy(alpha = 0.35f) else Color(0x66000000), shape)
                    .amberOutline(shape, base = Color(0x66FFFFFF), style = style)
                    .clickable { onPick(style) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = style.label,
                    color = AmberUi.Text,
                    fontSize = 12.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    maxLines = 1
                )
            }
        }
    }
}

private val OUTLINE_COLORS = listOf("FFFFFF", "FF6FA5", "B79CFF", "5FD4FF", "7CF2B0", "FFC857")

private fun colorOfSetting(hex: String): Color = Color(0xFF000000L.or(hex.toLong(16)).toInt())

/** Isi tambahan kelompok "Tepi dan panel": gaya, tebal, dan warna tepi. */
@Composable
internal fun OutlineLookSettings(s: LauncherSettings, update: UpdateSettings) {
    fun choose(style: String = s.outlineStyle, width: Int = s.outlineWidthPct, color: String = s.outlineColor) {
        AmberUi.setOutlineLook(style, width, color)
        update { it.copy(outlineStyle = style, outlineWidthPct = width, outlineColor = color) }
    }

    SettingFrame("Gaya tepi", STYLE_DESC) {
        Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
            SettingRowText(title = "Gaya tepi", desc = STYLE_DESC)
            Box(Modifier.padding(top = 10.dp)) {
                OutlineStyleRow(s.outlineStyle) { choose(style = it.id) }
            }
        }
    }
    SettingDivider()
    var width by remember(s.outlineWidthPct) { mutableIntStateOf(s.outlineWidthPct) }
    SettingSliderRow(
        title = "Tebal tepi",
        desc = "100% setebal garis bawaan.",
        valueText = "$width%",
        value = width.toFloat(),
        valueRange = 50f..300f,
        steps = 9,
        onValueChange = { width = (it / 25f).roundToInt() * 25 },
        onValueChangeFinished = { choose(width = width) }
    )
    SettingDivider()
    var picking by remember { mutableStateOf(false) }
    SettingFrame("Warna tepi", "Otomatis mengikuti Warna UI atau aksen.") {
        Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
            SettingRowText(title = "Warna tepi", desc = "Otomatis mengikuti Warna UI atau aksen.")
            Row(
                modifier = Modifier.padding(top = 10.dp).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Chip("Otomatis", s.outlineColor.isEmpty()) { choose(color = "") }
                OUTLINE_COLORS.forEach { hex ->
                    val selected = s.outlineColor.equals(hex, ignoreCase = true)
                    Box(
                        Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(colorOfSetting(hex), CircleShape)
                            .border(if (selected) 3.dp else 1.dp, if (selected) AmberUi.Accent else AmberUi.BorderStrong, CircleShape)
                            .clickable { choose(color = hex) }
                    )
                }
                Chip("+", s.outlineColor.isNotEmpty() && OUTLINE_COLORS.none { it.equals(s.outlineColor, true) }) {
                    picking = true
                }
            }
        }
    }
    if (picking) {
        AmberColorPickerDialog(
            title = "Warna tepi",
            initial = listOf(if (s.outlineColor.length == 6) colorOfSetting(s.outlineColor) else AmberUi.AccentSoft),
            onDismiss = { picking = false },
            onConfirm = { picked ->
                picking = false
                picked.firstOrNull()?.let { c ->
                    fun channel(v: Float) = (v * 255).roundToInt().coerceIn(0, 255)
                    choose(color = "%02X%02X%02X".format(channel(c.red), channel(c.green), channel(c.blue)))
                }
            }
        )
    }
}

@Composable
private fun Chip(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (selected) AmberUi.Accent.copy(alpha = 0.40f) else AmberUi.SurfaceRaised, shape)
            .border(1.dp, if (selected) AmberUi.AccentEdge else AmberUi.BorderStrong, shape)
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text = label, color = AmberUi.Text, fontSize = 13.sp, maxLines = 1)
    }
}

/** Kartu pilihan font; tiap kartu ditulis dengan fontnya sendiri. Juga dipakai panel Personalisasi Desktop. */
@Composable
internal fun FontChoiceRow(s: LauncherSettings, update: UpdateSettings) {
    val context = LocalContext.current
    val custom = if (s.uiCustomFont.isEmpty()) emptyList() else {
        listOf(FONT_CUSTOM to s.uiCustomFontName.ifEmpty { "Font sendiri" })
    }
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        (AMBER_FONTS.map { it.id to it.label } + custom).forEach { (id, label) ->
            val selected = s.uiFont == id
            val family = remember(id, s.uiCustomFont) { AmberFonts.familyFor(context, id, s.uiCustomFont) }
            Column(
                modifier = Modifier
                    .width(108.dp)
                    .clip(shape)
                    .background(if (selected) AmberUi.Accent.copy(alpha = 0.35f) else AmberUi.SurfaceRaised, shape)
                    .border(1.dp, if (selected) AmberUi.AccentEdge else AmberUi.Border, shape)
                    .clickable { update { it.copy(uiFont = id) } }
                    .padding(vertical = 10.dp, horizontal = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                androidx.compose.material3.Text(
                    text = "Aa 123",
                    color = AmberUi.Text,
                    fontSize = 19.sp,
                    fontFamily = family ?: androidx.compose.ui.text.font.FontFamily.Default,
                    maxLines = 1
                )
                Text(text = label, color = AmberUi.TextDim, fontSize = 11.sp, maxLines = 1)
            }
        }
    }
}

/** Kelompok "Huruf" di Pengaturan > Tampilan > Tema. */
@Composable
internal fun FontGroup(s: LauncherSettings, update: UpdateSettings) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                val shown = try {
                    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                        ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
                } catch (_: Throwable) {
                    null
                }
                AmberFonts.importCustom(context, uri)?.let { it to (shown ?: "").substringBeforeLast('.') }
            }
            if (result == null) {
                Toast.makeText(context, "Font tidak bisa dipakai. Pilih berkas .ttf atau .otf.", Toast.LENGTH_LONG).show()
            } else {
                update { it.copy(uiFont = FONT_CUSTOM, uiCustomFont = result.first, uiCustomFontName = result.second) }
            }
        }
    }

    AppearanceGroup(Icons.Outlined.TextFields, "Huruf", "Font, ukuran huruf, dan angka jam") {
        SettingFrame("Font", FONT_DESC) {
            Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                SettingRowText(title = "Font", desc = FONT_DESC)
                Box(Modifier.padding(top = 10.dp)) { FontChoiceRow(s, update) }
            }
        }
        SettingDivider()
        SettingActionRow(
            title = "Pakai font sendiri",
            desc = "Pilih berkas .ttf atau .otf dari HP. Pastikan lisensinya mengizinkan kamu memakainya.",
            actionLabel = "Pilih",
            onClick = { picker.launch(arrayOf("*/*")) }
        )
        SettingDivider()
        var size by remember(s.uiTextScalePct) { mutableIntStateOf(s.uiTextScalePct) }
        SettingSliderRow(
            title = "Ukuran huruf",
            desc = "Hanya teks yang membesar atau mengecil. Berguna untuk font yang terlihat terlalu besar.",
            valueText = "$size%",
            value = size.toFloat(),
            valueRange = 85f..120f,
            steps = 6,
            onValueChange = { size = (it / 5f).roundToInt() * 5 },
            onValueChangeFinished = { update { it.copy(uiTextScalePct = size) } }
        )
        SettingDivider()
        SettingSwitchRow(
            title = "Jam bergaya titik",
            desc = "Jam di widget Desktop memakai angka titik-titik (font Doto).",
            checked = s.clockDotFont,
            onCheckedChange = { on -> update { it.copy(clockDotFont = on) } }
        )
    }
}
