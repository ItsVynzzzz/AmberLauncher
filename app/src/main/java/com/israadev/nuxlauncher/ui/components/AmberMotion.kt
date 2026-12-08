package com.israadev.nuxlauncher.ui.components

import android.content.Context
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.israadev.nuxlauncher.core.settings.SettingsManager
import kotlinx.coroutines.launch

/**
 * Gerak antarmuka AmberLauncher: sedikit, singkat, dan murah, supaya launcher terasa hidup tanpa membebani HP low end.
 *
 * Aturan yang dijaga semua gerak di sini:
 * - Hanya mengubah transparansi, geseran, dan skala lewat graphicsLayer. Itu dikerjakan saat menggambar (tanpa
 *   menyusun ulang atau mengukur ulang tampilan), jadi tidak ada beban tata letak.
 * - Transparansi memakai ModulateAlpha: tanpa buffer layar penuh tambahan, yang mahal di GPU lemah.
 * - Singkat (60 sampai 220 milidetik), hanya sekali tiap kejadian. Tidak ada animasi berulang tanpa henti, dan tidak
 *   ada animasi di daftar panjang, jadi menggulir tetap seringan sebelumnya.
 * - Mati sendiri bila pengguna mematikannya (Pengaturan > Tampilan), animasi sistem dimatikan (aksesibilitas, Opsi
 *   pengembang), atau Penghemat Baterai Android menyala. Bawaan di luar [AmberMotionProvider] juga mati, jadi
 *   layar lain (mis. di dalam game) tidak ikut bergerak kecuali sengaja dibungkus.
 */
object AmberMotion {
    const val ENTER_MS = 200
    const val POP_MS = 180
    const val PRESS_DOWN_MS = 60
    const val PRESS_UP_MS = 140
}

/** True bila gerak antarmuka boleh dipakai. Bawaan false: hanya aktif di dalam [AmberMotionProvider]. */
val LocalAmberMotion = staticCompositionLocalOf { false }

/** Menyalakan [LocalAmberMotion] untuk [content] bila pengaturan pengguna dan sistem mengizinkan. */
@Composable
fun AmberMotionProvider(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val settings = SettingsManager.settings.collectAsState()
    val userAllows by remember { derivedStateOf { settings.value.uiAnimations } }
    val systemAllows = remember(context) { systemAllowsMotion(context) }
    CompositionLocalProvider(LocalAmberMotion provides (userAllows && systemAllows), content = content)
}

private fun systemAllowsMotion(context: Context): Boolean = try {
    // Nol = animasi dimatikan di sistem (Opsi pengembang atau aksesibilitas "hapus animasi")
    val scale = Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    val saver = (context.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isPowerSaveMode == true
    scale > 0f && !saver
} catch (_: Throwable) {
    true
}

/**
 * Masuk pelan: muncul dari transparan sambil naik [riseDp] ke tempatnya (negatif = turun dari atas). Dijalankan sekali
 * saat elemennya pertama muncul; [delayMs] untuk memberi jeda antar bagian supaya masuknya berurutan.
 */
@Composable
fun Modifier.amberEnter(
    delayMs: Int = 0,
    riseDp: Dp = 10.dp,
    durationMs: Int = AmberMotion.ENTER_MS
): Modifier {
    if (!LocalAmberMotion.current) return this
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(durationMs, delayMillis = delayMs, easing = FastOutSlowInEasing))
    }
    val risePx = with(LocalDensity.current) { riseDp.toPx() }
    return this.graphicsLayer {
        val p = progress.value
        alpha = p
        translationY = (1f - p) * risePx
        compositingStrategy = CompositingStrategy.ModulateAlpha
    }
}

/** Muncul seperti jendela: dari transparan, sedikit lebih kecil, dan sedikit di bawah, lalu mengembang ke ukuran penuh. */
@Composable
fun Modifier.amberPop(durationMs: Int = AmberMotion.POP_MS): Modifier {
    if (!LocalAmberMotion.current) return this
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(durationMs, easing = FastOutSlowInEasing))
    }
    val risePx = with(LocalDensity.current) { 8.dp.toPx() }
    return this.graphicsLayer {
        val p = progress.value
        alpha = p
        val s = 0.96f + 0.04f * p
        scaleX = s
        scaleY = s
        translationY = (1f - p) * risePx
        compositingStrategy = CompositingStrategy.ModulateAlpha
    }
}

/**
 * Umpan balik sentuhan: elemen mengecil sedikit selama ditekan ([scale]) lalu kembali. Tidak menyusun ulang apa pun
 * (skalanya dibaca saat menggambar) dan tidak mengambil alih sentuhan: ketukan, tekan lama, dan geser tetap ditangani
 * clickable atau daftar di bawahnya. Pasang sebelum clip dan background supaya seluruh tombol ikut mengecil.
 */
@Composable
fun Modifier.amberPress(scale: Float = 0.96f, enabled: Boolean = true): Modifier {
    if (!enabled || !LocalAmberMotion.current) return this
    val factor = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    return this
        .graphicsLayer {
            scaleX = factor.value
            scaleY = factor.value
        }
        .pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                scope.launch { factor.animateTo(scale, tween(AmberMotion.PRESS_DOWN_MS)) }
                // Null bila sentuhannya dibatalkan (mis. jadi geseran daftar): kembali ke ukuran semula juga
                waitForUpOrCancellation()
                scope.launch { factor.animateTo(1f, tween(AmberMotion.PRESS_UP_MS)) }
            }
        }
}
