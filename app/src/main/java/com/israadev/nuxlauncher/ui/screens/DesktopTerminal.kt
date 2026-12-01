package com.israadev.nuxlauncher.ui.screens

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.israadev.nuxlauncher.core.models.Instance
import com.israadev.nuxlauncher.core.perf.TaskMonitor
import com.israadev.nuxlauncher.core.terminal.TermColor
import com.israadev.nuxlauncher.core.terminal.TermInstance
import com.israadev.nuxlauncher.core.terminal.TermLine
import com.israadev.nuxlauncher.core.terminal.TermProc
import com.israadev.nuxlauncher.core.terminal.TermSpan
import com.israadev.nuxlauncher.core.terminal.TermStep
import com.israadev.nuxlauncher.core.terminal.TermSystem
import com.israadev.nuxlauncher.core.terminal.TerminalEngine
import com.israadev.nuxlauncher.core.terminal.TerminalHost
import com.israadev.nuxlauncher.core.update.UpdateChecker
import com.israadev.nuxlauncher.ui.components.clickable
import com.israadev.nuxlauncher.ui.i18n.Tr
import com.israadev.nuxlauncher.ui.theme.AmberStyle
import com.israadev.nuxlauncher.ui.theme.AmberUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/*
 * Jendela Terminal untuk Mode Desktop. Mesinnya (core/terminal) murni Kotlin dan hanya menghasilkan langkah keluaran;
 * berkas ini yang memutar langkah itu di layar, menangani papan ketik (Enter, Tab, panah atas/bawah, Ctrl+C, Ctrl+L),
 * dan menghubungkan perintah seperti launch dan open ke launcher.
 *
 * Ringan: daftar baris dibatasi, tidak ada animasi yang berjalan sendiri (animasi hanya ada saat perintah seperti
 * matrix dijalankan), dan semuanya digambar di dalam aplikasi tanpa izin tambahan. Teks terminal sengaja tidak
 * diterjemahkan: bahasa terminal memang bahasa Inggris.
 *
 * Kolom ketik tidak pernah fokus sendiri, jadi keyboard layar tidak muncul tiba-tiba. Ketuk jendelanya untuk mengetik.
 */

internal val TerminalWindowWidth = 580.dp
internal val TerminalWindowHeight = 390.dp

private const val MaxLines = 500

/** Lebar di bawah ini memakai huruf sedikit lebih kecil supaya keluaran lebar (neofetch, tabel) tidak terlalu sering terpotong. */
private val TerminalNarrowWidth = 420.dp

/** Ikon terminal: kotak jendela berisi tanda ">" dan garis kursor. Dibuat dari garis, jadi mengikuti warna ikon lain. */
internal val TerminalIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "AmberTerminal",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(4f, 5f)
            horizontalLineTo(20f)
            verticalLineTo(19f)
            horizontalLineTo(4f)
            close()
        }
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(7.5f, 9.5f)
            lineTo(10.5f, 12f)
            lineTo(7.5f, 14.5f)
        }
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(12.5f, 15f)
            horizontalLineTo(16f)
        }
    }.build()
}

// ---------------------------------------------------------------------------------------------------------------------
// Data nyata dari launcher untuk mesin terminal
// ---------------------------------------------------------------------------------------------------------------------

/**
 * Jembatan ke data launcher: daftar instance, ringkasan HP, dan proses milik aplikasi ini (dari TaskMonitor, jadi sama
 * dengan Pengelola Tugas). Semuanya hanya membaca hal yang boleh dibaca aplikasi biasa tanpa izin tambahan.
 */
internal class AndroidTerminalHost(
    context: Context,
    private val instances: () -> List<Instance>
) : TerminalHost {
    private val app: Context = context.applicationContext
    private val monitor = TaskMonitor(app)

    /** Pembacaan pertama TaskMonitor hanya pembanding (CPU butuh dua pembacaan), jadi dilakukan lebih dulu di latar. */
    @Synchronized
    fun warmUp() {
        try {
            monitor.sample()
        } catch (_: Throwable) {
        }
    }

    override fun instances(): List<TermInstance> =
        instances.invoke().map { TermInstance(it.id, it.name, it.mcVersion, loaderLabel(it.loader)) }

    override fun system(): TermSystem {
        var totalMb = 0
        var freeMb = 0
        try {
            val am = app.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val info = ActivityManager.MemoryInfo()
            am?.getMemoryInfo(info)
            totalMb = (info.totalMem / 1048576L).toInt()
            freeMb = (info.availMem / 1048576L).toInt()
        } catch (_: Throwable) {
        }
        var battery = -1
        try {
            val i = app.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = i?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
            if (level >= 0 && scale > 0) battery = level * 100 / scale
        } catch (_: Throwable) {
        }
        var storageTotal = 0L
        var storageFree = 0L
        try {
            val st = StatFs(Environment.getDataDirectory().path)
            storageTotal = st.blockCountLong * st.blockSizeLong / 1048576L
            storageFree = st.availableBlocksLong * st.blockSizeLong / 1048576L
        } catch (_: Throwable) {
        }
        return TermSystem(
            model = android.os.Build.MODEL ?: "Android",
            androidRelease = android.os.Build.VERSION.RELEASE ?: "?",
            sdk = android.os.Build.VERSION.SDK_INT,
            cores = Runtime.getRuntime().availableProcessors(),
            totalRamMb = totalMb,
            freeRamMb = freeMb,
            batteryPercent = battery,
            storageFreeMb = storageFree,
            storageTotalMb = storageTotal,
            uptimeMs = SystemClock.elapsedRealtime(),
            launcherVersion = UpdateChecker.currentVersionName(app).ifEmpty { "dev" },
            language = Tr.effective
        )
    }

    @Synchronized
    override fun processes(): List<TermProc> = try {
        monitor.sample().processes.map {
            TermProc(it.pid, it.name, it.cpuPercent.coerceAtLeast(0f), it.rssMb.coerceAtLeast(0))
        }
    } catch (_: Throwable) {
        emptyList()
    }

    override fun nowMillis(): Long = System.currentTimeMillis()
}

/** Hal-hal yang diminta perintah terminal dari launcher. Diisi oleh DesktopScreen. */
internal class TerminalEffects(
    val openUrl: (String) -> Unit,
    val launch: (String) -> Unit,
    val openWindow: (String) -> Unit,
    val exit: () -> Unit
)

/** Membuka tautan https di peramban atau aplikasi yang sesuai (mis. YouTube). Gagal diam-diam bila tidak ada aplikasinya. */
internal fun openTerminalUrl(context: Context, url: String) {
    if (!url.startsWith("https://")) return
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// Sesi terminal: isi layar, riwayat, dan pemutaran keluaran
// ---------------------------------------------------------------------------------------------------------------------

/**
 * Satu sesi terminal. Hidup selama Mode Desktop terbuka: menutup jendela tidak menghapus isi layar dan riwayatnya
 * (seperti memperkecil jendela), dan perintah exit mengakhirinya. Semua perubahan terjadi di thread utama.
 */
internal class TerminalSession(private val host: AndroidTerminalHost) {
    private val engine = TerminalEngine(host)
    val lines = mutableStateListOf<TermLine>()
    var prompt: List<TermSpan> by mutableStateOf(engine.prompt())
        private set
    var input: TextFieldValue by mutableStateOf(TextFieldValue(""))
    var busy: Boolean by mutableStateOf(false)
        private set

    /** Pekerjaan yang sedang memutar keluaran, supaya Ctrl+C bisa membatalkannya. */
    var job: Job? = null

    private var frameCount = 0
    private var historyIndex = -1
    private var draft = ""

    init {
        for (s in engine.welcome()) if (s is TermStep.Print) addLine(s.line)
    }

    suspend fun warmUp() {
        withContext(Dispatchers.Default) { host.warmUp() }
    }

    private fun addLine(line: TermLine) {
        lines.add(line)
        while (lines.size > MaxLines) lines.removeAt(0)
    }

    private fun echo(text: String): TermLine = TermLine(prompt + TermSpan(text))

    /**
     * Bagian cepat saat Enter ditekan: menampilkan baris yang diketik dan mengosongkan kolom. Mengembalikan teks yang
     * perlu dijalankan, atau null bila kosong atau sedang sibuk.
     */
    fun begin(): String? {
        if (busy) return null
        val text = input.text
        addLine(echo(text))
        input = TextFieldValue("")
        historyIndex = -1
        if (text.isBlank()) return null
        busy = true
        return text
    }

    /** Menjalankan satu baris perintah lalu memutar keluarannya. Dibatalkan oleh Ctrl+C. */
    suspend fun run(text: String, fx: TerminalEffects) {
        try {
            val steps = withContext(Dispatchers.Default) { engine.execute(text) }
            play(steps, fx)
        } finally {
            dropFrame()
            prompt = engine.prompt()
            busy = false
        }
    }

    private fun dropFrame() {
        repeat(frameCount) { if (lines.isNotEmpty()) lines.removeAt(lines.lastIndex) }
        frameCount = 0
    }

    private suspend fun play(steps: List<TermStep>, fx: TerminalEffects) {
        for (s in steps) {
            when (s) {
                is TermStep.Print -> {
                    frameCount = 0
                    addLine(s.line)
                }
                is TermStep.Replace -> {
                    frameCount = 0
                    if (lines.isEmpty()) addLine(s.line) else lines[lines.lastIndex] = s.line
                }
                is TermStep.Frame -> {
                    dropFrame()
                    for (l in s.lines) lines.add(l)
                    frameCount = s.lines.size
                }
                is TermStep.Pause -> delay(s.ms)
                TermStep.Clear -> {
                    lines.clear()
                    frameCount = 0
                }
                is TermStep.OpenUrl -> fx.openUrl(s.url)
                is TermStep.Launch -> fx.launch(s.instanceId)
                is TermStep.OpenWindow -> fx.openWindow(s.target)
                TermStep.Exit -> fx.exit()
            }
        }
    }

    /** Ctrl+C: menghentikan perintah yang sedang berjalan, atau membatalkan baris yang sedang diketik. */
    fun interrupt() {
        if (busy) {
            job?.cancel()
            addLine(TermLine.of("^C", TermColor.Dim))
        } else {
            addLine(TermLine(prompt + TermSpan(input.text + "^C")))
            input = TextFieldValue("")
            historyIndex = -1
        }
    }

    fun clearScreen() {
        lines.clear()
        frameCount = 0
    }

    private fun setInput(s: String) {
        input = TextFieldValue(s, TextRange(s.length))
    }

    fun historyUp() {
        if (busy) return
        val h = engine.history()
        if (h.isEmpty()) return
        if (historyIndex == -1) {
            draft = input.text
            historyIndex = h.size - 1
        } else if (historyIndex > 0) {
            historyIndex--
        }
        setInput(h[historyIndex])
    }

    fun historyDown() {
        if (busy || historyIndex == -1) return
        val h = engine.history()
        if (historyIndex < h.size - 1) {
            historyIndex++
            setInput(h[historyIndex])
        } else {
            historyIndex = -1
            setInput(draft)
        }
    }

    /** Tab: melengkapi perintah, nama berkas, atau nama instance. Bila masih banyak pilihan, daftarnya dicetak. */
    fun complete() {
        if (busy) return
        val text = input.text
        val r = engine.complete(text)
        if (r.options.size > 1 && r.line == text) {
            addLine(echo(text))
            addLine(TermLine.of(r.options.joinToString("  "), TermColor.Dim))
        }
        if (r.line != text) setInput(r.line)
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// Tampilan
// ---------------------------------------------------------------------------------------------------------------------

private val TermText = Color(0xFFE6E6E6)

private fun termColor(c: TermColor, accent: Color): Color = when (c) {
    TermColor.Default -> TermText
    TermColor.Dim -> Color(0xFF8A8F98)
    TermColor.Red -> Color(0xFFFF6B6B)
    TermColor.Green -> Color(0xFF7EE787)
    TermColor.Yellow -> Color(0xFFF2CC60)
    TermColor.Blue -> Color(0xFF79B8FF)
    TermColor.Magenta -> Color(0xFFD2A8FF)
    TermColor.Cyan -> Color(0xFF56D4DD)
    TermColor.White -> Color.White
    TermColor.Accent -> accent
    TermColor.Orange -> Color(0xFFFFA657)
}

private fun TermLine.toAnnotated(accent: Color): AnnotatedString {
    if (spans.isEmpty()) return AnnotatedString(" ")
    return buildAnnotatedString {
        for (s in spans) {
            if (s.text.isEmpty()) continue
            withStyle(
                SpanStyle(
                    color = termColor(s.color, accent),
                    fontWeight = if (s.bold) FontWeight.Bold else null
                )
            ) { append(s.text) }
        }
        if (length == 0) append(" ")
    }
}

/**
 * Menaruh prompt (amber@amberlauncher:~$) di depan teks yang diketik di dalam satu kolom, jadi baris panjang membungkus
 * seperti terminal sungguhan dan kursor tetap tepat.
 */
private class PromptTransformation(private val prompt: AnnotatedString) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val plen = prompt.length
        val out = buildAnnotatedString {
            append(prompt)
            append(text)
        }
        return TransformedText(
            out,
            object : OffsetMapping {
                override fun originalToTransformed(offset: Int): Int = offset + plen
                override fun transformedToOriginal(offset: Int): Int = (offset - plen).coerceAtLeast(0)
            }
        )
    }
}

@Composable
internal fun TerminalWindow(
    session: TerminalSession,
    effects: TerminalEffects,
    width: Dp,
    height: Dp,
    onClose: () -> Unit,
    onDrag: (Offset) -> Unit,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(session) { session.warmUp() }
    WindowFrame(width = width, height = height, modifier = modifier) {
        WindowTitleBar(icon = TerminalIcon, title = "Terminal", onClose = onClose, onDrag = onDrag)
        TerminalBody(session = session, effects = effects, narrow = width < TerminalNarrowWidth)
    }
}

@Composable
private fun ColumnScope.TerminalBody(session: TerminalSession, effects: TerminalEffects, narrow: Boolean) {
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val focus = remember { FocusRequester() }
    val accent = AmberUi.Accent
    val liquid = AmberUi.style == AmberStyle.LIQUID
    val style = remember(narrow) {
        TextStyle(
            fontFamily = FontFamily.Monospace,
            fontSize = if (narrow) 11.sp else 12.5.sp,
            lineHeight = if (narrow) 15.sp else 17.sp,
            color = TermText
        )
    }
    val promptText = remember(session.prompt, accent) {
        TermLine(session.prompt).toAnnotated(accent)
    }
    val transformation = remember(promptText) { PromptTransformation(promptText) }
    val busy = session.busy

    fun requestFocus() {
        try {
            focus.requestFocus()
        } catch (_: Throwable) {
        }
    }

    fun submit() {
        val text = session.begin() ?: return
        session.job = scope.launch { session.run(text, effects) }
    }

    // Selalu tampilkan baris terbawah (hasil terbaru dan kolom ketik).
    LaunchedEffect(session.lines.size, busy, session.input.text.length) {
        listState.scrollToItem(session.lines.size)
    }

    Box(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .background(Color(0xFF0B0C0F).copy(alpha = if (liquid) 0.55f else 0.97f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { requestFocus() }
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
        ) {
            items(session.lines.size) { i ->
                val line = session.lines.getOrNull(i)
                if (line != null) {
                    val text = remember(line, accent) { line.toAnnotated(accent) }
                    Text(text = text, style = style)
                }
            }
            item(key = "input") {
                BasicTextField(
                    value = session.input,
                    onValueChange = { v ->
                        if (busy) return@BasicTextField
                        if (v.text.contains('\n')) {
                            // Enter dari keyboard layar atau tempelan banyak baris: jalankan baris pertamanya.
                            session.input = TextFieldValue(v.text.substringBefore('\n'))
                            submit()
                        } else {
                            session.input = v
                        }
                    },
                    readOnly = busy,
                    textStyle = style,
                    cursorBrush = SolidColor(if (busy) Color.Transparent else accent),
                    visualTransformation = if (busy) VisualTransformation.None else transformation,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.None,
                        autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Ascii,
                        imeAction = ImeAction.Send
                    ),
                    keyboardActions = KeyboardActions(onSend = { submit() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focus)
                        .onPreviewKeyEvent { e ->
                            if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                            when {
                                e.isCtrlPressed && e.key == Key.C -> {
                                    session.interrupt()
                                    true
                                }
                                busy -> false
                                e.key == Key.Enter || e.key == Key.NumPadEnter -> {
                                    submit()
                                    true
                                }
                                e.key == Key.DirectionUp -> {
                                    session.historyUp()
                                    true
                                }
                                e.key == Key.DirectionDown -> {
                                    session.historyDown()
                                    true
                                }
                                e.key == Key.Tab -> {
                                    session.complete()
                                    true
                                }
                                e.isCtrlPressed && e.key == Key.L -> {
                                    session.clearScreen()
                                    true
                                }
                                e.isCtrlPressed && e.key == Key.U -> {
                                    session.input = TextFieldValue("")
                                    true
                                }
                                else -> false
                            }
                        }
                )
            }
        }
    }

    // Tombol bantu untuk layar sentuh (tanpa keyboard fisik tidak ada Tab, panah, atau Ctrl).
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(AmberUi.SurfaceRaised)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        KeyChip("Tab") { session.complete(); requestFocus() }
        Spacer(Modifier.width(6.dp))
        KeyChip("Up") { session.historyUp(); requestFocus() }
        Spacer(Modifier.width(6.dp))
        KeyChip("Down") { session.historyDown(); requestFocus() }
        Spacer(Modifier.width(6.dp))
        KeyChip("Ctrl+C") { session.interrupt(); requestFocus() }
        Spacer(Modifier.width(6.dp))
        KeyChip("Clear") { session.clearScreen(); requestFocus() }
    }
}

@Composable
private fun KeyChip(label: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(7.dp)
    Box(
        modifier = Modifier
            .height(26.dp)
            .clip(shape)
            .border(1.dp, AmberUi.Border, shape)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text = label, color = AmberUi.TextDim, fontSize = 11.sp, maxLines = 1)
    }
}
