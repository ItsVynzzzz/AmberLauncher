package com.israadev.nuxlauncher.core.mods

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.israadev.nuxlauncher.core.models.ModrinthVersion
import com.israadev.nuxlauncher.core.models.ModrinthVersionFile
import java.io.File
import java.io.IOException
import java.util.zip.ZipFile

/**
 * Paket mod optimasi otomatis untuk instance Fabric, Quilt, NeoForge, dan Forge.
 *
 * Isinya mod optimasi yang sudah teruji, diunduh dari Modrinth untuk versi Minecraft instance itu:
 * Sodium (gambar dunia), Lithium (logika game), FerriteCore (memori), ImmediatelyFast (entity, teks, HUD, peta),
 * dan Entity Culling (entity dan block entity di balik tembok tidak digambar dan tidak diproses; nama pemain
 * tetap terlihat).
 *
 * Aturan supaya pilihan pemain tidak diganggu:
 * - Mod yang sudah ada (menyala atau .disabled) tidak pernah diduplikasi.
 * - Mod paket yang dimatikan atau dihapus pemain tidak dipasang lagi.
 * - Mod yang bertabrakan (mis. OptiFine) membuat mod terkait dilewati.
 * - Bila game gagal terbuka dengan paket ini, paketnya dilepas sampai daftar mod berubah.
 * - Instance dari modpack tidak disentuh. Mematikan saklar menghapus semua yang dipasang paket ini.
 *
 * Catatan yang dipasang disimpan di [STATE_FILE] di folder game instance. Dipanggil di proses launcher sebelum
 * game dibuka ([sync]) dan di proses game untuk mencatat hasil peluncuran ([markLaunchStarted],
 * [markLaunchSucceeded], [markLaunchFailed]).
 */
object OptimizationPack {

    const val STATE_FILE = "amber-optimasi.json"
    private const val RETRY_UNAVAILABLE_MS = 7L * 24L * 60L * 60L * 1000L
    private const val BUDGET_MS = 60_000L
    private const val TEMP_SUFFIX = ".amber-unduh"
    private const val FABRIC_API_ID = "fabric-api"
    private const val FABRIC_API_PROJECT = "P7dR8mSH"
    private val LOADERS = setOf("fabric", "quilt", "neoforge", "forge")

    private class PackMod(val slug: String, val modId: String, val conflicts: Set<String> = emptySet())

    private val PACK = listOf(
        PackMod("sodium", "sodium", setOf("optifine", "optifabric", "embeddium", "rubidium", "vulkanmod")),
        PackMod("lithium", "lithium", setOf("canary", "radium")),
        PackMod("ferrite-core", "ferritecore"),
        PackMod("immediatelyfast", "immediatelyfast", setOf("optifine", "optifabric", "vulkanmod")),
        PackMod("entityculling", "entityculling")
    )

    /** Sumber versi dan berkas mod (Modrinth). */
    interface Catalog {
        @Throws(IOException::class)
        fun versions(project: String, mcVersion: String, loader: String): List<ModrinthVersion>

        /** Mengunduh ke [dest] dan memeriksa sidik jarinya; gagal berarti melempar galat. */
        @Throws(IOException::class)
        fun download(file: ModrinthVersionFile, dest: File)
    }

    class Request(
        val gameDir: File,
        val mcVersion: String,
        val loader: String,
        val loaderVersion: String,
        val rendererId: String,
        val enabled: Boolean
    )

    private class PackFile(val name: String, val modId: String)

    private class State {
        var key = ""
        val files = ArrayList<PackFile>()
        val optedOut = LinkedHashSet<String>()
        val unavailable = HashMap<String, Long>()
        var pendingLaunches = 0
        var signature = ""
        var blockedSignature = ""
    }

    private class ModInfo(
        val id: String,
        val provides: List<String>,
        val breaks: List<String>,
        val depends: List<String>,
        val loaderPredicate: JsonElement?
    )

    private class Installed(val ids: MutableSet<String>, val breaks: Set<String>, val signature: String)

    /**
     * Menyamakan folder mods dengan paket. Mengembalikan baris catatan untuk log.
     * [onDownload] dipanggil sekali bila ada yang perlu diambil dari internet.
     */
    @Synchronized
    fun sync(
        request: Request,
        catalog: Catalog,
        now: () -> Long = System::currentTimeMillis,
        onDownload: () -> Unit = {}
    ): List<String> {
        val log = ArrayList<String>()
        val gameDir = request.gameDir
        val stateFile = File(gameDir, STATE_FILE)
        val mods = File(gameDir, "mods")
        if (!request.enabled) {
            if (!stateFile.exists()) return log
            val removed = removeManaged(mods, readState(stateFile))
            stateFile.delete()
            if (removed.isNotEmpty()) log.add("Paket mod optimasi dimatikan, dihapus: ${removed.joinToString(", ")}")
            return log
        }
        val loader = request.loader.trim().lowercase()
        if (loader !in LOADERS) {
            log.add("Instance tanpa mod loader: paket mod optimasi tidak bisa dipasang")
            return log
        }
        // Versi mod untuk Minecraft lama butuh dependensi lain yang tidak diurus paket ini.
        val minor = Regex("^1\\.(\\d+)").find(request.mcVersion)?.groupValues?.get(1)?.toIntOrNull()
        if (minor != null && minor < 16) {
            log.add("Paket mod optimasi hanya untuk Minecraft 1.16 ke atas")
            return log
        }
        val state = readState(stateFile)
        if (isModpack(gameDir)) {
            removeManaged(mods, state)
            stateFile.delete()
            log.add("Instance modpack: paket mod optimasi tidak dipasang supaya susunan modpack tidak berubah")
            return log
        }
        mods.mkdirs()
        mods.listFiles()?.filter { it.name.endsWith(TEMP_SUFFIX) || it.name.endsWith("$TEMP_SUFFIX.part") }
            ?.forEach { it.delete() }

        val key = "$loader|${request.mcVersion}"
        if (state.key != key) {
            removeManaged(mods, state)
            state.unavailable.clear()
            state.pendingLaunches = 0
            state.blockedSignature = ""
            state.key = key
        }
        forgetTouched(mods, state)

        val user = readInstalled(mods, state.files.map { it.name }.toSet())
        dropClashing(request, mods, state, user, log)
        if (user.signature != state.signature) state.pendingLaunches = 0
        state.signature = user.signature
        if (state.pendingLaunches >= 2 && state.files.isNotEmpty()) {
            val removed = removeManaged(mods, state)
            state.blockedSignature = user.signature
            state.pendingLaunches = 0
            log.add("Game gagal sampai ke menu dengan paket optimasi, jadi dilepas: ${removed.joinToString(", ")}")
        }
        if (state.blockedSignature.isNotEmpty()) {
            if (state.blockedSignature == user.signature) {
                log.add("Paket mod optimasi ditahan sampai daftar mod berubah (atau saklarnya dimatikan lalu dinyalakan)")
                writeState(stateFile, state)
                return log
            }
            state.blockedSignature = ""
        }

        install(request, loader, catalog, state, user, now, onDownload, log)
        writeState(stateFile, state)
        if (state.files.isNotEmpty()) {
            log.add("Mod paket optimasi aktif: ${state.files.joinToString(", ") { it.name }}")
        }
        return log
    }

    /** Proses game: JVM akan dijalankan dengan paket terpasang. */
    @Synchronized
    fun markLaunchStarted(gameDir: File) = update(gameDir) { if (it.files.isNotEmpty()) it.pendingLaunches++ }

    /** Proses game: game sampai ke menu (atau ditutup pemain dengan normal). */
    @Synchronized
    fun markLaunchSucceeded(gameDir: File) = update(gameDir) { it.pendingLaunches = 0 }

    /** Proses game: JVM berhenti karena galat sebelum sampai ke menu. Peluncuran berikutnya melepas paket. */
    @Synchronized
    fun markLaunchFailed(gameDir: File) = update(gameDir) { if (it.files.isNotEmpty()) it.pendingLaunches = 2 }

    private fun update(gameDir: File, change: (State) -> Unit) {
        try {
            val file = File(gameDir, STATE_FILE)
            if (!file.exists()) return
            val state = readState(file)
            change(state)
            writeState(file, state)
        } catch (_: Exception) {
        }
    }

    private fun install(
        request: Request,
        loader: String,
        catalog: Catalog,
        state: State,
        user: Installed,
        now: () -> Long,
        onDownload: () -> Unit,
        log: MutableList<String>
    ) {
        val installed = user.ids
        state.files.forEach { installed.add(it.modId) }
        val deadline = now() + BUDGET_MS
        var announced = false
        for (mod in PACK) {
            if (now() > deadline) break
            if (mod.modId in installed || mod.modId in state.optedOut) continue
            if (mod.slug == "sodium" && !rendererRunsSodium(request.rendererId)) continue
            if (mod.conflicts.any { it in installed } || mod.modId in user.breaks) {
                log.add("Lewati ${mod.slug}: bertabrakan dengan mod yang sudah terpasang")
                continue
            }
            val checked = state.unavailable[mod.slug]
            if (checked != null && now() - checked < RETRY_UNAVAILABLE_MS) continue
            if (!announced) {
                announced = true
                onDownload()
            }
            val before = state.files.size
            try {
                if (!add(mod.slug, request, loader, catalog, state, installed, 0)) {
                    state.unavailable[mod.slug] = now()
                    log.add("Lewati ${mod.slug}: tidak ada versi yang cocok untuk ${request.mcVersion} ($loader)")
                }
            } catch (e: IOException) {
                rollback(request.gameDir, state, installed, before)
                log.add("Unduhan mod optimasi gagal (${e.message}); dicoba lagi saat game dibuka berikutnya")
                break
            } catch (e: Exception) {
                rollback(request.gameDir, state, installed, before)
                log.add("Lewati ${mod.slug}: ${e.message}")
            }
        }
    }

    /** Memasang satu proyek beserta dependensi wajibnya. False bila tidak ada versi yang bisa dipakai. */
    private fun add(
        project: String,
        request: Request,
        loader: String,
        catalog: Catalog,
        state: State,
        installed: MutableSet<String>,
        depth: Int
    ): Boolean {
        val mods = File(request.gameDir, "mods")
        // Urutan Modrinth: terbaru dulu. Rilis didahulukan daripada beta (urutan di dalamnya tetap).
        val candidates = catalog.versions(project, request.mcVersion, loader)
            .sortedBy { if (it.versionType == "release") 0 else 1 }
            .take(3)
        for (version in candidates) {
            val remote = version.files.firstOrNull { it.primary } ?: version.files.firstOrNull() ?: continue
            val name = File(remote.filename).name
            if (!name.endsWith(".jar", ignoreCase = true) || name.startsWith(".")) continue
            val target = File(mods, name)
            if (target.exists() || File(mods, "$name.disabled").exists()) continue
            val temp = File(mods, name + TEMP_SUFFIX)
            catalog.download(remote, temp)
            val info = readMod(temp)
            if (info == null) {
                temp.delete()
                continue
            }
            if (info.id in installed) {
                temp.delete()
                return true
            }
            if (!loaderSatisfies(info.loaderPredicate, loader, request.loaderVersion) ||
                info.breaks.any { it in installed }
            ) {
                temp.delete()
                continue
            }
            if (!temp.renameTo(target)) {
                temp.delete()
                throw IOException("gagal menyimpan $name")
            }
            val before = state.files.size
            state.files.add(PackFile(name, info.id))
            installed.add(info.id)
            installed.addAll(info.provides)

            val wanted = LinkedHashSet<String>()
            version.dependencies.orEmpty()
                .filter { it.dependencyType == "required" }
                .mapNotNull { it.projectId }
                .forEach { wanted.add(it) }
            val needsFabricApi = info.depends.any { it == "fabric-api" || it == "fabric" }
            if (needsFabricApi) wanted.add(FABRIC_API_PROJECT)
            if (FABRIC_API_ID in installed) wanted.remove(FABRIC_API_PROJECT)
            val complete = depth < 2 && wanted.all { add(it, request, loader, catalog, state, installed, depth + 1) }
            if (wanted.isNotEmpty() && !complete) {
                rollback(request.gameDir, state, installed, before)
                continue
            }
            return true
        }
        return false
    }

    private fun rollback(gameDir: File, state: State, installed: MutableSet<String>, size: Int) {
        while (state.files.size > size) {
            val file = state.files.removeAt(state.files.lastIndex)
            File(File(gameDir, "mods"), file.name).delete()
            installed.remove(file.modId)
        }
    }

    private fun removeManaged(mods: File, state: State): List<String> {
        val removed = ArrayList<String>()
        for (file in state.files) {
            val active = File(mods, file.name)
            val disabled = File(mods, file.name + ".disabled")
            if (active.exists() && active.delete()) removed.add(file.name)
            if (disabled.exists()) disabled.delete()
        }
        state.files.clear()
        return removed
    }

    /**
     * Melepas mod paket yang kini mengganggu: pemain memasang sendiri mod yang sama (dua salinan membuat Fabric
     * menolak start), memasang mod yang bertabrakan, atau mengganti renderer ke yang tidak sanggup Sodium.
     */
    private fun dropClashing(request: Request, mods: File, state: State, user: Installed, log: MutableList<String>) {
        val iterator = state.files.iterator()
        while (iterator.hasNext()) {
            val file = iterator.next()
            val conflicts = PACK.firstOrNull { it.modId == file.modId }?.conflicts.orEmpty()
            val clash = file.modId in user.ids ||
                file.modId in user.breaks ||
                conflicts.any { it in user.ids } ||
                readMod(File(mods, file.name))?.breaks?.any { it in user.ids } == true ||
                (file.modId == "sodium" && !rendererRunsSodium(request.rendererId))
            if (!clash) continue
            File(mods, file.name).delete()
            iterator.remove()
            log.add("Dilepas dari paket optimasi karena tidak cocok dengan susunan sekarang: ${file.name}")
        }
    }

    /** Berkas paket yang dimatikan, dihapus, atau diganti pemain dilepas dari catatan dan tidak dipasang lagi. */
    private fun forgetTouched(mods: File, state: State) {
        val missing = state.files.filter { !File(mods, it.name).exists() }
        if (missing.isEmpty()) return
        state.files.removeAll(missing.toSet())
        val present = readInstalled(mods, emptySet()).ids
        for (file in missing) {
            val disabled = File(mods, file.name + ".disabled").exists()
            // Mod yang sama dengan nama berkas lain berarti diperbarui pemain: sekarang miliknya, bukan milik paket.
            if (disabled || file.modId !in present) state.optedOut.add(file.modId)
        }
    }

    private fun readInstalled(mods: File, skip: Set<String>): Installed {
        val ids = LinkedHashSet<String>()
        val breaks = HashSet<String>()
        val names = ArrayList<String>()
        mods.listFiles()?.forEach { file ->
            val name = file.name
            val enabled = name.endsWith(".jar", ignoreCase = true)
            if (!enabled && !name.endsWith(".jar.disabled", ignoreCase = true)) return@forEach
            if (name.removeSuffix(".disabled") in skip) return@forEach
            if (name.lowercase().contains("optifine")) ids.add("optifine")
            val info = readMod(file)
            if (info != null) {
                ids.add(info.id)
                ids.addAll(info.provides)
                if (enabled) breaks.addAll(info.breaks)
            }
            if (enabled) names.add(name)
        }
        names.sort()
        // Diawali "mods:" supaya folder tanpa mod pun punya sidik yang tidak kosong.
        return Installed(ids, breaks, "mods:" + names.joinToString("|"))
    }

    private fun readMod(jar: File): ModInfo? {
        return try {
            ZipFile(jar).use { zip ->
                fun text(path: String): String? = zip.getEntry(path)?.let { entry ->
                    zip.getInputStream(entry).bufferedReader().use { it.readText() }
                }
                text("fabric.mod.json")?.let { return fabricInfo(it) }
                text("quilt.mod.json")?.let { return quiltInfo(it) }
                (text("META-INF/neoforge.mods.toml") ?: text("META-INF/mods.toml"))?.let { return tomlInfo(it) }
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun fabricInfo(json: String): ModInfo? {
        val root = JsonParser.parseString(json).asJsonObject
        val id = root.get("id")?.asString ?: return null
        val depends = root.get("depends") as? JsonObject
        return ModInfo(
            id = id,
            provides = strings(root.get("provides")),
            breaks = (root.get("breaks") as? JsonObject)?.entrySet()?.map { it.key }.orEmpty(),
            depends = depends?.entrySet()?.map { it.key }.orEmpty(),
            loaderPredicate = depends?.get("fabricloader")
        )
    }

    private fun quiltInfo(json: String): ModInfo? {
        val loader = JsonParser.parseString(json).asJsonObject.getAsJsonObject("quilt_loader") ?: return null
        val id = loader.get("id")?.asString ?: return null
        return ModInfo(id, emptyList(), emptyList(), emptyList(), null)
    }

    private fun tomlInfo(toml: String): ModInfo? {
        var section = ""
        var id: String? = null
        var dependencyId = ""
        val provides = ArrayList<String>()
        val breaks = ArrayList<String>()
        val value = Regex("""^\s*(\w+)\s*=\s*["']([^"']*)["']""")
        for (line in toml.lineSequence()) {
            val trimmed = line.trim()
            if (trimmed.startsWith("[")) {
                section = trimmed
                dependencyId = ""
                continue
            }
            val match = value.find(line) ?: continue
            val (key, text) = match.destructured
            if (section == "[[mods]]" && key == "modId") {
                if (id == null) id = text else provides.add(text)
            } else if (section.startsWith("[[dependencies")) {
                if (key == "modId") dependencyId = text
                if (key == "type" && text == "incompatible" && dependencyId.isNotEmpty()) breaks.add(dependencyId)
            }
        }
        return id?.let { ModInfo(it, provides, breaks, emptyList(), null) }
    }

    private fun strings(element: JsonElement?): List<String> =
        (element as? JsonArray)?.map { it.asString }.orEmpty()

    /** Hanya memeriksa syarat ">=x" untuk versi Fabric Loader; syarat lain dianggap terpenuhi. */
    private fun loaderSatisfies(predicate: JsonElement?, loader: String, version: String): Boolean {
        if (predicate == null || loader != "fabric" || version.isBlank()) return true
        val options = if (predicate is JsonArray) strings(predicate) else listOf(predicate.asString)
        return options.isEmpty() || options.any { option ->
            option.split(' ').filter { it.startsWith(">=") }
                .all { compareVersions(version, it.removePrefix(">=")) >= 0 }
        }
    }

    private fun compareVersions(a: String, b: String): Int {
        fun parts(v: String) = v.substringBefore('+').substringBefore('-').split('.')
            .map { part -> part.takeWhile { it.isDigit() }.toIntOrNull() ?: 0 }
        val left = parts(a)
        val right = parts(b)
        for (i in 0 until maxOf(left.size, right.size)) {
            val diff = left.getOrElse(i) { 0 } - right.getOrElse(i) { 0 }
            if (diff != 0) return diff
        }
        return 0
    }

    /** Sodium butuh OpenGL 3.3: hanya dipasang untuk renderer yang menyediakannya. */
    private fun rendererRunsSodium(rendererId: String): Boolean {
        val id = rendererId.lowercase()
        return id.contains("mobileglue") || id.contains("ltw") || id.contains("zink")
    }

    private fun isModpack(gameDir: File): Boolean =
        File(gameDir, "modpacks/.metadata").list()?.any { it.endsWith(".json") } == true

    private fun readState(file: File): State {
        val state = State()
        if (!file.isFile) return state
        try {
            val root = JsonParser.parseString(file.readText()).asJsonObject
            state.key = root.get("key")?.asString.orEmpty()
            (root.get("files") as? JsonArray)?.forEach { element ->
                val item = element.asJsonObject
                val name = File(item.get("name").asString).name
                state.files.add(PackFile(name, item.get("modId").asString))
            }
            state.optedOut.addAll(strings(root.get("optedOut")))
            (root.get("unavailable") as? JsonObject)?.entrySet()?.forEach { state.unavailable[it.key] = it.value.asLong }
            state.pendingLaunches = root.get("pendingLaunches")?.asInt ?: 0
            state.signature = root.get("signature")?.asString.orEmpty()
            state.blockedSignature = root.get("blockedSignature")?.asString.orEmpty()
        } catch (_: Exception) {
            return State()
        }
        return state
    }

    // Ditulis manual (bukan lewat refleksi Gson) supaya nama kolomnya tidak berubah oleh R8 antar versi aplikasi.
    private fun writeState(file: File, state: State) {
        val root = JsonObject()
        root.addProperty("key", state.key)
        val files = JsonArray()
        for (entry in state.files) {
            val item = JsonObject()
            item.addProperty("name", entry.name)
            item.addProperty("modId", entry.modId)
            files.add(item)
        }
        root.add("files", files)
        val optedOut = JsonArray()
        state.optedOut.forEach { optedOut.add(it) }
        root.add("optedOut", optedOut)
        val unavailable = JsonObject()
        state.unavailable.forEach { (slug, time) -> unavailable.addProperty(slug, time) }
        root.add("unavailable", unavailable)
        root.addProperty("pendingLaunches", state.pendingLaunches)
        root.addProperty("signature", state.signature)
        root.addProperty("blockedSignature", state.blockedSignature)
        file.writeText(root.toString())
    }
}
