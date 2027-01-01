package com.israadev.nuxlauncher.ui.components

import com.israadev.nuxlauncher.ui.theme.AmberFonts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.israadev.nuxlauncher.ui.i18n.Text
import com.israadev.nuxlauncher.ui.theme.Amber
import com.israadev.nuxlauncher.ui.theme.AmberUi
import com.israadev.nuxlauncher.ui.theme.amberGlass

/**
 * Dialog ketik angka untuk penggeser, seperti dialog "Skala Resolusi" di Zalith 2: ketuk angka di samping
 * penggeser, ketik nilai yang pas dengan keyboard, tanpa menggeser pelan-pelan. Angka yang sudah ada langsung
 * terpilih semua, jadi cukup mengetik angka baru. Nilai di luar [min]..[max] tidak bisa disimpan; rentangnya
 * ditulis di bawah kolom dan memerah bila angkanya di luar rentang.
 *
 * [unit] adalah satuan yang tampil di belakang angka ("%", "dp", "MB"; kosong bila tidak ada).
 */
@Composable
fun NumberEditDialog(
    title: String,
    value: Int,
    min: Int,
    max: Int,
    unit: String,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    val start = (if (min <= max) value.coerceIn(min, max) else value).toString()
    var field by remember { mutableStateOf(TextFieldValue(start, TextRange(0, start.length))) }
    val typed = field.text.toIntOrNull()
    val valid = typed != null && typed in min..max
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        focus.requestFocus()
        keyboard?.show()
    }
    val submit = {
        if (valid && typed != null) onConfirm(typed)
    }
    val cleanUnit = unit.trim()

    AmberAlert(
        onDismissRequest = onDismiss,
        title = title,
        icon = "sliders",
        accent = Amber.Yellow,
        actions = {
            AmberButton(
                text = "Batal",
                onClick = onDismiss,
                style = AmberButtonStyle.Ghost
            )
            AmberButton(
                text = "Simpan",
                onClick = { submit() },
                style = AmberButtonStyle.Primary,
                enabled = valid
            )
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(CircleShape)
                .amberGlass(CircleShape)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BasicTextField(
                value = field,
                onValueChange = { input ->
                    // Hanya angka; tanda minus hanya di depan dan hanya bila rentangnya memang punya nilai negatif.
                    val clean = input.text
                        .filterIndexed { i, ch -> ch.isDigit() || (ch == '-' && i == 0 && min < 0) }
                        .take(6)
                    field = if (clean == input.text) input else TextFieldValue(clean, TextRange(clean.length))
                },
                textStyle = TextStyle(
                    fontFamily = AmberFonts.family,
                    color = AmberUi.Text,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Medium
                ),
                cursorBrush = SolidColor(AmberUi.AccentSoft),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focus)
                    .textPointer()
            )
            if (cleanUnit.isNotEmpty()) {
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = cleanUnit, color = AmberUi.TextDim, fontSize = 15.sp, maxLines = 1)
            }
        }
        Text(
            text = "$min - $max$cleanUnit",
            color = if (typed != null && !valid) AmberUi.Danger else AmberUi.TextDim,
            fontSize = 12.sp,
            modifier = Modifier.padding(start = 8.dp, top = 8.dp)
        )
    }
}

/**
 * Angka nilai di samping penggeser yang bisa diketuk: membuka [NumberEditDialog] untuk mengetik nilainya.
 * [text] adalah tulisan yang tampil (mis. "75%"), sedangkan [value], [min], [max] dan [unit] dipakai dialog.
 * Diberi kotak tipis supaya terlihat bisa diketuk; lebar minimalnya menjaga baris tidak bergeser saat angka
 * berganti digit. Dialog hanya dibuat saat diketuk, jadi tanpa biaya selama penggeser dipakai biasa.
 */
@Composable
fun EditableValue(
    text: String,
    title: String,
    value: Int,
    min: Int,
    max: Int,
    unit: String,
    onSet: (Int) -> Unit,
    modifier: Modifier = Modifier,
    color: Color = AmberUi.Text,
    fontSize: TextUnit = 14.sp,
    fontWeight: FontWeight = FontWeight.Bold,
    enabled: Boolean = true
) {
    var open by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(10.dp)
    val chip = modifier
        .heightIn(min = 30.dp)
        .clip(shape)
        .background(Color.White.copy(alpha = 0.08f))
        .border(1.dp, AmberUi.BorderStrong, shape)
    Box(
        modifier = (if (enabled) chip.amberTap { open = true } else chip).padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text = text, color = color, fontSize = fontSize, fontWeight = fontWeight, maxLines = 1)
    }
    if (open) {
        NumberEditDialog(
            title = title,
            value = value,
            min = min,
            max = max,
            unit = unit,
            onDismiss = { open = false },
            onConfirm = { n ->
                open = false
                onSet(n)
            }
        )
    }
}
