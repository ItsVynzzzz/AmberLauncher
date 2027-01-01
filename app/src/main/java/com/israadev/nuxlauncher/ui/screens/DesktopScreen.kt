package com.israadev.nuxlauncher.ui.screens

import com.israadev.nuxlauncher.ui.theme.amberOutline
import com.israadev.nuxlauncher.ui.theme.AmberFonts
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text as RawText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.israadev.nuxlauncher.core.desktop.Cell
import com.israadev.nuxlauncher.core.desktop.DesktopBar
import com.israadev.nuxlauncher.core.desktop.DesktopGrid
import com.israadev.nuxlauncher.core.desktop.DesktopIconPos
import com.israadev.nuxlauncher.core.desktop.DesktopWidgetItem
import com.israadev.nuxlauncher.core.desktop.WidgetKind
import com.israadev.nuxlauncher.core.desktop.WidgetPos
import com.israadev.nuxlauncher.core.horizon.StarlingEngine
import com.israadev.nuxlauncher.core.instance.InstanceManager
import com.israadev.nuxlauncher.core.models.Instance
import com.israadev.nuxlauncher.core.models.LauncherSettings
import com.israadev.nuxlauncher.core.models.UserAccount
import com.israadev.nuxlauncher.core.settings.SettingsManager
import com.israadev.nuxlauncher.ui.components.HomeInfo
import com.israadev.nuxlauncher.ui.components.clickable
import com.israadev.nuxlauncher.ui.components.launcherPointer
import com.israadev.nuxlauncher.ui.components.ChristmasMiniTree
import com.israadev.nuxlauncher.ui.components.snowCap
import com.israadev.nuxlauncher.ui.components.rememberIsResumed
import com.israadev.nuxlauncher.ui.i18n.Text
import com.israadev.nuxlauncher.ui.i18n.Toast
import com.israadev.nuxlauncher.ui.i18n.Tr
import com.israadev.nuxlauncher.ui.theme.AmberGlassKind
import com.israadev.nuxlauncher.ui.theme.AmberStyle
import com.israadev.nuxlauncher.ui.theme.AmberUi
import com.israadev.nuxlauncher.ui.theme.LocalGlassBackdrop
import com.israadev.nuxlauncher.ui.theme.NuxColors
import com.israadev.nuxlauncher.ui.theme.amberGlass
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/*
 * Mode Desktop: pengganti layar Home yang bergaya PC, dinyalakan manual di Pengaturan > Tampilan.
 *
 *  - Wallpaper: sama dengan Home. Latar pilihan pengguna sudah digambar DashboardScreen di belakang semua layar, jadi
 *    layar ini hanya menambah lapisan gelap tipis supaya nama ikon tetap terbaca.
 *  - Ikon instance tersusun dari kiri atas ke bawah lalu ke kolom berikutnya (seperti desktop PC). Klik 1x memilih, klik
 *    2x menjalankan, klik kanan (atau tahan jari) membuka menu. Geser di area kosong untuk memilih banyak ikon.
 *  - Ikon dan widget bisa digeser (menempel ke sel) dan ikon bisa disembunyikan dari desktop. Posisinya disimpan sebagai
 *    nomor kolom/baris di setelan (lihat DesktopLayout), jadi tetap rapi di layar yang ukurannya berbeda.
 *  - Taskbar di bawah: tombol Mulai, Mod, Akun, lalu di kanan RAM, baterai, Pengaturan, dan jam.
 *  - Semua digambar di dalam aplikasi sendiri, tanpa jendela melayang dan tanpa izin baru.
 *  - Tanpa animasi yang berjalan terus: hanya efek muncul singkat saat menu dibuka. Jam, baterai, dan RAM
 *    diperbarui paling sering sekali semenit (RAM tiap 5 detik) dan berhenti saat launcher tidak di depan.
 */

// Ukuran dasar sel ikon (cukup untuk ikon dan dua baris nama). Sel sebenarnya dilebarkan sedikit supaya kolom dan baris
// terakhir menempel ke tepi area desktop, jadi ikon bisa digeser sampai tepi dan sampai bawah.
private val DesktopCellW = 88.dp
private val DesktopCellH = 94.dp
private val DesktopPad = 12.dp
private val MenuWidth = 224.dp
private val MenuItemHeight = 36.dp
private val MenuSeparatorHeight = 9.dp
private val MenuPad = 6.dp
private val TooltipWidth = 212.dp
private val TooltipHeight = 78.dp

/** Menu klik kanan yang sedang terbuka: untuk satu instance, atau untuk desktop kosong. */
private sealed class DesktopMenu {
    class ForInstance(val instance: Instance, val anchor: Offset) : DesktopMenu()
    class ForDesktop(val anchor: Offset) : DesktopMenu()
    class ForWidget(val widget: DesktopWidgetItem, val anchor: Offset) : DesktopMenu()
    class ForWidgetStyle(val widget: DesktopWidgetItem, val anchor: Offset) : DesktopMenu()
    class ForAddWidget(val anchor: Offset) : DesktopMenu()
}

/** Tata letak tersimpan yang diamati desktop (hanya tiga bidang setelan ini). */
private data class LayoutState(
    val icons: List<DesktopIconPos>,
    val hidden: List<String>,
    val widgets: List<DesktopWidgetItem>
)

private fun LauncherSettings.layoutState() = LayoutState(desktopIcons, desktopHiddenIcons, desktopWidgets)

/** Pilihan taskbar yang diamati desktop (hanya bidang setelan ini, jadi setelan lain tidak menyusun ulang taskbar). */
private data class BarState(
    val height: Int,
    val center: Boolean,
    val floating: Boolean,
    val ram: Boolean,
    val battery: Boolean,
    val clock: Boolean
)

private fun LauncherSettings.barState() = BarState(
    DesktopBar.height(desktopBarHeight), desktopBarCenter, desktopBarFloating,
    desktopShowRam, desktopShowBattery, desktopShowClock
)

/** Aksi menu yang mengubah tata letak, disiapkan DesktopScreen supaya buildMenuEntries tidak perlu tahu cara menyimpannya. */
private class LayoutActions(
    val hiddenCount: Int,
    val canTidy: Boolean,
    val open: (DesktopMenu) -> Unit,
    val hide: (Instance) -> Unit,
    val addWidget: (String, Offset) -> Unit,
    val setWidgetStyle: (String, Int) -> Unit,
    val removeWidget: (String) -> Unit,
    val tidy: () -> Unit,
    val showHidden: () -> Unit,
    val hasIcon: (Instance) -> Boolean,
    val pickIcon: (Instance) -> Unit,
    val resetIcon: (Instance) -> Unit
)

private fun newWidgetId(existing: List<DesktopWidgetItem>): String {
    var n = System.currentTimeMillis()
    while (existing.any { it.id == "w$n" }) n++
    return "w$n"
}

/** Tanggal dan jam tampil polos (tulisan langsung di wallpaper); widget yang berisi tombol atau bilah memakai kaca. */
private fun defaultWidgetStyle(type: String): Int = when (type) {
    WidgetKind.DATE, WidgetKind.CLOCK -> STYLE_PLAIN
    else -> STYLE_GLASS
}

/** Letak panel yang sedang terbuka (koordinat layar), dibaca hanya oleh pengamat ketukan, jadi tanpa komposisi ulang. */
private class PopupBounds {
    var origin: Offset = Offset.Zero
    var menu: Rect? = null
    var start: Rect? = null
    var startButton: Rect? = null
    var clock: Rect? = null
    var clockButton: Rect? = null
    var theme: Rect? = null
    var themeButton: Rect? = null
}

private sealed interface MenuEntry
private object MenuSeparator : MenuEntry
private class MenuItem(
    val icon: ImageVector,
    val label: String,
    val bold: Boolean = false,
    val danger: Boolean = false,
    val onClick: () -> Unit
) : MenuEntry

@Composable
fun DesktopScreen(
    instances: List<Instance>,
    account: UserAccount?,
    startInset: Dp,
    endInset: Dp,
    onPlay: (Instance) -> Unit,
    onEdit: (Instance) -> Unit,
    onManageContent: (Instance) -> Unit,
    onOpenFolder: (Instance) -> Unit,
    onDelete: (Instance) -> Unit,
    onCreateInstance: () -> Unit,
    onChangeWallpaper: () -> Unit,
    onNavigate: (String) -> Unit,
    onOpenAbout: () -> Unit,
    onExitDesktop: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val ordered = remember(instances) { InstanceManager.pinnedFirst(instances) }

    // Tata letak tersimpan (posisi ikon, ikon yang disembunyikan, widget). Disimpan juga sebagai salinan lokal supaya
    // perubahan langsung terlihat di bingkai yang sama; hanya tiga bidang setelan ini yang diamati, jadi mengubah
    // setelan lain tidak menyusun ulang desktop.
    var layout by remember { mutableStateOf(SettingsManager.settings.value.layoutState()) }
    LaunchedEffect(Unit) {
        SettingsManager.settings.map { it.layoutState() }.distinctUntilChanged().collect { layout = it }
    }
    var bar by remember { mutableStateOf(SettingsManager.settings.value.barState()) }
    LaunchedEffect(Unit) {
        SettingsManager.settings.map { it.barState() }.distinctUntilChanged().collect { bar = it }
    }
    fun commit(
        icons: List<DesktopIconPos> = layout.icons,
        hidden: List<String> = layout.hidden,
        widgets: List<DesktopWidgetItem> = layout.widgets
    ) {
        layout = LayoutState(icons, hidden, widgets)
        SettingsManager.updateSettings(
            context,
            SettingsManager.settings.value.copy(
                desktopIcons = icons,
                desktopHiddenIcons = hidden,
                desktopWidgets = widgets
            )
        )
    }

    // Ganti gambar ikon instance: pilih gambar dari galeri/berkas (tanpa izin), potong persegi, simpan di folder aplikasi.
    val scope = rememberCoroutineScope()
    var iconTarget by rememberSaveable { mutableStateOf<String?>(null) }
    val iconPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        val id = iconTarget
        iconTarget = null
        if (uri != null && id != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) { DesktopIconStore.importFrom(context, id, uri) }
                if (ok) {
                    DesktopIconStore.bump(id)
                } else {
                    Toast.makeText(context, "Gambar tidak bisa dibaca", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
    val hiddenSet = remember(layout.hidden) { layout.hidden.toHashSet() }
    val visible = remember(ordered, hiddenSet) { ordered.filter { it.id !in hiddenSet } }

    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var menu by remember { mutableStateOf<DesktopMenu?>(null) }
    var startOpen by remember { mutableStateOf(false) }
    var clockOpen by remember { mutableStateOf(false) }
    var themeOpen by remember { mutableStateOf(false) }
    // Jendela melayang (Pengelola Tugas dan Pengaturan): bukan panel sementara. Tetap terbuka saat menu lain
    // dibuka-tutup, bisa digeser, dan yang terakhir dibuka atau disentuh ada di atas.
    var taskOpen by remember { mutableStateOf(false) }
    val taskPos = remember { mutableStateOf<Offset?>(null) }
    var settingsOpen by remember { mutableStateOf(false) }
    val settingsPos = remember { mutableStateOf<Offset?>(null) }
    var terminalOpen by remember { mutableStateOf(false) }
    val terminalPos = remember { mutableStateOf<Offset?>(null) }
    var terminalSession by remember { mutableStateOf<TerminalSession?>(null) }
    var topZ by remember { mutableStateOf(0) }
    var taskZ by remember { mutableStateOf(0) }
    var settingsZ by remember { mutableStateOf(0) }
    var terminalZ by remember { mutableStateOf(0) }
    fun raiseTask() {
        if (taskZ != topZ || topZ == 0) {
            topZ += 1
            taskZ = topZ
        }
    }
    fun raiseSettings() {
        if (settingsZ != topZ || topZ == 0) {
            topZ += 1
            settingsZ = topZ
        }
    }
    fun raiseTerminal() {
        if (terminalZ != topZ || topZ == 0) {
            topZ += 1
            terminalZ = topZ
        }
    }
    var marquee by remember { mutableStateOf<Rect?>(null) }
    var tipId by remember { mutableStateOf<String?>(null) }
    val bounds = remember { PopupBounds() }
    // Benda yang sedang diseret (ikon atau widget) dan sejauh mana ia sudah bergeser dari selnya. Selisihnya hanya
    // dibaca saat tata letak dan menggambar, jadi menggeser tidak menyusun ulang apa pun.
    var dragId by remember { mutableStateOf<String?>(null) }
    var dragIsWidget by remember { mutableStateOf(false) }
    var dragDelta by remember { mutableStateOf(Offset.Zero) }

    // Instance yang dihapus atau disembunyikan ikut keluar dari pilihan.
    LaunchedEffect(visible) {
        val alive = visible.map { it.id }.toSet()
        if (selected.any { it !in alive }) selected = selected.filter { it in alive }.toSet()
    }

    fun closePopups() {
        menu = null
        startOpen = false
        clockOpen = false
        themeOpen = false
    }

    // Tombol Back sistem menutup menu yang terbuka dulu, lalu jendela yang paling atas, baru keluar seperti biasa.
    BackHandler(enabled = menu != null || startOpen || clockOpen || themeOpen || taskOpen || settingsOpen || terminalOpen) {
        if (menu != null || startOpen || clockOpen || themeOpen) {
            closePopups()
        } else {
            val tz = if (taskOpen) taskZ else -1
            val sz = if (settingsOpen) settingsZ else -1
            val mz = if (terminalOpen) terminalZ else -1
            when {
                mz > tz && mz > sz -> terminalOpen = false
                tz > sz -> taskOpen = false
                else -> settingsOpen = false
            }
        }
    }

    val ordersState by rememberUpdatedState(ordered)
    val terminalHost = remember { AndroidTerminalHost(context) { ordersState } }
    // Sesi terminal baru dibuat saat pertama dibuka (bukan saat Mode Desktop mulai), jadi tidak membebani yang tidak memakainya.
    fun openTerminal() {
        if (terminalSession == null) terminalSession = TerminalSession(terminalHost)
        terminalOpen = true
        raiseTerminal()
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { bounds.origin = it.positionInRoot() }
            // Pengamat ketukan: menekan di luar menu, menu Mulai, atau panel jam menutupnya (ketukan tetap diteruskan
            // ke yang ada di bawahnya, jadi klik kanan di tempat lain langsung membuka menu baru).
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.type != PointerEventType.Press) continue
                        if (menu == null && !startOpen && !clockOpen && !themeOpen) continue
                        val pos = event.changes.first().position + bounds.origin
                        val rects = ArrayList<Rect>(6)
                        if (menu != null) bounds.menu?.let { rects.add(it) }
                        if (startOpen) {
                            bounds.start?.let { rects.add(it) }
                            bounds.startButton?.let { rects.add(it) }
                        }
                        if (clockOpen) {
                            bounds.clock?.let { rects.add(it) }
                            bounds.clockButton?.let { rects.add(it) }
                        }
                        if (themeOpen) {
                            bounds.theme?.let { rects.add(it) }
                            bounds.themeButton?.let { rects.add(it) }
                        }
                        if (rects.none { it.contains(pos) }) closePopups()
                    }
                }
            }
    ) {
        val screenW = constraints.maxWidth.toFloat()
        val screenH = constraints.maxHeight.toFloat()
        val baseCellW = with(density) { DesktopCellW.toPx() }
        val baseCellH = with(density) { DesktopCellH.toPx() }
        val pad = with(density) { DesktopPad.toPx() }
        // Taskbar mengambil tinggi (dan jarak bawah bila melayang) dari layar; area ikon dan widget dihitung dari sisanya.
        val barReserved = DesktopBar.reserved(bar.height, bar.floating).dp
        val taskbarPx = with(density) { barReserved.toPx() }
        val centerBar = DesktopBar.canCenter(bar.center, with(density) { screenW.toDp() }.value)
        val insetStartPx = with(density) { startInset.toPx() }
        val insetEndPx = with(density) { endInset.toPx() }
        val availW = screenW - insetStartPx - insetEndPx - pad * 2f
        val availH = screenH - taskbarPx - pad * 2f
        val rows = max(1, floor(availH / baseCellH).toInt())
        val cols = max(1, floor(availW / baseCellW).toInt())
        // Sel dilebarkan supaya grid pas memenuhi area (tanpa sisa kosong di kanan dan bawah); ikon ditaruh di tengah selnya.
        val cellW = max(1f, availW / cols)
        val cellH = max(1f, availH / rows)
        val iconInset = Offset((cellW - baseCellW) / 2f, (cellH - baseCellH) / 2f)
        val originX = insetStartPx + pad
        // Widget bebas bergerak di seluruh area desktop: di dalam inset layar dan di atas taskbar.
        val widgetArea = Rect(originX, pad, screenW - insetEndPx - pad, screenH - taskbarPx - pad)
        val widgetItems = remember(layout.widgets) {
            layout.widgets.filter { WidgetKind.isKnown(it.type) }.distinctBy { it.id }
        }

        fun cellOffset(cell: Cell): Offset = Offset(originX + cell.col * cellW, pad + cell.row * cellH)
        fun iconOffset(cell: Cell): Offset = cellOffset(cell) + iconInset

        // Sel semua ikon (posisi tersimpan, ditarik ke dalam layar, bentrokan digeser ke sel kosong).
        val resolved = remember(cols, rows, visible, layout.icons) {
            DesktopGrid.resolve(cols, rows, visible.map { it.id }, layout.icons)
        }
        val keepHidden = remember(ordered, hiddenSet) { ordered.filter { it.id in hiddenSet }.map { it.id }.toSet() }
        val resolvedState by rememberUpdatedState(resolved)
        val geometry by rememberUpdatedState(Triple(originX, pad, Offset(cellW, cellH)))

        // Wallpaper dan ikon. Area kosong menangani klik kanan, tahan, dan geser pilih.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to NuxColors.Ink.copy(alpha = 0.22f),
                        0.4f to NuxColors.Ink.copy(alpha = 0.06f),
                        1f to NuxColors.Ink.copy(alpha = 0.46f)
                    )
                )
                .drawBehind {
                    val r = marquee ?: return@drawBehind
                    drawRect(AmberUi.Accent.copy(alpha = 0.20f), topLeft = r.topLeft, size = r.size)
                    drawRect(
                        AmberUi.AccentSoft.copy(alpha = 0.75f),
                        topLeft = r.topLeft,
                        size = r.size,
                        style = Stroke(width = 1.dp.toPx())
                    )
                }
                .launcherPointer()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        // Hanya tekanan yang belum dipakai ikon (ikon menandai tekanannya sebagai terpakai).
                        val down = awaitFirstDown()
                        val isMouse = down.type == PointerType.Mouse
                        if (isMouse && currentEvent.buttons.isSecondaryPressed) {
                            down.consume()
                            waitForUpOrCancellation()
                            tipId = null
                            menu = DesktopMenu.ForDesktop(down.position)
                            return@awaitEachGesture
                        }
                        selected = emptySet()
                        tipId = null
                        var slop: PointerInputChange? = null
                        if (isMouse) {
                            // Mouse: tahan lalu geser = kotak pilihan. Menahan tanpa bergerak tidak membuka menu.
                            slop = awaitTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
                        } else {
                            var resolved = false
                            withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                                slop = awaitTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
                                resolved = true
                            }
                            if (!resolved) {
                                // Tahan jari di area kosong = klik kanan di layar sentuh.
                                menu = DesktopMenu.ForDesktop(down.position)
                                waitForUpOrCancellation()
                                return@awaitEachGesture
                            }
                        }
                        val first = slop ?: return@awaitEachGesture
                        val origin = down.position
                        drag(first.id) { change ->
                            change.consume()
                            val rect = Rect(
                                min(origin.x, change.position.x),
                                min(origin.y, change.position.y),
                                max(origin.x, change.position.x),
                                max(origin.y, change.position.y)
                            )
                            marquee = rect
                            val (x0, y0, cellSize) = geometry
                            val hit = HashSet<String>()
                            for ((id, at) in resolvedState.icons) {
                                val cell = Rect(
                                    Offset(x0 + at.col * cellSize.x, y0 + at.row * cellSize.y),
                                    androidx.compose.ui.geometry.Size(cellSize.x, cellSize.y)
                                )
                                if (cell.overlaps(rect)) hit.add(id)
                            }
                            if (hit != selected) selected = hit
                        }
                        marquee = null
                    }
                }
        ) {
            // Widget (di bawah ikon): bebas di seluruh area desktop sampai menempel tepi, ukurannya mengikuti isi. Tombol di
            // dalam widget memakai sentuhannya sendiri; sisanya bisa digeser, klik kanan atau tahan membuka menu widget.
            widgetItems.forEach { item ->
                val wid = item.id
                androidx.compose.runtime.key(wid) {
                    val slot = remember { WidgetSlot() }
                    val legacy = cellOffset(Cell(item.col.coerceIn(0, cols - 1), item.row.coerceIn(0, rows - 1)))
                    DesktopWidget(
                        item = item,
                        modifier = Modifier
                            .zIndex(if (dragId == wid) 20f else 0f)
                            .widgetPlacement(slot, widgetArea, item, legacy) {
                                if (dragId == wid) dragDelta else Offset.Zero
                            }
                            .desktopPress(
                                requireUnconsumed = true,
                                onTap = {
                                    closePopups()
                                    tipId = null
                                    selected = emptySet()
                                },
                                onContext = { local ->
                                    selected = emptySet()
                                    tipId = null
                                    startOpen = false
                                    clockOpen = false
                                    themeOpen = false
                                    menu = DesktopMenu.ForWidget(item, Offset(slot.x, slot.y) + local)
                                },
                                onDragStart = {
                                    closePopups()
                                    tipId = null
                                    selected = emptySet()
                                    dragIsWidget = true
                                    dragDelta = Offset.Zero
                                    dragId = wid
                                },
                                onDrag = { d -> dragDelta += d },
                                onDragEnd = { cancelled ->
                                    if (dragId == wid && !cancelled) {
                                        val travelX = widgetArea.width - slot.width
                                        val travelY = widgetArea.height - slot.height
                                        val x = WidgetPos.clamp(widgetArea.left, travelX, slot.x + dragDelta.x)
                                        val y = WidgetPos.clamp(widgetArea.top, travelY, slot.y + dragDelta.y)
                                        val moved = item.copy(
                                            free = true,
                                            fx = WidgetPos.fraction(widgetArea.left, travelX, x),
                                            fy = WidgetPos.fraction(widgetArea.top, travelY, y)
                                        )
                                        // Yang terakhir digeser ditaruh paling belakang daftar, jadi tergambar paling atas
                                        // bila beberapa widget saling menimpa.
                                        commit(widgets = layout.widgets.filter { it.id != wid } + moved)
                                    }
                                    dragId = null
                                    dragDelta = Offset.Zero
                                }
                            )
                            .graphicsLayer { alpha = if (dragId == wid) 0.9f else 1f }
                    )
                }
            }

            visible.forEach { inst ->
                androidx.compose.runtime.key(inst.id) {
                    val at = resolved.icons[inst.id]
                    if (at != null) {
                        val base = iconOffset(at)
                        DesktopIcon(
                            instance = inst,
                            selected = inst.id in selected,
                            modifier = Modifier
                                .zIndex(if (dragId == inst.id) 20f else 0f)
                                .offset { (base + (if (dragId == inst.id) dragDelta else Offset.Zero)).round() }
                                .graphicsLayer { alpha = if (dragId == inst.id) 0.88f else 1f },
                            onSelect = {
                                closePopups()
                                selected = setOf(inst.id)
                                InstanceManager.selectInstance(inst)
                            },
                            onOpen = {
                                closePopups()
                                selected = setOf(inst.id)
                                InstanceManager.selectInstance(inst)
                                onPlay(inst)
                            },
                            onContext = { local ->
                                if (inst.id !in selected) selected = setOf(inst.id)
                                InstanceManager.selectInstance(inst)
                                tipId = null
                                startOpen = false
                                clockOpen = false
                                themeOpen = false
                                menu = DesktopMenu.ForInstance(inst, base + local)
                            },
                            onTip = { show -> tipId = if (show) inst.id else if (tipId == inst.id) null else tipId },
                            onDragStart = {
                                closePopups()
                                tipId = null
                                selected = setOf(inst.id)
                                dragIsWidget = false
                                dragDelta = Offset.Zero
                                dragId = inst.id
                            },
                            onDrag = { d -> dragDelta += d },
                            onDragEnd = { cancelled ->
                                if (dragId == inst.id && !cancelled) {
                                    val p = base - iconInset + dragDelta
                                    val target = DesktopGrid.snap(p.x, p.y, originX, pad, cellW, cellH, cols, rows)
                                    commit(
                                        icons = DesktopGrid.dropIcon(
                                            cols, rows, resolved, inst.id, target, layout.icons, keepHidden
                                        )
                                    )
                                }
                                dragId = null
                                dragDelta = Offset.Zero
                            }
                        )
                    }
                }
            }

            // Bayangan sel tujuan selama menyeret ikon (di atas ikon lain, di bawah ikon yang diseret). Widget bergerak bebas,
            // jadi tidak perlu bayangan.
            if (dragId != null && !dragIsWidget) {
                Canvas(Modifier.fillMaxSize().zIndex(10f)) {
                    val id = dragId ?: return@Canvas
                    val at = resolved.icons[id] ?: return@Canvas
                    val p = cellOffset(at) + dragDelta
                    val t = DesktopGrid.snap(p.x, p.y, originX, pad, cellW, cellH, cols, rows)
                    val o = cellOffset(t)
                    val inset = 3.dp.toPx()
                    val rect = Rect(o.x + inset, o.y + inset, o.x + cellW - inset, o.y + cellH - inset)
                    val radius = CornerRadius(14.dp.toPx())
                    drawRoundRect(AmberUi.Accent.copy(alpha = 0.16f), rect.topLeft, rect.size, radius)
                    drawRoundRect(
                        AmberUi.AccentSoft.copy(alpha = 0.70f),
                        rect.topLeft,
                        rect.size,
                        radius,
                        style = Stroke(width = 1.5.dp.toPx())
                    )
                }
            }

            if (ordered.isEmpty() && layout.widgets.isEmpty()) {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Desktop masih kosong",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                        style = LocalTextStyle.current.copy(shadow = LabelShadow)
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Klik kanan (atau tahan) di desktop untuk membuat instance pertama.",
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 32.dp),
                        style = LocalTextStyle.current.copy(shadow = LabelShadow)
                    )
                }
            }
        }

        // Tooltip info ikon (muncul bila mouse diam di atas ikon beberapa saat).
        val tipInstance = visible.firstOrNull { it.id == tipId }
        val tipCell = if (tipInstance != null) resolved.icons[tipInstance.id] else null
        if (tipInstance != null && tipCell != null && dragId == null && menu == null && !startOpen && !clockOpen && !themeOpen) {
            val cell = cellOffset(tipCell)
            val tw = with(density) { TooltipWidth.toPx() }
            val th = with(density) { TooltipHeight.toPx() }
            val x = min(cell.x + cellW * 0.62f, screenW - tw - pad).coerceAtLeast(pad)
            val y = if (cell.y + cellH * 0.78f + th > screenH - taskbarPx - pad) {
                max(pad, cell.y - th + cellH * 0.1f)
            } else {
                cell.y + cellH * 0.78f
            }
            InstanceTooltip(
                instance = tipInstance,
                modifier = Modifier.offset { IntOffset(x.roundToInt(), y.roundToInt()) }
            )
        }

        // Jendela melayang: di atas ikon, di bawah taskbar dan menu. Kotak pembungkusnya tidak menangkap sentuhan
        // sendiri, jadi desktop di bawahnya tetap bisa diklik di luar jendela.
        Box(Modifier.fillMaxSize()) {
            if (taskOpen) {
                FloatingWindow(
                    wantedWidth = TaskWindowWidth,
                    wantedHeight = TaskWindowHeight,
                    screenWidthPx = screenW,
                    areaHeightPx = screenH - taskbarPx,
                    pos = taskPos,
                    z = taskZ.toFloat(),
                    onFocus = { raiseTask() },
                    shift = 22.dp
                ) { w, h, drag ->
                    TaskManagerWindow(width = w, height = h, onClose = { taskOpen = false }, onDrag = drag)
                }
            }
            if (settingsOpen) {
                FloatingWindow(
                    wantedWidth = SettingsWindowWidth,
                    wantedHeight = SettingsWindowHeight,
                    screenWidthPx = screenW,
                    areaHeightPx = screenH - taskbarPx,
                    pos = settingsPos,
                    z = settingsZ.toFloat(),
                    onFocus = { raiseSettings() },
                    shift = (-22).dp
                ) { w, h, drag ->
                    SettingsWindow(
                        width = w,
                        height = h,
                        onClose = { settingsOpen = false },
                        onDrag = drag,
                        onFullScreen = { onNavigate("settings") },
                        onOpenGuiEditor = { onNavigate("gui_editor") },
                        onChangeBackground = onChangeWallpaper
                    )
                }
            }
            val termSession = terminalSession
            if (terminalOpen && termSession != null) {
                FloatingWindow(
                    wantedWidth = TerminalWindowWidth,
                    wantedHeight = TerminalWindowHeight,
                    screenWidthPx = screenW,
                    areaHeightPx = screenH - taskbarPx,
                    pos = terminalPos,
                    z = terminalZ.toFloat(),
                    onFocus = { raiseTerminal() },
                    shift = 0.dp
                ) { w, h, drag ->
                    TerminalWindow(
                        session = termSession,
                        effects = TerminalEffects(
                            openUrl = { url -> openTerminalUrl(context, url) },
                            launch = { id ->
                                ordersState.firstOrNull { it.id == id }?.let { inst ->
                                    closePopups()
                                    selected = setOf(inst.id)
                                    InstanceManager.selectInstance(inst)
                                    onPlay(inst)
                                }
                            },
                            openWindow = { target ->
                                when (target) {
                                    "settings" -> {
                                        settingsOpen = true
                                        raiseSettings()
                                    }
                                    "tasks" -> {
                                        taskOpen = true
                                        raiseTask()
                                    }
                                    "mods" -> onNavigate("mods")
                                    "accounts" -> onNavigate("accounts")
                                }
                            },
                            exit = {
                                terminalOpen = false
                                terminalSession = null
                            }
                        ),
                        width = w,
                        height = h,
                        onClose = { terminalOpen = false },
                        onDrag = drag
                    )
                }
            }
        }

        // Taskbar
        Taskbar(
            startInset = startInset,
            endInset = endInset,
            bar = bar,
            centerBar = centerBar,
            startOpen = startOpen,
            clockOpen = clockOpen,
            themeOpen = themeOpen,
            taskOpen = taskOpen,
            settingsOpen = settingsOpen,
            terminalOpen = terminalOpen,
            onTaskManager = {
                closePopups()
                tipId = null
                taskOpen = !taskOpen
                if (taskOpen) raiseTask()
            },
            onStart = {
                val open = !startOpen
                closePopups()
                tipId = null
                startOpen = open
            },
            onMods = { closePopups(); onNavigate("mods") },
            onAccounts = { closePopups(); onNavigate("accounts") },
            onTerminal = {
                closePopups()
                tipId = null
                if (terminalOpen) terminalOpen = false else openTerminal()
            },
            onSettings = {
                closePopups()
                tipId = null
                settingsOpen = !settingsOpen
                if (settingsOpen) raiseSettings()
            },
            onClock = {
                val open = !clockOpen
                closePopups()
                tipId = null
                clockOpen = open
            },
            onTheme = {
                val open = !themeOpen
                closePopups()
                tipId = null
                themeOpen = open
            },
            onStartBounds = { bounds.startButton = it },
            onClockBounds = { bounds.clockButton = it },
            onThemeBounds = { bounds.themeButton = it },
            modifier = Modifier.align(Alignment.BottomCenter)
        )

        // Pohon Natal mini berdiri di atas taskbar, di sisi kanan (di bawah pop-up, jadi pop-up menutupinya).
        ChristmasMiniTree(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = endInset + 96.dp, bottom = barReserved - 3.dp),
            height = 36.dp
        )

        if (startOpen) {
            PopIn(
                origin = TransformOrigin(0f, 1f),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(
                        // Taskbar di tengah: menu terbuka tepat di atas tombol Mulai, bukan di tepi kiri layar.
                        start = if (centerBar) {
                            maxOf(startInset + 8.dp, with(density) { (bounds.startButton?.left ?: 0f).toDp() })
                        } else {
                            startInset + 8.dp
                        },
                        bottom = barReserved + 8.dp
                    )
            ) {
                StartMenu(
                    instances = ordered,
                    account = account,
                    maxHeight = with(density) { (screenH - taskbarPx).toDp() } - 24.dp,
                    onLaunch = { inst ->
                        closePopups()
                        selected = setOf(inst.id)
                        InstanceManager.selectInstance(inst)
                        onPlay(inst)
                    },
                    onAccounts = { closePopups(); onNavigate("accounts") },
                    onSettings = { closePopups(); settingsOpen = true; raiseSettings() },
                    onAbout = { closePopups(); onOpenAbout() },
                    onTaskManager = { closePopups(); taskOpen = true; raiseTask() },
                    onExitDesktop = { closePopups(); onExitDesktop() },
                    modifier = Modifier.onGloballyPositioned { bounds.start = it.boundsInRoot() }
                )
            }
        }

        if (clockOpen) {
            PopIn(
                origin = TransformOrigin(1f, 1f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = endInset + 8.dp, bottom = barReserved + 8.dp)
            ) {
                ClockFlyout(modifier = Modifier.onGloballyPositioned { bounds.clock = it.boundsInRoot() })
            }
        }

        // Panel Personalisasi: tumbuh ke atas dari taskbar dan menempel di atasnya (tanpa celah; bila taskbar melayang, dengan
        // jarak), di dekat tombolnya di baki kanan.
        if (themeOpen) {
            ExpandUp(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = endInset + 8.dp, bottom = if (bar.floating) barReserved + 8.dp else barReserved)
            ) {
                ThemeFlyout(
                    attached = !bar.floating,
                    width = minOf(ThemeFlyoutWidth, with(density) { screenW.toDp() } - startInset - endInset - 16.dp),
                    maxHeight = with(density) { (screenH - taskbarPx).toDp() } - 16.dp,
                    modifier = Modifier.onGloballyPositioned { bounds.theme = it.boundsInRoot() }
                )
            }
        }

        // Menu klik kanan. Dibuka ke bawah-kanan dari titik klik; bila tidak muat, dibalik ke atas atau ke kiri.
        val openMenu = menu
        if (openMenu != null) {
            val actions = LayoutActions(
                hiddenCount = ordered.count { it.id in hiddenSet },
                canTidy = layout.icons.isNotEmpty(),
                open = { menu = it },
                hide = { inst ->
                    // Bila ikon ini bagian dari beberapa ikon yang dipilih, semuanya ikut disembunyikan. Posisi ikon
                    // lain dikunci dulu supaya tidak bergeser mengisi tempat yang kosong.
                    val ids = if (inst.id in selected) selected else setOf(inst.id)
                    commit(
                        icons = DesktopGrid.materialize(resolved, layout.icons, keepHidden),
                        hidden = (layout.hidden + ids).distinct()
                    )
                    selected = emptySet()
                },
                addWidget = { type, anchor ->
                    // Ditaruh dengan tengahnya tepat di titik klik (memakai perkiraan ukuran), lalu ditahan di dalam area desktop.
                    val est = widgetEstimate(type)
                    val w = with(density) { est.width.toPx() }
                    val h = with(density) { est.height.toPx() }
                    val item = DesktopWidgetItem(
                        id = newWidgetId(layout.widgets),
                        type = type,
                        style = defaultWidgetStyle(type),
                        free = true,
                        fx = WidgetPos.fraction(widgetArea.left, widgetArea.width - w, anchor.x - w / 2f),
                        fy = WidgetPos.fraction(widgetArea.top, widgetArea.height - h, anchor.y - h / 2f)
                    )
                    commit(widgets = layout.widgets + item)
                },
                setWidgetStyle = { id, style ->
                    commit(widgets = layout.widgets.map { if (it.id == id) it.copy(style = style) else it })
                },
                removeWidget = { id -> commit(widgets = layout.widgets.filter { it.id != id }) },
                tidy = { commit(icons = emptyList()) },
                showHidden = { commit(hidden = emptyList()) },
                hasIcon = { inst -> DesktopIconStore.bitmap(context, inst.id) != null },
                pickIcon = { inst ->
                    iconTarget = inst.id
                    try {
                        iconPicker.launch("image/*")
                    } catch (_: Throwable) {
                        iconTarget = null
                        Toast.makeText(context, "Gambar tidak bisa dibaca", Toast.LENGTH_SHORT).show()
                    }
                },
                resetIcon = { inst -> DesktopIconStore.remove(context, inst.id) }
            )
            val entries = remember(openMenu, ordered.size, layout, resolved) {
                buildMenuEntries(
                    context = context,
                    menu = openMenu,
                    onPlay = onPlay,
                    onEdit = onEdit,
                    onManageContent = onManageContent,
                    onOpenFolder = onOpenFolder,
                    onDelete = onDelete,
                    onCreateInstance = onCreateInstance,
                    onChangeWallpaper = onChangeWallpaper,
                    onSettings = { settingsOpen = true; raiseSettings() },
                    onTaskManager = { taskOpen = true; raiseTask() },
                    onTerminal = { openTerminal() },
                    onExitDesktop = onExitDesktop,
                    actions = actions
                )
            }
            val anchor = when (openMenu) {
                is DesktopMenu.ForInstance -> openMenu.anchor
                is DesktopMenu.ForDesktop -> openMenu.anchor
                is DesktopMenu.ForWidget -> openMenu.anchor
                is DesktopMenu.ForWidgetStyle -> openMenu.anchor
                is DesktopMenu.ForAddWidget -> openMenu.anchor
            }
            val mw = with(density) { MenuWidth.toPx() }
            val menuHeightDp = MenuPad.value * 2f + entries.sumOf { e ->
                (if (e is MenuSeparator) MenuSeparatorHeight.value else MenuItemHeight.value).toDouble()
            }.toFloat()
            // Di layar pendek (HP mendatar) menu yang terlalu tinggi dibatasi dan bisa digulir.
            val mh = min(with(density) { menuHeightDp.dp.toPx() }, screenH - taskbarPx - pad * 2f)
            val flipX = anchor.x + mw > screenW - pad
            val flipY = anchor.y + mh > screenH - taskbarPx - pad
            val mx = if (flipX) max(pad, anchor.x - mw) else anchor.x
            val my = if (flipY) max(pad, anchor.y - mh) else anchor.y
            androidx.compose.runtime.key(openMenu) {
                PopIn(
                    origin = TransformOrigin(if (flipX) 1f else 0f, if (flipY) 1f else 0f),
                    modifier = Modifier.offset { IntOffset(mx.roundToInt(), my.roundToInt()) }
                ) {
                    ContextMenu(
                        entries = entries,
                        maxHeight = with(density) { mh.toDp() },
                        onDismiss = { menu = null },
                        modifier = Modifier.onGloballyPositioned { bounds.menu = it.boundsInRoot() }
                    )
                }
            }
        }
    }
}

internal val LabelShadow = Shadow(Color.Black.copy(alpha = 0.65f), Offset(0f, 1.5f), 6f)

private fun buildMenuEntries(
    context: Context,
    menu: DesktopMenu,
    onPlay: (Instance) -> Unit,
    onEdit: (Instance) -> Unit,
    onManageContent: (Instance) -> Unit,
    onOpenFolder: (Instance) -> Unit,
    onDelete: (Instance) -> Unit,
    onCreateInstance: () -> Unit,
    onChangeWallpaper: () -> Unit,
    onSettings: () -> Unit,
    onTaskManager: () -> Unit,
    onTerminal: () -> Unit,
    onExitDesktop: () -> Unit,
    actions: LayoutActions
): List<MenuEntry> = when (menu) {
    is DesktopMenu.ForInstance -> buildList<MenuEntry> {
        val inst = menu.instance
        add(MenuItem(Icons.Filled.PlayArrow, "Main", bold = true, onClick = { onPlay(inst) }))
        add(MenuSeparator)
        add(MenuItem(Icons.Outlined.Edit, "Edit instance", onClick = { onEdit(inst) }))
        add(MenuItem(Icons.Outlined.Extension, "Kelola mod", onClick = { onManageContent(inst) }))
        add(MenuItem(Icons.Outlined.Folder, "Buka folder", onClick = { onOpenFolder(inst) }))
        add(MenuItem(Icons.Outlined.ContentCopy, "Gandakan instance", onClick = { duplicateWithToast(context, inst) }))
        add(
            MenuItem(
                Icons.Outlined.Star,
                if (inst.pinned) "Lepas sematan" else "Sematkan instance",
                onClick = { InstanceManager.setPinned(context, inst.id, !inst.pinned) }
            )
        )
        add(MenuItem(Icons.Outlined.Image, "Ganti gambar ikon", onClick = { actions.pickIcon(inst) }))
        if (actions.hasIcon(inst)) {
            add(MenuItem(Icons.Outlined.Restore, "Kembalikan ikon bawaan", onClick = { actions.resetIcon(inst) }))
        }
        add(MenuSeparator)
        add(MenuItem(Icons.Outlined.VisibilityOff, "Hapus dari desktop", onClick = { actions.hide(inst) }))
        add(MenuItem(Icons.Outlined.DeleteOutline, "Hapus instance", danger = true, onClick = { onDelete(inst) }))
    }
    is DesktopMenu.ForDesktop -> buildList<MenuEntry> {
        add(MenuItem(Icons.Filled.Add, "Buat instance baru", onClick = onCreateInstance))
        add(MenuItem(Icons.Outlined.Image, "Ganti wallpaper", onClick = onChangeWallpaper))
        add(MenuSeparator)
        add(MenuItem(Icons.Outlined.Widgets, "Tambah widget", onClick = { actions.open(DesktopMenu.ForAddWidget(menu.anchor)) }))
        if (actions.canTidy) add(MenuItem(Icons.Outlined.GridOn, "Rapikan ikon", onClick = actions.tidy))
        if (actions.hiddenCount > 0) {
            add(
                MenuItem(
                    Icons.Outlined.Visibility,
                    Tr.t("Tampilkan ikon tersembunyi") + " (" + actions.hiddenCount + ")",
                    onClick = actions.showHidden
                )
            )
        }
        add(MenuSeparator)
        add(MenuItem(Icons.Outlined.Memory, "Pengelola tugas", onClick = onTaskManager))
        add(MenuItem(TerminalIcon, "Terminal", onClick = onTerminal))
        add(MenuItem(Icons.Outlined.Settings, "Pengaturan", onClick = onSettings))
        add(MenuItem(Icons.Outlined.Home, "Tampilan biasa", onClick = onExitDesktop))
    }
    is DesktopMenu.ForWidget -> {
        val w = menu.widget
        listOf(
            MenuItem(Icons.Outlined.Palette, "Ganti latar", onClick = { actions.open(DesktopMenu.ForWidgetStyle(w, menu.anchor)) }),
            MenuSeparator,
            MenuItem(Icons.Outlined.DeleteOutline, "Hapus widget", onClick = { actions.removeWidget(w.id) })
        )
    }
    is DesktopMenu.ForWidgetStyle -> {
        val w = menu.widget
        WidgetStyles.map { style ->
            val current = isGlassStyle(style) == isGlassStyle(w.style)
            MenuItem(
                if (current) Icons.Outlined.Check else Icons.Outlined.Palette,
                widgetStyleName(style),
                bold = current,
                onClick = { actions.setWidgetStyle(w.id, style) }
            )
        }
    }
    is DesktopMenu.ForAddWidget -> WidgetKind.all.map { type ->
        MenuItem(widgetTypeIcon(type), widgetTypeName(type), onClick = { actions.addWidget(type, menu.anchor) })
    }
}

private fun duplicateWithToast(context: Context, inst: Instance) {
    Toast.makeText(context, "Menyalin instance... bisa lama bila dunianya besar", Toast.LENGTH_LONG).show()
    InstanceManager.duplicateInstance(context, inst) { result ->
        val message = when (result) {
            is InstanceManager.DuplicateResult.Done -> "Instance digandakan. Salinannya ada di Pilih instance."
            is InstanceManager.DuplicateResult.Failed -> result.message
        }
        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// Ikon di desktop
// ---------------------------------------------------------------------------------------------------------------------

/**
 * Satu ikon: klik 1x [onSelect], klik 2x atau ketuk dua kali [onOpen], klik kanan atau tahan [onContext] (titik di dalam
 * ikon), geser = pindah ([onDragStart], [onDrag], [onDragEnd]). [onTip] dipanggil true setelah mouse diam di atas ikon sekitar 0,7 detik, false saat pergi.
 */
@Composable
private fun DesktopIcon(
    instance: Instance,
    selected: Boolean,
    modifier: Modifier,
    onSelect: () -> Unit,
    onOpen: () -> Unit,
    onContext: (Offset) -> Unit,
    onTip: (Boolean) -> Unit,
    onDragStart: () -> Unit,
    onDrag: (Offset) -> Unit,
    onDragEnd: (Boolean) -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val currentOnTip by rememberUpdatedState(onTip)
    LaunchedEffect(hovered) {
        if (hovered) {
            delay(700L)
            currentOnTip(true)
        } else {
            currentOnTip(false)
        }
    }
    val shape = RoundedCornerShape(8.dp)
    val fill = when {
        selected && hovered -> AmberUi.Accent.copy(alpha = 0.38f)
        selected -> AmberUi.Accent.copy(alpha = 0.28f)
        hovered -> Color.White.copy(alpha = 0.12f)
        else -> Color.Transparent
    }
    val edge = when {
        selected -> AmberUi.AccentSoft.copy(alpha = 0.55f)
        hovered -> Color.White.copy(alpha = 0.16f)
        else -> Color.Transparent
    }
    Column(
        modifier = modifier
            .width(DesktopCellW)
            .height(DesktopCellH)
            .padding(3.dp)
            .clip(shape)
            .background(fill, shape)
            .border(1.dp, edge, shape)
            .hoverable(interaction)
            .desktopClicks(
                onClick = onSelect,
                onDoubleClick = onOpen,
                onContext = onContext,
                onDragStart = onDragStart,
                onDrag = onDrag,
                onDragEnd = onDragEnd
            ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(7.dp))
        InstanceTile(instance = instance, tile = 46.dp, showShortcut = true)
        Spacer(Modifier.height(5.dp))
        RawText(
            text = instance.name,
            color = Color.White,
            fontSize = 12.sp,
            lineHeight = 14.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 3.dp),
            style = LocalTextStyle.current.copy(shadow = LabelShadow)
        )
    }
}

/** Jeda terpanjang antara dua klik yang masih dihitung klik 2x (bawaan Compose 300 ms terasa terlalu sempit untuk mouse). */
private const val DOUBLE_CLICK_MS = 450L

/**
 * Klik 1x, klik 2x, klik kanan, tahan, dan geser, ditangani satu per satu tanpa clickable bawaan (yang menganggap klik
 * kanan sama dengan klik biasa); gerakan dasarnya ada di desktopPress. Klik kanan diproses saat tombol dilepas, seperti di
 * Windows. Tekanannya ditandai terpakai, jadi desktop di bawah ikon tidak ikut menghapus pilihan, dan Android tidak
 * mengubah klik kanan jadi tombol Back. Menahan tombol kiri mouse tidak membuka menu; "tahan" hanya berlaku untuk jari
 * (tahan lalu geser = pindahkan, tahan lalu lepas = menu).
 */
@Composable
private fun Modifier.desktopClicks(
    onClick: () -> Unit,
    onDoubleClick: () -> Unit,
    onContext: (Offset) -> Unit,
    onDragStart: () -> Unit,
    onDrag: (Offset) -> Unit,
    onDragEnd: (Boolean) -> Unit
): Modifier {
    val click by rememberUpdatedState(onClick)
    val double by rememberUpdatedState(onDoubleClick)
    val context by rememberUpdatedState(onContext)
    val dragStart by rememberUpdatedState(onDragStart)
    val windowMs = max(LocalViewConfiguration.current.doubleTapTimeoutMillis, DOUBLE_CLICK_MS)
    val lastTapUp = remember { LongArray(1) }
    return desktopPress(
        requireUnconsumed = false,
        onTap = { uptime ->
            if (lastTapUp[0] != 0L && uptime - lastTapUp[0] <= windowMs) {
                lastTapUp[0] = 0L
                double()
            } else {
                lastTapUp[0] = uptime
                click()
            }
        },
        onContext = { local ->
            lastTapUp[0] = 0L
            context(local)
        },
        onDragStart = {
            lastTapUp[0] = 0L
            dragStart()
        },
        onDrag = onDrag,
        onDragEnd = onDragEnd
    )
}

private class TilePalette(val top: Color, val left: Color, val right: Color) {
    constructor(base: Color) : this(lerp(base, Color.White, 0.30f), base, lerp(base, Color.Black, 0.32f))
}

private fun palette(loader: String): TilePalette {
    val l = loader.trim().lowercase()
    return when {
        StarlingEngine.isEngine(loader) -> TilePalette(Color(0xFFD9603F))
        l.contains("neoforge") -> TilePalette(Color(0xFFE8892B))
        l.contains("forge") -> TilePalette(Color(0xFF5E86C4))
        l.contains("fabric") -> TilePalette(Color(0xFFD8C79B))
        l.contains("quilt") -> TilePalette(Color(0xFF9D85D9))
        else -> TilePalette(Color(0xFF6FBF4A))
    }
}

internal fun loaderLabel(loader: String): String {
    val l = loader.trim().lowercase()
    return when {
        StarlingEngine.isEngine(loader) -> StarlingEngine.DISPLAY_NAME
        l.contains("neoforge") -> "NeoForge"
        l.contains("forge") -> "Forge"
        l.contains("fabric") -> "Fabric"
        l.contains("quilt") -> "Quilt"
        else -> "Vanilla"
    }
}

private fun needsDownload(inst: Instance): Boolean = !inst.isDownloaded && !StarlingEngine.isEngine(inst.loader)

/**
 * Ikon instance: kotak kaca gelap berisi kubus berwarna sesuai loader (hijau Vanilla, krem Fabric, biru Forge, jingga
 * NeoForge, merah karat Rust), dengan panah pintasan di kiri bawah seperti pintasan di PC. Instance yang belum
 * diunduh diberi lencana unduh di kanan atas. Digambar langsung di kanvas, tanpa berkas gambar tambahan. Bila pengguna
 * memilih gambar sendiri (lihat DesktopIcons), gambar itu menggantikan kubusnya; panah dan lencana tetap digambar.
 */
@Composable
private fun InstanceTile(instance: Instance, tile: Dp, showShortcut: Boolean, modifier: Modifier = Modifier) {
    val colors = remember(instance.loader) { palette(instance.loader) }
    val download = needsDownload(instance)
    val custom = instanceIconImage(instance.id)
    Canvas(modifier.size(tile)) {
        val w = size.width
        val corner = CornerRadius(w * 0.27f)
        drawRoundRect(Color(0xE61A1B21), cornerRadius = corner)
        if (custom != null) {
            // Gambar pilihan pengguna menggantikan kubus: memenuhi kotak, sudutnya dipotong membulat.
            val side = w.roundToInt()
            val clip = Path().apply { addRoundRect(RoundRect(0f, 0f, w, w, corner)) }
            clipPath(clip) {
                drawImage(custom, dstSize = IntSize(side, side), filterQuality = FilterQuality.Medium)
            }
        }
        drawRoundRect(Color.White.copy(alpha = 0.16f), cornerRadius = corner, style = Stroke(width = 1.dp.toPx()))
        if (custom == null) {
            val cx = w / 2f
            val cy = w * 0.47f
            val r = w * 0.31f
            val dx = r * 0.866f
            val dy = r * 0.5f
            val top = Offset(cx, cy - r)
            val ur = Offset(cx + dx, cy - dy)
            val lr = Offset(cx + dx, cy + dy)
            val bottom = Offset(cx, cy + r)
            val ll = Offset(cx - dx, cy + dy)
            val ul = Offset(cx - dx, cy - dy)
            val mid = Offset(cx, cy)
            drawFace(colors.top, top, ur, mid, ul)
            drawFace(colors.left, ul, mid, bottom, ll)
            drawFace(colors.right, ur, lr, bottom, mid)
        }
        if (showShortcut) drawShortcutArrow(w)
        if (download) drawDownloadBadge(w)
    }
}

private fun DrawScope.drawFace(color: Color, a: Offset, b: Offset, c: Offset, d: Offset) {
    val path = Path().apply {
        moveTo(a.x, a.y)
        lineTo(b.x, b.y)
        lineTo(c.x, c.y)
        lineTo(d.x, d.y)
        close()
    }
    drawPath(path, color)
}

/** Panah pintasan kecil di kiri bawah ikon (kotak putih berisi panah serong). */
private fun DrawScope.drawShortcutArrow(w: Float) {
    val s = w * 0.30f
    val x = w * 0.06f
    val y = w - s - w * 0.06f
    drawRoundRect(Color.White.copy(alpha = 0.96f), Offset(x, y), androidx.compose.ui.geometry.Size(s, s), CornerRadius(s * 0.22f))
    val ink = Color(0xFF1F5FBF)
    val stroke = Stroke(width = s * 0.12f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val path = Path().apply {
        moveTo(x + s * 0.24f, y + s * 0.76f)
        lineTo(x + s * 0.76f, y + s * 0.24f)
        moveTo(x + s * 0.32f, y + s * 0.24f)
        lineTo(x + s * 0.76f, y + s * 0.24f)
        lineTo(x + s * 0.76f, y + s * 0.68f)
    }
    drawPath(path, ink, style = stroke)
}

/** Lencana unduh kecil di kanan atas: instance ini belum lengkap, klik 2x akan mengunduhnya dulu. */
private fun DrawScope.drawDownloadBadge(w: Float) {
    val c = Offset(w * 0.84f, w * 0.16f)
    val r = w * 0.17f
    drawCircle(AmberUi.Accent, radius = r, center = c)
    drawCircle(Color.White.copy(alpha = 0.9f), radius = r, center = c, style = Stroke(width = 1.dp.toPx()))
    val stroke = Stroke(width = w * 0.035f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val path = Path().apply {
        moveTo(c.x, c.y - r * 0.45f)
        lineTo(c.x, c.y + r * 0.40f)
        moveTo(c.x - r * 0.38f, c.y + r * 0.04f)
        lineTo(c.x, c.y + r * 0.44f)
        lineTo(c.x + r * 0.38f, c.y + r * 0.04f)
    }
    drawPath(path, Color.White, style = stroke)
}

@Composable
private fun InstanceTooltip(instance: Instance, modifier: Modifier) {
    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier = modifier
            .width(TooltipWidth)
            .clip(shape)
            .amberGlass(shape, AmberGlassKind.Home)
            .padding(horizontal = 12.dp, vertical = 9.dp)
    ) {
        RawText(
            text = instance.name,
            color = AmberUi.Text,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(2.dp))
        RawText(
            text = "${loaderLabel(instance.loader)} · ${instance.mcVersion}",
            color = AmberUi.TextDim,
            fontSize = 12.sp,
            maxLines = 1
        )
        if (needsDownload(instance)) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Belum diunduh. Klik 2x untuk mengunduh lalu main.",
                color = NuxColors.AmberDark,
                fontSize = 11.5.sp,
                lineHeight = 14.sp
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// Menu klik kanan
// ---------------------------------------------------------------------------------------------------------------------

/** Efek muncul singkat (membesar sedikit sambil memudar masuk). Hanya berjalan sekali saat panel dibuka. */
@Composable
internal fun PopIn(origin: TransformOrigin, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(durationMillis = 130, easing = FastOutSlowInEasing)) }
    Box(
        modifier = modifier.graphicsLayer {
            val p = progress.value
            alpha = p
            val s = 0.95f + 0.05f * p
            scaleX = s
            scaleY = s
            transformOrigin = origin
        }
    ) { content() }
}

/** Menyerap semua ketukan di atas panel supaya tidak tembus ke desktop di bawahnya (dan tidak berubah jadi Back). */
internal fun Modifier.blockPointer(): Modifier = pointerInput(Unit) {
    awaitEachGesture { awaitFirstDown(requireUnconsumed = false).consume() }
}

@Composable
private fun ContextMenu(entries: List<MenuEntry>, maxHeight: Dp, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = modifier
            .width(MenuWidth)
            .heightIn(max = maxHeight)
            .clip(shape)
            .amberGlass(shape, AmberGlassKind.Home)
            .blockPointer()
            .verticalScroll(rememberScrollState())
            .padding(MenuPad)
    ) {
        entries.forEach { entry ->
            when (entry) {
                is MenuSeparator -> Box(
                    Modifier
                        .fillMaxWidth()
                        .height(MenuSeparatorHeight),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp)
                            .height(1.dp)
                            .background(AmberUi.Border)
                    )
                }
                is MenuItem -> MenuRow(entry) {
                    onDismiss()
                    entry.onClick()
                }
            }
        }
    }
}

@Composable
private fun MenuRow(item: MenuItem, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    val shape = RoundedCornerShape(8.dp)
    val tint = if (item.danger) AmberUi.Danger else Color.White.copy(alpha = 0.88f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(MenuItemHeight)
            .clip(shape)
            .background(
                when {
                    pressed -> Color.White.copy(alpha = 0.18f)
                    hovered -> Color.White.copy(alpha = 0.10f)
                    else -> Color.Transparent
                },
                shape
            )
            .hoverable(interaction)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = item.icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(11.dp))
        Text(
            text = item.label,
            color = if (item.danger) AmberUi.Danger else AmberUi.Text,
            fontSize = 13.5.sp,
            fontWeight = if (item.bold) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// Taskbar
// ---------------------------------------------------------------------------------------------------------------------

@Composable
private fun Taskbar(
    startInset: Dp,
    endInset: Dp,
    bar: BarState,
    centerBar: Boolean,
    startOpen: Boolean,
    clockOpen: Boolean,
    themeOpen: Boolean,
    taskOpen: Boolean,
    settingsOpen: Boolean,
    terminalOpen: Boolean,
    onTaskManager: () -> Unit,
    onStart: () -> Unit,
    onMods: () -> Unit,
    onAccounts: () -> Unit,
    onTerminal: () -> Unit,
    onSettings: () -> Unit,
    onClock: () -> Unit,
    onTheme: () -> Unit,
    onStartBounds: (Rect) -> Unit,
    onClockBounds: (Rect) -> Unit,
    onThemeBounds: (Rect) -> Unit,
    modifier: Modifier = Modifier
) {
    val edge = AmberUi.HomeGlassEdge
    // Gaya Liquid Glass: taskbar jadi kaca yang tembus ke wallpaper, sama dengan menu Mulai dan jendela. Gaya lain
    // (atau Android di bawah 12) tetap memakai isian polos dengan garis tipis di atas.
    val liquidBar = AmberUi.style == AmberStyle.LIQUID &&
        LocalGlassBackdrop.current != null &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    // Melayang: pil bersudut bulat dengan jarak ke tepi layar. Biasa: selebar layar dan menempel di bawah.
    val floating = bar.floating
    val shape = if (floating) RoundedCornerShape(18.dp) else RectangleShape
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(DesktopBar.reserved(bar.height, floating).dp)
            .then(
                if (floating) {
                    Modifier
                        .padding(start = startInset + 8.dp, end = endInset + 8.dp, bottom = DesktopBar.FLOAT_MARGIN.dp)
                        .snowCap(cornerRadius = 18.dp, depth = 6.dp, seed = 4)
                        .clip(shape)
                } else {
                    Modifier.snowCap(depth = 6.dp, seed = 4)
                }
            )
            .then(
                when {
                    liquidBar -> Modifier.amberGlass(shape, AmberGlassKind.Home)
                    floating -> Modifier.background(AmberUi.HomeGlass, shape).amberOutline(shape, base = edge)
                    else -> Modifier
                        .background(AmberUi.HomeGlass)
                        .drawBehind { drawLine(edge, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx()) }
                }
            )
            .blockPointer()
            .padding(
                start = if (floating) 8.dp else startInset + 8.dp,
                end = if (floating) 8.dp else endInset + 8.dp
            )
    ) {
        // Tombol Mulai dan pintasan: di kiri, atau di tengah bila diminta dan layarnya cukup lebar.
        Row(
            modifier = Modifier.align(if (centerBar) Alignment.Center else Alignment.CenterStart),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            TaskbarButton(
                active = startOpen,
                description = "Menu mulai",
                onClick = onStart,
                modifier = Modifier.onGloballyPositioned { onStartBounds(it.boundsInRoot()) }
            ) { GemMark(Modifier.size(22.dp)) }
            Box(
                Modifier
                    .padding(horizontal = 6.dp)
                    .width(1.dp)
                    .height(22.dp)
                    .background(AmberUi.Border)
            )
            TaskbarButton(active = false, description = "Mod", onClick = onMods) { TaskbarIcon(Icons.Outlined.Extension) }
            TaskbarButton(active = false, description = "Akun", onClick = onAccounts) { TaskbarIcon(Icons.Outlined.Person) }
            TaskbarButton(active = terminalOpen, description = "Terminal", onClick = onTerminal) { TaskbarIcon(TerminalIcon) }
        }

        // Baki kanan: RAM bebas (klik untuk membuka Pengelola Tugas), baterai, Personalisasi, Pengaturan, jam.
        // RAM, baterai, dan jam bisa disembunyikan; yang disembunyikan juga berhenti membaca datanya.
        Row(
            modifier = Modifier.align(Alignment.CenterEnd),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (bar.ram || bar.battery) {
                TrayStatus(showRam = bar.ram, showBattery = bar.battery, taskOpen = taskOpen, onTaskManager = onTaskManager)
            }
            TaskbarButton(
                active = themeOpen,
                description = "Personalisasi",
                onClick = onTheme,
                modifier = Modifier.onGloballyPositioned { onThemeBounds(it.boundsInRoot()) }
            ) { TaskbarIcon(Icons.Outlined.Palette) }
            TaskbarButton(active = settingsOpen, description = "Pengaturan", onClick = onSettings) {
                TaskbarIcon(Icons.Outlined.Settings)
            }
            if (bar.clock) {
                ClockTray(active = clockOpen, onClick = onClock, onBounds = onClockBounds)
            }
        }
    }
}

/** RAM bebas dan baterai di baki. Datanya hanya dibaca selama bagian itu tampil. */
@Composable
private fun TrayStatus(showRam: Boolean, showBattery: Boolean, taskOpen: Boolean, onTaskManager: () -> Unit) {
    Row(
        modifier = Modifier.padding(end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        if (showRam) {
            val freeRamMb = rememberDesktopFreeRamMb()
            val level = HomeInfo.ramLevel(freeRamMb)
            val ramTint = when (level) {
                2 -> Color.White.copy(alpha = 0.85f)
                1 -> NuxColors.AmberDark
                else -> AmberUi.Danger
            }
            TrayButton(active = taskOpen, description = "Pengelola tugas", onClick = onTaskManager) {
                Icon(Icons.Outlined.Memory, contentDescription = null, tint = ramTint, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(text = gbText(freeRamMb), color = ramTint, fontSize = 12.sp, maxLines = 1)
            }
        }
        if (showBattery) {
            val battery = rememberBattery()
            if (battery.percent >= 0) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BatteryGlyph(battery, Modifier.size(width = 22.dp, height = 11.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(text = "${battery.percent}%", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp, maxLines = 1)
                }
            }
        }
    }
}

/** Jam dan tanggal di ujung kanan. Pembaruan tiap menit hanya menyusun ulang bagian ini, bukan seluruh taskbar. */
@Composable
private fun ClockTray(active: Boolean, onClick: () -> Unit, onBounds: (Rect) -> Unit) {
    val context = LocalContext.current
    val now = rememberNowMinute()
    val clock = remember(now) { timeText(context, now) }
    val date = remember(now) { shortDate(now) }
    ClockButton(
        active = active,
        time = clock,
        date = date,
        onClick = onClick,
        modifier = Modifier.onGloballyPositioned { onBounds(it.boundsInRoot()) }
    )
}

/** Tombol selebar isinya di baki taskbar (angka RAM): sorot saat disentuh mouse, garis kecil saat jendelanya terbuka. */
@Composable
private fun TrayButton(active: Boolean, description: String, onClick: () -> Unit, content: @Composable () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    val shape = RoundedCornerShape(9.dp)
    Box(
        modifier = Modifier
            .height(36.dp)
            .clip(shape)
            .background(
                when {
                    pressed -> Color.White.copy(alpha = 0.18f)
                    active -> Color.White.copy(alpha = 0.14f)
                    hovered -> Color.White.copy(alpha = 0.10f)
                    else -> Color.Transparent
                },
                shape
            )
            .hoverable(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClickLabel = Tr.t(description),
                onClick = onClick
            )
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) { content() }
        if (active) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .size(width = 14.dp, height = 3.dp)
                    .background(AmberUi.AccentSoft, CircleShape)
            )
        }
    }
}

@Composable
private fun TaskbarIcon(icon: ImageVector) {
    Icon(imageVector = icon, contentDescription = null, tint = Color.White.copy(alpha = 0.9f), modifier = Modifier.size(20.dp))
}

@Composable
private fun TaskbarButton(
    active: Boolean,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    val shape = RoundedCornerShape(9.dp)
    Box(
        modifier = modifier
            .size(40.dp)
            .clip(shape)
            .background(
                when {
                    pressed -> Color.White.copy(alpha = 0.18f)
                    active -> Color.White.copy(alpha = 0.14f)
                    hovered -> Color.White.copy(alpha = 0.10f)
                    else -> Color.Transparent
                },
                shape
            )
            .hoverable(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClickLabel = Tr.t(description),
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        content()
        if (active) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 3.dp)
                    .size(width = 14.dp, height = 3.dp)
                    .background(AmberUi.AccentSoft, CircleShape)
            )
        }
    }
}

/** Tanda AmberLauncher: permata heksagon berwarna aksen, dipakai sebagai tombol Mulai. */
@Composable
private fun GemMark(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.minDimension
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = w * 0.48f
        val dx = r * 0.866f
        val dy = r * 0.5f
        val top = Offset(cx, cy - r)
        val ur = Offset(cx + dx, cy - dy)
        val lr = Offset(cx + dx, cy + dy)
        val bottom = Offset(cx, cy + r)
        val ll = Offset(cx - dx, cy + dy)
        val ul = Offset(cx - dx, cy - dy)
        val mid = Offset(cx, cy)
        val base = AmberUi.Accent
        drawFace(lerp(base, Color.White, 0.40f), top, ur, mid, ul)
        drawFace(base, ul, mid, bottom, ll)
        drawFace(lerp(base, Color.Black, 0.30f), ur, lr, bottom, mid)
    }
}

@Composable
private fun BatteryGlyph(battery: BatteryState, modifier: Modifier = Modifier) {
    val fill = when {
        battery.charging -> AmberUi.ModrinthGreen
        battery.percent <= 15 -> AmberUi.Danger
        else -> Color.White.copy(alpha = 0.88f)
    }
    Canvas(modifier) {
        val nub = size.width * 0.09f
        val bodyW = size.width - nub
        val stroke = 1.2.dp.toPx()
        val r = CornerRadius(size.height * 0.28f)
        drawRoundRect(
            Color.White.copy(alpha = 0.55f),
            size = androidx.compose.ui.geometry.Size(bodyW, size.height),
            cornerRadius = r,
            style = Stroke(width = stroke)
        )
        val inner = stroke + 1.dp.toPx()
        val fullW = bodyW - inner * 2f
        val w = (fullW * (battery.percent.coerceIn(0, 100) / 100f)).coerceAtLeast(if (battery.percent > 0) 1.5f else 0f)
        drawRoundRect(
            fill,
            topLeft = Offset(inner, inner),
            size = androidx.compose.ui.geometry.Size(w, size.height - inner * 2f),
            cornerRadius = CornerRadius(size.height * 0.14f)
        )
        drawRoundRect(
            Color.White.copy(alpha = 0.55f),
            topLeft = Offset(bodyW + 0.5f, size.height * 0.30f),
            size = androidx.compose.ui.geometry.Size(nub - 0.5f, size.height * 0.40f),
            cornerRadius = CornerRadius(1f)
        )
    }
}

@Composable
private fun ClockButton(active: Boolean, time: String, date: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    val shape = RoundedCornerShape(9.dp)
    Column(
        modifier = modifier
            .height(40.dp)
            .clip(shape)
            .background(
                when {
                    pressed -> Color.White.copy(alpha = 0.18f)
                    active -> Color.White.copy(alpha = 0.14f)
                    hovered -> Color.White.copy(alpha = 0.10f)
                    else -> Color.Transparent
                },
                shape
            )
            .hoverable(interaction)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 10.dp),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.Center
    ) {
        Text(text = time, color = AmberUi.Text, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1)
        Text(text = date, color = AmberUi.TextDim, fontSize = 11.sp, maxLines = 1)
    }
}

@Composable
private fun ClockFlyout(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val now = rememberNowMinute()
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .width(236.dp)
            .clip(shape)
            .amberGlass(shape, AmberGlassKind.Home)
            .blockPointer()
            .padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        Text(
            text = remember(now) { timeText(context, now) },
            color = AmberUi.Text,
            fontSize = 34.sp,
            fontFamily = AmberFonts.clockFamily,
            fontWeight = if (AmberFonts.clockFamily == null) FontWeight.Light else FontWeight.Bold,
            maxLines = 1
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = remember(now) { longDate(now) },
            color = AmberUi.TextDim,
            fontSize = 13.sp,
            lineHeight = 17.sp
        )
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// Menu Mulai
// ---------------------------------------------------------------------------------------------------------------------

@Composable
private fun StartMenu(
    instances: List<Instance>,
    account: UserAccount?,
    maxHeight: Dp,
    onLaunch: (Instance) -> Unit,
    onAccounts: () -> Unit,
    onSettings: () -> Unit,
    onAbout: () -> Unit,
    onTaskManager: () -> Unit,
    onExitDesktop: () -> Unit,
    modifier: Modifier = Modifier
) {
    var query by remember { mutableStateOf("") }
    val q = query.trim()
    val shown = remember(instances, q) {
        if (q.isEmpty()) {
            instances
        } else {
            instances.filter {
                it.name.contains(q, ignoreCase = true) ||
                    it.mcVersion.contains(q, ignoreCase = true) ||
                    loaderLabel(it.loader).contains(q, ignoreCase = true)
            }
        }
    }
    // Kolom cari tidak pernah fokus sendiri: keyboard layar tidak boleh muncul tiba-tiba hanya karena menu Mulai dibuka.
    // Ketuk kolomnya bila ingin mengetik; Enter menjalankan hasil pertama.
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = modifier
            .width(332.dp)
            .heightIn(max = maxHeight.coerceAtLeast(200.dp))
            .snowCap(cornerRadius = 18.dp, depth = 7.dp, seed = 5)
            .clip(shape)
            .amberGlass(shape, AmberGlassKind.Home)
            .blockPointer()
            .padding(14.dp)
    ) {
        // Kolom cari
        val fieldShape = RoundedCornerShape(11.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .clip(fieldShape)
                .background(Color.White.copy(alpha = 0.08f), fieldShape)
                .border(1.dp, AmberUi.Border, fieldShape)
                .padding(horizontal = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Outlined.Search, contentDescription = null, tint = AmberUi.TextDim, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            BasicTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                textStyle = LocalTextStyle.current.copy(color = AmberUi.Text, fontSize = 14.sp),
                cursorBrush = SolidColor(AmberUi.Accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { shown.firstOrNull()?.let(onLaunch) }),
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) Text(text = "Cari instance...", color = AmberUi.TextDim, fontSize = 14.sp, maxLines = 1)
                        inner()
                    }
                }
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = "Semua instance",
            color = AmberUi.TextDim,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
        )
        if (shown.isEmpty()) {
            Text(
                text = if (instances.isEmpty()) "Belum ada instance." else "Tidak ada instance yang cocok.",
                color = AmberUi.TextDim,
                fontSize = 13.sp,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 12.dp)
            )
        } else {
            LazyColumn(modifier = Modifier.weight(1f, fill = false)) {
                items(shown, key = { it.id }) { inst -> StartRow(inst) { onLaunch(inst) } }
            }
        }
        Spacer(Modifier.height(10.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(AmberUi.Border)
        )
        Spacer(Modifier.height(10.dp))
        // Kaki: akun aktif di kiri, jalan pintas di kanan.
        Row(verticalAlignment = Alignment.CenterVertically) {
            val interaction = remember { MutableInteractionSource() }
            val hovered by interaction.collectIsHoveredAsState()
            val pill = RoundedCornerShape(10.dp)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(pill)
                    .background(if (hovered) Color.White.copy(alpha = 0.10f) else Color.Transparent, pill)
                    .hoverable(interaction)
                    .clickable(interactionSource = interaction, indication = null, onClick = onAccounts)
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(AmberUi.Accent.copy(alpha = 0.55f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    RawText(
                        text = account?.username?.firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
                Spacer(Modifier.width(9.dp))
                RawText(
                    text = account?.username ?: Tr.t("Akun"),
                    color = AmberUi.Text,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(4.dp))
            FooterButton(Icons.Outlined.Memory, "Pengelola tugas", onTaskManager)
            FooterButton(Icons.Outlined.Home, "Tampilan biasa", onExitDesktop)
            FooterButton(Icons.Outlined.Info, "Tentang", onAbout)
            FooterButton(Icons.Outlined.Tune, "Pengaturan", onSettings)
        }
    }
}

@Composable
private fun FooterButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(shape)
            .background(if (hovered) Color.White.copy(alpha = 0.12f) else Color.Transparent, shape)
            .hoverable(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClickLabel = Tr.t(description),
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = Tr.t(description), tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(19.dp))
    }
}

@Composable
private fun StartRow(instance: Instance, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    val shape = RoundedCornerShape(11.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(shape)
            .background(
                when {
                    pressed -> Color.White.copy(alpha = 0.16f)
                    hovered -> Color.White.copy(alpha = 0.09f)
                    else -> Color.Transparent
                },
                shape
            )
            .hoverable(interaction)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        InstanceTile(instance = instance, tile = 36.dp, showShortcut = false)
        Spacer(Modifier.width(11.dp))
        Column(modifier = Modifier.weight(1f)) {
            RawText(
                text = instance.name,
                color = AmberUi.Text,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            RawText(
                text = "${loaderLabel(instance.loader)} · ${instance.mcVersion}",
                color = AmberUi.TextDim,
                fontSize = 11.5.sp,
                maxLines = 1
            )
        }
        if (instance.pinned) {
            Icon(
                Icons.Outlined.Star,
                contentDescription = null,
                tint = AmberUi.AccentSoft,
                modifier = Modifier.size(15.dp)
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// Jam, baterai, dan format teks
// ---------------------------------------------------------------------------------------------------------------------

internal class BatteryState(val percent: Int, val charging: Boolean)

/**
 * Sisa RAM HP untuk baki taskbar (dibulatkan 100 MB supaya angkanya tidak berkedip). Dibaca lewat ActivityManager
 * milik aplikasi sendiri, tanpa izin apa pun, tiap 5 detik, dan berhenti saat launcher tidak di depan.
 */
@Composable
internal fun rememberDesktopFreeRamMb(): Int {
    val context = LocalContext.current.applicationContext
    val resumed = rememberIsResumed()
    val initial = remember { firstFreeRamBucket(context) }
    val state = produceState(initialValue = initial, key1 = resumed) {
        if (!resumed) return@produceState
        while (true) {
            // Panggilan ke sistem: di thread latar supaya layar tidak ikut macet bila sistem lambat menjawab
            value = withContext(Dispatchers.Default) { readFreeRamBucket(context) }
            delay(5000L)
        }
    }
    return state.value
}

/** Waktu sekarang, diperbarui tepat tiap pergantian menit dan berhenti saat launcher tidak di depan. */
@Composable
internal fun rememberNowMinute(): Long {
    val resumed = rememberIsResumed()
    val state = produceState(System.currentTimeMillis(), resumed) {
        if (!resumed) return@produceState
        while (true) {
            value = System.currentTimeMillis()
            delay(60_000L - value % 60_000L + 50L)
        }
    }
    return state.value
}

/** Tingkat baterai dari siaran sistem biasa (tanpa izin), dibaca semenit sekali selama launcher di depan. */
@Composable
internal fun rememberBattery(): BatteryState {
    val context = LocalContext.current.applicationContext
    val resumed = rememberIsResumed()
    val state = produceState(BatteryState(-1, false), resumed) {
        if (!resumed) return@produceState
        while (true) {
            value = readBattery(context)
            delay(60_000L)
        }
    }
    return state.value
}

private fun readBattery(context: Context): BatteryState = try {
    val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
    val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    val percent = if (level >= 0 && scale > 0) (level * 100f / scale).roundToInt() else -1
    BatteryState(
        percent,
        status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
    )
} catch (_: Throwable) {
    BatteryState(-1, false)
}

internal fun appLocale(): Locale = Locale.forLanguageTag(Tr.effective)

internal fun timeText(context: Context, ms: Long): String {
    val pattern = if (android.text.format.DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a"
    return SimpleDateFormat(pattern, appLocale()).format(Date(ms))
}

private fun shortDate(ms: Long): String = DateFormat.getDateInstance(DateFormat.SHORT, appLocale()).format(Date(ms))

private fun longDate(ms: Long): String = DateFormat.getDateInstance(DateFormat.FULL, appLocale()).format(Date(ms))

/** "1,4 GB" dari sisa RAM dalam MB (1 GB = 1024 MB), dengan pemisah desimal sesuai bahasa. */
internal fun gbText(freeMb: Int): String =
    String.format(appLocale(), "%.1f GB", freeMb.coerceAtLeast(0) / 1024f)
