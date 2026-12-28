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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.israadev.nuxlauncher.core.account.AccountManager
import com.israadev.nuxlauncher.core.forge.ForgeFlavor
import com.israadev.nuxlauncher.core.launch.GameLauncher
import com.israadev.nuxlauncher.core.models.Instance
import com.israadev.nuxlauncher.core.models.UserAccount
import com.israadev.nuxlauncher.core.panel.PanelItem
import com.israadev.nuxlauncher.core.panel.PanelLayout
import com.israadev.nuxlauncher.core.panel.PanelRect
import com.israadev.nuxlauncher.core.settings.SettingsManager
import com.israadev.nuxlauncher.ui.components.HomeInfo
import com.israadev.nuxlauncher.ui.components.amberEnter
import com.israadev.nuxlauncher.ui.components.amberPress
import com.israadev.nuxlauncher.ui.components.clickable
import com.israadev.nuxlauncher.ui.i18n.Text
import com.israadev.nuxlauncher.ui.i18n.Tr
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
    var selected by remember { mutableStateOf<PanelItem?>(null) }
    fun saveLayout() {
        SettingsManager.updateSettings(context, SettingsManager.settings.value.copy(panelLayout = layout))
    }
    fun finishEditing() {
        saveLayout()
        selected = null
        onEditingDone()
    }
    BackHandler(enabled = editing) { finishEditing() }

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
        val playDefault = inCluster(0f, 0f, cluster, 106f)
        val accountsDefault = inCluster(0f, 120f, accountsWidth, 70f)
        val modsDefault = inCluster(accountsWidth + 14f, 120f, cluster - 14f - accountsWidth, 70f)
        val stripDefault = inCluster(cluster * 0.14f, 204f, cluster * 0.86f, 46f)
        val switchDefault = inCluster(cluster * 0.14f, 204f, switchWidth, 46f)
        val editDefault = inCluster(cluster * 0.14f + switchWidth + 8f, 204f, cluster * 0.86f - 8f - switchWidth, 46f)

        // Karakter: ukuran figur Home (50-130%) tetap berlaku, lalu dikali ukuran dari mode atur tata letak
        val figureHeight = (screenHeight - 64f) * (0.5f + 0.5f * skinScale)
        val figureWidth = minOf(stageWidth.value, figureHeight * 0.6f)
        val characterDefault = PanelRect(
            left = startInset.value + (stageWidth.value - figureWidth) / 2f,
            top = maxOf(8f, screenHeight - 24f - figureHeight),
            width = figureWidth,
            height = figureHeight
        )

        fun rectOf(item: PanelItem, default: PanelRect) =
            PanelLayout.resolve(layout, item, default, screenWidth, screenHeight)

        val showCharacter = showSkin && account != null
        val characterRect = rectOf(PanelItem.CHARACTER, characterDefault)
        val playRect = rectOf(PanelItem.PLAY, playDefault)
        val accountsRect = rectOf(PanelItem.ACCOUNTS, accountsDefault)
        val modsRect = rectOf(PanelItem.MODS, modsDefault)
        val switchRect = rectOf(PanelItem.SWITCH, switchDefault)
        val editRect = rectOf(PanelItem.EDIT, editDefault)
        // Ganti instance dan Ubah menyatu dalam satu pil selama keduanya masih di tempat bawaan
        val joinedStrip = !editing &&
            !PanelLayout.isCustom(layout, PanelItem.SWITCH) && !PanelLayout.isCustom(layout, PanelItem.EDIT)

        // Karakter hidup: ketuk, geser untuk memutar, dan kepalanya mengikuti jari
        if (showCharacter && account != null) {
            LivingSkin(
                account = account,
                finger = finger,
                cheering = launching,
                instanceKey = instance?.id,
                modifier = Modifier.panelPlace(characterRect)
            )
        }

        // Kartu menu. Semua miring mengelilingi titik yang sama, jadi di tempat bawaan terlihat sebagai satu bidang,
        // dan bentuknya tidak berubah walau dipindah.
        val pivotX = clusterRight
        val pivotY = clusterTop + CLUSTER_HEIGHT_DP * 0.15f * fit

        @Composable
        fun Card(item: PanelItem?, rect: PanelRect, default: PanelRect, content: @Composable () -> Unit) {
            val contentScale = fit * if (item == null) 1f else PanelLayout.scaleOf(layout, item)
            val base = LocalDensity.current
            Box(
                modifier = Modifier
                    .panelPlace(rect)
                    .amberEnter(delayMs = 60, riseDp = 14.dp)
                    .graphicsLayer {
                        if (tilt) {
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

        Card(PanelItem.PLAY, playRect, playDefault) {
            PlayCard(
                instance = instance,
                isReady = isReady,
                launching = launching,
                onClick = if (instance != null) onPlay else onCreateInstance,
                modifier = Modifier.fillMaxSize()
            )
        }
        Card(PanelItem.ACCOUNTS, accountsRect, accountsDefault) {
            GlassTile("Akun", Icons.Outlined.Person, Modifier.fillMaxSize()) { onNavigate("accounts") }
        }
        Card(PanelItem.MODS, modsRect, modsDefault) {
            GlassTile("Mod", Icons.Outlined.FileDownload, Modifier.fillMaxSize()) { onNavigate("mods") }
        }
        if (joinedStrip) {
            Card(null, stripDefault, stripDefault) {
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
            Card(PanelItem.SWITCH, switchRect, switchDefault) {
                StripPill(enabled = instance != null) {
                    StripItem(
                        "Ganti instance", Icons.Outlined.SwapHoriz, instance != null,
                        Modifier.weight(1f), onPickInstance
                    )
                }
            }
            Card(PanelItem.EDIT, editRect, editDefault) {
                StripPill(enabled = instance != null) {
                    StripItem("Ubah", Icons.Outlined.Edit, instance != null, Modifier.weight(1f), onEditInstance)
                }
            }
        }

        // Kiri atas: Pengaturan dan Tentang
        Row(
            modifier = Modifier
                .padding(start = startInset + 18.dp, top = 14.dp)
                .amberEnter(riseDp = (-10).dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            RoundButton(Icons.Outlined.Tune, "Pengaturan") { onNavigate("settings") }
            RoundButton(Icons.Outlined.Info, "Tentang & Lisensi", onOpenAbout)
        }

        // Kanan atas: status (bukan tombol)
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = endInset + 18.dp, top = 16.dp)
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

        // Kiri bawah: akun aktif (ketuk = menu akun cepat)
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = startInset + 18.dp, bottom = 16.dp)
                .height(56.dp)
                .amberPress()
                .clip(CircleShape)
                .amberGlass(CircleShape, AmberGlassKind.Home)
                .clickable {
                    if (accounts.isEmpty()) showAddAccount = true
                    else accountMenuOpen = !accountMenuOpen
                }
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
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = startInset + 18.dp, bottom = 80.dp)
                    .width(280.dp)
            )
        }

        if (editing) {
            // Karakter paling bawah, supaya tombol yang menimpanya tetap bisa dipegang
            val handles = buildList {
                if (showCharacter) add(PanelHandle(PanelItem.CHARACTER, characterRect))
                add(PanelHandle(PanelItem.PLAY, playRect))
                add(PanelHandle(PanelItem.ACCOUNTS, accountsRect))
                add(PanelHandle(PanelItem.MODS, modsRect))
                add(PanelHandle(PanelItem.SWITCH, switchRect))
                add(PanelHandle(PanelItem.EDIT, editRect))
            }
            PanelEditor(
                handles = handles,
                selected = selected,
                onSelect = { selected = it },
                scalePercent = selected?.let { (PanelLayout.scaleOf(layout, it) * 100f).roundToInt() },
                tilt = tilt,
                grid = grid,
                screenHeight = screenHeight,
                onMove = { item, size, x, y ->
                    layout = PanelLayout.move(
                        layout, item, size, x, y, screenWidth, screenHeight, if (grid) PANEL_GRID_DP else 0f
                    )
                },
                onMoveEnd = { saveLayout() },
                onResize = { steps ->
                    selected?.let {
                        layout = PanelLayout.resize(layout, it, steps)
                        saveLayout()
                    }
                },
                onToggleTilt = {
                    SettingsManager.updateSettings(context, SettingsManager.settings.value.copy(panelTilt = !tilt))
                },
                onToggleGrid = {
                    SettingsManager.updateSettings(context, SettingsManager.settings.value.copy(panelGrid = !grid))
                },
                onReset = {
                    layout = emptyList()
                    selected = null
                    saveLayout()
                },
                onDone = { finishEditing() }
            )
        }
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
            .size(42.dp)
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
    modifier: Modifier = Modifier
) {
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
            .height(106.dp)
            .alpha(if (enabled) 1f else 0.65f)
            .clickable(enabled = enabled, interactionSource = interaction, indication = null) { onClick() }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(100.dp)
                .align(Alignment.BottomCenter)
                .background(AmberUi.AccentDeep, CardShape)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(100.dp)
                .align(Alignment.TopCenter)
                .offset(y = 6.dp - lift)
                .snowCap(cornerRadius = 22.dp, depth = 8.dp, seed = 2)
                .clip(CardShape)
                .background(AmberUi.AccentBrush)
                .border(1.5.dp, AmberUi.AccentEdge, CardShape)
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
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = if (instance.mcVersion.length > 6) 17.sp else 26.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = ForgeFlavor.label(instance.loader),
                        color = AmberUi.AccentSoft,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    Icon(Icons.Default.Add, null, tint = Color.White, modifier = Modifier.size(34.dp))
                }
            }
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.12f),
                    modifier = Modifier.align(Alignment.CenterEnd).offset(x = 8.dp).size(84.dp)
                )
                Column(modifier = Modifier.align(Alignment.CenterStart).padding(start = 18.dp, end = 10.dp)) {
                    Text(
                        text = label,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 34.sp,
                        lineHeight = 40.sp,
                        letterSpacing = 3.sp,
                        maxLines = 1
                    )
                    Text(
                        text = instance?.name ?: "Belum ada instance",
                        color = Color.White.copy(alpha = 0.82f),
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
