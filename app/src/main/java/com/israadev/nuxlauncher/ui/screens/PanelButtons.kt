package com.israadev.nuxlauncher.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Checkroom
import androidx.compose.material.icons.outlined.DashboardCustomize
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Gamepad
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.israadev.nuxlauncher.core.panel.PanelPlacement
import com.israadev.nuxlauncher.ui.components.amberPress
import com.israadev.nuxlauncher.ui.components.clickable
import com.israadev.nuxlauncher.ui.i18n.Tr
import com.israadev.nuxlauncher.ui.theme.AmberGlassKind
import com.israadev.nuxlauncher.ui.theme.AmberUi
import com.israadev.nuxlauncher.ui.theme.NuxColors
import com.israadev.nuxlauncher.ui.theme.amberGlass

/** Tombol tambahan yang bisa dipasang di Home Panel. Semuanya fungsi yang memang sudah ada di launcher. */
internal enum class PanelAction(val id: String, val label: String, val icon: ImageVector) {
    WARDROBE("x.wardrobe", "Wardrobe", Icons.Outlined.Checkroom),
    RENDERER("x.renderer", "Renderer", Icons.Outlined.Memory),
    NEW_INSTANCE("x.newinstance", "Buat Instance", Icons.Outlined.AddBox),
    CONTENT("x.content", "Kelola konten", Icons.Outlined.Inventory2),
    FOLDER("x.folder", "Buka folder", Icons.Outlined.Folder),
    RESOURCE_PACKS("x.resourcepacks", "Resource Pack", Icons.Outlined.Layers),
    SHADERS("x.shaders", "Shader", Icons.Outlined.WbSunny),
    CONTROLS("x.controls", "Atur kontrol", Icons.Outlined.Gamepad),
    WALLPAPER("x.wallpaper", "Wallpaper", Icons.Outlined.Image),
    EFFECTS("x.effects", "Efek beranda", Icons.Outlined.AutoAwesome),
    LAYOUT("x.layout", "Atur tata letak", Icons.Outlined.DashboardCustomize)
}

/** Pilihan warna latar tombol; kunci disimpan di pengaturan. */
internal val PANEL_COLORS: List<Pair<String, Color>> = listOf(
    "red" to Color(0xFFD64545),
    "orange" to Color(0xFFE8822E),
    "yellow" to Color(0xFFF2C94C),
    "green" to Color(0xFF3FA45B),
    "teal" to Color(0xFF1F9E9A),
    "blue" to Color(0xFF2F6FE0),
    "purple" to Color(0xFF7E57C2),
    "pink" to Color(0xFFD9548F),
    "black" to Color(0xFF15161B),
    "white" to Color(0xFFF2F2F2)
)

internal fun panelColor(key: String): Color? = PANEL_COLORS.firstOrNull { it.first == key }?.second

/** Tulisan gelap untuk latar terang. */
internal fun panelInk(key: String): Color = if (key == "white" || key == "yellow") Color(0xFF17181C) else Color.White

/**
 * Tombol yang tampilannya bisa diatur: gaya (kaca, aksen, gelap, polos), bentuk, isi (ikon, teks, keduanya), warna, dan
 * nama. Pengaturan kosong memakai [defaultShape] dan [defaultContent].
 */
@Composable
internal fun PanelButton(
    label: String,
    icon: ImageVector,
    look: PanelPlacement,
    enabled: Boolean = true,
    defaultShape: String = "round",
    defaultContent: String = "both",
    onClick: () -> Unit
) {
    val shape: Shape = when (look.shape.ifEmpty { defaultShape }) {
        "square" -> RoundedCornerShape(4.dp)
        "pill" -> CircleShape
        else -> RoundedCornerShape(18.dp)
    }
    val content = look.content.ifEmpty { defaultContent }
    val custom = panelColor(look.color)
    val ink = if (custom != null) panelInk(look.color) else AmberUi.Text
    val background = when {
        custom != null -> Modifier.background(custom, shape)
        look.style == "accent" -> Modifier.background(AmberUi.AccentBrush, shape).border(1.5.dp, AmberUi.AccentEdge, shape)
        look.style == "dark" -> Modifier.background(NuxColors.Ink.copy(alpha = 0.88f), shape)
        look.style == "clear" -> Modifier
        else -> Modifier.amberGlass(shape, AmberGlassKind.Home)
    }
    // Nama buatan pengguna ditampilkan apa adanya; nama bawaan ikut bahasa launcher
    val text = look.label.ifEmpty { Tr.t(label) }
    Row(
        modifier = Modifier
            .fillMaxSize()
            .alpha(if (enabled) 1f else 0.55f)
            .amberPress(enabled = enabled)
            .clip(shape)
            .then(background)
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (content != "text") {
            Icon(icon, text, tint = ink, modifier = Modifier.size(21.dp))
        }
        if (content != "icon") {
            androidx.compose.material3.Text(
                text = text,
                color = ink,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = if (content == "text") 0.dp else 8.dp)
            )
        }
    }
}
