package com.israadev.nuxlauncher.ui.screens

import androidx.compose.ui.res.painterResource
import com.israadev.nuxlauncher.ui.theme.amberGlass
import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import java.io.File
import android.provider.OpenableColumns
import com.israadev.nuxlauncher.ui.i18n.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import com.israadev.nuxlauncher.ui.components.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import com.israadev.nuxlauncher.ui.i18n.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.israadev.nuxlauncher.core.utils.FriendlyError
import com.israadev.nuxlauncher.core.horizon.HorizonContent
import com.israadev.nuxlauncher.core.horizon.StarlingEngine
import com.israadev.nuxlauncher.core.horizon.HorizonMods
import com.israadev.nuxlauncher.core.instance.InstanceManager
import com.israadev.nuxlauncher.core.models.*
import com.israadev.nuxlauncher.core.mods.CurseForgeApi
import com.israadev.nuxlauncher.core.mods.ModUpdater
import com.israadev.nuxlauncher.core.mods.NuxModManager
import com.israadev.nuxlauncher.core.mods.WorldInfo
import com.israadev.nuxlauncher.core.mods.WorldInstaller
import com.israadev.nuxlauncher.core.mods.WorldExporter
import com.israadev.nuxlauncher.core.settings.SettingsManager
import com.israadev.nuxlauncher.ui.components.*
import com.israadev.nuxlauncher.ui.theme.AmberUi
import com.israadev.nuxlauncher.ui.theme.NuxColors
import com.israadev.nuxlauncher.ui.theme.NuxSizes
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.DecimalFormat
import com.israadev.nuxlauncher.ui.components.AmberSpinner
import com.israadev.nuxlauncher.ui.components.AmberWaitBar

private fun getMimeTypesForType(type: String, rust: Boolean = false): Array<String> {
    return when (type) {
        // Mod mesin Rust (.hmod) tidak punya jenis MIME resmi; pilih semua berkas lalu periksa ekstensinya
        "mods" -> if (rust) arrayOf("*/*") else arrayOf(
            "application/java-archive",
            "application/x-java-archive",
            "application/x-jar",
            "application/jar",
            "application/octet-stream"
        )
        "modpacks" -> arrayOf(
            "application/zip",
            "application/x-zip-compressed",
            "application/octet-stream"
        )
        else -> arrayOf(
            "application/zip",
            "application/x-zip-compressed"
        )
    }
}

/** Akhiran berkas mod yang diterima untuk mesin Rust selain .hmod (lihat NativeModImport). */
private val RUST_MOD_EXTENSIONS = listOf(".hnmod", ".zip", ".tar.gz", ".tgz", ".tar", ".smod")

private fun isValidExtensionForType(itemType: String, filename: String, rust: Boolean = false, starling: Boolean = false): Boolean {
    val lower = filename.lowercase()
    return when (itemType) {
        // Starling juga menerima mod native (.hnmod), arsip berisi mod (zip, tar.gz) dan .smod (hanya untuk dijelaskan); Horizon hanya .hmod
        "mods" -> if (rust) lower.endsWith(".hmod") || (starling && RUST_MOD_EXTENSIONS.any { lower.endsWith(it) }) else lower.endsWith(".jar")
        "modpacks" -> lower.endsWith(".mrpack") || lower.endsWith(".zip")
        "shaderpacks", "resourcepacks", "datapacks", "worlds" -> lower.endsWith(".zip")
        else -> false
    }
}

private fun getAllowedExtensionLabel(itemType: String, rust: Boolean = false, starling: Boolean = false): String {
    return when (itemType) {
        "mods" -> if (rust) (if (starling) ".hnmod, .hmod, .zip, .tar.gz, .smod" else ".hmod") else ".jar"
        "modpacks" -> ".mrpack, .zip"
        "shaderpacks" -> ".zip (Shaderpack)"
        "resourcepacks" -> ".zip (Resource Pack)"
        "datapacks" -> ".zip (Datapack)"
        "worlds" -> ".zip (World)"
        else -> "format yang didukung"
    }
}

private fun getFileNameFromUri(context: android.content.Context, uri: Uri): String {
    var name: String? = null
    if (uri.scheme == "content") {
        try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIndex != -1 && cursor.moveToFirst()) {
                    name = cursor.getString(nameIndex)
                }
            }
        } catch (_: Exception) {}
    }
    if (name.isNullOrBlank()) {
        name = uri.lastPathSegment?.substringAfterLast('/')
    }
    return name ?: "unknown_file"
}

data class ModCategoryItem(val id: String, val label: String)

private val CATEGORIES_MAP = mapOf(
    "mods" to listOf(
        ModCategoryItem("Semua", "Semua"),
        ModCategoryItem("optimization", "⚡ Optimization"),
        ModCategoryItem("technology", "⚙️ Technology"),
        ModCategoryItem("magic", "🪄 Magic"),
        ModCategoryItem("adventure", "🗺️ Adventure"),
        ModCategoryItem("utility", "🛠️ Utility"),
        ModCategoryItem("decoration", "🎨 Decoration")
    ),
    "modpacks" to listOf(
        ModCategoryItem("Semua", "Semua"),
        ModCategoryItem("adventure", "🗺️ Adventure"),
        ModCategoryItem("optimization", "⚡ Optimization"),
        ModCategoryItem("technology", "⚙️ Technology"),
        ModCategoryItem("magic", "🪄 Magic"),
        ModCategoryItem("quests", "📜 Quests")
    ),
    "resourcepacks" to listOf(
        ModCategoryItem("Semua", "Semua"),
        ModCategoryItem("16x", "16x"),
        ModCategoryItem("32x", "32x"),
        ModCategoryItem("simplistic", "✨ Simplistic"),
        ModCategoryItem("traditional", "🏛️ Traditional"),
        ModCategoryItem("medieval", "🏰 Medieval")
    ),
    "shaderpacks" to listOf(
        ModCategoryItem("Semua", "Semua"),
        ModCategoryItem("realistic", "🌅 Realistic"),
        ModCategoryItem("stylized", "🎨 Stylized"),
        ModCategoryItem("fantasy", "🔮 Fantasy")
    ),
    "datapacks" to listOf(
        ModCategoryItem("Semua", "Semua"),
        ModCategoryItem("adventure", "🗺️ Adventure"),
        ModCategoryItem("utility", "🛠️ Utility"),
        ModCategoryItem("magic", "🪄 Magic"),
        ModCategoryItem("worldgen", "🌍 Worldgen")
    )
)

/**
 * BROWSE = jelajah dan pasang dari Modrinth (tab Mod di Home).
 * MANAGE = kelola isi instance yang terpasang (dibuka dari Ubah instance).
 */
enum class ModsMode { BROWSE, MANAGE }

@Composable
fun ModsScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenAccounts: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    mode: ModsMode = ModsMode.BROWSE,
    initialType: String = "mods",
    onOpenBrowse: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val instances by InstanceManager.instances.collectAsState()
    val selectedInstance by InstanceManager.selectedInstance.collectAsState()

    // Mode: "installed" (kelola isi instance) | "browse" (jelajah Modrinth)
    val mainMode = if (mode == ModsMode.MANAGE) "installed" else "browse"

    // Mesin Rust (Horizon) memakai Mod, Shader, Resource Pack, dan World. Mod, Shader, dan Resource Pack punya
    // katalog sendiri; World sama dengan world Java, jadi memakai alur yang sama dengan instance Java.
    val rustEngine = StarlingEngine.isRust(selectedInstance?.loader)
    val starlingInstance = StarlingEngine.isEngine(selectedInstance?.loader)

    // Item Type: "mods" | "modpacks" | "resourcepacks" | "shaderpacks" | "datapacks" | "worlds"
    var activeTypeState by remember { mutableStateOf(initialType) }
    val activeType = if (rustEngine && !HorizonContent.supports(activeTypeState) && activeTypeState != WorldInstaller.ITEM_TYPE) {
        HorizonContent.TYPE_SHADERS
    } else {
        activeTypeState
    }
    // Jalur khusus mesin Rust (katalog Horizon, folder mesin). Di tab World nilainya false: pakai alur Java.
    val rustInstance = rustEngine && activeType != WorldInstaller.ITEM_TYPE

    // World state for Datapacks
    var worlds by remember { mutableStateOf<List<WorldInfo>>(emptyList()) }
    var selectedWorld by remember { mutableStateOf("") }
    var showWorldMenu by remember { mutableStateOf(false) }

    // Installed list state
    var installedItems by remember { mutableStateOf<List<InstalledModItem>>(emptyList()) }
    var isInstalledLoading by remember { mutableStateOf(false) }
    var installedSearch by remember { mutableStateOf("") }
    // Urutan daftar terpasang (lihat INSTALLED_SORT_OPTIONS); "name" = urutan bawaan, nama A-Z
    var installedSort by remember { mutableStateOf("name") }
    var showInstalledSortMenu by remember { mutableStateOf(false) }
    var itemToDelete by remember { mutableStateOf<InstalledModItem?>(null) }

    // Perbarui semua mod (hanya tab Mod di Manajemen Mod, bukan mesin Rust)
    val modUpdate = remember(selectedInstance?.id) { ModUpdateState() }
    val autoUpdateMods = SettingsManager.settings.collectAsState().value.autoUpdateMods
    val modUpdateVisible = mainMode == "installed" && activeType == "mods" && !rustInstance && selectedInstance != null

    // Browse Modrinth state
    var browseQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Semua") }
    var searchHits by remember { mutableStateOf<List<ModrinthSearchHit>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }
    var searchErrorMessage by remember { mutableStateOf<String?>(null) }
    var filterByGameVersion by remember { mutableStateOf(true) }
    var filterByLoader by remember { mutableStateOf(true) }
    var selectedSort by remember { mutableStateOf("relevance") }
    // Sumber unduhan: Modrinth atau CurseForge (butuh kunci API; lihat CurseForgeApi)
    var browseSource by remember { mutableStateOf(NuxModManager.SOURCE_MODRINTH) }
    var showKeyDialog by remember { mutableStateOf(false) }
    var keyProblem by remember { mutableStateOf(false) }
    // World hanya ada di CurseForge (Modrinth tidak punya jenis ini), jadi sumbernya dikunci di tab World
    val worldsTab = activeType == WorldInstaller.ITEM_TYPE
    val isCurseForge = (browseSource == NuxModManager.SOURCE_CURSEFORGE || worldsTab) && !rustInstance
    // Mesin Rust: mod selalu dari katalog Horizon; shader dan resource pack dari Horizon atau Modrinth (pilihan pengguna)
    var rustSource by remember { mutableStateOf(NuxModManager.SOURCE_HORIZON) }
    val rustMods = rustInstance && activeType == HorizonContent.TYPE_MODS
    val rustHorizon = rustInstance && (rustMods || rustSource == NuxModManager.SOURCE_HORIZON)
    val activeSource = if (rustInstance) {
        if (rustHorizon) NuxModManager.SOURCE_HORIZON else NuxModManager.SOURCE_MODRINTH
    } else if (worldsTab) {
        NuxModManager.SOURCE_CURSEFORGE
    } else {
        browseSource
    }
    val sourceLabel = if (isCurseForge) "CurseForge" else if (rustHorizon) "Horizon" else "Modrinth"
    var showCategoryMenu by remember { mutableStateOf(false) }
    var showVersionMenu by remember { mutableStateOf(false) }
    var showLoaderMenu by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var currentPage by remember { mutableStateOf(1) }
    var totalHits by remember { mutableStateOf(0) }
    var downloadingProjectIds by remember { mutableStateOf<Map<String, String>>(emptyMap()) } // projectId -> status

    // Detail Modal state
    var detailModalHit by remember { mutableStateOf<ModrinthSearchHit?>(null) }
    var detailProject by remember { mutableStateOf<ModrinthProject?>(null) }
    var compatibleVersions by remember { mutableStateOf<List<ModrinthVersion>>(emptyList()) }
    var selectedVersion by remember { mutableStateOf<ModrinthVersion?>(null) }
    var isDetailLoading by remember { mutableStateOf(false) }
    var isDetailInstalling by remember { mutableStateOf(false) }
    var detailProgressText by remember { mutableStateOf("") }
    var detailTab by remember { mutableStateOf("overview") } // "overview" | "versions"
    var previewGalleryUrl by remember { mutableStateOf<String?>(null) }

    // Instance switch dropdown
    var showInstanceMenu by remember { mutableStateOf(false) }

    // Load available worlds for selected instance
    fun reloadWorlds() {
        val inst = selectedInstance ?: return
        val list = NuxModManager.getInstanceWorlds(context, inst)
        worlds = list
        if (list.isNotEmpty()) {
            if (selectedWorld.isBlank() || list.none { it.folderName == selectedWorld }) {
                selectedWorld = list.first().folderName
            }
        } else {
            selectedWorld = ""
        }
    }

    // Reload installed items
    fun reloadInstalled() {
        val inst = selectedInstance ?: return
        isInstalledLoading = true
        scope.launch {
            val targetWorld = if (activeType == "datapacks") selectedWorld else null
            installedItems = NuxModManager.getInstalledItems(context, inst, activeType, targetWorld)
            isInstalledLoading = false
        }
    }

    // Search Modrinth
    fun performSearch(page: Int = 1) {
        val inst = selectedInstance ?: return
        isSearching = true
        searchErrorMessage = null
        keyProblem = false
        val source = activeSource
        scope.launch {
            val cat = if (selectedCategory == "Semua") null else selectedCategory
            val res = NuxModManager.searchProjects(
                query = browseQuery,
                itemType = activeType,
                instance = inst,
                category = cat,
                filterByGameVersion = filterByGameVersion,
                page = page,
                sortIndex = selectedSort,
                filterByLoader = filterByLoader,
                source = source
            )
            if (res.isSuccess) {
                val data = res.getOrNull()
                searchHits = data?.hits ?: emptyList()
                totalHits = data?.totalHits ?: 0
                currentPage = page
                searchErrorMessage = null
            } else {
                searchHits = emptyList()
                totalHits = 0
                val failure = res.exceptionOrNull()
                keyProblem = failure is CurseForgeApi.KeyException
                searchErrorMessage = failure?.message
                    ?: "Gagal terhubung ke ${if (source == NuxModManager.SOURCE_CURSEFORGE) "CurseForge" else "Modrinth"}"
            }
            isSearching = false
        }
    }

    // Trigger reload when tab, type, world or instance changes
    LaunchedEffect(selectedInstance, activeType, mainMode, selectedWorld, filterByGameVersion, filterByLoader, selectedSort, browseSource, rustSource) {
        if (selectedInstance != null) {
            reloadWorlds()
            reloadInstalled()
            if (mainMode == "browse") {
                performSearch(1)
            }
        }
    }

    // Hasil pemeriksaan pembaruan jadi usang bila berkas mod berubah di luar pembaruan (diaktifkan/dinonaktifkan, dihapus)
    LaunchedEffect(installedItems, isInstalledLoading) {
        if (!isInstalledLoading) modUpdate.reconcile(installedItems.map { it.originalFilename }.toSet())
    }

    // Mode otomatis: periksa dan pasang pembaruan saat tab Mod di Manajemen Mod dibuka, paling sering sekali per 6 jam
    LaunchedEffect(selectedInstance?.id, modUpdateVisible, autoUpdateMods) {
        val inst = selectedInstance
        if (autoUpdateMods && modUpdateVisible && inst != null && !modUpdate.busy && ModUpdater.isAutoCheckDue(context, inst.id)) {
            modUpdate.startCheck(context, inst, scope, applyAfterCheck = true, onChanged = { reloadInstalled() })
        }
    }

    // Debounce search query
    var searchJob by remember { mutableStateOf<Job?>(null) }
    fun onQueryChanged(newQuery: String) {
        browseQuery = newQuery
        searchJob?.cancel()
        searchJob = scope.launch {
            delay(300)
            currentPage = 1
            performSearch(1)
        }
    }

    var isImportingModpack by remember { mutableStateOf(false) }
    var modpackImportStatus by remember { mutableStateOf("") }
    var modpackImportCurrent by remember { mutableStateOf(0) }
    var modpackImportTotal by remember { mutableStateOf(0) }
    var modpackImportName by remember { mutableStateOf("") }

    // Voice Chat (dikompilasi ke dalam mesin) memakai mikrofon. Mesin Amber tidak punya server pembangun yang memberi
    // tahu aktivitas mesin izin apa yang dibutuhkan mod, jadi izinnya ditanyakan di sini saat mod dinyalakan.
    val micPermission = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            Toast.makeText(
                context,
                "Izin mikrofon ditolak: Voice Chat tidak bisa menangkap suaramu. Beri izinnya di pengaturan Android bila berubah pikiran.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    // File Picker for local addon import with strict extension filtering and modpack extraction
    // Ekspor world: pemilih lokasi simpan, lalu world dibungkus .zip di sana (lihat WorldExporter)
    var worldToExport by remember { mutableStateOf<InstalledModItem?>(null) }
    var exportingWorld by remember { mutableStateOf<String?>(null) }
    val exportPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri: Uri? ->
        val item = worldToExport
        worldToExport = null
        if (uri != null && item != null) {
            exportingWorld = item.originalFilename
            Toast.makeText(context, "Mengekspor world... bisa lama bila dunianya besar", Toast.LENGTH_LONG).show()
            WorldExporter.export(context, File(item.filePath), uri) { result ->
                exportingWorld = null
                val message = when (result) {
                    is WorldExporter.Result.Done -> "World diekspor."
                    is WorldExporter.Result.Failed -> result.message
                }
                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            }
        }
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri>? ->
        if (!uris.isNullOrEmpty() && selectedInstance != null) {
            val inst = selectedInstance!!
            scope.launch {
                val targetWorld = if (activeType == "datapacks") selectedWorld else null

                // 1. Filter file berdasarkan ekstensi yang di-support
                val validUris = mutableListOf<Pair<Uri, String>>()
                val rejectedNames = mutableListOf<String>()

                for (uri in uris) {
                    val fileName = getFileNameFromUri(context, uri)
                    if (isValidExtensionForType(activeType, fileName, rustInstance, starlingInstance)) {
                        validUris.add(Pair(uri, fileName))
                    } else {
                        rejectedNames.add(fileName)
                    }
                }

                if (rejectedNames.isNotEmpty()) {
                    val hint = getAllowedExtensionLabel(activeType, rustInstance, starlingInstance)
                    val msg = if (rejectedNames.size == 1) {
                        "File \"${rejectedNames.first()}\" diabaikan! Format yang didukung untuk $activeType hanya $hint"
                    } else {
                        "${rejectedNames.size} file diabaikan karena format tidak didukung ($hint)!"
                    }
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                }

                if (validUris.isEmpty()) return@launch

                // 2. Import file yang valid
                if (activeType == WorldInstaller.ITEM_TYPE) {
                    isImportingModpack = true
                    var importedWorlds = 0
                    var failedFiles = 0
                    var lastWorld = ""
                    var lastError: String? = null

                    for ((uri, fileName) in validUris) {
                        modpackImportName = fileName
                        modpackImportStatus = "Menyalin file $fileName..."
                        modpackImportCurrent = 0
                        modpackImportTotal = 0

                        val importRes = NuxModManager.importLocalFile(
                            context = context,
                            instance = inst,
                            itemType = activeType,
                            uri = uri,
                            onProgress = { statusText, cur, tot ->
                                modpackImportStatus = statusText
                                modpackImportCurrent = cur
                                modpackImportTotal = tot
                            }
                        )

                        if (importRes.isSuccess) {
                            // Nama world yang dibuat dipisah baris baru (satu arsip bisa berisi beberapa world)
                            val names = importRes.getOrNull().orEmpty().split("\n").filter { it.isNotBlank() }
                            importedWorlds += names.size
                            lastWorld = names.lastOrNull().orEmpty()
                        } else {
                            failedFiles++
                            lastError = importRes.exceptionOrNull()?.message
                        }
                    }

                    isImportingModpack = false
                    reloadInstalled()

                    if (importedWorlds > 0 && failedFiles > 0) {
                        Toast.makeText(
                            context,
                            "Berhasil mengimpor $importedWorlds world, $failedFiles file gagal diimpor!",
                            Toast.LENGTH_LONG
                        ).show()
                    } else if (importedWorlds == 1 && lastWorld.isNotBlank()) {
                        Toast.makeText(context, "World \"$lastWorld\" berhasil diimpor!", Toast.LENGTH_SHORT).show()
                    } else if (importedWorlds > 0) {
                        Toast.makeText(context, "Berhasil mengimpor $importedWorlds world!", Toast.LENGTH_SHORT).show()
                    } else if (lastError != null) {
                        Toast.makeText(context, "Gagal mengimpor world: $lastError", Toast.LENGTH_LONG).show()
                    }
                } else if (activeType == "modpacks") {
                    isImportingModpack = true
                    var successCount = 0
                    var lastError: String? = null

                    for ((uri, fileName) in validUris) {
                        modpackImportName = fileName
                        modpackImportStatus = "Membaca arsip modpack..."
                        modpackImportCurrent = 0
                        modpackImportTotal = 0

                        val importRes = NuxModManager.importLocalFile(
                            context = context,
                            instance = inst,
                            itemType = activeType,
                            uri = uri,
                            worldName = targetWorld,
                            onProgress = { statusText, cur, tot ->
                                modpackImportStatus = statusText
                                modpackImportCurrent = cur
                                modpackImportTotal = tot
                            }
                        )

                        if (importRes.isSuccess) {
                            successCount++
                        } else {
                            lastError = importRes.exceptionOrNull()?.message
                        }
                    }

                    isImportingModpack = false
                    reloadInstalled()

                    if (successCount > 0) {
                        Toast.makeText(
                            context,
                            "Berhasil mengimpor dan memasang $successCount modpack!",
                            Toast.LENGTH_SHORT
                        ).show()
                    } else if (lastError != null) {
                        Toast.makeText(
                            context,
                            "Gagal mengimpor modpack: $lastError",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                } else {
                    var successCount = 0
                    var lastError: String? = null

                    for ((uri, _) in validUris) {
                        val importRes = NuxModManager.importLocalFile(
                            context = context,
                            instance = inst,
                            itemType = activeType,
                            uri = uri,
                            worldName = targetWorld
                        )
                        if (importRes.isSuccess) {
                            successCount++
                        } else {
                            lastError = importRes.exceptionOrNull()?.message
                        }
                    }

                    reloadInstalled()

                    if (successCount > 0) {
                        Toast.makeText(
                            context,
                            "Berhasil mengimpor $successCount file $activeType!",
                            Toast.LENGTH_SHORT
                        ).show()
                    } else if (lastError != null) {
                        Toast.makeText(
                            context,
                            "Gagal mengimpor file: $lastError",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
        }
    }

    // Apakah hasil pencarian ini sudah terpasang di instance aktif
    fun isHitInstalled(hit: ModrinthSearchHit): Boolean = installedItems.any { inst ->
        // Modul bawaan mesin Rust bukan hasil katalog; hanya berkas .hmod yang dihitung
        if (rustMods && !HorizonMods.removable(inst)) return@any false
        val titleMatches = inst.name.equals(hit.title, ignoreCase = true)
        val slugMatches = !hit.slug.isNullOrBlank() && inst.filename.contains(hit.slug, ignoreCase = true)
        val idMatches = inst.id.equals(hit.projectId, ignoreCase = true)
        titleMatches || slugMatches || idMatches
    }

    // Buka jendela detail untuk satu proyek Modrinth
    fun openDetail(hit: ModrinthSearchHit) {
        val inst = selectedInstance ?: return
        detailModalHit = hit
        detailProject = null
        detailTab = "overview"
        compatibleVersions = emptyList()
        selectedVersion = null
        isDetailLoading = true
        scope.launch {
            val pRes = NuxModManager.getProjectDetails(hit.projectId, horizon = rustHorizon)
            val vRes = NuxModManager.getCompatibleVersions(hit.projectId, inst, activeType, source = activeSource)
            detailProject = pRes.getOrNull()
            val vers = vRes.getOrNull() ?: emptyList()
            compatibleVersions = vers
            selectedVersion = vers.firstOrNull()
            isDetailLoading = false
        }
    }

    // Pasang cepat dari daftar (versi paling cocok + dependensi)
    fun quickInstall(hit: ModrinthSearchHit) {
        val inst = selectedInstance ?: return
        scope.launch {
            downloadingProjectIds = downloadingProjectIds + (hit.projectId to "Mencari versi...")
            val vRes = NuxModManager.getCompatibleVersions(hit.projectId, inst, activeType, source = activeSource)
            val compList = vRes.getOrNull()
            if (compList.isNullOrEmpty()) {
                val failure = vRes.exceptionOrNull()
                if (failure is CurseForgeApi.KeyException) showKeyDialog = true
                Toast.makeText(
                    context,
                    failure?.message ?: if (rustInstance) {
                        HorizonContent.MSG_NO_ZIP
                    } else {
                        "Tidak ada versi cocok untuk ${inst.mcVersion}!"
                    },
                    Toast.LENGTH_LONG
                ).show()
                downloadingProjectIds = downloadingProjectIds - hit.projectId
                return@launch
            }

            val targetVer = compList.first()
            downloadingProjectIds = downloadingProjectIds + (hit.projectId to "Mengunduh...")

            val targetWorld = if (activeType == "datapacks") selectedWorld else null
            val downRes = NuxModManager.downloadVersionAndDependencies(
                context = context,
                instance = inst,
                version = targetVer,
                itemType = activeType,
                worldName = targetWorld,
                onProgress = { status ->
                    downloadingProjectIds = downloadingProjectIds + (hit.projectId to status)
                }
            )

            downloadingProjectIds = downloadingProjectIds - hit.projectId

            if (downRes.isSuccess) {
                val downloaded = downRes.getOrNull() ?: emptyList()
                val depCount = (downloaded.size - 1).coerceAtLeast(0)
                val msg = if (activeType == WorldInstaller.ITEM_TYPE) {
                    // Untuk world, daftar hasil berisi nama folder world yang dibuat (bukan dependensi)
                    if (downloaded.size > 1) "Berhasil memasang ${downloaded.size} world dari ${hit.title}!"
                    else "World ${hit.title} berhasil dipasang!"
                } else if (activeType == "modpacks") {
                    "Modpack ${hit.title} berhasil dipasang!"
                } else if (depCount > 0) {
                    "Berhasil memasang ${hit.title} beserta $depCount dependensi!"
                } else {
                    "Berhasil memasang ${hit.title}!"
                }
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                reloadInstalled()
            } else {
                Toast.makeText(context, "Gagal mengunduh. " + FriendlyError.describe(downRes.exceptionOrNull()).message, Toast.LENGTH_LONG).show()
            }
        }
    }

    // Pasang dari jendela detail (versi yang dipilih)
    fun installFromDetail(hit: ModrinthSearchHit) {
        val ver = selectedVersion ?: compatibleVersions.firstOrNull()
        val inst = selectedInstance
        if (ver == null || inst == null) return
        scope.launch {
            isDetailInstalling = true
            detailProgressText = "Memulai pengunduhan..."

            val targetWorld = if (activeType == "datapacks") selectedWorld else null
            val res = NuxModManager.downloadVersionAndDependencies(
                context = context,
                instance = inst,
                version = ver,
                itemType = activeType,
                worldName = targetWorld,
                onProgress = { status ->
                    detailProgressText = status
                }
            )

            isDetailInstalling = false

            if (res.isSuccess) {
                val files = res.getOrNull() ?: emptyList()
                val depCount = (files.size - 1).coerceAtLeast(0)
                val msg = if (activeType == WorldInstaller.ITEM_TYPE) {
                    if (files.size > 1) "Berhasil memasang ${files.size} world dari ${hit.title}!"
                    else "World ${hit.title} berhasil dipasang!"
                } else if (activeType == "modpacks") {
                    "Modpack ${hit.title} berhasil dipasang!"
                } else if (depCount > 0) {
                    "Berhasil memasang ${hit.title} beserta $depCount dependensi!"
                } else {
                    "Berhasil memasang ${hit.title}!"
                }
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                reloadInstalled()
            } else {
                Toast.makeText(context, "Gagal mengunduh. " + FriendlyError.describe(res.exceptionOrNull()).message, Toast.LENGTH_LONG).show()
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 10.dp)
    ) {
        // =========================================================================
        // BARIS ATAS: navigasi (kembali, jenis, akun, pengaturan) | sumber | pencarian
        // =========================================================================
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AmberNavPill(
                active = "mods",
                activeLabel = modsTypeShortLabel(activeType),
                activeIcon = if (mainMode == "installed") Icons.Outlined.Inventory2 else Icons.Outlined.FileDownload,
                onBack = onNavigateBack,
                onMods = {},
                onAccounts = onOpenAccounts,
                onSettings = onOpenSettings
            )
            if (mainMode == "browse") {
                if (!rustInstance && !worldsTab) ModsSourcePill(
                    selectedSource = browseSource,
                    onSelect = { src ->
                        if (src != browseSource) {
                            if (src == NuxModManager.SOURCE_CURSEFORGE && !CurseForgeApi.isConfigured()) {
                                // Belum ada kunci API: minta pengguna mengisinya dulu
                                showKeyDialog = true
                            } else {
                                browseSource = src
                                selectedCategory = "Semua"
                                selectedSort = "relevance"
                                currentPage = 1
                            }
                        }
                    }
                ) else if (rustInstance && !rustMods) {
                    // Shader dan resource pack mesin Rust: katalog Horizon atau Modrinth (mod hanya dari Horizon)
                    RustSourcePill(
                        selectedSource = rustSource,
                        onSelect = { src ->
                            if (src != rustSource) {
                                rustSource = src
                                selectedCategory = "Semua"
                                selectedSort = "relevance"
                                currentPage = 1
                            }
                        }
                    )
                }
            } else {
                ModsActionPill(
                    onAdd = { onOpenBrowse(activeType) },
                    onImport = {
                        if (selectedInstance == null) {
                            Toast.makeText(context, "Pilih instance terlebih dahulu!", Toast.LENGTH_SHORT).show()
                        } else {
                            filePicker.launch(getMimeTypesForType(activeType, rustInstance))
                        }
                    }
                )
            }
            AmberSearchPill(
                value = if (mainMode == "browse") browseQuery else installedSearch,
                onValueChange = { if (mainMode == "browse") onQueryChanged(it) else installedSearch = it },
                placeholder = if (mainMode == "browse") modsSearchPlaceholder(activeType) else "Cari di ${installedItems.size} item...",
                modifier = Modifier.weight(1f)
            )
        }

        if (selectedInstance == null) {
            ModsMessage(
                icon = Icons.Outlined.ExtensionOff,
                title = "Belum ada instance",
                subtitle = "Pilih atau buat instance di Home untuk mulai memasang mod.",
                actionLabel = "Kembali ke Home",
                onAction = { onNavigateBack() }
            )
            return
        }

        val currentInst = selectedInstance!!
        val categories = CATEGORIES_MAP[activeType] ?: listOf(ModCategoryItem("Semua", "Semua"))
        val selectedCategoryLabel = categories.firstOrNull { it.id == selectedCategory }?.label ?: "Semua"
        val sortOptions = if (isCurseForge) MODS_SORT_OPTIONS_CF else MODS_SORT_OPTIONS
        val selectedSortLabel = sortOptions.firstOrNull { it.first == selectedSort }?.second ?: "Relevansi"

        // =========================================================================
        // ISI: rel jenis addon di kiri, filter + daftar di kanan
        // =========================================================================
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                modifier = Modifier
                    .width(148.dp)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                MODS_TYPE_ITEMS.filter { !rustEngine || HorizonContent.supports(it.first) || it.first == WorldInstaller.ITEM_TYPE }.forEach { (typeId, typeLabel, typeIcon) ->
                    AmberSideItem(
                        icon = typeIcon,
                        label = typeLabel,
                        selected = activeType == typeId,
                        onClick = {
                            activeTypeState = typeId
                            selectedCategory = "Semua"
                        }
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                // Filter (bisa digeser ke samping bila layar sempit)
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                ) {
                    val rowMinWidth = maxWidth
                    // Bar "Perbarui semua mod" duduk sebaris dengan pil Instance bila cukup lebar, supaya daftar mod
                    // dapat ruang vertikal lebih. Di layar sempit ia jadi satu baris ringkas tepat di atas pil.
                    // Pil urutan ikut sebaris, jadi ambang lebarnya sedikit lebih besar dari sebelumnya (560dp).
                    val updateInline = modUpdateVisible && rowMinWidth >= 600.dp
                    // Bar hanya melebar bila punya judul/kabar; keadaan diam cukup selebar isinya.
                    val barFills = modUpdate.hasStatus
                    val updateBar: @Composable (Modifier) -> Unit = { barModifier ->
                        ModUpdateBar(
                            state = modUpdate,
                            autoEnabled = autoUpdateMods,
                            onCheck = {
                                modUpdate.startCheck(context, currentInst, scope, applyAfterCheck = false, onChanged = { reloadInstalled() })
                            },
                            onApplyAll = {
                                modUpdate.startApply(context, currentInst, scope, onChanged = { reloadInstalled() })
                            },
                            onCancel = { modUpdate.cancel() },
                            onAutoChange = { on ->
                                SettingsManager.updateSettings(context, SettingsManager.settings.value.copy(autoUpdateMods = on))
                            },
                            modifier = barModifier
                        )
                    }
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (modUpdateVisible && !updateInline) {
                            updateBar(
                                (if (barFills) Modifier.fillMaxWidth() else Modifier)
                                    .padding(bottom = 8.dp)
                            )
                        }
                        Row(
                            modifier = if (updateInline) {
                                Modifier.fillMaxWidth()
                            } else {
                                Modifier
                                    .horizontalScroll(rememberScrollState())
                                    .widthIn(min = rowMinWidth)
                            },
                            horizontalArrangement = if (updateInline) {
                                Arrangement.spacedBy(9.dp)
                            } else {
                                Arrangement.spacedBy(9.dp, Alignment.End)
                            },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (updateInline) {
                                if (barFills) {
                                    updateBar(Modifier.weight(1f))
                                } else {
                                    updateBar(Modifier)
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                            if (mainMode == "installed" && !worldsTab) {
                                AmberFilterPill(
                                    // Sama seperti pil Instance: label dibuang pada lebar sedang agar bar tidak terdesak.
                                    label = if (updateInline && rowMinWidth < 760.dp) "" else "Urutkan",
                                    value = installedSortShortLabel(installedSort),
                                    onClick = { showInstalledSortMenu = true }
                                )
                            }
                            AmberFilterPill(
                                // Sebaris dengan bar, label dibuang pada lebar sedang agar judul bar tidak terpotong.
                                label = if (updateInline && rowMinWidth < 680.dp) "" else "Instance",
                                value = currentInst.name,
                                showChevron = mainMode == "browse" && instances.size > 1,
                                onClick = { if (mainMode == "browse" && instances.size > 1) showInstanceMenu = true }
                            )

                            if (activeType == "datapacks") {
                                AmberFilterPill(
                                    label = "World",
                                    value = if (worlds.isNotEmpty()) selectedWorld else "Tidak ada world",
                                    showChevron = worlds.isNotEmpty(),
                                    onClick = { if (worlds.isNotEmpty()) showWorldMenu = true }
                                )
                            }

                            if (mainMode == "browse") {
                                // Kategori CurseForge berbeda dari Modrinth, jadi pilihan kategori hanya untuk Modrinth
                                if (!isCurseForge && !rustHorizon) {
                                    AmberFilterPill(
                                        label = "Kategori",
                                        value = modsPlainLabel(selectedCategoryLabel),
                                        onClick = { showCategoryMenu = true }
                                    )
                                }
                                // Shader dan resource pack untuk mesin Rust tidak disaring per versi game
                                if (!rustInstance) {
                                    AmberFilterPill(
                                        label = "Versi",
                                        value = if (filterByGameVersion) "Auto" else "Semua",
                                        onClick = { showVersionMenu = true }
                                    )
                                }
                                if (!rustInstance && (activeType == "mods" || activeType == "modpacks")) {
                                    AmberFilterPill(
                                        label = "Loader",
                                        value = if (filterByLoader) "Auto" else "Semua",
                                        onClick = { showLoaderMenu = true }
                                    )
                                }
                                AmberFilterPill(
                                    label = "Urutkan",
                                    value = selectedSortLabel,
                                    onClick = { showSortMenu = true }
                                )
                            }
                        }
                    }
                }

                if (rustInstance) {
                    RustNotice(type = activeType, horizon = rustHorizon, starling = starlingInstance)
                }
                // Impor mod dari link GitHub, lalu Compile mod native lewat layanan GitHub (kartu Compile hanya tampil bila
                // alamat layanannya diisi di aplikasi).
                if (rustMods && starlingInstance && mainMode == "installed") {
                    RustGithubImportCard(instance = selectedInstance, onChanged = { reloadInstalled() })
                    RustCompileCard(refreshKey = installedItems, onChanged = { reloadInstalled() })
                }

                // =====================================================================
                // DAFTAR
                // =====================================================================
                if (mainMode == "installed") {
                    val filteredInstalled = remember(installedItems, installedSearch, installedSort) {
                        val searched = if (installedSearch.isBlank()) installedItems
                        else installedItems.filter {
                            it.name.contains(installedSearch, ignoreCase = true) ||
                                it.filename.contains(installedSearch, ignoreCase = true)
                        }
                        sortInstalledItems(searched, installedSort)
                    }

                    if (isInstalledLoading) {
                        ModsLoading()
                    } else if (filteredInstalled.isEmpty()) {
                        ModsMessage(
                            icon = Icons.Outlined.FolderOpen,
                            title = if (activeType == "datapacks" && worlds.isEmpty())
                                "Belum ada world di instance ini. Buka game untuk membuat world terlebih dahulu."
                            else if (installedSearch.isBlank() && worldsTab)
                                "Belum ada world di instance ini. Unduh dari CurseForge atau impor file .zip."
                            else if (installedSearch.isBlank())
                                "Belum ada ${activeType} terpasang di instance ini"
                            else "Tidak ada item yang cocok",
                            actionLabel = if (worldsTab) "Jelajahi CurseForge" else "Jelajahi Modrinth",
                            onAction = { onOpenBrowse(activeType) }
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 12.dp)
                        ) {
                            // Kunci dari nama berkas asli (unik per folder). Jangan pakai `id`: namanya tanpa ".disabled",
                            // jadi "X.jar" dan "X.jar.disabled" yang sama-sama ada di folder mods kembar kuncinya dan
                            // LazyColumn melempar "Key ... was already used" lalu launcher menutup diri.
                            items(filteredInstalled, key = { it.originalFilename }) { item ->
                                val rustModItem = rustInstance && activeType == HorizonContent.TYPE_MODS
                                InstalledItemRow(
                                    item = item,
                                    deletable = !rustModItem || HorizonMods.removable(item),
                                    subtitle = if (worldsTab && exportingWorld == item.originalFilename) {
                                        "Mengekspor..."
                                    } else if (worldsTab) {
                                        // World: tanggal terakhir dimainkan (disimpan di kolom versi) dan ukuran folder
                                        if (item.version.isBlank()) formatBytes(item.sizeBytes)
                                        else "Terakhir dimainkan ${item.version} · ${formatBytes(item.sizeBytes)}"
                                    } else if (rustModItem && (!HorizonMods.removable(item) || item.description in HorizonMods.ROW_NOTES)) {
                                        item.description
                                    } else {
                                        null
                                    },
                                    showToggle = !worldsTab,
                                    updateText = if (modUpdateVisible) {
                                        modUpdate.updateFor(item.originalFilename)?.let { "${it.fromVersion} → ${it.toVersion}" }
                                    } else {
                                        null
                                    },
                                    onToggle = {
                                        scope.launch {
                                            if (rustInstance) {
                                                // Mesin Rust: pilihan disimpan di pengaturan mesin, bukan ganti nama berkas
                                                val enabling = !item.isEnabled
                                                val picked = NuxModManager.toggleEngineItem(context, activeType, item, selectedInstance?.loader)
                                                val problem = picked.exceptionOrNull()
                                                if (problem != null) {
                                                    Toast.makeText(
                                                        context,
                                                        problem.message ?: HorizonContent.MSG_SELECT,
                                                        Toast.LENGTH_LONG
                                                    ).show()
                                                } else if (enabling && activeType == HorizonContent.TYPE_MODS &&
                                                    item.filename == HorizonMods.VOICE_CHAT_ID &&
                                                    ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) !=
                                                    PackageManager.PERMISSION_GRANTED
                                                ) {
                                                    micPermission.launch(Manifest.permission.RECORD_AUDIO)
                                                }
                                            } else {
                                                val targetWorld = if (activeType == "datapacks") selectedWorld else null
                                                NuxModManager.toggleItemEnabled(context, currentInst, activeType, item, targetWorld)
                                            }
                                            reloadInstalled()
                                        }
                                    },
                                    onDelete = { itemToDelete = item },
                                    // Hanya di tab World, dan tidak selagi ada ekspor yang berjalan
                                    onExport = if (worldsTab && exportingWorld == null) {
                                        {
                                            worldToExport = item
                                            exportPicker.launch(WorldExporter.suggestedFileName(item.name))
                                        }
                                    } else {
                                        null
                                    }
                                )
                            }
                        }
                    }
                } else {
                    // ==========================================
                    // JELAJAH MODRINTH
                    // ==========================================
                    if (isSearching) {
                        ModsLoading(text = "Memuat data dari $sourceLabel...")
                    } else if (searchErrorMessage != null) {
                        ModsMessage(
                            icon = Icons.Outlined.CloudOff,
                            iconTint = NuxColors.ErrorRed,
                            title = "Gagal memuat dari $sourceLabel",
                            subtitle = searchErrorMessage ?: "Terjadi kesalahan jaringan",
                            actionLabel = if (keyProblem) "Ubah kunci API" else "Coba lagi",
                            onAction = {
                                if (keyProblem) showKeyDialog = true else performSearch(currentPage)
                            }
                        )
                    } else if (searchHits.isEmpty()) {
                        ModsMessage(
                            icon = Icons.Outlined.SearchOff,
                            title = if (filterByGameVersion && !rustInstance) {
                                "Tidak ada hasil cocok untuk Minecraft ${currentInst.mcVersion} (${currentInst.loader.uppercase()})"
                            } else {
                                "Tidak ada hasil ditemukan untuk kata kunci ini"
                            },
                            subtitle = if (rustInstance && rustHorizon && !rustMods) {
                                "Coba ubah kata kunci atau pindah ke sumber Modrinth"
                            } else if (rustInstance) {
                                "Coba ubah kata kunci"
                            } else {
                                "Coba ubah kata kunci atau nonaktifkan filter versi"
                            },
                            actionLabel = if (filterByGameVersion && !rustInstance) "Cari di semua versi Minecraft" else null,
                            onAction = {
                                filterByGameVersion = false
                                currentPage = 1
                                performSearch(1)
                            }
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 12.dp)
                        ) {
                            items(searchHits, key = { it.projectId }) { hit ->
                                ModrinthHitRow(
                                    hit = hit,
                                    isInstalled = isHitInstalled(hit),
                                    isDownloading = downloadingProjectIds.containsKey(hit.projectId),
                                    downloadStatus = downloadingProjectIds[hit.projectId] ?: "",
                                    onOpen = { openDetail(hit) },
                                    onInstall = { quickInstall(hit) }
                                )
                            }

                            // Halaman
                            item {
                                val totalPages = ((totalHits + 17) / 18).coerceAtLeast(1)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AmberPillButton(
                                        text = "Sebelumnya",
                                        filled = false,
                                        enabled = currentPage > 1,
                                        onClick = { performSearch(currentPage - 1) }
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = "$currentPage / $totalPages",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = AmberUi.TextDim
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    AmberPillButton(
                                        text = "Selanjutnya",
                                        filled = false,
                                        enabled = currentPage < totalPages,
                                        onClick = { performSearch(currentPage + 1) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // --- PILIH INSTANCE ---
    if (showInstanceMenu) {
        AmberPickerDialog(
            title = "Pilih instance",
            options = InstanceManager.pinnedFirst(instances).map { it.id to "${it.name} · ${it.mcVersion} · ${it.loader.uppercase()}" },
            selectedId = selectedInstance?.id,
            onPick = { id ->
                instances.firstOrNull { it.id == id }?.let { InstanceManager.selectInstance(it) }
                showInstanceMenu = false
            },
            onDismiss = { showInstanceMenu = false }
        )
    }

    // --- PILIH WORLD (DATAPACK) ---
    if (showWorldMenu) {
        AmberPickerDialog(
            title = "Pilih world",
            options = worlds.map { it.folderName to it.displayName },
            selectedId = selectedWorld,
            onPick = { id ->
                selectedWorld = id
                showWorldMenu = false
                reloadInstalled()
            },
            onDismiss = { showWorldMenu = false }
        )
    }

    // --- PILIH KATEGORI / VERSI / LOADER / URUTAN ---
    if (showCategoryMenu) {
        AmberPickerDialog(
            title = "Pilih kategori",
            options = (CATEGORIES_MAP[activeType] ?: listOf(ModCategoryItem("Semua", "Semua"))).map { it.id to it.label },
            selectedId = selectedCategory,
            onPick = { id ->
                selectedCategory = id
                showCategoryMenu = false
                currentPage = 1
                performSearch(1)
            },
            onDismiss = { showCategoryMenu = false }
        )
    }
    if (showVersionMenu) {
        AmberPickerDialog(
            title = "Pilih versi",
            options = listOf(
                "auto" to "Auto (${selectedInstance?.mcVersion ?: ""})",
                "all" to "Semua versi"
            ),
            selectedId = if (filterByGameVersion) "auto" else "all",
            onPick = { id ->
                filterByGameVersion = id == "auto"
                currentPage = 1
                showVersionMenu = false
            },
            onDismiss = { showVersionMenu = false }
        )
    }
    if (showLoaderMenu) {
        AmberPickerDialog(
            title = "Pilih loader",
            options = listOf(
                "auto" to "Auto (${(selectedInstance?.loader ?: "").uppercase()})",
                "all" to "Semua loader"
            ),
            selectedId = if (filterByLoader) "auto" else "all",
            onPick = { id ->
                filterByLoader = id == "auto"
                currentPage = 1
                showLoaderMenu = false
            },
            onDismiss = { showLoaderMenu = false }
        )
    }
    if (showSortMenu) {
        AmberPickerDialog(
            title = "Urutkan",
            options = if (isCurseForge) MODS_SORT_OPTIONS_CF else MODS_SORT_OPTIONS,
            selectedId = selectedSort,
            onPick = { id ->
                selectedSort = id
                currentPage = 1
                showSortMenu = false
            },
            onDismiss = { showSortMenu = false }
        )
    }
    if (showInstalledSortMenu) {
        AmberPickerDialog(
            title = "Urutkan",
            options = INSTALLED_SORT_OPTIONS,
            selectedId = installedSort,
            onPick = { id ->
                installedSort = id
                showInstalledSortMenu = false
            },
            onDismiss = { showInstalledSortMenu = false }
        )
    }
    // --- KUNCI API CURSEFORGE ---
    if (showKeyDialog) {
        CurseForgeKeyDialog(
            hasOwnKey = SettingsManager.settings.value.curseForgeApiKey.isNotBlank(),
            onDismiss = { showKeyDialog = false },
            onSave = { key ->
                val cleaned = key.trim()
                SettingsManager.updateSettings(
                    context,
                    SettingsManager.settings.value.copy(curseForgeApiKey = cleaned)
                )
                showKeyDialog = false
                keyProblem = false
                if (CurseForgeApi.isConfigured()) {
                    if (browseSource != NuxModManager.SOURCE_CURSEFORGE && !worldsTab) {
                        // Berganti sumber memicu pencarian otomatis (LaunchedEffect di atas)
                        browseSource = NuxModManager.SOURCE_CURSEFORGE
                        selectedCategory = "Semua"
                        selectedSort = "relevance"
                        currentPage = 1
                    } else {
                        performSearch(1)
                    }
                } else if (browseSource == NuxModManager.SOURCE_CURSEFORGE) {
                    // Kunci dihapus dan tidak ada kunci bawaan: kembali ke Modrinth
                    browseSource = NuxModManager.SOURCE_MODRINTH
                    selectedSort = "relevance"
                    currentPage = 1
                }
            }
        )
    }
    // --- DIALOG HAPUS ---
    itemToDelete?.let { item ->
        NuxDialog(
            onDismissRequest = { itemToDelete = null },
            modifier = Modifier
                .fillMaxWidth(0.6f)
                .wrapContentHeight(),
            compact = true
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(NuxColors.ErrorRed.copy(alpha = 0.18f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.WarningAmber,
                        contentDescription = null,
                        tint = NuxColors.ErrorRed,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = if (activeType == "modpacks") "Hapus modpack?" else if (activeType == WorldInstaller.ITEM_TYPE) "Hapus world?" else "Hapus ${item.category}?",
                    fontWeight = FontWeight.Black,
                    fontSize = 16.sp,
                    color = NuxColors.DarkGray
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (activeType == "modpacks") {
                        "Yakin ingin menghapus modpack \"${item.name}\"? Semua mod yang terpasang dari modpack ini juga akan dihapus dari instance."
                    } else if (activeType == WorldInstaller.ITEM_TYPE) {
                        "Yakin ingin menghapus world \"${item.name}\"? Semua bangunan dan progres di dalamnya hilang permanen dan tidak bisa dikembalikan."
                    } else {
                        "Yakin ingin menghapus \"${item.name}\" dari instance ini?"
                    },
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = NuxColors.GrayNeutral,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    NuxButton(
                        onClick = { itemToDelete = null },
                        backgroundColor = Color.Transparent,
                        cornerRadius = 20.dp,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Batal", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    NuxButton(
                        onClick = {
                            if (selectedInstance != null) {
                                scope.launch {
                                    val targetWorld = if (activeType == "datapacks") selectedWorld else null
                                    val deleted = NuxModManager.deleteItem(context, selectedInstance!!, activeType, item, targetWorld)
                                    itemToDelete = null
                                    reloadInstalled()
                                    val toastMsg = if (activeType == "modpacks") {
                                        "Modpack dan semua mod berhasil dihapus!"
                                    } else if (activeType == WorldInstaller.ITEM_TYPE && !deleted) {
                                        "Gagal menghapus world. Pastikan game sedang tidak berjalan."
                                    } else {
                                        "${item.name} berhasil dihapus!"
                                    }
                                    Toast.makeText(context, toastMsg, Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        backgroundColor = NuxColors.ErrorRed,
                        contentColor = NuxColors.DarkGray,
                        cornerRadius = 20.dp,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Hapus", fontWeight = FontWeight.Black, fontSize = 13.sp)
                    }
                }
            }
        }
    }

    // --- PROGRES IMPOR MODPACK ---
    if (isImportingModpack) {
        val importingWorld = activeType == WorldInstaller.ITEM_TYPE
        NuxDialog(
            onDismissRequest = { /* Tidak bisa ditutup saat sedang mengunduh */ },
            modifier = Modifier
                .fillMaxWidth(0.6f)
                .wrapContentHeight(),
            compact = true
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(NuxColors.YellowPale)
                        .border(NuxSizes.GlassBorder, NuxColors.Yellow.copy(alpha = 0.45f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    AmberSpinner(
                        modifier = Modifier.size(22.dp),
                        color = NuxColors.Yellow,
                        strokeWidth = 2.5.dp
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = if (importingWorld) "Mengimpor world" else "Mengimpor & memasang modpack",
                    fontWeight = FontWeight.Black,
                    fontSize = 15.5.sp,
                    color = NuxColors.DarkGray
                )

                if (modpackImportName.isNotBlank()) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = modpackImportName,
                        fontSize = 12.sp,
                        color = NuxColors.Yellow,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = if (modpackImportStatus.isNotBlank()) {
                        modpackImportStatus
                    } else if (importingWorld) {
                        "Membaca arsip world..."
                    } else {
                        "Membaca daftar mod dan mengunduh file..."
                    },
                    fontSize = 12.sp,
                    color = NuxColors.GrayNeutral,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(10.dp))

                if (modpackImportTotal > 0) {
                    val progressRatio = (modpackImportCurrent.toFloat() / modpackImportTotal.toFloat()).coerceIn(0f, 1f)
                    LinearProgressIndicator(
                        progress = { progressRatio },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = NuxColors.Yellow,
                        trackColor = NuxColors.SurfaceElevated
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (importingWorld) "$modpackImportCurrent / $modpackImportTotal file" else "$modpackImportCurrent / $modpackImportTotal file mod",
                        fontSize = 11.sp,
                        color = NuxColors.GrayNeutral
                    )
                } else {
                    AmberWaitBar(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = NuxColors.Yellow,
                        trackColor = NuxColors.SurfaceElevated
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = if (importingWorld) {
                        "Launcher sedang memeriksa dan mengekstrak world. Mohon tunggu."
                    } else {
                        "Launcher sedang membaca daftar mod dan mengunduh modpack. Mohon tunggu."
                    },
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    color = NuxColors.GrayNeutral.copy(alpha = 0.75f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }
    }

    // --- DETAIL PROYEK MODRINTH ---
    detailModalHit?.let { hit ->
        ModDetailDialog(
            hit = hit,
            project = detailProject,
            versions = compatibleVersions,
            selectedVersion = selectedVersion,
            isLoading = isDetailLoading,
            isInstalling = isDetailInstalling,
            progressText = detailProgressText,
            isInstalled = isHitInstalled(hit),
            tab = detailTab,
            instance = selectedInstance,
            onTab = { detailTab = it },
            onPickVersion = { selectedVersion = it },
            onOpenGallery = { previewGalleryUrl = it },
            onInstall = { installFromDetail(hit) },
            onClose = { detailModalHit = null }
        )
    }

    // --- PENAMPIL SCREENSHOT (layar penuh, gambar tidak dipotong, bisa digeser) ---
    previewGalleryUrl?.let { url ->
        ModGalleryViewer(
            gallery = detailProject?.gallery ?: emptyList(),
            initialUrl = url,
            onClose = { previewGalleryUrl = null }
        )
    }
}

// ============================================================================
// BAHAN PENYUSUN LAYAR MOD
// ============================================================================

/** Tombol sakelar atas (Terpasang / Jelajah). Terpilih = isian kuning, teks Ink. */
/** Tombol ikon bulat 38dp. */
@Composable
private fun ModsIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = NuxColors.GrayNeutral,
    ring: Boolean = true,
    enabled: Boolean = true
) {
    Box(
        modifier = modifier
            .size(38.dp)
            .clip(CircleShape)
            .then(
                if (ring) {
                    Modifier
                        .background(NuxColors.SurfaceElevated, CircleShape)
                        .border(NuxSizes.GlassBorder, NuxColors.CardBorder, CircleShape)
                } else {
                    Modifier
                }
            )
            .clickable(enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
    }
}

// =============================================================================
// TAMPILAN BARU LAYAR MOD (kaca gelap dengan aksen biru, semua bentuk pil)
// =============================================================================

private val MODS_TYPE_ITEMS = listOf(
    Triple("modpacks", "Modpack", Icons.Outlined.Layers),
    Triple("mods", "Mod", Icons.Outlined.ViewInAr),
    Triple("shaderpacks", "Shader", Icons.Outlined.LightMode),
    Triple("resourcepacks", "Resource Pack", Icons.Outlined.Image),
    Triple("datapacks", "Datapack", Icons.Outlined.Public),
    Triple("worlds", "World", Icons.Outlined.Landscape)
)

private val MODS_SORT_OPTIONS = listOf(
    "relevance" to "Relevansi",
    "downloads" to "Unduhan",
    "follows" to "Pengikut",
    "newest" to "Terbaru",
    "updated" to "Diperbarui"
)

/** Pilihan urutan CurseForge (tidak punya "pengikut"; "Populer" memakai peringkat popularitasnya). */
private val MODS_SORT_OPTIONS_CF = listOf(
    "relevance" to "Relevansi",
    "downloads" to "Unduhan",
    "follows" to "Populer",
    "updated" to "Diperbarui"
)

/** Pilihan urutan daftar item terpasang (Manajemen Mod). "name" sama dengan urutan bawaan pemuat daftar. */
private val INSTALLED_SORT_OPTIONS = listOf(
    "name" to "Nama A-Z",
    "name_desc" to "Nama Z-A",
    "enabled" to "Aktif di atas",
    "disabled" to "Nonaktif di atas",
    "size_desc" to "Ukuran terbesar",
    "size_asc" to "Ukuran terkecil"
)

/** Nilai singkat untuk pil urutan di baris filter. */
private fun installedSortShortLabel(id: String): String = when (id) {
    "name_desc" -> "Nama Z-A"
    "enabled" -> "Aktif"
    "disabled" -> "Nonaktif"
    "size_desc" -> "Terbesar"
    "size_asc" -> "Terkecil"
    else -> "Nama A-Z"
}

/** Mengurutkan daftar terpasang; yang setara (mis. sama-sama aktif) tetap urut nama A-Z. */
private fun sortInstalledItems(items: List<InstalledModItem>, sort: String): List<InstalledModItem> {
    val byName = compareBy<InstalledModItem> { it.name.lowercase() }
    return when (sort) {
        "name_desc" -> items.sortedWith(byName.reversed())
        "enabled" -> items.sortedWith(compareBy<InstalledModItem> { !it.isEnabled }.then(byName))
        "disabled" -> items.sortedWith(compareBy<InstalledModItem> { it.isEnabled }.then(byName))
        "size_desc" -> items.sortedWith(compareByDescending<InstalledModItem> { it.sizeBytes }.then(byName))
        "size_asc" -> items.sortedWith(compareBy<InstalledModItem> { it.sizeBytes }.then(byName))
        else -> items
    }
}

private val MODS_LOADER_IDS = setOf("fabric", "forge", "neoforge", "quilt")

private fun modsTypeShortLabel(type: String): String = when (type) {
    "modpacks" -> "Modpack"
    "shaderpacks" -> "Shader"
    "resourcepacks" -> "Resource"
    "datapacks" -> "Datapack"
    "worlds" -> "World"
    else -> "Mod"
}

private fun modsSearchPlaceholder(type: String): String = when (type) {
    "modpacks" -> "Cari modpack..."
    "shaderpacks" -> "Cari shader..."
    "resourcepacks" -> "Cari resource pack..."
    "datapacks" -> "Cari datapack..."
    "worlds" -> "Cari world di CurseForge..."
    else -> "Cari mod..."
}

/** "⚡ Optimization" menjadi "Optimization" (buang emoji di depan label kategori). */
private fun modsPlainLabel(label: String): String {
    val firstSpace = label.indexOf(' ')
    return if (firstSpace > 0 && !label[0].isLetterOrDigit()) label.substring(firstSpace + 1) else label
}

private fun modsCategoryTag(id: String): String = when (id) {
    "optimization" -> "Optimasi"
    "technology" -> "Teknologi"
    "magic" -> "Sihir"
    "adventure" -> "Petualangan"
    "utility" -> "Utilitas"
    "decoration" -> "Dekorasi"
    "equipment" -> "Perlengkapan"
    "food" -> "Makanan"
    "storage" -> "Penyimpanan"
    "library" -> "Pustaka"
    "lightweight" -> "Ringan"
    "realistic" -> "Realistis"
    "fantasy" -> "Fantasi"
    else -> id.replace('-', ' ').replaceFirstChar { it.uppercase() }
}

private fun modsLoaderTag(id: String): String = when (id) {
    "neoforge" -> "NeoForge"
    else -> id.replaceFirstChar { it.uppercase() }
}

/** Label kecil di kartu: maksimal 2 kategori lalu 2 loader, mis. "Optimasi", "Fabric". */
private fun modsTagsFor(hit: ModrinthSearchHit): List<String> {
    val all = (hit.displayCategories ?: hit.categories ?: emptyList()).map { it.lowercase() }.distinct()
    val loaders = all.filter { it in MODS_LOADER_IDS }
    val topics = all.filter { it !in MODS_LOADER_IDS }
    return topics.take(2).map { modsCategoryTag(it) } + loaders.take(2).map { modsLoaderTag(it) }
}

/** Pil sumber unduhan: Modrinth atau CurseForge. Yang dipilih tampil menonjol. */
@Composable
private fun ModsSourcePill(
    selectedSource: String,
    onSelect: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .height(48.dp)
            .clip(CircleShape)
            .amberGlass(CircleShape)
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ModsSourceChip(
            selected = selectedSource == NuxModManager.SOURCE_MODRINTH,
            iconRes = com.israadev.nuxlauncher.R.drawable.ic_source_modrinth,
            iconSize = 20.dp,
            label = "Modrinth",
            onClick = { onSelect(NuxModManager.SOURCE_MODRINTH) }
        )
        ModsSourceChip(
            selected = selectedSource == NuxModManager.SOURCE_CURSEFORGE,
            iconRes = com.israadev.nuxlauncher.R.drawable.ic_source_curseforge,
            iconSize = 18.dp,
            label = "CurseForge",
            onClick = { onSelect(NuxModManager.SOURCE_CURSEFORGE) }
        )
    }
}

/** Pil sumber untuk shader dan resource pack mesin Rust: katalog Horizon atau Modrinth. */
@Composable
private fun RustSourcePill(
    selectedSource: String,
    onSelect: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .height(48.dp)
            .clip(CircleShape)
            .amberGlass(CircleShape)
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ModsSourceChip(
            selected = selectedSource == NuxModManager.SOURCE_HORIZON,
            iconRes = null,
            iconSize = 0.dp,
            label = "Horizon",
            onClick = { onSelect(NuxModManager.SOURCE_HORIZON) }
        )
        ModsSourceChip(
            selected = selectedSource == NuxModManager.SOURCE_MODRINTH,
            iconRes = com.israadev.nuxlauncher.R.drawable.ic_source_modrinth,
            iconSize = 20.dp,
            label = "Modrinth",
            onClick = { onSelect(NuxModManager.SOURCE_MODRINTH) }
        )
    }
}

@Composable
private fun ModsSourceChip(
    selected: Boolean,
    iconRes: Int?,
    iconSize: androidx.compose.ui.unit.Dp,
    label: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .height(40.dp)
            .clip(CircleShape)
            .then(
                if (selected) {
                    Modifier
                        .background(AmberUi.SurfaceRaised, CircleShape)
                        .border(1.dp, AmberUi.OutlineStrong, CircleShape)
                } else {
                    Modifier
                }
            )
            .clickable { onClick() }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (iconRes != null) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = null,
                tint = AmberUi.Text,
                modifier = Modifier.size(iconSize)
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = label,
            color = if (selected) AmberUi.Text else AmberUi.TextDim,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
            maxLines = 1
        )
    }
}

/**
 * Isian kunci API CurseForge. Kunci disimpan hanya di HP ini (pengaturan launcher) dan hanya dikirim
 * ke api.curseforge.com. Dipakai bila build ini tidak membawa kunci sendiri.
 */
@Composable
private fun CurseForgeKeyDialog(
    hasOwnKey: Boolean,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var text by remember { mutableStateOf("") }
    NuxDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier
            .fillMaxWidth(0.7f)
            .wrapContentHeight(),
        compact = true
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            Text(
                text = "Kunci API CurseForge",
                fontWeight = FontWeight.Black,
                fontSize = 16.sp,
                color = NuxColors.DarkGray
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (hasOwnKey) {
                    "Kunci sudah tersimpan. Isi kunci baru untuk menggantinya, atau hapus kunci ini."
                } else {
                    "CurseForge butuh kunci API. Tempel kunci dari email CurseForge. " +
                        "Kunci hanya disimpan di HP ini dan hanya dikirim ke CurseForge."
                },
                fontSize = 12.sp,
                lineHeight = 17.sp,
                color = NuxColors.GrayNeutral
            )
            Spacer(modifier = Modifier.height(12.dp))
            NuxTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = "Tempel kunci di sini",
                visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation()
            )
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                NuxButton(
                    onClick = onDismiss,
                    backgroundColor = Color.Transparent,
                    cornerRadius = 20.dp,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Batal", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
                if (hasOwnKey) {
                    NuxButton(
                        onClick = { onSave("") },
                        backgroundColor = Color.Transparent,
                        cornerRadius = 20.dp,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Hapus", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
                NuxButton(
                    onClick = { if (text.isNotBlank()) onSave(text) },
                    enabled = text.isNotBlank(),
                    cornerRadius = 20.dp,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Simpan", fontWeight = FontWeight.Black, fontSize = 13.sp)
                }
            }
        }
    }
}

/** Pil aksi layar kelola: Tambah (buka jelajah Modrinth) dan Impor berkas dari penyimpanan. */
@Composable
private fun ModsActionPill(
    onAdd: () -> Unit,
    onImport: () -> Unit
) {
    Row(
        modifier = Modifier
            .height(48.dp)
            .clip(CircleShape)
            .amberGlass(CircleShape)
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AmberPillButton(text = "Tambah", icon = Icons.Outlined.Add, onClick = onAdd)
        AmberPillButton(text = "Impor", icon = Icons.Outlined.FileUpload, filled = false, onClick = onImport)
    }
}

/** Label kecil berbentuk pil di bawah deskripsi kartu (kategori, loader). */
@Composable
private fun ModsTagChip(text: String) {
    Box(
        modifier = Modifier
            .height(22.dp)
            .border(1.dp, AmberUi.Outline, CircleShape)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = AmberUi.TextDim,
            fontSize = 12.sp,
            maxLines = 1
        )
    }
}

/** Catatan singkat di atas daftar untuk instance mesin Rust (Horizon). */
@Composable
private fun RustNotice(type: String, horizon: Boolean, starling: Boolean = false) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
            .clip(shape)
            .background(AmberUi.Surface, shape)
            .border(1.dp, AmberUi.Outline, shape)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Text(
            text = "Mesin Rust: hidupkan saklar di daftar Terpasang untuk memakainya. Berlaku saat game dibuka lagi.",
            color = AmberUi.TextDim,
            fontSize = 12.sp,
            lineHeight = 17.sp
        )
        if (type == HorizonContent.TYPE_SHADERS) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Shader di mesin Rust masih tahap uji dan bisa memberatkan HP.",
                color = AmberUi.TextDim,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )
        }
        if (type == HorizonContent.TYPE_SHADERS || type == HorizonContent.TYPE_RESOURCES) {
            val sourceNote = when {
                type == HorizonContent.TYPE_SHADERS && horizon -> "Sumber Horizon: shader asli mesin Rust (.hshader)."
                type == HorizonContent.TYPE_SHADERS -> "Sumber Modrinth: shader klasik, kompatibilitas dengan mesin Rust masih terbatas."
                horizon -> "Sumber Horizon: resource pack yang dibuat atau diuji untuk mesin Rust."
                else -> null
            }
            if (sourceNote != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = sourceNote,
                    color = AmberUi.TextDim,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
            }
        }
        if (type == HorizonContent.TYPE_MODS) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (starling) {
                    "Mod Rust: .hmod (konten, atau berkode native) dan .hnmod (mod native), bukan .jar Fabric atau Forge. Mod WebAssembly (mod.wasm) tidak jalan lagi di Rust. Modul native bawaan sudah dikompilasi ke dalam mesin oleh build Amber dan hidup lewat saklar di daftar. Compile di dalam game dimatikan, jadi berkas .hnmod yang dipasang hanya disimpan."
                } else {
                    "Mod mesin Rust berformat .hmod (bukan .jar Fabric atau Forge). Mod berkode dipasang dalam keadaan mati; hidupkan setelah memeriksa izinnya di Options > Mods dalam game."
                },
                color = AmberUi.TextDim,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )
            if (!android.os.Process.is64Bit()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = HorizonMods.MSG_NEED_64,
                    color = AmberUi.TextDim,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
            }
        }
    }
}

/** Pesan di tengah daftar (kosong, galat, belum ada instance) dengan tombol aksi opsional. */
@Composable
private fun ColumnScope.ModsMessage(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String? = null,
    iconTint: Color = AmberUi.TextDim,
    actionLabel: String? = null,
    onAction: () -> Unit = {}
) {
    Box(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 340.dp)
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(34.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = title,
                color = AmberUi.Text,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                lineHeight = 19.sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            if (subtitle != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    color = AmberUi.TextDim,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
            if (actionLabel != null) {
                Spacer(modifier = Modifier.height(12.dp))
                AmberPillButton(text = actionLabel, onClick = onAction)
            }
        }
    }
}

/** Indikator memuat di tengah daftar. */
@Composable
private fun ColumnScope.ModsLoading(text: String? = null) {
    Box(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            AmberSpinner(
                color = AmberUi.AccentSoft,
                modifier = Modifier.size(28.dp)
            )
            if (text != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(text, color = AmberUi.TextDim, fontSize = 12.sp)
            }
        }
    }
}

/** Baris addon yang sudah terpasang: ikon, nama, berkas, saklar aktif, tombol hapus. */
@Composable
private fun InstalledItemRow(
    item: InstalledModItem,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
    deletable: Boolean = true,
    subtitle: String? = null,
    showToggle: Boolean = true,
    updateText: String? = null,
    // Tombol ekspor (hanya untuk world); null = tidak ditampilkan
    onExport: (() -> Unit)? = null
) {
    val shape = RoundedCornerShape(24.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (item.isEnabled) AmberUi.Surface else AmberUi.Surface.copy(alpha = 0.3f), shape)
            .border(1.dp, AmberUi.Outline, shape)
            .padding(start = 12.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ModIcon(
            item = item,
            size = 48.dp,
            dimmed = !item.isEnabled
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = item.name,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = if (item.isEnabled) AmberUi.Text else AmberUi.TextDim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (!item.isEnabled) {
                    Spacer(modifier = Modifier.width(8.dp))
                    NuxBadge(
                        text = "NONAKTIF",
                        backgroundColor = NuxColors.SurfaceElevated,
                        textColor = NuxColors.GrayNeutral
                    )
                }
                if (updateText != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    NuxBadge(
                        text = "ADA UPDATE",
                        backgroundColor = AmberUi.Accent.copy(alpha = 0.28f),
                        textColor = AmberUi.AccentSoft
                    )
                }
            }
            Text(
                text = subtitle ?: updateText ?: "${item.filename} · ${formatBytes(item.sizeBytes)}",
                fontSize = 12.sp,
                color = AmberUi.TextDim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        // World tidak punya saklar aktif/nonaktif (cukup dihapus bila tidak dipakai)
        if (showToggle) {
            Switch(
                checked = item.isEnabled,
                onCheckedChange = { onToggle() },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = AmberUi.Accent,
                    checkedBorderColor = AmberUi.AccentEdge,
                    uncheckedThumbColor = AmberUi.TextDim,
                    uncheckedTrackColor = NuxColors.SurfaceElevated
                )
            )
        }

        if (onExport != null) {
            ModsIconButton(
                icon = Icons.Outlined.FileDownload,
                description = "Ekspor",
                onClick = onExport,
                tint = AmberUi.AccentSoft,
                ring = false
            )
        }

        if (deletable) {
            ModsIconButton(
                icon = Icons.Outlined.Delete,
                description = "Hapus",
                onClick = onDelete,
                tint = NuxColors.ErrorRed,
                ring = false
            )
        }
    }
}

/** Kartu hasil pencarian Modrinth: ikon, judul, deskripsi, label, tombol Pasang / Terpasang. */
@Composable
private fun ModrinthHitRow(
    hit: ModrinthSearchHit,
    isInstalled: Boolean,
    isDownloading: Boolean,
    downloadStatus: String,
    onOpen: () -> Unit,
    onInstall: () -> Unit
) {
    val shape = RoundedCornerShape(24.dp)
    val iconShape = RoundedCornerShape(14.dp)
    val tags = remember(hit.projectId, hit.displayCategories, hit.categories) { modsTagsFor(hit) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .amberGlass(shape)
            .clickable { onOpen() }
            .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        NuxNetworkImage(
            model = hit.iconUrl,
            contentDescription = hit.title,
            modifier = Modifier
                .size(52.dp)
                .border(1.dp, AmberUi.Outline, iconShape),
            fallbackInitials = hit.title.take(2).uppercase(),
            shape = iconShape,
            maxSidePx = 192
        )

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = hit.title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = AmberUi.Text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (hit.projectType == "modpack") {
                    Spacer(modifier = Modifier.width(8.dp))
                    NuxBadge(
                        text = "PACK",
                        backgroundColor = AmberUi.Accent,
                        textColor = AmberUi.Text
                    )
                }
            }

            Text(
                text = hit.description ?: "Tidak ada deskripsi",
                fontSize = 13.sp,
                color = AmberUi.TextDim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            // Penulis dan jumlah unduhan
            Spacer(modifier = Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "oleh ${hit.author ?: "Komunitas"}",
                    fontSize = 12.sp,
                    color = AmberUi.TextDim.copy(alpha = 0.8f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (hit.downloads > 0) {
                    Spacer(modifier = Modifier.width(10.dp))
                    Icon(
                        imageVector = Icons.Outlined.Download,
                        contentDescription = null,
                        tint = AmberUi.TextDim.copy(alpha = 0.8f),
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = formatCompactNumber(hit.downloads),
                        fontSize = 12.sp,
                        color = AmberUi.TextDim.copy(alpha = 0.8f),
                        maxLines = 1
                    )
                }
            }

            if (tags.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    tags.forEach { tag -> ModsTagChip(tag) }
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        if (isDownloading) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                AmberSpinner(
                    color = AmberUi.AccentSoft,
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = downloadStatus.ifBlank { "Unduh..." },
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = AmberUi.AccentSoft,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 96.dp)
                )
            }
        } else if (isInstalled) {
            AmberPillButton(
                text = "Terpasang",
                icon = Icons.Outlined.Check,
                filled = false,
                onClick = onOpen
            )
        } else {
            AmberPillButton(
                text = if (hit.projectType == "modpack") "Pasang pack" else "Pasang",
                onClick = onInstall
            )
        }
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB")
    val digitGroups = (Math.log10(bytes.toDouble()) / Math.log10(1024.0)).toInt().coerceIn(0, 3)
    return DecimalFormat("#,##0.#").format(bytes / Math.pow(1024.0, digitGroups.toDouble())) + " " + units[digitGroups]
}

private fun formatCompactNumber(number: Long): String {
    return when {
        number >= 1_000_000 -> DecimalFormat("#,##0.#").format(number / 1_000_000.0) + "M"
        number >= 1_000 -> DecimalFormat("#,##0.#").format(number / 1_000.0) + "K"
        else -> number.toString()
    }
}
