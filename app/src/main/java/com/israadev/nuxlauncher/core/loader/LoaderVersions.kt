package com.israadev.nuxlauncher.core.loader

import com.israadev.nuxlauncher.core.fabric.FabricService
import com.israadev.nuxlauncher.core.forge.ForgeFlavor
import com.israadev.nuxlauncher.core.forge.ForgeService
import com.israadev.nuxlauncher.core.models.Instance
import java.io.IOException

/** Satu versi loader yang bisa dipilih. [recommended]/[latest]/[unstable] hanya penanda tampilan. */
data class LoaderVersionOption(
    val version: String,
    val recommended: Boolean = false,
    val latest: Boolean = false,
    val unstable: Boolean = false
)

/**
 * Daftar versi loader (Fabric, Forge, NeoForge) untuk instance yang sudah ada, dipakai fitur "Ganti versi loader".
 * Sumbernya layanan yang sama dengan layar buat instance, jadi pilihan dan urutannya selalu sama: terbaru lebih dulu.
 */
object LoaderVersions {

    /** True bila versi loader instance dengan jenis [loader] bisa diganti (Fabric, Forge, NeoForge). */
    fun supports(loader: String): Boolean =
        loader.equals("fabric", ignoreCase = true) || ForgeFlavor.of(loader) != null

    /** Versi yang tersedia untuk Minecraft milik [instance]; terbaru lebih dulu. Gagal bila jaringan atau server bermasalah. */
    suspend fun list(instance: Instance): Result<List<LoaderVersionOption>> {
        val mc = instance.mcVersion
        if (instance.loader.equals("fabric", ignoreCase = true)) {
            return FabricService.getFabricLoaderEntries(mc).map { entries ->
                // Rekomendasi = yang stabil paling baru; "terbaru" = urutan pertama dari server
                val firstStable = entries.indexOfFirst { it.stable }
                entries.mapIndexed { index, entry ->
                    LoaderVersionOption(
                        version = entry.version,
                        recommended = index == firstStable,
                        latest = index == 0,
                        unstable = !entry.stable
                    )
                }
            }
        }
        val flavor = ForgeFlavor.of(instance.loader)
            ?: return Result.failure(IOException("Loader ${instance.loader} tidak punya daftar versi"))
        return ForgeService.getBuilds(mc, flavor).map { builds ->
            builds.mapIndexed { index, build ->
                LoaderVersionOption(
                    version = build.version,
                    recommended = build.recommended,
                    latest = build.latest || index == 0
                )
            }
        }
    }

    /**
     * Versi yang lebih baru dari [current] menurut urutan [options] (terbaru lebih dulu), atau null bila [current]
     * sudah yang terbaru. Bila [current] tidak ada di daftar (mis. dicabut dari server), yang terbaru dianggap lebih baru.
     */
    fun newerThan(current: String, options: List<LoaderVersionOption>): String? {
        val top = options.firstOrNull()?.version ?: return null
        return if (top == current) null else top
    }
}
