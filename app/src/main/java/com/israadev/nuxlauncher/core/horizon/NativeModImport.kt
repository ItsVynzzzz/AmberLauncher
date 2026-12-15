package com.israadev.nuxlauncher.core.horizon

import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.security.MessageDigest
import java.util.zip.GZIPInputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/**
 * Impor mod Rust dari lebih banyak bentuk daripada satu berkas `.hnmod`. Semua bentuk diubah menjadi berkas `.hnmod` baku
 * (zip berisi `horizon-native.json` dan `mixins/<id>/...`), lalu dipasang oleh [HorizonMods.install] yang memeriksanya sekali
 * lagi seperti mesin. Kode mod tidak pernah dijalankan di sini.
 *
 * Bentuk yang dikenali:
 * - `.hnmod`, atau `.hmod` / `.zip` yang membawa `horizon-native.json` di dasar arsip (mesin juga memperlakukannya begitu).
 * - Arsip `.zip`, `.tar.gz`, `.tgz` atau `.tar` yang berisi satu atau banyak mod: berkas `.hnmod` / `.hmod` berkode di dalamnya,
 *   folder `.hnmod` yang belum dibungkus (`horizon-native.json` + `mixins/<id>/`), atau folder sumber (`horizon-mixin.toml`).
 *   Folder sumber dibungkus seperti `github_mods::pack` milik launcher desktop: manifest dibuat dari `horizon-mixin.toml`
 *   (`[mod] id`, `[mod] version`, `[compatibility] horizon_revision`), hanya berkas yang boleh ada di bundel
 *   ([allowed]) yang ikut.
 * - Link GitHub (repo, rilis, cabang, atau commit): `.hnmod` dari rilis bila ada, kalau tidak arsip sumbernya.
 * - `.smod` (format Sunrise) ditolak dengan penjelasan: mesin yang sekarang tidak punya pemuatnya.
 *
 * Tanpa Android: hanya berkas, zip, tar, dan HTTP biasa, jadi mudah diuji.
 */
internal object NativeModImport {
    const val GAME = "26.3"

    /** Commit horizon-mixins bawaan launcher desktop (`native_mods::MIXINS_REV`) untuk mod sumber yang tidak menyebutnya. */
    const val MIXINS_REV = "ddd9700b21997c95d95ac6ee5ecafe3830cf622a"

    const val MAX_ARCHIVE_BYTES = 256L shl 20
    const val MAX_BUNDLE_BYTES = 64L shl 20
    private const val MAX_WALK_BYTES = 1L shl 30
    private const val MAX_NAMES = 50_000
    private const val MAX_MODS = 32
    private const val MAX_SMALL_BYTES = 256 * 1024
    private const val MAX_SMALL_FILES = 200
    private const val MAX_BUNDLE_FILES = 512
    private const val MAX_PATH_BYTES = 1024
    private const val DEPTH = 6

    private const val NATIVE_MANIFEST = "horizon-native.json"
    private const val MIXIN_MANIFEST = "horizon-mixin.toml"
    private const val CONTENT_MANIFEST = "horizon-mod.toml"
    private const val SUNRISE_MANIFEST = "sunrise-mod.toml"

    // Teks yang sama dengan yang sudah diterjemahkan di HorizonContent / HorizonMods (assets/lang/*/horizon.tsv).
    const val MSG_BROKEN = "Arsip rusak atau tidak bisa dibaca."
    const val MSG_TOO_MANY = "Arsip berisi terlalu banyak berkas."
    const val MSG_UNSAFE = "Arsip berisi path berbahaya atau ganda, jadi tidak dipasang."
    const val MSG_EXPANDED = "Isi mod terlalu besar setelah dibuka (lebih dari 64 MB)."
    const val MSG_SAVE = "Gagal menyimpan berkas ke folder mesin Rust."

    // Teks baru (assets/lang/*/rust-impor.tsv).
    const val MSG_SMOD =
        "Ini mod format .smod (Sunrise, Starling 0.9 ke atas). Mesin Rust yang sekarang belum bisa menjalankannya; " +
            "format ini baru didukung setelah mesin pindah ke Sunrise."
    const val MSG_NOTHING =
        "Tidak ada mod Rust yang bisa dipasang di dalam berkas ini (dicari: .hnmod, .hmod berkode, atau folder dengan horizon-mixin.toml)."
    const val MSG_MANY_MODS = "Berkas ini berisi lebih dari 32 mod."
    const val MSG_DUPLICATE = "Berkas ini berisi dua mod dengan id yang sama."
    const val MSG_LINK = "Mod berisi tautan simbolik (symlink), jadi tidak dipasang."
    const val MSG_MIXIN =
        "horizon-mixin.toml tidak lengkap: butuh [mod] id (huruf kecil, angka, garis bawah) dan [mod] version."
    const val MSG_REVISION =
        "Mod ini belum mencantumkan commit Horizon tempatnya dibuat. Tambahkan horizon_revision (40 digit heksa) " +
            "di bagian [compatibility] pada horizon-mixin.toml."
    const val MSG_MISMATCH = "Manifest mod dan horizon-mixin.toml tidak cocok (id, versi, atau commit Horizon berbeda)."
    const val MSG_ARCHIVE_BIG = "Berkas lebih dari 256 MB, terlalu besar untuk diimpor."
    const val MSG_WALK_BIG = "Isi arsip terlalu besar setelah dibuka (lebih dari 1 GB)."
    const val MSG_GITHUB_LINK =
        "Ini bukan link GitHub yang dikenali. Pakai https://github.com/pemilik/repo, atau akhiri dengan " +
            "/releases/tag/<tag>, /tree/<cabang>, atau /commit/<sha>."
    const val MSG_NET = "Gagal menghubungi GitHub. Periksa koneksi internet lalu coba lagi."
    const val MSG_NOT_FOUND = "Repo, rilis, atau commit itu tidak ditemukan di GitHub (repo privat tidak didukung)."
    const val MSG_RATE = "GitHub membatasi permintaan untuk sementara. Coba lagi beberapa menit lagi."
    const val MSG_DIGEST = "Unduhan tidak cocok dengan sidik jari yang dilaporkan GitHub, jadi tidak dipasang."
    const val MSG_ASSET_BIG = "Berkas di GitHub lebih besar dari batas (64 MB untuk mod, 256 MB untuk arsip sumber)."

    private val OURS = setOf(
        MSG_BROKEN, MSG_TOO_MANY, MSG_UNSAFE, MSG_EXPANDED, MSG_SAVE, MSG_SMOD, MSG_NOTHING, MSG_MANY_MODS, MSG_DUPLICATE,
        MSG_LINK, MSG_MIXIN, MSG_REVISION, MSG_MISMATCH, MSG_ARCHIVE_BIG, MSG_WALK_BIG, MSG_GITHUB_LINK, MSG_NET,
        MSG_NOT_FOUND, MSG_RATE, MSG_DIGEST, MSG_ASSET_BIG
    )

    /** Satu berkas siap dipasang: [name] adalah nama yang dilihat [HorizonMods.install] (`<id>.hnmod`, atau `.hmod` untuk mod konten). */
    class Item(val file: File, val name: String)

    // ------------------------------------------------------------------------------------------
    // Aturan bundel (sama dengan crates/horizon-mods/src/index/native.rs)
    // ------------------------------------------------------------------------------------------

    private fun validId(id: String): Boolean =
        id.length in 1..64 && id.all { it in 'a'..'z' || it in '0'..'9' || it == '_' }

    private fun revision(value: String?): Boolean =
        value != null && value.length == 40 && value.all { it in '0'..'9' || it in 'a'..'f' }

    /** Berkas folder mod yang ikut dibungkus: yang [allowed], kecuali isi `target/` (hasil build cargo di dasar folder). */
    internal fun wanted(rest: String): Boolean = !rest.startsWith("target/") && allowed(rest)

    /** Berkas di `mixins/<id>/` yang boleh ada di bundel: sumber Rust, TOML, berkas data, dan teks bawaan crate. */
    internal fun allowed(rest: String): Boolean {
        if (rest.endsWith(".rs") || rest.endsWith(".toml")) return true
        val parts = rest.split('/')
        val inData = parts.size >= 2 && (parts[0] == "data" || (parts.size >= 3 && parts[1] == "data"))
        val last = parts.last()
        val text = parts.size <= 2 &&
            (listOf("README", "LICENSE", "LICENCE", "COPYING", "NOTICE").any { last.startsWith(it) } || last == ".gitignore")
        return inData || text
    }

    internal class Mixin(val id: String?, val version: String?, val horizon: String?)

    /**
     * Membaca `[mod] id`, `[mod] version` dan `[compatibility] horizon_revision` dari horizon-mixin.toml. Bagian lain
     * (injection, api, dependencies, dst.) dilewati tanpa diperiksa: mesin yang memeriksanya saat membangun.
     */
    internal fun readMixin(text: String): Mixin {
        var section = ""
        var id: String? = null
        var version: String? = null
        var horizon: String? = null
        for (raw in text.removePrefix("﻿").lineSequence()) {
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("#")) continue
            if (line.startsWith("[")) {
                val end = line.indexOf(']')
                if (end > 0) section = line.substring(1, end).trim('[', ']', ' ', '"', '\'')
                continue
            }
            if (section != "mod" && section != "compatibility") continue
            val eq = line.indexOf('=')
            if (eq <= 0) continue
            val key = line.substring(0, eq).trim().trim('"', '\'')
            val value = tomlString(line.substring(eq + 1).trim()) ?: continue
            when {
                section == "mod" && key == "id" && id == null -> id = value
                section == "mod" && key == "version" && version == null -> version = value
                section == "compatibility" && key == "horizon_revision" && horizon == null -> horizon = value
            }
        }
        return Mixin(id, version, horizon)
    }

    /** Teks TOML satu baris di awal [s] (tanda kutip ganda dengan escape, atau tanda kutip tunggal), atau null. */
    private fun tomlString(s: String): String? {
        if (s.isEmpty() || s.startsWith("\"\"\"") || s.startsWith("'''")) return null
        val quote = s[0]
        if (quote != '"' && quote != '\'') return null
        val sb = StringBuilder()
        var i = 1
        while (i < s.length) {
            val c = s[i++]
            if (c == quote) return sb.toString()
            if (c == '\\' && quote == '"') {
                if (i >= s.length) return null
                when (val e = s[i++]) {
                    'b' -> sb.append('\b')
                    't' -> sb.append('\t')
                    'n' -> sb.append('\n')
                    'r' -> sb.append('\r')
                    'f' -> sb.append('\u000c')
                    '"' -> sb.append('"')
                    '\\' -> sb.append('\\')
                    'u', 'U' -> {
                        val len = if (e == 'u') 4 else 8
                        if (i + len > s.length) return null
                        val code = s.substring(i, i + len).toIntOrNull(16) ?: return null
                        if (!Character.isValidCodePoint(code) || code in 0xD800..0xDFFF) return null
                        sb.appendCodePoint(code)
                        i += len
                    }
                    else -> return null
                }
            } else {
                sb.append(c)
            }
        }
        return null
    }

    // ------------------------------------------------------------------------------------------
    // Sumber arsip: zip (akses acak) atau tar / tar.gz (aliran)
    // ------------------------------------------------------------------------------------------

    private enum class Kind { ZIP, GZIP, TAR, OTHER }

    private fun sniff(file: File): Kind {
        val head = ByteArray(512)
        val read = FileInputStream(file).use { readUpTo(it, head) }
        if (read >= 4 && head[0] == 'P'.code.toByte() && head[1] == 'K'.code.toByte() &&
            ((head[2].toInt() == 3 && head[3].toInt() == 4) || (head[2].toInt() == 5 && head[3].toInt() == 6))
        ) {
            return Kind.ZIP
        }
        if (read >= 2 && head[0] == 0x1f.toByte() && head[1] == 0x8b.toByte()) return Kind.GZIP
        if (read >= 512 && String(head, 257, 5, Charsets.ISO_8859_1) == "ustar") return Kind.TAR
        return Kind.OTHER
    }

    private fun readUpTo(input: InputStream, buffer: ByteArray): Int {
        var total = 0
        while (total < buffer.size) {
            val n = input.read(buffer, total, buffer.size - total)
            if (n < 0) break
            total += n
        }
        return total
    }

    /** Satu entri berkas (bukan folder) saat arsip dibaca: [link] untuk tautan simbolik atau keras. */
    private class Entry(val name: String, val size: Long, val link: Boolean, val open: () -> InputStream)

    private interface Source {
        /** Membaca arsip dari awal. [visit] boleh memanggil `entry.open()` paling banyak sekali, di dalam panggilannya. */
        fun walk(visit: (Entry) -> Unit)
        fun close() {}
    }

    private class ZipSource(file: File) : Source {
        private val zip = ZipFile(file)
        override fun walk(visit: (Entry) -> Unit) {
            val entries = zip.entries()
            var count = 0
            while (entries.hasMoreElements()) {
                val entry: ZipEntry = entries.nextElement()
                if (++count > MAX_NAMES) throw IOException(MSG_TOO_MANY)
                if (entry.isDirectory) continue
                visit(Entry(entry.name, entry.size, false) { zip.getInputStream(entry) })
            }
        }

        override fun close() = zip.close()
    }

    private class TarSource(private val file: File, private val gzip: Boolean) : Source {
        override fun walk(visit: (Entry) -> Unit) {
            val raw: InputStream = BufferedInputStream(FileInputStream(file), 64 * 1024)
            val input = if (gzip) GZIPInputStream(raw, 64 * 1024) else raw
            input.use { walkTar(it, visit) }
        }
    }

    private fun skipFully(input: InputStream, count: Long) {
        var left = count
        while (left > 0) {
            val n = input.skip(left)
            if (n > 0) {
                left -= n
            } else {
                if (input.read() < 0) throw IOException(MSG_BROKEN)
                left--
            }
        }
    }

    private fun cstring(buffer: ByteArray, from: Int, length: Int): String {
        var end = from
        while (end < from + length && buffer[end].toInt() != 0) end++
        return String(buffer, from, end - from, Charsets.UTF_8)
    }

    /** Angka di header tar: oktal (dengan spasi / NUL di ujung) atau, bila bit tertinggi menyala, base-256. */
    private fun tarNumber(buffer: ByteArray, from: Int, length: Int): Long {
        if (buffer[from].toInt() and 0x80 != 0) {
            var value = (buffer[from].toInt() and 0x7f).toLong()
            for (i in 1 until length) {
                value = (value shl 8) or (buffer[from + i].toLong() and 0xff)
                if (value < 0 || value > (1L shl 50)) throw IOException(MSG_BROKEN)
            }
            return value
        }
        val text = cstring(buffer, from, length).trim()
        if (text.isEmpty()) return 0
        return text.toLongOrNull(8) ?: throw IOException(MSG_BROKEN)
    }

    private fun readSmall(input: InputStream, size: Long): ByteArray {
        if (size < 0 || size > 1 shl 20) throw IOException(MSG_BROKEN)
        val bytes = ByteArray(size.toInt())
        if (readUpTo(input, bytes) != bytes.size) throw IOException(MSG_BROKEN)
        return bytes
    }

    /** Aliran tar: ustar, PAX (`x` / `g`: path, size) dan nama panjang GNU (`L`). Total byte yang dilalui dibatasi. */
    private fun walkTar(input: InputStream, visit: (Entry) -> Unit) {
        val header = ByteArray(512)
        var longName: String? = null
        var paxPath: String? = null
        var paxSize = -1L
        var walked = 0L
        var names = 0
        while (true) {
            val got = readUpTo(input, header)
            if (got == 0) break
            if (got != header.size) throw IOException(MSG_BROKEN)
            if (header.all { it.toInt() == 0 }) break

            var sum = 0L
            for (i in header.indices) sum += if (i in 148 until 156) 32 else (header[i].toLong() and 0xff)
            if (tarNumber(header, 148, 8) != sum) throw IOException(MSG_BROKEN)

            var size = tarNumber(header, 124, 12)
            val type = if (header[156].toInt() == 0) '0' else header[156].toInt().toChar()
            var name = cstring(header, 0, 100)
            if (String(header, 257, 5, Charsets.ISO_8859_1) == "ustar") {
                val prefix = cstring(header, 345, 155)
                if (prefix.isNotEmpty()) name = "$prefix/$name"
            }
            val padding = (512 - size % 512) % 512
            walked += 512 + size + padding
            if (walked > MAX_WALK_BYTES) throw IOException(MSG_WALK_BIG)

            when (type) {
                'L' -> {
                    longName = cstring(readSmall(input, size), 0, size.toInt())
                    skipFully(input, padding)
                }
                'x' -> {
                    val data = readSmall(input, size)
                    skipFully(input, padding)
                    var at = 0
                    while (at < data.size) {
                        // Tiap catatan: "<panjang> <kunci>=<isi>\n"; panjang menghitung seluruh catatan itu sendiri (dalam byte).
                        var space = at
                        while (space < data.size && data[space] != ' '.code.toByte()) space++
                        val length = String(data, at, space - at, Charsets.ISO_8859_1).toIntOrNull() ?: throw IOException(MSG_BROKEN)
                        if (length <= space - at + 1 || at + length > data.size) throw IOException(MSG_BROKEN)
                        val record = String(data, space + 1, at + length - space - 2, Charsets.UTF_8)
                        val eq = record.indexOf('=')
                        if (eq > 0) {
                            val key = record.substring(0, eq)
                            val value = record.substring(eq + 1)
                            if (key == "path") paxPath = value
                            if (key == "size") paxSize = value.toLongOrNull() ?: throw IOException(MSG_BROKEN)
                        }
                        at += length
                    }
                }
                'g', 'K' -> {
                    skipFully(input, size + padding)
                }
                else -> {
                    val finalName = paxPath ?: longName ?: name
                    if (paxSize >= 0) {
                        walked += paxSize - size
                        size = paxSize
                        if (walked > MAX_WALK_BYTES) throw IOException(MSG_WALK_BIG)
                    }
                    longName = null
                    paxPath = null
                    paxSize = -1L
                    val padded = (512 - size % 512) % 512
                    when (type) {
                        '0', '7' -> {
                            if (++names > MAX_NAMES) throw IOException(MSG_TOO_MANY)
                            var used = 0L
                            val stream = object : InputStream() {
                                override fun read(): Int {
                                    if (used >= size) return -1
                                    val b = input.read()
                                    if (b < 0) throw IOException(MSG_BROKEN)
                                    used++
                                    return b
                                }

                                override fun read(b: ByteArray, off: Int, len: Int): Int {
                                    if (used >= size) return -1
                                    val n = input.read(b, off, minOf(len.toLong(), size - used).toInt())
                                    if (n < 0) throw IOException(MSG_BROKEN)
                                    used += n
                                    return n
                                }
                            }
                            visit(Entry(finalName, size, false) { stream })
                            skipFully(input, size - used + padded)
                        }
                        '1', '2' -> {
                            visit(Entry(finalName, 0, true) { throw IOException(MSG_LINK) })
                            skipFully(input, size + padded)
                        }
                        else -> skipFully(input, size + padded)
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------------------------------
    // Nama entri
    // ------------------------------------------------------------------------------------------

    /** Nama entri yang sudah rapi (tanpa "./" di depan), atau null bila berbahaya (".." , path mutlak, karakter terlarang). */
    private fun cleanName(raw: String): String? {
        var n = raw
        while (n.startsWith("./")) n = n.substring(2)
        if (n.isEmpty() || n.toByteArray(Charsets.UTF_8).size > MAX_PATH_BYTES) return null
        if (n.startsWith("/") || n.any { it.isISOControl() || it == '\\' || it == ':' }) return null
        if (n.split('/').any { it.isEmpty() || it == "." || it == ".." }) return null
        return n
    }

    private fun baseOf(name: String): String = name.substringAfterLast('/')
    private fun dirOf(name: String): String = name.substringBeforeLast('/', "")
    private fun join(dir: String, name: String): String = if (dir.isEmpty()) name else "$dir/$name"

    private fun copyBounded(input: InputStream, output: OutputStream, max: Long, message: String): Long {
        val buffer = ByteArray(32 * 1024)
        var total = 0L
        while (true) {
            val n = input.read(buffer)
            if (n < 0) return total
            total += n
            if (total > max) throw IOException(message)
            output.write(buffer, 0, n)
        }
    }

    private fun readBounded(input: InputStream, max: Int): ByteArray? {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        var total = 0
        while (true) {
            val n = input.read(buffer)
            if (n < 0) return out.toByteArray()
            total += n
            if (total > max) return null
            out.write(buffer, 0, n)
        }
    }

    // ------------------------------------------------------------------------------------------
    // Memeriksa arsip dan menyiapkan berkas yang siap dipasang
    // ------------------------------------------------------------------------------------------

    /** Satu mod yang akan dibungkus: dari folder sumber atau folder `.hnmod` yang belum dibungkus. */
    private class Pack(
        val id: String,
        val version: String,
        val horizon: String,
        val mixins: String,
        val hooks: Long?,
        /** Awalan nama entri yang berisi `mixins/<id>/` isinya (semua berkas di bawahnya diperiksa dengan [allowed]). */
        val prefix: String,
        /** Awalan folder mod di arsip, untuk memeriksa entri berbahaya / tautan di dalamnya. */
        val root: String
    )

    /**
     * Mengubah [staged] (berkas yang dipilih, sudah ada di penyimpanan sementara) menjadi berkas siap pasang di folder [work].
     * Mengembalikan null bila berkas itu bentuk lama yang sudah ditangani pemasang biasa (`.hnmod`, `.hmod` konten, atau
     * bukan arsip sama sekali): pemasang biasa akan memeriksanya dan memberi pesan yang tepat.
     */
    fun prepare(staged: File, name: String, work: File): List<Item>? {
        try {
            return run(staged, name, work)
        } catch (e: IOException) {
            throw if (e.message in OURS) e else IOException(MSG_BROKEN)
        } catch (_: Exception) {
            throw IOException(MSG_BROKEN)
        }
    }

    private fun run(staged: File, name: String, work: File): List<Item>? {
        val lower = name.lowercase()
        if (lower.endsWith(".smod")) throw IOException(MSG_SMOD)
        if (staged.length() > MAX_ARCHIVE_BYTES) throw IOException(MSG_ARCHIVE_BIG)
        val kind = sniff(staged)
        if (kind == Kind.OTHER) return null
        val source: Source = if (kind == Kind.ZIP) ZipSource(staged) else TarSource(staged, kind == Kind.GZIP)
        try {
            return scan(source, kind == Kind.ZIP, staged, name, work)
        } finally {
            source.close()
        }
    }

    private fun stem(name: String): String {
        val lower = name.lowercase()
        for (ext in listOf(".tar.gz", ".tgz", ".tar", ".hnmod", ".hmod", ".zip")) {
            if (lower.endsWith(ext)) return name.substring(0, name.length - ext.length)
        }
        return name
    }

    private fun scan(source: Source, isZip: Boolean, staged: File, name: String, work: File): List<Item>? {
        val lower = name.lowercase()

        // Lintasan 1: semua nama, ukuran, tautan, dan isi manifest kecil.
        val sizes = HashMap<String, Long>()
        val bad = ArrayList<String>()
        val links = ArrayList<String>()
        val small = HashMap<String, ByteArray>()
        var smallCount = 0
        source.walk { entry ->
            val clean = cleanName(entry.name)
            if (clean == null) {
                bad.add(entry.name.removePrefix("./"))
                return@walk
            }
            if (entry.link) {
                links.add(clean)
                return@walk
            }
            if (sizes.put(clean, entry.size) != null) {
                bad.add(clean)
                return@walk
            }
            val base = baseOf(clean)
            if ((base == MIXIN_MANIFEST || base == NATIVE_MANIFEST) && smallCount < MAX_SMALL_FILES) {
                smallCount++
                val bytes = entry.open().use { readBounded(it, MAX_SMALL_BYTES) }
                if (bytes != null) small[clean] = bytes
            }
        }

        if (SUNRISE_MANIFEST in sizes) throw IOException(MSG_SMOD)

        if (isZip) {
            // Berkas yang sudah satu mod utuh: dasar arsipnya langsung berisi manifest.
            if (NATIVE_MANIFEST in sizes) {
                return if (lower.endsWith(".hnmod")) null else listOf(Item(staged, stem(name) + ".hnmod"))
            }
            if (CONTENT_MANIFEST in sizes && MIXIN_MANIFEST !in sizes) {
                return if (lower.endsWith(".hmod")) null else listOf(Item(staged, stem(name) + ".hmod"))
            }
        }

        // Cari folder mod (dibangun dari nama): berhenti di folder pertama yang berisi manifest, seperti `find_mods`.
        val children = HashMap<String, java.util.TreeSet<String>>()
        for (path in sizes.keys) {
            val parts = path.split('/')
            var dir = ""
            for (i in 0 until parts.size - 1) {
                children.getOrPut(dir) { java.util.TreeSet() }.add(parts[i])
                dir = join(dir, parts[i])
            }
        }
        val packs = ArrayList<Pack>()
        fun visit(dir: String, depth: Int) {
            val nativeJson = join(dir, NATIVE_MANIFEST)
            if (nativeJson in sizes) {
                packs.add(unpacked(dir, small[nativeJson], small))
                return
            }
            if (join(dir, MIXIN_MANIFEST) in sizes) {
                packs.add(fromSource(dir, small[join(dir, MIXIN_MANIFEST)]))
                return
            }
            if (depth == 0) return
            for (child in children[dir].orEmpty()) {
                if (child.startsWith(".") || child == "target" || child == "node_modules") continue
                visit(join(dir, child), depth - 1)
            }
        }
        visit("", DEPTH)
        if (packs.size > MAX_MODS) throw IOException(MSG_MANY_MODS)
        if (packs.map { it.id }.toSet().size != packs.size) throw IOException(MSG_DUPLICATE)

        // Berkas yang berbahaya atau ganda tidak boleh berada di dalam folder mod; tautan juga tidak.
        for (pack in packs) {
            val inside = pack.root
            fun under(path: String) = inside.isEmpty() || path.startsWith("$inside/")
            if (bad.any { under(it) }) throw IOException(MSG_UNSAFE)
            if (links.any { under(it) }) throw IOException(MSG_LINK)
            val files = sizes.entries.filter { (path, _) ->
                under(path) && path.startsWith(pack.prefix) && wanted(path.removePrefix(pack.prefix))
            }
            if (files.size + 1 > MAX_BUNDLE_FILES) throw IOException(MSG_TOO_MANY)
            if (files.sumOf { maxOf(it.value, 0L) } > MAX_BUNDLE_BYTES) throw IOException(MSG_EXPANDED)
        }

        // Berkas .hnmod / .hmod di luar folder mod (di dalam arsip): kandidat bundel jadi.
        fun insideAny(path: String) = packs.any { it.root.isEmpty() || path.startsWith(it.root + "/") }
        val nested = sizes.keys.filter { path ->
            val l = path.lowercase()
            (l.endsWith(".hnmod") || l.endsWith(".hmod")) && !insideAny(path) &&
                path.split('/').size <= DEPTH + 1 &&
                path.split('/').dropLast(1).none { it.startsWith(".") || it == "target" || it == "node_modules" }
        }.sorted()
        if (nested.size + packs.size > MAX_MODS) throw IOException(MSG_MANY_MODS)

        if (packs.isEmpty() && nested.isEmpty()) {
            // Berkas bernama .hmod / .hnmod: biarkan pemasang biasa menjelaskan kenapa bukan mod yang sah.
            if (lower.endsWith(".hmod") || lower.endsWith(".hnmod")) return null
            throw IOException(MSG_NOTHING)
        }

        // Lintasan 2: tulis semua bundel baru dan salin bundel jadi, dalam satu kali baca arsip.
        if (!work.isDirectory && !work.mkdirs()) throw IOException(MSG_SAVE)
        val outputs = packs.map { Out(it, File(work, it.id + ".hnmod")) }
        val extracted = HashMap<String, File>()
        try {
            for (out in outputs) out.begin()
            var counter = 0
            source.walk { entry ->
                val clean = cleanName(entry.name) ?: return@walk
                if (entry.link) return@walk
                for (out in outputs) {
                    val rest = out.rest(clean) ?: continue
                    out.add(rest, entry.open())
                    return@walk
                }
                if (clean in nested) {
                    val target = File(work, "nested-${counter++}.part")
                    FileOutputStream(target).use { copyBounded(entry.open(), it, MAX_BUNDLE_BYTES, MSG_EXPANDED) }
                    extracted[clean] = target
                }
            }
            for (out in outputs) out.finish()
        } catch (e: Exception) {
            for (out in outputs) out.abort()
            throw e
        }

        val items = ArrayList<Item>()
        for (out in outputs) items.add(Item(out.file, out.pack.id + ".hnmod"))
        var firstError: IOException? = null
        val seen = HashSet<String>(packs.map { it.id })
        for (path in nested) {
            val file = extracted[path] ?: continue
            val l = path.lowercase()
            val id = nativeId(file)
            if (id != null) {
                if (!seen.add(id)) throw IOException(MSG_DUPLICATE)
                items.add(Item(file, "$id.hnmod"))
            } else if (l.endsWith(".hmod") && hasEntry(file, CONTENT_MANIFEST)) {
                items.add(Item(file, baseOf(path)))
            } else if (firstError == null) {
                firstError = IOException(MSG_NOTHING)
            }
        }
        if (items.isEmpty()) throw firstError ?: IOException(MSG_NOTHING)
        return items
    }

    /** Folder `.hnmod` yang belum dibungkus (`D/horizon-native.json` dan `D/mixins/<id>/horizon-mixin.toml`). */
    private fun unpacked(dir: String, json: ByteArray?, small: Map<String, ByteArray>): Pack {
        val manifest = try {
            JSONObject(String(json ?: throw IOException(MSG_BROKEN), Charsets.UTF_8))
        } catch (_: org.json.JSONException) {
            throw IOException(MSG_BROKEN)
        }
        val id = manifest.optString("id", "")
        val version = manifest.optString("version", "")
        val horizon = manifest.optString("horizon", "")
        val mixins = manifest.optString("mixins", "")
        if (!validId(id) || version.isEmpty() || !revision(horizon) || !revision(mixins)) throw IOException(MSG_BROKEN)
        val prefix = join(dir, "mixins/$id/")
        val toml = small[prefix + MIXIN_MANIFEST] ?: throw IOException(MSG_MIXIN)
        val mixin = readMixin(String(toml, Charsets.UTF_8))
        if (mixin.id != id || mixin.version != version || mixin.horizon != horizon) throw IOException(MSG_MISMATCH)
        val hooks = if (manifest.has("hooks") && !manifest.isNull("hooks")) manifest.optLong("hooks", 0L) else null
        if (hooks != null && hooks <= 0L) throw IOException(MSG_BROKEN)
        return Pack(id, version, horizon, mixins, hooks, prefix, dir)
    }

    /** Folder sumber: manifest dibuat dari horizon-mixin.toml seperti `github_mods::pack`. */
    private fun fromSource(dir: String, toml: ByteArray?): Pack {
        val mixin = readMixin(String(toml ?: throw IOException(MSG_MIXIN), Charsets.UTF_8))
        val id = mixin.id ?: throw IOException(MSG_MIXIN)
        val version = mixin.version ?: throw IOException(MSG_MIXIN)
        if (!validId(id) || version.isEmpty()) throw IOException(MSG_MIXIN)
        val horizon = mixin.horizon
        if (!revision(horizon)) throw IOException(MSG_REVISION)
        return Pack(id, version, horizon!!, MIXINS_REV, null, if (dir.isEmpty()) "" else "$dir/", dir)
    }

    /** Penulis satu bundel `.hnmod` yang sedang dibangun. */
    private class Out(val pack: Pack, val file: File) {
        private var zip: ZipOutputStream? = null
        private var budget = MAX_BUNDLE_BYTES
        private val written = HashSet<String>()

        fun begin() {
            val z = ZipOutputStream(BufferedOutputStream(FileOutputStream(file)))
            zip = z
            val json = StringBuilder("{\n")
            json.append("  \"schema\": 1,\n")
            json.append("  \"id\": ").append(JSONObject.quote(pack.id)).append(",\n")
            json.append("  \"version\": ").append(JSONObject.quote(pack.version)).append(",\n")
            json.append("  \"game\": ").append(JSONObject.quote(GAME)).append(",\n")
            json.append("  \"horizon\": ").append(JSONObject.quote(pack.horizon)).append(",\n")
            json.append("  \"mixins\": ").append(JSONObject.quote(pack.mixins))
            if (pack.hooks != null) json.append(",\n  \"hooks\": ").append(pack.hooks)
            json.append("\n}\n")
            put(z, NATIVE_MANIFEST, json.toString().toByteArray(Charsets.UTF_8))
        }

        /** Nama di dalam folder mod untuk [path] (yang boleh ikut bundel), atau null. */
        fun rest(path: String): String? {
            if (pack.root.isNotEmpty() && !path.startsWith(pack.root + "/")) return null
            if (!path.startsWith(pack.prefix)) return null
            val rest = path.removePrefix(pack.prefix)
            return if (rest.isNotEmpty() && wanted(rest)) rest else null
        }

        fun add(rest: String, input: InputStream) {
            val z = zip ?: throw IOException(MSG_SAVE)
            val name = "mixins/${pack.id}/$rest"
            if (!written.add(name)) throw IOException(MSG_UNSAFE)
            val entry = ZipEntry(name)
            entry.time = EPOCH
            z.putNextEntry(entry)
            input.use { budget -= copyBounded(it, z, budget, MSG_EXPANDED) }
            z.closeEntry()
        }

        private fun put(z: ZipOutputStream, name: String, bytes: ByteArray) {
            val entry = ZipEntry(name)
            entry.time = EPOCH
            z.putNextEntry(entry)
            z.write(bytes)
            z.closeEntry()
        }

        fun finish() {
            if ("mixins/${pack.id}/$MIXIN_MANIFEST" !in written) throw IOException(MSG_MIXIN)
            zip?.close()
            zip = null
        }

        fun abort() {
            try {
                zip?.close()
            } catch (_: Exception) {
            }
            zip = null
            file.delete()
        }
    }

    private const val EPOCH = 315532800000L // 1980-01-01 UTC: bundel yang sama menghasilkan zip yang sama

    /** Id dari `horizon-native.json` di dasar [file] (zip), atau null bila bukan bundel native yang bisa dibaca. */
    private fun nativeId(file: File): String? =
        try {
            ZipFile(file).use { zip ->
                val entry = zip.getEntry(NATIVE_MANIFEST)
                if (entry == null || entry.size < 0 || entry.size > MAX_SMALL_BYTES) {
                    null
                } else {
                    val id = JSONObject(String(zip.getInputStream(entry).use { it.readBytes() }, Charsets.UTF_8)).optString("id", "")
                    if (validId(id)) id else null
                }
            }
        } catch (_: Exception) {
            null
        }

    private fun hasEntry(file: File, name: String): Boolean =
        try {
            ZipFile(file).use { it.getEntry(name) != null }
        } catch (_: Exception) {
            false
        }

    // ------------------------------------------------------------------------------------------
    // Link GitHub
    // ------------------------------------------------------------------------------------------

    internal sealed class Target {
        object Latest : Target()
        class Tag(val tag: String) : Target()
        class Ref(val ref: String) : Target()
        class Commit(val sha: String) : Target()
    }

    internal class Link(val owner: String, val repo: String, val target: Target)

    private fun plain(part: String): Boolean =
        part.isNotEmpty() && part != "." && part != ".." && part.all { it.isLetterOrDigit() && it.code < 128 || it == '-' || it == '_' || it == '.' }

    private fun refOk(r: String): Boolean =
        r.isNotEmpty() && !r.contains("..") && !r.startsWith("/") && !r.endsWith("/") &&
            r.all { it.code in 0x21..0x7e && it !in "?#%\\*^~:[@" }

    /** `https://github.com/<pemilik>/<repo>[/releases/tag/<tag> | /tree/<ref> | /commit/<sha>]`, seperti launcher desktop. */
    internal fun parseGithub(input: String): Link {
        val text = input.trim()
        val rest = (text.removePrefixOrNull("https://github.com/") ?: text.removePrefixOrNull("https://www.github.com/"))
            ?: throw IOException(MSG_GITHUB_LINK)
        val clean = rest.split('?', '#')[0].trimEnd('/')
        val parts = clean.split('/', limit = 3)
        val owner = parts.getOrElse(0) { "" }
        var repo = parts.getOrElse(1) { "" }
        if (repo.endsWith(".git")) repo = repo.removeSuffix(".git")
        if (!plain(owner) || !plain(repo)) throw IOException(MSG_GITHUB_LINK)
        val target: Target = if (parts.size < 3) {
            Target.Latest
        } else {
            val tail = parts[2].trimEnd('/')
            when {
                tail.startsWith("releases/tag/") && refOk(tail.removePrefix("releases/tag/")) ->
                    Target.Tag(tail.removePrefix("releases/tag/"))
                tail.startsWith("tree/") && refOk(tail.removePrefix("tree/")) -> Target.Ref(tail.removePrefix("tree/"))
                tail.startsWith("commit/") && tail.removePrefix("commit/").let { s ->
                    s.length in 7..40 && s.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }
                } -> Target.Commit(tail.removePrefix("commit/").lowercase())
                tail == "releases" || tail == "releases/latest" -> Target.Latest
                else -> throw IOException(MSG_GITHUB_LINK)
            }
        }
        return Link(owner, repo, target)
    }

    private fun String.removePrefixOrNull(prefix: String): String? = if (startsWith(prefix)) substring(prefix.length) else null

    /** Alamat GitHub; diganti saat pengujian. [trusted] menentukan alamat mana yang boleh dihubungi (juga setelah pengalihan). */
    internal class Endpoints(
        val api: String = "https://api.github.com",
        val codeload: String = "https://codeload.github.com",
        val trusted: (String) -> Boolean = ::githubHost
    )

    internal fun githubHost(url: String): Boolean {
        val uri = try {
            URI(url)
        } catch (_: Exception) {
            return false
        }
        val host = uri.host?.lowercase() ?: return false
        return uri.scheme == "https" && (host == "github.com" || host.endsWith(".github.com") || host.endsWith(".githubusercontent.com"))
    }

    private fun encode(part: String): String =
        part.split('/').joinToString("/") { java.net.URLEncoder.encode(it, "UTF-8").replace("+", "%20") }

    private class Reply(val code: Int, val connection: HttpURLConnection)

    /** GET dengan pengalihan manual (paling banyak 5), hanya ke alamat tepercaya. */
    private fun get(url: String, accept: String, ep: Endpoints): Reply {
        var current = url
        for (hop in 0..5) {
            if (!ep.trusted(current)) throw IOException(MSG_NET)
            val connection = URL(current).openConnection() as HttpURLConnection
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 20_000
            connection.readTimeout = 30_000
            connection.setRequestProperty("User-Agent", "AmberLauncher")
            connection.setRequestProperty("Accept", accept)
            val code = connection.responseCode
            if (code in intArrayOf(301, 302, 303, 307, 308)) {
                val next = connection.getHeaderField("Location") ?: throw IOException(MSG_NET)
                connection.disconnect()
                current = URI(current).resolve(next).toString()
                continue
            }
            return Reply(code, connection)
        }
        throw IOException(MSG_NET)
    }

    private fun fail(code: Int): Nothing = throw IOException(
        when (code) {
            404 -> MSG_NOT_FOUND
            403, 429 -> MSG_RATE
            else -> MSG_NET
        }
    )

    private fun getJson(url: String, ep: Endpoints): JSONObject? {
        val reply = get(url, "application/vnd.github+json", ep)
        try {
            if (reply.code == 404) return null
            if (reply.code != 200) fail(reply.code)
            val bytes = readBounded(reply.connection.inputStream, 4 shl 20) ?: throw IOException(MSG_NET)
            return JSONObject(String(bytes, Charsets.UTF_8))
        } finally {
            reply.connection.disconnect()
        }
    }

    /** Mengunduh [url] ke [target] (paling besar [max] byte) dan mengembalikan SHA-256-nya. */
    private fun download(url: String, target: File, max: Long, ep: Endpoints): String {
        val reply = get(url, "application/octet-stream", ep)
        try {
            if (reply.code != 200) fail(reply.code)
            val declared = reply.connection.contentLengthLong
            if (declared > max) throw IOException(MSG_ASSET_BIG)
            val digest = MessageDigest.getInstance("SHA-256")
            try {
                FileOutputStream(target).use { out ->
                    reply.connection.inputStream.use { input ->
                        val buffer = ByteArray(64 * 1024)
                        var total = 0L
                        while (true) {
                            val n = input.read(buffer)
                            if (n < 0) break
                            total += n
                            if (total > max) throw IOException(MSG_ASSET_BIG)
                            digest.update(buffer, 0, n)
                            out.write(buffer, 0, n)
                        }
                    }
                }
            } catch (e: IOException) {
                target.delete()
                throw if (e.message in OURS) e else IOException(MSG_NET)
            }
            return digest.digest().joinToString("") { "%02x".format(it) }
        } finally {
            reply.connection.disconnect()
        }
    }

    /**
     * Mengunduh mod dari [text] (link GitHub) ke folder [work] dan menyiapkannya seperti [prepare]. Rilis dipakai bila
     * membawa `.hnmod` (atau `.hmod` berkode); kalau tidak, arsip sumber commit-nya dibaca. Tidak ada token dan tidak
     * ada akun: hanya repo publik. [say] dilaporkan tiap langkah.
     */
    internal fun fromGithub(text: String, work: File, ep: Endpoints = Endpoints(), say: (String) -> Unit = {}): List<Item> {
        try {
            return github(text, work, ep, say)
        } catch (e: IOException) {
            throw if (e.message in OURS) e else IOException(MSG_NET)
        } catch (_: org.json.JSONException) {
            throw IOException(MSG_NET)
        }
    }

    private fun github(text: String, work: File, ep: Endpoints, say: (String) -> Unit): List<Item> {
        val link = parseGithub(text)
        if (!work.isDirectory && !work.mkdirs()) throw IOException(MSG_SAVE)
        val repo = "${link.owner}/${link.repo}"
        var ref = "HEAD"
        var sawSmod = false
        when (val target = link.target) {
            is Target.Latest, is Target.Tag -> {
                val path = if (target is Target.Tag) "/repos/$repo/releases/tags/${encode(target.tag)}" else "/repos/$repo/releases/latest"
                say("Mencari rilis di GitHub...")
                val release = getJson(ep.api + path, ep)
                if (target is Target.Tag) ref = target.tag
                if (release != null) {
                    val assets = release.optJSONArray("assets")
                    val picked = ArrayList<JSONObject>()
                    if (assets != null) {
                        for (i in 0 until assets.length()) {
                            val asset = assets.optJSONObject(i) ?: continue
                            val n = asset.optString("name", "").lowercase()
                            if (n.endsWith(".smod")) sawSmod = true
                            if (n.endsWith(".hnmod")) picked.add(asset)
                        }
                        if (picked.isEmpty()) {
                            for (i in 0 until assets.length()) {
                                val asset = assets.optJSONObject(i) ?: continue
                                if (asset.optString("name", "").lowercase().endsWith(".hmod")) picked.add(asset)
                            }
                        }
                    }
                    if (picked.size > MAX_MODS) throw IOException(MSG_MANY_MODS)
                    val items = ArrayList<Item>()
                    for ((index, asset) in picked.withIndex()) {
                        val assetName = SafeName.of(asset.optString("name", "mod.hnmod"))
                        val url = asset.optString("browser_download_url", "")
                        if (url.isEmpty()) continue
                        say("Mengunduh mod dari rilis...")
                        val file = File(work, "asset-$index.part")
                        val sum = download(url, file, MAX_BUNDLE_BYTES, ep)
                        val digest = asset.optString("digest", "")
                        if (digest.startsWith("sha256:") && digest.removePrefix("sha256:").lowercase() != sum) {
                            file.delete()
                            throw IOException(MSG_DIGEST)
                        }
                        items.addAll(prepare(file, assetName, work) ?: listOf(Item(file, assetName)))
                    }
                    if (items.isNotEmpty()) return items
                }
            }
            is Target.Ref -> ref = target.ref
            is Target.Commit -> ref = target.sha
        }
        say("Mengunduh sumber dari GitHub...")
        val archive = File(work, "source.zip")
        download("${ep.codeload}/${link.owner}/${link.repo}/zip/${encode(ref)}", archive, MAX_ARCHIVE_BYTES, ep)
        try {
            return prepare(archive, "${link.repo}.zip", work) ?: throw IOException(MSG_NOTHING)
        } catch (e: IOException) {
            if (sawSmod && e.message == MSG_NOTHING) throw IOException(MSG_SMOD)
            throw e
        }
    }

    /** Nama berkas aman dari nama aset yang dikirim server. */
    private object SafeName {
        fun of(raw: String): String {
            val base = raw.replace('\\', '/').substringAfterLast('/')
            val cleaned = base.filter { it >= ' ' && it != '\u007f' && it !in "<>:\"|?*" }.trim().trim('.').trim()
            return if (cleaned.isEmpty()) "mod.hnmod" else cleaned.takeLast(150)
        }
    }
}
