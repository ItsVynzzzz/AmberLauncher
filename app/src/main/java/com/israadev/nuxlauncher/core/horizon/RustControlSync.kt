package com.israadev.nuxlauncher.core.horizon

import android.content.Context
import com.israadev.nuxlauncher.core.crash.LauncherLog
import com.israadev.nuxlauncher.core.models.LauncherSettings
import com.israadev.nuxlauncher.core.settings.SettingsManager
import java.io.File
import org.json.JSONObject
import kotlin.math.roundToInt

/**
 * Menyamakan nilai kontrol di sidebar Rust (yang digambar mesin di dalam game) dengan Amber, dua arah, supaya yang
 * diubah di dalam Rust tersimpan di Amber dan tampil (juga bisa diubah) di Pengaturan > Rust.
 *
 * | Mesin (`horizon-touch.json`) | Amber |
 * |---|---|
 * | `sensitivity` (0,10 - 3,0) | [LauncherSettings.rustSensitivity] (persen) |
 * | `button_scale` (0,5 - 2,0) | [LauncherSettings.rustButtonScale] (persen) |
 * | `invert_y` | [LauncherSettings.rustInvertY] (juga `invertYMouse` di options.txt) |
 * | `left_handed` | [LauncherSettings.rustLeftHanded] |
 * | `auto_jump` | [LauncherSettings.rustAutoJump] (juga `autoJump` di options.txt) |
 * | `vibrate` | [LauncherSettings.rustVibrate] |
 * | `disable_game_animations` | [RustSettings.gameAnimationsOff] |
 * | `resolution_scale_percent` | [RustSettings.renderScale] |
 * | `virtual_mouse_enabled` | [LauncherSettings.mouseControlMode] (`true` = "SLIDE", mouse yang digeser jari di menu; patch mesin amber7/0026) |
 * | `virtual_mouse_sensitivity` (0,25 - 3,0) | [LauncherSettings.cursorSensitivity] (persen) |
 *
 * Aturan gabung per nilai (tiga pihak: Amber, mesin, dan catatan nilai yang terakhir disamakan di
 * `amber-controls-applied.json`):
 * - Amber berubah sejak catatan: nilai Amber menang (ditulis ke mesin bila [sync] dipanggil dengan `push`).
 * - Selain itu, mesin berubah sejak catatan (pemain mengubahnya dari sidebar): nilainya masuk ke Amber.
 * - Belum ada catatan: pembanding adalah bawaan Amber, jadi pemain yang belum pernah menyentuh keduanya tidak kehilangan apa pun.
 *   Kecuali [MOUSE]: bawaan mesinnya (mati, sentuh langsung) berbeda dari bawaan Amber (Slide), jadi tanpa catatan pembandingnya
 *   nilai mesin dan pilihan Amber yang menang di PLAY pertama; jika tidak, nilai bawaan mesin akan terbaca sebagai pilihan
 *   pemain dan mengubah Pengaturan mouse Amber jadi Click.
 *
 * Mesin hanya dibaca saat dibuka dan setelah editor kontrol Amber ditutup, jadi nilai yang Amber tulis berlaku di PLAY
 * berikutnya (mesin yang sudah berjalan bisa menimpanya bila pemain mengubah sesuatu dari sidebar sesudahnya).
 */
object RustControlSync {

    private const val TAG = "RustControl"
    private const val TOUCH_FILE = "horizon-touch.json"
    private const val BASE_FILE = "amber-controls-applied.json"
    private const val OPTIONS_FILE = "options.txt"
    private const val TEMP_SUFFIX = ".amber-tmp"

    private val lock = Any()

    private const val SENSITIVITY = "sensitivity"
    private const val BUTTON_SCALE = "button_scale"
    private const val INVERT_Y = "invert_y"
    private const val LEFT_HANDED = "left_handed"
    private const val AUTO_JUMP = "auto_jump"
    private const val VIBRATE = "vibrate"
    private const val ANIMATIONS_OFF = "disable_game_animations"
    private const val RESOLUTION = "resolution_scale_percent"
    private const val MOUSE = "virtual_mouse_enabled"
    private const val MOUSE_SPEED = "virtual_mouse_sensitivity"

    /** Hasil penggabungan: nilai yang masuk ke Amber, yang ditulis ke mesin, dan catatan baru. */
    internal class Merged(
        val toAmber: Map<String, String>,
        val toEngine: Map<String, String>,
        val record: Map<String, String>
    )

    /** Nilai Amber, dalam bentuk teks baku yang sama dengan [engineValues]. Urutan kunci tetap. */
    internal fun amberValues(launcher: LauncherSettings, rust: RustSettings): Map<String, String> = linkedMapOf(
        SENSITIVITY to launcher.rustSensitivity.coerceIn(10, 300).toString(),
        BUTTON_SCALE to launcher.rustButtonScale.coerceIn(50, 200).toString(),
        INVERT_Y to launcher.rustInvertY.toString(),
        LEFT_HANDED to launcher.rustLeftHanded.toString(),
        AUTO_JUMP to launcher.rustAutoJump.toString(),
        VIBRATE to launcher.rustVibrate.toString(),
        ANIMATIONS_OFF to rust.gameAnimationsOff.toString(),
        RESOLUTION to rust.renderScale.coerceIn(25, 100).toString(),
        MOUSE to (launcher.mouseControlMode != "CLICK").toString(),
        MOUSE_SPEED to launcher.cursorSensitivity.coerceIn(25, 300).toString()
    )

    /** Nilai di `horizon-touch.json` yang ada dan terbaca; kunci yang tidak ada dilewati (mesin memakai bawaannya). */
    internal fun engineValues(json: JSONObject): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        fun percent(key: String, low: Int, high: Int) {
            val raw = json.optDouble(key, Double.NaN)
            if (!raw.isNaN() && !raw.isInfinite()) out[key] = (raw * 100.0).roundToInt().coerceIn(low, high).toString()
        }
        fun flag(key: String) {
            if (json.has(key) && !json.isNull(key)) out[key] = json.optBoolean(key, false).toString()
        }
        percent(SENSITIVITY, 10, 300)
        percent(BUTTON_SCALE, 50, 200)
        flag(INVERT_Y)
        flag(LEFT_HANDED)
        flag(AUTO_JUMP)
        flag(VIBRATE)
        flag(ANIMATIONS_OFF)
        if (json.has(RESOLUTION) && !json.isNull(RESOLUTION)) {
            val value = json.optInt(RESOLUTION, 0)
            if (value > 0) out[RESOLUTION] = value.coerceIn(25, 100).toString()
        }
        percent(MOUSE_SPEED, 25, 300)
        // Selalu ada: kunci yang tidak tertulis berarti bawaan mesin (mati), bukan "belum diketahui" (lihat [merge]).
        out[MOUSE] = json.optBoolean(MOUSE, false).toString()
        return out
    }

    /**
     * Aturan gabung di atas. [push] = mesin akan dibuka (PLAY): nilai Amber yang berubah ditulis ke mesin dan dicatat.
     * Tanpa [push] nilai itu menunggu: catatannya dibiarkan, supaya pembacaan berikutnya tidak menganggap mesin yang
     * "berubah" lalu mengembalikan pilihan pemain di Amber.
     */
    internal fun merge(
        amber: Map<String, String>,
        engine: Map<String, String>,
        record: Map<String, String>?,
        defaults: Map<String, String>,
        push: Boolean
    ): Merged {
        val toAmber = LinkedHashMap<String, String>()
        val toEngine = LinkedHashMap<String, String>()
        val next = LinkedHashMap<String, String>()
        for ((key, a) in amber) {
            val e = engine[key]
            // Bawaan mesin untuk [MOUSE] beda dari bawaan Amber: tanpa catatan, nilai mesin dianggap belum disentuh pemain.
            val untouched = if (key == MOUSE) e else defaults[key]
            val before = record?.get(key) ?: untouched ?: a
            when {
                a != before -> {
                    if (push) {
                        if (e != a) toEngine[key] = a
                        next[key] = a
                    } else {
                        next[key] = before
                    }
                }
                e != null && e != before -> {
                    toAmber[key] = e
                    next[key] = e
                }
                else -> next[key] = a
            }
        }
        return Merged(toAmber, toEngine, next)
    }

    /**
     * Menyamakan Amber dan mesin. [push] = true tepat sebelum mesin dibuka (setelah [RustTouchLayout.sync], supaya
     * berkas aslinya sudah dicadangkan); false untuk sekadar mengambil perubahan dari mesin (kembali ke launcher,
     * membuka tab Rust). Hanya dijalankan bila "Kontrol Amber" menyala. Tidak pernah melempar.
     */
    fun sync(context: Context, push: Boolean) {
        try {
            synchronized(lock) { syncLocked(context.applicationContext, push) }
        } catch (e: Exception) {
            LauncherLog.w(TAG, "Nilai kontrol Rust tidak disamakan dengan Amber: ${e.message}", e)
        }
    }

    private fun syncLocked(app: Context, push: Boolean) {
        if (!SettingsManager.settings.value.rustAmberControls) return
        val home = StarlingEngine.engineHome(app)
        val dir = touchDir(home)
        val touch = File(dir, TOUCH_FILE)
        // Berkas mesin belum ada (atau rusak): tidak ada yang bisa disamakan. Ia dibuat saat PLAY ([RustTouchLayout.sync]).
        val json = readObject(touch) ?: return
        val engine = engineValues(json)
        val recordFile = File(dir, BASE_FILE)
        val record = readRecord(recordFile)

        val launcher = SettingsManager.settings.value
        val amber = amberValues(launcher, RustSettingsStore.readNow(app))
        val defaults = amberValues(LauncherSettings(), RustSettings())
        val merged = merge(amber, engine, record, defaults, push)

        if (merged.toAmber.isNotEmpty()) applyToAmber(app, merged.toAmber)
        if (push && merged.toEngine.isNotEmpty()) writeEngine(app, touch, json, merged.toEngine)
        if (merged.record != record) writeRecord(recordFile, merged.record)
    }

    private fun applyToAmber(app: Context, values: Map<String, String>) {
        fun int(key: String, low: Int, high: Int, current: Int) =
            values[key]?.toIntOrNull()?.coerceIn(low, high) ?: current
        fun flag(key: String, current: Boolean) = values[key]?.let { it == "true" } ?: current

        val launcher = SettingsManager.settings.value
        val next = launcher.copy(
            rustSensitivity = int(SENSITIVITY, 10, 300, launcher.rustSensitivity),
            rustButtonScale = int(BUTTON_SCALE, 50, 200, launcher.rustButtonScale),
            rustInvertY = flag(INVERT_Y, launcher.rustInvertY),
            rustLeftHanded = flag(LEFT_HANDED, launcher.rustLeftHanded),
            rustAutoJump = flag(AUTO_JUMP, launcher.rustAutoJump),
            rustVibrate = flag(VIBRATE, launcher.rustVibrate),
            mouseControlMode = values[MOUSE]?.let { if (it == "true") "SLIDE" else "CLICK" } ?: launcher.mouseControlMode,
            cursorSensitivity = int(MOUSE_SPEED, 25, 300, launcher.cursorSensitivity)
        )
        if (next != launcher) SettingsManager.updateSettings(app, next)
        if (ANIMATIONS_OFF in values || RESOLUTION in values) {
            RustSettingsStore.patchNow(app) {
                it.copy(
                    gameAnimationsOff = flag(ANIMATIONS_OFF, it.gameAnimationsOff),
                    renderScale = int(RESOLUTION, 25, 100, it.renderScale)
                )
            }
        }
    }

    private fun writeEngine(app: Context, touch: File, json: JSONObject, values: Map<String, String>) {
        for ((key, value) in values) {
            when (key) {
                SENSITIVITY, BUTTON_SCALE, MOUSE_SPEED -> json.put(key, (value.toIntOrNull() ?: 100) / 100.0)
                RESOLUTION -> json.put(key, value.toIntOrNull() ?: 100)
                else -> json.put(key, value == "true")
            }
        }
        writeAtomic(touch, json.toString(2))
        // invert_y dan auto_jump juga dibaca game dari options.txt (sidebar menulis keduanya).
        val options = LinkedHashMap<String, String>()
        values[INVERT_Y]?.let { options["invertYMouse"] = it }
        values[AUTO_JUMP]?.let { options["autoJump"] = it }
        if (options.isNotEmpty()) {
            val dir = HorizonContent.gameHome(StarlingEngine.engineHome(app))
            if (dir.isDirectory || dir.mkdirs()) {
                val file = File(dir, OPTIONS_FILE)
                val before = if (file.isFile) file.readText() else ""
                writeAtomic(file, StarlingSettingsSync.merge(before, options))
            }
        }
    }

    /** Folder berkas sentuh mesin: folder data mesin, atau folder profil bila `android-launcher.json` memilih profil. */
    private fun touchDir(home: File): File {
        val profile = readObject(File(home, "android-launcher.json"))?.optInt("profile", 0) ?: 0
        return if (profile > 0) File(home, "profiles/profile-$profile") else home
    }

    private fun readObject(file: File): JSONObject? {
        if (!file.isFile || file.length() > 4_000_000L) return null
        return try {
            JSONObject(file.readText())
        } catch (_: Exception) {
            null
        }
    }

    private fun readRecord(file: File): Map<String, String>? {
        val json = readObject(file) ?: return null
        val map = LinkedHashMap<String, String>()
        for (key in json.keys()) map[key] = json.optString(key)
        return map
    }

    private fun writeRecord(file: File, record: Map<String, String>) {
        val json = JSONObject()
        for ((key, value) in record) json.put(key, value)
        file.parentFile?.let { if (!it.isDirectory) it.mkdirs() }
        writeAtomic(file, json.toString(2))
    }

    /** Tulis ke berkas sementara lalu pindahkan, supaya mesin tidak pernah membaca separuh isi. */
    private fun writeAtomic(target: File, text: String) {
        val temp = File(target.parentFile, target.name + TEMP_SUFFIX)
        try {
            temp.writeText(text)
            if (!temp.renameTo(target)) {
                if (target.exists()) target.delete()
                if (!temp.renameTo(target)) temp.delete()
            }
        } catch (e: Exception) {
            temp.delete()
            LauncherLog.w(TAG, "${target.name} gagal ditulis: ${e.message}", e)
        }
    }
}
