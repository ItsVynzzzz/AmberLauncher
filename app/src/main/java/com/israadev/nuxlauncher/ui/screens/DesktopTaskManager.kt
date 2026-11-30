package com.israadev.nuxlauncher.ui.screens

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material3.Icon
import androidx.compose.material3.Text as RawText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.israadev.nuxlauncher.core.crash.CrashManager
import com.israadev.nuxlauncher.core.horizon.StarlingEngine
import com.israadev.nuxlauncher.core.perf.TaskMonitor
import com.israadev.nuxlauncher.core.perf.TaskProcess
import com.israadev.nuxlauncher.core.perf.TaskSnapshot
import com.israadev.nuxlauncher.ui.components.clickable
import com.israadev.nuxlauncher.ui.components.rememberIsResumed
import com.israadev.nuxlauncher.ui.i18n.Text
import com.israadev.nuxlauncher.ui.i18n.Tr
import com.israadev.nuxlauncher.ui.theme.AmberGlassKind
import com.israadev.nuxlauncher.ui.theme.AmberUi
import com.israadev.nuxlauncher.ui.theme.NuxColors
import com.israadev.nuxlauncher.ui.theme.amberGlass
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/*
 * Pengelola Tugas untuk Mode Desktop: jendela kecil yang bisa digeser di atas desktop, dibuka dari angka RAM di
 * taskbar, menu Mulai, atau menu klik kanan desktop.
 *
 *  - Tab Proses: semua proses AmberLauncher sendiri (launcher, game Java, mesin Rust, installer) dengan CPU dan memori,
 *    plus tombol Akhiri tugas untuk game yang macet.
 *  - Tab Kinerja: grafik 90 detik terakhir untuk memori HP dan CPU, penyimpanan, suhu baterai, dan status panas.
 *
 * Hanya membaca data milik aplikasi sendiri dan status HP yang boleh dibaca tanpa izin (lihat TaskMonitor). Tidak ada
 * izin baru, tidak ada daftar aplikasi lain, tidak ada data yang dikirim keluar. Data hanya dibaca selama jendela
 * terbuka dan launcher di depan (tiap 1,5 detik, di thread latar), dan berhenti begitu jendela ditutup.
 */

private const val TASK_HISTORY = 60
private const val TASK_POLL_MS = 1500L

internal val TaskWindowWidth = 460.dp
internal val TaskWindowHeight = 404.dp
internal val TaskTitleHeight = 38.dp

private val CpuColor = NuxColors.SkyBlueDark

/** Riwayat pembacaan untuk grafik: nilai 0 - 1, terlama di kiri. */
internal class TaskHistory(val latest: TaskSnapshot?, val ram: List<Float>, val cpu: List<Float>) {
    fun plus(sample: TaskSnapshot): TaskHistory {
        val nextRam = (ram + sample.ramUsedPercent / 100f).takeLast(TASK_HISTORY)
        val nextCpu = if (sample.appCpuPercent >= 0f) {
            (cpu + sample.appCpuPercent / 100f).takeLast(TASK_HISTORY)
        } else {
            cpu
        }
        return TaskHistory(sample, nextRam, nextCpu)
    }

    companion object {
        val Empty = TaskHistory(null, emptyList(), emptyList())
    }
}

/** Membaca TaskMonitor tiap 1,5 detik selama composable ini hidup dan launcher di depan. */
@Composable
private fun rememberTaskHistory(): TaskHistory {
    val context = LocalContext.current.applicationContext
    val resumed = rememberIsResumed()
    val state = produceState(TaskHistory.Empty, resumed) {
        if (!resumed) return@produceState
        val monitor = TaskMonitor(context)
        // Lanjut dari riwayat yang ada (mis. setelah kembali dari game) supaya grafiknya tidak mulai dari kosong.
        var history = value
        while (true) {
            val sample = withContext(Dispatchers.IO) { monitor.sample() }
            history = history.plus(sample)
            value = history
            delay(TASK_POLL_MS)
        }
    }
    return state.value
}

private fun processLabel(p: TaskProcess): String = when (p.suffix) {
    "" -> "AmberLauncher"
    "game" -> "Minecraft (Java)"
    "rust" -> "Minecraft (${StarlingEngine.DISPLAY_NAME})"
    "forge" -> Tr.t("Installer Forge")
    "launcher" -> Tr.t("Peluncur mesin")
    "diagnostics" -> Tr.t("Diagnostik mesin")
    "vkcheck" -> Tr.t("Cek Vulkan")
    else -> p.suffix
}

private fun processIcon(suffix: String): ImageVector = when (suffix) {
    "" -> Icons.Outlined.Home
    "game", "rust" -> Icons.Filled.PlayArrow
    "forge" -> Icons.Outlined.Extension
    else -> Icons.Outlined.Info
}

/**
 * Mengakhiri satu proses. Game yang ditutup dari sini tidak lewat jalur keluar normalnya, jadi catatan sesinya dihapus
 * dulu supaya panel "game crash" tidak muncul palsu saat launcher dibuka lagi. Hanya proses milik aplikasi ini yang
 * boleh diakhiri Android dengan cara ini.
 */
private fun endTask(context: Context, p: TaskProcess) {
    try {
        if (p.suffix == "game" || p.suffix == "rust") CrashManager.onGameSessionEnded(context)
        android.os.Process.killProcess(p.pid)
    } catch (_: Throwable) {
    }
}

private fun sizeText(mb: Long): String = when {
    mb < 0L -> "-"
    mb >= 1024L -> String.format(appLocale(), "%.1f GB", mb / 1024f)
    else -> "$mb MB"
}

private fun percentText(percent: Float): String = if (percent < 0f) "-" else "${percent.roundToInt()}%"

private fun tempText(celsius: Float): String =
    if (celsius < 0f) "-" else String.format(Locale.ROOT, "%d °C", celsius.roundToInt())

private fun thermalText(level: Int): String = when (level) {
    0 -> "Normal"
    1 -> "Hangat"
    2 -> "Panas"
    3 -> "Sangat panas"
    else -> "-"
}

// ---------------------------------------------------------------------------------------------------------------------
// Jendela
// ---------------------------------------------------------------------------------------------------------------------

@Composable
internal fun TaskManagerWindow(
    width: Dp,
    height: Dp,
    onClose: () -> Unit,
    onDrag: (Offset) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val history = rememberTaskHistory()
    val snapshot = history.latest
    var tab by remember { mutableStateOf(0) }
    var selectedName by remember { mutableStateOf<String?>(null) }
    var confirming by remember { mutableStateOf(false) }

    // Proses yang dipilih sudah hilang (mati sendiri atau sudah diakhiri): lepas pilihan.
    LaunchedEffect(snapshot) {
        val current = snapshot ?: return@LaunchedEffect
        val name = selectedName
        if (name != null && current.processes.none { it.name == name }) {
            selectedName = null
            confirming = false
        }
    }

    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = modifier
            .width(width)
            .height(height)
            .clip(shape)
            .amberGlass(shape, AmberGlassKind.Home)
            .blockPointer()
    ) {
        WindowTitleBar(onClose = onClose, onDrag = onDrag)
        WindowTabs(tab = tab, onTab = { tab = it })
        Box(
            Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            if (tab == 0) {
                ProcessesTab(
                    snapshot = snapshot,
                    compact = height < 340.dp,
                    selectedName = selectedName,
                    confirming = confirming,
                    onSelect = {
                        if (it != selectedName) confirming = false
                        selectedName = it
                    },
                    onAsk = { confirming = true },
                    onCancel = { confirming = false },
                    onConfirm = {
                        val target = snapshot?.processes?.firstOrNull { it.name == selectedName }
                        confirming = false
                        selectedName = null
                        if (target != null && target.suffix.isNotEmpty()) endTask(context, target)
                    }
                )
            } else {
                PerformanceTab(history)
            }
        }
    }
}

@Composable
private fun WindowTitleBar(onClose: () -> Unit, onDrag: (Offset) -> Unit) {
    val moveBy by rememberUpdatedState(onDrag)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(TaskTitleHeight)
            .background(Color.White.copy(alpha = 0.05f))
            .pointerInput(Unit) {
                detectDragGestures { change, delta ->
                    change.consume()
                    moveBy(delta)
                }
            }
            .padding(start = 12.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Outlined.Memory, contentDescription = null, tint = AmberUi.AccentSoft, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            text = "Pengelola tugas",
            color = AmberUi.Text,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.weight(1f)
        )
        CloseButton(onClose)
    }
}

@Composable
private fun CloseButton(onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(shape)
            .background(if (hovered) AmberUi.Danger.copy(alpha = 0.85f) else Color.Transparent, shape)
            .hoverable(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClickLabel = Tr.t("Tutup"),
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            Icons.Outlined.Close,
            contentDescription = Tr.t("Tutup"),
            tint = Color.White.copy(alpha = 0.9f),
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun WindowTabs(tab: Int, onTab: (Int) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(36.dp)
            .drawBehind {
                drawLine(
                    Color.White.copy(alpha = 0.10f),
                    Offset(0f, size.height - 0.5f),
                    Offset(size.width, size.height - 0.5f),
                    1.dp.toPx()
                )
            }
            .padding(horizontal = 8.dp)
    ) {
        WindowTab("Proses", tab == 0) { onTab(0) }
        WindowTab("Kinerja", tab == 1) { onTab(1) }
    }
}

@Composable
private fun WindowTab(label: String, selected: Boolean, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)
    Box(
        modifier = Modifier
            .fillMaxHeight()
            .clip(shape)
            .background(if (hovered && !selected) Color.White.copy(alpha = 0.07f) else Color.Transparent, shape)
            .hoverable(interaction)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) AmberUi.Text else AmberUi.TextDim,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1
        )
        if (selected) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(AmberUi.AccentSoft, CircleShape)
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// Tab Proses
// ---------------------------------------------------------------------------------------------------------------------

@Composable
private fun ProcessesTab(
    snapshot: TaskSnapshot?,
    compact: Boolean,
    selectedName: String?,
    confirming: Boolean,
    onSelect: (String) -> Unit,
    onAsk: () -> Unit,
    onCancel: () -> Unit,
    onConfirm: () -> Unit
) {
    val processes = snapshot?.processes.orEmpty()
    val selected = processes.firstOrNull { it.name == selectedName }
    Column(Modifier.fillMaxWidth().fillMaxHeight()) {
        // Di layar pendek (HP landscape) ringkasan ini dilewati supaya daftar proses tetap punya ruang; angkanya ada di tab Kinerja.
        if (compact) Spacer(Modifier.height(6.dp)) else SummaryChips(snapshot)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 2.dp)
        ) {
            Text(text = "Nama", color = AmberUi.TextDim, fontSize = 11.5.sp, maxLines = 1, modifier = Modifier.weight(1f))
            Text(
                text = "CPU",
                color = AmberUi.TextDim,
                fontSize = 11.5.sp,
                maxLines = 1,
                textAlign = TextAlign.End,
                modifier = Modifier.width(52.dp)
            )
            Text(
                text = "Memori",
                color = AmberUi.TextDim,
                fontSize = 11.5.sp,
                maxLines = 1,
                textAlign = TextAlign.End,
                modifier = Modifier.width(74.dp)
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 6.dp)
        ) {
            if (snapshot == null) {
                Text(
                    text = "Membaca data...",
                    color = AmberUi.TextDim,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)
                )
            }
            processes.forEach { p ->
                androidx.compose.runtime.key(p.name) {
                    ProcessRow(
                        process = p,
                        label = processLabel(p),
                        selected = p.name == selectedName,
                        onClick = { onSelect(p.name) }
                    )
                }
            }
        }

        ProcessBottomBar(
            selected = selected,
            label = selected?.let { processLabel(it) },
            hasOthers = processes.any { it.suffix.isNotEmpty() },
            confirming = confirming,
            onAsk = onAsk,
            onCancel = onCancel,
            onConfirm = onConfirm
        )
    }
}

@Composable
private fun SummaryChips(snapshot: TaskSnapshot?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val cpu = snapshot?.appCpuPercent ?: -1f
        val ram = snapshot?.ramUsedPercent ?: 0f
        val temp = snapshot?.batteryTempC ?: -1f
        StatChip(
            label = "CPU",
            value = percentText(cpu),
            fraction = if (cpu < 0f) 0f else cpu / 100f,
            color = CpuColor,
            modifier = Modifier.weight(1f)
        )
        StatChip(
            label = "Memori",
            value = percentText(ram),
            fraction = ram / 100f,
            color = AmberUi.Accent,
            modifier = Modifier.weight(1f)
        )
        StatChip(
            label = "Suhu",
            value = tempText(temp),
            fraction = if (temp < 0f) 0f else ((temp - 20f) / 30f).coerceIn(0f, 1f),
            color = NuxColors.AmberDark,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun StatChip(label: String, value: String, fraction: Float, color: Color, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(Color.White.copy(alpha = 0.06f), shape)
            .border(1.dp, Color.White.copy(alpha = 0.08f), shape)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(text = label, color = AmberUi.TextDim, fontSize = 11.5.sp, maxLines = 1)
        RawText(
            text = value,
            color = AmberUi.Text,
            fontSize = 17.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
        Spacer(Modifier.height(5.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.10f))
        ) {
            Box(
                Modifier
                    .fillMaxWidth(fraction.coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .background(color, CircleShape)
            )
        }
    }
}

@Composable
private fun ProcessRow(process: TaskProcess, label: String, selected: Boolean, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val shape = RoundedCornerShape(9.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(46.dp)
            .clip(shape)
            .background(
                when {
                    selected -> AmberUi.Accent.copy(alpha = 0.24f)
                    hovered -> Color.White.copy(alpha = 0.08f)
                    else -> Color.Transparent
                },
                shape
            )
            .hoverable(interaction)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            processIcon(process.suffix),
            contentDescription = null,
            tint = if (process.suffix.isEmpty()) Color.White.copy(alpha = 0.75f) else AmberUi.AccentSoft,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            RawText(
                text = label,
                color = AmberUi.Text,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            RawText(
                text = if (process.threads >= 0) "PID ${process.pid} · ${process.threads} thread" else "PID ${process.pid}",
                color = AmberUi.TextDim,
                fontSize = 11.sp,
                maxLines = 1
            )
        }
        RawText(
            text = percentText(process.cpuPercent),
            color = AmberUi.Text,
            fontSize = 12.5.sp,
            maxLines = 1,
            textAlign = TextAlign.End,
            modifier = Modifier.width(52.dp)
        )
        RawText(
            text = sizeText(process.rssMb.toLong()),
            color = AmberUi.Text,
            fontSize = 12.5.sp,
            maxLines = 1,
            textAlign = TextAlign.End,
            modifier = Modifier.width(74.dp)
        )
    }
}

@Composable
private fun ProcessBottomBar(
    selected: TaskProcess?,
    label: String?,
    hasOthers: Boolean,
    confirming: Boolean,
    onAsk: () -> Unit,
    onCancel: () -> Unit,
    onConfirm: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .drawBehind {
                drawLine(Color.White.copy(alpha = 0.10f), Offset(0f, 0.5f), Offset(size.width, 0.5f), 1.dp.toPx())
            }
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val canEnd = selected != null && selected.suffix.isNotEmpty() && label != null
        when {
            canEnd && confirming -> {
                Text(
                    text = "Akhiri $label? Data yang belum tersimpan bisa hilang.",
                    color = AmberUi.Text,
                    fontSize = 12.sp,
                    lineHeight = 15.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                WindowButton(text = "Batal", danger = false, onClick = onCancel)
                WindowButton(text = "Akhiri", danger = true, onClick = onConfirm)
            }
            canEnd -> {
                RawText(
                    text = label.orEmpty(),
                    color = AmberUi.TextDim,
                    fontSize = 12.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                WindowButton(text = "Akhiri tugas", danger = true, onClick = onAsk)
            }
            else -> Text(
                text = if (hasOthers) "Pilih proses lalu klik Akhiri tugas." else "Tidak ada game yang sedang berjalan.",
                color = AmberUi.TextDim,
                fontSize = 12.sp,
                maxLines = 2,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun WindowButton(text: String, danger: Boolean, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val shape = RoundedCornerShape(8.dp)
    val base = if (danger) AmberUi.Danger else Color.White
    Box(
        modifier = Modifier
            .height(30.dp)
            .clip(shape)
            .background(base.copy(alpha = if (hovered) 0.30f else if (danger) 0.20f else 0.10f), shape)
            .border(1.dp, base.copy(alpha = if (danger) 0.55f else 0.18f), shape)
            .hoverable(interaction)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (danger) AmberUi.Danger else AmberUi.Text,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// Tab Kinerja
// ---------------------------------------------------------------------------------------------------------------------

@Composable
private fun PerformanceTab(history: TaskHistory) {
    val s = history.latest
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val usedMb = if (s == null) -1L else (s.totalRamMb - s.availRamMb).toLong()
            GraphCard(
                title = "Memori",
                value = percentText(s?.ramUsedPercent ?: -1f),
                detail = if (s == null) "" else "${sizeText(usedMb)} / ${sizeText(s.totalRamMb.toLong())}",
                color = AmberUi.Accent,
                data = history.ram,
                modifier = Modifier.weight(1f)
            )
            GraphCard(
                title = "CPU",
                value = percentText(s?.appCpuPercent ?: -1f),
                detail = "Semua proses aplikasi",
                color = CpuColor,
                data = history.cpu,
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            InfoCell(
                label = "Penyimpanan bebas",
                value = if (s == null || s.storageFreeMb < 0L) "-" else "${sizeText(s.storageFreeMb)} / ${sizeText(s.storageTotalMb)}",
                modifier = Modifier.weight(1f)
            )
            InfoCell(
                label = "Suhu baterai",
                value = tempText(s?.batteryTempC ?: -1f),
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            InfoCell(
                label = "Status panas",
                value = thermalText(s?.thermalLevel ?: -1),
                modifier = Modifier.weight(1f)
            )
            InfoCell(
                label = "Inti CPU",
                value = if (s == null) "-" else s.coreCount.toString(),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun GraphCard(
    title: String,
    value: String,
    detail: String,
    color: Color,
    data: List<Float>,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(Color.White.copy(alpha = 0.06f), shape)
            .border(1.dp, Color.White.copy(alpha = 0.08f), shape)
            .padding(horizontal = 10.dp, vertical = 9.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = title, color = AmberUi.TextDim, fontSize = 12.sp, maxLines = 1, modifier = Modifier.weight(1f))
            RawText(text = value, color = AmberUi.Text, fontSize = 17.sp, fontWeight = FontWeight.Medium, maxLines = 1)
        }
        Spacer(Modifier.height(6.dp))
        Sparkline(
            values = data,
            color = color,
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
        )
        Spacer(Modifier.height(5.dp))
        Text(text = detail, color = AmberUi.TextDim, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun InfoCell(label: String, value: String, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(Color.White.copy(alpha = 0.05f), shape)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(text = label, color = AmberUi.TextDim, fontSize = 11.5.sp, maxLines = 1)
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            color = AmberUi.Text,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Grafik garis berisi area gradasi. [values] 0 - 1, terlama di kiri; tersusun dari kanan bila belum penuh. */
@Composable
private fun Sparkline(values: List<Float>, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val grid = Color.White.copy(alpha = 0.07f)
        for (i in 1..3) {
            val y = h * i / 4f
            drawLine(grid, Offset(0f, y), Offset(w, y), 1.dp.toPx())
        }
        if (values.size < 2) return@Canvas
        val step = w / (TASK_HISTORY - 1)
        val startX = w - step * (values.size - 1)
        val line = Path()
        val fill = Path()
        values.forEachIndexed { i, v ->
            val x = startX + step * i
            val y = h - h * v.coerceIn(0f, 1f)
            if (i == 0) {
                line.moveTo(x, y)
                fill.moveTo(x, h)
                fill.lineTo(x, y)
            } else {
                line.lineTo(x, y)
                fill.lineTo(x, y)
            }
        }
        fill.lineTo(w, h)
        fill.close()
        drawPath(
            fill,
            Brush.verticalGradient(listOf(color.copy(alpha = 0.34f), color.copy(alpha = 0.02f)), startY = 0f, endY = h)
        )
        drawPath(
            line,
            color,
            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}
