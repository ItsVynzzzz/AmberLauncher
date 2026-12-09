package com.israadev.nuxlauncher.starling

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import com.israadev.nuxlauncher.core.controls.ControlLayoutManager
import com.israadev.nuxlauncher.core.device.SystemBars
import com.israadev.nuxlauncher.core.horizon.RustTouchLayout
import com.israadev.nuxlauncher.core.horizon.StarlingEngine
import com.israadev.nuxlauncher.core.settings.SettingsManager
import com.israadev.nuxlauncher.ui.screens.CustomGuiEditorScreen

/**
 * Editor kontrol Amber untuk game Rust: layar sendiri (Activity biasa) yang dibuka di atas game saat pemain mengetuk "Edit
 * tombol" di sidebar Amber ([StarlingOverlay.attachEditor]). Editornya sama dengan di game Java ([CustomGuiEditorScreen]),
 * jadi tombol Kembali, fokus, papan ketik, dan penyimpanan berjalan seperti di layar Amber lainnya; makro dan fitur Amber
 * lain bisa diatur di sini. Berjalan di proses :rust, satu proses dengan mesin, supaya mesin bisa dikabari langsung.
 *
 * Tombol SELESAI menyimpan tata letak (preset kontrol instance bila ada, selain itu layout global) dan menutup layar; di
 * [finish] tata letaknya ditulis ke berkas mesin ([RustTouchLayout.sync]) lalu mesin dikabari supaya membacanya lagi tanpa
 * keluar dari game. Tombol Kembali sistem tidak menutup editor (supaya ubahan tidak hilang diam-diam); hanya SELESAI yang
 * menutupnya, dan Kembali tetap keluar dari Pratinjau.
 */
class RustEditorActivity : ComponentActivity() {
    private var closed = false

    /** Preset instance yang benar-benar dipakai (null = layout global). */
    private var presetId: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            SettingsManager.init(this)
        } catch (_: Throwable) {
        }
        val wanted = intent?.getStringExtra(EXTRA_PRESET).orEmpty()
        // Urutannya penting: sisa preset sesi sebelumnya dilepas dulu (init tidak menimpa layout selama ada preset), layout
        // global dibaca ulang dari berkas (proses utama bisa menyimpannya setelah proses ini terakhir membacanya), baru
        // preset instance dipakai.
        try {
            ControlLayoutManager.useInstancePreset(this, null)
            ControlLayoutManager.init(this)
            if (wanted.isNotBlank() && ControlLayoutManager.useInstancePreset(this, wanted)) presetId = wanted
        } catch (error: Throwable) {
            StarlingOverlay.note("Layout kontrol tidak terbaca: $error")
        }
        window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        SystemBars.hide(window)
        // Kembali hanya keluar dari Pratinjau (BackHandler milik editor, lebih dulu dipanggil); sisanya ditelan di sini.
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {}
        })
        setContent {
            CustomGuiEditorScreen(
                onNavigateBack = { finish() },
                modifier = Modifier.fillMaxSize(),
                isIngame = true
            )
        }
        StarlingOverlay.editorStarted()
        StarlingOverlay.note("Editor kontrol Amber dibuka (preset instance: ${presetId ?: "global"})")
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) SystemBars.hide(window)
    }

    override fun finish() {
        closeOnce()
        super.finish()
    }

    override fun onDestroy() {
        closeOnce()
        super.onDestroy()
    }

    /** Menulis tata letak yang tersimpan ke berkas mesin, lalu mengabari mesin; sekali saja walau dipanggil dua jalur. */
    private fun closeOnce() {
        if (closed) return
        closed = true
        val layout = ControlLayoutManager.buttons.value
        try {
            RustTouchLayout.sync(
                applicationContext,
                true,
                layout,
                engineDir = StarlingEngine.engineHome(applicationContext),
                macros = true,
                amberMenu = true,
                presetId = presetId
            )
            StarlingOverlay.note("Editor kontrol Amber ditutup, ${layout.size} tombol ditulis ke mesin")
        } catch (error: Throwable) {
            StarlingOverlay.note("Tata letak baru tidak ditulis ke mesin: $error")
        }
        // Mesin membaca berkasnya lagi dan menampilkan tombol baru.
        StarlingOverlay.editorFinished()
    }

    companion object {
        private const val EXTRA_PRESET = "preset"

        fun launchIntent(context: Context, presetId: String): Intent =
            Intent(context, RustEditorActivity::class.java).putExtra(EXTRA_PRESET, presetId)
    }
}
