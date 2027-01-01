package com.israadev.nuxlauncher.ui.screens

import com.israadev.nuxlauncher.ui.theme.withFont
import com.israadev.nuxlauncher.ui.theme.AmberFonts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.israadev.nuxlauncher.ui.i18n.Text

/**
 * Tema Material 3 untuk dialog pengaturan tombol kontrol: gelap hangat dengan amber lembut (bukan kuning terang), supaya
 * komponen M3 (kartu tonal, chip, saklar, penggeser, tombol) tampil serasi dan tidak jatuh ke warna terang bawaan.
 * Dipakai [ControlButtonDialog] dan bagian makro yang juga dipakai dialog makro fisik ([ControlDialogTheme]).
 */
internal val ControlDialogScheme = darkColorScheme(
    primary = Color(0xFFFFC857),
    onPrimary = Color(0xFF3F2E00),
    primaryContainer = Color(0xFF5B4300),
    onPrimaryContainer = Color(0xFFFFDEA3),
    inversePrimary = Color(0xFF7C5800),
    secondary = Color(0xFFDBC5A0),
    onSecondary = Color(0xFF3D2F15),
    secondaryContainer = Color(0xFF54452A),
    onSecondaryContainer = Color(0xFFF8E0BB),
    tertiary = Color(0xFFB8CEA1),
    onTertiary = Color(0xFF243515),
    tertiaryContainer = Color(0xFF3A4C2A),
    onTertiaryContainer = Color(0xFFD4EABB),
    background = Color(0xFF17130B),
    onBackground = Color(0xFFEBE1D4),
    surface = Color(0xFF17130B),
    onSurface = Color(0xFFEBE1D4),
    surfaceVariant = Color(0xFF4D4639),
    onSurfaceVariant = Color(0xFFD0C5B4),
    surfaceTint = Color(0xFFFFC857),
    inverseSurface = Color(0xFFEBE1D4),
    inverseOnSurface = Color(0xFF342F27),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF998F80),
    outlineVariant = Color(0xFF4D4639),
    scrim = Color.Black,
    surfaceBright = Color(0xFF3E392F),
    surfaceDim = Color(0xFF17130B),
    surfaceContainerLowest = Color(0xFF110E07),
    surfaceContainerLow = Color(0xFF1F1B13),
    surfaceContainer = Color(0xFF241F17),
    surfaceContainerHigh = Color(0xFF2E2921),
    surfaceContainerHighest = Color(0xFF39342B)
)

/** Skala huruf M3 yang sedikit dirapatkan, karena dialog ini tampil di layar HP landscape. */
internal val ControlDialogTypography = Typography(
    titleLarge = TextStyle(fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.1.sp),
    titleSmall = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.1.sp),
    bodyLarge = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodyMedium = TextStyle(fontSize = 12.5.sp, lineHeight = 17.sp, letterSpacing = 0.1.sp),
    bodySmall = TextStyle(fontSize = 11.sp, lineHeight = 15.sp, letterSpacing = 0.2.sp),
    labelLarge = TextStyle(fontSize = 12.5.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.1.sp),
    labelMedium = TextStyle(fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.3.sp),
    labelSmall = TextStyle(fontSize = 10.sp, lineHeight = 13.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.3.sp)
)

/** Membungkus isi dengan tema dialog kontrol (warna M3, huruf, dan warna isi bawaan). */
@Composable
internal fun ControlDialogTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = ControlDialogScheme, typography = ControlDialogTypography.withFont(AmberFonts.family)) {
        CompositionLocalProvider(LocalContentColor provides ControlDialogScheme.onSurface) {
            content()
        }
    }
}

/**
 * Pilihan satu-dari-beberapa bergaya chip M3: terpilih = isian tonal + tanda centang, tidak terpilih = hanya garis tepi.
 * Dipakai untuk pilihan di dialog tombol (kapan muncul, jenis makro, warna ikon, dan lain-lain).
 */
@Composable
internal fun ControlChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = ControlDialogScheme
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 34.dp),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) cs.secondaryContainer else Color.Transparent,
        contentColor = if (selected) cs.onSecondaryContainer else cs.onSurfaceVariant,
        border = if (selected) null else BorderStroke(1.dp, cs.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selected) {
                Icon(imageVector = Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
            }
            Text(
                text = label,
                style = ControlDialogTypography.labelLarge.copy(fontFamily = AmberFonts.family),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
