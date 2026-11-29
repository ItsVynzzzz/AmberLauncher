package com.israadev.nuxlauncher.ui.screens

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import com.israadev.nuxlauncher.ui.components.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Gamepad
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.israadev.nuxlauncher.ui.i18n.Text
import com.israadev.nuxlauncher.ui.i18n.Tr

/** Pilihan kecil editor tata letak yang diingat: mode grid dan tempat bar atas setelah digeser. */
internal object ControlEditorPrefs {
    private const val NAME = "AmberControlEditor"
    private const val KEY_GRID = "grid"
    private const val KEY_BAR_X = "bar_x"
    private const val KEY_BAR_Y = "bar_y"

    private fun prefs(context: Context) = context.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    fun grid(context: Context): Boolean = prefs(context).getBoolean(KEY_GRID, false)

    fun saveGrid(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean(KEY_GRID, on).apply()
    }

    /** Posisi bar sebagai bagian 0..1 dari ruang kosong layar, atau null bila belum pernah digeser. */
    fun barPosition(context: Context): Offset? {
        val saved = prefs(context)
        val x = saved.getFloat(KEY_BAR_X, -1f)
        val y = saved.getFloat(KEY_BAR_Y, -1f)
        return if (x in 0f..1f && y in 0f..1f) Offset(x, y) else null
    }

    fun saveBarPosition(context: Context, position: Offset) {
        prefs(context).edit().putFloat(KEY_BAR_X, position.x).putFloat(KEY_BAR_Y, position.y).apply()
    }
}

private val Gold = Color(0xFFFFD60A)
private val Ink = Color(0xFF111111)
private val BarDark = Color(0xE6171717)
private val BarLine = Color(0xFF2E2E2E)
private val ButtonDark = Color(0xFF2E2E2E)
// Sudut tombol 10dp = sama dengan bingkai sorotan controller (drawGamepadFocusRing), jadi bingkainya tidak terpotong.
private val ButtonShape = RoundedCornerShape(10.dp)
private val BarShape = RoundedCornerShape(14.dp)

/**
 * Bar atas editor yang ringkas: pegangan titik tiga (geser untuk memindahkan bar), lalu tombol baru, joystick baru,
 * reset, dan simpan sebagai ikon.
 *
 * [onDrag] menerima geseran dalam piksel; tempat bar diatur pemanggil lewat [modifier].
 */
@Composable
internal fun ControlEditorToolbar(
    onDrag: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onAddButton: () -> Unit,
    onAddJoystick: () -> Unit,
    onReset: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Gestur di bawah hidup terus; yang dipanggil harus selalu versi terbaru.
    val currentOnDrag by rememberUpdatedState(onDrag)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)

    EditorBar(modifier, line = BarLine) {
        Box(
            modifier = Modifier
                .size(width = 28.dp, height = 34.dp)
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragEnd = { currentOnDragEnd() },
                        onDragCancel = { currentOnDragEnd() },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            currentOnDrag(dragAmount)
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.MoreVert,
                contentDescription = Tr.t("Geser panel"),
                tint = Color(0xFFB8B3A0),
                modifier = Modifier.size(20.dp)
            )
        }
        BarIcon(Icons.Outlined.Add, Tr.t("Tambah tombol baru"), ButtonDark, Color.White, onClick = onAddButton)
        BarIcon(Icons.Outlined.Gamepad, Tr.t("Tambah joystick"), ButtonDark, Gold, onClick = onAddJoystick)
        BarIcon(Icons.Outlined.RestartAlt, Tr.t("Reset"), Color(0xFF381C1C), Color(0xFFFF8A80), onClick = onReset)
        BarIcon(Icons.Outlined.Save, Tr.t("Simpan"), Gold, Ink, onClick = onSave)
    }
}

/** Panel kecil di sudut kanan bawah: mode grid dan tombol "UI" (sembunyikan / tampilkan panel editor). */
@Composable
internal fun ControlEditorCornerBar(
    gridOn: Boolean,
    uiHidden: Boolean,
    onToggleGrid: () -> Unit,
    onToggleUi: () -> Unit,
    modifier: Modifier = Modifier
) {
    EditorBar(modifier, line = Gold.copy(alpha = 0.55f)) {
        // Saat UI disembunyikan tinggal tombol "UI", supaya sudut layar sebersih mungkin.
        if (!uiHidden) {
            BarIcon(
                icon = Icons.Outlined.GridOn,
                description = Tr.t("Mode grid"),
                fill = if (gridOn) Gold else ButtonDark,
                tint = if (gridOn) Ink else Gold,
                onClick = onToggleGrid
            )
        }
        BarButton(fill = if (uiHidden) Gold else ButtonDark, onClick = onToggleUi) {
            Text(
                "UI",
                color = if (uiHidden) Ink else Gold,
                fontWeight = FontWeight.Black,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun EditorBar(modifier: Modifier, line: Color, content: @Composable () -> Unit) {
    Row(
        modifier = modifier
            .background(BarDark, BarShape)
            .border(1.dp, line, BarShape)
            // Ketukan di sela tombol tidak boleh tembus ke tombol kontrol di belakang panel.
            .pointerInput(Unit) { detectTapGestures { } }
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        content()
    }
}

@Composable
private fun BarIcon(
    icon: ImageVector,
    description: String,
    fill: Color,
    tint: Color,
    onClick: () -> Unit
) {
    BarButton(fill = fill, onClick = onClick) {
        Icon(imageVector = icon, contentDescription = description, tint = tint, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun BarButton(fill: Color, onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(ButtonShape)
            .background(fill, ButtonShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}
