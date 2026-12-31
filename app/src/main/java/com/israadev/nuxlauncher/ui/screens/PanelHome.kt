package com.israadev.nuxlauncher.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import com.israadev.nuxlauncher.ui.components.snowCap
import com.israadev.nuxlauncher.ui.theme.AmberGlassKind
import com.israadev.nuxlauncher.ui.theme.amberGlass
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.israadev.nuxlauncher.core.account.AccountManager
import com.israadev.nuxlauncher.core.instance.InstanceManager
import com.israadev.nuxlauncher.core.forge.ForgeFlavor
import com.israadev.nuxlauncher.core.launch.GameLauncher
import com.israadev.nuxlauncher.core.models.Instance
import com.israadev.nuxlauncher.core.models.UserAccount
import com.israadev.nuxlauncher.core.panel.PanelItem
import com.israadev.nuxlauncher.core.panel.PanelLayout
import com.israadev.nuxlauncher.core.panel.PanelPlacement
import com.israadev.nuxlauncher.core.panel.PanelRect
import com.israadev.nuxlauncher.core.settings.SettingsManager
import com.israadev.nuxlauncher.ui.components.HomeInfo
import com.israadev.nuxlauncher.ui.components.NametagStyle
import com.israadev.nuxlauncher.ui.components.amberEnter
import com.israadev.nuxlauncher.ui.components.amberPress
import com.israadev.nuxlauncher.ui.components.clickable
import com.israadev.nuxlauncher.ui.i18n.Text
import com.israadev.nuxlauncher.ui.i18n.Tr
import com.israadev.nuxlauncher.core.renderer.NuxRendererRegistry
import com.israadev.nuxlauncher.core.renderer.NuxRendererPluginManager
import com.israadev.nuxlauncher.ui.dialogs.NuxRendererPickerDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.israadev.nuxlauncher.ui.dialogs.NuxWardrobeDialog
import com.israadev.nuxlauncher.ui.theme.AmberUi
import com.israadev.nuxlauncher.ui.theme.NuxColors
import androidx.compose.foundation.clickable as scrimClickable
import kotlin.math.roundToInt

/*
 * Home gaya Panel: karakter (skin akun aktif) besar di kiri, kartu menu kaca Amber yang miring berperspektif dan
 * berjarak di kanan. Sisanya (Pengaturan, Tentang, status, akun) kecil di sudut supaya wallpaper tetap lega.
 * Tombolnya hanya yang sudah ada di Home Default. Satu-satunya yang bergerak sendiri adalah karakternya ([LivingSkin]).
 * Karakter dan kartu menu bisa dipindah dan diubah ukurannya ([PanelEditor]); tanpa diubah, susunannya sama persis.
 */

private val CardShape = RoundedCornerShape(22.dp)
private val TileShape = RoundedCornerShape(18.dp)

/** Kemiringan kartu: sisi kiri menjauh. Titik tumpu dekat sudut kanan atas, jadi baris bawah paling terlihat miring. */
private const val PANEL_TILT_DEG = -11f

/** Tinggi tumpukan kartu (PLAY 106 + jarak 14 + ubin 70 + jarak 14 + strip 46). */
private const val CLUSTER_HEIGHT_DP = 250

/** Jarak garis grid saat mengatur tata letak. */
internal const val PANEL_GRID_DP = 16f

@Composable
internal fun PanelHome(
    instance: Instance?,
    isReady: Boolean,
    account: UserAccount?,
    showSkin: Boolean,
    showNametag: Boolean,
    nametagStyle: NametagStyle,
    skinScale: Float,
    rendererLabel: String,
    onOpenAbout: () -> Unit,
    onPickInstance: () -> Unit,
    onPlay: () -> Unit,
    onCreateInstance: () -> Unit,
    onEditInstance: () -> Unit,
    onNavigate: (String) -> Unit,
    startInset: Dp,
    endInset: Dp,
    editing: Boolean,
    onEditingDone: () -> Unit,
    onStartEditing: () -> Unit,
    onPlayInstance: (Instance) -> Unit,
    onBrowse: (String) -> Unit,
    onChangeWallpaper: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val accounts by AccountManager.accounts.collectAsState()
    val launching by GameLauncher.busy.collectAsState()
    val freeRamMb = rememberFreeRamMb()

    var accountMenuOpen by remember { mutableStateOf(false) }
    var showAddAccount by remember { mutableStateOf(false) }
    var accountToDelete by remember { mutableStateOf<UserAccount?>(null) }
    BackHandler(enabled = accountMenuOpen) { accountMenuOpen = false }

    // Posisi jari di mana pun di layar, supaya kepala karakter mengikutinya. Hanya mengamati: sentuhan tidak dimakan.
    val finger = remember { mutableStateOf<Offset?>(null) }
    var panelOrigin by remember { mutableStateOf(Offset.Zero) }

    val settings by SettingsManager.settings.collectAsState()
    val tilt = settings.panelTilt
    val grid = settings.panelGrid
    // Salinan kerja: berubah terus selama digeser, baru disimpan saat jari diangkat
    var layout by remember { mutableStateOf(settings.panelLayout) }
    LaunchedEffect(settings.panelLayout) { layout = settings.panelLayout }
    var selected by remember { mutableStateOf<String?>(null) }
    val instances by InstanceManager.instances.collectAsState()
    var showWardrobe by remember { mutableStateOf(false) }
    var showRenderers by remember { mutableStateOf(false) }
    // Ukuran nyata pil status dan akun (lebarnya ikut isinya), untuk bingkai di mode atur
    val measured = remember { mutableStateMapOf<String, PanelRect>() }
    fun saveLayout() {
        SettingsManager.updateSettings(context, SettingsManager.settings.value.copy(panelLayout = layout))
    }
    fun finishEditing() {
        saveLayout()
        selected = null
        onEditingDone()
    }
    BackHandler(enabled = editing) { finishEditing() }

    fun runAction(action: PanelAction) {
        when (action) {
            PanelAction.WARDROBE ->
                if (account != null) showWardrobe = true else showAddAccount = true
            PanelAction.RENDERER -> showRenderers = true
            PanelAction.NEW_INSTANCE -> onCreateInstance()
            PanelAction.CONTENT -> onNavigate("instance_content")
            PanelAction.FOLDER -> instance?.let { InstanceManager.openInstanceFolder(context, it) }
            PanelAction.RESOURCE_PACKS -> onBrowse("resourcepacks")
            PanelAction.SHADERS -> onBrowse("shaderpacks")
            PanelAction.CONTROLS -> onNavigate("gui_editor")
            PanelAction.WALLPAPER -> onChangeWallpaper()
            PanelAction.EFFECTS -> SettingsManager.updateSettings(
                context, settings.copy(snowEnabled = !settings.snowEnabled)
            )
            PanelAction.LAYOUT -> onStartEditing()
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .onGloballyPositioned { panelOrigin = it.positionInRoot() }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val touch = event.changes.firstOrNull { it.pressed }
                        finger.value = touch?.position?.plus(panelOrigin)
                    }
                }
            }
    ) {
        val usable = maxWidth - startInset - endInset
        val clusterWidth = (usable * 0.42f).coerceIn(280.dp, 360.dp)
        // Karena miring, lebar yang terlihat lebih kecil dari lebar tata letaknya
        val stageWidth = usable - clusterWidth * 0.9f - 20.dp
        // Skala UI besar membuat tinggi rancangan pendek: kartu diperkecil supaya tidak menabrak pil status
        val fit = ((maxHeight - 66.dp) / CLUSTER_HEIGHT_DP.dp).coerceIn(0.7f, 1f)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to NuxColors.Ink.copy(alpha = 0.22f),
                        0.25f to Color.Transparent,
                        0.65f to Color.Transparent,
                        1f to NuxColors.Ink.copy(alpha = 0.50f)
                    )
                )
        )

        // Tempat bawaan tiap elemen (dalam dp), sama dengan susunan sebelum bisa diatur
        val screenWidth = maxWidth.value
        val screenHeight = maxHeight.value
        val cluster = clusterWidth.value
        val clusterRight = screenWidth - endInset.value - 20f
        val clusterLeft = clusterRight - cluster * fit
        val clusterTop = screenHeight / 2f + 8f - CLUSTER_HEIGHT_DP / 2f * fit
        fun inCluster(x: Float, y: Float, width: Float, height: Float) =
            PanelRect(clusterLeft + x * fit, clusterTop + y * fit, width * fit, height * fit)
        val accountsWidth = (cluster - 14f) / 2.35f
        val switchWidth = (cluster * 0.86f - 8f) * 1.3f / 2.3f
        val stripDefault = inCluster(cluster * 0.14f, 204f, cluster * 0.86f, 46f)

        // Karakter: ukuran figur Home (50-130%) tetap berlaku, lalu dikali ukuran dari mode atur tata letak
        val figureHeight = (screenHeight - 64f) * (0.5f + 0.5f * skinScale)
        val figureWidth = minOf(stageWidth.value, figureHeight * 0.6f)

        val defaults = mapOf(
            PanelItem.CHARACTER to PanelRect(
                left = startInset.value + (stageWidth.value - figureWidth) / 2f,
                top = maxOf(8f, screenHeight - 24f - figureHeight),
                width = figureWidth,
                height = figureHeight
            ),
            PanelItem.PLAY to inCluster(0f, 0f, cluster, 106f),
            PanelItem.ACCOUNTS to inCluster(0f, 120f, accountsWidth, 70f),
            PanelItem.MODS to inCluster(accountsWidth + 14f, 120f, cluster - 14f - accountsWidth, 70f),
            PanelItem.SWITCH to inCluster(cluster * 0.14f, 204f, switchWidth, 46f),
            PanelItem.EDIT to inCluster(
                cluster * 0.14f + switchWidth + 8f, 204f, cluster * 0.86f - 8f - switchWidth, 46f
            ),
            PanelItem.SETTINGS to PanelRect(startInset.value + 18f, 14f, 42f, 42f),
            PanelItem.ABOUT to PanelRect(startInset.value + 70f, 14f, 42f, 42f)
        )

        fun look(item: PanelItem) = PanelLayout.placement(layout, item.id)
        fun shown(item: PanelItem) = !look(item).hidden
        fun rectOf(item: PanelItem) =
            PanelLayout.resolve(layout, item, defaults.getValue(item), screenWidth, screenHeight)

        val showCharacter = showSkin && account != null && shown(PanelItem.CHARACTER)
        // Ganti instance dan Ubah menyatu dalam satu pil selama keduanya belum disentuh
        val joinedStrip = !editing &&
            layout.none { it.id == PanelItem.SWITCH.id || it.id == PanelItem.EDIT.id }

        // Tombol tambahan yang fungsinya masih ada (instance yang sudah dihapus dilewati)
        val addedButtons = PanelLayout.added(layout).mapNotNull { placement ->
            val action = PanelAction.values().firstOrNull { it.id == placement.id }
            val target = instances.firstOrNull { PanelItem.PLAY_PREFIX + it.id == placement.id }
            val label = action?.label ?: target?.name ?: return@mapNotNull null
            val item = PanelItem(placement.id, label)
            val default = PanelRect(
                (screenWidth - PanelLayout.ADDED_WIDTH) / 2f, (screenHeight - PanelLayout.ADDED_HEIGHT) / 2f,
                PanelLayout.ADDED_WIDTH, PanelLayout.ADDED_HEIGHT
            )
            AddedButton(
                item = item,
                icon = action?.icon ?: Icons.Default.PlayArrow,
                rect = PanelLayout.resolve(layout, item, default, screenWidth, screenHeight),
                enabled = action == null ||
                    (action != PanelAction.CONTENT && action != PanelAction.FOLDER) || instance != null,
                onClick = {
                    if (action != null) runAction(action) else if (target != null) onPlayInstance(target)
                }
            )
        }

        // Karakter hidup: ketuk, geser untuk memutar, dan kepalanya mengikuti jari
        if (showCharacter && account != null) {
            val opacity = PanelLayout.alphaOf(layout, PanelItem.CHARACTER)
            LivingSkin(
                account = account,
                finger = finger,
                cheering = launching,
                instanceKey = instance?.id,
                modifier = Modifier.panelPlace(rectOf(PanelItem.CHARACTER)).graphicsLayer { alpha = opacity },
                nametag = if (showNametag) account.username else null,
                nametagStyle = nametagStyle
            )
        }

        // Kartu menu miring mengelilingi satu titik yang sama, jadi di tempat bawaan terlihat sebagai satu bidang,
        // dan bentuknya tidak berubah walau dipindah.
        val pivotX = clusterRight
        val pivotY = clusterTop + CLUSTER_HEIGHT_DP * 0.15f * fit

        @Composable
        fun Element(
            item: PanelItem?,
            rect: PanelRect,
            default: PanelRect,
            tilted: Boolean,
            content: @Composable () -> Unit
        ) {
            val contentScale = (if (tilted) fit else 1f) *
                (if (item == null) 1f else PanelLayout.scaleOf(layout, item))
            val opacity = if (item == null) 1f else PanelLayout.alphaOf(layout, item)
            val base = LocalDensity.current
            Box(
                modifier = Modifier
                    .panelPlace(rect)
                    .amberEnter(delayMs = 60, riseDp = 14.dp)
                    .graphicsLayer {
                        alpha = opacity
                        compositingStrategy = CompositingStrategy.ModulateAlpha
                        if (tilted && tilt) {
                            rotationY = PANEL_TILT_DEG
                            cameraDistance = 10f * density * contentScale
                            transformOrigin = TransformOrigin(
                                (pivotX - default.left) / default.width,
                                (pivotY - default.top) / default.height
                            )
                        }
                    }
            ) {
                // Ukuran diubah lewat kerapatan layar, jadi teks dan kaca tetap tajam dan area sentuh ikut membesar
                CompositionLocalProvider(
                    LocalDensity provides Density(base.density * contentScale, base.fontScale),
                    content = content
                )
            }
        }

        /** Kartu bawaan: tampilan aslinya selama gayanya belum diubah, selain itu tombol kustom. */
        @Composable
        fun BuiltIn(
            item: PanelItem,
            icon: ImageVector,
            tilted: Boolean,
            enabled: Boolean,
            defaultShape: String,
            defaultContent: String,
            onClick: () -> Unit,
            original: @Composable () -> Unit
        ) {
            if (!shown(item)) return
            val appearance = look(item)
            Element(item, rectOf(item), defaults.getValue(item), tilted) {
                if (appearance.styled) {
                    PanelButton(item.label, icon, appearance, enabled, defaultShape, defaultContent, onClick)
                } else {
                    original()
                }
            }
        }

        Element(PanelItem.PLAY, rectOf(PanelItem.PLAY), defaults.getValue(PanelItem.PLAY), true) {
            PlayCard(
                instance = instance,
                isReady = isReady,
                launching = launching,
                onClick = if (instance != null) onPlay else onCreateInstance,
                colorKey = look(PanelItem.PLAY).color,
                modifier = Modifier.fillMaxSize()
            )
        }
        BuiltIn(
            PanelItem.ACCOUNTS, Icons.Outlined.Person, true, true, "round", "both", { onNavigate("accounts") }
        ) {
            GlassTile("Akun", Icons.Outlined.Person, Modifier.fillMaxSize()) { onNavigate("accounts") }
        }
        BuiltIn(
            PanelItem.MODS, Icons.Outlined.FileDownload, true, true, "round", "both", { onNavigate("mods") }
        ) {
            GlassTile("Mod", Icons.Outlined.FileDownload, Modifier.fillMaxSize()) { onNavigate("mods") }
        }
        if (joinedStrip) {
            Element(null, stripDefault, stripDefault, true) {
                StripPill(enabled = instance != null) {
                    StripItem(
                        "Ganti instance", Icons.Outlined.SwapHoriz, instance != null,
                        Modifier.weight(1.3f), onPickInstance
                    )
                    Box(modifier = Modifier.width(1.dp).height(22.dp).background(Color.White.copy(alpha = 0.25f)))
                    StripItem("Ubah", Icons.Outlined.Edit, instance != null, Modifier.weight(1f), onEditInstance)
                }
            }
        } else {
            BuiltIn(
                PanelItem.SWITCH, Icons.Outlined.SwapHoriz, true, instance != null, "pill", "both", onPickInstance
            ) {
                StripPill(enabled = instance != null) {
                    StripItem(
                        "Ganti instance", Icons.Outlined.SwapHoriz, instance != null,
                        Modifier.weight(1f), onPickInstance
                    )
                }
            }
            BuiltIn(
                PanelItem.EDIT, Icons.Outlined.Edit, true, instance != null, "pill", "both", onEditInstance
            ) {
                StripPill(enabled = instance != null) {
                    StripItem("Ubah", Icons.Outlined.Edit, instance != null, Modifier.weight(1f), onEditInstance)
                }
            }
        }

        for (button in addedButtons) {
            key(button.item.id) {
                Element(button.item, button.rect, button.rect, false) {
                    PanelButton(
                        button.item.label, button.icon, look(button.item), button.enabled,
                        onClick = button.onClick
                    )
                }
            }
        }

        // Status (bukan tombol), bawaan di kanan atas
        if (shown(PanelItem.STATUS)) {
            Floating(
                look = look(PanelItem.STATUS),
                scale = PanelLayout.scaleOf(layout, PanelItem.STATUS),
                opacity = PanelLayout.alphaOf(layout, PanelItem.STATUS),
                anchor = Modifier.align(Alignment.TopEnd).padding(end = endInset + 18.dp, top = 16.dp),
                screenWidth = screenWidth,
                screenHeight = screenHeight,
                panelOrigin = panelOrigin,
                onMeasured = { if (measured[PanelItem.STATUS.id] != it) measured[PanelItem.STATUS.id] = it }
            ) {
                StatusPill(freeRamMb, rendererLabel)
            }
        }

        // Akun aktif (ketuk = menu akun cepat), bawaan di kiri bawah
        if (shown(PanelItem.ACCOUNT)) {
            Floating(
                look = look(PanelItem.ACCOUNT),
                scale = PanelLayout.scaleOf(layout, PanelItem.ACCOUNT),
                opacity = PanelLayout.alphaOf(layout, PanelItem.ACCOUNT),
                anchor = Modifier.align(Alignment.BottomStart).padding(start = startInset + 18.dp, bottom = 16.dp),
                screenWidth = screenWidth,
                screenHeight = screenHeight,
                panelOrigin = panelOrigin,
                onMeasured = { if (measured[PanelItem.ACCOUNT.id] != it) measured[PanelItem.ACCOUNT.id] = it }
            ) {
                AccountPill(account) {
                    if (accounts.isEmpty()) showAddAccount = true else accountMenuOpen = !accountMenuOpen
                }
            }
        }

        // Paling atas, supaya tidak pernah tertutup tombol lain
        BuiltIn(
            PanelItem.ABOUT, Icons.Outlined.Info, false, true, "pill", "icon", onOpenAbout
        ) {
            RoundButton(Icons.Outlined.Info, "Tentang & Lisensi", onOpenAbout)
        }
        BuiltIn(
            PanelItem.SETTINGS, Icons.Outlined.Tune, false, true, "pill", "icon", { onNavigate("settings") }
        ) {
            RoundButton(Icons.Outlined.Tune, "Pengaturan") { onNavigate("settings") }
        }

        if (accountMenuOpen) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .scrimClickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { accountMenuOpen = false }
            )
            HomeAccountMenu(
                accounts = accounts,
                currentAccountId = account?.id,
                onSelect = { picked ->
                    AccountManager.selectAccount(picked)
                    accountMenuOpen = false
                },
                onDelete = { accountToDelete = it },
                onAdd = {
                    accountMenuOpen = false
                    showAddAccount = true
                },
                modifier = (
                    if (look(PanelItem.ACCOUNT).moved) Modifier.align(Alignment.Center)
                    else Modifier.align(Alignment.BottomStart).padding(start = startInset + 18.dp, bottom = 80.dp)
                    ).width(280.dp)
            )
        }

        if (editing) {
            // Urutan sama dengan gambarnya: yang paling atas paling belakang di daftar
            val handles = buildList {
                if (showCharacter) add(PanelHandle(PanelItem.CHARACTER, rectOf(PanelItem.CHARACTER)))
                listOf(PanelItem.PLAY, PanelItem.ACCOUNTS, PanelItem.MODS, PanelItem.SWITCH, PanelItem.EDIT)
                    .filter { shown(it) }
                    .forEach { add(PanelHandle(it, rectOf(it))) }
                addedButtons.forEach { add(PanelHandle(it.item, it.rect)) }
                listOf(PanelItem.STATUS, PanelItem.ACCOUNT).filter { shown(it) }.forEach { item ->
                    measured[item.id]?.let { add(PanelHandle(item, it)) }
                }
                listOf(PanelItem.ABOUT, PanelItem.SETTINGS).filter { shown(it) }
                    .forEach { add(PanelHandle(it, rectOf(it))) }
            }
            val current = handles.firstOrNull { it.item.id == selected }?.item
            // Bisa ditambahkan: yang disembunyikan, lalu fungsi dan instance yang belum terpasang
            val addable = buildList {
                PanelItem.BUILT_IN.filter { !shown(it) }
                    .forEach { add(PanelAddable(it.id, it.label, hidden = true)) }
                val present = addedButtons.map { it.item.id }.toSet()
                PanelAction.values().filter { it.id !in present }
                    .forEach { add(PanelAddable(it.id, it.label)) }
                instances.sortedByDescending { it.pinned }.forEach {
                    val id = PanelItem.PLAY_PREFIX + it.id
                    if (id !in present) add(PanelAddable(id, it.name, instance = true))
                }
            }
            fun change(next: List<PanelPlacement>) {
                layout = next
                saveLayout()
            }
            PanelEditor(
                handles = handles,
                selected = current,
                look = current?.let { look(it) },
                layout = layout,
                addable = addable,
                onSelect = { selected = it?.id },
                tilt = tilt,
                grid = grid,
                screenWidth = screenWidth,
                screenHeight = screenHeight,
                onMove = { item, size, x, y ->
                    layout = PanelLayout.move(
                        layout, item, size, x, y, screenWidth, screenHeight, if (grid) PANEL_GRID_DP else 0f
                    )
                },
                onMoveEnd = { saveLayout() },
                onChange = { edit -> current?.let { change(PanelLayout.update(layout, it.id, edit)) } },
                onRemove = {
                    current?.let { item ->
                        change(
                            if (item.isAdded) PanelLayout.remove(layout, item.id)
                            else PanelLayout.update(layout, item.id) { it.copy(hidden = true) }
                        )
                        selected = null
                    }
                },
                onResetItem = { current?.let { change(PanelLayout.reset(layout, it)) } },
                onAdd = { entry ->
                    change(
                        if (entry.hidden) PanelLayout.update(layout, entry.id) { it.copy(hidden = false) }
                        else PanelLayout.add(layout, entry.id, handles.map { it.rect }, screenWidth, screenHeight)
                    )
                    selected = entry.id
                },
                onToggleTilt = {
                    SettingsManager.updateSettings(context, SettingsManager.settings.value.copy(panelTilt = !tilt))
                },
                onToggleGrid = {
                    SettingsManager.updateSettings(context, SettingsManager.settings.value.copy(panelGrid = !grid))
                },
                presets = settings.panelPresets,
                onPresetsChange = {
                    SettingsManager.updateSettings(context, SettingsManager.settings.value.copy(panelPresets = it))
                },
                onUsePreset = { preset ->
                    layout = preset.layout
                    selected = null
                    SettingsManager.updateSettings(
                        context,
                        SettingsManager.settings.value.copy(panelLayout = preset.layout, panelTilt = preset.tilt)
                    )
                },
                onReset = {
                    change(emptyList())
                    selected = null
                },
                onDone = { finishEditing() }
            )
        }
    }

    val wardrobeAccount = account
    if (showWardrobe && wardrobeAccount != null) {
        NuxWardrobeDialog(
            account = wardrobeAccount,
            onDismissRequest = { showWardrobe = false },
            onSaved = { showWardrobe = false }
        )
    }
    if (showRenderers) {
        PanelRendererPicker(
            selectedRenderer = settings.selectedRenderer,
            instanceHasOwn = !instance?.overrideRenderer.isNullOrBlank(),
            onOpenSettings = {
                showRenderers = false
                onNavigate("settings")
            },
            onDismiss = { showRenderers = false }
        )
    }

    if (showAddAccount) {
        AddAccountModal(
            onDismiss = { showAddAccount = false },
            onAccountAdded = { newAcc ->
                AccountManager.addAccount(context, newAcc)
                Toast.makeText(context, "Akun ${newAcc.username} berhasil ditambahkan!", Toast.LENGTH_SHORT).show()
                showAddAccount = false
            }
        )
    }
    accountToDelete?.let { target ->
        DeleteAccountDialog(target = target, onDismiss = { accountToDelete = null })
    }
}

/** Letakkan elemen di [rect] (dp, dari kiri atas Home), boleh lebih besar dari ruang yang tersisa. */
internal fun Modifier.panelPlace(rect: PanelRect): Modifier = this
    .offset(x = rect.left.dp, y = rect.top.dp)
    .wrapContentSize(Alignment.TopStart, unbounded = true)
    .size(width = rect.width.dp, height = rect.height.dp)

private class AddedButton(
    val item: PanelItem,
    val icon: ImageVector,
    val rect: PanelRect,
    val enabled: Boolean,
    val onClick: () -> Unit
)

/** Letakkan pusat isi di ([x], [y]) dp, apa pun ukurannya, tetap di dalam layar. */
private fun Modifier.centerAt(x: Float, y: Float): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(Constraints())
    layout(constraints.maxWidth, constraints.maxHeight) {
        val left = x.dp.toPx() - placeable.width / 2f
        val top = y.dp.toPx() - placeable.height / 2f
        placeable.place(
            left.roundToInt().coerceIn(0, maxOf(0, constraints.maxWidth - placeable.width)),
            top.roundToInt().coerceIn(0, maxOf(0, constraints.maxHeight - placeable.height))
        )
    }
}

/** Pil yang lebarnya ikut isinya: di sudut bawaannya, atau berpusat di tempat pilihan pengguna. */
@Composable
private fun Floating(
    look: PanelPlacement,
    scale: Float,
    opacity: Float,
    anchor: Modifier,
    screenWidth: Float,
    screenHeight: Float,
    panelOrigin: Offset,
    onMeasured: (PanelRect) -> Unit,
    content: @Composable () -> Unit
) {
    val base = LocalDensity.current
    val place = if (look.moved) Modifier.centerAt(look.x * screenWidth, look.y * screenHeight) else anchor
    Box(
        modifier = place
            .onGloballyPositioned {
                val at = it.positionInRoot()
                onMeasured(
                    PanelRect(
                        (at.x - panelOrigin.x) / base.density, (at.y - panelOrigin.y) / base.density,
                        it.size.width / base.density, it.size.height / base.density
                    )
                )
            }
            .graphicsLayer {
                alpha = opacity
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }
    ) {
        CompositionLocalProvider(
            LocalDensity provides Density(base.density * scale, base.fontScale),
            content = content
        )
    }
}

@Composable
private fun StatusPill(freeRamMb: Int, rendererLabel: String) {
    Row(
        modifier = Modifier
            .height(30.dp)
            .clip(CircleShape)
            .amberGlass(CircleShape, AmberGlassKind.Home)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val ramColor = when (HomeInfo.ramLevel(freeRamMb)) {
            2 -> AmberUi.AccentSoft
            1 -> NuxColors.Amber
            else -> NuxColors.ErrorRed
        }
        Box(modifier = Modifier.size(7.dp).background(ramColor, CircleShape))
        Text(
            text = HomeInfo.ramText(freeRamMb),
            color = AmberUi.Text,
            fontSize = 12.sp,
            maxLines = 1,
            modifier = Modifier.padding(start = 8.dp)
        )
        Box(
            modifier = Modifier
                .padding(horizontal = 10.dp)
                .width(1.dp)
                .height(12.dp)
                .background(Color.White.copy(alpha = 0.30f))
        )
        Text(text = "Renderer $rendererLabel", color = AmberUi.Text, fontSize = 12.sp, maxLines = 1)
    }
}

@Composable
private fun AccountPill(account: UserAccount?, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .height(56.dp)
            .amberPress()
            .clip(CircleShape)
            .amberGlass(CircleShape, AmberGlassKind.Home)
            .clickable { onClick() }
            .padding(start = 5.dp, end = 20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .border(2.dp, AmberUi.AccentSoft, CircleShape)
                .padding(3.dp),
            contentAlignment = Alignment.Center
        ) {
            if (account != null) {
                NuxAccountAvatar(account = account, modifier = Modifier.fillMaxSize().clip(CircleShape))
            } else {
                Icon(Icons.Default.Add, null, tint = AmberUi.Text, modifier = Modifier.size(24.dp))
            }
        }
        Column(modifier = Modifier.padding(start = 11.dp)) {
            Text(
                text = account?.username ?: "Tambah akun",
                color = AmberUi.Text,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 150.dp)
            )
            if (account != null) {
                Text(
                    text = homeAccountTypeLabel(account.safeAccountType),
                    color = AmberUi.TextDim,
                    fontSize = 11.sp,
                    maxLines = 1
                )
            }
        }
    }
}

/** Pemilih renderer langsung dari Home; pengaturan rinci tiap renderer tetap di Pengaturan. */
@Composable
private fun PanelRendererPicker(
    selectedRenderer: String,
    instanceHasOwn: Boolean,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            try { NuxRendererPluginManager.scanPlugins(context) } catch (_: Throwable) {}
        }
        tick++
    }
    val renderers = remember(tick) { NuxRendererRegistry.availableRenderers }
    val picked = remember(selectedRenderer, tick) { NuxRendererRegistry.findRendererById(selectedRenderer).id }
    NuxRendererPickerDialog(
        renderers = renderers,
        selectedId = picked,
        onSelect = { renderer ->
            SettingsManager.updateSettings(
                context, SettingsManager.settings.value.copy(selectedRenderer = renderer.id)
            )
            val note = if (instanceHasOwn) " (instance ini memakai renderer sendiri)" else ""
            Toast.makeText(context, "Renderer diubah ke: ${renderer.displayName}$note", Toast.LENGTH_SHORT).show()
            onDismiss()
        },
        onConfigure = { onOpenSettings() },
        onDismiss = onDismiss
    )
}

@Composable
private fun StripPill(enabled: Boolean, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .alpha(if (enabled) 1f else 0.55f)
            .clip(CircleShape)
            .amberGlass(CircleShape, AmberGlassKind.Home),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

@Composable
private fun RoundButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .amberPress()
            .clip(CircleShape)
            .amberGlass(CircleShape, AmberGlassKind.Home)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, Tr.t(description), tint = AmberUi.Text, modifier = Modifier.size(21.dp))
    }
}

/** Kartu utama warna aksen: kotak versi di kiri, PLAY / UNDUH / TAMBAH di kanan. Menekan = turun. */
@Composable
private fun PlayCard(
    instance: Instance?,
    isReady: Boolean,
    launching: Boolean,
    onClick: () -> Unit,
    colorKey: String,
    modifier: Modifier = Modifier
) {
    val custom = panelColor(colorKey)
    val ink = if (custom != null) panelInk(colorKey) else Color.White
    val face = if (custom != null) Modifier.background(custom, CardShape) else
        Modifier.background(AmberUi.AccentBrush).border(1.5.dp, AmberUi.AccentEdge, CardShape)
    val depth = if (custom != null) lerp(custom, Color.Black, 0.45f) else AmberUi.AccentDeep
    val label = when {
        instance == null -> "TAMBAH"
        launching -> "MEMUAT"
        isReady -> "PLAY"
        else -> "UNDUH"
    }
    val icon = when {
        instance == null -> Icons.Default.Add
        isReady -> Icons.Default.PlayArrow
        else -> Icons.Default.Download
    }
    val enabled = instance == null || !launching
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val lift by animateDpAsState(if (pressed && enabled) 0.dp else 6.dp, label = "panelPlayLift")

    Box(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.65f)
            .clickable(enabled = enabled, interactionSource = interaction, indication = null) { onClick() }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 6.dp)
                .background(depth, CardShape)
        )
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 6.dp)
                .offset(y = 6.dp - lift)
                .snowCap(cornerRadius = 22.dp, depth = 8.dp, seed = 2)
                .clip(CardShape)
                .then(face)
        ) {
            Column(
                modifier = Modifier
                    .width(92.dp)
                    .fillMaxHeight()
                    .background(Color.Black.copy(alpha = 0.28f))
                    .padding(horizontal = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                if (instance != null) {
                    Text(
                        text = instance.mcVersion,
                        color = ink,
                        fontWeight = FontWeight.Bold,
                        fontSize = if (instance.mcVersion.length > 6) 17.sp else 26.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = ForgeFlavor.label(instance.loader),
                        color = if (custom != null) ink else AmberUi.AccentSoft,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    Icon(Icons.Default.Add, null, tint = ink, modifier = Modifier.size(34.dp))
                }
            }
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = ink.copy(alpha = 0.12f),
                    modifier = Modifier.align(Alignment.CenterEnd).offset(x = 8.dp).size(84.dp)
                )
                Column(modifier = Modifier.align(Alignment.CenterStart).padding(start = 18.dp, end = 10.dp)) {
                    Text(
                        text = label,
                        color = ink,
                        fontWeight = FontWeight.Bold,
                        fontSize = 34.sp,
                        lineHeight = 40.sp,
                        letterSpacing = 3.sp,
                        maxLines = 1
                    )
                    Text(
                        text = instance?.name ?: "Belum ada instance",
                        color = ink.copy(alpha = 0.82f),
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/** Ubin kaca: judul, garis aksen kecil, dan ikon besar samar sebagai hiasan. */
@Composable
private fun GlassTile(title: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .amberPress()
            .clip(TileShape)
            .amberGlass(TileShape, AmberGlassKind.Home)
            .clickable { onClick() }
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = AmberUi.Text.copy(alpha = 0.13f),
            modifier = Modifier.align(Alignment.CenterEnd).offset(x = 6.dp).size(58.dp)
        )
        Text(
            text = title,
            color = AmberUi.Text,
            fontWeight = FontWeight.SemiBold,
            fontSize = 21.sp,
            maxLines = 1,
            modifier = Modifier.align(Alignment.TopStart).padding(start = 16.dp, top = 17.dp)
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 16.dp, bottom = 12.dp)
                .size(width = 26.dp, height = 3.dp)
                .background(AmberUi.AccentSoft, CircleShape)
        )
    }
}

@Composable
private fun StripItem(
    label: String,
    icon: ImageVector,
    enabled: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxHeight()
            .amberPress(enabled = enabled)
            .clickable(enabled = enabled) { onClick() },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = AmberUi.Text, modifier = Modifier.size(17.dp))
        Text(
            text = label,
            color = AmberUi.Text,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 8.dp)
        )
    }
}
