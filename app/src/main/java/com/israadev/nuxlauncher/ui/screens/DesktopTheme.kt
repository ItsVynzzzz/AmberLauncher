package com.israadev.nuxlauncher.ui.screens

import com.israadev.nuxlauncher.ui.theme.amberOutline
import android.content.Context
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.israadev.nuxlauncher.core.desktop.DesktopBar
import com.israadev.nuxlauncher.core.models.LauncherSettings
import com.israadev.nuxlauncher.core.settings.SettingsManager
import com.israadev.nuxlauncher.ui.components.AccentSwatchRow
import com.israadev.nuxlauncher.ui.components.UI_TINT_PRESETS
import com.israadev.nuxlauncher.ui.components.UiTintSwatchRow
import com.israadev.nuxlauncher.ui.components.clickable
import com.israadev.nuxlauncher.ui.i18n.Text
import com.israadev.nuxlauncher.ui.theme.AMBER_ACCENTS
import com.israadev.nuxlauncher.ui.theme.AMBER_QUICK_GRADIENT_IDS
import com.israadev.nuxlauncher.ui.theme.AMBER_QUICK_SOLID_IDS
import com.israadev.nuxlauncher.ui.theme.AmberGlassKind
import com.israadev.nuxlauncher.ui.theme.AmberStyle
import com.israadev.nuxlauncher.ui.theme.AmberUi
import com.israadev.nuxlauncher.ui.theme.amberGlass
import kotlin.math.roundToInt

/*
 * Panel Personalisasi untuk Mode Desktop (tab Tema dan Taskbar): tema launcher dan taskbar bisa diubah tanpa membuka Pengaturan. Panel tumbuh ke atas dari taskbar
 * dan tetap menempel di bawah, jadi desktop di atasnya masih terlihat dan hasilnya langsung kelihatan.
 *
 * Isinya pengaturan yang sama dengan Pengaturan > Tampilan > Warna & gaya (aksen, gaya, Warna UI, tepi, kepekatan panel),
 * memakai pemilih warna yang sama dan disimpan di tempat yang sama, jadi keduanya selalu sejalan. Slider baru diterapkan
 * dan disimpan saat jari diangkat (seperti di Pengaturan) supaya seluruh layar tidak digambar ulang di tiap geseran.
 */

/** Lebar panel. Dua baris lingkaran warna (6 x 44dp) butuh sekitar 314dp, ditambah tepi kiri dan kanan. */
internal val ThemeFlyoutWidth = 346.dp

/** Menyimpan perubahan tema ke berkas pengaturan. Pemanggil menerapkannya ke [AmberUi] sendiri. */
private fun saveTheme(context: Context, change: LauncherSettings.() -> LauncherSettings) {
    SettingsManager.updateSettings(context, SettingsManager.settings.value.change())
}

/** Semua pengaturan tema kembali ke bawaan (nilainya diambil dari LauncherSettings sendiri, tidak diketik ulang di sini). */
private fun resetTheme(context: Context) {
    val d = LauncherSettings()
    AmberUi.setAccent(d.accentColor)
    AmberUi.setStyle(d.uiStyle)
    AmberUi.setTint(d.uiTintOn, d.simpleHue, d.simpleTone)
    AmberUi.setOutline(d.outlineOn, d.outlineStrength, d.outlineFollowAccent)
    AmberUi.setOutlineLook(d.outlineStyle, d.outlineWidthPct, d.outlineColor)
    AmberUi.setPanelOpacity(d.panelOpacityPct)
    saveTheme(context) {
        copy(
            accentColor = d.accentColor,
            uiStyle = d.uiStyle,
            uiTintOn = d.uiTintOn,
            simpleHue = d.simpleHue,
            simpleTone = d.simpleTone,
            outlineOn = d.outlineOn,
            outlineStrength = d.outlineStrength,
            outlineFollowAccent = d.outlineFollowAccent,
            panelOpacityPct = d.panelOpacityPct,
            outlineStyle = d.outlineStyle,
            outlineWidthPct = d.outlineWidthPct,
            outlineColor = d.outlineColor,
            uiFont = d.uiFont,
            uiTextScalePct = d.uiTextScalePct,
            clockDotFont = d.clockDotFont
        )
    }
}

/** Pilihan taskbar kembali ke bawaan (nilainya diambil dari LauncherSettings sendiri). */
private fun resetTaskbar(context: Context) {
    val d = LauncherSettings()
    saveTheme(context) {
        copy(
            desktopBarHeight = d.desktopBarHeight,
            desktopBarCenter = d.desktopBarCenter,
            desktopBarFloating = d.desktopBarFloating,
            desktopShowRam = d.desktopShowRam,
            desktopShowBattery = d.desktopShowBattery,
            desktopShowClock = d.desktopShowClock
        )
    }
}

/** Muncul dari taskbar: melebar ke atas dengan pangkal di sudut kanan bawah (tempat tombol Tema berada). */
@Composable
internal fun ExpandUp(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(durationMillis = 180, easing = FastOutSlowInEasing)) }
    Box(
        modifier = modifier.graphicsLayer {
            val p = progress.value
            alpha = p
            scaleY = 0.8f + 0.2f * p
            scaleX = 0.97f + 0.03f * p
            transformOrigin = TransformOrigin(1f, 1f)
        }
    ) { content() }
}

@Composable
internal fun ThemeFlyout(width: Dp, maxHeight: Dp, attached: Boolean = true, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val s by SettingsManager.settings.collectAsState()
    // Menempel di taskbar: sudut atasnya bulat, sisi bawahnya rata dengan taskbar. Taskbar melayang: bulat semua.
    val shape = if (attached) RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp) else RoundedCornerShape(16.dp)

    var tab by remember { mutableIntStateOf(0) }

    Column(
        modifier = modifier
            .width(width)
            .heightIn(max = maxHeight)
            .clip(shape)
            .amberGlass(shape, AmberGlassKind.Home)
            .blockPointer()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 10.dp, top = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.Palette,
                contentDescription = null,
                tint = AmberUi.AccentSoft,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Personalisasi",
                color = AmberUi.Text,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
            ResetPill(label = if (tab == 0) "Atur ulang tema" else "Atur ulang taskbar") {
                if (tab == 0) resetTheme(context) else resetTaskbar(context)
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ThemeChip(label = "Tema", selected = tab == 0, modifier = Modifier.weight(1f)) { tab = 0 }
            ThemeChip(label = "Taskbar", selected = tab == 1, modifier = Modifier.weight(1f)) { tab = 1 }
        }
        if (tab == 0) {
            Text(
                text = "Perubahan tema berlaku di seluruh launcher.",
                color = AmberUi.TextDim,
                fontSize = 11.sp,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp)
            )
        }

        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 14.dp)
        ) {
            if (tab == 0) ThemeTab(s, context) else TaskbarTab(s, context)
        }
    }
}

@Composable
private fun ThemeTab(s: LauncherSettings, context: Context) {
    // Nilai slider selama digeser. Baru diterapkan dan disimpan saat jari diangkat.
    var tone by remember(s.simpleTone) { mutableIntStateOf(s.simpleTone) }
    var strength by remember(s.outlineStrength) { mutableIntStateOf(s.outlineStrength) }
    var opacity by remember(s.panelOpacityPct) { mutableIntStateOf(s.panelOpacityPct) }

    val solids = remember { AMBER_ACCENTS.filter { it.id in AMBER_QUICK_SOLID_IDS } }
    val gradients = remember { AMBER_ACCENTS.filter { it.id in AMBER_QUICK_GRADIENT_IDS } }
    // Liquid Glass butuh Android 12 ke atas. Di bawah itu hanya Default yang ada, jadi pilihannya disembunyikan.
    val styles = remember { AmberStyle.entries.filter { it == AmberStyle.DEFAULT || Build.VERSION.SDK_INT >= Build.VERSION_CODES.S } }

    ThemeLabel("Aksen warna")
    Box(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
        AccentSwatchRow(
            accents = solids,
            selectedId = s.accentColor,
            gradient = false,
            onPick = { id ->
                AmberUi.setAccent(id)
                saveTheme(context) { copy(accentColor = id) }
            }
        )
    }
    ThemeLabel("Gradient halus", top = 0.dp)
    Box(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
        AccentSwatchRow(
            accents = gradients,
            selectedId = s.accentColor,
            gradient = true,
            onPick = { id ->
                AmberUi.setAccent(id)
                saveTheme(context) { copy(accentColor = id) }
            }
        )
    }

    if (styles.size > 1) {
        ThemeLabel("Gaya tampilan", top = 4.dp)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            styles.forEach { style ->
                ThemeChip(
                    label = style.label,
                    selected = AmberStyle.fromId(s.uiStyle) == style,
                    modifier = Modifier.weight(1f)
                ) {
                    AmberUi.setStyle(style.id)
                    saveTheme(context) { copy(uiStyle = style.id) }
                }
            }
        }
    }

    ThemeLabel("Warna UI", top = 14.dp)
    Box(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
        UiTintSwatchRow(
            presets = UI_TINT_PRESETS,
            tintOn = s.uiTintOn,
            hue = s.simpleHue,
            tone = s.simpleTone,
            onBlack = {
                AmberUi.setTint(false, s.simpleHue, s.simpleTone)
                saveTheme(context) { copy(uiTintOn = false) }
            },
            onPick = { h, t ->
                AmberUi.setTint(true, h, t)
                saveTheme(context) { copy(uiTintOn = true, simpleHue = h, simpleTone = t) }
            }
        )
    }
    if (s.uiTintOn) {
        ThemeSlider(
            title = "Kepekatan warna",
            valueText = "$tone%",
            value = tone.toFloat(),
            range = 0f..100f,
            steps = 19,
            onChange = { tone = ((it / 5f).roundToInt() * 5).coerceIn(0, 100) },
            onFinish = {
                AmberUi.setTint(true, s.simpleHue, tone)
                saveTheme(context) { copy(simpleTone = tone) }
            }
        )
    }

    ThemeSwitch(title = "Tepi panel", checked = s.outlineOn, topPadding = 8.dp) { on ->
        AmberUi.setOutline(on, s.outlineStrength, s.outlineFollowAccent)
        saveTheme(context) { copy(outlineOn = on) }
    }
    if (s.outlineOn) {
        ThemeLabel("Gaya tepi", top = 4.dp)
        OutlineStyleRow(s.outlineStyle) { style ->
            AmberUi.setOutlineLook(style.id, s.outlineWidthPct, s.outlineColor)
            saveTheme(context) { copy(outlineStyle = style.id) }
        }
        ThemeSlider(
            title = "Kekuatan tepi",
            valueText = "$strength%",
            value = strength.toFloat(),
            range = 30f..200f,
            steps = 16,
            onChange = { strength = ((it / 10f).roundToInt() * 10).coerceIn(30, 200) },
            onFinish = {
                AmberUi.setOutline(true, strength, s.outlineFollowAccent)
                saveTheme(context) { copy(outlineStrength = strength) }
            }
        )
        ThemeSwitch(title = "Tepi ikut warna aksen", checked = s.outlineFollowAccent) { follow ->
            AmberUi.setOutline(true, s.outlineStrength, follow)
            saveTheme(context) { copy(outlineFollowAccent = follow) }
        }
    }
    ThemeSlider(
        title = "Kepekatan panel",
        valueText = "$opacity%",
        value = opacity.toFloat(),
        range = 60f..140f,
        steps = 7,
        onChange = { opacity = ((it / 10f).roundToInt() * 10).coerceIn(60, 140) },
        onFinish = {
            AmberUi.setPanelOpacity(opacity)
            saveTheme(context) { copy(panelOpacityPct = opacity) }
        }
    )
    ThemeLabel("Font")
    FontChoiceRow(s) { change -> SettingsManager.updateSettings(context, change(SettingsManager.settings.value)) }
}

@Composable
private fun TaskbarTab(s: LauncherSettings, context: Context) {
    // Tinggi dipilih lewat slider dan baru diterapkan saat jari diangkat (taskbar dan area ikon dihitung ulang sekali).
    var height by remember(s.desktopBarHeight) { mutableIntStateOf(DesktopBar.height(s.desktopBarHeight)) }

    ThemeSlider(
        title = "Tinggi taskbar",
        valueText = "$height dp",
        value = height.toFloat(),
        range = DesktopBar.MIN_HEIGHT.toFloat()..DesktopBar.MAX_HEIGHT.toFloat(),
        steps = (DesktopBar.MAX_HEIGHT - DesktopBar.MIN_HEIGHT) / DesktopBar.STEP - 1,
        onChange = { height = DesktopBar.height(it.roundToInt()) },
        onFinish = { saveTheme(context) { copy(desktopBarHeight = height) } }
    )

    ThemeLabel("Letak tombol", top = 12.dp)
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ThemeChip(label = "Rata kiri", selected = !s.desktopBarCenter, modifier = Modifier.weight(1f)) {
            saveTheme(context) { copy(desktopBarCenter = false) }
        }
        ThemeChip(label = "Rata tengah", selected = s.desktopBarCenter, modifier = Modifier.weight(1f)) {
            saveTheme(context) { copy(desktopBarCenter = true) }
        }
    }

    ThemeSwitch(title = "Taskbar melayang", checked = s.desktopBarFloating, topPadding = 8.dp) { on ->
        saveTheme(context) { copy(desktopBarFloating = on) }
    }

    ThemeLabel("Tampil di taskbar", top = 8.dp)
    ThemeSwitch(title = "Tampilkan RAM", checked = s.desktopShowRam) { on ->
        saveTheme(context) { copy(desktopShowRam = on) }
    }
    ThemeSwitch(title = "Tampilkan baterai", checked = s.desktopShowBattery) { on ->
        saveTheme(context) { copy(desktopShowBattery = on) }
    }
    ThemeSwitch(title = "Tampilkan jam", checked = s.desktopShowClock) { on ->
        saveTheme(context) { copy(desktopShowClock = on) }
    }
}

@Composable
private fun ThemeLabel(text: String, top: Dp = 12.dp) {
    Text(
        text = text,
        color = AmberUi.TextDim,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(top = top, bottom = 8.dp)
    )
}

@Composable
private fun ResetPill(label: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier = Modifier
            .clip(shape)
            .amberOutline(shape)
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Outlined.Restore,
            contentDescription = null,
            tint = AmberUi.TextDim,
            modifier = Modifier.size(14.dp)
        )
        Spacer(Modifier.width(5.dp))
        Text(text = label, color = AmberUi.TextDim, fontSize = 11.sp, maxLines = 1)
    }
}

@Composable
private fun ThemeChip(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .then(
                if (selected) {
                    Modifier
                        .background(AmberUi.AccentBrush, shape)
                        .border(1.dp, AmberUi.AccentEdge, shape)
                } else {
                    Modifier
                        .background(AmberUi.GhostFill, shape)
                        .amberOutline(shape)
                }
            )
            .clickable { onClick() }
            .padding(vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else AmberUi.Text,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1
        )
    }
}

@Composable
private fun ThemeSwitch(
    title: String,
    checked: Boolean,
    topPadding: Dp = 0.dp,
    onChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = topPadding)
            .clickable { onChange(!checked) }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = title, color = AmberUi.Text, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = AmberUi.Accent,
                checkedBorderColor = AmberUi.AccentEdge,
                uncheckedThumbColor = AmberUi.TextDim,
                uncheckedTrackColor = AmberUi.SurfaceRaised,
                uncheckedBorderColor = AmberUi.BorderStrong
            )
        )
    }
}

@Composable
private fun ThemeSlider(
    title: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    onChange: (Float) -> Unit,
    onFinish: () -> Unit
) {
    Column(Modifier.fillMaxWidth().padding(top = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = title, color = AmberUi.Text, fontSize = 13.sp, modifier = Modifier.weight(1f))
            Text(text = valueText, color = AmberUi.TextDim, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            onValueChangeFinished = onFinish,
            valueRange = range,
            steps = steps,
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = AmberUi.AccentSoft,
                inactiveTrackColor = AmberUi.BorderStrong,
                activeTickColor = Color.Transparent,
                inactiveTickColor = Color.Transparent
            )
        )
    }
}
