package com.israadev.nuxlauncher.ui.theme

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.israadev.nuxlauncher.core.models.LauncherSettings
import com.israadev.nuxlauncher.core.settings.SettingsManager
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.io.File

/** Font bawaan launcher (semua berlisensi SIL OFL 1.1, lihat assets/licenses/fonts/). */
class AmberFontChoice(val id: String, val label: String)

const val FONT_SYSTEM = "system"
const val FONT_CUSTOM = "custom"

val AMBER_FONTS = listOf(
    AmberFontChoice(FONT_SYSTEM, "Bawaan HP"),
    AmberFontChoice("plusjakartasans", "Jakarta"),
    AmberFontChoice("outfit", "Outfit"),
    AmberFontChoice("spacegrotesk", "Space Grotesk"),
    AmberFontChoice("chakrapetch", "Chakra Petch"),
    AmberFontChoice("nunito", "Nunito"),
    AmberFontChoice("pixelifysans", "Piksel")
)

object AmberFonts {
    private const val MAX_BYTES = 12L * 1024 * 1024
    private val cache = HashMap<String, FontFamily>()
    private val weights = listOf(300, 400, 500, 600, 700, 800)

    /** Font seluruh launcher; null = font bawaan HP. */
    var family by mutableStateOf<FontFamily?>(null)
        private set

    /** Font angka jam bergaya titik (Doto); null = ikut [family]. */
    var clockFamily by mutableStateOf<FontFamily?>(null)
        private set

    fun apply(context: Context, s: LauncherSettings) {
        family = familyFor(context, s.uiFont, s.uiCustomFont)
        clockFamily = if (s.clockDotFont) familyFor(context, "doto", "") else null
    }

    private fun customDir(context: Context) = File(context.filesDir, "fonts")

    /** Berkas font rusak atau hilang tidak boleh membuat launcher crash: jatuh ke font bawaan. */
    fun familyFor(context: Context, id: String, custom: String): FontFamily? {
        val key = if (id == FONT_CUSTOM) "custom:$custom" else id
        cache[key]?.let { return it }
        val made = try {
            when (id) {
                FONT_CUSTOM -> customFamily(File(customDir(context), custom))
                "chakrapetch" -> FontFamily(
                    listOf("regular" to 400, "semibold" to 600, "bold" to 700).map { (name, w) ->
                        Font("fonts/chakrapetch_$name.ttf", context.assets, FontWeight(w))
                    }
                )
                "doto" -> FontFamily(
                    weights.map { w ->
                        Font(
                            "fonts/doto.ttf", context.assets, FontWeight(w),
                            variationSettings = FontVariation.Settings(
                                FontWeight(w), FontStyle.Normal, FontVariation.Setting("ROND", 100f)
                            )
                        )
                    }
                )
                else -> if (AMBER_FONTS.any { it.id == id && id != FONT_SYSTEM }) {
                    FontFamily(weights.map { Font("fonts/$id.ttf", context.assets, FontWeight(it)) })
                } else null
            }
        } catch (_: Throwable) {
            null
        }
        if (made != null) cache[key] = made
        return made
    }

    private fun customFamily(file: File): FontFamily? {
        if (!file.isFile) return null
        val info = inspectFont(file) ?: return null
        val axis = info.weightAxis
        val usable = if (axis == null) emptyList() else weights.filter { it in axis }
        // Font biasa: satu berkas, tebal dibuat otomatis oleh Compose.
        return if (usable.isEmpty()) FontFamily(Font(file)) else FontFamily(usable.map { Font(file, FontWeight(it)) })
    }

    /** Menyalin font pilihan pengguna ke penyimpanan launcher. Mengembalikan nama berkasnya, atau null bila ditolak. */
    fun importCustom(context: Context, uri: Uri): String? {
        val dir = customDir(context).apply { mkdirs() }
        val temp = File(dir, "import.tmp")
        return try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                temp.outputStream().use { out ->
                    val buffer = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        total += n
                        if (total > MAX_BYTES) return null
                        out.write(buffer, 0, n)
                    }
                }
            } ?: return null
            if (inspectFont(temp) == null) return null
            Typeface.Builder(temp).build() ?: return null
            // Nama baru tiap impor supaya cache font Android tidak memakai berkas lama.
            val name = "custom-${System.currentTimeMillis()}.font"
            if (!temp.renameTo(File(dir, name))) return null
            dir.listFiles()?.forEach { if (it.name != name) it.delete() }
            cache.keys.removeAll { it.startsWith("custom:") }
            name
        } catch (_: Throwable) {
            null
        } finally {
            temp.delete()
        }
    }
}

/** Typography dengan [family] di semua gaya; null = tidak diubah. */
fun Typography.withFont(family: FontFamily?): Typography = if (family == null) this else copy(
    displayLarge = displayLarge.copy(fontFamily = family),
    displayMedium = displayMedium.copy(fontFamily = family),
    displaySmall = displaySmall.copy(fontFamily = family),
    headlineLarge = headlineLarge.copy(fontFamily = family),
    headlineMedium = headlineMedium.copy(fontFamily = family),
    headlineSmall = headlineSmall.copy(fontFamily = family),
    titleLarge = titleLarge.copy(fontFamily = family),
    titleMedium = titleMedium.copy(fontFamily = family),
    titleSmall = titleSmall.copy(fontFamily = family),
    bodyLarge = bodyLarge.copy(fontFamily = family),
    bodyMedium = bodyMedium.copy(fontFamily = family),
    bodySmall = bodySmall.copy(fontFamily = family),
    labelLarge = labelLarge.copy(fontFamily = family),
    labelMedium = labelMedium.copy(fontFamily = family),
    labelSmall = labelSmall.copy(fontFamily = family)
)

/** Akar tema launcher: MaterialTheme bawaan ditambah font pilihan, dan memuat ulang font saat setelannya berubah. */
@Composable
fun AmberFontTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current.applicationContext
    LaunchedEffect(Unit) {
        SettingsManager.settings
            .map { Triple(it.uiFont, it.uiCustomFont, it.clockDotFont) }
            .distinctUntilChanged()
            .collect { AmberFonts.apply(context, SettingsManager.settings.value) }
    }
    val family = AmberFonts.family
    val typography = remember(family) { Typography().withFont(family) }
    MaterialTheme(typography = typography, content = content)
}

/** Untuk layar dalam game yang tidak memakai MaterialTheme: hanya font yang diganti, ukuran teks tetap. */
@Composable
fun AmberFontLocal(content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalTextStyle provides LocalTextStyle.current.copy(fontFamily = AmberFonts.family),
        content = content
    )
}
