package com.israadev.nuxlauncher.core.manifest

import com.google.gson.Gson
import com.israadev.nuxlauncher.core.models.VersionDetail
import com.israadev.nuxlauncher.core.models.VersionManifest
import com.israadev.nuxlauncher.core.network.HttpClients
import com.israadev.nuxlauncher.core.network.ResilientHttp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

object MojangManifestService {
    private const val OFFICIAL_META = "https://piston-meta.mojang.com"
    private const val MIRROR = "https://bmclapi2.bangbang93.com"
    private const val MANIFEST_URL = "$OFFICIAL_META/mc/game/version_manifest_v2.json"
    private val gson = Gson()
    private val client = HttpClients.base.newBuilder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private var cachedManifest: VersionManifest? = null

    suspend fun getVersionManifest(forceRefresh: Boolean = false): Result<VersionManifest> = withContext(Dispatchers.IO) {
        if (!forceRefresh && cachedManifest != null) {
            return@withContext Result.success(cachedManifest!!)
        }

        try {
            // Manifest memuat alamat dan sidik jari semua versi, jadi hanya diambil dari server resmi (tanpa mirror).
            // Gangguan sesaat (mis. HTTP/2 direset operator) diatasi dengan mengulang lewat HTTP/1.1.
            val bytes = ResilientHttp.getBytes(client, listOf(MANIFEST_URL))
            val manifest = gson.fromJson(String(bytes, Charsets.UTF_8), VersionManifest::class.java)
            cachedManifest = manifest
            Result.success(manifest)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Konfigurasi satu versi. Bila [expectedSha1] (dari manifest) diberikan, isinya diperiksa dengan sidik jari itu,
     * dan baru dengan begitu mirror BMCLAPI boleh jadi cadangan: isi mirror yang berbeda ditolak.
     */
    suspend fun getVersionDetail(url: String, expectedSha1: String? = null): Result<VersionDetail> = withContext(Dispatchers.IO) {
        try {
            val sha1 = expectedSha1?.trim()?.lowercase()
                ?.takeIf { hash -> hash.length == 40 && hash.all { it in '0'..'9' || it in 'a'..'f' } }
            val urls = if (sha1 != null && url.startsWith(OFFICIAL_META)) {
                listOf(url, MIRROR + url.removePrefix(OFFICIAL_META))
            } else {
                listOf(url)
            }
            val bytes = ResilientHttp.getBytes(client, urls, isValid = { sha1 == null || ResilientHttp.sha1Hex(it) == sha1 })
            Result.success(gson.fromJson(String(bytes, Charsets.UTF_8), VersionDetail::class.java))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
