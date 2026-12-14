package com.israadev.nuxlauncher.core.horizon

import android.content.Context
import com.israadev.nuxlauncher.core.controls.ControlLayoutIO
import com.israadev.nuxlauncher.core.controls.ControlLayoutManager
import com.israadev.nuxlauncher.core.controls.ControlLimits
import com.israadev.nuxlauncher.core.controls.ControlLook
import com.israadev.nuxlauncher.core.controls.ControlPresetManager
import com.israadev.nuxlauncher.core.controls.models.ControlShowMode
import com.israadev.nuxlauncher.core.controls.models.CustomControlButton
import com.israadev.nuxlauncher.core.controls.models.ScrollDirection
import com.israadev.nuxlauncher.core.crash.LauncherLog
import com.israadev.nuxlauncher.core.settings.SettingsManager
import com.movtery.inputmap.keycodes.LwjglGlfwKeycode as Key
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Membuat kontrol layar mesin Rust memakai tata letak DAN tampilan kontrol Amber, tanpa mengubah mesin dan tanpa
 * lapisan tambahan di atasnya.
 *
 * Mesin (Horizon 0.7.8 ke atas) punya gaya kontrol "GoyControl": joystick dan tombol statis yang bisa diatur
 * posisi, ukuran, warna, bentuk, dan labelnya lewat `horizon-touch.json` di folder data mesin. Di sini tata letak
 * Amber diterjemahkan ke gaya itu sebelum mesin dibuka (saat PLAY), jadi hanya ada satu set kontrol:
 *
 * - Joystick Amber menjadi joystick mesin (tetap di tempatnya, lari otomatis mengikuti pilihan Amber).
 * - Setiap tombol keyboard/mouse Amber menjadi tombol mesin di posisi dan ukuran yang sama, dengan label, sudut
 *   membulat, kaca gelap, garis putih tipis, dan warna kuning saat ditekan seperti tombol Amber. Pilihan tombol
 *   tahan/kunci (toggle), kombinasi tombol, dan kapan tampil (main/menu/selalu) ikut dibawa.
 * - Widget gulir hotbar menjadi dua tombol (naik/turun). Tombol sistem HIDE GUI menjadi F1 dan MENU menjadi ESC
 *   (mesin tidak punya menu Amber); FPS dan keyboard layar tidak punya padanan dan dilewati.
 * - Makro (perintah, turbo, urutan aksi) dijalankan pemutar makro Amber di mesin: tombolnya berisi `amber.macro:<id>`
 *   dan langkahnya ditulis ke `amber-macros.json` (lihat [RustMacros]). Kombo tombol tetap tombol biasa.
 * - Geser dari tombol serang/pakai/lompat hanya ikut memutar kamera bila pilihan itu menyala di Pengaturan Amber.
 *
 * Tombol diedit di editor mesin ("Edit tombol" di sidebar, atau menu mesin): saat kembali ke launcher atau di PLAY berikutnya
 * posisi, ukuran, dan kepekatan yang diubah di sana disalin balik ke layout Amber ([pull]), lewat catatan apa yang dikirim
 * ke mesin (`amber-layout-applied.json`). Yang disalin hanya geometri tombol yang sudah ada; tombol baru atau yang dihapus di
 * mesin, ganti tombol, dan label tidak ikut (layout Amber tetap sumbernya).
 *
 * Hanya kunci yang diperlukan yang ditulis; kunci lain di berkas itu (sensitivitas, giroskop, dan seterusnya)
 * dibiarkan. Berkas aslinya disalin dulu ke `horizon-touch.amber-backup.json` dan dipulihkan saat pilihan ini
 * dimatikan. Tidak ada pekerjaan selain satu kali tulis berkas kecil per PLAY, dan setiap kegagalan hanya dicatat
 * (game tetap dibuka).
 */
object RustTouchLayout {
    private const val TAG = "RustTouchLayout"
    private const val CONFIG_FILE = "android-launcher.json"
    private const val TOUCH_FILE = "horizon-touch.json"
    private const val BACKUP_FILE = "horizon-touch.amber-backup.json"
    private const val TEMP_FILE = "horizon-touch.amber-tmp"

    /** Catatan apa yang dikirim ke mesin (per tombol: nilai di mesin dan nilai di Amber), dasar [pull]. */
    private const val LAYOUT_RECORD = "amber-layout-applied.json"

    /** Satu kali jalan: [sync] (PLAY) dan [pull] (kembali ke launcher) bisa datang dari dua thread. */
    private val lock = Any()

    // Selisih terkecil yang dianggap diubah pemain: berkas mesin dibulatkan tiga angka, jadi di bawah ini hanya derau.
    private const val POS_EPS = 0.0015
    private const val RATIO_EPS = 0.003

    // Bagian tombol di catatan: utuh, separuh atas/bawah widget gulir, dan joystick.
    private const val PART_WHOLE = 0
    private const val PART_UP = 1
    private const val PART_DOWN = 2
    private const val PART_JOY = 3

    private const val CONTROLS = 14 // jumlah kontrol bawaan mesin (enum Control)
    private const val MOVE = 0 // indeks kontrol gerak (joystick) di mesin
    private const val MAX_CUSTOM = 32 // batas tombol kustom mesin

    /** Tinggi ruang UI mesin dalam satuan "dp mesin" (mesin menargetkan 410..440): dasar skala sudut dan garis. */
    private const val ENGINE_UI_HEIGHT = 430f

    /** Tata letak bawaan mesin (x, y, ukuran) untuk 14 kontrol; hanya pengisi karena gaya Goy memakai tombol kustom. */
    private val FILLER = arrayOf(
        floatArrayOf(0.13f, 0.76f, 0.32f),
        floatArrayOf(0.72f, 0.78f, 0.105f),
        floatArrayOf(0.92f, 0.78f, 0.16f),
        floatArrayOf(0.81f, 0.86f, 0.115f),
        floatArrayOf(0.80f, 0.64f, 0.16f),
        floatArrayOf(0.92f, 0.52f, 0.16f),
        floatArrayOf(0.46f, 0.055f, 0.075f),
        floatArrayOf(0.50f, 0.055f, 0.075f),
        floatArrayOf(0.54f, 0.055f, 0.075f),
        floatArrayOf(0.73f, 0.95f, 0.075f),
        floatArrayOf(0.42f, 0.055f, 0.075f),
        floatArrayOf(0.58f, 0.055f, 0.075f),
        floatArrayOf(0.80f, 0.96f, 0.075f),
        floatArrayOf(0.92f, 0.36f, 0.12f)
    )

    // Warna tampilan Amber (ControlSkin).
    private const val YELLOW = 0xFFD60A
    private const val YELLOW_SOFT = 0xFFE566
    private const val WHITE = 0xFFFFFF
    private const val BLACK = 0x000000

    /** Posisi dan ukuran satu elemen: pusat (0..1 dari layar), ukuran dasar sebagai pecahan tinggi layar, rasio lebar/tinggi. */
    private class Place(val x: Float, val y: Float, val size: Float, val wr: Float, val hr: Float)

    /**
     * [tint] = warna sendiri tombol (ARGB, 0 = bawaan). [vis] = 0..1, seberapa terlihat tombol di bawah kepekatan terendah
     * mesin ([ControlLook.fade]); mesin hanya menerima kepekatan 15% ke atas, jadi pudar sampai hilang dilakukan lewat
     * alfa warna, bukan lewat kepekatan penempatan.
     */
    private class Joy(
        val place: Place,
        val opacity: Float,
        val autoSprint: Boolean,
        val inGame: Boolean,
        val inMenu: Boolean,
        val tint: Int = 0,
        val vis: Float = 1f,
        /** Id tombol Amber asalnya, untuk menyalin hasil edit di mesin ke tombol yang sama ([pull]). */
        val amberId: String = ""
    )

    private class Btn(
        val label: String,
        val keys: List<String>,
        val place: Place,
        val opacity: Float,
        val primary: Boolean,
        val cornerDp: Float,
        val toggle: Boolean,
        val passthrough: Boolean,
        val inGame: Boolean,
        val inMenu: Boolean,
        /** Makro yang dijalankan tombol ini (id tombol = nama makro di `amber-macros.json`), bila ada. */
        val macroId: String = "",
        val macro: RustMacros.Def? = null,
        val tint: Int = 0,
        val vis: Float = 1f,
        /** Id tombol Amber asalnya ([pull]) dan bagiannya (utuh, atau separuh widget gulir). */
        val amberId: String = "",
        val part: Int = PART_WHOLE
    )

    private class Plan(val joy: Joy?, val buttons: List<Btn>, val scale: Float) {
        /** Makro semua tombol yang jadi dibuat, untuk `amber-macros.json`. */
        val macros: Map<String, RustMacros.Def> = LinkedHashMap<String, RustMacros.Def>().also { all ->
            for (b in buttons) b.macro?.let { all[b.macroId] = it }
        }
    }

    /**
     * Dipanggil tepat sebelum mesin dibuka. [enabled] = pilihan "Kontrol Amber" di Pengaturan Rust. [layout] = tombol
     * preset kontrol milik instance (null = layout Amber yang aktif). Tidak pernah melempar: kegagalan hanya dicatat
     * dan mesin memakai kontrol bawaannya.
     *
     * [engineDir] = folder data mesin tujuan (null = folder Horizon); Starling memakai `files/starling`. [macros] = false
     * untuk mesin tanpa pemutar makro Amber (Starling): tombol makro dilewati dan `amber-macros.json` tidak ditulis.
     * [amberMenu] = true untuk mesin dengan sidebar Amber (Starling, patch amber5/0007): tombol MENU Amber mengirim token
     * `amber.menu` (membuka sidebar di dalam mesin), bukan Esc.
     * [presetId] = id preset yang tombolnya ada di [layout] (null = layout global): hasil edit di mesin disalin balik ke sana.
     */
    fun sync(
        context: Context,
        enabled: Boolean,
        layout: List<CustomControlButton>? = null,
        engineDir: File? = null,
        macros: Boolean = true,
        amberMenu: Boolean = false,
        presetId: String? = null
    ) {
        try {
            synchronized(lock) { apply(context.applicationContext, enabled, layout, engineDir, macros, amberMenu, presetId) }
        } catch (e: Throwable) {
            LauncherLog.w(TAG, "Tata letak kontrol Amber tidak bisa diterapkan ke mesin Rust: ${e.message}", e)
        }
    }

    private fun apply(
        context: Context,
        enabled: Boolean,
        layout: List<CustomControlButton>?,
        engineDir: File?,
        macros: Boolean,
        amberMenu: Boolean,
        presetId: String?
    ) {
        val home = engineDir ?: StarlingEngine.engineHome(context)
        val config = readObject(File(home, CONFIG_FILE))
        val dir = touchDir(home, config)
        if (!dir.isDirectory && (!enabled || !dir.mkdirs())) return

        val touch = File(dir, TOUCH_FILE)
        val backup = File(dir, BACKUP_FILE)
        if (!enabled) {
            File(dir, RustMacros.FILE).delete()
            File(dir, LAYOUT_RECORD).delete()
            restore(touch, backup)
            return
        }

        // Layout global selalu dibaca ulang dari berkas: editor kontrol di dalam game (proses :rust) menyimpannya ke
        // berkas tanpa memberi tahu proses ini, jadi salinan di memori bisa usang dan menimpa hasil editan saat PLAY.
        val buttons = layout ?: run {
            ControlLayoutManager.init(context)
            ControlLayoutManager.buttons.value
        }
        val heightDp = surfaceHeightDp(context, config?.optString("orientation", "landscape"))
        val plan = plan(buttons, heightDp, SettingsManager.settings.value.buttonLookDrag, macros, amberMenu)
        // Tata letak tanpa joystick dan tanpa tombol apa pun jangan diterapkan: game jadi tidak bisa dikendalikan.
        if (plan.joy == null && plan.buttons.isEmpty()) return

        // Salinan berkas asli disimpan sekali, sebelum Amber menyentuhnya pertama kali.
        if (!backup.isFile) {
            writeAtomic(backup, if (touch.isFile) touch.readText() else "{}")
        }

        if (macros) writeMacros(dir, plan.macros)
        val json = build(readObject(touch) ?: JSONObject(), plan)
        val text = json.toString(2)
        if (!(touch.isFile && touch.readText() == text)) writeAtomic(touch, text)
        writeRecord(dir, plan, json, heightDp, presetId, buttons)
    }

    /** Folder data yang dibaca mesin: folder profil aktif (android-launcher.json) bila ada, selain itu folder utama. */
    private fun touchDir(home: File, config: JSONObject?): File {
        val profile = config?.optInt("profile", 0) ?: 0
        return if (profile > 0) File(home, "profiles/profile-$profile") else home
    }

    /** Langkah makro untuk pemutar makro di mesin; tanpa makro, berkasnya dihapus. Ditulis hanya bila isinya berubah. */
    private fun writeMacros(dir: File, macros: Map<String, RustMacros.Def>) {
        val file = File(dir, RustMacros.FILE)
        if (macros.isEmpty()) {
            if (file.isFile) file.delete()
            return
        }
        val text = RustMacros.toJson(macros)
        if (file.isFile && file.readText() == text) return
        writeAtomic(file, text)
    }

    /** Mengembalikan berkas mesin seperti sebelum Amber menerapkan tata letaknya (bila pernah). */
    private fun restore(touch: File, backup: File) {
        if (!backup.isFile) return
        val saved = backup.readText().trim()
        if (saved.isEmpty() || saved == "{}") {
            // Dulu tidak ada berkasnya: mesin kembali ke bawaannya.
            touch.delete()
        } else {
            writeAtomic(touch, saved)
        }
        backup.delete()
    }

    // ---- salin balik: editor mesin -> layout Amber ----

    /**
     * Satu tombol di catatan [LAYOUT_RECORD]: [e] = penempatan di tiga mode mesin (pusat x, pusat y, ukuran, rasio lebar,
     * rasio tinggi, kepekatan; editor mesin hanya mengubah mode yang sedang aktif, jadi tiap mode dicatat sendiri) dan
     * [a] = tombol Amber saat itu (xPercent, yPercent, lebar dp, tinggi dp, kepekatan). [index] =
     * urutan di `custom_buttons` mesin (-1 untuk joystick), [sig] = tombol dan label yang ditulis (untuk mengenali tombol
     * yang sama bila urutannya bergeser).
     */
    private class Rec(
        val id: String,
        val part: Int,
        val index: Int,
        val sig: String,
        val e: List<DoubleArray>,
        val a: DoubleArray
    )

    /** Satu tombol mesin yang berubah: nilai sekarang [now] dan catatannya [base] untuk mode yang sama. */
    private class Change(val rec: Rec, val now: DoubleArray, val base: DoubleArray)

    private fun signatureOf(c: JSONObject): String =
        listOf(c.optString("key"), c.optString("second_key"), c.optString("third_key"), c.optString("custom_label"))
            .joinToString("\u0001")

    /** Pusat x, pusat y, ukuran, rasio lebar, rasio tinggi, dan kepekatan satu penempatan; null bila ada yang tidak terbaca. */
    private fun placeValues(p: JSONObject?): DoubleArray? {
        if (p == null) return null
        val c = p.optJSONArray("center") ?: return null
        if (c.length() < 2) return null
        val v = doubleArrayOf(
            c.optDouble(0), c.optDouble(1), p.optDouble("size"),
            p.optDouble("width_ratio", 1.0), p.optDouble("height_ratio", 1.0), p.optDouble("opacity")
        )
        for (x in v) if (x.isNaN() || x.isInfinite()) return null
        return v
    }

    /** Penempatan di tiga mode (baris `layouts` tombol atau slot joystick); mode yang tidak terbaca memakai mode pertama. */
    private fun placeRows(rows: List<JSONObject?>): List<DoubleArray>? {
        val first = placeValues(rows.getOrNull(0)) ?: return null
        val out = ArrayList<DoubleArray>(3)
        out.add(first)
        for (m in 1 until 3) out.add(placeValues(rows.getOrNull(m)) ?: first)
        return out
    }

    private fun numbers(v: DoubleArray): JSONArray {
        val out = JSONArray()
        for (x in v) out.put(if (x.isNaN() || x.isInfinite()) 0.0 else x)
        return out
    }

    private fun amberValues(b: CustomControlButton): DoubleArray =
        doubleArrayOf(b.xPercent.toDouble(), b.yPercent.toDouble(), b.widthDp.toDouble(), b.heightDp.toDouble(), b.opacity.toDouble())

    private fun entryJson(id: String, part: Int, index: Int, sig: String, e: List<DoubleArray>, a: DoubleArray): JSONObject {
        val rows = JSONArray()
        for (row in e) rows.put(numbers(row))
        return JSONObject()
            .put("id", id)
            .put("part", part)
            .put("i", index)
            .put("sig", sig)
            .put("e", rows)
            .put("a", numbers(a))
    }

    private fun readRec(o: JSONObject): Rec? {
        val id = o.optString("id", "")
        val e = o.optJSONArray("e")
        val a = o.optJSONArray("a")
        if (id.isEmpty() || e == null || a == null || e.length() != 3 || a.length() != 5) return null
        val ev = ArrayList<DoubleArray>(3)
        for (m in 0 until 3) {
            val row = e.optJSONArray(m) ?: return null
            if (row.length() != 6) return null
            val v = DoubleArray(6) { row.optDouble(it) }
            for (x in v) if (x.isNaN()) return null
            ev.add(v)
        }
        val av = DoubleArray(5) { a.optDouble(it) }
        for (x in av) if (x.isNaN()) return null
        return Rec(id, o.optInt("part", PART_WHOLE), o.optInt("i", -1), o.optString("sig", ""), ev, av)
    }

    /**
     * Mencatat apa yang baru dikirim ke mesin: untuk tiap tombol nilainya di berkas mesin dan di Amber. Dengan catatan ini
     * [pull] tahu tombol mana yang diubah pemain di editor mesin, dan tombol mana yang diubah di Amber sesudahnya.
     */
    private fun writeRecord(
        dir: File,
        plan: Plan,
        json: JSONObject,
        heightDp: Float,
        presetId: String?,
        source: List<CustomControlButton>
    ) {
        val byId = HashMap<String, CustomControlButton>()
        for (b in source) byId[b.id] = b
        val out = JSONObject()
            .put("v", 1)
            .put("height", heightDp.toDouble())
            .put("preset", presetId.orEmpty())
            .put("count", plan.buttons.size)
        val joy = plan.joy
        if (joy != null) {
            val b = byId[joy.amberId]
            val layouts = json.optJSONArray("layouts")
            val rows = placeRows((0 until 3).map { layouts?.optJSONArray(it)?.optJSONObject(MOVE) })
            if (b != null && rows != null) out.put("joy", entryJson(joy.amberId, PART_JOY, -1, "", rows, amberValues(b)))
        }
        val customs = json.optJSONArray("custom_buttons")
        val list = JSONArray()
        for ((i, btn) in plan.buttons.withIndex()) {
            val b = byId[btn.amberId] ?: continue
            val c = customs?.optJSONObject(i) ?: continue
            val l = c.optJSONArray("layouts")
            val rows = placeRows((0 until 3).map { l?.optJSONObject(it) }) ?: continue
            list.put(entryJson(btn.amberId, btn.part, i, signatureOf(c), rows, amberValues(b)))
        }
        out.put("buttons", list)
        val file = File(dir, LAYOUT_RECORD)
        val text = out.toString()
        if (file.isFile && file.readText() == text) return
        writeAtomic(file, text)
    }

    /**
     * Menyalin hasil edit tombol di editor mesin ("Edit tombol" di sidebar Rust) ke layout Amber: posisi, ukuran, dan
     * kepekatan tombol (juga joystick dan widget gulir) yang berubah sejak tata letak Amber dikirim ke mesin. Dipanggil saat
     * kembali ke launcher dan tepat sebelum [sync] di PLAY berikutnya (kalau tidak, [sync] menimpa hasil editnya).
     *
     * Layout yang disalin: preset kontrol instance bila itu yang dikirim, selain itu layout global. Tombol yang di Amber juga
     * berubah sejak dikirim tidak disentuh (Amber menang, lalu [sync] mengirimnya ke mesin). Tombol baru atau yang dihapus di
     * mesin, ganti tombol, label, tombol tahan, dan makro tidak ikut disalin. Tidak pernah melempar; tanpa catatan
     * ([LAYOUT_RECORD]) tidak melakukan apa pun. Panggil dari thread latar.
     */
    fun pull(context: Context, engineDir: File? = null) {
        try {
            synchronized(lock) { pullNow(context.applicationContext, engineDir) }
        } catch (e: Throwable) {
            LauncherLog.w(TAG, "Hasil edit tombol di mesin Rust tidak bisa disalin ke Amber: ${e.message}", e)
        }
    }

    private fun pullNow(context: Context, engineDir: File?) {
        val home = engineDir ?: StarlingEngine.engineHome(context)
        val dir = touchDir(home, readObject(File(home, CONFIG_FILE)))
        val record = readObject(File(dir, LAYOUT_RECORD)) ?: return
        val engine = readObject(File(dir, TOUCH_FILE)) ?: return
        if (engine.optString("control_style") != "goy-control") return
        val height = record.optDouble("height", 0.0)
        if (!(height >= 1.0)) return
        val presetId = record.optString("preset", "")

        val recs = ArrayList<Rec>()
        record.optJSONObject("joy")?.let { readRec(it) }?.let { recs.add(it) }
        val saved = record.optJSONArray("buttons")
        if (saved != null) {
            for (i in 0 until saved.length()) saved.optJSONObject(i)?.let { readRec(it) }?.let { recs.add(it) }
        }
        if (recs.isEmpty()) return

        // Tombol mesin yang sama dengan tiap catatan (urutannya bisa bergeser bila pemain menghapus tombol).
        val customs = engine.optJSONArray("custom_buttons") ?: JSONArray()
        val matched = matchButtons(recs, customs, record.optInt("count", -1))
        val layouts = engine.optJSONArray("layouts")

        // Nilai sekarang di mesin; tiga mode punya penempatan sendiri, dipakai yang berbeda dari catatan.
        val changed = LinkedHashMap<String, MutableList<Change>>()
        val newE = HashMap<Rec, List<DoubleArray>>()
        for (r in recs) {
            val rows = ArrayList<JSONObject?>()
            if (r.part == PART_JOY) {
                for (m in 0 until 3) rows.add(layouts?.optJSONArray(m)?.optJSONObject(MOVE))
            } else {
                val j = matched[r] ?: continue
                val l = customs.optJSONObject(j)?.optJSONArray("layouts")
                for (m in 0 until 3) rows.add(l?.optJSONObject(m))
            }
            // Tiap mode dibandingkan dengan catatannya sendiri; yang pertama berubah dipakai.
            var found: Change? = null
            val current = ArrayList<DoubleArray>(3)
            for (m in 0 until 3) {
                val v = placeValues(rows[m])
                current.add(v ?: r.e[m])
                if (found == null && v != null && differs(r.e[m], v)) found = Change(r, v, r.e[m])
            }
            if (found != null) {
                changed.getOrPut(r.id) { ArrayList() }.add(found)
                newE[r] = current
            }
        }
        if (changed.isEmpty()) return

        val presets = ControlPresetManager.dir(context)
        val list: List<CustomControlButton> = if (presetId.isNotBlank()) {
            ControlPresetManager.read(presets, presetId) ?: return
        } else {
            ControlLayoutManager.init(context)
            ControlLayoutManager.buttons.value
        }
        if (list.isEmpty()) return
        val current = HashMap<String, CustomControlButton>()
        for (b in list) current[b.id] = b

        val updated = HashMap<String, CustomControlButton>()
        val newA = HashMap<String, DoubleArray>()
        val taken = HashSet<Rec>()
        for ((id, group) in changed) {
            val cur = current[id] ?: continue
            // Diubah juga di Amber sejak dikirim: Amber menang.
            if (amberChanged(cur, group[0].rec.a)) continue
            val next = amberFrom(cur, group, height)
            for (c in group) taken.add(c.rec)
            newA[id] = amberValues(next)
            if (next != cur) updated[id] = next
        }
        if (taken.isEmpty()) return

        if (updated.isNotEmpty()) {
            val result = ArrayList<CustomControlButton>(list.size)
            for (b in list) result.add(updated[b.id] ?: b)
            val ok = if (presetId.isNotBlank()) {
                ControlPresetManager.overwrite(presets, presetId, ControlLayoutIO.toJson(result))
            } else {
                ControlLayoutManager.saveButtons(context, result)
                true
            }
            if (!ok) {
                LauncherLog.w(TAG, "Layout Amber tidak bisa disimpan; hasil edit di mesin tidak disalin", null)
                return
            }
        }

        // Catatan ikut diperbarui: yang baru disalin sekarang dianggap sudah sama di mesin dan Amber.
        val out = JSONObject()
            .put("v", 1)
            .put("height", height)
            .put("preset", presetId)
            .put("count", record.optInt("count", -1))
        val buttons = JSONArray()
        for (r in recs) {
            val entry = entryJson(r.id, r.part, r.index, r.sig, if (taken.contains(r)) newE[r] ?: r.e else r.e, newA[r.id] ?: r.a)
            if (r.part == PART_JOY) out.put("joy", entry) else buttons.put(entry)
        }
        out.put("buttons", buttons)
        writeAtomic(File(dir, LAYOUT_RECORD), out.toString())
        LauncherLog.i(TAG, "Hasil edit di editor mesin disalin ke layout Amber: ${updated.size} tombol")
    }

    /**
     * Tombol mesin (indeks di `custom_buttons`) untuk tiap catatan tombol. Urutan: yang tombol-dan-labelnya sama di urutan yang
     * sama, lalu yang sama di mana saja, lalu (hanya bila jumlah tombol tidak berubah) yang di urutan yang sama walau
     * tombolnya diganti di editor. Catatan tanpa pasangan (tombolnya dihapus di mesin) tidak ada di hasil.
     */
    private fun matchButtons(recs: List<Rec>, customs: JSONArray, pushedCount: Int): Map<Rec, Int> {
        val n = customs.length()
        val sigs = ArrayList<String?>(n)
        for (i in 0 until n) sigs.add(customs.optJSONObject(i)?.let { signatureOf(it) })
        val used = BooleanArray(n)
        val out = HashMap<Rec, Int>()
        val buttons = recs.filter { it.part != PART_JOY }
        for (r in buttons) {
            if (r.index in 0 until n && !used[r.index] && sigs[r.index] == r.sig) {
                out[r] = r.index
                used[r.index] = true
            }
        }
        for (r in buttons) {
            if (out.containsKey(r)) continue
            var found = -1
            for (i in 0 until n) {
                if (!used[i] && sigs[i] == r.sig) {
                    found = i
                    break
                }
            }
            if (found >= 0) {
                out[r] = found
                used[found] = true
            }
        }
        if (pushedCount == n) {
            for (r in buttons) {
                if (out.containsKey(r)) continue
                if (r.index in 0 until n && !used[r.index] && sigs[r.index] != null) {
                    out[r] = r.index
                    used[r.index] = true
                }
            }
        }
        return out
    }

    private fun moved(e: DoubleArray, n: DoubleArray): Boolean = abs(n[0] - e[0]) > POS_EPS || abs(n[1] - e[1]) > POS_EPS

    private fun sized(e: DoubleArray, n: DoubleArray): Boolean =
        abs(n[2] - e[2]) > POS_EPS || abs(n[3] - e[3]) > RATIO_EPS || abs(n[4] - e[4]) > RATIO_EPS

    private fun faded(e: DoubleArray, n: DoubleArray): Boolean = abs(n[5] - e[5]) > RATIO_EPS

    private fun differs(e: DoubleArray, n: DoubleArray): Boolean = moved(e, n) || sized(e, n) || faded(e, n)

    /** Tombol Amber ini berbeda dari saat dikirim ke mesin (diubah di editor Amber sesudahnya). */
    private fun amberChanged(b: CustomControlButton, a: DoubleArray): Boolean =
        abs(b.xPercent - a[0]) > 0.05 || abs(b.yPercent - a[1]) > 0.05 ||
            abs(b.widthDp - a[2]) > 0.5 || abs(b.heightDp - a[3]) > 0.5 || abs(b.opacity - a[4]) > 0.005

    /**
     * Tombol Amber [cur] dengan geometri dari hasil edit di mesin: kebalikan [placeOf]. Hanya bagian yang berubah yang
     * diganti (posisi, ukuran, kepekatan), supaya bagian lain tidak bergeser oleh pembulatan. Widget gulir yang dibagi dua
     * di mesin: separuh yang digeser menentukan pusat widget, dan tingginya dua kali tinggi separuh; bila kedua separuh
     * berubah, hasilnya dirata-rata.
     */
    private fun amberFrom(cur: CustomControlButton, group: List<Change>, height: Double): CustomControlButton {
        val xs = ArrayList<Double>()
        val ys = ArrayList<Double>()
        val ws = ArrayList<Double>()
        val hs = ArrayList<Double>()
        val os = ArrayList<Double>()
        val quarter = cur.heightDp / 4.0 / height * 100.0
        for (change in group) {
            val r = change.rec
            val n = change.now
            val base = change.base
            if (moved(base, n)) {
                xs.add(n[0] * 100.0)
                ys.add(n[1] * 100.0 + (if (r.part == PART_UP) quarter else if (r.part == PART_DOWN) -quarter else 0.0))
            }
            if (sized(base, n)) {
                if (r.part == PART_JOY) {
                    val d = n[2] * (n[3] + n[4]) / 2.0 * height
                    ws.add(d)
                    hs.add(d)
                } else {
                    ws.add(n[2] * n[3] * height)
                    hs.add(n[2] * n[4] * height * (if (r.part == PART_UP || r.part == PART_DOWN) 2.0 else 1.0))
                }
            }
            if (faded(base, n)) os.add(n[5])
        }
        var b = cur
        if (xs.isNotEmpty()) b = b.copy(xPercent = percentOf(mean(xs)), yPercent = percentOf(mean(ys)))
        if (ws.isNotEmpty()) {
            val joy = cur.isJoystick
            val w = mean(ws).roundToInt()
                .coerceIn(if (joy) ControlLimits.MIN_JOYSTICK_DP else ControlLimits.MIN_SIZE_DP, if (joy) ControlLimits.MAX_JOYSTICK_DP else ControlLimits.MAX_WIDTH_DP)
            val h = mean(hs).roundToInt()
                .coerceIn(if (joy) ControlLimits.MIN_JOYSTICK_DP else ControlLimits.MIN_SIZE_DP, if (joy) ControlLimits.MAX_JOYSTICK_DP else ControlLimits.MAX_HEIGHT_DP)
            b = b.copy(widthDp = w, heightDp = h)
        }
        if (os.isNotEmpty()) {
            val o = (Math.round(mean(os).coerceIn(0.0, 1.0) * 100.0) / 100.0).toFloat()
            // Tombol sistem (menu, FPS, keyboard) tidak boleh hilang dari layar.
            b = b.copy(opacity = if (cur.isSystem) max(o, ControlLimits.MIN_SAFE_OPACITY) else o)
        }
        return b
    }

    private fun mean(v: List<Double>): Double = v.sum() / v.size

    /** Persen layar dibulatkan ke sepersepuluh, di dalam 0..100. */
    private fun percentOf(v: Double): Float = (Math.round(v.coerceIn(0.0, 100.0) * 10.0) / 10.0).toFloat()

    // ---- terjemahan tata letak ----

    private fun plan(
        buttons: List<CustomControlButton>,
        heightDp: Float,
        lookDrag: Boolean,
        macros: Boolean,
        amberMenu: Boolean
    ): Plan {
        val scale = ENGINE_UI_HEIGHT / heightDp
        var joy: Joy? = null
        val out = ArrayList<Btn>()

        fun add(btn: Btn) {
            if (out.size < MAX_CUSTOM) out.add(btn)
        }

        // Tombol sistem (HIDE GUI, MENU) menjadi tombol keyboard: ditambahkan terakhir dan dilewati bila tombol
        // keyboard yang sama (mis. ESC) sudah ada di tata letak, supaya tidak ada dua tombol yang sama.
        val system = ArrayList<CustomControlButton>()

        for (b in buttons) {
            // Mesin tidak punya layer: tombol yang tersembunyi di awal, tombol yang hanya mengatur layer, dan kotak teks
            // tidak dikirim (tombol di layer yang terlihat tetap ikut).
            if (b.isLabel || b.layerOnly || (b.layer.isNotEmpty() && b.layerHidden)) continue
            val inGame = b.showMode != ControlShowMode.MENU
            val inMenu = b.showMode != ControlShowMode.GAME
            val k = engineOpacity(b.opacity)

            if (b.isJoystick) {
                if (joy == null) {
                    joy = Joy(
                        placeOf(b.xPercent, b.yPercent, b.widthDp.toFloat(), b.heightDp.toFloat(), heightDp),
                        k, b.autoSprint, inGame, inMenu, tintOf(b), visOf(b), b.id
                    )
                }
                continue
            }
            if (b.isScroll) {
                // Widget gulir hotbar: separuh atas = gulir naik, separuh bawah = gulir turun.
                val halfH = b.heightDp / 2f
                val up = placeOf(b.xPercent, b.yPercent - quarter(b, heightDp), b.widthDp.toFloat(), halfH, heightDp)
                val down = placeOf(b.xPercent, b.yPercent + quarter(b, heightDp), b.widthDp.toFloat(), halfH, heightDp)
                add(Btn("UP", listOf("mouse.scroll.up"), up, k, false, b.cornerRadiusDp.toFloat(), false, false, inGame, inMenu, tint = tintOf(b), vis = visOf(b), amberId = b.id, part = PART_UP))
                add(Btn("DN", listOf("mouse.scroll.down"), down, k, false, b.cornerRadiusDp.toFloat(), false, false, inGame, inMenu, tint = tintOf(b), vis = visOf(b), amberId = b.id, part = PART_DOWN))
                continue
            }

            if (b.isSystem) {
                system.add(b)
                continue
            }
            buttonOf(b, heightDp, lookDrag, macros, amberMenu)?.let { add(it) }
        }
        for (b in system) {
            val btn = buttonOf(b, heightDp, lookDrag, macros, amberMenu) ?: continue
            if (out.none { it.keys == btn.keys }) add(btn)
        }
        return Plan(joy, out, scale)
    }

    /** Tombol Amber biasa (keyboard, mouse, kombinasi, atau sistem yang punya padanan) sebagai tombol mesin. */
    private fun buttonOf(b: CustomControlButton, heightDp: Float, lookDrag: Boolean, macros: Boolean, amberMenu: Boolean): Btn? {
        // Perintah, turbo, dan urutan aksi dijalankan pemutar makro mesin; tombolnya hanya memicu makro itu. Mesin tanpa
        // pemutar makro (macros = false): makro non-kombo tidak punya padanan dan dilewati oleh baris di bawah.
        val macro = if (macros && b.isMacro && b.macroType != "COMBO") RustMacros.defOf(b, { keyToken(it) }, { tokenOf(it) }) else null
        if (b.isMacro && b.macroType != "COMBO" && macro == null) return null
        val keys = if (macro != null) listOf(RustMacros.tokenFor(b.id)) else keysOf(b, amberMenu)
        if (keys.isEmpty()) return null
        return Btn(
            label = labelOf(b),
            keys = keys,
            place = placeOf(b.xPercent, b.yPercent, b.widthDp.toFloat(), b.heightDp.toFloat(), heightDp),
            opacity = engineOpacity(b.opacity),
            primary = !b.isSystem && b.heightDp >= 56,
            cornerDp = b.cornerRadiusDp.toFloat(),
            toggle = macro == null && (b.isToggle || (b.isMacro && b.macroType == "COMBO")),
            passthrough = !b.isSystem && !b.isMacro && (b.lookThrough || (lookDrag && (b.isMouseButton || b.keyCode == Key.GLFW_KEY_SPACE))),
            inGame = b.showMode != ControlShowMode.MENU,
            inMenu = b.showMode != ControlShowMode.GAME,
            macroId = if (macro != null) b.id else "",
            macro = macro,
            tint = tintOf(b),
            vis = visOf(b),
            amberId = b.id
        )
    }

    /** Kepekatan penempatan untuk mesin: paling rendah 15% (sama dengan [ControlLook.FADE_BELOW]); yang lebih rendah dipudarkan lewat [visOf]. */
    private fun engineOpacity(opacity: Float): Float =
        if (opacity.isNaN()) 0.85f else opacity.coerceIn(ControlLook.FADE_BELOW, 1f)

    /** Seberapa terlihat tombol ini (0 = hilang). Tombol sistem tidak pernah memudar. */
    private fun visOf(b: CustomControlButton): Float = ControlLook.fade(b.opacity, b.isSystem)

    /** Warna sendiri tombol ini (ARGB, 0 = bawaan). Tombol sistem selalu bawaan. */
    private fun tintOf(b: CustomControlButton): Int = if (b.isSystem) 0 else ControlLook.normalizeColor(b.color)

    /** Pergeseran vertikal (persen layar) dari pusat widget gulir ke pusat separuh atas/bawahnya. */
    private fun quarter(b: CustomControlButton, heightDp: Float): Float = (b.heightDp / 4f) / heightDp * 100f

    private fun placeOf(xPercent: Float, yPercent: Float, widthDp: Float, heightDp: Float, screenHeightDp: Float): Place {
        val wFrac = widthDp / screenHeightDp
        val hFrac = heightDp / screenHeightDp
        val size = sqrt(wFrac * hFrac).coerceIn(0.045f, 0.45f)
        return Place(
            x = (xPercent / 100f).coerceIn(0.025f, 0.975f),
            y = (yPercent / 100f).coerceIn(0.025f, 0.975f),
            size = size,
            wr = (wFrac / size).coerceIn(0.4f, 3.2f),
            hr = (hFrac / size).coerceIn(0.4f, 3.2f)
        )
    }

    private fun labelOf(b: CustomControlButton): String {
        val name = b.name.trim()
        return if (name.isNotEmpty()) name.take(9) else ""
    }

    /** Daftar token tombol mesin untuk tombol Amber ini (satu sampai tiga); kosong bila tidak punya padanan. */
    private fun keysOf(b: CustomControlButton, amberMenu: Boolean): List<String> {
        if (b.isSystem) {
            return when (b.systemAction) {
                "HIDE_GUI" -> listOf("key.keyboard.f1")
                // MENU membuka sidebar Amber di dalam mesin bila mesin punya (token `amber.menu`); selain itu Esc.
                "MENU" -> listOf(if (amberMenu) "amber.menu" else "key.keyboard.escape")
                "CLOSE" -> listOf("key.keyboard.escape")
                else -> emptyList() // FPS dan keyboard layar milik launcher, tidak ada di mesin
            }
        }
        // Gulir satu arah: roda mouse naik/turun (token yang sama dengan separuh widget gulir).
        if (b.scrollDirection.isNotEmpty()) {
            return listOf(if (ScrollDirection.isUp(b.scrollDirection)) "mouse.scroll.up" else "mouse.scroll.down")
        }
        if (b.isMacro) {
            if (b.macroType != "COMBO") return emptyList()
            val codes = if (b.macroComboKeys.isNotEmpty()) b.macroComboKeys else if (b.macroComboKey != 0) listOf(b.macroComboKey) else emptyList()
            val tokens = ArrayList<String>()
            tokenOf(b)?.let { tokens.add(it) }
            for (code in codes) keyToken(code)?.let { if (it !in tokens) tokens.add(it) }
            return tokens.take(3)
        }
        return listOfNotNull(tokenOf(b))
    }

    /** Token tombol/mouse mesin untuk tombol utama Amber ini, atau null bila mesin tidak mengenalnya. */
    private fun tokenOf(b: CustomControlButton): String? {
        if (b.isMouseButton) {
            return when (b.mouseButton) {
                Key.GLFW_MOUSE_BUTTON_LEFT -> "key.mouse.left"
                Key.GLFW_MOUSE_BUTTON_RIGHT -> "key.mouse.right"
                Key.GLFW_MOUSE_BUTTON_MIDDLE -> "key.mouse.middle"
                else -> null
            }
        }
        return keyToken(b.keyCode)
    }

    /** Kode tombol GLFW ke token keyboard mesin (`key.keyboard.*`); null bila mesin tidak mengenalnya. */
    internal fun keyToken(code: Int): String? {
        val name = when (code) {
            in 65..90 -> ('a' + (code - 65)).toString() // A..Z
            in 48..57 -> (code - 48).toString() // 0..9
            in 290..301 -> "f${code - 289}" // F1..F12
            32 -> "space"
            39 -> "apostrophe"
            44 -> "comma"
            45 -> "minus"
            46 -> "period"
            47 -> "slash"
            59 -> "semicolon"
            61 -> "equal"
            91 -> "left.bracket"
            92 -> "backslash"
            93 -> "right.bracket"
            96 -> "grave.accent"
            256 -> "escape"
            257 -> "enter"
            258 -> "tab"
            259 -> "backspace"
            260 -> "insert"
            261 -> "delete"
            262 -> "right"
            263 -> "left"
            264 -> "down"
            265 -> "up"
            266 -> "page.up"
            267 -> "page.down"
            268 -> "home"
            269 -> "end"
            280 -> "caps.lock"
            340 -> "left.shift"
            341 -> "left.control"
            342 -> "left.alt"
            344 -> "right.shift"
            345 -> "right.control"
            346 -> "right.alt"
            else -> return null
        }
        return "key.keyboard.$name"
    }

    /** Tinggi layar game dalam dp, sebagai pembagi ukuran tombol (mesin menyatakan ukuran terhadap tinggi layar). */
    private fun surfaceHeightDp(context: Context, orientation: String?): Float {
        val m = context.resources.displayMetrics
        val shortPx = min(m.widthPixels, m.heightPixels)
        val longPx = max(m.widthPixels, m.heightPixels)
        val portrait = orientation == "portrait" || orientation == "reverse-portrait"
        return max(1f, (if (portrait) longPx else shortPx) / m.density)
    }

    // ---- berkas mesin ----

    private fun build(json: JSONObject, plan: Plan): JSONObject {
        json.put("control_style", "goy-control")
        json.put("mode", "crosshair")
        json.put("split_controls", true)
        // Mode kidal dan ukuran tombol tidak dipaksa lagi: itu nilai kontrol yang disamakan dua arah dengan Amber
        // ([RustControlSync]); tata letak Amber tetap tepat karena nilai bawaannya netral (kanan, 100%).
        json.put("horizontal_margin", 0.0)
        json.put("vertical_margin", 0.0)
        json.put("dynamic_joystick", false)
        // Menu garis tiga (tombol yang membuka menu cepat mesin) mengikuti Pengaturan Rust > Menu garis tiga.
        // Tata letak tombol tetap datang dari editor kontrol Amber setiap PLAY.
        json.put("show_control_hub", SettingsManager.settings.value.rustControlHub)
        plan.joy?.let { json.put("sprint_with_joystick", it.autoSprint) }
        // Selalu preset bawaan, supaya mesin tidak menyimpan tata letak Amber ke preset pemain.
        json.put("preset_id", "default")
        json.put("active_profile", "default")
        json.put("active_goy_preset", "default")
        json.put("joystick_style", joystickStyle(plan.joy, plan.scale))

        // Tiga baris tata letak (satu per mode) wajib lengkap; gaya Goy hanya memakai baris joystick.
        val layouts = JSONArray()
        repeat(3) {
            val row = JSONArray()
            for (i in 0 until CONTROLS) {
                val f = FILLER[i]
                val p = placement(f[0], f[1], f[2], 1f, 1f, 0.65f)
                val joy = plan.joy
                if (i == MOVE && joy != null) {
                    row.put(
                        placement(joy.place.x, joy.place.y, joy.place.size, joy.place.wr, joy.place.hr, joy.opacity)
                            .put("visible_in_game", joy.inGame)
                            .put("visible_in_menu", joy.inMenu)
                    )
                } else {
                    row.put(p)
                }
            }
            layouts.put(row)
        }
        json.put("layouts", layouts)

        // Gaya Goy hanya memakai joystick bawaan mesin; kontrol bawaan lain diganti tombol kustom di bawah.
        val visibility = JSONArray()
        for (i in 0 until CONTROLS) visibility.put(if (i == MOVE && plan.joy != null) 1 else 2)
        json.put("button_visibility", visibility)

        val custom = JSONArray()
        for (b in plan.buttons) custom.put(customButton(b, plan.scale))
        json.put("custom_buttons", custom)
        return json
    }

    /**
     * Joystick berwarna kaca gelap dengan garis putih tipis dan kenop terang, seperti joystick Amber; dengan warna sendiri,
     * isian dan garisnya memakai warna itu. Memudar sampai hilang mengikuti [Joy.vis].
     */
    private fun joystickStyle(joy: Joy?, scale: Float): JSONObject {
        val k = joy?.opacity ?: 0.9f
        val v = joy?.vis ?: 1f
        val tint = joy?.tint ?: 0
        val tinted = tint != 0
        return JSONObject()
            .put("stick_stroke", round(1.5f * scale))
            .put(
                "stick_stroke_color",
                if (tinted) argb(fade(0.70f + 0.25f * k, k, v), tint) else argb(fade(0.34f + 0.30f * k, k, v), WHITE)
            )
            .put(
                "stick_color",
                if (tinted) argb(fade(0.28f + 0.20f * k, k, v), tint) else argb(fade(0.12f + 0.08f * k, k, v), WHITE)
            )
            .put("stick_opacity", 1.0)
            .put("stick_size", 0.36)
            .put("base_stroke", round(1.2f * scale))
            .put(
                "base_stroke_color",
                if (tinted) argb(fade(0.60f + 0.30f * k, k, v), tint) else argb(fade(0.16f + 0.12f * k, k, v), WHITE)
            )
            .put(
                "base_color",
                if (tinted) argb(fade(0.30f * (0.4f + 0.6f * k), k, v), tint)
                else argb(fade(0.20f * (0.4f + 0.6f * k), k, v), BLACK)
            )
            .put("base_opacity", 1.0)
            .put("base_roundness", 50.0)
            .put("move_area", "absolute-fixed")
    }

    /**
     * Satu tombol Amber sebagai tombol statis mesin. Mesin mengalikan alfa warna dengan kepekatan tombol, jadi
     * alfa yang diinginkan dibagi kepekatan (dibatasi 1) supaya hasil akhirnya sama dengan gambar Amber.
     */
    private fun customButton(b: Btn, scale: Float): JSONObject {
        val k = b.opacity
        val v = b.vis
        val tint = b.tint
        val tinted = tint != 0
        // Garis tepi saat ditekan atau aktif: kuning lembut bawaan, atau warna sendiri yang dicerahkan.
        val soft = if (tinted) ControlLook.lighten(tint, 0.55f) else YELLOW_SOFT
        val fillBase = if (b.primary) 0.30f else 0.22f
        val edgeBase = if (b.primary) 0.22f else 0.16f
        // Satu penempatan per mode mesin (tiga); isinya sama karena mode dikunci ke crosshair.
        fun styled(): JSONObject = placement(b.place.x, b.place.y, b.place.size, b.place.wr, b.place.hr, k)
            .put("passthrough", b.passthrough)
            .put("toggleable", b.toggle)
            .put("swipeable", false)
            .put("shape", 0)
            .put("icon_id", 0)
            .put("use_goy_style", true)
            .put("stroke_size", round((if (b.primary) 1.3f else 1.2f) * scale))
            .put("stroke_margin", 0.0)
            .put("stroke_roundness", round(min(b.cornerDp * scale, 50f)))
            .put("roundness", round(min(b.cornerDp * scale, 50f)))
            .put("shadow_size", 0.0)
            .put(
                "stroke_color",
                if (tinted) argb(fade(0.60f + 0.30f * k, k, v), tint) else argb(fade(edgeBase + 0.14f * k, k, v), WHITE)
            )
            .put(
                "button_color",
                if (tinted) argb(fade((if (b.primary) 0.44f else 0.36f) * (0.4f + 0.6f * k), k, v), tint)
                else argb(fade(fillBase * (0.4f + 0.6f * k), k, v), BLACK)
            )
            .put(
                "on_click_color",
                if (tinted) argb(fade(0.50f + 0.35f * k, k, v), tint) else argb(fade(0.34f + 0.30f * k, k, v), YELLOW)
            )
            .put("on_click_stroke_color", argb(fade(if (tinted) 0.90f else 0.85f, k, v), soft))
            .put(
                "on_toggle_color",
                if (tinted) argb(fade(0.28f, k, v), tint) else argb(fade(0.18f, k, v), YELLOW)
            )
            .put("on_toggle_stroke_color", argb(v, if (tinted) soft else YELLOW))
            .put("visible_in_game", b.inGame)
            .put("visible_in_menu", b.inMenu)
        val layouts = JSONArray()
        repeat(3) { layouts.put(styled()) }
        return JSONObject()
            .put("key", b.keys[0])
            .put("second_key", b.keys.getOrElse(1) { "" })
            .put("third_key", b.keys.getOrElse(2) { "" })
            // Mesin tidak punya warna tulisan sendiri: tombol yang hampir hilang juga dibuat tanpa nama supaya benar-benar tak terlihat.
            .put("custom_label", if (v > 0.5f) b.label else "")
            .put("always_visible", b.inMenu)
            .put("layouts", layouts)
    }

    private fun placement(x: Float, y: Float, size: Float, wr: Float, hr: Float, opacity: Float): JSONObject =
        JSONObject()
            .put("center", JSONArray().put(round(x)).put(round(y)))
            .put("size", round(size))
            .put("opacity", round(opacity))
            .put("width_ratio", round(wr))
            .put("height_ratio", round(hr))

    /**
     * Alfa yang dibagi kepekatan tombol (mesin mengalikannya lagi), dibatasi 0..1. [vis] (0..1) memudarkan warnanya
     * lebih jauh, sampai transparan penuh di 0.
     */
    private fun fade(alpha: Float, opacity: Float, vis: Float = 1f): Float = ((alpha * vis) / opacity).coerceIn(0f, 1f)

    /** Warna ARGB tanpa tanda (0xAARRGGBB) sebagai Long, bentuk yang dibaca mesin (u32). */
    private fun argb(alpha: Float, rgb: Int): Long =
        ((alpha * 255f).roundToInt().coerceIn(0, 255).toLong() shl 24) or (rgb.toLong() and 0xFFFFFFL)

    private fun round(v: Float): Double = Math.round(v * 1000f) / 1000.0

    private fun readObject(file: File): JSONObject? {
        if (!file.isFile) return null
        return try {
            JSONObject(file.readText())
        } catch (_: Exception) {
            null
        }
    }

    /** Tulis ke berkas sementara lalu pindahkan, supaya mesin tidak pernah membaca separuh isi. */
    private fun writeAtomic(target: File, text: String) {
        val temp = File(target.parentFile, TEMP_FILE)
        temp.writeText(text)
        if (!temp.renameTo(target)) {
            if (target.exists()) target.delete()
            if (!temp.renameTo(target)) {
                temp.delete()
                throw IOException("Tidak bisa menyimpan $target")
            }
        }
    }
}
