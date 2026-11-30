package com.israadev.nuxlauncher.core.controls

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.israadev.nuxlauncher.core.controls.models.CustomControlButton
import com.movtery.inputmap.keycodes.LwjglGlfwKeycode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.UUID
import java.util.concurrent.Executors

/**
 * Satu makro yang dijalankan dari mouse atau keyboard fisik. Terpisah dari layout tombol sentuh: makro ini
 * tidak punya posisi, ukuran, atau tampilan di layar, jadi layout sentuh tidak berubah sama sekali.
 *
 * Isi makronya ([macro]) memakai model dan pengaturan yang sama dengan tombol makro sentuh (jenis, kecepatan,
 * langkah, dan seterusnya); yang dipakai hanya kolom makro dan fungsi tombolnya.
 *
 * @param trigger pemicunya, lihat [PhysicalTrigger]. [PhysicalTrigger.NONE] = belum dipilih, makro tidak jalan.
 */
data class PhysicalMacro(
    val enabled: Boolean = true,
    val trigger: Int = PhysicalTrigger.NONE,
    val macro: CustomControlButton = newMacroButton()
) {
    companion object {
        /** Makro baru: Klik cepat dengan klik kiri, yaitu CPS booster yang paling sering diminta. */
        fun newMacroButton(): CustomControlButton = CustomControlButton(
            id = "pm_" + UUID.randomUUID().toString().take(8),
            name = "Makro",
            isMacro = true,
            macroType = "TURBO",
            macroTurboIntervalMs = 100L,
            isMouseButton = true,
            mouseButton = LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_LEFT
        )
    }
}

/**
 * Daftar [PhysicalMacro] yang tersimpan di berkas sendiri (controls/physical_macros.json), dibaca saat game
 * dibuka dan saat dialog pengaturannya dibuka. Berkas ditulis sekali tiap perubahan, di thread latar dan
 * secara atomik (tulis ke berkas sementara lalu diganti), jadi tidak pernah setengah tertulis.
 */
object PhysicalMacroStore {
    const val MAX_MACROS = 24

    private val gson = Gson()
    private val _macros = MutableStateFlow<List<PhysicalMacro>>(emptyList())
    val macros: StateFlow<List<PhysicalMacro>> = _macros.asStateFlow()

    private val writer = Executors.newSingleThreadExecutor { r ->
        Thread(r, "physical-macros").apply { isDaemon = true; priority = Thread.MIN_PRIORITY }
    }

    private fun file(context: Context): File {
        val dir = File(context.filesDir, "controls")
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "physical_macros.json")
    }

    /** Baca ulang dari berkas. Berkas hilang atau rusak = daftar kosong. */
    fun load(context: Context) {
        val f = file(context)
        _macros.value = try {
            if (f.exists()) parse(f.readText()) else emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun save(context: Context, list: List<PhysicalMacro>) {
        val clean = clean(list)
        _macros.value = clean
        val json = gson.toJson(clean)
        val target = file(context)
        writer.execute {
            try {
                val tmp = File(target.parentFile, target.name + ".tmp")
                tmp.writeText(json)
                if (!tmp.renameTo(target)) {
                    target.writeText(json)
                    tmp.delete()
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private fun parse(json: String): List<PhysicalMacro> {
        val type = object : TypeToken<List<PhysicalMacro?>>() {}.type
        val raw = gson.fromJson<List<PhysicalMacro?>>(json, type) ?: return emptyList()
        return clean(raw.filterNotNull())
    }

    /** Pemicu yang tak dikenal dibuang, langkah makro dirapikan, dan jumlahnya dibatasi. */
    private fun clean(list: List<PhysicalMacro>): List<PhysicalMacro> = list.take(MAX_MACROS).map { m ->
        val b = m.macro
        m.copy(
            trigger = PhysicalTrigger.sanitize(m.trigger),
            macro = b.copy(
                isMacro = true,
                macroType = if (b.macroType in TYPES) b.macroType else "TURBO",
                macroSteps = MacroScript.sanitize(b.macroSteps)
            )
        )
    }

    private val TYPES = setOf("COMMAND", "COMBO", "TURBO", "SEQUENCE")
}
