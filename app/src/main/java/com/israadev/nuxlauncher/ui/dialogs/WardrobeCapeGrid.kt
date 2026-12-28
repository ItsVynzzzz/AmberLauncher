package com.israadev.nuxlauncher.ui.dialogs

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.israadev.nuxlauncher.core.models.UserAccount
import com.israadev.nuxlauncher.core.skin.SkinUtils
import com.israadev.nuxlauncher.ui.components.AmberSpinner
import com.israadev.nuxlauncher.ui.components.clickable
import com.israadev.nuxlauncher.ui.i18n.Text
import com.israadev.nuxlauncher.ui.theme.AmberUi
import com.israadev.nuxlauncher.ui.theme.amberGlass
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/*
 * Pemilih jubah berbentuk kotak-kotak bergambar di Wardrobe: tiap jubah tampil sebagai gambar aslinya (sisi luar
 * jubah, yang terlihat dari belakang pemain), bukan sekadar nama, jadi pengguna langsung tahu jubah mana yang
 * sedang dipakai dan mana yang dipilih. Gambarnya dimuat dan dipotong di thread latar, satu kali per jubah.
 */

/** Hasil pemuatan gambar kecil jubah: [loaded] false = masih dimuat, [image] null setelah dimuat = gagal. */
internal class CapeThumb(val loaded: Boolean, val image: ImageBitmap?)

private val CapeThumbLoading = CapeThumb(false, null)

/** Memuat gambar jubah di thread latar. [key] sama = tidak dimuat ulang; [load] mengembalikan tekstur jubah penuh. */
@Composable
internal fun rememberCapeThumb(key: Any?, load: suspend () -> Bitmap?): CapeThumb {
    val state = produceState(CapeThumbLoading, key) {
        val image = try {
            withContext(Dispatchers.IO) { load()?.let { capeFront(it) }?.asImageBitmap() }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            null
        }
        value = CapeThumb(true, image)
    }
    return state.value
}

/**
 * Memotong sisi luar jubah dari teksturnya. Pada tekstur standar 64x32 sisi itu ada di (1,1) berukuran 10x16;
 * tekstur HD (128x64, dst.) dan format 22x17 memakai tata letak yang sama dengan skala berbeda.
 */
internal fun capeFront(src: Bitmap): Bitmap {
    val w = src.width
    val h = src.height
    val unit = if (w >= 64) w / 64 else (w / 22).coerceAtLeast(1)
    val cw = 10 * unit
    val ch = 16 * unit
    if (unit + cw > w || unit + ch > h) return src
    return Bitmap.createBitmap(src, unit, unit, cw, ch)
}

/** Mengurai tekstur jubah; tekstur HD yang besar diperkecil dulu karena yang dibutuhkan hanya gambar kecil. */
internal fun decodeCapeBytes(bytes: ByteArray): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    if (bounds.outWidth <= 0) return null
    var sample = 1
    while (bounds.outWidth / (sample * 2) >= 256) sample *= 2
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
}

internal fun decodeCapeFile(file: File): Bitmap? =
    try {
        decodeCapeBytes(file.readBytes())
    } catch (_: Throwable) {
        null
    }

/** Jubah akun offline yang sedang terpasang: [presetId] "none" / id preset, atau null bila kustom (isinya di [bytes]). */
internal class AppliedCape(val presetId: String?, val bytes: ByteArray?)

/** Mengenali jubah yang sedang terpasang di akun offline: tanpa jubah, salah satu preset, atau berkas kustom. */
internal suspend fun detectAppliedCape(context: Context, account: UserAccount): AppliedCape =
    withContext(Dispatchers.IO) {
        val file = SkinUtils.resolveCapeFile(context, account)
        if (file == null || !file.exists() || file.length() <= 0) return@withContext AppliedCape("none", null)
        val bytes = try {
            file.readBytes()
        } catch (_: Throwable) {
            return@withContext AppliedCape(null, null)
        }
        val current = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            ?: return@withContext AppliedCape(null, bytes)
        var match: String? = null
        for (preset in SkinUtils.PRESET_CAPES) {
            if (preset.id == "none") continue
            val generated = SkinUtils.createPresetCape(preset.id) ?: continue
            val same = generated.width == current.width && generated.height == current.height && generated.sameAs(current)
            generated.recycle()
            if (same) {
                match = preset.id
                break
            }
        }
        current.recycle()
        if (match != null) AppliedCape(match, null) else AppliedCape(null, bytes)
    }

/** Menulis ulang isi jubah kustom ke berkas akun (dipakai saat pengguna kembali memilih jubah kustomnya). */
internal suspend fun writeCapeBytes(file: File, bytes: ByteArray): Boolean =
    withContext(Dispatchers.IO) {
        try {
            file.parentFile?.mkdirs()
            file.writeBytes(bytes)
            true
        } catch (_: Throwable) {
            false
        }
    }

/** Kisi kotak: jumlah kolom menyesuaikan lebar yang tersedia (kotak sekitar 104 dp ke atas, minimal 2 kolom). */
@Composable
internal fun CapeGrid(
    count: Int,
    tile: @Composable (index: Int, modifier: Modifier) -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val gap = 8.dp
        val columns = ((maxWidth + gap) / (104.dp + gap)).toInt().coerceIn(2, 6)
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            for (start in 0 until count step columns) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(gap)
                ) {
                    for (index in start until start + columns) {
                        if (index < count) {
                            tile(index, Modifier.weight(1f))
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

/**
 * Satu kotak jubah. [thumb] null = kotak "tanpa jubah" (ikon coret). Terpilih = tepi dan isian warna [tint] plus
 * tanda centang; [inUse] = sedang terpasang di akun (label kecil "DIPAKAI") dan bisa muncul bersama tanda pilih.
 */
@Composable
internal fun CapeTile(
    label: String,
    selected: Boolean,
    inUse: Boolean,
    tint: Color,
    thumb: CapeThumb?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = modifier
            .aspectRatio(0.8f)
            .clip(shape)
            .then(
                if (selected) {
                    Modifier
                        .background(tint.copy(alpha = 0.20f), shape)
                        .border(2.dp, tint, shape)
                } else {
                    Modifier.amberGlass(shape)
                }
            )
            .clickable { onClick() }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 44.dp),
            contentAlignment = Alignment.Center
        ) {
            val image = thumb?.image
            when {
                thumb == null -> Icon(
                    imageVector = Icons.Outlined.Block,
                    contentDescription = null,
                    tint = AmberUi.TextDim,
                    modifier = Modifier.size(34.dp)
                )
                !thumb.loaded -> AmberSpinner(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = AmberUi.AccentSoft
                )
                image == null -> Text(
                    text = "?",
                    color = AmberUi.TextDim,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
                else -> Image(
                    bitmap = image,
                    contentDescription = label,
                    contentScale = ContentScale.Fit,
                    filterQuality = FilterQuality.None,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Nama jubah di dasar kotak
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .heightIn(min = 36.dp)
                .background(Color.Black.copy(alpha = 0.45f))
                .padding(horizontal = 6.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = AmberUi.Text,
                fontSize = 11.sp,
                lineHeight = 13.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (inUse) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.62f), CircleShape)
                    .border(1.dp, tint, CircleShape)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "DIPAKAI",
                    color = tint,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }

        if (selected) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(22.dp)
                    .background(tint, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = null,
                    tint = Color(0xFF1B1030),
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}
