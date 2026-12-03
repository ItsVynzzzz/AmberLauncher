package com.israadev.nuxlauncher.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import java.io.File

/*
 * Gambar ikon instance di desktop: pengguna bisa mengganti ikon bawaan (kotak gelap berisi kubus loader) dengan gambar
 * pilihannya sendiri lewat menu klik kanan ikon. Gambarnya dipotong persegi dari tengah, dikecilkan ke maksimal 192 px,
 * lalu disimpan sebagai PNG di folder aplikasi sendiri (satu berkas per instance), jadi tidak perlu izin penyimpanan dan
 * tidak ikut terhapus bila gambar aslinya dihapus dari galeri.
 *
 * Gambar didecode sekali lalu disimpan di cache sampai berubah, jadi menggambar ikon tidak membaca berkas lagi.
 */
internal object DesktopIconStore {
    private const val MAX_SIDE = 192
    private const val DIR = "desktop_icons"

    /** Naik tiap kali gambar sebuah instance berubah, supaya tampilan yang membacanya ikut diperbarui. */
    private val versions = mutableStateMapOf<String, Int>()

    private class Entry(val version: Int, val bitmap: ImageBitmap?)

    // Hanya diakses dari thread utama (saat menyusun tampilan).
    private val cache = HashMap<String, Entry>()

    private fun dir(context: Context): File = File(context.filesDir, DIR)

    /** Nama berkas dari id instance: karakter aneh dibuang, lalu ditambah hash supaya dua id tidak pernah bertabrakan. */
    private fun fileName(id: String): String {
        val cleaned = id.filter { it.isLetterOrDigit() && it.code < 128 || it == '_' || it == '-' }.take(48)
        return (if (cleaned.isEmpty()) "icon" else cleaned) + "_" + Integer.toHexString(id.hashCode())
    }

    fun file(context: Context, id: String): File = File(dir(context), fileName(id) + ".png")

    /** Gambar kustom instance ini, atau null bila memakai ikon bawaan. Membaca [versions], jadi ikut memicu penyusunan ulang. */
    fun bitmap(context: Context, id: String): ImageBitmap? {
        val version = versions[id] ?: 0
        val hit = cache[id]
        if (hit != null && hit.version == version) return hit.bitmap
        val f = file(context, id)
        val bmp: ImageBitmap? = if (f.isFile) {
            try {
                BitmapFactory.decodeFile(f.path)?.asImageBitmap()
            } catch (_: Throwable) {
                null
            }
        } else {
            null
        }
        cache[id] = Entry(version, bmp)
        return bmp
    }

    /** Beri tahu tampilan bahwa gambar [id] berubah (dipanggil di thread utama sesudah [importFrom] atau [remove]). */
    fun bump(id: String) {
        versions[id] = (versions[id] ?: 0) + 1
    }

    /** Hapus gambar kustom: ikon kembali ke bawaan. */
    fun remove(context: Context, id: String) {
        try {
            file(context, id).delete()
        } catch (_: Throwable) {
        }
        bump(id)
    }

    /**
     * Salin gambar pilihan pengguna jadi ikon instance [id]. Dijalankan di thread IO. Hasilnya dipotong persegi dari
     * tengah, diputar sesuai tanda arah foto (EXIF), dan dikecilkan ke maksimal 192 px. Mengembalikan false bila gambar
     * tidak bisa dibaca.
     */
    fun importFrom(context: Context, id: String, uri: Uri): Boolean {
        return try {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options()
            bounds.inJustDecodeBounds = true
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            val w = bounds.outWidth
            val h = bounds.outHeight
            if (w <= 0 || h <= 0) return false

            // Sisi terpendek cukup sampai 192 px sesudah dikecilkan kasar; gambar panorama raksasa dibatasi total pikselnya.
            var sample = 1
            val shortSide = minOf(w, h)
            while (shortSide / (sample * 2) >= MAX_SIDE) sample *= 2
            while ((w / sample).toLong() * (h / sample).toLong() > 12_000_000L) sample *= 2
            val opts = BitmapFactory.Options()
            opts.inSampleSize = sample
            val src = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                ?: return false

            val side = minOf(src.width, src.height)
            if (side <= 0) return false
            val square = Bitmap.createBitmap(src, (src.width - side) / 2, (src.height - side) / 2, side, side)
            val rotation = readRotation(context, uri)
            val upright = if (rotation == 0) {
                square
            } else {
                val matrix = Matrix()
                matrix.postRotate(rotation.toFloat())
                Bitmap.createBitmap(square, 0, 0, side, side, matrix, true)
            }
            val result = if (side > MAX_SIDE) Bitmap.createScaledBitmap(upright, MAX_SIDE, MAX_SIDE, true) else upright

            val folder = dir(context)
            folder.mkdirs()
            val target = file(context, id)
            val tmp = File(folder, fileName(id) + ".tmp")
            tmp.outputStream().use { result.compress(Bitmap.CompressFormat.PNG, 100, it) }
            if (!tmp.renameTo(target)) {
                target.delete()
                if (!tmp.renameTo(target)) return false
            }
            true
        } catch (_: Throwable) {
            false
        }
    }

    private fun readRotation(context: Context, uri: Uri): Int {
        return try {
            val stream = context.contentResolver.openInputStream(uri) ?: return 0
            val orientation = stream.use {
                ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            }
            when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90
                ExifInterface.ORIENTATION_ROTATE_180 -> 180
                ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }
        } catch (_: Throwable) {
            0
        }
    }
}

/** Gambar kustom ikon instance [id] (null = pakai ikon bawaan). Ikut diperbarui begitu gambarnya diganti atau dihapus. */
@Composable
internal fun instanceIconImage(id: String): ImageBitmap? = DesktopIconStore.bitmap(LocalContext.current, id)
