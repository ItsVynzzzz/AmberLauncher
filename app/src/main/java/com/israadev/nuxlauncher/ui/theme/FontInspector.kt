package com.israadev.nuxlauncher.ui.theme

import java.io.File
import java.io.RandomAccessFile

/** Hasil pemeriksaan berkas font. [weightAxis] terisi bila font variabel punya sumbu tebal ('wght'). */
class FontInfo(val weightAxis: IntRange?)

private fun tagOf(s: String): Int = s.fold(0) { acc, c -> (acc shl 8) or c.code }

/** Membaca daftar tabel TTF/OTF tanpa Android. Null = bukan font yang bisa dipakai. */
fun inspectFont(file: File): FontInfo? = try {
    RandomAccessFile(file, "r").use { f ->
        val magic = f.readInt()
        if (magic != 0x00010000 && magic != tagOf("OTTO") && magic != tagOf("true")) return null
        val count = f.readUnsignedShort()
        f.skipBytes(6)
        val tables = HashMap<Int, Long>()
        repeat(count) {
            val tag = f.readInt()
            f.skipBytes(4)
            val offset = f.readInt().toLong() and 0xFFFFFFFFL
            val length = f.readInt().toLong() and 0xFFFFFFFFL
            if (offset + length > f.length()) return null // terpotong
            tables[tag] = offset
        }
        if (tagOf("cmap") !in tables || tagOf("head") !in tables) return null
        var weight: IntRange? = null
        tables[tagOf("fvar")]?.let { start ->
            f.seek(start + 4)
            val axesOffset = f.readUnsignedShort()
            f.skipBytes(2)
            val axes = f.readUnsignedShort()
            val axisSize = f.readUnsignedShort()
            for (i in 0 until axes) {
                f.seek(start + axesOffset + i.toLong() * axisSize)
                if (f.readInt() == tagOf("wght")) {
                    val min = f.readInt() shr 16
                    f.skipBytes(4)
                    weight = min..(f.readInt() shr 16)
                }
            }
        }
        FontInfo(weight)
    }
} catch (_: Exception) {
    null
}
