package com.israadev.nuxlauncher.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.israadev.nuxlauncher.ui.i18n.Text
import com.israadev.nuxlauncher.ui.screens.AmberPillButton
import com.israadev.nuxlauncher.ui.theme.AmberUi
import com.israadev.nuxlauncher.ui.theme.amberGlass

/*
 * Potongan tampilan yang dipakai bersama oleh halaman "Versi loader" (NuxLoaderVersionDialog) dan halaman "OptiFine"
 * (NuxOptiFineDialog): kartu kaca, lencana kecil, kartu pesan, dan konfirmasi di tempat.
 */

/** Kartu kaca bersudut besar untuk satu kelompok isi. */
@Composable
internal fun LoaderPageCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .amberGlass(shape)
            .padding(16.dp),
        content = content
    )
}

/** Lencana kecil di samping nama versi: "Terpasang", "Terbaru", "Preview", dan sebagainya. */
@Composable
internal fun LoaderPageBadge(text: String, tint: Color = AmberUi.AccentSoft) {
    Text(
        text = text,
        color = tint,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        modifier = Modifier
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.16f), CircleShape)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    )
}

/** Kartu pesan: judul tebal (opsional) dan isi. [danger] = bingkai dan judul merah. */
@Composable
internal fun LoaderPageNote(
    message: String,
    modifier: Modifier = Modifier,
    title: String? = null,
    danger: Boolean = false
) {
    val shape = RoundedCornerShape(24.dp)
    val tone = if (danger) AmberUi.Danger else AmberUi.AccentSoft
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(tone.copy(alpha = 0.08f), shape)
            .border(1.dp, tone.copy(alpha = 0.45f), shape)
            .padding(14.dp)
    ) {
        if (title != null) {
            Text(
                text = title,
                color = if (danger) AmberUi.Danger else AmberUi.Text,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
        }
        Text(
            text = message,
            color = AmberUi.TextDim,
            fontSize = 12.sp,
            lineHeight = 17.sp,
            modifier = Modifier.padding(top = if (title != null) 4.dp else 0.dp)
        )
    }
}

/** Konfirmasi di tempat (bukan jendela lain): pesan, lalu Batal dan tombol aksi. [danger] = aksi merah. */
@Composable
internal fun LoaderPageConfirm(
    title: String,
    message: String,
    confirmText: String,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    danger: Boolean = false
) {
    val shape = RoundedCornerShape(24.dp)
    val tone = if (danger) AmberUi.Danger else AmberUi.AccentSoft
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(tone.copy(alpha = 0.10f), shape)
            .border(1.dp, tone.copy(alpha = 0.55f), shape)
            .padding(14.dp)
    ) {
        Text(
            text = title,
            color = if (danger) AmberUi.Danger else AmberUi.Text,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp
        )
        Text(
            text = message,
            color = AmberUi.TextDim,
            fontSize = 12.sp,
            lineHeight = 17.sp,
            modifier = Modifier.padding(top = 4.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AmberPillButton(
                text = "Batal",
                onClick = onCancel,
                filled = false,
                modifier = Modifier.weight(1f)
            )
            AmberPillButton(
                text = confirmText,
                onClick = onConfirm,
                filled = !danger,
                danger = danger,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
