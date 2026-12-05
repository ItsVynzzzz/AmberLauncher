package com.israadev.nuxlauncher.ui.screens

import androidx.activity.compose.BackHandler
import com.israadev.nuxlauncher.ui.i18n.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import com.israadev.nuxlauncher.ui.components.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import com.israadev.nuxlauncher.ui.i18n.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import com.israadev.nuxlauncher.ui.control.drawControlButton
import com.israadev.nuxlauncher.ui.control.isHideGuiButton
import com.israadev.nuxlauncher.ui.control.isMenuPill
import com.israadev.nuxlauncher.ui.control.shownWidthDp
import com.israadev.nuxlauncher.ui.control.drawControlJoystick
import com.israadev.nuxlauncher.ui.control.drawControlScroll
import com.israadev.nuxlauncher.ui.control.skinSpecFor
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.israadev.nuxlauncher.core.controls.ControlLayoutManager
import com.israadev.nuxlauncher.core.controls.ControlLook
import com.israadev.nuxlauncher.core.controls.EditorGrid
import com.israadev.nuxlauncher.core.controls.MacroScript
import com.israadev.nuxlauncher.core.controls.models.ControlShowMode
import com.israadev.nuxlauncher.core.controls.models.CustomControlButton
import com.israadev.nuxlauncher.ui.components.NuxButton
import com.israadev.nuxlauncher.ui.components.NuxCard
import com.israadev.nuxlauncher.ui.dialogs.NuxKeyPickerDialog
import com.movtery.inputmap.keycodes.LwjglGlfwKeycode
import java.util.UUID

/**
 * Seperti coerceIn, tapi tidak melempar galat bila rentangnya terbalik (tombol lebih besar dari
 * layar, mungkin sejak batas ukuran dinaikkan): pusatnya dipasang di tengah rentang.
 */
private fun Float.clampCenter(lo: Float, hi: Float): Float =
    if (lo > hi) (lo + hi) / 2f else coerceIn(lo, hi)

/** Batas posisi pusat tombol dalam persen layar supaya seluruh tombol tetap di layar (sama dengan saat digeser). */
private fun centerRange(sizePx: Float, screenPx: Float): ClosedFloatingPointRange<Float> {
    val half = if (screenPx > 0f) sizePx / 2f / screenPx * 100f else 0f
    return if (half < 50f) half..(100f - half) else 50f..50f
}

/** Jarak bar atas dari tepi layar selama belum pernah digeser. */
private val TOOLBAR_TOP = 12.dp

/** Pilihan "lihat" di editor: semua tombol, atau hanya yang tampil saat main / saat menu. */
private const val VIEW_ALL = "ALL"

/** Tombol sistem selalu terlihat di semua tampilan; tombol biasa mengikuti mode tampilnya. */
private fun editorShows(b: CustomControlButton, view: String): Boolean =
    view == VIEW_ALL || b.isSystem || ControlShowMode.visible(b.showMode, view == ControlShowMode.MENU)

/**
 * Mata yang berdiri sendiri tidak ditampilkan selama ada pil menu: di game Java dan Starling fungsinya sudah ada di
 * pil (gerigi + mata), jadi tombolnya tidak digambar dan tidak perlu diatur.
 */
private fun editorHides(b: CustomControlButton, hasPill: Boolean): Boolean = hasPill && b.isHideGuiButton()

@Composable
fun CustomGuiEditorScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    isIngame: Boolean = false
) {
    val context = LocalContext.current
    val savedButtons by ControlLayoutManager.buttons.collectAsState()

    // Working local copy of buttons for live editing
    var buttonsList by remember { mutableStateOf(savedButtons.ifEmpty { ControlLayoutManager.getDefaultButtons() }) }
    var selectedButtonId by remember { mutableStateOf<String?>(null) }
    var showKeyPickerForButtonId by remember { mutableStateOf<String?>(null) }
    var keyPickerTargetMode by remember { mutableStateOf("MAIN") } // "MAIN", "COMBO", atau "STEP_<TAP|HOLD|DOWN|UP>"
    // Tombol yang sedang disusun makro "Urutan Aksi"-nya di layar Pembuat Makro (null = tertutup).
    var showMacroBuilderForId by remember { mutableStateOf<String?>(null) }
    var showResetConfirmDialog by remember { mutableStateOf(false) }
    // Dialog pengaturan tombol terpilih, tab yang terakhir dibuka, dan mode pratinjau (dialog disingkirkan
    // sementara supaya hasil ubahan terlihat).
    var showSettings by remember { mutableStateOf(false) }
    var settingsTab by remember { mutableStateOf(ControlButtonTab.INFO) }
    var previewing by remember { mutableStateOf(false) }
    // Tampilan editor: VIEW_ALL, GAME, atau MENU (sama dengan nilai ControlShowMode).
    var viewMode by remember { mutableStateOf(VIEW_ALL) }
    // Tombol "UI": menyembunyikan panel atas dan bawah supaya tombol kontrol mudah digeser.
    var uiHidden by remember { mutableStateOf(false) }
    // Mode grid: tombol yang digeser menempel ke garis.
    var gridMode by remember { mutableStateOf(ControlEditorPrefs.grid(context)) }
    // Tempat bar atas sebagai bagian 0..1 dari ruang kosong layar (null = tengah atas), dan ukurannya.
    var barPosition by remember { mutableStateOf(ControlEditorPrefs.barPosition(context)) }
    var barSize by remember { mutableStateOf(IntSize.Zero) }

    LaunchedEffect(Unit) {
        ControlLayoutManager.init(context)
        if (ControlLayoutManager.buttons.value.isNotEmpty()) {
            buttonsList = ControlLayoutManager.buttons.value
        }
    }

    LaunchedEffect(savedButtons) {
        if (savedButtons.isNotEmpty() && buttonsList.isEmpty()) {
            buttonsList = savedButtons
        }
    }

    val selectedButton = remember(buttonsList, selectedButtonId) {
        buttonsList.firstOrNull { it.id == selectedButtonId }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(if (isIngame) Color.Black.copy(alpha = 0.40f) else Color(0xFF0E0E0E))
    ) {
        val screenWidthPx = constraints.maxWidth.toFloat()
        val screenHeightPx = constraints.maxHeight.toFloat()
        val density = LocalDensity.current

        // 1. Latar editor: garis grid saat mode grid aktif, selain itu titik-titik.
        val showGrid = gridMode && !previewing
        Canvas(modifier = Modifier.fillMaxSize()) {
            val dotColor = if (isIngame) Color.White.copy(alpha = 0.20f) else Color(0xFF242424)
            var guideLineColor = if (isIngame) Color.White.copy(alpha = 0.15f) else Color(0xFF242424).copy(alpha = 0.6f)
            if (showGrid) {
                // Garisnya sama persis dengan yang dipakai saat tombol ditempelkan (EditorGrid).
                val cell = EditorGrid.CELL_DP.dp.toPx()
                val lineColor = Color.White.copy(alpha = if (isIngame) 0.12f else 0.08f)
                var x = EditorGrid.firstLine(size.width, cell)
                while (x <= size.width) {
                    drawLine(lineColor, start = Offset(x, 0f), end = Offset(x, size.height), strokeWidth = 1f)
                    x += cell
                }
                var y = EditorGrid.firstLine(size.height, cell)
                while (y <= size.height) {
                    drawLine(lineColor, start = Offset(0f, y), end = Offset(size.width, y), strokeWidth = 1f)
                    y += cell
                }
                guideLineColor = Color(0xFFFFD60A).copy(alpha = 0.35f)
            } else {
                val step = 32.dp.toPx()
                var x = step
                while (x < size.width) {
                    var y = step
                    while (y < size.height) {
                        drawCircle(dotColor, radius = 1.5.dp.toPx(), center = Offset(x, y))
                        y += step
                    }
                    x += step
                }
            }

            // Center guide lines
            drawLine(
                color = guideLineColor,
                start = Offset(size.width / 2f, 0f),
                end = Offset(size.width / 2f, size.height),
                strokeWidth = 1.dp.toPx()
            )
            drawLine(
                color = guideLineColor,
                start = Offset(0f, size.height / 2f),
                end = Offset(size.width, size.height / 2f),
                strokeWidth = 1.dp.toPx()
            )
        }

        // 2. Interactive Draggable Buttons on Screen
        val hasPill = buttonsList.any { it.isMenuPill() }
        buttonsList.filter { editorShows(it, viewMode) && !editorHides(it, hasPill) }.forEach { btn ->
            // Saat pratinjau, sorotan dimatikan supaya tampilan aslinya yang terlihat.
            val isSelected = btn.id == selectedButtonId && !previewing
            val btnWidthPx = with(density) { btn.shownWidthDp().dp.toPx() }
            val btnHeightPx = with(density) { btn.heightDp.dp.toPx() }

            // Convert percentage coordinates to pixel center
            val centerX = screenWidthPx * (btn.xPercent / 100f)
            val centerY = screenHeightPx * (btn.yPercent / 100f)

            val leftPx = (centerX - btnWidthPx / 2f).coerceIn(0f, (screenWidthPx - btnWidthPx).coerceAtLeast(0f))
            val topPx = (centerY - btnHeightPx / 2f).coerceIn(0f, (screenHeightPx - btnHeightPx).coerceAtLeast(0f))

            val leftDp = with(density) { leftPx.toDp() }
            val topDp = with(density) { topPx.toDp() }

            // guide = true: tombol yang dipudarkan (sampai 0%) tetap tampak sebagai garis putus-putus di editor saja.
            val spec = remember(btn) { skinSpecFor(btn, guide = true) }

            Box(
                modifier = Modifier
                    .offset(x = leftDp, y = topDp)
                    .size(width = btn.shownWidthDp().dp, height = btn.heightDp.dp)
                    // Gambar yang sama persis dengan di dalam game (ControlSkin).
                    .drawBehind {
                        when {
                            btn.isJoystick -> drawControlJoystick(
                                btn.opacity, Offset.Zero, false, false, isSelected,
                                tint = ControlLook.normalizeColor(btn.color), guide = true
                            )
                            btn.isScroll -> drawControlScroll(spec, false, isSelected)
                            else -> drawControlButton(spec, false, isSelected)
                        }
                    }
                    .pointerInput(btn.id) {
                        detectTapGestures {
                            selectedButtonId = btn.id
                            previewing = false
                            showSettings = true
                        }
                    }
                    .pointerInput(btn.id, screenWidthPx, screenHeightPx) {
                        // Pusat tombol menurut jari, sebelum ditempelkan ke grid. Disimpan terpisah supaya
                        // geseran kecil tidak hilang saat tombol masih menempel di satu garis.
                        var finger = Offset.Zero
                        detectDragGestures(
                            // Menggeser hanya memindahkan tombol, tidak membuka dialog.
                            onDragStart = {
                                selectedButtonId = btn.id
                                buttonsList.firstOrNull { it.id == btn.id }?.let { start ->
                                    finger = Offset(
                                        screenWidthPx * (start.xPercent / 100f),
                                        screenHeightPx * (start.yPercent / 100f)
                                    )
                                }
                            },
                            onDragEnd = { if (!previewing) selectedButtonId = null },
                            onDragCancel = { if (!previewing) selectedButtonId = null },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                val currentBtn = buttonsList.firstOrNull { it.id == btn.id } ?: return@detectDragGestures

                                // Ukuran dibaca dari tombol saat ini (bukan yang ditangkap saat composition),
                                // supaya batas geser ikut berubah setelah slider ukuran digeser. Tombol yang
                                // lebih besar dari layar dipusatkan dan tidak membuat galat.
                                val widthPx = with(density) { currentBtn.shownWidthDp().dp.toPx() }
                                val heightPx = with(density) { currentBtn.heightDp.dp.toPx() }
                                val halfW = widthPx / 2f
                                val halfH = heightPx / 2f
                                finger = Offset(
                                    (finger.x + dragAmount.x).clampCenter(halfW, screenWidthPx - halfW),
                                    (finger.y + dragAmount.y).clampCenter(halfH, screenHeightPx - halfH)
                                )

                                var newCenterX = finger.x
                                var newCenterY = finger.y
                                if (gridMode) {
                                    val cell = with(density) { EditorGrid.CELL_DP.dp.toPx() }
                                    newCenterX = EditorGrid.snap(finger.x - halfW, widthPx, screenWidthPx, cell) + halfW
                                    newCenterY = EditorGrid.snap(finger.y - halfH, heightPx, screenHeightPx, cell) + halfH
                                }

                                val newXPercent = (newCenterX / screenWidthPx) * 100f
                                val newYPercent = (newCenterY / screenHeightPx) * 100f

                                buttonsList = buttonsList.map {
                                    if (it.id == btn.id) it.copy(xPercent = newXPercent, yPercent = newYPercent) else it
                                }
                            }
                        )
                    }
            )
        }

        // Panel Kembali, bar atas, dan pilihan tampilan: disembunyikan oleh tombol UI.
        if (!uiHidden && !previewing) {
            // 3. TOP ACTION BAR (Clean & Un-clipped Floating Header)
            // Top-Left: Kembali / Selesai In-Game Button
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(16.dp)
                    .background(if (isIngame) Color(0xFFFFD60A) else Color(0xFF171717), RoundedCornerShape(8.dp))
                    .border(1.2.dp, if (isIngame) Color(0xFFE9E4CC) else Color(0xFF2E2E2E), RoundedCornerShape(8.dp))
                    .clickable {
                        if (isIngame) {
                            ControlLayoutManager.saveButtons(context, buttonsList)
                            Toast.makeText(context, "✓ Layout tombol in-game disimpan!", Toast.LENGTH_SHORT).show()
                        }
                        onNavigateBack()
                    }
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (isIngame) Icons.Outlined.Check else Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = if (isIngame) "Selesai" else "Kembali",
                        tint = if (isIngame) Color(0xFF111111) else Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (isIngame) "SELESAI" else "KEMBALI",
                        color = if (isIngame) Color(0xFF111111) else Color.White,
                        fontWeight = FontWeight.Black,
                        fontSize = 11.sp
                    )
                }
            }

            // 3b. Pilih tampilan: semua tombol, hanya yang tampil saat main, atau hanya saat menu (inventori, chat, jeda).
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 6.dp)
                    .background(Color(0xFF171717), RoundedCornerShape(10.dp))
                    .border(1.5.dp, Color(0xFF2E2E2E), RoundedCornerShape(10.dp))
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(
                    VIEW_ALL to "Semua tombol",
                    ControlShowMode.GAME to "Saat main",
                    ControlShowMode.MENU to "Saat menu"
                ).forEach { (viewKey, viewLabel) ->
                    val chosen = viewMode == viewKey
                    Box(
                        modifier = Modifier
                            .background(if (chosen) Color(0xFFFFD60A) else Color(0xFF262626), RoundedCornerShape(6.dp))
                            .clickable {
                                viewMode = viewKey
                                // Tombol terpilih yang tidak ikut tampil di tampilan baru dilepas dari pilihan.
                                val sel = buttonsList.firstOrNull { it.id == selectedButtonId }
                                if (sel != null && !editorShows(sel, viewKey)) selectedButtonId = null
                            }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            viewLabel,
                            fontWeight = FontWeight.Black,
                            fontSize = 10.sp,
                            color = if (chosen) Color(0xFF111111) else Color.White,
                            maxLines = 1
                        )
                    }
                }
            }

            // 3c. Bar atas ringkas (tombol baru, joystick, reset, simpan). Bisa dipindah lewat pegangan titik tiga;
            //     digambar setelah panel lain supaya pegangannya tidak tertutup.
            ControlEditorToolbar(
                onDrag = { drag ->
                    val freeX = (screenWidthPx - barSize.width).coerceAtLeast(1f)
                    val freeY = (screenHeightPx - barSize.height).coerceAtLeast(1f)
                    val from = barPosition
                        ?: Offset(0.5f, (with(density) { TOOLBAR_TOP.toPx() } / freeY).coerceIn(0f, 1f))
                    barPosition = Offset(
                        (from.x + drag.x / freeX).coerceIn(0f, 1f),
                        (from.y + drag.y / freeY).coerceIn(0f, 1f)
                    )
                },
                onDragEnd = { barPosition?.let { ControlEditorPrefs.saveBarPosition(context, it) } },
                onAddButton = {
                    val newBtn = CustomControlButton(
                        id = "btn_" + UUID.randomUUID().toString().take(6),
                        name = "NEW",
                        keyCode = LwjglGlfwKeycode.GLFW_KEY_SPACE,
                        xPercent = 50f,
                        yPercent = 50f,
                        widthDp = 52,
                        heightDp = 48,
                        showMode = if (viewMode == VIEW_ALL) ControlShowMode.ALWAYS else viewMode
                    )
                    buttonsList = buttonsList + newBtn
                    selectedButtonId = newBtn.id
                    // Langsung pilih fungsinya, tidak perlu cari tombol "Ubah" dulu.
                    keyPickerTargetMode = "MAIN"
                    showKeyPickerForButtonId = newBtn.id
                    Toast.makeText(context, "Tombol baru ditambahkan di tengah layar!", Toast.LENGTH_SHORT).show()
                },
                onAddJoystick = {
                    val newJoy = CustomControlButton(
                        id = "joy_" + UUID.randomUUID().toString().take(6),
                        name = "JOYSTICK",
                        isJoystick = true,
                        xPercent = 20f,
                        yPercent = 70f,
                        widthDp = 130,
                        heightDp = 130,
                        cornerRadiusDp = 65,
                        opacity = 0.85f,
                        showMode = if (viewMode == VIEW_ALL) ControlShowMode.ALWAYS else viewMode
                    )
                    buttonsList = buttonsList + newJoy
                    selectedButtonId = newJoy.id
                    Toast.makeText(context, "Joystick WASD ditambahkan!", Toast.LENGTH_SHORT).show()
                },
                onReset = { showResetConfirmDialog = true },
                onSave = {
                    ControlLayoutManager.saveButtons(context, buttonsList)
                    Toast.makeText(context, "✓ Layout GUI berhasil disimpan!", Toast.LENGTH_SHORT).show()
                },
                modifier = barPosition.let { position ->
                    if (position == null) Modifier.align(Alignment.TopCenter).padding(top = TOOLBAR_TOP)
                    // Alignment "absolute": tidak dicerminkan pada bahasa kanan-ke-kiri, sama seperti arah geseran.
                    else Modifier.align(BiasAbsoluteAlignment(position.x * 2f - 1f, position.y * 2f - 1f))
                }.onSizeChanged { barSize = it }
            )
        }

        // 4. Dialog pengaturan tombol (bertab), dibuka dengan mengetuk tombol.
        if (showSettings && selectedButton != null) {
            val targetId = selectedButton.id

            fun update(transform: (CustomControlButton) -> CustomControlButton) {
                buttonsList = buttonsList.map { if (it.id == targetId) transform(it) else it }
            }

            fun close() {
                showSettings = false
                selectedButtonId = null
            }

            ControlButtonDialog(
                button = selectedButton,
                tab = settingsTab,
                onTabChange = { settingsTab = it },
                xRange = with(density) { centerRange(selectedButton.shownWidthDp().dp.toPx(), screenWidthPx) },
                yRange = with(density) { centerRange(selectedButton.heightDp.dp.toPx(), screenHeightPx) },
                onUpdate = { update(it) },
                onShowModeChange = { mode ->
                    update { it.copy(showMode = mode) }
                    // Ikuti tombolnya: kalau tidak lagi tampil di tampilan ini, pindah ke tampilan barunya.
                    if (viewMode != VIEW_ALL && !ControlShowMode.visible(mode, viewMode == ControlShowMode.MENU)) {
                        viewMode = mode
                    }
                },
                onPickKey = { mode ->
                    keyPickerTargetMode = mode
                    showKeyPickerForButtonId = targetId
                },
                onOpenMacroBuilder = { showMacroBuilderForId = targetId },
                onPreview = {
                    showSettings = false
                    previewing = true
                },
                onDuplicate = {
                    // Salinan digeser sedikit ke arah tengah layar supaya tidak menumpuk persis.
                    val source = selectedButton
                    val copy = source.copy(
                        id = (if (source.isJoystick) "joy_" else "btn_") + UUID.randomUUID().toString().take(6),
                        xPercent = source.xPercent + if (source.xPercent <= 50f) 8f else -8f,
                        yPercent = source.yPercent + if (source.yPercent <= 50f) 8f else -8f
                    )
                    buttonsList = buttonsList + copy
                    showSettings = false
                    selectedButtonId = copy.id
                    Toast.makeText(context, "Tombol diduplikat", Toast.LENGTH_SHORT).show()
                },
                onDelete = {
                    buttonsList = buttonsList.filter { it.id != targetId }
                    close()
                    Toast.makeText(context, "Tombol dihapus", Toast.LENGTH_SHORT).show()
                },
                onDismiss = { close() }
            )
        }

        // 4b. Pratinjau: hanya tombol kontrol dan satu jalan pulang ke dialog.
        if (previewing && selectedButton != null) {
            fun backToSettings() {
                previewing = false
                showSettings = true
            }
            BackHandler { backToSettings() }
            Row(
                modifier = Modifier
                    // Tombol yang sedang diatur berada di atas layar: jalan pulangnya pindah ke bawah.
                    .align(if (selectedButton.yPercent < 30f) Alignment.BottomCenter else Alignment.TopCenter)
                    .padding(vertical = 16.dp)
                    .background(Color(0xE6111111), RoundedCornerShape(20.dp))
                    .border(1.2.dp, Color(0xFFFFD60A), RoundedCornerShape(20.dp))
                    .clickable { backToSettings() }
                    .padding(horizontal = 16.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = null,
                    tint = Color(0xFFFFE566),
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Kembali ke pengaturan",
                    color = Color(0xFFFFE566),
                    fontWeight = FontWeight.Black,
                    fontSize = 11.sp
                )
            }
        }

        // 5. In-Game Mode Floating Status Badge
        if (isIngame && !uiHidden && !previewing) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 12.dp)
                    .background(Color(0xCC111111), RoundedCornerShape(20.dp))
                    .border(1.dp, Color(0x66FFD60A), RoundedCornerShape(20.dp))
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .background(Color(0xFFFFD60A), CircleShape)
                    )
                    Spacer(modifier = Modifier.width(7.dp))
                    Text(
                        text = "MODE IN-GAME · Geser tombol sesuai HUD game lalu klik SELESAI",
                        color = Color(0xFFFFE566),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // 6. Panel sudut kanan bawah (terlihat kecuali saat pratinjau): mode grid, dan tombol "UI" yang
        //    menyembunyikan / menampilkan Kembali, bar atas, dan pilihan tampilan supaya tombol kontrol di
        //    belakangnya bisa digeser tanpa tertutup. Saat UI disembunyikan, panel ini tinggal tombol "UI".
        if (!previewing) {
            ControlEditorCornerBar(
                gridOn = gridMode,
                uiHidden = uiHidden,
                onToggleGrid = {
                    gridMode = !gridMode
                    ControlEditorPrefs.saveGrid(context, gridMode)
                    val message = if (gridMode) "Mode grid aktif: tombol menempel ke garis" else "Mode grid mati"
                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                },
                onToggleUi = { uiHidden = !uiHidden },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 6.dp, bottom = 6.dp)
            )
        }
    }

    // Pembuat Makro (layar penuh untuk menyusun "Urutan Aksi"). Dipasang sebelum pemilih tombol di bawah
    // supaya pemilih tombol (jendela yang dibuat belakangan) tampil di atasnya.
    val macroBuilderButton = showMacroBuilderForId?.let { id -> buttonsList.firstOrNull { it.id == id } }
    if (macroBuilderButton != null) {
        MacroBuilderDialog(
            button = macroBuilderButton,
            onChange = { updated ->
                buttonsList = buttonsList.map { if (it.id == updated.id) updated else it }
            },
            onPickKey = { kind ->
                keyPickerTargetMode = "STEP_$kind"
                showKeyPickerForButtonId = macroBuilderButton.id
            },
            onDismiss = { showMacroBuilderForId = null }
        )
    }

    // Keycode Picker Dialog (pilih kategori lalu ketuk tombol)
    if (showKeyPickerForButtonId != null) {
        val targetId = showKeyPickerForButtonId!!
        val isComboMode = keyPickerTargetMode == "COMBO"
        // Langkah makro Urutan Aksi: tombol/klik yang dipilih menjadi satu langkah baru.
        val isStepMode = keyPickerTargetMode.startsWith("STEP_")
        val targetButton = buttonsList.firstOrNull { it.id == targetId }

        NuxKeyPickerDialog(
            comboMode = isComboMode,
            onDismiss = { showKeyPickerForButtonId = null },
            isCurrent = { k ->
                if (isComboMode || isStepMode || targetButton == null) false
                else if (targetButton.isScroll) k.isScroll
                else if (targetButton.isMouseButton) k.isMouseButton && k.mouseButton == targetButton.mouseButton
                else !k.isScroll && !k.isMouseButton && k.keyCode == targetButton.keyCode
            },
            onPick = { keyOpt ->
                buttonsList = buttonsList.map {
                    if (it.id == targetId) {
                        if (isStepMode) {
                            val token = MacroScript.stepFromPick(keyPickerTargetMode.removePrefix("STEP_"), keyOpt)
                            if (token != null && it.macroSteps.size < MacroScript.MAX_STEPS) {
                                it.copy(macroSteps = it.macroSteps + token)
                            } else it
                        } else if (isComboMode) {
                            val existing = it.macroComboKeys.ifEmpty {
                                if (it.macroComboKey != 0) listOf(it.macroComboKey) else emptyList()
                            }
                            val updated = existing + keyOpt.keyCode
                            it.copy(macroComboKeys = updated, macroComboKey = updated.firstOrNull() ?: 0)
                        } else {
                            it.copy(
                                keyCode = keyOpt.keyCode,
                                isMouseButton = keyOpt.isMouseButton,
                                mouseButton = keyOpt.mouseButton,
                                isScroll = keyOpt.isScroll,
                                name = if (keyOpt.isScroll) "SCROLL"
                                else if (it.name == "NEW" || it.name == "BTN" || it.name == "SCROLL") {
                                    keyOpt.displayName.substringBefore(" ").take(6)
                                } else it.name
                            )
                        }
                    } else it
                }
                showKeyPickerForButtonId = null
            }
        )
    }

    // Reset Confirmation Dialog
    if (showResetConfirmDialog) {
        Dialog(onDismissRequest = { showResetConfirmDialog = false }) {
            com.israadev.nuxlauncher.ui.components.GamepadWindowHook()
            NuxCard(
                modifier = Modifier.width(320.dp),
                backgroundColor = Color(0xFF171717),
                shadowOffset = 6.dp,
                cornerRadius = 16.dp
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Reset Layout GUI?", fontWeight = FontWeight.Black, fontSize = 16.sp, color = Color.White)
                    Text("Semua posisi tombol dan kustomisasi akan dikembalikan ke tata letak awal standar AmberLauncher.", fontSize = 12.sp, color = Color(0xFFE9E4CC))

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NuxButton(
                            onClick = { showResetConfirmDialog = false },
                            modifier = Modifier.weight(1f).height(44.dp),
                            backgroundColor = Color(0xFF242424),
                            contentColor = Color.White,
                            shadowOffset = 2.dp
                        ) {
                            Text("BATAL", fontWeight = FontWeight.Black, fontSize = 11.sp, color = Color.White)
                        }

                        NuxButton(
                            onClick = {
                                buttonsList = ControlLayoutManager.getDefaultButtons()
                                selectedButtonId = null
                                showResetConfirmDialog = false
                                Toast.makeText(context, "Layout direset ke standar", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.weight(1f).height(44.dp),
                            backgroundColor = Color(0xFFC62828),
                            contentColor = Color.White,
                            shadowOffset = 2.dp
                        ) {
                            Text("RESET", fontWeight = FontWeight.Black, fontSize = 11.sp, color = Color.White)
                        }
                    }
                }
            }
        }
    }
}
