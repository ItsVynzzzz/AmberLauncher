package com.israadev.nuxlauncher.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.israadev.nuxlauncher.core.horizon.StarlingEngine
import kotlin.math.roundToInt

/**
 * Ikon khas tiap loader supaya gampang dibedakan sekilas, bergaya pixel art ala item Minecraft (tepi gelap, sorotan di
 * sisi atas-kiri, bayangan di sisi bawah-kanan): Fabric (spanduk kain berjahit), Forge (landasan), NeoForge (kepala
 * rubah), mesin Rust (roda gigi), Vanilla (balok rumput), dan Modpack (kotak paket).
 *
 * Tiap ikon sprite 16 x 16 piksel yang ditulis langsung di kode (tanpa berkas gambar, jadi ukuran aplikasi tidak
 * bertambah), dibangun menjadi bitmap kecil satu kali, lalu digambar dengan perbesaran bilangan bulat tanpa penghalus
 * (nearest) supaya setiap piksel tetap kotak tajam di kerapatan layar berapa pun. Menggambarnya hanya satu panggilan
 * per ikon, jadi ringan untuk daftar versi yang panjang di HP low end.
 *
 * Gambar bawaannya buatan sendiri yang terinspirasi lambang tiap loader, bukan salinan logo resmi atau tekstur game.
 *
 * Logo resmi bisa dipasang tanpa mengubah kode: letakkan berkas PNG/WebP berlatar transparan bernama sesuai id loader
 * (fabric.png, forge.png, neoforge.png) di folder assets/loader-logos/. Bila berkasnya ada, itu yang dipakai (diperkecil
 * saat dibaca supaya hemat memori); bila tidak ada atau rusak, jatuh ke sprite bawaan. Hak pakai tiap logo ada pada
 * pemiliknya masing-masing, jadi tanggung jawab memeriksanya ada pada yang menaruh berkasnya.
 *
 * Panggil [hasLoaderGlyph] dulu; untuk id lain (mis. loader yang belum punya ikon) pakai ikon biasa.
 */
@Composable
fun LoaderGlyph(loaderId: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val official = remember(loaderId) { officialLogo(context, loaderId) }
    if (official != null) {
        Canvas(modifier = modifier) {
            // Muat pas di kotak dengan perbandingan asli, di tengah
            val fit = minOf(size.width / official.width, size.height / official.height)
            val w = (official.width * fit).roundToInt().coerceAtLeast(1)
            val h = (official.height * fit).roundToInt().coerceAtLeast(1)
            drawImage(
                image = official,
                dstOffset = IntOffset(((size.width - w) / 2f).roundToInt(), ((size.height - h) / 2f).roundToInt()),
                dstSize = IntSize(w, h),
                filterQuality = FilterQuality.High
            )
        }
        return
    }
    val sprite = spriteFor(loaderId) ?: return
    Canvas(modifier = modifier) {
        // Piksel layar per piksel sprite dibulatkan ke bawah supaya perbesarannya bilangan bulat dan tetap tajam
        val scale = (size.minDimension / SPRITE_SIDE).toInt()
        if (scale >= 1) {
            val side = SPRITE_SIDE * scale
            drawImage(
                image = sprite.image,
                dstOffset = IntOffset(((size.width - side) / 2f).roundToInt(), ((size.height - side) / 2f).roundToInt()),
                dstSize = IntSize(side, side),
                filterQuality = FilterQuality.None
            )
        } else {
            // Kotak lebih kecil dari sprite: diperkecil dengan penghalus supaya tidak pecah
            drawImage(
                image = sprite.image,
                dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                filterQuality = FilterQuality.Medium
            )
        }
    }
}

/** True bila [loaderId] punya ikon khas di [LoaderGlyph]. */
fun hasLoaderGlyph(loaderId: String): Boolean = spriteFor(loaderId) != null

private const val SPRITE_SIDE = 16

private const val LOGO_DIR = "loader-logos"

// Hasil pembacaan logo resmi per id (null = tidak ada atau rusak), supaya berkas dibaca satu kali saja.
private val officialCache = HashMap<String, ImageBitmap?>()

/** Logo resmi dari assets/loader-logos/<id>.png atau .webp, atau null bila tidak ada, rusak, atau gagal dibaca. */
private fun officialLogo(context: Context, loaderId: String): ImageBitmap? = synchronized(officialCache) {
    if (officialCache.containsKey(loaderId)) return@synchronized officialCache[loaderId]
    val bitmap = try {
        val assets = context.applicationContext.assets
        val name = listOf("$loaderId.png", "$loaderId.webp").firstOrNull { file ->
            assets.list(LOGO_DIR)?.contains(file) == true
        }
        if (name == null) {
            null
        } else {
            val path = "$LOGO_DIR/$name"
            // Ukuran dibaca dulu, lalu diperkecil bila berkasnya besar (cukup sekitar 256 piksel untuk ikon sekecil ini)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            assets.open(path).use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= 256 && bounds.outHeight / (sample * 2) >= 256) sample *= 2
            val options = BitmapFactory.Options().apply { inSampleSize = sample }
            assets.open(path).use { BitmapFactory.decodeStream(it, null, options) }?.asImageBitmap()
        }
    } catch (_: Throwable) {
        null
    }
    officialCache[loaderId] = bitmap
    bitmap
}

private fun spriteFor(loaderId: String): Sprite? = when (loaderId) {
    "fabric" -> FABRIC
    "forge" -> FORGE
    "neoforge" -> NEOFORGE
    StarlingEngine.LOADER_ID -> GEAR
    "vanilla" -> GRASS
    "modpack" -> PACKAGE
    else -> null
}

/**
 * Satu sprite 16 x 16. [rows]: tiap karakter satu piksel; '.' = transparan, 'a' sampai 'z' lalu 'A' sampai 'Z' =
 * warna ke-0, 1, 2, ... dari [palette] (ARGB).
 */
private class Sprite(private val rows: Array<String>, private val palette: IntArray) {
    val image: ImageBitmap by lazy { build() }

    private fun build(): ImageBitmap {
        val pixels = IntArray(SPRITE_SIDE * SPRITE_SIDE)
        for (y in 0 until SPRITE_SIDE) {
            for (x in 0 until SPRITE_SIDE) {
                val c = rows[y][x]
                pixels[y * SPRITE_SIDE + x] = when {
                    c == '.' -> 0
                    c in 'a'..'z' -> palette[c - 'a']
                    else -> palette[26 + (c - 'A')]
                }
            }
        }
        return Bitmap.createBitmap(pixels, SPRITE_SIDE, SPRITE_SIDE, Bitmap.Config.ARGB_8888).asImageBitmap()
    }
}

// ---------------------------------------------------------------- Sprite

private val FABRIC = Sprite(
    arrayOf(
        "................",
        "..aaaaaaaaaaab..",
        ".acccccccccccdb.",
        ".bdeffffffffeeg.",
        "..bhijjjkkklmg..",
        "...hijjjkkklm...",
        "...hifjfkfkeg...",
        "...hijjjkkklm...",
        "...hifjfknkop...",
        "...hijjjkkklm...",
        "...hijjqlkklm...",
        "...hiqqrstllm...",
        "...uvur..ssts...",
        "....u......s....",
        "................",
        "................"
    ),
    intArrayOf(0xFF383123.toInt(), 0xFF2B261B.toInt(), 0xFFBBA577.toInt(), 0xFF91805C.toInt(), 0xFF786A4C.toInt(), 0xFF9A8862.toInt(), 0xFF241F16.toInt(), 0xFF4C4C43.toInt(), 0xFFFFFFE2.toInt(), 0xFFE3D7BA.toInt(), 0xFFCDBF9B.toInt(), 0xFF9F9478.toInt(), 0xFF2F2C24.toInt(), 0xFF8A7852.toInt(), 0xFF6B5D3F.toInt(), 0xFF201B12.toInt(), 0xFFB1A791.toInt(), 0xFF35322B.toInt(), 0xFF3A362C.toInt(), 0xFFC3B593.toInt(), 0xFF3B3B34.toInt(), 0xFFC6C6B0.toInt())
)

private val FORGE = Sprite(
    arrayOf(
        "................",
        "................",
        "................",
        "................",
        "...aaaaaaaaaab..",
        "..accccccccccdb.",
        "..bdeeffffeeeeg.",
        "...bgacffegggg..",
        ".....acffeg.....",
        "....acffffdb....",
        "...hijjjjjjkl...",
        "...lkmmmmmmmn...",
        "....lnnnnnnn....",
        "................",
        "................",
        "................"
    ),
    intArrayOf(0xFF42464B.toInt(), 0xFF33363A.toInt(), 0xFFDFEAFC.toInt(), 0xFFADB6C4.toInt(), 0xFF8E95A1.toInt(), 0xFFB7C0CF.toInt(), 0xFF2A2C30.toInt(), 0xFF33373E.toInt(), 0xFFADBAD0.toInt(), 0xFF8E99AB.toInt(), 0xFF8691A2.toInt(), 0xFF282B30.toInt(), 0xFF6E7785.toInt(), 0xFF212327.toInt())
)

private val NEOFORGE = Sprite(
    arrayOf(
        "................",
        "................",
        "...a........a...",
        "..aba......aba..",
        "..cdba....cdef..",
        "..cdgbacccdgef..",
        "..cdghddddhgef..",
        "..cdhiihhihhef..",
        "..abhhhjjhhhef..",
        "...abhjjjjhef...",
        "....abjjjjef....",
        ".....abjjef.....",
        "......klmn......",
        ".......kn.......",
        "................",
        "................"
    ),
    intArrayOf(0xFF3B2710.toInt(), 0xFFC68338.toInt(), 0xFF4C3215.toInt(), 0xFFFFA849.toInt(), 0xFFBB6B2E.toInt(), 0xFF38200D.toInt(), 0xFFB85A1C.toInt(), 0xFFF08A3C.toInt(), 0xFF3A2A20.toInt(), 0xFFFFF1E3.toInt(), 0xFF3B3B3B.toInt(), 0xFFC6C6C6.toInt(), 0xFFC6BBB1.toInt(), 0xFF3B3835.toInt())
)

private val GEAR = Sprite(
    arrayOf(
        "................",
        ".......ab.......",
        "....b.acdb.b....",
        "...bdbacefbdb...",
        "..bdgcceeccgdb..",
        "...acgefbdgef...",
        "..aacef..bdefb..",
        ".accef....accdb.",
        ".bdeef....aceef.",
        "..bacdb..aceff..",
        "...acgdbacgef...",
        "..bdgeecceegdb..",
        "...bdbacefbdb...",
        "....b.bdef.b....",
        ".......bf.......",
        "................"
    ),
    intArrayOf(0xFF4C260A.toInt(), 0xFF3B1D08.toInt(), 0xFFFF8024.toInt(), 0xFFC6631C.toInt(), 0xFFA35117.toInt(), 0xFF301806.toInt(), 0xFFD2691E.toInt())
)

private val GRASS = Sprite(
    arrayOf(
        ".......aa.......",
        ".....aabbaa.....",
        "...cabdbdebaa...",
        ".acdbdebbbbebaa.",
        "abdbebebeebbbdba",
        "abdbbbdbddbbeeef",
        "ghhbbebbbbbbbiij",
        "ghhhhbedebbiiiij",
        "klmhhhhebiiiinno",
        "klpplhhhiiinqqno",
        "rmmpllmhinsnsnqt",
        "rmllmlllnsnnqsno",
        ".rkllmlpqqnnnoo.",
        "...kupplqqnoo...",
        ".....uklqto.....",
        ".......kt......."
    ),
    intArrayOf(0xFF203914.toInt(), 0xFF6DBE45.toInt(), 0xFF263D19.toInt(), 0xFF7FCC55.toInt(), 0xFF5FAE3A.toInt(), 0xFF1C3411.toInt(), 0xFF172E0F.toInt(), 0xFF4F9A33.toInt(), 0xFF3F7F29.toInt(), 0xFF12260C.toInt(), 0xFF291B0F.toInt(), 0xFF8A5A34.toInt(), 0xFF7A4E2C.toInt(), 0xFF6F4627.toInt(), 0xFF21150B.toInt(), 0xFF9A6A40.toInt(), 0xFF613C20.toInt(), 0xFF24170D.toInt(), 0xFF7F5230.toInt(), 0xFF1D1209.toInt(), 0xFF2E1F13.toInt())
)

private val PACKAGE = Sprite(
    arrayOf(
        "................",
        "................",
        "................",
        "..aaaaabbaaaac..",
        ".adddddeeddddfc.",
        ".adgggghhggggij.",
        ".cfgggghhggggij.",
        "..klmmmhhmmmno..",
        "..klmmmhhmmmno..",
        "..klmmmhhmmmno..",
        "..klmmmhhmmmno..",
        "..klmmmhhmmmno..",
        "..pqnnnrrnnnno..",
        "...pooossoooo...",
        "................",
        "................"
    ),
    intArrayOf(0xFF4C482E.toInt(), 0xFF433015.toInt(), 0xFF3B3824.toInt(), 0xFFFFF09A.toInt(), 0xFFE0A246.toInt(), 0xFFC6BB78.toInt(), 0xFFE6C57F.toInt(), 0xFFB8853A.toInt(), 0xFFB39963.toInt(), 0xFF352D1D.toInt(), 0xFF4C3C21.toInt(), 0xFFFEC96F.toInt(), 0xFFD1A55B.toInt(), 0xFFA38046.toInt(), 0xFF302615.toInt(), 0xFF3B2E19.toInt(), 0xFFC69C56.toInt(), 0xFF8F672D.toInt(), 0xFF2A1E0D.toInt())
)
