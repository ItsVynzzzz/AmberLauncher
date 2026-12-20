package com.israadev.nuxlauncher.core.horizon

import com.israadev.nuxlauncher.core.models.InstalledModItem
import java.io.File
import java.io.IOException
import java.util.zip.ZipFile

/**
 * Mod `.smod` (Sunrise) untuk mesin Rust (Starling 0.9 ke atas). Aturannya mengikuti mesin
 * (`ha_launcher/browser/java.rs`): berkas ada di `sunrise-mods/<id>.smod` (atau folder `sunrise-mods/<id>/` untuk mod
 * Java yang dikonversi mesin) di folder game, dan hidup-matinya satu baris `mod.<id>:true` di `sunrise-mods.txt`.
 * Manifest `sunrise-mod.toml` di dasar arsip memuat `id`, `name`, `version`, dan `description`.
 *
 * Amber hanya menaruh berkasnya dan mengatur saklar; pemeriksaan penuh (kemampuan, versi API, kode native) dilakukan
 * mesin saat game dibuka.
 */
object SunriseMods {

    const val FOLDER = "sunrise-mods"
    const val LIST_FILE = "sunrise-mods.txt"
    const val EXTENSION = ".smod"
    private const val MANIFEST = "sunrise-mod.toml"
    private const val MAX_FILE_BYTES = 128L shl 20
    private const val MAX_MANIFEST_BYTES = 1L shl 20
    private val ID = Regex("[a-z0-9_.-]{1,64}")

    const val MSG_BAD = "Ini bukan mod .smod yang sah: sunrise-mod.toml tidak ada di dasar arsip atau tidak punya id."
    const val MSG_TOO_BIG = "Berkas mod lebih dari 128 MB."
    const val MSG_OLD_FORMAT =
        "Format .hmod dan .hnmod tidak jalan di mesin Rust yang sekarang (Starling 0.9, Sunrise). Pakai mod .smod."

    class Manifest(val id: String, val name: String, val version: String, val description: String)

    /** Isi `sunrise-mod.toml` bagian atas (sebelum tabel pertama): hanya `kunci = "nilai"` satu baris yang dibaca. */
    internal fun parseManifest(text: String): Manifest? {
        val values = HashMap<String, String>()
        for (raw in text.lineSequence()) {
            val line = raw.trim()
            if (line.startsWith("[")) break
            if (line.isEmpty() || line.startsWith("#")) continue
            val eq = line.indexOf('=')
            if (eq <= 0) continue
            val key = line.substring(0, eq).trim()
            var value = line.substring(eq + 1).trim()
            if (value.length >= 2 && value.startsWith("\"") && value.endsWith("\"")) {
                value = value.substring(1, value.length - 1).replace("\\\"", "\"").replace("\\\\", "\\")
            } else if (value.startsWith("\"")) {
                continue
            }
            values[key] = value
        }
        val id = values["id"] ?: return null
        if (!ID.matches(id)) return null
        return Manifest(id, values["name"]?.ifBlank { null } ?: id, values["version"].orEmpty(), values["description"].orEmpty())
    }

    private fun readManifest(file: File): Manifest? = try {
        if (file.isDirectory) {
            val m = File(file, MANIFEST)
            if (m.isFile && m.length() <= MAX_MANIFEST_BYTES) parseManifest(m.readText()) else null
        } else {
            ZipFile(file).use { zip ->
                val entry = zip.getEntry(MANIFEST)
                if (entry == null || entry.isDirectory || entry.size > MAX_MANIFEST_BYTES) null
                else parseManifest(zip.getInputStream(entry).use { it.readBytes().toString(Charsets.UTF_8) })
            }
        }
    } catch (_: Exception) {
        null
    }

    private fun modsDir(game: File) = File(game, FOLDER)

    private fun enabledIds(game: File): Set<String> {
        val text = try {
            File(game, LIST_FILE).readText()
        } catch (_: Exception) {
            return emptySet()
        }
        val ids = HashSet<String>()
        for (line in text.lineSequence()) {
            val colon = line.indexOf(':')
            if (colon <= 0) continue
            val key = line.substring(0, colon).trim()
            if (key.startsWith("mod.") && line.substring(colon + 1).trim() == "true") ids.add(key.removePrefix("mod."))
        }
        return ids
    }

    /** Menyalakan atau mematikan [id] di sunrise-mods.txt dengan mempertahankan baris lain (seperti `set_enabled` mesin). */
    fun writeEnabled(game: File, id: String, on: Boolean) {
        val file = File(game, LIST_FILE)
        val key = "mod.$id"
        val lines = (if (file.isFile) file.readText().lines() else emptyList())
            .filter { it.isNotEmpty() && it.substringBefore(':').trim() != key }
            .toMutableList()
        if (on) lines.add("$key:true")
        val text = if (lines.isEmpty()) "" else lines.joinToString("\n") + "\n"
        val temp = File(game, "$LIST_FILE.amber-tmp")
        try {
            game.mkdirs()
            temp.writeText(text)
            if (!temp.renameTo(file)) {
                file.writeText(text)
            }
        } catch (e: Exception) {
            throw IOException(HorizonMods.MSG_LIST)
        } finally {
            temp.delete()
        }
    }

    fun installed(game: File): List<InstalledModItem> {
        val on = enabledIds(game)
        val items = ArrayList<InstalledModItem>()
        for (file in modsDir(game).listFiles().orEmpty()) {
            val name = file.name
            if (name.startsWith(".")) continue
            if (file.isFile && !name.endsWith(EXTENSION)) continue
            if (file.isDirectory && !File(file, MANIFEST).isFile) continue
            val manifest = readManifest(file)
            val id = manifest?.id ?: name.removeSuffix(EXTENSION)
            items.add(
                InstalledModItem(
                    id = name,
                    filename = name,
                    originalFilename = name,
                    name = manifest?.name ?: id,
                    description = manifest?.description.orEmpty(),
                    version = manifest?.version?.ifBlank { null } ?: "Lokal",
                    category = "Mod",
                    isEnabled = id in on,
                    sizeBytes = if (file.isFile) file.length() else 0L,
                    itemType = HorizonMods.TYPE,
                    filePath = file.absolutePath
                )
            )
        }
        return items.sortedBy { it.name.lowercase() }
    }

    /** Memasang [staged] (berkas `.smod`) dan menyalakannya. Mengembalikan nama berkas yang terpasang. */
    fun install(staged: File, game: File): Result<String> = try {
        if (staged.length() > MAX_FILE_BYTES) throw IOException(MSG_TOO_BIG)
        val manifest = readManifest(staged) ?: throw IOException(MSG_BAD)
        val dir = modsDir(game)
        if (!dir.isDirectory && !dir.mkdirs()) throw IOException(HorizonContent.MSG_SAVE)
        val dest = File(dir, manifest.id + EXTENSION)
        File(dir, manifest.id).takeIf { it.isDirectory }?.deleteRecursively()
        HorizonContent.moveInto(staged, dest)
        try {
            writeEnabled(game, manifest.id, true)
        } catch (_: Exception) {
            // Terpasang tetapi belum hidup; pengguna bisa menyalakannya dari daftar.
        }
        Result.success(dest.name)
    } catch (e: Exception) {
        Result.failure(e)
    }

    private fun idOf(game: File, fileName: String): String? {
        if (!HorizonContent.plainName(fileName)) return null
        val file = File(modsDir(game), fileName)
        if (!file.exists()) return null
        return readManifest(file)?.id ?: fileName.removeSuffix(EXTENSION)
    }

    fun setEnabled(game: File, fileName: String, on: Boolean) {
        val id = idOf(game, fileName) ?: throw IOException(HorizonMods.MSG_NOT_FOUND)
        writeEnabled(game, id, on)
    }

    fun delete(game: File, fileName: String): Boolean {
        val id = idOf(game, fileName) ?: return false
        val file = File(modsDir(game), fileName)
        val removed = if (file.isDirectory) file.deleteRecursively() else file.delete()
        if (removed) {
            try {
                writeEnabled(game, id, false)
            } catch (_: IOException) {
            }
        }
        return removed
    }
}
