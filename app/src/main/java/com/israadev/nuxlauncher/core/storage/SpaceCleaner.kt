package com.israadev.nuxlauncher.core.storage

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.File
import java.nio.file.Files

/**
 * Mencari data aplikasi yang tidak lagi dipakai dan menghapusnya atas perintah pemain (Pengaturan > Aplikasi >
 * Penyimpanan data > Kelola ruang). Tanpa ketergantungan Android, jadi bisa diuji di JVM; yang mengumpulkan folder dan
 * daftar instance ada di [SpaceScanner].
 *
 * Aturan keselamatannya:
 *  - Hanya nama yang dikenal yang pernah masuk daftar hapus (tabel di bawah). Folder yang tidak dikenal hanya
 *    DITAMPILKAN ukurannya di rincian, tidak pernah ditawarkan untuk dihapus.
 *  - Dunia, mod, resource pack, shader, akun, profil, dan pengaturan tidak pernah masuk daftar hapus.
 *  - [delete] memeriksa ulang setiap jalur (harus di dalam folder milik aplikasi, bukan folder yang dilindungi) dan
 *    memakai [StorageMigration.deleteTree], yang tidak mengikuti symlink.
 *  - Semua tombol hapus mati selama game, mesin, atau pemasangan berjalan ([Env.busy]).
 *  - Pada keraguan (berkas versi tidak terbaca, indeks aset rusak) bagian itu tidak ditawarkan.
 */
object SpaceCleaner {

    enum class Group { RUST, JAVA, CACHE }

    /** Satu kelompok sisa yang bisa dihapus bersama. */
    class Item(
        val id: String,
        val group: Group,
        val title: String,
        val desc: String,
        /** Jalur yang akan dihapus; semuanya ada saat dipindai. */
        val paths: List<File>,
        val bytes: Long,
        /** Alasan tombol Hapus mati, atau null bila boleh dihapus. */
        val blocked: String?,
        /** Nama yang ikut terhapus (maksimal [MAX_NAMES]), untuk ditampilkan di konfirmasi. */
        val names: List<String> = emptyList()
    )

    /** Satu baris rincian isi folder: hanya untuk dilihat. */
    class Folder(val name: String, val label: String?, val bytes: Long)

    class Report(
        val items: List<Item>,
        /** Isi folder data mesin Rust (files/starling). */
        val rust: List<Folder>,
        /** Isi folder data Amber (instance, versi, library, aset). */
        val data: List<Folder>,
        /** Isi folder files aplikasi. */
        val app: List<Folder>,
        val totalBytes: Long,
        val busy: Boolean
    )

    /** Hasil penghapusan. [refused] true bila item dikunci atau jalurnya ditolak pemeriksaan. */
    class Outcome(val freedBytes: Long, val failedPaths: Int, val refused: Boolean)

    class Env(
        /** Folder data mesin Rust: files/starling. */
        val rustHome: File,
        /** Folder data mesin Horizon lama: files/horizon. */
        val oldHorizon: File,
        /** Folder data Amber (instances/, versions/, libraries/, assets/). */
        val dataRoot: File,
        /** Folder files aplikasi. */
        val filesDir: File,
        /** Folder cache aplikasi (internal dan eksternal). */
        val cacheDirs: List<File>,
        /** Versi Minecraft yang dipakai instance Java (bukan Rust). */
        val javaMcVersions: Set<String>,
        /** Game, mesin, atau pemasangan sedang berjalan. */
        val busy: Boolean
    )

    const val BUSY_REASON = "Game atau pemasangan sedang berjalan. Tutup dulu."

    /** Berkas hasil olahan yang menandakan game Rust sudah selesai disiapkan (sama dengan StarlingEngine). */
    private const val PREPARED = "resources/assets/minecraft/sounds.json"

    /** Penanda HorizonImport: dunia dan mod Horizon lama sudah disalin ke Rust. */
    private const val HORIZON_COPIED = "amber-horizon-copied"

    /** Isi folder data Rust yang tidak boleh dihapus lewat fitur ini, apa pun yang terjadi. */
    private val PROTECTED_RUST = setOf(
        "saves", "resources", "accounts", "profiles", "mods", "resourcepacks", "shaderpacks", "screenshots",
        "options.txt", "servers.dat", "android-launcher.json"
    )

    private const val MIN_BYTES = 512L * 1024L
    private const val MIN_FOLDER_BYTES = 1024L * 1024L
    private const val MAX_FOLDERS = 8
    const val MAX_NAMES = 12
    private const val MAX_JSON_BYTES = 8L * 1024L * 1024L

    private val RUST_LABELS = mapOf(
        "resources" to "Game Minecraft yang sudah disiapkan (dipakai game)",
        "saves" to "Dunia",
        "mods" to "Mod",
        "resourcepacks" to "Resource pack",
        "shaderpacks" to "Shader",
        "screenshots" to "Tangkapan layar",
        "profiles" to "Profil game",
        "accounts" to "Akun mesin",
        "minecraft" to "Unduhan resmi Minecraft",
        "minecraft.dropped" to "Unduhan resmi Minecraft",
        "preparer" to "Sisa penyiapan game",
        "native" to "Pustaka hasil Compile",
        "logs" to "Log dan laporan",
        "crash-reports" to "Log dan laporan",
        "performance" to "Log dan laporan",
        "mod-browser" to "Cache penelusur mod",
        "moved-to-shared" to "Salinan lama yang dipindahkan mesin (periksa dulu sebelum menghapus)"
    )

    private val DATA_LABELS = mapOf(
        "instances" to "Instance (dunia dan mod)",
        "versions" to "Versi Minecraft",
        "libraries" to "Library game",
        "assets" to "Aset game"
    )

    private val APP_LABELS = mapOf(
        "starling" to "Data mesin Rust",
        "horizon" to "Mesin Rust lama (Horizon)",
        "runtimes" to "Java (runtime)",
        "home_bg" to "Latar Beranda",
        "skins" to "Skin",
        "capes" to "Jubah"
    )

    // ------------------------------------------------------------------------------------------ pemindaian

    /** Null bila [isCancelled] membatalkan di tengah jalan. */
    fun scan(env: Env, isCancelled: () -> Boolean = { false }): Report? {
        val s = Scanner(env, isCancelled)
        val items = ArrayList<Item>()
        s.rustItems(items)
        s.javaItems(items)
        s.cacheItem(items)

        val rustSizes = s.childSizes(env.rustHome)
        val rustTotal = rustSizes.sumOf { it.second }
        val dataSizes = s.childSizes(env.dataRoot)
        val appSizes = s.childSizes(env.filesDir, canon(env.rustHome), rustTotal)
        var total = appSizes.sumOf { it.second }
        if (!isInside(env.dataRoot, env.filesDir)) total += dataSizes.sumOf { it.second }
        for (dir in env.cacheDirs) total += s.size(dir)
        if (s.stopped) return null

        return Report(
            items = items,
            rust = folders(rustSizes, RUST_LABELS),
            data = folders(dataSizes, DATA_LABELS),
            app = folders(appSizes, APP_LABELS),
            totalBytes = total,
            busy = env.busy
        )
    }

    private fun folders(sizes: List<Pair<File, Long>>, labels: Map<String, String>): List<Folder> =
        sizes.filter { it.second >= MIN_FOLDER_BYTES }
            .sortedByDescending { it.second }
            .take(MAX_FOLDERS)
            .map { Folder(it.first.name, labels[it.first.name], it.second) }

    private class Scanner(val env: Env, val isCancelled: () -> Boolean) {
        var stopped = false

        /** Ukuran berkas atau folder (symlink dihitung 0 dan tidak diikuti). */
        fun size(f: File): Long {
            if (stopped) return 0L
            if (isSymlink(f)) return 0L
            if (f.isFile) return f.length()
            val n = StorageMigration.measure(f, isCancelled)
            if (n == null) {
                stopped = true
                return 0L
            }
            return n
        }

        /** Isi langsung [dir] beserta ukurannya. Untuk [knownDir] dipakai [knownBytes] yang sudah dihitung. */
        fun childSizes(dir: File, knownDir: File? = null, knownBytes: Long = 0L): List<Pair<File, Long>> {
            val kids = dir.listFiles() ?: return emptyList()
            return kids.map { k ->
                if (knownDir != null && canon(k) == knownDir) k to knownBytes else k to size(k)
            }
        }

        private fun exists(f: File) = f.exists() || isSymlink(f)

        /** Item bila ada jalur yang ada dan cukup besar; selain itu null. */
        fun make(
            id: String,
            group: Group,
            title: String,
            desc: String,
            paths: List<File>,
            blocked: String?,
            names: List<String> = emptyList()
        ): Item? {
            val present = paths.filter { exists(it) }
            if (present.isEmpty()) return null
            val bytes = present.sumOf { size(it) }
            if (stopped || bytes < MIN_BYTES) return null
            return Item(id, group, title, desc, present, bytes, if (env.busy) BUSY_REASON else blocked, names)
        }

        fun rustItems(out: MutableList<Item>) {
            val home = env.rustHome
            val prepared = File(home, PREPARED).isFile

            if (env.oldHorizon.isDirectory) {
                val copied = File(home, HORIZON_COPIED).exists()
                make(
                    "rust-old", Group.RUST, "Mesin Rust lama (Horizon)",
                    "Data mesin Horizon dari versi Amber yang lebih lama. Dunia, resource pack, shader, dan mod di " +
                        "dalamnya sudah disalin ke Rust; aslinya tidak pernah dihapus otomatis.",
                    listOf(env.oldHorizon),
                    if (copied) null else "Isinya belum disalin ke Rust. Buka Rust sekali dulu, penyalinan berjalan otomatis."
                )?.let(out::add)
            }

            if (!home.isDirectory) return

            make(
                "rust-official", Group.RUST, "Unduhan resmi Minecraft untuk Rust",
                "Berkas Minecraft yang diunduh untuk menyiapkan game. Setelah game disiapkan, mesin tidak " +
                    "membutuhkannya lagi. Bila nanti perlu disiapkan ulang (mis. versi baru), berkasnya diunduh lagi.",
                listOf(File(home, "minecraft"), File(home, "minecraft.dropped")),
                if (prepared) null else "Game belum selesai disiapkan, berkas ini masih dibutuhkan."
            )?.let(out::add)

            val prep = ArrayList<File>()
            prep += File(home, "preparer")
            if (prepared && File(home, "resources").isDirectory) prep += File(home, ".resources.starling-previous")
            make(
                "rust-prep", Group.RUST, "Sisa penyiapan game Rust",
                "Java sementara, berkas kerja, dan cadangan resource sebelumnya. Penyiapan yang terputus " +
                    "meninggalkannya. Dibuat lagi bila game perlu disiapkan ulang.",
                prep, null
            )?.let(out::add)

            val native = File(home, "native")
            val builds = native.listFiles { x -> x.isDirectory && !isSymlink(x) }.orEmpty().toList()
            if (builds.isNotEmpty()) {
                make(
                    "rust-native", Group.RUST, "Pustaka hasil Compile (mod native)",
                    "Pustaka mesin hasil Compile, termasuk sisa dari mesin lama. Setelah dihapus, mesin memakai " +
                        "pustaka bawaan aplikasi; mod yang sudah di-Compile perlu di-Compile lagi.",
                    builds + File(native, "current"), null,
                    builds.map { it.name }.sorted().take(MAX_NAMES)
                )?.let(out::add)
            }

            make(
                "rust-logs", Group.RUST, "Log dan laporan Rust",
                "Log game, laporan crash, dan laporan performa. Tidak memengaruhi game; hapus bila tidak perlu " +
                    "dikirim sebagai bukti.",
                listOf(File(home, "logs"), File(home, "crash-reports"), File(home, "launcher/logs"), File(home, "performance")),
                null
            )?.let(out::add)

            make(
                "rust-cache", Group.RUST, "Cache Rust",
                "Unduhan sementara penelusur mod, kotak impor, dan cache konten. Dibuat lagi otomatis saat dibutuhkan.",
                listOf(File(home, "mod-browser"), File(home, "import-inbox"), File(home, "tmp"), File(home, ".sunrise-cache")),
                null
            )?.let(out::add)
        }

        fun javaItems(out: MutableList<Item>) {
            versionsItem()?.let(out::add)
            assetsItem()?.let(out::add)
        }

        private fun versionUsed(name: String): Boolean =
            env.javaMcVersions.any { it.isNotEmpty() && (name == it || name.contains(it)) }

        private fun versionsItem(): Item? {
            val dir = File(env.dataRoot, "versions")
            val unused = dir.listFiles { x -> x.isDirectory && !isSymlink(x) && !versionUsed(x.name) }
                .orEmpty().sortedBy { it.name }
            if (unused.isEmpty()) return null
            return make(
                "java-versions", Group.JAVA, "Versi Minecraft tanpa instance",
                "Jar dan data versi Minecraft yang tidak dipakai instance mana pun. Diunduh lagi bila nanti ada " +
                    "instance yang memakainya.",
                unused, null, unused.map { it.name }.take(MAX_NAMES)
            )
        }

        /**
         * Aset (suara, bahasa, tekstur) yang hanya dibutuhkan versi tanpa instance. Yang dipertahankan adalah semua
         * objek yang tercantum di indeks aset versi yang masih dipakai. Bila berkas versi yang dipakai ada tetapi
         * tidak terbaca, tidak ada yang ditawarkan: lebih baik kurang menghapus daripada menghapus yang dipakai.
         */
        private fun assetsItem(): Item? {
            val assets = File(env.dataRoot, "assets")
            val indexes = File(assets, "indexes")
            val objects = File(assets, "objects")
            if (!indexes.isDirectory && !objects.isDirectory) return null

            val neededIds = HashSet<String>()
            for (v in env.javaMcVersions) {
                if (v.isEmpty() || v.contains('/') || v.contains('\\') || v == "." || v == "..") continue
                val json = File(env.dataRoot, "versions/$v/$v.json")
                if (!json.isFile) continue // belum diunduh: belum ada aset yang harus dijaga
                val obj = readJson(json) ?: return null
                val id = assetIndexId(obj) ?: return null
                neededIds += id
            }

            val keep = HashSet<String>()
            for (id in neededIds) {
                val file = File(indexes, "$id.json")
                if (!file.isFile) continue // indeksnya belum diunduh: belum ada objek yang harus dijaga
                val obj = readJson(file) ?: return null
                val objs = obj.getAsJsonObject("objects") ?: return null
                for ((_, entry) in objs.entrySet()) {
                    val hash = (entry as? JsonObject)?.get("hash")?.takeIf { it.isJsonPrimitive }?.asString ?: continue
                    keep += hash
                }
            }

            val doomed = ArrayList<File>()
            val names = ArrayList<String>()
            for (f in indexes.listFiles { x -> x.isFile && x.name.endsWith(".json") }.orEmpty().sortedBy { it.name }) {
                if (f.name.removeSuffix(".json") !in neededIds) {
                    doomed += f
                    names += f.name.removeSuffix(".json")
                }
            }
            for (bucket in objects.listFiles { x -> x.isDirectory && !isSymlink(x) }.orEmpty()) {
                if (stopped || isCancelled()) {
                    stopped = true
                    return null
                }
                for (f in bucket.listFiles { x -> x.isFile && !isSymlink(x) }.orEmpty()) {
                    if (f.name !in keep) doomed += f
                }
            }
            if (doomed.isEmpty()) return null
            val bytes = doomed.sumOf { it.length() }
            if (bytes < MIN_BYTES) return null
            return Item(
                "java-assets", Group.JAVA, "Aset game tanpa instance",
                "Suara, bahasa, dan tekstur bersama yang hanya dibutuhkan versi yang sudah tidak punya instance. " +
                    "Diunduh lagi saat dibutuhkan.",
                doomed, bytes, if (env.busy) BUSY_REASON else null, names.take(MAX_NAMES)
            )
        }

        fun cacheItem(out: MutableList<Item>) {
            val kids = env.cacheDirs.flatMap { it.listFiles().orEmpty().toList() }
            make(
                "cache", Group.CACHE, "Cache aplikasi",
                "Berkas sementara: gambar mod, unduhan pembaruan, salinan modpack. Dibuat lagi otomatis.",
                kids, null
            )?.let(out::add)
        }
    }

    private fun readJson(file: File): JsonObject? = try {
        if (file.length() > MAX_JSON_BYTES) {
            null
        } else {
            JsonParser.parseString(file.readText()).takeIf { it.isJsonObject }?.asJsonObject
        }
    } catch (_: Exception) {
        null
    }

    /** Id indeks aset dari berkas versi: `assetIndex.id`, atau `assets` pada berkas yang lebih tua. */
    internal fun assetIndexId(version: JsonObject): String? {
        val raw = version.getAsJsonObject("assetIndex")?.get("id")?.takeIf { it.isJsonPrimitive }?.asString
            ?: version.get("assets")?.takeIf { it.isJsonPrimitive }?.asString
        // Dipakai sebagai nama berkas: satu nama biasa saja
        return raw?.takeIf { it.isNotEmpty() && it.length <= 64 && it.all { c -> c.isLetterOrDigit() || c == '.' || c == '-' || c == '_' } && it != "." && it != ".." }
    }

    // ------------------------------------------------------------------------------------------ penghapusan

    /**
     * Menghapus [item]. Memeriksa lagi keadaan terbaru ([env] dibuat ulang oleh pemanggil tepat sebelum ini):
     * item yang dikunci atau jalur yang ditolak tidak disentuh.
     */
    fun delete(item: Item, env: Env): Outcome {
        if (env.busy || item.blocked != null) return Outcome(0L, 0, true)
        var freed = 0L
        var failed = 0
        var refused = false
        for (p in item.paths) {
            if (!allowed(p, env)) {
                refused = true
                continue
            }
            val before = pathBytes(p)
            if (StorageMigration.deleteTree(p)) freed += before else failed++
        }
        return Outcome(freed, failed, refused)
    }

    private fun pathBytes(p: File): Long = when {
        isSymlink(p) -> 0L
        p.isFile -> p.length()
        else -> StorageMigration.measure(p) ?: 0L
    }

    /** Jalur boleh dihapus: di dalam folder milik aplikasi dan bukan folder yang dilindungi. */
    internal fun allowed(p: File, env: Env): Boolean {
        val c = canon(p) ?: return false
        if (c.name.isEmpty()) return false
        val horizon = canon(env.oldHorizon)
        if (horizon != null && c == horizon) return true
        val rust = canon(env.rustHome)
        if (rust != null && c.parentFile == rust && c.name in PROTECTED_RUST) return false
        val roots = listOf(env.rustHome, File(env.dataRoot, "versions"), File(env.dataRoot, "assets")) + env.cacheDirs
        return roots.any { r ->
            val rc = canon(r)
            rc != null && c.path.startsWith(rc.path + File.separator)
        }
    }

    /** Jalur mutlak dengan induk yang sudah dibereskan; bagian terakhir tidak diikuti bila symlink. */
    private fun canon(f: File): File? = try {
        val abs = f.absoluteFile
        val parent = abs.parentFile?.canonicalFile
        if (parent == null) null else File(parent, abs.name)
    } catch (_: Exception) {
        null
    }

    private fun isInside(child: File, parent: File): Boolean {
        val c = canon(child) ?: return false
        val p = canon(parent) ?: return false
        return c.path == p.path || c.path.startsWith(p.path + File.separator)
    }

    private fun isSymlink(f: File): Boolean = try {
        Files.isSymbolicLink(f.toPath())
    } catch (_: Throwable) {
        false
    }
}
